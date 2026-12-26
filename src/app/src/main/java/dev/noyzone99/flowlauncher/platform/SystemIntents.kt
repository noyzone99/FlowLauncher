package dev.noyzone99.flowlauncher.platform

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.PendingIntent
import android.app.StatusBarManager
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings

/** Entry points to the real system screens. */
object SystemIntents {
    val settings get() = Intent(Settings.ACTION_SETTINGS)
    val homeSettings get() = Intent(Settings.ACTION_HOME_SETTINGS)
    val wallpaper get() = Intent(Intent.ACTION_SET_WALLPAPER)
    val alarms get() = Intent(AlarmClock.ACTION_SHOW_ALARMS)
    val battery get() = Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
    val calendar: Intent
        get() = Intent(
            Intent.ACTION_VIEW,
            Uri.withAppendedPath(CalendarContract.CONTENT_URI, "time/${System.currentTimeMillis()}"),
        )

    fun isDefaultHome(context: Context): Boolean =
        context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    /** Null when the device does not allow choosing the Home through a role request. */
    fun requestHomeRole(context: Context): Intent? =
        context.getSystemService(RoleManager::class.java)
            .takeIf { it.isRoleAvailable(RoleManager.ROLE_HOME) }
            ?.createRequestRoleIntent(RoleManager.ROLE_HOME)

    /**
     * The permission to open the notifications is public, but the method is not in the SDK. Where it
     * is missing nothing happens.
     */
    @SuppressLint("PrivateApi")
    fun expandNotifications(context: Context) {
        try {
            StatusBarManager::class.java.getMethod("expandNotificationsPanel")
                .invoke(context.getSystemService(StatusBarManager::class.java))
        } catch (_: ReflectiveOperationException) {
        }
    }

    /** Lets an intent prepared by another app open its screen while the launcher is in front. */
    fun foregroundLaunch(): Bundle? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
        } else {
            @Suppress("DEPRECATION")
            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
        }
        return ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(mode).toBundle()
    }

    fun open(context: Context, intent: PendingIntent): Boolean = try {
        context.startIntentSender(intent.intentSender, null, 0, 0, 0, foregroundLaunch())
        true
    } catch (_: IntentSender.SendIntentException) {
        false
    } catch (_: SecurityException) {
        false
    }

    fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
