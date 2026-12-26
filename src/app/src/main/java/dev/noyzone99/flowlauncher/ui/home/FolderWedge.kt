package dev.noyzone99.flowlauncher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.layout.FolderWedgeLayout
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.TreeLimits
import dev.noyzone99.flowlauncher.ui.editor.EditableNodes
import dev.noyzone99.flowlauncher.ui.editor.MoveOutTarget
import dev.noyzone99.flowlauncher.ui.editor.NodeActions
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sqrt

/** Folder of the Home in the corner of the hand: the apps are on the arcs of the favorites, the name at the bottom. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderWedge(
    folder: Folder,
    path: List<String>,
    geometry: HomeGeometry,
    labelHeight: Dp,
    editing: Boolean,
    selectedKey: String?,
    canMoveOut: Boolean,
    actions: NodeActions,
    onBack: () -> Unit,
    onEditingChange: (Boolean) -> Unit,
    onRename: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current.density
    val right = geometry.hand == Hand.Right
    val layout = remember(geometry, folder.children.size) { geometry.folderWedge(folder.children.size) }
    val moveOut = remember { MoveOutTarget() }
    moveOut.allowed = canMoveOut

    // The corner of the hand stays still while the long side follows the contents.
    val radius by animateFloatAsState(layout.radius, motion.defaultSpatialSpec(), label = "radius")
    val shown = layout.copy(radius = radius)

    val touched by rememberUpdatedState(layout)
    Box(
        // The icons lie on a layer as large as the screen, so only here a touch on the wedge is told from one outside.
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                if (down.position / density in touched) down.consume()
            }
        },
    ) {
        Surface(
            Modifier
                .absoluteOffset { IntOffset(shown.bounds.left.dp.roundToPx(), shown.bounds.top.dp.roundToPx()) }
                .size(shown.bounds.width.dp, shown.bounds.height.dp),
            shape = WedgeShape(shown.radius, shown.origin - shown.bounds.topLeft, right),
            color = colors.surfaceContainerHigh,
            shadowElevation = 6.dp,
        ) {}
        AnimatedContent(
            // Together, so that the outgoing level keeps its own contents while it leaves.
            targetState = path to folder,
            contentKey = { it.first },
            transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
            label = "level",
        ) { (_, current) ->
            val placed = remember(geometry, current.children.size) { geometry.folderWedge(current.children.size) }
            val slots = remember(placed, density) { iconSlots(placed.centers, placed.itemSize, placed.iconSize, density) }
            Box(Modifier.fillMaxSize()) {
                EditableNodes(
                    nodes = current.children,
                    slots = slots,
                    itemWidth = placed.itemSize.width.dp,
                    iconSize = placed.iconSize.dp,
                    labelHeight = labelHeight,
                    labelColor = colors.onSurface,
                    editing = editing,
                    nestedLimit = TreeLimits.Home.nested,
                    actions = actions,
                    modifier = Modifier.fillMaxSize(),
                    selectedKey = selectedKey,
                    moveOut = moveOut,
                )
                if (current.children.isEmpty()) {
                    Text(
                        stringResource(R.string.folder_empty),
                        Modifier
                            .absoluteOffset(placed.bounds.left.dp, (placed.bounds.bottom - FolderWedgeLayout.STRIP - 48f).dp)
                            .width(placed.bounds.width.dp)
                            .padding(horizontal = 20.dp),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = if (right) TextAlign.Right else TextAlign.Left,
                    )
                }
            }
        }
        Footer(
            folder, path, editing, right, onBack, onEditingChange, onRename,
            Modifier
                .absoluteOffset(layout.bounds.left.dp, (layout.bounds.bottom - FolderWedgeLayout.STRIP).dp)
                .size(layout.bounds.width.dp, FolderWedgeLayout.STRIP.dp)
                .absolutePadding(left = if (right) 16.dp else 8.dp, right = if (right) 8.dp else 16.dp),
        )
        // Above the wedge, or in the space left free by its long side when it is tall.
        val above = layout.bounds.top - 68f >= geometry.folderTop - 40f
        MoveOutPill(
            moveOut,
            Modifier.align(if (right == above) AbsoluteAlignment.TopRight else AbsoluteAlignment.TopLeft)
                .padding(horizontal = 16.dp).absoluteOffset(y = (layout.bounds.top - if (above) 68f else 40f).dp),
        )
    }
}

/** The buttons stay under the thumb, the name goes towards the thin end. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Footer(
    folder: Folder,
    path: List<String>,
    editing: Boolean,
    right: Boolean,
    onBack: () -> Unit,
    onEditingChange: (Boolean) -> Unit,
    onRename: () -> Unit,
    modifier: Modifier,
) {
    val name = @Composable { space: Modifier ->
        Text(
            folder.name,
            space
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClickLabel = stringResource(R.string.rename), onClick = onRename)
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .semantics { heading() },
            style = MaterialTheme.typography.titleLargeEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = if (right) TextAlign.Right else TextAlign.Left,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val buttons = listOfNotNull<@Composable () -> Unit>(
        if (path.size > 1) {
            { FilledTonalIconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) } }
        } else {
            null
        },
        {
            FilledTonalIconButton({ onEditingChange(!editing) }) {
                if (editing) Icon(Icons.Rounded.Check, stringResource(R.string.done)) else Icon(Icons.Rounded.Edit, stringResource(R.string.edit))
            }
        },
    )
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (right) name(Modifier.weight(1f))
        (if (right) buttons else buttons.asReversed()).forEach { it() }
        if (!right) name(Modifier.weight(1f))
    }
}

/** A right angle in the corner of the hand closed by an arc around [center], in dp, with all the ends rounded. */
private class WedgeShape(private val radius: Float, private val center: Offset, private val right: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val scale = density.density
        val round = FolderWedgeLayout.ROUNDING * scale
        val far = radius * scale
        // Drawn for the right hand and mirrored for the left one.
        val origin = Offset(if (right) center.x * scale else size.width - center.x * scale, center.y * scale)
        val near = Offset(size.width - round, size.height - round)
        val reach = far - round
        val upper = Offset(near.x, origin.y - sqrt(reach * reach - (near.x - origin.x).let { it * it }))
        val lower = Offset(origin.x - sqrt(reach * reach - (near.y - origin.y).let { it * it }), near.y)
        val from = (upper - origin).angle()
        val to = (lower - origin).angle()
        val path = Path().apply {
            arcTo(Rect(near, round), 90f, -90f, forceMoveTo = true)
            arcTo(Rect(upper, round), 0f, from, forceMoveTo = false)
            arcTo(Rect(origin, far), from, to - from, forceMoveTo = false)
            arcTo(Rect(lower, round), to, -270f - to, forceMoveTo = false)
            close()
        }
        if (!right) path.transform(Matrix().apply { translate(size.width); scale(-1f) })
        return Outline.Generic(path)
    }

    /** Counterclockwise from the right, in negative degrees like the arcs of a path. */
    private fun Offset.angle() = (atan2(y, x) * 180f / PI.toFloat()).let { if (it > 0f) it - 360f else it }

    override fun equals(other: Any?) = other is WedgeShape && other.radius == radius && other.center == center && other.right == right
    override fun hashCode() = 31 * radius.hashCode() + center.hashCode()
}

/** Areas in px of the icons whose items have the given centers in dp. */
fun iconSlots(centers: List<Offset>, item: Size, iconSize: Float, density: Float): List<Rect> = centers.map { center ->
    val icon = iconSize * density
    val top = (center.y - item.height / 2f) * density
    Rect(center.x * density - icon / 2f, top, center.x * density + icon / 2f, top + icon)
}
