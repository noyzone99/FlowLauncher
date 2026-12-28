package dev.noyzone99.flowlauncher.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.data.LauncherTree
import dev.noyzone99.flowlauncher.domain.editor.NodeEdit
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.LauncherConfig
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import dev.noyzone99.flowlauncher.ui.common.LocalCatalog
import dev.noyzone99.flowlauncher.ui.common.LocalHaptics
import dev.noyzone99.flowlauncher.ui.common.LocalServices
import dev.noyzone99.flowlauncher.ui.common.RenameDialog
import dev.noyzone99.flowlauncher.ui.editor.AppPicker
import dev.noyzone99.flowlauncher.ui.editor.MoveOutTarget
import dev.noyzone99.flowlauncher.ui.editor.NodeActions
import dev.noyzone99.flowlauncher.ui.editor.NodeGrid
import dev.noyzone99.flowlauncher.ui.home.MoveOutPill
import kotlinx.coroutines.launch

/** Graphic editor of one of the trees. Home and Flow share the interaction, never the data. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TreeEditorScreen(tree: LauncherTree, config: LauncherConfig, onBack: () -> Unit) {
    val services = LocalServices.current
    val catalog = LocalCatalog.current
    val haptics = LocalHaptics.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val stored = tree.roots(config)
    val roots = remember(stored, catalog) { NodeTree.visible(stored) { it in catalog } }
    var requested by remember { mutableStateOf(emptyList<String>()) }
    val folders = NodeTree.foldersOn(roots, requested)
    val path = folders.map { it.id }
    val level = folders.lastOrNull()?.children ?: roots
    val limits = tree.limits(config)
    // A level filled during the experiment keeps what it has.
    val limit = maxOf(limits.at(path.size), level.size)
    val title = folders.lastOrNull()?.name ?: stringResource(if (tree == LauncherTree.Home) R.string.edit_home else R.string.edit_flow)

    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Folder?>(null) }
    val moveOut = remember { MoveOutTarget() }
    moveOut.allowed = path.isEmpty() ||
        folders.last().children.size == 1 ||
        (folders.getOrNull(folders.size - 2)?.children ?: roots).size < limits.at(path.size - 1)

    fun edit(edit: NodeEdit): Boolean = services.trees.apply(tree, path, edit).also { accepted ->
        if (!accepted) {
            haptics.reject()
            snackbar.currentSnackbarData?.dismiss()
            scope.launch { snackbar.showSnackbar(resources.getString(R.string.edit_refused)) }
        }
    }

    fun remove(node: LauncherNode, name: String) {
        if (!edit(NodeEdit.Remove(node.key))) return
        snackbar.currentSnackbarData?.dismiss()
        scope.launch {
            val result = snackbar.showSnackbar(
                resources.getString(R.string.removed, name),
                resources.getString(R.string.undo),
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) services.trees.restore(tree, config)
        }
    }

    BackHandler(path.isNotEmpty()) { requested = path.dropLast(1) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(title, maxLines = 1) },
                subtitle = {
                    Text(
                        if (limit == Int.MAX_VALUE) pluralStringResource(R.plurals.folder_items, level.size, level.size)
                        else stringResource(R.string.home_capacity, level.size, limit),
                    )
                },
                navigationIcon = {
                    IconButton({ if (path.isEmpty()) onBack() else requested = path.dropLast(1) }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    if (path.isNotEmpty()) {
                        IconButton({ renaming = true }) { Icon(Icons.Rounded.DriveFileRenameOutline, stringResource(R.string.rename)) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
        floatingActionButtonPosition = if (config.preferences.hand == Hand.Right) FabPosition.End else FabPosition.Start,
        floatingActionButton = {
            if (level.size < limit) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.add_apps)) },
                    icon = { Icon(Icons.Rounded.Add, null) },
                    onClick = { adding = true },
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val scroll = rememberScrollState()
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Breadcrumbs(stringResource(if (tree == LauncherTree.Home) R.string.home else R.string.flow_title), folders) { depth ->
                    requested = path.take(depth)
                }
                AnimatedContent(
                    targetState = path,
                    transitionSpec = {
                        val direction = if (targetState.size >= initialState.size) 1 else -1
                        (slideInHorizontally { it / 4 * direction } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 4 * direction } + fadeOut())
                    },
                    label = "level",
                ) { shownPath ->
                    val nodes = if (shownPath == path) level else remember { level }
                    Surface(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.surfaceBright,
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            if (nodes.isEmpty()) {
                                Text(
                                    stringResource(R.string.folder_empty),
                                    Modifier.padding(20.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            NodeGrid(
                                nodes = nodes,
                                editing = true,
                                nestedLimit = limits.nested,
                                actions = editorActions(
                                    onOpen = { requested = path + it.id },
                                    onEdit = ::edit,
                                    onRemove = { node, name ->
                                        if (node is Folder && node.children.isNotEmpty()) removing = node else remove(node, name)
                                    },
                                ),
                                moveOut = moveOut.takeIf { path.isNotEmpty() },
                                scroll = scroll,
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.editor_hint),
                    Modifier.padding(horizontal = 32.dp, vertical = 20.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MoveOutPill(moveOut, Modifier.align(Alignment.TopCenter))
        }
    }

    if (adding) {
        AppPicker(
            title = stringResource(R.string.add_apps),
            capacity = if (limit == Int.MAX_VALUE) catalog.apps.size else limit - level.size,
            excluded = remember(level) { level.map { it.key }.toSet() },
            folders = if (tree == LauncherTree.Home && path.isEmpty()) config.home.parkedFolders else emptyList(),
            onDismiss = { adding = false },
            onPick = { adding = false; edit(NodeEdit.Add(it)) },
        )
    }
    if (renaming) {
        folders.lastOrNull()?.let { folder ->
            RenameDialog(stringResource(R.string.rename_folder), folder.name, { renaming = false }) { services.trees.rename(tree, path, it) }
        }
    }
    removing?.let { folder ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.remove_folder_title, folder.name)) },
            text = { Text(stringResource(R.string.remove_folder_text)) },
            confirmButton = { TextButton({ removing = null; remove(folder, folder.name) }) { Text(stringResource(R.string.remove)) } },
            dismissButton = { TextButton({ removing = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun editorActions(onOpen: (Folder) -> Unit, onEdit: (NodeEdit) -> Boolean, onRemove: (LauncherNode, String) -> Unit): NodeActions {
    val catalog = LocalCatalog.current
    return NodeActions(
        onTap = { node, _ -> if (node is Folder) onOpen(node) },
        onEdit = onEdit,
        onRemove = { node ->
            onRemove(node, when (node) { is Folder -> node.name; is AppShortcut -> catalog[node.app]?.label.orEmpty() })
        },
    )
}

@Composable
private fun Breadcrumbs(root: String, folders: List<Folder>, onSelect: (Int) -> Unit) {
    if (folders.isEmpty()) return
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        (listOf(root) + folders.map { it.name }).forEachIndexed { depth, name ->
            if (depth > 0) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton({ onSelect(depth) }, enabled = depth < folders.size) { Text(name) }
        }
    }
}
