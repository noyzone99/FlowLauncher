package dev.noyzone99.flowlauncher.ui.theme

import android.annotation.SuppressLint
import android.graphics.Bitmap
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.core.graphics.scale
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.QuantizerCelebi
import com.google.android.material.color.utilities.SchemeContent
import com.google.android.material.color.utilities.Score
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Roles extracted from a picture like the system does for its media controls. Null for a grey picture. */
@Composable
fun rememberArtworkScheme(art: Bitmap?, dark: Boolean): State<ColorScheme?> =
    produceState<ColorScheme?>(null, art, dark) {
        value = art?.let { withContext(Dispatchers.Default) { runCatching { artworkScheme(it, dark) }.getOrNull() } }
    }

@SuppressLint("RestrictedApi")
private fun artworkScheme(art: Bitmap, dark: Boolean): ColorScheme? {
    val readable = if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
    val small = readable.scale(SAMPLE, SAMPLE)
    val pixels = IntArray(SAMPLE * SAMPLE).also { small.getPixels(it, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE) }
    val seed = Score.score(QuantizerCelebi.quantize(pixels, COLORS)).first()
    if (seed == NO_COLOR) return null
    return SchemeContent(Hct.fromInt(seed), dark, 0.0).toColorScheme()
}

private const val SAMPLE = 96
private const val COLORS = 128

/** Blue returned by the library when no color is vivid enough. */
private const val NO_COLOR = 0xFF4285F4.toInt()
