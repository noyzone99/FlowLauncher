package dev.noyzone99.flowlauncher.domain.gesture

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

const val MAX_CALIBRATION_SAMPLES = 10

enum class CalibrationGesture { Outward, Turn, Inward, Tap }

data class TracePoint(val position: Offset, val timeMillis: Long)

/** Properties of a single recorded gesture. Each gesture weighs the same, however densely sampled. */
data class GestureSample(
    val radial: Float,
    val tangent: Float,
    val jitter: Float,
    val angleLow: Float,
    val angleHigh: Float,
    val maxRadius: Float,
    val durationMillis: Float,
) {
    fun matches(gesture: CalibrationGesture): Boolean = when (gesture) {
        CalibrationGesture.Outward -> radial >= 16f && radial >= tangent * 0.75f
        CalibrationGesture.Inward -> -radial >= 16f && -radial >= tangent * 0.75f
        CalibrationGesture.Turn ->
            angleHigh - angleLow >= 12f && tangent >= 22f && tangent >= abs(radial) * 0.8f
        CalibrationGesture.Tap -> jitter <= 14f && durationMillis < 700f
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
            durationMillis = (trace.last().timeMillis - trace.first().timeMillis).toFloat(),
        )
    }

    /** Builds a profile from the mean of each gesture, or null while one of them is missing. */
    fun learn(
        samples: Map<CalibrationGesture, List<GestureSample>>,
        width: Float,
        height: Float,
        density: Float,
    ): GestureProfile? {
        val outward = mean(CalibrationGesture.Outward, samples) ?: return null
        val inward = mean(CalibrationGesture.Inward, samples) ?: return null
        val turn = mean(CalibrationGesture.Turn, samples) ?: return null
        val tap = mean(CalibrationGesture.Tap, samples) ?: return null

        val stroke = maxOf(14f, minOf(outward.radial, -inward.radial) * 0.72f)
        val reach = maxOf(outward.maxRadius, inward.maxRadius, turn.maxRadius, tap.maxRadius)
        val purity = minOf(
            outward.radial / maxOf(1f, outward.tangent),
            -inward.radial / maxOf(1f, inward.tangent),
        )
        val drift = abs(turn.radial) / maxOf(1f, turn.tangent)
        return GestureProfile(
            areaRadius = ceil(reach + maxOf(12f, stroke * 0.24f)),
            stroke = stroke,
            turnTravel = maxOf(28f, turn.tangent * 0.80f),
            angleLow = floor(turn.angleLow - 3f),
            angleHigh = ceil(turn.angleHigh + 3f),
            intent = (stroke * 0.13f).coerceIn(5f, 12f),
            tapSlop = (tap.jitter + 5f).coerceIn(6f, 14f),
            radialRatio = minOf(purity * 0.87f, 1.28f + drift * 0.55f).coerceIn(1.08f, 1.75f),
            density = density,
        ).adaptedTo(width, height, density)
    }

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
            durationMillis = average { it.durationMillis },
        )
    }
}
