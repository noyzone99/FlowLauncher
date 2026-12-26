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
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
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
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.layout.FolderTriangleLayout
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.TreeLimits
import dev.noyzone99.flowlauncher.ui.editor.EditableNodes
import dev.noyzone99.flowlauncher.ui.editor.MoveOutTarget
import dev.noyzone99.flowlauncher.ui.editor.NodeActions

/** Folder of the Home in a triangle that fills the corner of the hand, with the name at the bottom. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderTriangle(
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
    val layout = remember(geometry, folder.children.size) { geometry.folderTriangle(folder.children.size) }
    val moveOut = remember { MoveOutTarget() }
    moveOut.allowed = canMoveOut

    // The corner of the hand stays still while the triangle follows its contents.
    val width by animateFloatAsState(layout.bounds.width, motion.defaultSpatialSpec(), label = "width")
    val height by animateFloatAsState(layout.bounds.height, motion.defaultSpatialSpec(), label = "height")
    val legX by animateFloatAsState((layout.vertices[2] - layout.vertices[0]).x, motion.defaultSpatialSpec(), label = "base")
    val legY by animateFloatAsState((layout.vertices[1] - layout.vertices[0]).y, motion.defaultSpatialSpec(), label = "side")

    val touched by rememberUpdatedState(layout)
    Box(
        // The icons lie on a layer as large as the screen, so only here a touch on the triangle is told from one outside.
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                if (down.position / density in touched) down.consume()
            }
        },
    ) {
        val corner = layout.vertices[0]
        Surface(
            Modifier
                .absoluteOffset { IntOffset((if (right) corner.x - width else corner.x).dp.roundToPx(), (corner.y - height).dp.roundToPx()) }
                .size(width.dp, height.dp),
            shape = TriangleShape(Size(legX, legY)),
            color = colors.surfaceContainerHigh,
            shadowElevation = 6.dp,
        ) {}
        AnimatedContent(
            // Together, so that the outgoing level keeps its own contents while it leaves.
            targetState = path to folder,
            contentKey = { it.first },
            transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
            label = "level",
        ) { (_, shown) ->
            val placed = remember(geometry, shown.children.size) { geometry.folderTriangle(shown.children.size) }
            val slots = remember(placed, density) { iconSlots(placed.centers, placed.itemSize, placed.iconSize, density) }
            Box(Modifier.fillMaxSize()) {
                EditableNodes(
                    nodes = shown.children,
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
                if (shown.children.isEmpty()) {
                    Text(
                        stringResource(R.string.folder_empty),
                        Modifier
                            .absoluteOffset(placed.bounds.left.dp, (placed.bounds.bottom - FolderTriangleLayout.FOOTER - 40f).dp)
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
                .absoluteOffset(layout.bounds.left.dp, (layout.bounds.bottom - FolderTriangleLayout.FOOTER).dp)
                .size(layout.bounds.width.dp, FolderTriangleLayout.FOOTER.dp)
                .absolutePadding(
                    left = if (right) layout.footerInset.dp else 10.dp,
                    right = if (right) 10.dp else layout.footerInset.dp,
                ),
        )
        MoveOutPill(
            moveOut,
            Modifier.align(if (right) AbsoluteAlignment.TopRight else AbsoluteAlignment.TopLeft)
                .padding(horizontal = 16.dp).absoluteOffset(y = (layout.bounds.top - 68f).dp),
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

/** [legs] go from the corner of the hand to the other vertices, in dp and with their direction. */
private class TriangleShape(private val legs: Size) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val scale = density.density
        val corner = Offset(if (legs.width < 0f) size.width else 0f, size.height)
        val triangle = RoundedPolygon(
            vertices = floatArrayOf(corner.x, corner.y, corner.x + legs.width * scale, corner.y, corner.x, corner.y + legs.height * scale),
            rounding = CornerRounding(FolderTriangleLayout.RADIUS * scale),
        )
        return Outline.Generic(triangle.toPath().asComposePath())
    }

    override fun equals(other: Any?) = other is TriangleShape && other.legs == legs
    override fun hashCode() = legs.hashCode()
}

/** Areas in px of the icons whose items have the given centers in dp. */
fun iconSlots(centers: List<Offset>, item: Size, iconSize: Float, density: Float): List<Rect> = centers.map { center ->
    val icon = iconSize * density
    val top = (center.y - item.height / 2f) * density
    Rect(center.x * density - icon / 2f, top, center.x * density + icon / 2f, top + icon)
}
