package dev.noyzone99.flowlauncher.domain.gesture

import androidx.compose.ui.geometry.Offset
import dev.noyzone99.flowlauncher.domain.model.Hand
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal fun Float.toRad(): Float = this * PI.toFloat() / 180f
internal fun Float.toDeg(): Float = this * 180f / PI.toFloat()

/**
 * Lower corner all gestures are measured from. Angles start from the upward ray and grow
 * clockwise, so for both hands a clockwise arc moves towards the last sibling.
 */
data class GestureCorner(val origin: Offset, val hand: Hand) {
    val minAngle: Float get() = if (hand == Hand.Right) -90f else 0f
    val maxAngle: Float get() = if (hand == Hand.Right) 0f else 90f

    fun polar(point: Offset): PolarPoint {
        val dx = point.x - origin.x
        val up = origin.y - point.y
        val angle = atan2(dx, up).toDeg()
        val clamped = angle.coerceIn(minAngle, maxAngle)
        return PolarPoint(radius = hypot(dx, up), angle = clamped, outside = abs(angle - clamped))
    }

    fun point(radius: Float, angle: Float): Offset =
        Offset(origin.x + sin(angle.toRad()) * radius, origin.y - cos(angle.toRad()) * radius)

    companion object {
        fun of(width: Float, bottom: Float, hand: Hand) =
            GestureCorner(Offset(if (hand == Hand.Right) width else 0f, bottom), hand)
    }
}

/** [outside] is how many degrees the point lies beyond the quarter circle of the hand. */
data class PolarPoint(val radius: Float, val angle: Float, val outside: Float = 0f) {
    /** Signed arc length travelled to reach [other], positive when clockwise. */
    fun tangentialTo(other: PolarPoint): Float =
        (other.angle - angle).toRad() * maxOf(1f, (radius + other.radius) / 2f)
}
