package dev.noyzone99.flowlauncher.ui.common

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noyzone99.flowlauncher.LauncherServices
import dev.noyzone99.flowlauncher.data.Catalog
import dev.noyzone99.flowlauncher.domain.model.LauncherConfig
import dev.noyzone99.flowlauncher.ui.theme.FlowTheme

val LocalServices = staticCompositionLocalOf<LauncherServices> { error("Services not provided") }
val LocalCatalog = compositionLocalOf<Catalog> { error("Catalog not provided") }
val LocalHaptics = staticCompositionLocalOf<Haptics> { error("Haptics not provided") }

/** Discrete feedback with the constants of the system, silent when disabled in the settings. */
@Stable
class Haptics(private val view: View, private val enabled: () -> Boolean) {
    /** Passing from one element to the next. */
    fun tick() = perform(HapticFeedbackConstants.CLOCK_TICK)

    /** Level opened, drop target reached. */
    fun step() = perform(
        if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
        else HapticFeedbackConstants.CONTEXT_CLICK,
    )

    fun confirm() = perform(HapticFeedbackConstants.CONFIRM)
    fun reject() = perform(HapticFeedbackConstants.REJECT)
    fun longPress() = perform(HapticFeedbackConstants.LONG_PRESS)

    private fun perform(constant: Int) {
        if (enabled()) view.performHapticFeedback(constant)
    }
}

/** Theme and shared data of every window. The content waits until configuration and apps are loaded. */
@Composable
fun LauncherEnvironment(services: LauncherServices, content: @Composable (LauncherConfig) -> Unit) {
    val config by services.store.config.collectAsStateWithLifecycle()
    val catalog by services.catalog.catalog.collectAsStateWithLifecycle()
    val view = LocalView.current
    val haptics = remember(view, services) {
        Haptics(view) { services.store.config.value?.preferences?.haptics != false }
    }
    val current = config ?: return
    val apps = catalog ?: return
    if (!current.seeded) return
    CompositionLocalProvider(
        LocalServices provides services,
        LocalCatalog provides apps,
        LocalHaptics provides haptics,
    ) {
        FlowTheme(current.preferences) { content(current) }
    }
}

fun Rect.toAndroid() = android.graphics.Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt())
