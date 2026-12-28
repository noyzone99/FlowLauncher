package dev.noyzone99.flowlauncher.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import dev.noyzone99.flowlauncher.domain.gesture.FlowTarget
import dev.noyzone99.flowlauncher.domain.gesture.HomeArbiter
import dev.noyzone99.flowlauncher.domain.gesture.HomeIntent
import dev.noyzone99.flowlauncher.ui.drawer.DrawerState
import dev.noyzone99.flowlauncher.ui.flow.FlowController

/** Areas of the Home where a touch has a different owner. Points are in dp. */
interface HomeZones {
    /** The hosted widgets keep their own gestures. */
    fun ownedByWidget(point: Offset): Boolean

    /** The lower center belongs to the app list even when it is within reach of the Flow. */
    fun reservedToDrawer(point: Offset): Boolean
}

/**
 * Single recognizer of Home and Flow. It observes touches before the elements below, which keep
 * working until the movement proves to be a gesture of the launcher; then they are cancelled.
 * Without [onSwipeDown] a downward movement is left to the elements. With [holdable] so is a long
 * press on an element of the open Flow, which otherwise means nothing.
 */
@Composable
fun Modifier.launcherGestures(
    flow: FlowController,
    drawer: DrawerState?,
    zones: HomeZones?,
    enabled: Boolean,
    holdable: Boolean = false,
    onSwipeDown: (() -> Unit)? = null,
): Modifier {
    val isEnabled by rememberUpdatedState(enabled)
    val isHoldable by rememberUpdatedState(holdable)
    val currentZones by rememberUpdatedState(zones)
    val swipeDown by rememberUpdatedState(onSwipeDown)
    return pointerInput(flow, drawer) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!isEnabled) return@awaitEachGesture
            val start = down.position / density
            val slop = viewConfiguration.touchSlop

            if (flow.open) {
                val target = flow.targetAt(start)
                if (isHoldable && target is FlowTarget.Node && !flow.isControl(start)) {
                    val change = awaitRelease(down) ?: return@awaitEachGesture
                    change.consume()
                    if (flow.down(start, down.uptimeMillis, target)) {
                        if (change.pressed) {
                            flow.move(change.position / density)
                            followFlow(flow, down.id)
                        } else {
                            flow.up(start, change.uptimeMillis)
                        }
                    }
                    return@awaitEachGesture
                }
                if (flow.isControl(start)) {
                    // A tap goes to the control, a movement from the same point is still a gesture.
                    while (true) {
                        val change = awaitChange(down.id) ?: return@awaitEachGesture
                        if (!change.pressed) return@awaitEachGesture
                        if ((change.position - down.position).getDistance() > slop) break
                    }
                }
                if (flow.down(start, down.uptimeMillis, target)) {
                    if (!flow.isControl(start)) down.consume()
                    followFlow(flow, down.id)
                }
                return@awaitEachGesture
            }

            if (currentZones?.ownedByWidget(start) == true) return@awaitEachGesture
            val flowAllowed = currentZones?.reservedToDrawer(start) != true
            val velocity = VelocityTracker().apply { addPointerInputChange(down) }
            var still = true
            val longPress = down.uptimeMillis + viewConfiguration.longPressTimeoutMillis
            var now = down.uptimeMillis
            while (true) {
                // A still finger is a long press, which belongs to the elements.
                val change = if (still) {
                    withTimeoutOrNull((longPress - now).coerceAtLeast(1)) { awaitChange(down.id) }
                } else {
                    awaitChange(down.id)
                }
                if (change == null || !change.pressed || change.isConsumed) return@awaitEachGesture
                now = change.uptimeMillis
                velocity.addPointerInputChange(change)
                val current = change.position / density
                if ((change.position - down.position).getDistance() > slop) still = false
                when (HomeArbiter.classify(flow.profile, flow.corner, start, current, flowAllowed)) {
                    HomeIntent.Undecided -> Unit
                    HomeIntent.None -> return@awaitEachGesture
                    HomeIntent.Flow -> {
                        change.consume()
                        if (flow.down(start, down.uptimeMillis, FlowTarget.Surface)) {
                            flow.move(current)
                            followFlow(flow, down.id)
                        }
                        return@awaitEachGesture
                    }
                    HomeIntent.Shade -> {
                        val open = swipeDown ?: return@awaitEachGesture
                        change.consume()
                        open()
                        // The rest of the movement must not reach the elements.
                        while (true) {
                            val rest = awaitChange(down.id) ?: break
                            rest.consume()
                            if (!rest.pressed) break
                        }
                        return@awaitEachGesture
                    }
                    HomeIntent.Drawer -> {
                        val panel = drawer ?: return@awaitEachGesture
                        change.consume()
                        var last = change.position.y
                        var released = false
                        try {
                            while (true) {
                                val drag = awaitChange(down.id) ?: break
                                if (drag.isConsumed) break
                                velocity.addPointerInputChange(drag)
                                panel.dragBy(drag.position.y - last)
                                last = drag.position.y
                                drag.consume()
                                if (!drag.pressed) {
                                    released = true
                                    panel.release(velocity.calculateVelocity().y)
                                    break
                                }
                            }
                        } finally {
                            if (!released) panel.close()
                        }
                        return@awaitEachGesture
                    }
                }
            }
        }
    }
}

/** Next state of a finger, observed before the elements below; null once it is gone. */
private suspend fun AwaitPointerEventScope.awaitChange(id: PointerId): PointerInputChange? =
    awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id }

/** The first movement of a finger or its release, or null when it stays still for a long press. */
private suspend fun AwaitPointerEventScope.awaitRelease(down: PointerInputChange): PointerInputChange? =
    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        var change = awaitChange(down.id)
        while (change != null && change.pressed && !change.isConsumed &&
            (change.position - down.position).getDistance() <= viewConfiguration.touchSlop
        ) {
            change = awaitChange(down.id)
        }
        change?.takeUnless { it.isConsumed }
    }

/** From here on the touch belongs to the Flow, until release or cancellation. */
private suspend fun AwaitPointerEventScope.followFlow(flow: FlowController, id: PointerId) {
    var released = false
    try {
        while (true) {
            val change = awaitChange(id) ?: break
            // A cancellation by the system arrives as a release that is already consumed.
            if (change.isConsumed) break
            change.consume()
            // Every historical sample matters to tell an arc from a radial movement.
            change.historical.forEach { flow.move(it.position / density) }
            flow.move(change.position / density)
            if (!change.pressed) {
                released = true
                flow.up(change.position / density, change.uptimeMillis)
                break
            }
        }
    } finally {
        if (!released) flow.cancel()
    }
}
