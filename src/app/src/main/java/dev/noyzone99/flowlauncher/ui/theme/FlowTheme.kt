package dev.noyzone99.flowlauncher.ui.theme

import android.app.UiModeManager
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import dev.noyzone99.flowlauncher.domain.model.LauncherPreferences
import dev.noyzone99.flowlauncher.domain.model.ThemeMode

/** Colors for contents drawn directly on the wallpaper, whatever the theme of the panels is. */
@Immutable
data class WallpaperPalette(val content: Color, val accent: Color, val shadow: Color)

val LocalWallpaperPalette = staticCompositionLocalOf {
    WallpaperPalette(Color.White, Color.White, Color.Black)
}

/** Whether app icons follow the palette, when the app provides a monochrome layer. */
val LocalThemedIcons = staticCompositionLocalOf { false }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FlowTheme(preferences: LauncherPreferences, content: @Composable () -> Unit) {
    val dark = isDarkTheme(preferences.themeMode)
    val colors = rememberScheme(preferences, dark)
    val wallpaper = rememberWallpaper()
    val darkText = wallpaper.supportsDarkText
    val wallpaperScheme = rememberScheme(preferences, dark = !darkText)
    val palette = remember(wallpaperScheme, darkText) {
        WallpaperPalette(
            content = if (darkText) Color(0xFF1B1C1E) else Color.White,
            accent = wallpaperScheme.primary,
            shadow = if (darkText) Color.White.copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.45f),
        )
    }
    CompositionLocalProvider(
        LocalWallpaperPalette provides palette,
        LocalWallpaperTones provides wallpaper.tones,
        LocalThemedIcons provides preferences.themedIcons,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colors,
            motionScheme = MotionScheme.expressive(),
        ) {
            // Several surfaces draw straight on the window, without a Surface that sets it.
            CompositionLocalProvider(LocalContentColor provides colors.onSurface, content = content)
        }
    }
}

@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

@Composable
internal fun rememberScheme(preferences: LauncherPreferences, dark: Boolean): ColorScheme {
    val context = LocalContext.current
    // The configuration changes together with the system palette.
    val configuration = LocalConfiguration.current
    return remember(context, configuration, preferences.accent, dark) {
        accentScheme(preferences.accent, dark, context.systemContrast())
            ?: if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
}

private fun Context.systemContrast(): Float =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        getSystemService(UiModeManager::class.java).contrast
    } else {
        0f
    }

private data class Wallpaper(val supportsDarkText: Boolean, val tones: List<WallpaperTone>)

private fun WallpaperColors?.read() = Wallpaper(
    supportsDarkText = this != null && colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0,
    tones = tones(),
)

@Composable
private fun rememberWallpaper(): Wallpaper {
    val manager = WallpaperManager.getInstance(LocalContext.current)
    var wallpaper by remember(manager) { mutableStateOf(manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM).read()) }
    DisposableEffect(manager) {
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) wallpaper = colors.read()
        }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.removeOnColorsChangedListener(listener) }
    }
    return wallpaper
}
