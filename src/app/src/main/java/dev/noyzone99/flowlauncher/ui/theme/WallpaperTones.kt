package dev.noyzone99.flowlauncher.ui.theme

import android.app.WallpaperColors
import android.os.Parcel
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Color of the wallpaper with the [share] of it that has it, from 0 to 1. */
@Immutable
data class WallpaperTone(val color: Color, val share: Float)

/** Some live wallpapers tell nothing: they are supposed to be dark. */
val UnknownWallpaper = listOf(WallpaperTone(Color.Black, 1f))

val LocalWallpaperTones = staticCompositionLocalOf { UnknownWallpaper }

/**
 * Every color of the wallpaper. The three main ones are not enough to know what can be read on it,
 * because the system chooses them among the vivid ones, leaving out black, white and grey.
 */
fun WallpaperColors?.tones(): List<WallpaperTone> = if (this == null) UnknownWallpaper else allTones() ?: mainTones()

/** The complete list has no getter, but it is part of the parcel. */
private fun WallpaperColors.allTones(): List<WallpaperTone>? {
    val parcel = Parcel.obtain()
    return try {
        writeToParcel(parcel, 0)
        parcel.setDataPosition(0)
        readTones(List(parcel.dataAvail() / Int.SIZE_BYTES) { parcel.readInt() }, primaryColor.toArgb(), colorHints)
    } finally {
        parcel.recycle()
    }
}

/**
 * The main colors and all of them with their pixels, each list after its size, then the hints.
 * Null if the [values] are not in this format.
 */
internal fun readTones(values: List<Int>, primary: Int, hints: Int): List<WallpaperTone>? {
    val main = values.firstOrNull() ?: return null
    val count = values.getOrNull(main + 1) ?: return null
    if (main < 1 || count < 1 || values[1] != primary || values.size.toLong() != main + 3L + count * 2L || values.last() != hints) return null
    val population = values.subList(main + 2, values.size - 1).chunked(2).filter { it[1] > 0 }
    val total = population.sumOf { it[1].toLong() }.toFloat()
    return population.map { (color, pixels) -> WallpaperTone(Color(color), pixels / total) }.ifEmpty { null }
}

/** The hints do take the greys into account, so they weigh as much as the colors. */
private fun WallpaperColors.mainTones(): List<WallpaperTone> {
    val colors = listOfNotNull(primaryColor, secondaryColor, tertiaryColor).map { Color(it.toArgb()) }
    val base = when {
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 -> Color.White
        colorHints and WallpaperColors.HINT_SUPPORTS_DARK_THEME != 0 -> Color.Black
        else -> Color.Gray
    }
    return colors.map { WallpaperTone(it, 0.5f / colors.size) } + WallpaperTone(base, 0.5f)
}
