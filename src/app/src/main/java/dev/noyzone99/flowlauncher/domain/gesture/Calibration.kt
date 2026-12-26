package dev.noyzone99.flowlauncher.domain.gesture

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

const val MAX_CALIBRATION_SAMPLES = 10

/** [Reach] is a wide arc with the thumb stretched: it places the arcs of the Home, not the profile of the gestures. */
enum class CalibrationGesture { Outward, Turn, Inward, Tap, Reach }

data class TracePoint(val position: Offset, val timeMillis: Long)

/** Properties of a single recorded gesture. Each gesture weighs the same, however densely sampled. */
data class GestureSample(
    val radial: Float,
    val tangent: Float,
    val jitter: Float,
    val angleLow: Float,
    val angleHigh: Float,
    val maxRadius: Float,
    /** Radius at which the gesture spent half of its points. */
    val radius: Float,
    val durationMillis: Float,
) {
    fun matches(gesture: CalibrationGesture): Boolean = when (gesture) {
        CalibrationGesture.Outward -> radial >= 16f && radial >= tangent * 0.75f
        CalibrationGesture.Inward -> -radial >= 16f && -radial >= tangent * 0.75f
        CalibrationGesture.Turn ->
            angleHigh - angleLow >= 12f && tangent >= 22f && tangent >= abs(radial) * 0.8f
        CalibrationGesture.Tap -> jitter <= 14f && durationMillis < 700f
        CalibrationGesture.Reach -> angleHigh - angleLow >= 30f && radius >= 110f && tangent >= abs(radial)
    }
}

object Calibration {

    fun measure(trace: List<TracePoint>, corner: GestureCorner): GestureSample? {
        if (trace.isEmpty()) return null
        val polar = trace.map { corner.polar(it.position) }
        val start = trace.first().position
        return GestureSample(
            radial = polar.last().radius - polar.first().radius,
            tangent = polar.zipWithNext { a, b -> abs(a.tangentialTo(b)) }.sum(),
            jitter = trace.maxOf { hypot(it.position.x - start.x, it.position.y - start.y) },
            angleLow = polar.minOf { it.angle } - corner.minAngle,
            angleHigh = polar.maxOf { it.angle } - corner.minAngle,
            maxRadius = polar.maxOf { it.radius },
            radius = polar.map { it.radius }.sorted()[polar.size / 2],
            durationMillis = (trace.last().timeMillis - trace.first().timeMillis).toFloat(),
        )
    }

    /**
     * Builds a profile from the mean of each gesture. The missing ones keep what [current] knows about
     * them, and without it there is no profile.
     */
    fun learn(
        samples: Map<CalibrationGesture, List<GestureSample>>,
        width: Float,
        height: Float,
        density: Float,
        current: GestureProfile? = null,
    ): GestureProfile? {
        val outward = mean(CalibrationGesture.Outward, samples)
        val inward = mean(CalibrationGesture.Inward, samples)
        val turn = mean(CalibrationGesture.Turn, samples)
        val tap = mean(CalibrationGesture.Tap, samples)
        if (outward == null || inward == null || turn == null || tap == null) {
            return current?.adaptedTo(width, height, density)?.updated(outward, inward, turn, tap)?.adaptedTo(width, height, density)
        }

        val stroke = maxOf(14f, minOf(outward.radial, -inward.radial) * STROKE_SHARE)
        val reach = maxOf(outward.maxRadius, inward.maxRadius, turn.maxRadius, tap.maxRadius)
        val purity = minOf(
            outward.radial / maxOf(1f, outward.tangent),
            -inward.radial / maxOf(1f, inward.tangent),
        )
        val drift = abs(turn.radial) / maxOf(1f, turn.tangent)
        return GestureProfile(
            areaRadius = ceil(reach + maxOf(12f, stroke * 0.24f)),
            stroke = stroke,
            turnTravel = travel(turn),
            angleLow = low(turn),
            angleHigh = high(turn),
            intent = intent(stroke),
            tapSlop = slop(tap),
            radialRatio = minOf(purity * 0.87f, 1.28f + drift * 0.55f).coerceIn(1.08f, 1.75f),
            density = density,
        ).adaptedTo(width, height, density)
    }

    private const val STROKE_SHARE = 0.72f
    private fun travel(turn: GestureSample) = maxOf(28f, turn.tangent * 0.80f)
    private fun low(turn: GestureSample) = floor(turn.angleLow - 3f)
    private fun high(turn: GestureSample) = ceil(turn.angleHigh + 3f)
    private fun intent(stroke: Float) = (stroke * 0.13f).coerceIn(5f, 12f)
    private fun slop(tap: GestureSample) = (tap.jitter + 5f).coerceIn(6f, 14f)

    /** The new gestures replace their own part, without taking away the room that the others need. */
    private fun GestureProfile.updated(outward: GestureSample?, inward: GestureSample?, turn: GestureSample?, tap: GestureSample?): GestureProfile {
        val strokes = listOfNotNull(outward?.radial, inward?.radial?.let { -it }).map { it * STROKE_SHARE }
        val newStroke = if (strokes.isEmpty()) stroke else maxOf(14f, if (strokes.size == 2) strokes.min() else minOf(strokes.single(), stroke))
        val reach = listOfNotNull(outward, inward, turn, tap).maxOfOrNull { it.maxRadius }?.let { ceil(it + maxOf(12f, newStroke * 0.24f)) }
        return copy(
            areaRadius = maxOf(areaRadius, reach ?: 0f),
            stroke = newStroke,
            turnTravel = turn?.let(::travel) ?: turnTravel,
            angleLow = turn?.let(::low) ?: angleLow,
            angleHigh = turn?.let(::high) ?: angleHigh,
            intent = if (strokes.isEmpty()) intent else intent(newStroke),
            tapSlop = tap?.let(::slop) ?: tapSlop,
        )
    }

    /** Mean distance from the corner of the arcs traced with the thumb stretched, or null without any. */
    fun reach(samples: Map<CalibrationGesture, List<GestureSample>>): Float? = mean(CalibrationGesture.Reach, samples)?.radius

    private fun mean(
        gesture: CalibrationGesture,
        samples: Map<CalibrationGesture, List<GestureSample>>,
    ): GestureSample? {
        val valid = samples[gesture].orEmpty().filter { it.matches(gesture) }.take(MAX_CALIBRATION_SAMPLES)
        if (valid.isEmpty()) return null
        fun average(value: (GestureSample) -> Float) = valid.map(value).average().toFloat()
        return GestureSample(
            radial = average { it.radial },
            tangent = average { it.tangent },
            jitter = average { it.jitter },
            angleLow = average { it.angleLow },
            angleHigh = average { it.angleHigh },
            maxRadius = average { it.maxRadius },
            radius = average { it.radius },
            durationMillis = average { it.durationMillis },
        )
    }
}
