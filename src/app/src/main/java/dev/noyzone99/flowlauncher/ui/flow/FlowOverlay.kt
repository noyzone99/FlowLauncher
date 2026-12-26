package dev.noyzone99.flowlauncher.ui.flow

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import dev.noyzone99.flowlauncher.ui.theme.LocalWallpaperPalette

private val NodeWidth = 74.dp

/** Curves of the Flow. On the Home, where `fold` is zero, the same curves draw the branched seed. */
@Composable
fun FlowGraph(controller: FlowController, modifier: Modifier = Modifier, seedVisible: Boolean = true) {
    val palette = LocalWallpaperPalette.current
    val colors = MaterialTheme.colorScheme
    val path = remember { Path() }
    Canvas(modifier.fillMaxSize()) {
        val viewport = controller.viewport ?: return@Canvas
        val state = controller.state
        if (!seedVisible && !state.visible) return@Canvas
        val scene = controller.scene?.takeIf { it.nodes.isNotEmpty() } ?: return@Canvas drawSeed(viewport, state, palette.content, colors.primary, path)
        val opened = state.fold
        val idle = lerp(palette.content, colors.outline, opened)
        val active = lerp(palette.content, colors.primary, opened)
        for (edge in scene.edges(state.fold, state.child, state.highlight)) {
            val strong = edge.emphasis != EdgeEmphasis.Idle
            val width = if (edge.emphasis == EdgeEmphasis.Highlighted) 4.dp else if (strong) 3.5.dp else 2.5.dp
            val alpha = edge.alpha + (1f - edge.alpha) * (1f - opened)
            curve(path, edge.curve, if (strong) active else idle, alpha, width)
        }
        // Tips of the seed, replaced by the icons as soon as they unfold.
        val tips = 1f - (opened / 0.3f).coerceIn(0f, 1f)
        if (tips > 0f) {
            for (node in scene.nodes) if (node.role == SceneNode.Role.Root) {
                val center = scene.place(node, state.fold, state.child).center.toPx(this)
                drawCircle(palette.content, 3.6.dp.toPx(), center, alpha = tips)
            }
        }
        drawCircle(active, 6.dp.toPx() + 1.dp.toPx() * opened, viewport.origin.toPx(this))
    }
}

/** Seed of an empty Flow: three branches that lead nowhere yet. */
private fun DrawScope.drawSeed(viewport: FlowViewport, state: FlowState, idle: Color, active: Color, path: Path) {
    for (offset in FlowScene.seedOffsets(3, viewport.hand)) {
        val end = viewport.origin + offset
        curve(path, FlowCurve.between(viewport.origin, end), idle, 1f - state.fold, 2.5.dp)
        drawCircle(idle, 3.6.dp.toPx(), end.toPx(this), alpha = 1f - state.fold)
    }
    drawCircle(lerp(idle, active, state.fold), 6.dp.toPx(), viewport.origin.toPx(this))
}

internal fun DrawScope.curve(path: Path, curve: FlowCurve, color: Color, alpha: Float, width: Dp) {
    val (start, first, second, end) = curve
    path.rewind()
    path.moveTo(start.x.dp.toPx(), start.y.dp.toPx())
    path.cubicTo(
        first.x.dp.toPx(), first.y.dp.toPx(),
        second.x.dp.toPx(), second.y.dp.toPx(),
        end.x.dp.toPx(), end.y.dp.toPx(),
    )
    drawPath(path, color, alpha.coerceIn(0f, 1f), Stroke(width.toPx(), cap = StrokeCap.Round))
}

internal fun Offset.toPx(density: Density) = this * density.density

/** Elements, heading and controls of the open Flow. Touches are handled by the gesture engine. */
@Composable
fun FlowContent(controller: FlowController, topInset: Dp, title: String, modifier: Modifier = Modifier, onEdit: (() -> Unit)? = null) {
    val visible = controller.visible
    val scene = controller.scene
    val viewport = controller.viewport
    if (!visible || scene == null || viewport == null) return
    Box(modifier.fillMaxSize()) {
        for (node in scene.nodes) key(node.key) { FlowNode(controller, scene, viewport, node) }
        FlowHeader(controller, topInset, title, onEdit)
        if (controller.roots.isEmpty()) {
            Text(
                stringResource(R.string.flow_empty),
                Modifier.align(Alignment.Center).padding(40.dp).graphicsLayer { alpha = controller.state.fold },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FlowNode(controller: FlowController, scene: FlowScene, viewport: FlowViewport, item: SceneNode) {
    val highlighted by remember(item.depth, item.index) {
        derivedStateOf { controller.state.highlight == FlowHighlight(item.depth, item.index) }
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
            .requiredSize(NodeWidth, height)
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
            modifier = Modifier.padding(top = 7.dp).requiredWidth(NodeWidth),
        )
    }
}

private val HaloShape = RoundedCornerShape(percent = 36)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxScope.FlowHeader(controller: FlowController, topInset: Dp, title: String, onEdit: (() -> Unit)?) {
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
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val node = selection
            Text(
                text = when {
                    armed && node is AppShortcut -> stringResource(R.string.flow_release_to_open, node.label())
                    node is AppShortcut -> node.label()
                    node is Folder -> stringResource(R.string.flow_branch_selected, node.name)
                    else -> ""
                },
                style = MaterialTheme.typography.bodyMedium,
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
