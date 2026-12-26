package dev.noyzone99.flowlauncher.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.ui.common.NodeItem
import dev.noyzone99.flowlauncher.ui.common.label
import dev.noyzone99.flowlauncher.ui.editor.rememberLabelHeight
import kotlinx.coroutines.launch

/** Asks which favorite gives its place on a full Home to [node], and takes the one it leaves in [folder]. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SwapSheet(node: LauncherNode, folder: String, favorites: List<LauncherNode>, onDismiss: () -> Unit, onPick: (LauncherNode) -> Unit) {
    val sheet = rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val labelHeight = rememberLabelHeight()
    ModalBottomSheet(onDismiss, sheetState = sheet) {
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.swap_title), style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                stringResource(R.string.swap_text, node.label(), folder),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(84.dp),
            modifier = Modifier.navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(favorites, key = { it.key }) { favorite ->
                NodeItem(
                    favorite, 54.dp, labelHeight, MaterialTheme.colorScheme.onSurface,
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(role = Role.Button) { scope.launch { sheet.hide() }.invokeOnCompletion { onPick(favorite) } }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                )
            }
        }
    }
}
