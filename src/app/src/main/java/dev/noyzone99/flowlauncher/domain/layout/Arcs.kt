package dev.noyzone99.flowlauncher.domain.layout

import androidx.compose.ui.geometry.Offset
import dev.noyzone99.flowlauncher.domain.gesture.toRad
import dev.noyzone99.flowlauncher.domain.model.Hand
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Cubic Bézier that leaves a little more upwards than its end is, then bends to it like a branch. */
data class FlowCurve(val start: Offset, val control1: Offset, val control2: Offset, val end: Offset) {
    fun at(t: Float): Offset {
        val u = 1f - t
        return start * (u * u * u) + control1 * (3f * u * u * t) + control2 * (3f * u * t * t) + end * (t * t * t)
    }

    /** Direction at [t], with the length of the derivative. */
    fun direction(t: Float): Offset {
        val u = 1f - t
        return ((control1 - start) * (u * u) + (control2 - control1) * (2f * u * t) + (end - control2) * (t * t)) * 3f
    }

    companion object {
        const val ROOT_LIFT = 0.3f

        /** [lift] goes from 0, a straight line, to 1, a vertical start. */
        fun between(start: Offset, end: Offset, lift: Float = ROOT_LIFT): FlowCurve {
            val chord = end - start
            val angle = atan2(chord.y, chord.x)
            // Shortest turn from the chord to the vertical.
            var turn = -PI.toFloat() / 2f - angle
            if (turn < -PI) turn += 2f * PI.toFloat()
            val reach = chord.getDistance() * 0.36f
            fun towards(direction: Float) = Offset(cos(direction), sin(direction)) * reach
            return FlowCurve(start, start + towards(angle + turn * lift), end - towards(angle - turn * lift * 0.6f), end)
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

    /**
     * Fan split in two arcs, one [row] above the other, with the siblings alternating between them:
     * the order across the display stays the same. The one closest to the hand is on the higher arc.
     */
    fun staggered(count: Int, width: Float, top: Float, bottom: Float, hand: Hand, margin: Float, row: Float): List<Offset> =
        fan(count, width, top + row, bottom, hand, margin).alternated(hand, row)

    /** Like [staggered], but gentler and with the same horizontal [step] everywhere: it holds the most elements. */
    fun packed(count: Int, step: Float, top: Float, bottom: Float, hand: Hand, margin: Float, row: Float): List<Offset> =
        List(count) { index ->
            val away = (if (hand == Hand.Right) count - 1 - index else index) / (count - 1f)
            Offset(margin + step * index, top + row + (bottom - top - row) * away * away)
        }.alternated(hand, row)

    private fun List<Offset>.alternated(hand: Hand, row: Float) = mapIndexed { index, center ->
        val fromHand = if (hand == Hand.Right) lastIndex - index else index
        if (fromHand % 2 == 0) center - Offset(0f, row) else center
    }

    private const val SAMPLES = 160
}
