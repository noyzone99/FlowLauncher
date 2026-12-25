package dev.noyzone99.flowlauncher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.ui.editor.MoveOutTarget
import dev.noyzone99.flowlauncher.ui.editor.NodeActions
import dev.noyzone99.flowlauncher.ui.editor.NodeGrid

/** Traditional folder of the Home. [path] changes when a subfolder is entered or left. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderPanel(
    folder: Folder,
    path: List<String>,
    editing: Boolean,
    canMoveOut: Boolean,
    actions: NodeActions,
    onBack: () -> Unit,
    onEditingChange: (Boolean) -> Unit,
    onRename: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val moveOut = remember { MoveOutTarget() }
    moveOut.allowed = canMoveOut
    Column(modifier.padding(horizontal = 20.dp).widthIn(max = 460.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // The space is always reserved: the icons must not move when a drag begins.
        Box(Modifier.height(68.dp), contentAlignment = Alignment.TopCenter) { MoveOutPill(moveOut) }
        Surface(shape = RoundedCornerShape(36.dp), color = colors.surfaceContainerHigh, shadowElevation = 6.dp) {
            Column(Modifier.padding(top = 14.dp, bottom = 10.dp)) {
                Row(Modifier.padding(start = 12.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (path.size > 1) {
                        IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                    }
                    Text(
                        folder.name,
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClickLabel = stringResource(R.string.rename), onClick = onRename)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AnimatedVisibility(editing) {
                        FilledTonalIconButton(onAdd) { Icon(Icons.Rounded.Add, stringResource(R.string.add_apps)) }
                    }
                    IconButton({ onEditingChange(!editing) }) {
                        if (editing) Icon(Icons.Rounded.Check, stringResource(R.string.done))
                        else Icon(Icons.Rounded.Edit, stringResource(R.string.edit))
                    }
                }
                AnimatedContent(
                    targetState = path,
                    contentKey = { it },
                    transitionSpec = {
                        val direction = if (targetState.size >= initialState.size) 1 else -1
                        (slideInHorizontally { it / 5 * direction } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 5 * direction } + fadeOut())
                    },
                    label = "level",
                ) { level ->
                    // The outgoing level keeps its last contents while it leaves.
                    val shown = if (level == path) folder else remember { folder }
                    val scroll = rememberScrollState()
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = 130.dp, max = 430.dp)
                            .verticalScroll(scroll).padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        if (shown.children.isEmpty()) {
                            Text(
                                stringResource(R.string.folder_empty),
                                Modifier.padding(24.dp),
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        NodeGrid(shown.children, editing, Int.MAX_VALUE, actions, moveOut = moveOut, scroll = scroll)
                    }
                }
            }
        }
    }
}

/** Destination shown only while an element of a nested level is being dragged. */
@Composable
fun MoveOutPill(target: MoveOutTarget, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    AnimatedVisibility(target.active, modifier, enter = fadeIn(), exit = fadeOut()) {
        val refused = target.hovered && !target.allowed
        Surface(
            Modifier.onGloballyPositioned { target.windowBounds = it.boundsInWindow() },
            shape = RoundedCornerShape(28.dp),
            color = when {
                refused -> colors.errorContainer
                target.hovered -> colors.primary
                else -> colors.primaryContainer
            },
            shadowElevation = 6.dp,
        ) {
            Box(Modifier.heightIn(min = 56.dp).padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(if (!target.allowed) R.string.move_out_full else R.string.move_out),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}
