package dev.noyzone99.flowlauncher.platform

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings

/** Entry points to the real system screens. */
object SystemIntents {
    val settings get() = Intent(Settings.ACTION_SETTINGS)
    val homeSettings get() = Intent(Settings.ACTION_HOME_SETTINGS)
    val wallpaper get() = Intent(Intent.ACTION_SET_WALLPAPER)
    val alarms get() = Intent(AlarmClock.ACTION_SHOW_ALARMS)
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

    fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
