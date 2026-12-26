package dev.noyzone99.flowlauncher.domain.gesture

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.hypot

enum class HomeIntent { Undecided, Flow, Drawer, Shade, None }

/**
 * Decides who owns a touch that started on the Home. The geometry relative to the corner opens
 * the Flow, any other upward movement pulls the app list and a downward one the notifications.
 */
object HomeArbiter {
    fun classify(
        profile: GestureProfile,
        corner: GestureCorner,
        start: Offset,
        current: Offset,
        flowAllowed: Boolean,
    ): HomeIntent {
        val dx = current.x - start.x
        val dy = current.y - start.y
        val distance = hypot(dx, dy)
        if (distance < profile.intent) return HomeIntent.Undecided

        val from = corner.polar(start)
        val to = corner.polar(current)
        val radial = to.radius - from.radius
        val tangent = abs(from.tangentialTo(to))
        val nearCorner = from.radius < profile.intent * 2f
        if (flowAllowed && profile.contains(from) && radial >= profile.intent &&
            (radial >= tangent * profile.radialRatio || nearCorner)
        ) {
            return HomeIntent.Flow
        }
        // Give a radial movement the time to show itself before handing the touch to the drawer.
        val evidence = if (flowAllowed && profile.contains(from)) profile.intent * 2f else profile.intent * 1.25f
        if (distance < evidence) return HomeIntent.Undecided
        return when {
            abs(dy) <= abs(dx) * 1.3f -> HomeIntent.None
            dy < 0 -> HomeIntent.Drawer
            else -> HomeIntent.Shade
        }
    }
}
