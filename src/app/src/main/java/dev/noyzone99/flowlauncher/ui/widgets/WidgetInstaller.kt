package dev.noyzone99.flowlauncher.ui.widgets

import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.noyzone99.flowlauncher.MainActivity
import dev.noyzone99.flowlauncher.platform.WidgetHost

/** Runs the steps required by the system to host a widget: authorization, then configuration. */
@Stable
class WidgetInstaller(val install: (AppWidgetProviderInfo) -> Unit)

/**
 * [onReady] receives the id of a widget ready to be placed and returns false when it does not
 * fit. In that case, and whenever the user gives up, the instance is released.
 */
@Composable
fun rememberWidgetInstaller(host: WidgetHost, onReady: (Int, AppWidgetProviderInfo) -> Boolean): WidgetInstaller {
    val activity = LocalActivity.current as? MainActivity
    val ready by rememberUpdatedState(onReady)
    var pending by rememberSaveable { mutableIntStateOf(NO_WIDGET) }

    fun finish(accepted: Boolean) {
        val id = pending
        if (id == NO_WIDGET) return
        pending = NO_WIDGET
        val info = host.info(id)
        if (!accepted || info == null || !ready(id, info)) host.delete(id)
    }

    fun configure() {
        val info = host.info(pending)
        when {
            info == null -> finish(false)
            activity != null && host.needsConfiguration(info) -> {
                if (!host.configure(activity, pending, MainActivity.REQUEST_CONFIGURE_WIDGET)) finish(true)
            }
            else -> finish(true)
        }
    }

    val bind = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) configure() else finish(false)
    }
    DisposableEffect(activity) {
        activity?.onWidgetConfigured = { accepted -> finish(accepted) }
        onDispose { activity?.onWidgetConfigured = null }
    }
    return remember(host, bind) {
        WidgetInstaller { info ->
            pending = host.allocate()
            if (host.bind(pending, info)) configure() else bind.launch(host.bindIntent(pending, info))
        }
    }
}

private const val NO_WIDGET = -1
