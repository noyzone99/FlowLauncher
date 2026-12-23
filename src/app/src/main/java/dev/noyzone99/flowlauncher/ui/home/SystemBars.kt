package dev.noyzone99.flowlauncher.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance
import dev.noyzone99.flowlauncher.ui.common.SystemBars
import dev.noyzone99.flowlauncher.ui.theme.LocalWallpaperPalette

/** The system icons contrast with the wallpaper on the Home, with the theme over the other surfaces. */
@Composable
fun SystemBarsAppearance(covered: Boolean) {
    val content = if (covered) MaterialTheme.colorScheme.onSurface else LocalWallpaperPalette.current.content
    SystemBars(darkIcons = content.luminance() < 0.5f)
}
