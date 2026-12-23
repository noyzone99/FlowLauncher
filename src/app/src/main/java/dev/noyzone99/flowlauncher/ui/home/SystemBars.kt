package dev.noyzone99.flowlauncher.ui.home

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.noyzone99.flowlauncher.ui.theme.LocalWallpaperPalette

/** The system icons contrast with the wallpaper on the Home, with the theme over the other surfaces. */
@Composable
fun SystemBarsAppearance(covered: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    val content = if (covered) MaterialTheme.colorScheme.onSurface else LocalWallpaperPalette.current.content
    val darkIcons = content.luminance() < 0.5f
    LaunchedEffect(window, darkIcons) {
        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkIcons
        }
    }
}
