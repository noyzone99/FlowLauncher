package dev.noyzone99.flowlauncher.domain.gesture

import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

const val GESTURE_MODEL_VERSION = 1

/**
 * What the wizard learned about the thumb. Lengths are in dp and refer to [density], so the
 * profile keeps describing the same physical reach when the display size setting changes.
 */
@Serializable
data class GestureProfile(
    val areaRadius: Float,
    val stroke: Float,
    val turnTravel: Float,
    /** Reachable range in degrees, measured from the lower end of the quarter circle. */
    val angleLow: Float = 0f,
    val angleHigh: Float = 90f,
    val intent: Float = 8f,
    val tapSlop: Float = 8f,
    val radialRatio: Float = 1.35f,
    val turnRatio: Float = 1.10f,
    val density: Float = 0f,
    val version: Int = GESTURE_MODEL_VERSION,
) {
    val isValid: Boolean
        get() = version == GESTURE_MODEL_VERSION &&
            listOf(areaRadius, stroke, turnTravel, angleLow, angleHigh, intent, tapSlop, radialRatio, turnRatio, density)
                .all { it.isFinite() } &&
            areaRadius > 0f && stroke > 0f && turnTravel > 0f && angleHigh > angleLow

    fun contains(point: PolarPoint): Boolean = point.outside <= 8f && point.radius <= areaRadius + 2f

    /** Same physical movements on a display of [width] x [height] dp. */
    fun adaptedTo(width: Float, height: Float, density: Float): GestureProfile {
        val scale = if (this.density > 0f && density > 0f) this.density / density else 1f
        return copy(
            areaRadius = areaRadius * scale,
            stroke = stroke * scale,
            turnTravel = turnTravel * scale,
            density = density,
        ).bounded(width, height)
    }

    fun mirrored(): GestureProfile = copy(angleLow = 90f - angleHigh, angleHigh = 90f - angleLow)

    /** Radial travel to complete a stroke. It shrinks when there is little room left in that direction. */
    fun strokeFrom(radius: Float, direction: Int): Float {
        val room = if (direction > 0) maxOf(0f, areaRadius - radius) else radius
        return minOf(stroke, maxOf(minOf(stroke, intent + 5f), room * 0.78f))
    }

    /** Sibling matching the angle of the finger inside the reachable range. */
    fun indexAt(point: PolarPoint, corner: GestureCorner, count: Int): Int {
        if (count < 2) return 0
        val fraction = (point.angle - corner.minAngle - angleLow) / maxOf(20f, angleHigh - angleLow)
        return (fraction.coerceIn(0f, 1f) * (count - 1)).roundToInt()
    }

    private fun bounded(width: Float, height: Float): GestureProfile {
        val area = areaRadius.coerceIn(24f, maxOf(50f, hypot(width, height)))
        var low = angleLow.coerceIn(0f, 70f)
        var high = angleHigh.coerceIn(20f, 90f)
        if (high - low < 20f) {
            low = minOf(low, high - 20f)
            high = maxOf(high, low + 20f)
        }
        return copy(
            areaRadius = area,
            stroke = stroke.coerceIn(12f, maxOf(12f, area * 0.8f)),
            turnTravel = turnTravel.coerceIn(24f, maxOf(24f, area * PI.toFloat() / 2f)),
            angleLow = low,
            angleHigh = high,
            intent = intent.coerceIn(5f, 16f),
            tapSlop = tapSlop.coerceIn(5f, 14f),
            radialRatio = radialRatio.coerceIn(1.08f, 1.85f),
            turnRatio = turnRatio.coerceIn(1.02f, 1.5f),
        )
    }

    companion object {
        /** Reasonable reach for a display when the wizard has not been completed. */
        fun default(width: Float, height: Float, density: Float): GestureProfile = GestureProfile(
            areaRadius = width * 1.02f,
            stroke = width * 0.155f,
            turnTravel = width * 0.29f,
            density = density,
        ).bounded(width, height)
    }
}
