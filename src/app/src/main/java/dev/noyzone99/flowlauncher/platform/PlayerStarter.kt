package dev.noyzone99.flowlauncher.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Bundle
import android.os.IBinder
import android.service.media.MediaBrowserService
import android.util.Log
import android.view.KeyEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Starts the music in an app that is not playing, like the media controls of the system. */
class PlayerStarter(private val context: Context, private val access: NotificationAccess) {
    private val packages = context.packageManager
    private val service = Intent(MediaBrowserService.SERVICE_INTERFACE)

    /** Apps with the service that starts them again, which not all of them really support. */
    fun candidates(): Set<String> = packages.queryIntentServices(service, 0)
        .filter { it.serviceInfo.exported && it.serviceInfo.packageName != context.packageName }
        .map { it.serviceInfo.packageName }
        .filter(::installed)
        .toSet()

    fun installed(packageName: String) = packages.getLaunchIntentForPackage(packageName) != null

    /**
     * To save battery some devices (Motorola) keep the closed apps that are rarely used from being
     * started by the others, and hide their services too. It ends when the user opens them.
     */
    fun hidden(packageName: String) = browserOf(packageName) == null

    /**
     * Media3 tells only the system that an app can start again, and the others get its library. The
     * condition is the same for everybody though: its service and a single receiver of the play button.
     */
    fun resumesByDeclaration(packageName: String): Boolean =
        packages.queryIntentServices(Intent(MEDIA3_LIBRARY).setPackage(packageName), 0).isNotEmpty() &&
            packages.queryBroadcastReceivers(Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(packageName), 0).size == 1

    /**
     * Asks the app for the last track, like the system does before keeping its player in the shade.
     * Some offer none, but load it by themselves as soon as somebody connects. This can be seen only
     * when they are closed, so for the others the answer stays open.
     */
    suspend fun ask(packageName: String): Resumption {
        val component = browserOf(packageName) ?: return Resumption.Unknown
        val running = sessionOf(packageName)?.hasTrack == true
        var refused = false
        val answer = if (resumesByDeclaration(packageName)) Resumption.Yes else connected(component, { refused = true }) { browser ->
            val children = CompletableDeferred<List<MediaBrowser.MediaItem>>()
            browser.subscribe(
                browser.root,
                object : MediaBrowser.SubscriptionCallback() {
                    override fun onChildrenLoaded(parent: String, items: List<MediaBrowser.MediaItem>) { children.complete(items) }
                    override fun onError(parent: String) { children.complete(emptyList()) }
                },
            )
            val items = withTimeoutOrNull(4_000) { children.await() }
            when {
                items == null -> Resumption.Unknown
                items.firstOrNull()?.isPlayable == true -> Resumption.Yes
                running -> Resumption.Unknown
                restores(component, MediaController(context, browser.sessionToken), RESTORING_MILLIS) -> Resumption.Loads
                else -> Resumption.No
            }
        } ?: if (refused) Resumption.Refused else Resumption.Unknown // Closed in the meantime, or too slow.
        Log.i(TAG, "$packageName can start again: $answer")
        return answer
    }

    /** From the most direct way to the least one. [started] waits for the app to play. */
    suspend fun start(packageName: String, known: Resumption, started: suspend (Long) -> Boolean): Boolean {
        val browser = browserOf(packageName)
        return throughSession(packageName, started) ||
            browser != null && (throughBrowser(browser, known == Resumption.Loads, started) || throughButton(browser, started))
    }

    fun open(packageName: String) {
        packages.getLaunchIntentForPackage(packageName)?.let { SystemIntents.start(context, it) }
    }

    /** For the apps that nobody else can start: the music begins as soon as the last track is back. */
    suspend fun openAndPlay(packageName: String) {
        open(packageName)
        val session = withTimeoutOrNull(RESTORING_MILLIS) {
            var ready = sessionOf(packageName)
            while (ready?.hasTrack != true) {
                delay(200)
                ready = sessionOf(packageName)
            }
            ready
        }
        session?.transportControls?.play()
    }

    /** The app may still have an idle session. */
    private suspend fun throughSession(packageName: String, started: suspend (Long) -> Boolean): Boolean {
        val session = sessionOf(packageName)?.takeIf { it.hasTrack } ?: return false
        session.transportControls.play()
        return started(3_000)
    }

    private suspend fun throughBrowser(component: ComponentName, loads: Boolean, started: suspend (Long) -> Boolean): Boolean =
        connected(component) { browser ->
            val controller = MediaController(context, browser.sessionToken)
            if (!loads) {
                controller.transportControls.play()
                // The connection keeps the app alive until it has started its own service.
                if (started(4_000)) return@connected true
            }
            // Whoever is still loading the last track ignores the first request. These apps rely on the
            // connection too, so their service has to be started or it would end with it.
            if (!keep(component) || !restores(component, controller, if (loads) RESTORING_MILLIS else RESTORING_MILLIS / 3)) return@connected false
            controller.transportControls.play()
            started(4_000)
        } ?: false

    private fun sessionOf(packageName: String): MediaController? = try {
        context.getSystemService(MediaSessionManager::class.java).getActiveSessions(access.listener).firstOrNull { it.packageName == packageName }
    } catch (_: SecurityException) {
        null
    }

    private val MediaController.hasTrack get() = !metadata?.description?.title.isNullOrBlank()

    /** Whether the last track appears in the session of an app that was closed. */
    private suspend fun restores(component: ComponentName, controller: MediaController, patience: Long): Boolean {
        suspend fun loaded(millis: Long) = withTimeoutOrNull(millis) {
            while (!controller.hasTrack) delay(200)
            true
        } ?: false
        if (loaded(patience / 3)) return true
        // A service that was already running does not notice the connection, but it notices this.
        return keep(component) && loaded(patience * 2 / 3)
    }

    /** Allowed only while the Home is in front. */
    private fun keep(component: ComponentName): Boolean = try {
        context.startService(Intent(service).setComponent(component)) != null
    } catch (_: IllegalStateException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private fun browserOf(packageName: String): ComponentName? =
        packages.queryIntentServices(Intent(service).setPackage(packageName), 0).firstOrNull()
            ?.serviceInfo?.let { ComponentName(it.packageName, it.name) }

    /** Null when the app does not accept the connection, or does not answer at all. */
    private suspend fun <T> connected(component: ComponentName, onRefused: () -> Unit = {}, action: suspend (MediaBrowser) -> T): T? {
        val connected = CompletableDeferred<Boolean>()
        val callback = object : MediaBrowser.ConnectionCallback() {
            override fun onConnected() { connected.complete(true) }
            override fun onConnectionFailed() {
                onRefused()
                connected.complete(false)
            }
            override fun onConnectionSuspended() { connected.complete(false) }
        }
        val recent = Bundle().apply { putBoolean(MediaBrowserService.BrowserRoot.EXTRA_RECENT, true) }
        val browser = MediaBrowser(context, component, callback, recent)
        return try {
            browser.connect()
            if (withTimeoutOrNull(4_000) { connected.await() } == true) action(browser) else null
        } catch (_: IllegalStateException) {
            null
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

    private companion object {
        const val TAG = "PlayerStarter"
        const val RESTORING_MILLIS = 12_000L
        const val MEDIA3_LIBRARY = "androidx.media3.session.MediaLibraryService"
    }
}
