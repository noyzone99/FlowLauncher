package dev.noyzone99.flowlauncher.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import dev.noyzone99.flowlauncher.ui.theme.PanelColors
import dev.noyzone99.flowlauncher.ui.theme.WallpaperTone
import dev.noyzone99.flowlauncher.ui.theme.contrast
import dev.noyzone99.flowlauncher.ui.theme.panelColors
import dev.noyzone99.flowlauncher.ui.theme.readTones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelColorsTest {
    private val light = lightColorScheme()
    private val dark = darkColorScheme()
    private val night = listOf(WallpaperTone(Color(0xFF0B1020), 0.7f), WallpaperTone(Color(0xFF3A2350), 0.3f))
    private val snow = listOf(WallpaperTone(Color(0xFFF4EFE6), 0.8f), WallpaperTone(Color(0xFFFFD9C9), 0.2f))
    private val chess = listOf(WallpaperTone(Color.White, 0.5f), WallpaperTone(Color.Black, 0.5f))

    private fun PanelColors.worst(wallpaper: List<WallpaperTone>, content: Color = scheme.onSurface) =
        wallpaper.minOf { contrast(content, scheme.surfaceContainer.copy(alpha = opacity).compositeOver(it.color)) }

    @Test
    fun theThemeFollowsTheWallpaperWhenItShows() {
        assertTrue(panelColors(light, dark, 0.2f, night).scheme.onSurface.luminance() > 0.5f)
        assertTrue(panelColors(dark, light, 0.2f, snow).scheme.onSurface.luminance() < 0.5f)
    }

    @Test
    fun theThemeStaysWhenItCanBeRead() {
        assertEquals(light.surfaceContainer, panelColors(light, dark, 0.9f, night).scheme.surfaceContainer)
        assertEquals(dark.surfaceContainer, panelColors(dark, light, 0.9f, snow).scheme.surfaceContainer)
        assertEquals(PanelColors(light, Color.Transparent, 1f), panelColors(light, dark, 1f, night))
    }

    @Test
    fun everyTextStandsOutAtAnyOpacity() {
        for (theme in listOf(light to dark, dark to light)) for (step in 4..19) for (wallpaper in listOf(night, snow)) {
            val panel = panelColors(theme.first, theme.second, step / 20f, wallpaper)
            assertEquals(step / 20f, panel.opacity, 0.001f)
            assertTrue(panel.worst(wallpaper) >= 7f)
            assertTrue(panel.worst(wallpaper, panel.scheme.onSurfaceVariant) >= 4.5f)
            assertTrue(panel.worst(wallpaper, panel.scheme.primary) >= 4.5f)
        }
    }

    @Test
    fun blackAndWhiteTogetherAreCoveredJustEnough() {
        val panel = panelColors(light, dark, 0.2f, chess)
        assertTrue(panel.opacity in 0.3f..0.6f)
        assertTrue(panel.worst(chess) >= 3.5f)
    }

    @Test
    fun wallpaperColorsAreReadOnlyInTheKnownFormat() {
        val white = Color.White.toArgb()
        val black = Color.Black.toArgb()
        val red = Color.Red.toArgb()
        val values = listOf(2, red, black, 3, red, 10, white, 60, black, 30, 6)
        assertEquals(
            listOf(WallpaperTone(Color.Red, 0.1f), WallpaperTone(Color.White, 0.6f), WallpaperTone(Color.Black, 0.3f)),
            readTones(values, red, 6),
        )
        assertNull(readTones(values, white, 6))
        assertNull(readTones(values, red, 5))
        assertNull(readTones(values.dropLast(2), red, 6))
        assertNull(readTones(listOf(200, red), red, 6))
        assertNull(readTones(emptyList(), red, 6))
    }
}
