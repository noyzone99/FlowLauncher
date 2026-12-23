package dev.noyzone99.flowlauncher.ui.drawer

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Position of the app list: 0 hidden, 1 fully open. The finger and the springs share it. */
@Stable
class DrawerState(private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(0f)
        private set

    /** Destination of the panel once released. */
    var open by mutableStateOf(false)
        private set

    /** Whether the last opening came from the swipe rather than from a tap. */
    var openedBySwipe by mutableStateOf(false)
        private set

    val visible by derivedStateOf { progress > 0f }

    /** Travel in px between the two ends. */
    var travel = 1f
    private var animation: Job? = null

    fun dragBy(delta: Float) {
        animation?.cancel()
        progress = (progress - delta / travel).coerceIn(0f, 1f)
    }

    /** Completes the movement in the direction of the fling, or towards the closest end. */
    fun release(velocity: Float) {
        val opening = when {
            velocity < -FLING -> true
            velocity > FLING -> false
            open -> progress > 0.72f
            else -> progress > 0.22f
        }
        if (opening && !open) openedBySwipe = true
        animateTo(opening, velocity)
    }

    fun open() {
        openedBySwipe = false
        animateTo(true, 0f)
    }

    fun close() = animateTo(false, 0f)

    fun hide() {
        animation?.cancel()
        open = false
        progress = 0f
    }

    /** Preview of the predictive back gesture. */
    fun peek(part: Float) {
        animation?.cancel()
        progress = 1f - 0.12f * part
    }

    private fun animateTo(target: Boolean, velocity: Float) {
        open = target
        animation?.cancel()
        animation = scope.launch {
            animate(
                initialValue = progress,
                targetValue = if (target) 1f else 0f,
                initialVelocity = -velocity / travel,
                animationSpec = spring(Spring.DampingRatioNoBouncy, stiffness = 380f, visibilityThreshold = 0.0005f),
            ) { value, _ -> progress = value.coerceIn(0f, 1f) }
        }
    }

    private companion object {
        /** px/s */
        const val FLING = 900f
    }
}

@Composable
fun rememberDrawerState(): DrawerState {
    val scope = rememberCoroutineScope()
    return remember(scope) { DrawerState(scope) }
}
