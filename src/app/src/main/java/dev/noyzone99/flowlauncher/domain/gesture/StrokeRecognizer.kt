package dev.noyzone99.flowlauncher.domain.gesture

import kotlin.math.abs
import kotlin.math.hypot

sealed interface StrokeEvent {
    /** Movement along the arc; [travel] is the signed length since the previous event. */
    data class Turn(val travel: Float) : StrokeEvent

    /**
     * Movement towards (+1) or away from (-1) the outside. Progress is reversible until [committed].
     * [ready] means a deferred stroke is complete but still waits for the finger to lift.
     */
    data class Radial(
        val direction: Int,
        val progress: Float,
        val committed: Boolean = false,
        val cancelled: Boolean = false,
        val ready: Boolean = false,
    ) : StrokeEvent

    /** Recognized movement without a meaning in the current state. */
    data object Idle : StrokeEvent
}

/**
 * Splits one continuous touch into arc and radial strokes. The meaning depends only on the shape
 * of the movement, never on distinct touch zones. Changing from turning to entering needs extra
 * evidence, and a completed stroke locks its direction until the finger turns or reverses.
 */
class StrokeRecognizer(private val profile: GestureProfile, start: PolarPoint) {
    private class Pending(val direction: Int, val base: Float, val stroke: Float, val deferred: Boolean) {
        fun progress(radius: Float) = (direction * (radius - base) / stroke).coerceIn(0f, 1f)
    }

    private enum class Last { None, Turn, Radial }

    private var reference = start
    private var pending: Pending? = null
    private var lock = 0
    private var last = Last.None

    fun advance(
        point: PolarPoint,
        home: Boolean,
        canEnter: Boolean,
        deferOutward: Boolean,
    ): StrokeEvent? {
        pending?.let { return advancePending(it, point) }

        val radial = point.radius - reference.radius
        val tangent = reference.tangentialTo(point)
        val absRadial = abs(radial)
        val absTangent = abs(tangent)
        val direction = if (radial > 0) 1 else -1
        val stroke = profile.strokeFrom(reference.radius, direction)

        val radialIntent = if (last == Last.Turn) maxOf(profile.intent + 2f, stroke * 0.18f) else profile.intent
        val dominance = if (last == Last.Turn) maxOf(1.45f, profile.radialRatio) else profile.radialRatio
        // Next to the corner the angle is unstable, so the direction alone tells the intention.
        val fromCorner = home && reference.radius < profile.intent * 2f && radial > 0
        val isRadial = absRadial >= radialIntent && (absRadial >= absTangent * dominance || fromCorner)
        var isTurn = absTangent >= profile.intent && absTangent >= absRadial * profile.turnRatio

        if (!isRadial && !isTurn) {
            // A long diagonal is safer as a selection than as an unwanted opening.
            if (!home && absTangent >= profile.intent * 2f && absTangent >= absRadial * 0.85f) {
                isTurn = true
            } else {
                if (hypot(absRadial, absTangent) > maxOf(profile.stroke, 30f) * 1.3f) reference = point
                return null
            }
        }

        val base = reference.radius
        reference = point
        if (isTurn && !isRadial) {
            if (home) return StrokeEvent.Idle
            lock = 0
            last = Last.Turn
            return StrokeEvent.Turn(tangent)
        }
        if (lock != 0 && direction != lock) lock = 0
        if (lock == direction || (home && direction < 0)) return StrokeEvent.Idle
        last = Last.Radial
        if (direction > 0 && !canEnter) return StrokeEvent.Idle

        val next = Pending(direction, base, stroke, deferred = direction > 0 && deferOutward)
        pending = next
        return advancePending(next, point)
    }

    /** Ends the touch. Only a deferred stroke that is still complete is committed. */
    fun release(point: PolarPoint, cancelled: Boolean): StrokeEvent.Radial? {
        val stroke = pending ?: return null
        pending = null
        val progress = if (cancelled) 0f else stroke.progress(point.radius)
        val commit = stroke.deferred && progress >= 1f
        return StrokeEvent.Radial(stroke.direction, progress, committed = commit, cancelled = !commit)
    }

    private fun advancePending(stroke: Pending, point: PolarPoint): StrokeEvent.Radial {
        val progress = stroke.progress(point.radius)
        if (progress >= 1f && !stroke.deferred) {
            pending = null
            reference = point
            lock = stroke.direction
            last = Last.Radial
            return StrokeEvent.Radial(stroke.direction, 1f, committed = true)
        }
        if (progress <= 0f) {
            pending = null
            reference = point
            lock = 0
            last = Last.None
            return StrokeEvent.Radial(stroke.direction, 0f, cancelled = true)
        }
        return StrokeEvent.Radial(stroke.direction, progress, ready = stroke.deferred && progress >= 1f)
    }
}
