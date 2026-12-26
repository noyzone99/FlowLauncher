package dev.noyzone99.flowlauncher.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ApplicationInfo
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Bundle
import android.os.IBinder
import android.service.media.MediaBrowserService
import android.view.KeyEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** Starts the music in an app that is not playing, like the media controls of the system. */
class PlayerStarter(private val context: Context, private val access: NotificationAccess) {
    private val packages = context.packageManager
    private val service = Intent(MediaBrowserService.SERVICE_INTERFACE)

    /** Apps that can start again by themselves. The system asks for the same service. */
    fun resumable(): Set<String> = packages.queryIntentServices(service, 0)
        .filter { it.serviceInfo.exported && it.serviceInfo.packageName != context.packageName }
        .map { it.serviceInfo.packageName }
        .filter { packages.getLaunchIntentForPackage(it) != null }
        .toSet()

    /** Those made to listen: many others have the service only for something they read aloud. */
    fun isMusicPlayer(packageName: String): Boolean {
        val category = runCatching { packages.getApplicationInfo(packageName, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
        val music = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC).setPackage(packageName)
        return category == ApplicationInfo.CATEGORY_AUDIO || packages.queryIntentActivities(music, 0).isNotEmpty()
    }

    /** From the most direct way to the least one. [started] waits for the app to play. */
    suspend fun start(packageName: String, started: suspend (Long) -> Boolean): Boolean {
        val browser = packages.queryIntentServices(Intent(service).setPackage(packageName), 0).firstOrNull()
            ?.serviceInfo?.let { ComponentName(it.packageName, it.name) }
        return throughSession(packageName, started) ||
            browser != null && (throughBrowser(browser, started) || throughButton(browser, started))
    }

    fun open(packageName: String) {
        packages.getLaunchIntentForPackage(packageName)?.let { SystemIntents.start(context, it) }
    }

    /** The app may still have an idle session. */
    private suspend fun throughSession(packageName: String, started: suspend (Long) -> Boolean): Boolean {
        val session = try {
            context.getSystemService(MediaSessionManager::class.java).getActiveSessions(access.listener).firstOrNull { it.packageName == packageName }
        } catch (_: SecurityException) {
            null
        } ?: return false
        session.transportControls.play()
        return started(3_000)
    }

    private suspend fun throughBrowser(component: ComponentName, started: suspend (Long) -> Boolean): Boolean {
        val connected = CompletableDeferred<Boolean>()
        val callback = object : MediaBrowser.ConnectionCallback() {
            override fun onConnected() { connected.complete(true) }
            override fun onConnectionFailed() { connected.complete(false) }
            override fun onConnectionSuspended() { connected.complete(false) }
        }
        val recent = Bundle().apply { putBoolean(MediaBrowserService.BrowserRoot.EXTRA_RECENT, true) }
        val browser = MediaBrowser(context, component, callback, recent)
        return try {
            browser.connect()
            if (withTimeoutOrNull(4_000) { connected.await() } != true) return false
            MediaController(context, browser.sessionToken).transportControls.play()
            // The connection keeps the app alive until it has started its own service.
            started(6_000)
        } catch (_: IllegalStateException) {
            false
        } finally {
            browser.disconnect()
        }
    }

    /** Some apps accept only the system as a browser, but they all listen to the button of the headsets. */
    private suspend fun throughButton(component: ComponentName, started: suspend (Long) -> Boolean): Boolean {
        val receiver = packages.queryBroadcastReceivers(Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(component.packageName), 0)
            .firstOrNull { it.activityInfo.exported }?.activityInfo ?: return false
        // Bound to the Home, which is in front, the app is allowed to start its service.
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder?) = Unit
            override fun onServiceDisconnected(name: ComponentName) = Unit
        }
        return try {
            context.bindService(Intent(service).setComponent(component), connection, Context.BIND_AUTO_CREATE)
            for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
                context.sendBroadcast(
                    Intent(Intent.ACTION_MEDIA_BUTTON)
                        .setClassName(receiver.packageName, receiver.name)
                        .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                        .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(action, KeyEvent.KEYCODE_MEDIA_PLAY)),
                )
            }
            started(4_000)
        } catch (_: SecurityException) {
            false
        } finally {
            context.unbindService(connection)
        }
    }
}
