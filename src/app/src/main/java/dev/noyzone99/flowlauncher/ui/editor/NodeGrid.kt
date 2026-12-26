package dev.noyzone99.flowlauncher.ui.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noyzone99.flowlauncher.domain.model.LauncherNode

/** Height of a one-line label, which follows the text size chosen by the user. */
@Composable
fun rememberLabelHeight(): Dp = with(LocalDensity.current) { 17.sp.toDp() }

/** Grid used by folders and editors. It has the height of its contents, so the caller can scroll it with [scroll]. */
@Composable
fun NodeGrid(
    nodes: List<LauncherNode>,
    editing: Boolean,
    nestedLimit: Int,
    actions: NodeActions,
    modifier: Modifier = Modifier,
    iconSize: Dp = 58.dp,
    minCell: Dp = 92.dp,
    moveOut: MoveOutTarget? = null,
    scroll: ScrollState? = null,
    selectedKey: String? = null,
) {
    val labelHeight = rememberLabelHeight()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val available = maxWidth
        val columns = (available / minCell).toInt().coerceIn(3, 5)
        val rowHeight = iconSize + labelHeight + 34.dp
        val rows = maxOf(1, (nodes.size + columns - 1) / columns)
        val slots = remember(nodes.size, constraints, density, labelHeight) {
            with(density) {
                val cell = constraints.maxWidth.toFloat() / columns
                val icon = iconSize.toPx()
                List(nodes.size) { index ->
                    val left = cell * (index % columns) + (cell - icon) / 2f
                    val top = rowHeight.toPx() * (index / columns) + 14.dp.toPx()
                    Rect(left, top, left + icon, top + icon)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(rowHeight * rows)) {
            EditableNodes(
                nodes = nodes,
                slots = slots,
                itemWidth = minOf(available / columns, 96.dp),
                iconSize = iconSize,
                labelHeight = labelHeight,
                labelColor = MaterialTheme.colorScheme.onSurface,
                editing = editing,
                nestedLimit = nestedLimit,
                actions = actions,
                modifier = Modifier.fillMaxWidth().height(rowHeight * rows),
                moveOut = moveOut,
                scroll = scroll,
                selectedKey = selectedKey,
            )
        }
    }
}
