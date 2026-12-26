package dev.noyzone99.flowlauncher.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.noyzone99.flowlauncher.ui.common.SystemBars
import dev.noyzone99.flowlauncher.ui.theme.LocalWallpaperPalette

/** The system icons contrast with the wallpaper on the Home, with the [panel] when it is [covered] by one. */
@Composable
fun SystemBarsAppearance(covered: Boolean, panel: Color) {
    val content = if (covered) panel else LocalWallpaperPalette.current.content
    SystemBars(darkIcons = content.luminance() < 0.5f)
}
