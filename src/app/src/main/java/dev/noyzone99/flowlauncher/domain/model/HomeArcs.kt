package dev.noyzone99.flowlauncher.domain.model

import kotlinx.serialization.Serializable

/**
 * Radii of the two arcs that hold the favorites and the apps of the folders, as fractions of the
 * widest one that fits the display. They are learned from the reach of the thumb or set by hand.
 */
@Serializable
data class HomeArcs(val inner: Float = 0.55f, val outer: Float = 1f) {
    val isValid: Boolean get() = inner > 0f && inner < outer && outer <= 1f
}
