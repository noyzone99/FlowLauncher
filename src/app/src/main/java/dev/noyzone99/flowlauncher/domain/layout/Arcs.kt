package dev.noyzone99.flowlauncher.domain.layout

import androidx.compose.ui.geometry.Offset
import dev.noyzone99.flowlauncher.domain.gesture.toRad
import dev.noyzone99.flowlauncher.domain.model.Hand
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Cubic Bézier with vertical tangents at both ends, so connections never show an elbow. */
data class FlowCurve(val start: Offset, val control1: Offset, val control2: Offset, val end: Offset) {
    companion object {
        fun between(start: Offset, end: Offset): FlowCurve {
            val dy = end.y - start.y
            return FlowCurve(
                start,
                Offset(start.x, start.y + dy * 0.57f),
                Offset(end.x, end.y - dy * 0.48f),
                end,
            )
        }
    }
}

object Arcs {
    /** Points at equal distances along a curve, not at equal angles, so icons never crowd at the ends. */
    fun evenlySpaced(count: Int, curve: (Float) -> Offset): List<Offset> {
        if (count < 1) return emptyList()
        val samples = List(SAMPLES + 1) { curve(it / SAMPLES.toFloat()) }
        val lengths = samples.zipWithNext { a, b -> (b - a).getDistance() }.runningFold(0f, Float::plus)
        return List(count) { index ->
            val target = lengths.last() * if (count == 1) 0.5f else index / (count - 1f)
            val next = lengths.indexOfFirst { it >= target }.coerceIn(1, SAMPLES)
            val span = maxOf(1e-4f, lengths[next] - lengths[next - 1])
            samples[next - 1] + (samples[next] - samples[next - 1]) * ((target - lengths[next - 1]) / span)
        }
    }

    /** Quarter ellipse around the origin, x and y growing away from it, between two angles. */
    fun quarter(count: Int, radiusX: Float, radiusY: Float, from: Float, to: Float): List<Offset> =
        evenlySpaced(count) { t ->
            val angle = (from + (to - from) * t).toRad()
            Offset(radiusX * cos(angle), radiusY * sin(angle))
        }

    /**
     * Fan of siblings across the display. Items go left to right; the ones on the dominant side
     * are the highest, and the others descend along the arc.
     */
    fun fan(count: Int, width: Float, top: Float, bottom: Float, hand: Hand, margin: Float): List<Offset> {
        val near = maxOf(margin, width * 0.16f)
        val far = maxOf(margin, width * 0.085f)
        val left = if (hand == Hand.Right) far else near
        val right = if (hand == Hand.Right) near else far
        val span = width - left - right
        return evenlySpaced(count) { t ->
            val angle = t * PI.toFloat() / 2f
            if (hand == Hand.Right) {
                Offset(left + span * (1 - cos(angle)), bottom - (bottom - top) * sin(angle))
            } else {
                Offset(left + span * sin(angle), bottom - (bottom - top) * cos(angle))
            }
        }
    }

    private const val SAMPLES = 160
}
