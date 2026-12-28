package dev.noyzone99.flowlauncher.ui.flow

import android.content.res.Resources
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import dev.noyzone99.flowlauncher.domain.layout.FlowScene
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.FlowEditor
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import dev.noyzone99.flowlauncher.domain.model.TreeLimits
import dev.noyzone99.flowlauncher.ui.common.ConnectedChoice
import dev.noyzone99.flowlauncher.ui.common.RenameDialog
import dev.noyzone99.flowlauncher.ui.common.label
import dev.noyzone99.flowlauncher.ui.editor.AppPicker
import dev.noyzone99.flowlauncher.ui.editor.EditableNodes
import dev.noyzone99.flowlauncher.ui.editor.MoveOutTarget
import dev.noyzone99.flowlauncher.ui.editor.NodeActions
import dev.noyzone99.flowlauncher.ui.editor.NodeGrid
import dev.noyzone99.flowlauncher.ui.editor.rememberLabelHeight
import dev.noyzone99.flowlauncher.ui.home.EditPanel
import dev.noyzone99.flowlauncher.ui.home.MoveOutPill
import dev.noyzone99.flowlauncher.ui.home.NodeSheet
import dev.noyzone99.flowlauncher.ui.home.PanelAction
import dev.noyzone99.flowlauncher.ui.home.PanelIcons
import dev.noyzone99.flowlauncher.ui.theme.LocalPanelShadow

/**
 * Editing of the open Flow, one level at a time, like the favorites of the Home. The two editors share
 * everything but the places of the elements: on the branches, or on a grid.
 */
@Stable
class FlowEditState(private val flow: FlowController) {
    var editing by mutableStateOf(false)
        private set
    var editor by mutableStateOf(FlowEditor.Visual)
    val grid: Boolean get() = editing && editor == FlowEditor.Grid
    var selectedKey by mutableStateOf<String?>(null)

    /** Part of the screen covered by the panel at the bottom, for what has to stay above it. */
    var covered by mutableStateOf(0.dp)
    internal val moveOut = MoveOutTarget()
    internal var adding by mutableStateOf(false)
    internal var replacing by mutableStateOf<String?>(null)
    internal var renaming by mutableStateOf<List<String>?>(null)
    internal var swapping by mutableStateOf<LauncherNode?>(null)
    internal var moving by mutableStateOf<LauncherNode?>(null)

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

    fun start(editor: FlowEditor, selected: String? = null) {
        this.editor = editor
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
        moving = null
    }

    fun open(folder: Folder) {
        val index = level.indexOfFirst { it.key == folder.key }
        if (index >= 0) flow.activate(index)
    }

    /** A second tap opens a folder and leaves an app. */
    internal fun tap(node: LauncherNode) = when {
        node.key != selectedKey -> selectedKey = node.key
        node is Folder -> open(node)
        else -> selectedKey = null
    }

    internal fun tapOutside() = if (selectedKey != null) selectedKey = null else stop()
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
    val onEditor: (FlowEditor) -> Unit,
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

/** Puts an app in a folder of its level, or in a new one when there is none. */
private fun FlowEditState.moveToFolder(app: AppShortcut, limits: TreeLimits, actions: FlowEditActions) {
    if (NodeTree.hosts(level, app.key, limits.nested).isEmpty()) wrap(app, actions) else moving = app
}

/** The new folder stays selected, ready to be renamed or opened. */
private fun FlowEditState.wrap(app: LauncherNode, actions: FlowEditActions) {
    val index = level.indexOfFirst { it.key == app.key }
    if (actions.onEdit(path, NodeEdit.Wrap(app.key))) wrapped = index
}

private fun FlowEditState.remove(node: LauncherNode, actions: FlowEditActions, resources: Resources) {
    if (!actions.onEdit(path, NodeEdit.Remove(node.key))) return
    if (selectedKey == node.key) selectedKey = null
    actions.onUndoable(resources.getString(R.string.removed, actions.nameOf(node)))
}

private fun FlowEditState.nodeActions(flow: FlowController, limits: TreeLimits, actions: FlowEditActions, resources: Resources) = NodeActions(
    onTap = { node, _ -> if (editing) tap(node) },
    onEdit = { edit ->
        val out = (edit as? NodeEdit.MoveOut)?.let { move -> level.firstOrNull { it.key == move.key } }
        if (out != null) {
            raise(flow, out, limits, actions, resources)
            false
        } else {
            actions.onEdit(path, edit)
        }
    },
    // Already on the branches, where the same touch can go on as a drag.
    onLongPress = { if (editing) selectedKey = it.key else start(FlowEditor.Visual, it.key) },
    onRemove = { remove(it, actions, resources) },
)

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
    // Around the elements, or it would not get the touches that miss them.
    val outside = if (state.editing) Modifier.pointerInput(state) { detectTapGestures { state.tapOutside() } } else Modifier
    Box(Modifier.fillMaxSize().then(outside)) {
        EditableNodes(
            nodes = placed.map { it.node },
            slots = slots,
            itemWidth = (placed.firstOrNull()?.width ?: FlowScene.NODE_WIDTH).dp,
            iconSize = viewport.iconSize.dp,
            labelHeight = rememberLabelHeight(),
            labelColor = MaterialTheme.colorScheme.onSurface,
            labelShadow = LocalPanelShadow.current,
            editing = state.editing,
            nestedLimit = limits.nested,
            selectedKey = state.selectedKey.takeIf { state.editing },
            moveOut = state.moveOut.takeIf { path.isNotEmpty() },
            actions = state.nodeActions(flow, limits, actions, resources),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (state.editing) 1f else 0f }
                .then(if (state.editing) Modifier else Modifier.clearAndSetSemantics { }),
        )
    }
}

/** The elements of the current level on a grid, between the heading, [top] high, and the panel. */
@Composable
fun FlowEditGrid(flow: FlowController, state: FlowEditState, limits: TreeLimits, top: Dp, actions: FlowEditActions) {
    val resources = LocalResources.current
    val path = state.path
    val scroll = rememberScrollState()
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(state) { detectTapGestures { state.tapOutside() } }
            .padding(top = top)
            .navigationBarsPadding()
            .padding(bottom = state.covered + 28.dp),
    ) {
        AnimatedContent(
            targetState = path,
            modifier = Modifier.verticalScroll(scroll),
            transitionSpec = {
                val direction = if (targetState.size >= initialState.size) 1 else -1
                (slideInHorizontally { it / 4 * direction } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 * direction } + fadeOut())
            },
            label = "level",
        ) { shownPath ->
            val nodes = NodeTree.childrenAt(flow.roots, shownPath).orEmpty()
            Surface(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceBright,
            ) {
                if (nodes.isEmpty()) {
                    Text(stringResource(R.string.folder_empty), Modifier.padding(32.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    NodeGrid(
                        nodes = nodes,
                        editing = true,
                        nestedLimit = limits.nested,
                        actions = state.nodeActions(flow, limits, actions, resources),
                        modifier = Modifier.padding(12.dp),
                        moveOut = state.moveOut.takeIf { path.isNotEmpty() },
                        scroll = scroll,
                        selectedKey = state.selectedKey,
                    )
                }
            }
        }
    }
}

/** Panel, destination of the drags and dialogs of the editing. [top] is the space taken by the heading. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FlowEditLayer(flow: FlowController, state: FlowEditState, limits: TreeLimits, top: Dp, actions: FlowEditActions, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    val density = LocalDensity.current
    val motion = MaterialTheme.motionScheme
    val open = flow.open
    // Read again: the Flow may have been opened to be edited after this composition.
    LaunchedEffect(open) { if (!flow.open) state.stop() }

    val path = state.path
    LaunchedEffect(path) { state.selectedKey = null }
    val level = state.level
    val folder = NodeTree.foldersOn(flow.roots, path).lastOrNull()
    Box(modifier.fillMaxSize()) {
        // On the branches the first level is in the lower part of the screen, the others in the upper one.
        val low = path.isNotEmpty() || state.editor == FlowEditor.Grid
        for (atTop in listOf(true, false)) {
            AnimatedVisibility(
                visible = state.editing && low != atTop,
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
        if (state.grid) {
            MoveOutPill(state.moveOut, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = state.covered + 28.dp))
        } else flow.scene?.nodes?.takeIf { path.isNotEmpty() }?.let { nodes ->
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
        NodeSheet(
            title = stringResource(R.string.swap_title),
            text = stringResource(R.string.swap_level_text, above, actions.nameOf(node), folder?.name.orEmpty()),
            nodes = NodeTree.childrenAt(flow.roots, path.dropLast(1)).orEmpty().filterIsInstance<AppShortcut>(),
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
    state.moving?.let { node ->
        NodeSheet(
            title = stringResource(R.string.move_to_folder),
            text = stringResource(R.string.move_to_folder_text, actions.nameOf(node)),
            nodes = NodeTree.hosts(level, node.key, limits.nested),
            onDismiss = { state.moving = null },
            onNew = { state.moving = null; state.wrap(node, actions) },
            onPick = { host ->
                state.moving = null
                if (actions.onEdit(path, NodeEdit.Merge(node.key, host.key))) {
                    state.selectedKey = host.key
                    actions.onUndoable(resources.getString(R.string.moved_to_folder, actions.nameOf(node), actions.nameOf(host)))
                }
            },
        )
    }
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
                    PanelAction(PanelIcons.Wrap, stringResource(R.string.wrap)) { state.moveToFolder(selected, limits, actions) },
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
    ) {
        if (selected == null) {
            ConnectedChoice(FlowEditor.entries, state.editor, { it.label }) { editor ->
                state.editor = editor
                actions.onEditor(editor)
            }
        }
    }
    // The key of a new folder is known only once the change reaches the Flow.
    LaunchedEffect(level) {
        val made = level.getOrNull(state.wrapped)
        if (made is Folder) state.selectedKey = made.key
        state.wrapped = -1
    }
}

private val FlowEditor.label: Int
    get() = when (this) {
        FlowEditor.Visual -> R.string.editor_visual
        FlowEditor.Grid -> R.string.editor_grid
    }
