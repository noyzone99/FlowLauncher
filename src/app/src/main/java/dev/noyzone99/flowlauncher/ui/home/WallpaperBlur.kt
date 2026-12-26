package dev.noyzone99.flowlauncher.ui.home

import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Blurs the wallpaper by [amount], from 0 to 1, while [enabled]. The devices without this effect ignore it. */
@Composable
fun WallpaperBlur(enabled: Boolean, amount: () -> Float) {
    val window = LocalActivity.current?.window ?: return
    val radius = with(LocalDensity.current) { 24.dp.toPx() }
    val current by rememberUpdatedState(amount)
    // The flags stay while the radius changes: the system loses the effect when they are added back.
    DisposableEffect(window, enabled) {
        if (enabled) {
            // Before the flags, because a window that asks for it is fully dimmed by default.
            window.blurBehind(0)
            window.addFlags(FLAGS)
        }
        onDispose { window.clearFlags(FLAGS) }
    }
    LaunchedEffect(window, enabled, radius) {
        // Every step is a round trip to the window manager, so there are only a few.
        if (enabled) snapshotFlow { (current().coerceIn(0f, 1f) * STEPS).roundToInt() }.collect { window.blurBehind((radius * it / STEPS).roundToInt()) }
    }
}

private fun Window.blurBehind(radius: Int) {
    val dim = if (radius > 0) DIM else 0f
    if (attributes.blurBehindRadius == radius && attributes.dimAmount == dim) return
    attributes = attributes.apply {
        blurBehindRadius = radius
        dimAmount = dim
    }
}

private const val FLAGS = WindowManager.LayoutParams.FLAG_BLUR_BEHIND or WindowManager.LayoutParams.FLAG_DIM_BEHIND
private const val STEPS = 5

/** Too little to be seen, but the layer that blurs is not drawn when it is fully transparent. */
private const val DIM = 0.02f
