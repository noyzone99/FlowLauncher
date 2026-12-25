package dev.noyzone99.flowlauncher.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.editor.DropTargets
import dev.noyzone99.flowlauncher.domain.editor.NodeEdit
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import dev.noyzone99.flowlauncher.ui.common.Haptics
import dev.noyzone99.flowlauncher.ui.common.LocalHaptics
import dev.noyzone99.flowlauncher.ui.common.NodeItem
import dev.noyzone99.flowlauncher.ui.common.label
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Contextual destination that moves the dragged element to the parent folder. */
@Stable
class MoveOutTarget {
    var windowBounds by mutableStateOf<Rect?>(null)
    var hovered by mutableStateOf(false)
    var allowed by mutableStateOf(true)

    /** True while something is being dragged, which is when the destination must be shown. */
    var active by mutableStateOf(false)
}

/**
 * Transaction of a drag. Positions are provisional until the drop: the stored tree changes once,
 * with a single operation, and a cancellation restores the initial order.
 */
@Stable
class NodeDragState(private val scope: CoroutineScope, private val haptics: Haptics) {
    var order by mutableStateOf(emptyList<Int>())
        private set
    var dragged by mutableIntStateOf(NONE)
        private set
    var pointer by mutableStateOf(Offset.Zero)
        private set
    var merge by mutableIntStateOf(NONE)
        private set
    private var nodes = emptyList<LauncherNode>()
    private var grab = Offset.Zero
    private var dwell: Job? = null
    private var pending = NONE
    private var latch: Offset? = null

    /** While the contents scroll under the finger nothing is chosen, only the icon follows. */
    var scrolling = false
        set(value) {
            field = value
            if (value) scrolled = true
        }

    /** After a scroll the original place may be out of sight, so any point leads to the closest one. */
    private var scrolled = false

    /** Distance the finger has to travel before a finished reorder may turn into a merge. */
    var latchDistance = 0f
    var slots by mutableStateOf(emptyList<Rect>())

    /** Center of the dragged icon. */
    val position: Offset get() = pointer - grab
    val isDragging: Boolean get() = dragged != NONE

    fun bind(nodes: List<LauncherNode>) {
        if (this.nodes == nodes && order.size == nodes.size) return
        this.nodes = nodes
        stop()
        order = nodes.indices.toList()
    }

    fun slotOf(index: Int): Rect? = slots.getOrNull(order.indexOf(index))

    fun start(index: Int, point: Offset) {
        val slot = slotOf(index) ?: return
        dragged = index
        pointer = point
        grab = point - slot.center
        latch = null
    }

    /** [outside] tells whether the finger is over [moveOut]. */
    fun move(point: Offset, bounds: Rect, nestedLimit: Int, moveOut: MoveOutTarget?, outside: Boolean) {
        if (!isDragging) return
        pointer = point
        if (scrolling) return pause()
        latch?.let { if ((point - it).getDistance() > latchDistance) latch = null }

        if (moveOut != null && moveOut.hovered != outside) {
            moveOut.hovered = outside
            if (outside) if (moveOut.allowed) haptics.step() else haptics.reject()
        }
        val icons = order.withIndex().filter { it.value != dragged }.associate { it.value to slots[it.index] }
        val target = if (outside || latch != null) null else DropTargets.mergeTarget(point, icons)
        val valid = target != null && NodeTree.canMerge(nodes, dragged, target, nestedLimit)
        val next = if (valid) target else NONE
        if (next != merge) {
            merge = next
            if (next != NONE) haptics.step()
        }
        val reach = if (scrolled) DropTargets.WIDE_REACH else DropTargets.REACH
        val insertion = if (outside || target != null) null else {
            DropTargets.insertionTarget(point, DropTargets.insertionZones(slots, order, dragged, bounds, reach), icons)
        }
        schedule(insertion ?: NONE)
    }

    private fun pause() {
        dwell?.cancel()
        pending = NONE
        merge = NONE
    }

    private fun schedule(index: Int) {
        if (index == pending) return
        pending = index
        dwell?.cancel()
        if (index == NONE || index == order.indexOf(dragged)) return
        dwell = scope.launch {
            delay(DWELL_MILLIS)
            order = order.toMutableList().apply { remove(dragged); add(index, dragged) }
            latch = pointer
            haptics.tick()
        }
    }

    /** Ends the drag and returns the only operation it stands for. */
    fun drop(moveOut: MoveOutTarget?): NodeEdit? {
        if (!isDragging) return null
        val source = nodes[dragged].key
        val edit = when {
            moveOut?.hovered == true -> NodeEdit.MoveOut(source).takeIf { moveOut.allowed }
            merge != NONE -> NodeEdit.Merge(source, nodes[merge].key)
            order != nodes.indices.toList() -> NodeEdit.Reorder(order.map { nodes[it].key })
            else -> null
        }
        stop()
        return edit
    }

    fun restore() {
        stop()
        order = nodes.indices.toList()
    }

    private fun stop() {
        pause()
        dragged = NONE
        latch = null
        scrolling = false
        scrolled = false
    }

    companion object {
        const val NONE = -1
        const val DWELL_MILLIS = 180L
    }
}

@Composable
fun rememberNodeDragState(): NodeDragState {
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    return remember(scope, haptics) { NodeDragState(scope, haptics) }
}

/** Callbacks of [EditableNodes]. Rectangles are the bounds of the icon in the window. */
@Stable
class NodeActions(
    val onTap: (LauncherNode, Rect) -> Unit,
    val onEdit: (NodeEdit) -> Boolean,
    val onLongPress: (LauncherNode) -> Unit = {},
    val onRemove: ((LauncherNode) -> Unit)? = null,
)

/** Icons coming out of a point in px: at 0 they are all in [origin], at 1 each one is in its place. */
@Stable
class NodeUnfold(val origin: Offset, val progress: () -> Float)

/**
 * Icons placed on fixed [slots], given in px as the areas of the icons. The same component draws
 * the favorites on their arcs and the grids of folders and editors: tap, long press and drag are
 * identical everywhere. Touches outside the icons are left to whatever is behind. When the icons are
 * inside a scrolling container, [scroll] lets a drag towards its edges reach the hidden ones; who
 * moves the [slots] on its own says so with [moving] and follows the dragged icon with [onDrag].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EditableNodes(
    nodes: List<LauncherNode>,
    slots: List<Rect>,
    itemWidth: Dp,
    iconSize: Dp,
    labelHeight: Dp,
    labelColor: Color,
    editing: Boolean,
    nestedLimit: Int,
    actions: NodeActions,
    modifier: Modifier = Modifier,
    labelShadow: Color = Color.Transparent,
    selectedKey: String? = null,
    enabled: Boolean = true,
    moveOut: MoveOutTarget? = null,
    scroll: ScrollState? = null,
    unfold: NodeUnfold? = null,
    moving: Boolean = false,
    onDrag: (Offset?) -> Unit = {},
) {
    if (slots.size != nodes.size) return
    val drag = rememberNodeDragState()
    drag.bind(nodes)
    drag.slots = slots
    drag.latchDistance = with(LocalDensity.current) { 17.dp.toPx() }
    val haptics = LocalHaptics.current
    val currentNodes by rememberUpdatedState(nodes)
    val currentActions by rememberUpdatedState(actions)
    val currentLimit by rememberUpdatedState(nestedLimit)
    val currentMoveOut by rememberUpdatedState(moveOut)
    val currentOnDrag by rememberUpdatedState(onDrag)
    var pressed by remember { mutableIntStateOf(NodeDragState.NONE) }
    var container by remember { mutableStateOf<LayoutCoordinates?>(null) }

    fun windowBounds(rect: Rect): Rect =
        container?.takeIf { it.isAttached }?.let { rect.translate(it.boundsInWindow(clipBounds = false).topLeft) } ?: rect

    fun dragTo(point: Offset) {
        val area = container ?: return
        drag.move(
            point = point,
            bounds = Rect(Offset.Zero, area.size.toSize()),
            nestedLimit = currentLimit,
            moveOut = currentMoveOut,
            outside = currentMoveOut?.windowBounds?.contains(windowBounds(Rect(point, 0f)).topLeft) == true,
        )
    }

    LaunchedEffect(moving) {
        if (!drag.isDragging) return@LaunchedEffect
        drag.scrolling = moving
        dragTo(drag.pointer)
    }
    if (scroll != null) {
        val edge = with(LocalDensity.current) { SCROLL_EDGE.toPx() }
        val speed = with(LocalDensity.current) { SCROLL_SPEED.toPx() }
        LaunchedEffect(drag.isDragging, scroll) {
            if (!drag.isDragging) return@LaunchedEffect
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val seconds = (now - last) / 1e9f
                last = now
                val area = container?.takeIf { it.isAttached } ?: continue
                val visible = area.boundsInWindow().translate(-area.boundsInWindow(clipBounds = false).topLeft)
                val push = if (currentMoveOut?.hovered == true) 0f else DropTargets.edgePush(drag.pointer.y, visible.top, visible.bottom, edge)
                val moved = if (push == 0f) 0f else scroll.dispatchRawDelta(push * speed * seconds)
                if (moved != 0f) {
                    drag.scrolling = true
                    dragTo(drag.pointer + Offset(0f, moved))
                } else if (drag.scrolling && (push == 0f || !scroll.canScroll(push))) {
                    drag.scrolling = false
                    dragTo(drag.pointer)
                }
            }
        }
    }

    Box(
        modifier
            .onGloballyPositioned { container = it }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val touchPadding = 7.dp.toPx()
                val labelArea = (labelHeight + 10.dp).toPx()
                fun itemAt(point: Offset) = currentNodes.indices.firstOrNull { index ->
                    drag.slotOf(index)?.let {
                        Rect(it.left - touchPadding, it.top - touchPadding, it.right + touchPadding, it.bottom + labelArea)
                            .contains(point)
                    } == true
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val index = itemAt(down.position) ?: return@awaitEachGesture
                    val node = currentNodes[index]
                    pressed = index
                    try {
                        val up = withTimeout(viewConfiguration.longPressTimeoutMillis) { awaitTap(down) }
                        if (up != null) {
                            up.consume()
                            drag.slotOf(index)?.let { currentActions.onTap(node, windowBounds(it)) }
                        }
                        return@awaitEachGesture
                    } catch (_: PointerEventTimeoutCancellationException) {
                        // Still holding: from here on the touch belongs to the drag.
                    } finally {
                        pressed = NodeDragState.NONE
                    }
                    haptics.longPress()
                    currentActions.onLongPress(node)
                    drag.start(index, down.position)
                    currentMoveOut?.active = true
                    var finished = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            // Also true for a cancellation, which arrives as a consumed release.
                            if (change.isConsumed) break
                            if (!change.pressed) {
                                change.consume()
                                val edit = drag.drop(currentMoveOut)
                                if (edit == null || !currentActions.onEdit(edit)) drag.restore() else haptics.confirm()
                                finished = true
                                break
                            }
                            change.consume()
                            dragTo(change.position)
                            currentOnDrag(change.position)
                        }
                    } finally {
                        if (!finished) drag.restore()
                        currentMoveOut?.run { active = false; hovered = false }
                        currentOnDrag(null)
                    }
                }
            },
    ) {
        nodes.forEachIndexed { index, node ->
            key(node.key) {
                EditableNode(
                    node, index, drag, itemWidth, iconSize, labelHeight, labelColor, labelShadow,
                    editing = editing,
                    pressed = pressed == index,
                    selected = selectedKey == node.key,
                    actions = actions,
                    keys = nodes.map { it.key },
                    windowBounds = ::windowBounds,
                    unfold = unfold,
                    moving = moving,
                )
            }
        }
    }
}

private fun ScrollState.canScroll(direction: Float) = if (direction > 0f) canScrollForward else canScrollBackward

/** Height of the areas that scroll the contents during a drag, and speed per second at their end. */
private val SCROLL_EDGE = 72.dp
private val SCROLL_SPEED = 720.dp

/** The release of a still finger, or null when it moves away or someone else takes the touch. */
private suspend fun AwaitPointerEventScope.awaitTap(down: PointerInputChange): PointerInputChange? {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return null
        if (change.isConsumed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) return null
        if (!change.pressed) return change
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EditableNode(
    node: LauncherNode,
    index: Int,
    drag: NodeDragState,
    itemWidth: Dp,
    iconSize: Dp,
    labelHeight: Dp,
    labelColor: Color,
    labelShadow: Color,
    editing: Boolean,
    pressed: Boolean,
    selected: Boolean,
    actions: NodeActions,
    keys: List<String>,
    windowBounds: (Rect) -> Rect,
    unfold: NodeUnfold?,
    moving: Boolean,
) {
    val slot = drag.slotOf(index) ?: return
    val dragging = drag.dragged == index
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val center = remember { Animatable(slot.center, Offset.VectorConverter) }
    val placement = motion.defaultSpatialSpec<Offset>()
    LaunchedEffect(dragging, moving, slot.center) {
        when {
            dragging -> snapshotFlow { drag.position }.collect { center.snapTo(it) }
            moving -> center.snapTo(slot.center)
            else -> center.animateTo(slot.center, placement)
        }
    }
    fun current() = if (drag.dragged == index) drag.position else if (moving) slot.center else center.value
    val lift by animateFloatAsState(if (dragging) 1f else 0f, motion.fastSpatialSpec(), label = "lift")
    val press by animateFloatAsState(if (pressed) 1f else 0f, motion.fastSpatialSpec(), label = "press")
    val receiving by remember(index) { derivedStateOf { drag.merge == index } }
    val merging by remember { derivedStateOf { dragging && drag.merge != NodeDragState.NONE } }
    val ring by animateFloatAsState(if (receiving) 1f else if (selected) 0.6f else 0f, motion.fastSpatialSpec(), label = "ring")
    val shrink by animateFloatAsState(if (merging) 1f else 0f, motion.fastSpatialSpec(), label = "shrink")
    val name = node.label()
    val description = if (node is Folder) stringResource(R.string.a11y_folder, name) else name
    val earlier = stringResource(R.string.a11y_move_earlier)
    val later = stringResource(R.string.a11y_move_later)
    val remove = stringResource(R.string.a11y_remove, name)

    Box(
        Modifier
            .zIndex(if (dragging) 2f else if (lift > 0.01f) 1f else 0f)
            .absoluteOffset {
                val current = current()
                IntOffset(
                    (current.x - itemWidth.toPx() / 2f).toInt(),
                    (current.y - iconSize.toPx() / 2f).toInt(),
                )
            }
            .then(
                if (unfold == null) Modifier else Modifier.graphicsLayer {
                    val part = unfold.progress()
                    val way = (unfold.origin - current()) * (1f - part)
                    translationX = way.x
                    translationY = way.y
                    scaleX = 0.4f + 0.6f * part
                    scaleY = scaleX
                    transformOrigin = TransformOrigin(0.5f, iconSize.toPx() / 2f / size.height)
                    alpha = (part * 1.4f).coerceIn(0f, 1f)
                },
            ),
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    val scale = (1f + 0.10f * lift - 0.07f * press) * (1f - 0.28f * shrink)
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, iconSize.toPx() / 2f / size.height)
                }
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    if (editing) this.selected = selected
                    onClick { drag.slotOf(index)?.let { actions.onTap(node, windowBounds(it)) }; true }
                    onLongClick { actions.onLongPress(node); true }
                    if (editing) {
                        fun swap(with: Int) = actions.onEdit(NodeEdit.Reorder(keys.toMutableList().apply { add(with, removeAt(index)) }))
                        customActions = listOfNotNull(
                            CustomAccessibilityAction(earlier) { swap(index - 1) }.takeIf { index > 0 },
                            CustomAccessibilityAction(later) { swap(index + 1) }.takeIf { index < keys.lastIndex },
                            actions.onRemove?.let { CustomAccessibilityAction(remove) { it(node); true } },
                        )
                    }
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        alpha = (ring * 1.7f).coerceIn(0f, 1f)
                        scaleX = 1f + 0.22f * ring
                        scaleY = 1f + 0.22f * ring
                    }
                    .background(colors.primaryContainer, RoundedCornerShape(percent = 36))
                    .border(2.dp, colors.primary, RoundedCornerShape(percent = 36)),
            )
            NodeItem(node, iconSize, labelHeight, labelColor, Modifier.size(itemWidth, iconSize + 6.dp + labelHeight), labelShadow)
        }
        AnimatedVisibility(
            visible = editing && !dragging && actions.onRemove != null,
            modifier = Modifier.align(Alignment.TopStart).absoluteOffset((itemWidth - iconSize) / 2 - 17.dp, (-17).dp),
            enter = scaleIn(motion.fastSpatialSpec()),
            exit = scaleOut(motion.fastEffectsSpec()),
        ) {
            // Small badge with a comfortable touch area.
            Box(
                Modifier.size(38.dp).clip(CircleShape).clickable(onClickLabel = remove) { actions.onRemove?.invoke(node) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Remove,
                    contentDescription = remove,
                    modifier = Modifier.size(22.dp).background(colors.secondaryContainer, CircleShape).border(1.5.dp, colors.surface, CircleShape),
                    tint = colors.onSecondaryContainer,
                )
            }
        }
    }
}
