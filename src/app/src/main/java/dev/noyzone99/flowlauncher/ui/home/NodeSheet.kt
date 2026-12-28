package dev.noyzone99.flowlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.ui.common.ItemLabel
import dev.noyzone99.flowlauncher.ui.common.NodeItem
import dev.noyzone99.flowlauncher.ui.editor.rememberLabelHeight
import kotlinx.coroutines.launch

/** Asks to choose one of the [nodes], for the reason given by [title] and [text]. With [onNew] a new folder is a choice too. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NodeSheet(
    title: String,
    text: String,
    nodes: List<LauncherNode>,
    onDismiss: () -> Unit,
    onNew: (() -> Unit)? = null,
    onPick: (LauncherNode) -> Unit,
) {
    val sheet = rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val labelHeight = rememberLabelHeight()
    val colors = MaterialTheme.colorScheme

    fun Modifier.choice(onChoose: () -> Unit) = this
        .clip(RoundedCornerShape(20.dp))
        .clickable(role = Role.Button) { scope.launch { sheet.hide() }.invokeOnCompletion { onChoose() } }
        .padding(horizontal = 4.dp, vertical = 10.dp)

    ModalBottomSheet(onDismiss, sheetState = sheet) {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(84.dp),
            modifier = Modifier.navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (onNew != null) item {
                Column(Modifier.choice(onNew), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(54.dp).background(colors.primaryContainer, RoundedCornerShape(percent = 36)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(PanelIcons.Wrap, null, tint = colors.onPrimaryContainer)
                    }
                    ItemLabel(stringResource(R.string.create_folder), colors.onSurface, Modifier.padding(top = 6.dp).height(labelHeight).fillMaxWidth())
                }
            }
            items(nodes, key = { it.key }) { node ->
                NodeItem(node, 54.dp, labelHeight, colors.onSurface, Modifier.choice { onPick(node) })
            }
        }
    }
}
