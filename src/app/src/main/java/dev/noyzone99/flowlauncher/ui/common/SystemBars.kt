package dev.noyzone99.flowlauncher.ui.common

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration

/**
 * Transparent system bars with icons that contrast with what is really behind them. The style goes
 * through edge-to-edge again whenever the configuration changes, because the system restores its own.
 */
@Composable
fun SystemBars(darkIcons: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val configuration = LocalConfiguration.current
    DisposableEffect(activity, configuration, darkIcons) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { !darkIcons }
        activity.enableEdgeToEdge(style, style)
        activity.window.isNavigationBarContrastEnforced = false
        onDispose { }
    }
}
