package dev.noyzone99.flowlauncher.domain.gesture

import androidx.compose.ui.geometry.Offset
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import kotlin.math.abs
import kotlin.math.roundToInt

/** What lies under the finger when a touch begins, as measured by the rendered layout. */
sealed interface FlowTarget {
    data object Surface : FlowTarget
    data object Origin : FlowTarget
    data class Node(val index: Int) : FlowTarget
    data class Recent(val app: AppKey) : FlowTarget
}

/** One-shot results for the UI. The engine never launches anything on its own. */
sealed interface FlowEffect {
    data class Launch(val app: AppKey) : FlowEffect
    data object SelectionChanged : FlowEffect
    data object LevelChanged : FlowEffect
    data object LaunchArmed : FlowEffect
}

/** Highlighted element: [index] inside the level at [depth]. */
data class FlowHighlight(val depth: Int, val index: Int)

/** Where the visual state must go once the finger no longer drives it. */
data class FlowSettle(val fold: Float, val child: Float)

data class FlowState(
    /** Logical state: what is confirmed. */
    val open: Boolean = false,
    val path: List<String> = emptyList(),
    /** Visual state: [viewPath] includes the branch being opened or closed. */
    val viewPath: List<String> = emptyList(),
    val fold: Float = 0f,
    val child: Float = 0f,
    val highlight: FlowHighlight? = null,
    /** Progress of the outward stroke on an app; at 1 the app starts on release. */
    val launchProgress: Float = 0f,
    val armed: Boolean = false,
    val tracking: Boolean = false,
    val settle: FlowSettle? = null,
) {
    val visible: Boolean get() = open || fold > 0f
}

/**
 * State machine of the Flow. It receives touches in dp and turns them into navigation, keeping the
 * confirmed state separate from the reversible progress of the current stroke.
 */
class FlowEngine(roots: List<LauncherNode> = emptyList()) {
    private class Transition(
        val direction: Int,
        val fromHome: Boolean,
        val path: List<String>,
        val index: Int,
        val target: LauncherNode?,
    )

    private class Touch(
        val start: Offset,
        val startMillis: Long,
        val target: FlowTarget,
        val startedHome: Boolean,
        val insideArea: Boolean,
        val recognizer: StrokeRecognizer,
    ) {
        var moved = false
        var armedOnce = false
        var turnValue: Float? = null
        var transition: Transition? = null
        lateinit var polar: PolarPoint
    }

    var state = FlowState()
        private set
    var roots: List<LauncherNode> = roots
        private set

    private lateinit var profile: GestureProfile
    private lateinit var corner: GestureCorner
    private var touch: Touch? = null
    private var selected: Int? = null
    private val effects = mutableListOf<FlowEffect>()

    val isTouching: Boolean get() = touch != null
    val nodes: List<LauncherNode> get() = NodeTree.childrenAt(roots, state.path).orEmpty()
    val selectedNode: LauncherNode? get() = selected?.let { nodes.getOrNull(it) }

    fun configure(profile: GestureProfile, corner: GestureCorner) {
        this.profile = profile
        this.corner = corner
    }

    /** Updates the tree, leaving the deepest level that still exists. */
    fun setRoots(value: List<LauncherNode>) {
        if (value == roots) return
        roots = value
        touch = null
        val valid = NodeTree.foldersOn(value, state.path).map { it.id }
        if (valid != state.path || !state.open) {
            state = FlowState(open = state.open, path = valid.takeIf { state.open }.orEmpty())
            rest()
        }
        select(selected?.coerceAtMost(nodes.lastIndex)?.takeIf { it >= 0 })
    }

    // region Touch

    /** Returns false when the touch does not belong to the Flow. */
    fun down(point: Offset, timeMillis: Long, target: FlowTarget): Boolean {
        if (touch != null) return false
        finishSettle()
        val polar = corner.polar(point)
        val inside = profile.contains(polar)
        if (!inside && target == FlowTarget.Surface) return false
        if (state.open && selected == null) select(middle())
        touch = Touch(point, timeMillis, target, !state.open, inside, StrokeRecognizer(profile, polar))
            .also { it.polar = polar }
        state = state.copy(tracking = true)
        return true
    }

    fun move(point: Offset): List<FlowEffect> = collect {
        val touch = touch ?: return@collect
        if (!touch.moved && (point - touch.start).getDistance() < profile.tapSlop) return@collect
        touch.moved = true
        touch.polar = corner.polar(point)
        val event = touch.recognizer.advance(
            point = touch.polar,
            home = !state.open,
            canEnter = !state.open || selectedNode != null,
            deferOutward = state.open && selectedNode is AppShortcut,
        )
        when (event) {
            null -> Unit
            StrokeEvent.Idle -> touch.turnValue = null
            is StrokeEvent.Turn -> turn(touch, event.travel)
            is StrokeEvent.Radial -> radial(touch, event)
        }
    }

    fun up(point: Offset, timeMillis: Long): List<FlowEffect> = collect {
        val touch = touch ?: return@collect
        if (touch.moved) touch.polar = corner.polar(point)
        val released = touch.recognizer.release(touch.polar, cancelled = false)
        this.touch = null
        state = state.copy(tracking = false)
        if (touch.transition != null) {
            finishTransition(touch, commit = released?.committed == true)
        } else if (!touch.moved && timeMillis - touch.startMillis < TAP_TIMEOUT_MILLIS) {
            tap(touch)
        }
    }

    /** System cancellation, focus loss or interruption: never leaves an action pending. */
    fun cancel() {
        val touch = touch ?: return
        this.touch = null
        state = state.copy(tracking = false)
        if (touch.transition != null) finishTransition(touch, commit = false)
        effects.clear()
    }

    private fun turn(touch: Touch, travel: Float) {
        val count = nodes.size
        val current = selected ?: middle() ?: return
        val step = maxOf(5f, profile.turnTravel / maxOf(1, count - 1))
        val value = ((touch.turnValue ?: current.toFloat()) + travel / step).coerceIn(0f, (count - 1).toFloat())
        touch.turnValue = value
        // Hysteresis keeps a trembling finger from bouncing between two neighbours.
        if (abs(value - current) >= 0.56f && select(value.roundToInt())) effects += FlowEffect.SelectionChanged
    }

    private fun radial(touch: Touch, event: StrokeEvent.Radial) {
        touch.turnValue = null
        val transition = touch.transition ?: Transition(
            direction = event.direction,
            fromHome = !state.open,
            path = state.path,
            index = selected ?: 0,
            target = selectedNode,
        ).also { touch.transition = it }
        render(touch, transition, event.progress)
        if (event.ready && !touch.armedOnce) effects += FlowEffect.LaunchArmed
        touch.armedOnce = event.ready
        state = state.copy(armed = event.ready)
        if (event.committed || event.cancelled) finishTransition(touch, event.committed, immediate = true)
    }

    private fun tap(touch: Touch) {
        when (val target = touch.target) {
            is FlowTarget.Recent -> effects += FlowEffect.Launch(target.app)
            is FlowTarget.Node -> activate(target.index)
            FlowTarget.Origin -> if (touch.startedHome) open() else selected?.let(::activate)
            FlowTarget.Surface -> if (!touch.startedHome && touch.insideArea) selected?.let(::activate)
        }
    }
    // endregion

    // region Transitions

    private fun render(touch: Touch, transition: Transition, progress: Float) {
        val target = transition.target
        when {
            transition.fromHome -> state = state.copy(
                viewPath = emptyList(),
                fold = progress,
                child = 0f,
                highlight = indexUnder(touch, roots.size).takeIf { progress > 0.28f }?.let { FlowHighlight(0, it) },
            )
            transition.direction > 0 && target is Folder -> {
                val depth = transition.path.size
                state = state.copy(
                    viewPath = transition.path + target.id,
                    child = progress,
                    highlight = if (progress > 0.45f) {
                        indexUnder(touch, target.children.size)?.let { FlowHighlight(depth + 1, it) }
                    } else {
                        FlowHighlight(depth, transition.index)
                    },
                )
            }
            transition.direction > 0 -> state = state.copy(launchProgress = progress)
            transition.path.isEmpty() -> state = state.copy(fold = 1f - progress)
            else -> state = state.copy(child = 1f - progress)
        }
    }

    /** [immediate] while the finger is down: the visual state is already where it has to be. */
    private fun finishTransition(touch: Touch, commit: Boolean, immediate: Boolean = false) {
        val transition = touch.transition ?: return
        touch.transition = null
        touch.armedOnce = false
        state = state.copy(armed = false, launchProgress = 0f)
        val target = transition.target
        when {
            !commit -> {
                select(transition.index.takeIf { !transition.fromHome })
                val folding = transition.direction > 0 && target is Folder
                settleTo(
                    fold = if (transition.fromHome) 0f else 1f,
                    child = if (folding || transition.path.isEmpty()) 0f else 1f,
                )
            }
            transition.fromHome -> {
                state = state.copy(open = true, path = emptyList())
                select(indexUnder(touch, roots.size) ?: middle())
                settleTo(fold = 1f, child = 0f)
                effects += FlowEffect.LevelChanged
            }
            transition.direction > 0 && target is Folder -> {
                state = state.copy(path = transition.path + target.id)
                select(indexUnder(touch, target.children.size))
                settleTo(fold = 1f, child = 1f)
                effects += FlowEffect.LevelChanged
            }
            transition.direction > 0 && target is AppShortcut -> effects += FlowEffect.Launch(target.app)
            transition.direction < 0 -> leaveLevel()
        }
        if (immediate) finishSettle()
    }

    private fun leaveLevel() {
        val left = state.path.lastOrNull()
        if (left == null) {
            state = state.copy(open = false)
            select(null)
            settleTo(fold = 0f, child = 0f)
        } else {
            state = state.copy(path = state.path.dropLast(1))
            // The branch we come from stays selected, so its neighbours are one short turn away.
            select(nodes.indexOfFirst { it is Folder && it.id == left }.takeIf { it >= 0 } ?: middle())
            settleTo(fold = 1f, child = 0f)
        }
        effects += FlowEffect.LevelChanged
    }
    // endregion

    // region Direct actions, also used by taps, keyboard and accessibility

    fun open(): List<FlowEffect> = collect {
        if (state.open) return@collect
        finishSettle()
        state = state.copy(open = true, path = emptyList(), viewPath = emptyList(), child = 0f)
        select(middle())
        settleTo(fold = 1f, child = 0f)
        effects += FlowEffect.LevelChanged
    }

    fun activateNode(index: Int): List<FlowEffect> = collect { activate(index) }

    fun back(): List<FlowEffect> = collect {
        if (!state.open) return@collect
        finishSettle()
        leaveLevel()
    }

    fun close(): List<FlowEffect> = collect {
        if (!state.open) return@collect
        finishSettle()
        state = state.copy(open = false)
        select(null)
        settleTo(fold = 0f, child = state.child)
    }

    /** Returns to the Home at once, for example when another app comes to the foreground. */
    fun reset() {
        touch = null
        selected = null
        effects.clear()
        state = FlowState()
    }

    private fun activate(index: Int) {
        when (val node = nodes.getOrNull(index)) {
            is AppShortcut -> {
                select(index)
                effects += FlowEffect.Launch(node.app)
            }
            is Folder -> {
                finishSettle()
                state = state.copy(path = state.path + node.id, viewPath = state.path + node.id, child = 0f)
                select(middle())
                settleTo(fold = 1f, child = 1f)
                effects += FlowEffect.LevelChanged
            }
            null -> Unit
        }
    }
    // endregion

    // region Visual state

    /** Called by the UI on every frame of a settling animation. */
    fun animateTo(fold: Float, child: Float) {
        if (state.settle != null) state = state.copy(fold = fold, child = child)
    }

    fun finishSettle() {
        if (state.settle != null) rest()
    }

    /** The scene keeps its deepest level until the animation ends, then [rest] removes it. */
    private fun settleTo(fold: Float, child: Float) {
        state = state.copy(settle = FlowSettle(fold, child))
    }

    /** Aligns the visual state to the confirmed one. A nested level at rest is fully unfolded. */
    private fun rest() {
        val path = if (state.open) state.path else emptyList()
        state = state.copy(
            path = path,
            viewPath = path,
            fold = if (state.open) 1f else 0f,
            child = if (path.isEmpty()) 0f else 1f,
            settle = null,
        )
    }

    private fun select(index: Int?): Boolean {
        val changed = selected != index
        selected = index
        state = state.copy(highlight = index?.let { FlowHighlight(state.path.size, it) })
        return changed
    }

    private fun middle(): Int? = nodes.size.takeIf { it > 0 }?.div(2)

    private fun indexUnder(touch: Touch, count: Int): Int? =
        if (count == 0) null else profile.indexAt(touch.polar, corner, count)

    private inline fun collect(block: () -> Unit): List<FlowEffect> {
        block()
        return effects.toList().also { effects.clear() }
    }
    // endregion

    private companion object {
        const val TAP_TIMEOUT_MILLIS = 700L
    }
}
