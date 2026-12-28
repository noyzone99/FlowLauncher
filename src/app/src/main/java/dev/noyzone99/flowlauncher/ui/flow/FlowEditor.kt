package dev.noyzone99.flowlauncher.ui.flow

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.editor.NodeEdit
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import dev.noyzone99.flowlauncher.domain.model.TreeLimits
import dev.noyzone99.flowlauncher.ui.common.RenameDialog
import dev.noyzone99.flowlauncher.ui.common.label
import dev.noyzone99.flowlauncher.ui.editor.AppPicker
import dev.noyzone99.flowlauncher.ui.editor.EditableNodes
import dev.noyzone99.flowlauncher.ui.editor.MoveOutTarget
import dev.noyzone99.flowlauncher.ui.editor.NodeActions
import dev.noyzone99.flowlauncher.ui.editor.rememberLabelHeight
import dev.noyzone99.flowlauncher.ui.home.EditPanel
import dev.noyzone99.flowlauncher.ui.home.MoveOutPill
import dev.noyzone99.flowlauncher.ui.home.PanelAction
import dev.noyzone99.flowlauncher.ui.home.PanelIcons
import dev.noyzone99.flowlauncher.ui.home.SwapSheet
import dev.noyzone99.flowlauncher.ui.theme.LocalPanelShadow

/** Editing of the open Flow in its own place, one level at a time, like the favorites of the Home. */
@Stable
class FlowEditState(private val flow: FlowController) {
    var editing by mutableStateOf(false)
        private set
    var selectedKey by mutableStateOf<String?>(null)

    /** Part of the screen covered by the panel at the bottom, for what has to stay above it. */
    var covered by mutableStateOf(0.dp)
    internal val moveOut = MoveOutTarget()
    internal var adding by mutableStateOf(false)
    internal var replacing by mutableStateOf<String?>(null)
    internal var renaming by mutableStateOf<List<String>?>(null)
    internal var swapping by mutableStateOf<LauncherNode?>(null)

    /** Position of an app just put in a new folder, or -1. */
    internal var wrapped = -1

    /** Folders open in the Flow, whose last one is being edited. */
    val path: List<String> get() = flow.state.path
    val level: List<LauncherNode> get() = NodeTree.childrenAt(flow.roots, path).orEmpty()

    /** The icons can be touched one by one only when no transition moves them. */
    val settled by derivedStateOf {
        val state = flow.state
        state.open && state.settle == null && state.viewPath == state.path && state.fold == 1f && (state.path.isEmpty() || state.child == 1f)
    }

    fun start(selected: String? = null) {
        editing = true
        selectedKey = selected
    }

    fun stop() {
        editing = false
        selectedKey = null
        adding = false
        replacing = null
        renaming = null
        swapping = null
    }

    fun open(folder: Folder) {
        val index = level.indexOfFirst { it.key == folder.key }
        selectedKey = null
        if (index >= 0) flow.activate(index)
    }
}

@Composable
fun rememberFlowEditState(flow: FlowController): FlowEditState = remember(flow) { FlowEditState(flow) }

/** Changes to the Flow, all applied to the level at the given path. */
@Stable
class FlowEditActions(
    val onEdit: (List<String>, NodeEdit) -> Boolean,
    /** Reports a change already applied, which can be undone. */
    val onUndoable: (String) -> Unit,
    val onMessage: (Int) -> Unit,
    val onRename: (List<String>, String) -> Unit,
    val onInfo: (AppKey) -> Unit,
    val nameOf: (LauncherNode) -> String,
)

/** Takes an element to the level above, asking who makes room for it when needed. */
private fun FlowEditState.raise(flow: FlowController, node: LauncherNode, limits: TreeLimits, actions: FlowEditActions, resources: Resources) {
    if (path.isEmpty()) return
    val above = path.dropLast(1)
    val parent = NodeTree.childrenAt(flow.roots, above).orEmpty()
    val room = parent.size < limits.at(above.size) || parent.any { it.key == node.key } ||
        NodeTree.leavesNothing(parent, path.takeLast(1), node.key)
    when {
        room -> if (actions.onEdit(path, NodeEdit.Raise(node.key))) {
            selectedKey = null
            actions.onUndoable(resources.getString(R.string.raised, actions.nameOf(node)))
        }
        parent.none { it is AppShortcut } -> actions.onMessage(R.string.move_out_full)
        else -> swapping = node
    }
}

private fun FlowEditState.remove(node: LauncherNode, actions: FlowEditActions, resources: Resources) {
    if (!actions.onEdit(path, NodeEdit.Remove(node.key))) return
    if (selectedKey == node.key) selectedKey = null
    actions.onUndoable(resources.getString(R.string.removed, actions.nameOf(node)))
}

/**
 * The elements of the current level, in the places the Flow gives them. Until the editing begins they
 * are invisible: they only wait for the long press that starts it, and that can already be a drag.
 */
@Composable
fun FlowEditNodes(flow: FlowController, state: FlowEditState, limits: TreeLimits, actions: FlowEditActions) {
    val scene = flow.scene
    val viewport = flow.viewport
    if (!state.settled || scene == null || viewport == null) return
    val resources = LocalResources.current
    val density = LocalDensity.current.density
    val path = state.path
    val placed = remember(scene, path) { scene.nodes.filter { it.depth == path.size }.sortedBy { it.index } }
    val slots = remember(placed, viewport, density) {
        placed.map {
            val icon = it.center - Offset(0f, (viewport.nodeHeight - viewport.iconSize) / 2f)
            Rect(icon * density, viewport.iconSize / 2f * density)
        }
    }
    if (state.editing) Box(Modifier.fillMaxSize().pointerInput(state) { detectTapGestures { state.stop() } })
    EditableNodes(
        nodes = placed.map { it.node },
        slots = slots,
        itemWidth = FlowNodeWidth,
        iconSize = viewport.iconSize.dp,
        labelHeight = rememberLabelHeight(),
        labelColor = MaterialTheme.colorScheme.onSurface,
        labelShadow = LocalPanelShadow.current,
        editing = state.editing,
        nestedLimit = limits.nested,
        selectedKey = state.selectedKey.takeIf { state.editing },
        moveOut = state.moveOut.takeIf { path.isNotEmpty() },
        actions = NodeActions(
            onTap = { node, _ -> if (state.editing) state.selectedKey = node.key.takeIf { it != state.selectedKey } },
            onEdit = { edit ->
                val out = (edit as? NodeEdit.MoveOut)?.let { move -> state.level.firstOrNull { it.key == move.key } }
                if (out != null) {
                    state.raise(flow, out, limits, actions, resources)
                    false
                } else {
                    actions.onEdit(path, edit)
                }
            },
            onLongPress = { state.start(it.key) },
            onRemove = { state.remove(it, actions, resources) },
        ),
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (state.editing) 1f else 0f }
            .then(if (state.editing) Modifier else Modifier.clearAndSetSemantics { }),
    )
}

/** Panel, destination of the drags and dialogs of the editing. [top] is the space taken by the heading. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FlowEditLayer(flow: FlowController, state: FlowEditState, limits: TreeLimits, top: Dp, actions: FlowEditActions, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    val density = LocalDensity.current
    val motion = MaterialTheme.motionScheme
    val open = flow.open
    LaunchedEffect(open) { if (!open) state.stop() }

    val path = state.path
    val level = state.level
    val folder = NodeTree.foldersOn(flow.roots, path).lastOrNull()
    Box(modifier.fillMaxSize()) {
        // The first level is in the lower part of the screen, the others in the upper one.
        for (atTop in listOf(true, false)) {
            AnimatedVisibility(
                visible = state.editing && path.isEmpty() == atTop,
                modifier = if (atTop) {
                    Modifier.align(Alignment.TopCenter).padding(top = top)
                } else {
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)
                        .onSizeChanged { state.covered = with(density) { it.height.toDp() } }
                },
                enter = slideInVertically(motion.defaultSpatialSpec()) { if (atTop) -it else it } + fadeIn(),
                exit = slideOutVertically(motion.defaultSpatialSpec()) { if (atTop) -it else it } + fadeOut(),
            ) {
                FlowEditPanel(flow, state, level, folder, path, limits, actions)
            }
        }
        // Over the folder being edited, between its elements and the panel.
        flow.scene?.nodes?.takeIf { path.isNotEmpty() }?.let { nodes ->
            val bottom = nodes.filter { it.depth == path.size }.maxOfOrNull { it.center.y } ?: return@let
            val viewport = flow.viewport ?: return@let
            MoveOutPill(state.moveOut, Modifier.align(Alignment.TopCenter).absoluteOffset(y = (bottom + viewport.nodeHeight / 2f + 14f).dp))
        }
    }

    if (state.adding || state.replacing != null) {
        val replaced = state.replacing
        AppPicker(
            title = stringResource(if (replaced != null) R.string.replace_app else R.string.add_apps),
            capacity = limits.at(path.size) - level.size,
            excluded = remember(level) { level.map { it.key }.toSet() },
            immediate = replaced != null,
            onDismiss = { state.adding = false; state.replacing = null },
            onPick = { nodes ->
                state.adding = false
                state.replacing = null
                val change = if (replaced == null) NodeEdit.Add(nodes) else NodeEdit.Replace(replaced, nodes.single())
                if (actions.onEdit(path, change) && replaced != null) state.selectedKey = nodes.single().key
            },
        )
    }
    state.renaming?.let { target ->
        NodeTree.foldersOn(flow.roots, target).lastOrNull()?.let { renamed ->
            RenameDialog(stringResource(R.string.rename_folder), renamed.name, { state.renaming = null }) { actions.onRename(target, it) }
        }
    }
    state.swapping?.let { node ->
        val above = NodeTree.foldersOn(flow.roots, path.dropLast(1)).lastOrNull()?.name ?: stringResource(R.string.flow_title)
        SwapSheet(
            text = stringResource(R.string.swap_level_text, above, actions.nameOf(node), folder?.name.orEmpty()),
            favorites = NodeTree.childrenAt(flow.roots, path.dropLast(1)).orEmpty().filterIsInstance<AppShortcut>(),
            onDismiss = { state.swapping = null },
            onPick = { chosen ->
                state.swapping = null
                if (actions.onEdit(path, NodeEdit.Raise(node.key, chosen.key))) {
                    state.selectedKey = null
                    actions.onUndoable(resources.getString(R.string.swapped_level, actions.nameOf(node), actions.nameOf(chosen)))
                }
            },
        )
    }
    BackHandler(state.editing) { state.stop() }
}

@Composable
private fun FlowEditPanel(
    flow: FlowController,
    state: FlowEditState,
    level: List<LauncherNode>,
    folder: Folder?,
    path: List<String>,
    limits: TreeLimits,
    actions: FlowEditActions,
) {
    val resources = LocalResources.current
    val selected = level.firstOrNull { it.key == state.selectedKey }
    val limit = maxOf(limits.at(path.size), level.size)
    EditPanel(
        title = selected?.label() ?: folder?.name ?: stringResource(R.string.edit_flow),
        subtitle = when (selected) {
            null -> stringResource(R.string.folder_edit_hint, level.size, limit)
            is Folder -> pluralStringResource(R.plurals.folder_items, selected.children.size, selected.children.size)
            is AppShortcut -> stringResource(R.string.edit_hint)
        },
        actions = buildList {
            if (selected == null) {
                add(PanelAction(PanelIcons.Add, stringResource(R.string.add), level.size < limit) { state.adding = true })
                if (folder != null) add(PanelAction(PanelIcons.Rename, stringResource(R.string.rename)) { state.renaming = path })
                return@buildList
            }
            when (selected) {
                is Folder -> {
                    add(PanelAction(PanelIcons.Open, stringResource(R.string.open)) { state.open(selected) })
                    add(PanelAction(PanelIcons.Rename, stringResource(R.string.rename)) { state.renaming = path + selected.id })
                }
                is AppShortcut -> add(
                    PanelAction(PanelIcons.Wrap, stringResource(R.string.wrap)) {
                        val index = level.indexOfFirst { it.key == selected.key }
                        // The new folder stays selected, ready to be renamed or opened.
                        if (actions.onEdit(path, NodeEdit.Wrap(selected.key))) state.wrapped = index
                    },
                )
            }
            if (path.isNotEmpty()) {
                add(PanelAction(PanelIcons.Extract, stringResource(R.string.raise)) { state.raise(flow, selected, limits, actions, resources) })
            }
            if (selected is AppShortcut) {
                add(PanelAction(PanelIcons.Replace, stringResource(R.string.replace)) { state.replacing = selected.key })
                add(PanelAction(PanelIcons.Info, stringResource(R.string.info)) { actions.onInfo(selected.app) })
            }
            add(PanelAction(PanelIcons.Remove, stringResource(R.string.remove)) { state.remove(selected, actions, resources) })
        },
        onDone = state::stop,
    )
    // The key of a new folder is known only once the change reaches the Flow.
    LaunchedEffect(level) {
        val made = level.getOrNull(state.wrapped)
        if (made is Folder) state.selectedKey = made.key
        state.wrapped = -1
    }
}
