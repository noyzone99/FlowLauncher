package dev.noyzone99.flowlauncher.ui.flow

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import dev.noyzone99.flowlauncher.domain.gesture.FlowEffect
import dev.noyzone99.flowlauncher.domain.gesture.FlowEngine
import dev.noyzone99.flowlauncher.domain.gesture.FlowTarget
import dev.noyzone99.flowlauncher.domain.gesture.GestureCorner
import dev.noyzone99.flowlauncher.domain.gesture.GestureProfile
import dev.noyzone99.flowlauncher.domain.layout.FlowScene
import dev.noyzone99.flowlauncher.domain.layout.FlowViewport
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.ui.common.Haptics
import dev.noyzone99.flowlauncher.ui.common.LocalHaptics
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Connects the Flow engine to Compose: publishes its state, animates the settling, runs effects. */
@Stable
class FlowController(
    private val scope: CoroutineScope,
    private val haptics: Haptics,
    private val onLaunch: (AppKey) -> Unit,
) {
    private val engine = FlowEngine()
    private var settling: Job? = null

    var state by mutableStateOf(engine.state)
        private set
    var roots by mutableStateOf(emptyList<LauncherNode>())
        private set
    var viewport by mutableStateOf<FlowViewport?>(null)
        private set
    lateinit var profile: GestureProfile
        private set
    lateinit var corner: GestureCorner
        private set

    /** Areas of the recent apps in dp, reported by the dock. */
    val recentBounds = mutableMapOf<AppKey, Rect>()

    /** Areas in dp of the controls that receive their own clicks. */
    val controlBounds = mutableMapOf<String, Rect>()

    val visible by derivedStateOf { state.visible }
    val open by derivedStateOf { state.open }
    private val viewPath by derivedStateOf { state.viewPath }

    /** Rebuilt only when the path changes, never while a transition is running. */
    val scene by derivedStateOf { viewport?.let { FlowScene.build(roots, viewPath, it) } }

    fun configure(roots: List<LauncherNode>, profile: GestureProfile, corner: GestureCorner, viewport: FlowViewport) {
        this.profile = profile
        this.corner = corner
        engine.configure(profile, corner)
        engine.setRoots(roots)
        this.roots = roots
        this.viewport = viewport
        sync()
    }

    // region Touch, in dp

    fun targetAt(point: Offset): FlowTarget {
        recentBounds.entries.firstOrNull { point in it.value }?.let { return FlowTarget.Recent(it.key) }
        val index = scene?.takeIf { state.open }?.hit(point, state.path.size)
        return if (index != null) FlowTarget.Node(index) else FlowTarget.Surface
    }

    fun isControl(point: Offset) = controlBounds.values.any { point in it }

    fun down(point: Offset, timeMillis: Long, target: FlowTarget): Boolean {
        val accepted = engine.down(point, timeMillis, target)
        if (accepted) {
            settling?.cancel()
            sync()
        }
        return accepted
    }

    fun move(point: Offset) = dispatch(engine.move(point))
    fun up(point: Offset, timeMillis: Long) = dispatch(engine.up(point, timeMillis))

    fun cancel() {
        engine.cancel()
        dispatch(emptyList())
    }
    // endregion

    fun open() = dispatch(engine.open())
    fun activate(index: Int) = dispatch(engine.activateNode(index))
    fun back() = dispatch(engine.back())
    fun close() = dispatch(engine.close())

    fun reset() {
        settling?.cancel()
        engine.reset()
        sync()
    }

    /** Resting area in dp of the icon of an app on the current level or among the recent ones. */
    fun iconBounds(app: AppKey): Rect? {
        val view = viewport ?: return null
        val node = scene?.nodes?.firstOrNull { it.depth == state.path.size && (it.node as? AppShortcut)?.app == app }
            ?: return recentBounds[app]
        val center = node.center - Offset(0f, (view.nodeHeight - view.iconSize) / 2f)
        return Rect(center, view.iconSize / 2f)
    }

    private fun dispatch(effects: List<FlowEffect>) {
        sync()
        settle()
        for (effect in effects) when (effect) {
            is FlowEffect.Launch -> onLaunch(effect.app)
            FlowEffect.SelectionChanged -> haptics.tick()
            FlowEffect.LevelChanged -> haptics.step()
            FlowEffect.LaunchArmed -> haptics.confirm()
        }
    }

    private fun sync() {
        state = engine.state
    }

    private fun settle() {
        val target = engine.state.settle
        if (target == null) {
            if (settling?.isActive == true && !engine.isTouching) settling?.cancel()
            return
        }
        settling?.cancel()
        val fold = engine.state.fold
        val child = engine.state.child
        settling = scope.launch {
            // One spring drives both values, so the Home and the branches move as a single surface.
            if (abs(target.fold - fold) > 0.001f || abs(target.child - child) > 0.001f) {
                animate(0f, 1f, animationSpec = spring(Spring.DampingRatioNoBouncy, stiffness = 420f, visibilityThreshold = 0.002f)) { part, _ ->
                    engine.animateTo(fold + (target.fold - fold) * part, child + (target.child - child) * part)
                    sync()
                }
            }
            engine.finishSettle()
            sync()
        }
    }
}

@Composable
fun rememberFlowController(onLaunch: (AppKey) -> Unit): FlowController {
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    val launch by rememberUpdatedState(onLaunch)
    return remember(scope, haptics) { FlowController(scope, haptics) { launch(it) } }
}
