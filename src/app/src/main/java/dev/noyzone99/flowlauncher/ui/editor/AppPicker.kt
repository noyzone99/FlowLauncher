package dev.noyzone99.flowlauncher.ui.editor

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.data.normalizedForSearch
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.ui.common.LocalCatalog
import dev.noyzone99.flowlauncher.ui.common.NodeItem
import dev.noyzone99.flowlauncher.ui.common.SearchField
import kotlinx.coroutines.launch

/**
 * Graphic selector of installed apps and, for the Home, of its parked folders. [capacity] is how
 * many elements can be chosen; with one the choice is immediate.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppPicker(
    title: String,
    capacity: Int,
    excluded: Set<String>,
    onDismiss: () -> Unit,
    onPick: (List<LauncherNode>) -> Unit,
    folders: List<Folder> = emptyList(),
    immediate: Boolean = false,
) {
    val sheet = rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val catalog = LocalCatalog.current
    val search = rememberTextFieldState()
    val query = search.text.toString()
    var selected by remember { mutableStateOf(emptyList<LauncherNode>()) }
    val apps = remember(catalog, query, excluded) {
        catalog.apps.filter { it.matches(query) }.map { AppShortcut(it.key) }.filter { it.key !in excluded }
    }
    val shownFolders = remember(folders, query) {
        folders.filter { query.normalizedForSearch() in it.name.normalizedForSearch() }
    }

    fun finish(nodes: List<LauncherNode>) {
        scope.launch { sheet.hide() }.invokeOnCompletion { onPick(nodes) }
    }

    fun toggle(node: LauncherNode) {
        when {
            immediate -> finish(listOf(node))
            node in selected -> selected = selected - node
            selected.size < capacity -> selected = selected + node
        }
    }

    ModalBottomSheet(onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxHeight(0.92f).imePadding()) {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmallEmphasized)
                if (!immediate) {
                    Text(
                        if (capacity < catalog.apps.size) pluralStringResource(R.plurals.picker_capacity, capacity, selected.size, capacity)
                        else pluralStringResource(R.plurals.picker_selected, selected.size, selected.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(84.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (shownFolders.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.picker_folders)) }
                    items(shownFolders, key = { it.key }) { PickerItem(it, it in selected) { toggle(it) } }
                    item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.picker_apps)) }
                }
                items(apps, key = { it.key }) { PickerItem(it, it in selected) { toggle(it) } }
                if (apps.isEmpty() && shownFolders.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            stringResource(R.string.search_empty, query),
                            Modifier.padding(24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Row(
                Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchField(search, stringResource(R.string.search_apps), Modifier.weight(1f))
                if (!immediate) {
                    Button({ finish(selected) }, enabled = selected.isNotEmpty()) { Text(stringResource(R.string.add)) }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) = Text(
    text,
    Modifier.padding(start = 8.dp, top = 8.dp, bottom = 4.dp),
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
)

@Composable
private fun PickerItem(node: LauncherNode, selected: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(if (selected) colors.secondaryContainer else colors.secondaryContainer.copy(alpha = 0f), label = "selection")
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .toggleable(selected, role = Role.Checkbox) { onToggle() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        NodeItem(node, 54.dp, 18.dp, colors.onSurface, Modifier.padding(horizontal = 4.dp))
        if (selected) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = null,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 8.dp).size(22.dp).background(colors.secondaryContainer, CircleShape),
                tint = colors.primary,
            )
        }
    }
}
