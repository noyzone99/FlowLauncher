package dev.noyzone99.flowlauncher.platform

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.view.View
import dev.noyzone99.flowlauncher.data.AppCatalog
import dev.noyzone99.flowlauncher.data.ConfigStore
import dev.noyzone99.flowlauncher.domain.model.AppKey

/** Starts real activities. Only a launch accepted by the system enters the recent apps. */
class AppLauncher(context: Context, private val catalog: AppCatalog, private val store: ConfigStore) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)

    /** [bounds] is the area of the icon inside [view], used by the system opening animation. */
    fun launch(key: AppKey, view: View, bounds: Rect?): Boolean {
        val app = catalog.catalog.value?.get(key) ?: return false
        val options = bounds?.let {
            ActivityOptions.makeClipRevealAnimation(view, it.left, it.top, it.width(), it.height())
        }
        return tryStart {
            launcherApps.startMainActivity(app.component, app.user, bounds, options?.toBundle())
            store.update { it.withRecent(key) }
        }
    }

    fun showDetails(key: AppKey): Boolean {
        val app = catalog.catalog.value?.get(key) ?: return false
        return tryStart { launcherApps.startAppDetailsActivity(app.component, app.user, null, null) }
    }

    private inline fun tryStart(start: () -> Unit): Boolean = try {
        start()
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
