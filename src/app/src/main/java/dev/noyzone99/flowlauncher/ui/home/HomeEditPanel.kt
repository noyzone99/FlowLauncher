package dev.noyzone99.flowlauncher.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R

class PanelAction(val icon: ImageVector, val label: String, val enabled: Boolean = true, val onClick: () -> Unit)

/** Contextual panel of the edit modes. It describes the selection and offers its actions, above an optional [footer]. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EditPanel(
    title: String,
    subtitle: String,
    actions: List<PanelAction>,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    footer: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = colors.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(title to subtitle, Modifier.weight(1f), label = "selection") { (heading, detail) ->
                    Column(Modifier.padding(start = 8.dp, end = 12.dp)) {
                        Text(heading, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
                Button(onDone) { Text(stringResource(R.string.done)) }
            }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                // Four labels are as many as a phone can show in a row.
                maxItemsInEachRow = if (actions.size > 4) 3 else 4,
            ) {
                for (action in actions) {
                    Surface(
                        onClick = action.onClick,
                        enabled = action.enabled,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surfaceContainerHighest,
                        contentColor = if (action.enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f),
                    ) {
                        Column(
                            Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(action.icon, null, Modifier.size(24.dp))
                            Text(
                                action.label,
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            footer()
        }
    }
}

object PanelIcons {
    val Add = Icons.Rounded.Add
    val Info = Icons.Outlined.Info
    val Rename = Icons.Rounded.DriveFileRenameOutline
    val Open = Icons.Rounded.FolderOpen
    val Wrap = Icons.Rounded.CreateNewFolder
    val Extract = Icons.AutoMirrored.Rounded.DriveFileMove
    val Remove = Icons.Rounded.RemoveCircleOutline
    val Replace = Icons.Rounded.SwapHoriz
    val Settings = Icons.Rounded.Tune
}
