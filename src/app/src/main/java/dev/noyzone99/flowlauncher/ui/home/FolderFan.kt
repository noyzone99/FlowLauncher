package dev.noyzone99.flowlauncher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.layout.FlowCurve
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.ui.common.LocalHaptics
import dev.noyzone99.flowlauncher.ui.editor.EditableNodes
import dev.noyzone99.flowlauncher.ui.editor.MoveOutTarget
import dev.noyzone99.flowlauncher.ui.editor.NodeActions
import dev.noyzone99.flowlauncher.ui.editor.NodeUnfold
import dev.noyzone99.flowlauncher.ui.flow.curve
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Folder of the Home unfolded on arcs around the corner of the hand, like the favorites and the Flow.
 * [fold] goes from 0, closed, to 1. A turn of the thumb changes page, a slide towards the corner goes back.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderFan(
    folder: Folder,
    path: List<String>,
    fold: () -> Float,
    geometry: HomeGeometry,
    topInset: Dp,
    labelHeight: Dp,
    editing: Boolean,
    canMoveOut: Boolean,
    actions: NodeActions,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onEditingChange: (Boolean) -> Unit,
    onRename: () -> Unit,
    onAdd: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = (fold() * 0.92f).coerceIn(0f, 0.92f) }.background(colors.surfaceContainer))
        AnimatedContent(
            // Together, so that the outgoing level keeps its own contents while it leaves.
            targetState = path to folder,
            contentKey = { it.first },
            transitionSpec = { fadeIn(motion.fastEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
            label = "level",
        ) { (_, shown) ->
            FanLevel(
                shown, fold, geometry, labelHeight, editing, canMoveOut, actions, onBack,
                onEmptyTap = { if (editing) onEditingChange(false) else onDismiss() },
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = topInset + 8.dp, start = 12.dp, end = 12.dp)
                .heightIn(min = 60.dp)
                .graphicsLayer { alpha = ((fold() - 0.3f) / 0.7f).coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                folder.name,
                Modifier.weight(1f),
                transitionSpec = { (fadeIn() + slideInVertically { it / 3 }) togetherWith (fadeOut() + slideOutVertically { -it / 3 }) },
                label = "heading",
            ) { name ->
                Text(
                    name,
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClickLabel = stringResource(R.string.rename), onClick = onRename)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .semantics { heading() },
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (editing) {
                FilledTonalIconButton(onAdd) { Icon(Icons.Rounded.Add, stringResource(R.string.add_apps)) }
            } else {
                FilledTonalIconButton({ onEditingChange(true) }) { Icon(Icons.Rounded.Edit, stringResource(R.string.edit)) }
            }
        }
        // The hub of the arcs takes the place of the seed, under the thumb.
        FilledTonalIconButton(
            onClick = { if (editing) onEditingChange(false) else if (path.size > 1) onBack() else onDismiss() },
            modifier = Modifier
                .absoluteOffset(geometry.origin.x.dp - HubSize / 2, geometry.origin.y.dp - HubSize / 2)
                .size(HubSize)
                .graphicsLayer {
                    val part = fold().coerceAtLeast(0f)
                    alpha = part.coerceAtMost(1f)
                    scaleX = 0.5f + 0.5f * part
                    scaleY = scaleX
                },
        ) {
            when {
                editing -> Icon(Icons.Rounded.Check, stringResource(R.string.done))
                path.size > 1 -> Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                else -> Icon(Icons.Rounded.Close, stringResource(R.string.close))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FanLevel(
    folder: Folder,
    fold: () -> Float,
    geometry: HomeGeometry,
    labelHeight: Dp,
    editing: Boolean,
    canMoveOut: Boolean,
    actions: NodeActions,
    onBack: () -> Unit,
    onEmptyTap: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptics = LocalHaptics.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val nodes = folder.children
    val layout = remember(geometry, nodes.size) { geometry.folderFan(nodes.size) }
    val turn = remember { Animatable(0f) }
    var turning by remember { mutableStateOf(false) }
    // A nested level opens inside an open fan, so it unfolds on its own.
    val reveal = remember { Animatable(if (fold() < 0.99f) 1f else 0f) }
    val pull = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, motion.defaultSpatialSpec()) }

    val settle = motion.defaultSpatialSpec<Float>()
    fun turnTo(page: Int) {
        val target = page.coerceIn(0, layout.pages - 1)
        if (target != turn.targetValue.roundToInt()) haptics.tick()
        turning = true
        scope.launch {
            turn.animateTo(target.toFloat(), settle)
            turning = false
        }
    }
    LaunchedEffect(layout.pages) { if (turn.targetValue > layout.pages - 1) turnTo(layout.pages - 1) }

    val slots = remember(layout, turn.value, density) { iconSlots(layout.centers(turn.value), layout.itemSize, layout.iconSize, density) }
    val unfold = remember(geometry, density) {
        NodeUnfold(geometry.origin * density) { minOf(fold(), reveal.value) * (1f - 0.5f * pull.value) }
    }
    val moveOut = remember { MoveOutTarget() }
    moveOut.allowed = canMoveOut

    val currentLayout by rememberUpdatedState(layout)
    val currentEditing by rememberUpdatedState(editing)
    val currentBack by rememberUpdatedState(onBack)
    val currentEmptyTap by rememberUpdatedState(onEmptyTap)

    // Towards which page a dragged icon is pushing: the pages turn while it waits at a side of the screen.
    var push by remember { mutableIntStateOf(0) }
    LaunchedEffect(push) {
        while (push != 0) {
            delay(PUSH_MILLIS)
            turnTo(turn.targetValue.roundToInt() + push)
        }
    }

    Box(
        Modifier.fillMaxSize().pointerInput(geometry) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (down.isConsumed) return@awaitEachGesture
                val start = geometry.corner.polar(down.position / density)
                val from = turn.value
                val direction = if (geometry.hand == Hand.Right) 1f else -1f
                var mode = FanGesture.Undecided
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    // Taken by an icon, or cancelled by the system.
                    if (change.isConsumed) {
                        if (mode == FanGesture.Turn) turnTo(from.roundToInt())
                        if (mode == FanGesture.Pull) scope.launch { pull.animateTo(0f, settle) }
                        break
                    }
                    val now = geometry.corner.polar(change.position / density)
                    if (mode == FanGesture.Undecided && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        val inwards = start.radius - now.radius
                        val along = abs(start.tangentialTo(now))
                        mode = when {
                            along > abs(inwards) && currentLayout.pages > 1 -> FanGesture.Turn
                            inwards > along && !currentEditing -> FanGesture.Pull
                            else -> FanGesture.Ignored
                        }
                        if (mode == FanGesture.Turn) turning = true
                    }
                    val turned = from + direction * (now.angle - start.angle) / DEGREES_PER_PAGE
                    val pulled = ((start.radius - now.radius) / PULL_TRAVEL).coerceIn(0f, 1f)
                    if (!change.pressed) {
                        change.consume()
                        when (mode) {
                            FanGesture.Undecided -> if (change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis) currentEmptyTap()
                            FanGesture.Turn -> turnTo(from.roundToInt() + if (turned - from > TURN_SHARE) 1 else if (turned - from < -TURN_SHARE) -1 else 0)
                            FanGesture.Pull -> if (pulled > PULL_SHARE) {
                                haptics.confirm()
                                currentBack()
                            } else {
                                scope.launch { pull.animateTo(0f, settle) }
                            }
                            FanGesture.Ignored -> Unit
                        }
                        break
                    }
                    if (mode == FanGesture.Turn) {
                        change.consume()
                        val last = currentLayout.pages - 1f
                        scope.launch { turn.snapTo(turned.coerceIn(-0.15f, last + 0.15f)) }
                    } else if (mode == FanGesture.Pull) {
                        change.consume()
                        scope.launch { pull.snapTo(pulled) }
                    }
                }
            }
        },
    ) {
        // Same branches as the Flow, from the hub to each element.
        val branch = remember { Path() }
        if (layout.branched) Canvas(Modifier.fillMaxSize()) {
            val part = unfold.progress()
            for (center in layout.centers(turn.value)) {
                val tip = Offset(center.x, center.y + layout.itemSize.height / 2f + 5f)
                val end = geometry.origin + (tip - geometry.origin) * part
                curve(branch, FlowCurve.between(geometry.origin, end), colors.outlineVariant, part, 2.dp)
            }
        }
        EditableNodes(
            nodes = nodes,
            slots = slots,
            itemWidth = layout.itemSize.width.dp,
            iconSize = layout.iconSize.dp,
            labelHeight = labelHeight,
            labelColor = colors.onSurface,
            editing = editing,
            nestedLimit = Int.MAX_VALUE,
            actions = actions,
            modifier = Modifier.fillMaxSize(),
            moveOut = moveOut,
            unfold = unfold,
            moving = turning,
            onDrag = { point ->
                val side = PushEdge.value * density
                // The next page comes from the side opposite to the hand.
                val left = if (geometry.hand == Hand.Right) 1 else -1
                push = when {
                    point == null || layout.pages == 1 -> 0
                    point.x < side -> left
                    point.x > geometry.width * density - side -> -left
                    else -> 0
                }
            },
        )
        if (nodes.isEmpty()) {
            Text(
                stringResource(R.string.folder_empty),
                Modifier.align(Alignment.Center).padding(40.dp).graphicsLayer { alpha = fold().coerceIn(0f, 1f) },
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        MoveOutPill(moveOut, Modifier.align(Alignment.TopCenter).absoluteOffset(y = (layout.top - 72f).dp))
        AnimatedVisibility(
            layout.pages > 1,
            Modifier.align(Alignment.TopCenter).absoluteOffset(y = geometry.bottom.dp - DotsHeight),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
        ) {
            PageDots(layout.pages, { turn.value }, Modifier.graphicsLayer { alpha = fold().coerceIn(0f, 1f) }) {
                turnTo((turn.targetValue.roundToInt() + 1) % layout.pages)
            }
        }
    }
}

/** Current page, and a tap to reach the next one without a gesture. */
@Composable
private fun PageDots(pages: Int, position: () -> Float, modifier: Modifier, onNext: () -> Unit) {
    val color = MaterialTheme.colorScheme.onSurface
    val description = stringResource(R.string.a11y_page, position().roundToInt().coerceIn(0, pages - 1) + 1, pages)
    Row(
        modifier
            .heightIn(min = DotsHeight)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.a11y_next_page), onClick = onNext)
            .semantics { contentDescription = description }
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Absolute.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pages) { page ->
            Box(
                Modifier.size(8.dp).graphicsLayer {
                    val near = (1f - abs(position() - page)).coerceIn(0f, 1f)
                    alpha = 0.3f + 0.7f * near
                    scaleX = 0.8f + 0.3f * near
                    scaleY = scaleX
                }.background(color, CircleShape),
            )
        }
    }
}

/** Areas in px of the icons whose items have the given centers in dp. */
fun iconSlots(centers: List<Offset>, item: Size, iconSize: Float, density: Float): List<Rect> = centers.map { center ->
    val icon = iconSize * density
    val top = (center.y - item.height / 2f) * density
    Rect(center.x * density - icon / 2f, top, center.x * density + icon / 2f, top + icon)
}

private enum class FanGesture { Undecided, Turn, Pull, Ignored }

private val HubSize = 56.dp
private val DotsHeight = 40.dp
private val PushEdge = 22.dp
private const val PUSH_MILLIS = 650L
private const val DEGREES_PER_PAGE = 75f
private const val TURN_SHARE = 0.15f
private const val PULL_SHARE = 0.4f

/** dp */
private const val PULL_TRAVEL = 150f
