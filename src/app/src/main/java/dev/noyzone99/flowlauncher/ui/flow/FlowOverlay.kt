package dev.noyzone99.flowlauncher.ui.flow

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.gesture.FlowHighlight
import dev.noyzone99.flowlauncher.domain.gesture.FlowState
import dev.noyzone99.flowlauncher.domain.layout.EdgeEmphasis
import dev.noyzone99.flowlauncher.domain.layout.FlowCurve
import dev.noyzone99.flowlauncher.domain.layout.FlowScene
import dev.noyzone99.flowlauncher.domain.layout.FlowViewport
import dev.noyzone99.flowlauncher.domain.layout.SceneNode
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import dev.noyzone99.flowlauncher.ui.common.ItemLabel
import dev.noyzone99.flowlauncher.ui.common.NodeIcon
import dev.noyzone99.flowlauncher.ui.common.label
import dev.noyzone99.flowlauncher.ui.common.withShadow
import dev.noyzone99.flowlauncher.ui.theme.LocalPanelShadow
import dev.noyzone99.flowlauncher.ui.theme.LocalWallpaperPalette
import kotlin.math.PI
import kotlin.math.atan2

/**
 * Branches of the Flow, thinner towards the apps. On the Home, where `fold` is zero, the same curves
 * draw the seed. The chosen one is filled from the corner to its app, unless [choosing] is false.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FlowGraph(controller: FlowController, modifier: Modifier = Modifier, seedVisible: Boolean = true, choosing: Boolean = true) {
    val palette = LocalWallpaperPalette.current
    val colors = MaterialTheme.colorScheme
    val path = remember { Path() }
    val gaps = remember { Path() }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium
    val names = controller.scene?.nodes.orEmpty().associate { it.key to it.node.label() }
    val labels = remember(names, labelStyle, measurer) { names.mapValues { measurer.measure(it.value, labelStyle, maxLines = 1).size.toSize() } }
    val layer = remember { Paint() }
    val fill = remember { Animatable(0f) }
    var filled by remember { mutableStateOf<FlowHighlight?>(null) }
    val highlight by remember { derivedStateOf { controller.state.highlight } }
    val filling = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    LaunchedEffect(highlight) {
        fill.snapTo(0f)
        filled = highlight
        if (highlight != null) fill.animateTo(1f, filling)
    }
    Canvas(modifier.fillMaxSize()) {
        val viewport = controller.viewport ?: return@Canvas
        val state = controller.state
        if (!seedVisible && !state.visible) return@Canvas
        val scene = controller.scene?.takeIf { it.nodes.isNotEmpty() } ?: return@Canvas drawSeed(viewport, state, palette.content, colors.primary, path)
        val opened = state.fold
        val idle = lerp(palette.content, colors.onSurface, opened)
        val active = lerp(palette.content, colors.primary, opened)
        fun width(open: Float) = lerp(2.5f, open, opened).dp
        val edges = scene.edges(state.fold, state.child, state.highlight.takeIf { choosing })
        // Together in a layer, or they would look darker where they overlap.
        val quiet = edges.filter { it.emphasis != EdgeEmphasis.Path }
        clipPath(gaps.apply { surround(labels, scene, state, viewport, this@Canvas) }, ClipOp.Difference) {
            for ((alpha, group) in quiet.groupBy { lerp(1f, lerp(IDLE_ALPHA, DIMMED_ALPHA, it.dimmed), opened) * it.alpha }) {
                layer.alpha = alpha.coerceIn(0f, 1f)
                drawContext.canvas.withSaveLayer(size.toRect(), layer) {
                    for (edge in group) branch(path, edge.curve, idle, 1f, width(3.5f), width(1.5f))
                }
            }
            for (edge in edges) if (edge.emphasis == EdgeEmphasis.Path) branch(path, edge.curve, active, edge.alpha, width(3.5f), width(3.5f))
            for (edge in edges) if (edge.emphasis == EdgeEmphasis.Highlighted && filled == state.highlight) {
                branch(path, edge.curve, active, edge.alpha, width(5f), width(3f), fill.value)
            }
        }
        // It covers the ends of the lines, whatever their width is.
        for (hub in scene.hubs(state.fold, state.child)) if (hub.alpha > 0f) {
            drawCircle(active, HubRadius.toPx() * hub.alpha, hub.center.toPx(this), alpha = hub.alpha)
        }
        // Tips of the seed, replaced by the icons as soon as they unfold.
        val tips = 1f - (opened / 0.3f).coerceIn(0f, 1f)
        if (tips > 0f) {
            for (node in scene.nodes) if (node.role == SceneNode.Role.Root) {
                val center = scene.place(node, state.fold, state.child).center.toPx(this)
                drawCircle(palette.content, 3.6.dp.toPx(), center, alpha = tips)
            }
        }
        drawCircle(active, 6.dp.toPx() + 2.dp.toPx() * opened, viewport.origin.toPx(this))
    }
}

/** Space of the [labels], which the lines of the other elements leave free. */
private fun Path.surround(labels: Map<String, Size>, scene: FlowScene, state: FlowState, viewport: FlowViewport, density: Density) {
    rewind()
    for (node in scene.nodes) {
        val shown = when (node.role) {
            SceneNode.Role.Root -> state.fold
            SceneNode.Role.Leaf -> state.child
            SceneNode.Role.Outgoing -> 1f - state.child
            SceneNode.Role.Trunk, SceneNode.Role.OutgoingTrunk -> 0f
        }
        // It opens when the elements are almost in their place.
        val grown = ((shown - 0.6f) / 0.4f).coerceIn(0f, 1f)
        if (grown == 0f) continue
        val place = scene.place(node, state.fold, state.child)
        val label = labels[node.key] ?: continue
        with(density) {
            val scale = place.scale
            val width = (minOf(label.width, node.width.dp.toPx()) / 2f + 3.dp.toPx()) * scale
            val bottom = place.center.toPx(this) + Offset(0f, viewport.nodeHeight.dp.toPx() / 2f * scale)
            val height = label.height * scale
            val middle = bottom.y - height / 2f
            addRoundRect(RoundRect(bottom.x - width, middle - height / 2f * grown, bottom.x + width, middle + height / 2f * grown, CornerRadius(height / 2f)))
        }
    }
}

/** Seed of an empty Flow: three branches that lead nowhere yet. */
private fun DrawScope.drawSeed(viewport: FlowViewport, state: FlowState, idle: Color, active: Color, path: Path) {
    for (offset in FlowScene.seedOffsets(3, viewport.hand)) {
        val end = viewport.origin + offset
        branch(path, FlowCurve.between(viewport.origin, end), idle, 1f - state.fold, 2.5.dp, 2.5.dp)
        drawCircle(idle, 3.6.dp.toPx(), end.toPx(this), alpha = 1f - state.fold)
    }
    drawCircle(lerp(idle, active, state.fold), 6.dp.toPx(), viewport.origin.toPx(this))
}

/** Line whose width goes [from] the start [to] the end, drawn up to [part] of its length. */
private fun DrawScope.branch(path: Path, curve: FlowCurve, color: Color, alpha: Float, from: Dp, to: Dp, part: Float = 1f) {
    if (part <= 0f) return
    val left = Array(STEPS + 1) { Offset.Zero }
    val right = Array(STEPS + 1) { Offset.Zero }
    for (step in 0..STEPS) {
        val t = part.coerceAtMost(1f) * step / STEPS
        val direction = curve.direction(t)
        val length = direction.getDistance().coerceAtLeast(1e-3f)
        val normal = Offset(-direction.y, direction.x) / length * (lerp(from.value, to.value, t) / 2f)
        val point = curve.at(t)
        left[step] = (point + normal).toPx(this)
        right[step] = (point - normal).toPx(this)
    }
    path.rewind()
    path.moveTo(left[0].x, left[0].y)
    for (step in 1..STEPS) path.lineTo(left[step].x, left[step].y)
    // Round tip.
    val tip = (left[STEPS] + right[STEPS]) / 2f
    val radius = (left[STEPS] - right[STEPS]).getDistance() / 2f
    val angle = (left[STEPS] - tip).let { atan2(it.y, it.x) } * 180f / PI.toFloat()
    path.arcTo(Rect(tip, radius), angle, -180f, false)
    for (step in STEPS downTo 0) path.lineTo(right[step].x, right[step].y)
    path.close()
    drawPath(path, color, alpha.coerceIn(0f, 1f))
}

private val HubRadius = 5.5.dp
private const val STEPS = 24
private const val IDLE_ALPHA = 0.5f
private const val DIMMED_ALPHA = 0.2f

internal fun Offset.toPx(density: Density) = this * density.density

/**
 * Elements, heading and controls of the open Flow. Touches are handled by the gesture engine. When
 * [replaced], the current level is drawn by [editor], between the other elements and the controls.
 * [branches] tells how much of the elements is there, less than all of them behind the grid.
 */
@Composable
fun FlowContent(
    controller: FlowController,
    topInset: Dp,
    title: String,
    modifier: Modifier = Modifier,
    editing: Boolean = false,
    replaced: Boolean = false,
    branches: () -> Float = { 1f },
    editor: @Composable () -> Unit = {},
    onEdit: (() -> Unit)? = null,
) {
    val visible = controller.visible
    val scene = controller.scene
    val viewport = controller.viewport
    if (!visible || scene == null || viewport == null) return
    Box(modifier.fillMaxSize()) {
        val depth by remember(controller) { derivedStateOf { controller.state.path.size } }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = branches() }) {
            for (node in scene.nodes) key(node.key) {
                if (!replaced || node.depth != depth) FlowNode(controller, scene, viewport, node, editing)
            }
        }
        editor()
        FlowHeader(controller, topInset, title, editing, onEdit)
        if (controller.roots.isEmpty() && !editing) {
            Text(
                stringResource(R.string.flow_empty),
                Modifier.align(Alignment.Center).padding(40.dp).graphicsLayer { alpha = controller.state.fold },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge.withShadow(LocalPanelShadow.current),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FlowNode(controller: FlowController, scene: FlowScene, viewport: FlowViewport, item: SceneNode, editing: Boolean) {
    val highlighted by remember(item.depth, item.index, editing) {
        derivedStateOf { !editing && controller.state.highlight == FlowHighlight(item.depth, item.index) }
    }
    val armed by remember(item.depth, item.index) { derivedStateOf { highlighted && controller.state.armed } }
    val selectable by remember(item) { derivedStateOf { controller.open && controller.state.path.size == item.depth } }
    val motion = MaterialTheme.motionScheme
    val focus by animateFloatAsState(if (highlighted) 1f else 0f, motion.fastSpatialSpec(), label = "focus")
    val ready by animateFloatAsState(if (armed) 1f else 0f, motion.fastSpatialSpec(), label = "ready")
    val colors = MaterialTheme.colorScheme
    val name = item.node.label()
    val description = if (item.node is Folder) stringResource(R.string.a11y_branch, name) else name
    val iconSize = viewport.iconSize.dp
    val height = viewport.nodeHeight.dp

    Column(
        modifier = Modifier
            .requiredSize(item.width.dp, height)
            .graphicsLayer {
                val state = controller.state
                val place = scene.place(item, state.fold, state.child)
                translationX = place.center.x.dp.toPx() - size.width / 2f
                translationY = place.center.y.dp.toPx() - size.height / 2f
                scaleX = place.scale
                scaleY = place.scale
                alpha = place.alpha
            }
            .clearAndSetSemantics {
                if (selectable) {
                    contentDescription = description
                    role = Role.Button
                    selected = highlighted
                    onClick { controller.activate(item.index); true }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(iconSize), contentAlignment = Alignment.Center) {
            // Halo behind the icon: a ring while selected, a full plate when ready to launch.
            Box(
                Modifier
                    .requiredSize(iconSize + 12.dp)
                    .graphicsLayer {
                        alpha = focus.coerceIn(0f, 1f)
                        val scale = 0.86f + 0.14f * focus + 0.10f * ready + 0.05f * controller.state.launchProgress * focus
                        scaleX = scale
                        scaleY = scale
                    }
                    .background(lerp(colors.primaryContainer, colors.primary, ready.coerceIn(0f, 1f)), HaloShape)
                    .border(2.5.dp, colors.primary, HaloShape),
            )
            NodeIcon(
                item.node,
                iconSize,
                Modifier.graphicsLayer {
                    val scale = 1f + 0.05f * focus + 0.06f * ready
                    scaleX = scale
                    scaleY = scale
                },
            )
        }
        ItemLabel(
            text = name,
            color = lerp(colors.onSurface, colors.primary, focus.coerceIn(0f, 1f)),
            modifier = Modifier.padding(top = 7.dp).requiredWidth(item.width.dp),
            shadow = LocalPanelShadow.current,
        )
    }
}

private val HaloShape = RoundedCornerShape(percent = 36)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxScope.FlowHeader(controller: FlowController, topInset: Dp, title: String, editing: Boolean, onEdit: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    val heading by remember(title) {
        derivedStateOf {
            val state = controller.state
            NodeTree.foldersOn(controller.roots, state.path).lastOrNull()?.name ?: title
        }
    }
    val selection by remember {
        derivedStateOf {
            val state = controller.state
            state.highlight?.takeIf { it.depth == state.path.size }
                ?.let { NodeTree.childrenAt(controller.roots, state.path)?.getOrNull(it.index) }
        }
    }
    val armed by remember { derivedStateOf { controller.state.armed } }
    val nested by remember { derivedStateOf { controller.state.path.isNotEmpty() } }
    Row(
        Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .padding(top = topInset + 8.dp, start = 24.dp, end = 12.dp)
            .heightIn(min = 60.dp)
            .graphicsLayer { alpha = ((controller.state.fold - 0.3f) / 0.7f).coerceIn(0f, 1f) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            AnimatedContent(
                heading,
                transitionSpec = {
                    (fadeIn() + slideInVertically { it / 3 }) togetherWith (fadeOut() + slideOutVertically { -it / 3 })
                },
                label = "heading",
            ) { text ->
                Text(
                    text,
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMediumEmphasized.withShadow(LocalPanelShadow.current),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val node = selection
            Text(
                text = when {
                    editing -> ""
                    armed && node is AppShortcut -> stringResource(R.string.flow_release_to_open, node.label())
                    node is AppShortcut -> node.label()
                    node is Folder -> stringResource(R.string.flow_branch_selected, node.name)
                    else -> ""
                },
                style = MaterialTheme.typography.bodyMedium.withShadow(LocalPanelShadow.current),
                color = if (armed) colors.primary else colors.onSurfaceVariant,
                fontWeight = if (armed) FontWeight.SemiBold else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (nested) {
            FilledTonalIconButton(controller::back, Modifier.flowControl(controller, "back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
            }
        }
        // The panel of the editing has its own way out.
        if (editing) return@Row
        if (onEdit != null) {
            FilledTonalIconButton(onEdit, Modifier.flowControl(controller, "edit")) {
                Icon(Icons.Rounded.Edit, stringResource(R.string.edit_flow))
            }
        }
        FilledTonalIconButton(controller::close, Modifier.flowControl(controller, "close")) {
            Icon(Icons.Rounded.Close, stringResource(R.string.close))
        }
    }
}

/** Reports a control of the Flow, so that a tap on it is not taken as a confirmation. */
@Composable
fun Modifier.flowControl(controller: FlowController, id: String): Modifier {
    val density = LocalDensity.current.density
    DisposableEffect(controller, id) { onDispose { controller.controlBounds.remove(id) } }
    return onGloballyPositioned { controller.controlBounds[id] = it.boundsInRoot().toDp(density) }
}

fun Rect.toDp(density: Float) = Rect(left / density, top / density, right / density, bottom / density)
