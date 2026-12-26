package dev.noyzone99.flowlauncher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import dev.noyzone99.flowlauncher.domain.model.LauncherPreferences

/** Behind the texts drawn on a translucent panel, transparent where it is not needed. */
val LocalPanelShadow = staticCompositionLocalOf { Color.Transparent }

/** Colors of the full screen panels, which let the wallpaper through as much as [opacity] says. */
@Immutable
data class PanelColors(val scheme: ColorScheme, val shadow: Color, val opacity: Float)

@Composable
fun rememberPanelColors(preferences: LauncherPreferences): PanelColors {
    val dark = isDarkTheme(preferences.themeMode)
    val theme = rememberScheme(preferences, dark)
    val opposite = rememberScheme(preferences, !dark)
    val wallpaper = LocalWallpaperTones.current
    val opacity = preferences.backdropOpacity
    return remember(theme, opposite, wallpaper, opacity) { panelColors(theme, opposite, opacity, wallpaper) }
}

@Composable
fun PanelTheme(colors: PanelColors, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors.scheme) {
        CompositionLocalProvider(
            LocalContentColor provides colors.scheme.onSurface,
            LocalPanelShadow provides colors.shadow,
            content = content,
        )
    }
}

/**
 * The [theme] stays as long as its texts stand out on what is seen through the panel. Otherwise the
 * whole panel takes the [opposite] one, and the weaker colors get closer to the one of the texts. No
 * text stands out on both black and white: over such a wallpaper the panel covers a little more.
 */
internal fun panelColors(theme: ColorScheme, opposite: ColorScheme, chosen: Float, wallpaper: List<WallpaperTone>): PanelColors {
    if (chosen >= 1f || wallpaper.isEmpty()) return PanelColors(theme, Color.Transparent, 1f)
    fun ColorScheme.behind(opacity: Float) = wallpaper.map { WallpaperTone(surfaceContainer.copy(alpha = opacity).compositeOver(it.color), it.share) }
    fun ColorScheme.legibility() =
        behind(chosen).map { (color, share) -> contrast(onSurface, color).coerceAtMost(COMFORTABLE) * share }.sum()
    val scheme = if (theme.legibility() >= opposite.legibility()) theme else opposite
    val light = scheme.onSurface.luminance() > 0.5f
    val extreme = if (light) Color.White else Color.Black
    val opacity = generateSequence(chosen) { it + 0.02f }.takeWhile { it < 1f }
        .firstOrNull { opacity -> extreme.standsOut(scheme.behind(opacity), READABLE) } ?: 1f
    val behind = scheme.behind(opacity)
    val text = scheme.onSurface.towards(extreme, behind, COMFORTABLE)
    return PanelColors(
        scheme.copy(
            onSurface = text,
            onSurfaceVariant = scheme.onSurfaceVariant.towards(text, behind, TEXT),
            primary = scheme.primary.towards(text, behind, TEXT),
            outlineVariant = text.copy(alpha = 0.32f),
        ),
        shadow = (if (light) Color.Black else Color.White).copy(alpha = (1f - opacity) * 0.7f),
        opacity = opacity,
    )
}

/** Whether it reaches the [ratio] almost everywhere: a few pixels do not count. */
private fun Color.standsOut(backgrounds: List<WallpaperTone>, ratio: Float): Boolean =
    backgrounds.filter { contrast(this, it.color) < ratio }.map { it.share }.sum() <= NEGLIGIBLE

/** The closest color to this one that stands out on the [backgrounds], or [strongest]. */
private fun Color.towards(strongest: Color, backgrounds: List<WallpaperTone>, ratio: Float): Color =
    (0 until STEPS).map { lerp(this, strongest, it / STEPS.toFloat()) }.firstOrNull { it.standsOut(backgrounds, ratio) } ?: strongest

/** Contrast ratio of the WCAG, from 1 to 21. */
internal fun contrast(first: Color, second: Color): Float {
    val a = first.luminance() + 0.05f
    val b = second.luminance() + 0.05f
    return maxOf(a, b) / minOf(a, b)
}

private const val STEPS = 10
private const val NEGLIGIBLE = 0.05f

/** Required by the WCAG for the texts, at levels AAA and AA. */
private const val COMFORTABLE = 7f
private const val TEXT = 4.5f

/** The least for the panel to keep the opacity chosen by the user, with the help of the shadow. */
private const val READABLE = 3.5f
