package dev.noyzone99.flowlauncher.ui.common

import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import dev.noyzone99.flowlauncher.domain.model.Hand

/** Height the system lets an app exclude from the back gesture on each side. */
private const val MAX_EXCLUSION = 200f
private const val EXCLUSION_WIDTH = 48f

/**
 * Keeps the back gesture away from the corner of the thumb only. [bottom], in dp, is the lower
 * edge of the usable area; everything else is left to the navigation of the system.
 */
@Composable
fun Modifier.dominantEdgeExclusion(hand: Hand, bottom: Float): Modifier {
    val density = LocalDensity.current.density
    return systemGestureExclusion { coordinates ->
        val width = coordinates.size.width.toFloat()
        val side = EXCLUSION_WIDTH * density
        Rect(
            left = if (hand == Hand.Right) width - side else 0f,
            top = (bottom - MAX_EXCLUSION) * density,
            right = if (hand == Hand.Right) width else side,
            bottom = bottom * density,
        )
    }
}
