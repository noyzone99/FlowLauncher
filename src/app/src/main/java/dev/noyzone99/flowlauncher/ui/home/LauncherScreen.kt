package dev.noyzone99.flowlauncher.ui.home

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AppRegistration
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.noyzone99.flowlauncher.MainActivity
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.data.LauncherTree
import dev.noyzone99.flowlauncher.domain.editor.NodeEdit
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.FolderView
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.HomeArcs
import dev.noyzone99.flowlauncher.domain.model.LauncherConfig
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.domain.model.MAX_FAVORITES
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import dev.noyzone99.flowlauncher.domain.model.TreeLimits
import dev.noyzone99.flowlauncher.domain.widget.BuiltInWidget
import dev.noyzone99.flowlauncher.domain.widget.WidgetGrid
import dev.noyzone99.flowlauncher.domain.widget.WidgetPlacement
import dev.noyzone99.flowlauncher.domain.widget.builtIn
import dev.noyzone99.flowlauncher.platform.SystemIntents
import dev.noyzone99.flowlauncher.ui.common.LocalCatalog
import dev.noyzone99.flowlauncher.ui.common.LocalHaptics
import dev.noyzone99.flowlauncher.ui.common.LocalServices
import dev.noyzone99.flowlauncher.ui.common.RenameDialog
import dev.noyzone99.flowlauncher.ui.common.dominantEdgeExclusion
import dev.noyzone99.flowlauncher.ui.common.label
import dev.noyzone99.flowlauncher.ui.common.toAndroid
import dev.noyzone99.flowlauncher.ui.drawer.Drawer
import dev.noyzone99.flowlauncher.ui.drawer.rememberDrawerState
import dev.noyzone99.flowlauncher.ui.editor.AppPicker
import dev.noyzone99.flowlauncher.ui.editor.EditableNodes
import dev.noyzone99.flowlauncher.ui.editor.NodeActions
import dev.noyzone99.flowlauncher.ui.editor.rememberLabelHeight
import dev.noyzone99.flowlauncher.ui.flow.FlowContent
import dev.noyzone99.flowlauncher.ui.flow.FlowController
import dev.noyzone99.flowlauncher.ui.flow.FlowDock
import dev.noyzone99.flowlauncher.ui.flow.FlowEditActions
import dev.noyzone99.flowlauncher.ui.flow.FlowEditGrid
import dev.noyzone99.flowlauncher.ui.flow.FlowEditLayer
import dev.noyzone99.flowlauncher.ui.flow.FlowEditNodes
import dev.noyzone99.flowlauncher.ui.flow.FlowGraph
import dev.noyzone99.flowlauncher.ui.flow.rememberFlowController
import dev.noyzone99.flowlauncher.ui.flow.rememberFlowEditState
import dev.noyzone99.flowlauncher.ui.settings.SettingsActivity
import dev.noyzone99.flowlauncher.ui.theme.LocalWallpaperPalette
import dev.noyzone99.flowlauncher.ui.theme.PanelTheme
import dev.noyzone99.flowlauncher.ui.theme.rememberPanelColors
import dev.noyzone99.flowlauncher.ui.widgets.WidgetArea
import dev.noyzone99.flowlauncher.ui.widgets.WidgetCells
import dev.noyzone99.flowlauncher.ui.widgets.WidgetPicker
import dev.noyzone99.flowlauncher.ui.widgets.WidgetSettingsSheet
import dev.noyzone99.flowlauncher.ui.widgets.label
import dev.noyzone99.flowlauncher.ui.widgets.rememberWidgetInstaller
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

enum class HomeMode { Normal, EditFavorites, EditWidgets }

/** What another component asks of the Home. */
sealed interface HomeRequest {
    /** Home pressed: back to the ordinary screen, whatever is open. */
    data object Reset : HomeRequest
    data class Edit(val mode: HomeMode) : HomeRequest
    data object EditFlow : HomeRequest
}

/** Element the app picker has to fill. */
private sealed interface PickerRequest {
    data class Add(val path: List<String>) : PickerRequest
    data class Replace(val key: String) : PickerRequest
}

/** Element of a folder waiting for a place on a full Home. */
private data class SwapRequest(val path: List<String>, val node: LauncherNode, val folder: String)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LauncherScreen(config: LauncherConfig, requests: Flow<HomeRequest>) {
    val services = LocalServices.current
    val catalog = LocalCatalog.current
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val view = LocalView.current
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val palette = LocalWallpaperPalette.current
    val motion = MaterialTheme.motionScheme
    val preferences = config.preferences

    var mode by remember { mutableStateOf(HomeMode.Normal) }
    var selectedKey by remember { mutableStateOf<String?>(null) }
    var selectedWidget by remember { mutableStateOf<String?>(null) }
    var folderPath by remember { mutableStateOf(emptyList<String>()) }
    var folderEditing by remember { mutableStateOf(false) }
    var folderSelection by remember { mutableStateOf<String?>(null) }
    var swapping by remember { mutableStateOf<SwapRequest?>(null) }
    var moving by remember { mutableStateOf<AppShortcut?>(null) }
    var picker by remember { mutableStateOf<PickerRequest?>(null) }
    var pickingWidget by remember { mutableStateOf(false) }
    var styling by remember { mutableStateOf<BuiltInWidget?>(null) }
    var renaming by remember { mutableStateOf<List<String>?>(null) }
    var menuAt by remember { mutableStateOf<Offset?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val drawer = rememberDrawerState()

    val favorites = remember(config.home.favorites, catalog) { NodeTree.visible(config.home.favorites) { it in catalog } }
    val flowRoots = remember(config.flow, catalog) { NodeTree.visible(config.flow) { it in catalog } }
    val recents = remember(config.recents, catalog) { config.recents.mapNotNull { catalog[it] } }

    fun message(text: Int) {
        snackbar.currentSnackbarData?.dismiss()
        scope.launch { snackbar.showSnackbar(resources.getString(text), duration = SnackbarDuration.Short) }
    }

    fun launch(app: AppKey, bounds: Rect?) {
        if (!services.launcher.launch(app, view, bounds?.toAndroid())) message(R.string.launch_failed)
    }

    val flowHolder = remember { arrayOfNulls<FlowController>(1) }
    val flow = rememberFlowController { app ->
        val bounds = flowHolder[0]?.iconBounds(app)?.let {
            Rect(it.left * density.density, it.top * density.density, it.right * density.density, it.bottom * density.density)
        }
        launch(app, bounds)
    }
    flowHolder[0] = flow
    val flowEdit = rememberFlowEditState(flow)
    val flowLimits = LauncherTree.Flow.limits
    var flowRequested by remember { mutableStateOf(false) }

    fun leaveEditing() {
        mode = HomeMode.Normal
        selectedKey = null
        selectedWidget = null
    }

    fun closeEverything() {
        leaveEditing()
        folderPath = emptyList()
        folderEditing = false
        folderSelection = null
        swapping = null
        moving = null
        picker = null
        pickingWidget = false
        styling = null
        renaming = null
        menuAt = null
        flowEdit.stop()
        flowRequested = false
        flow.reset()
        drawer.hide()
    }

    fun openSettings() = SystemIntents.start(context, SettingsActivity.main(context))

    fun edit(path: List<String>, edit: NodeEdit, tree: LauncherTree = LauncherTree.Home): Boolean {
        val accepted = services.trees.apply(tree, path, edit)
        if (!accepted) {
            haptics.reject()
            message(if (edit is NodeEdit.Add && tree == LauncherTree.Home) R.string.home_full else R.string.edit_refused)
        }
        return accepted
    }

    fun nameOf(node: LauncherNode) = (node as? Folder)?.name ?: (node as? AppShortcut)?.let { catalog[it.app]?.label }.orEmpty()

    /** Reports a change of the tree already applied to [config], which can be undone. */
    fun undoable(text: String, tree: LauncherTree = LauncherTree.Home) {
        snackbar.currentSnackbarData?.dismiss()
        scope.launch {
            val result = snackbar.showSnackbar(text, resources.getString(R.string.undo), duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) services.trees.restore(tree, config)
        }
    }

    fun remove(path: List<String>, node: LauncherNode) {
        if (!edit(path, NodeEdit.Remove(node.key))) return
        if (selectedKey == node.key) selectedKey = null
        if (folderSelection == node.key) folderSelection = null
        undoable(resources.getString(R.string.removed_from_home, nameOf(node)))
    }

    /** The new folder stays selected, ready to be renamed or opened. */
    fun wrap(app: AppShortcut) {
        val index = services.store.config.value?.home?.favorites.orEmpty().indexOfFirst { it.key == app.key }
        if (edit(emptyList(), NodeEdit.Wrap(app.key))) {
            selectedKey = services.store.config.value?.home?.favorites?.getOrNull(index)?.key
        }
    }

    /** Puts an app in a folder of the Home, or in a new one when there is none. */
    fun moveToFolder(app: AppShortcut) {
        if (NodeTree.hosts(favorites, app.key, TreeLimits.Home.nested).isEmpty()) wrap(app) else moving = app
    }

    /** Takes an element of a folder to the Home, asking who makes room for it when needed. */
    fun extract(path: List<String>, node: LauncherNode) {
        val room = favorites.size < MAX_FAVORITES || favorites.any { it.key == node.key } || NodeTree.leavesNothing(favorites, path, node.key)
        when {
            room -> if (edit(path, NodeEdit.Extract(node.key))) {
                folderSelection = null
                undoable(resources.getString(R.string.extracted, nameOf(node)))
            }
            favorites.none { it is AppShortcut } -> message(R.string.home_full)
            else -> swapping = SwapRequest(path, node, NodeTree.foldersOn(favorites, path).lastOrNull()?.name.orEmpty())
        }
    }

    fun removeWidget(widget: WidgetPlacement, name: String) {
        services.store.update { current -> current.copy(widgets = current.widgets.filter { it.id != widget.id }) }
        selectedWidget = null
        snackbar.currentSnackbarData?.dismiss()
        scope.launch {
            val result = snackbar.showSnackbar(
                resources.getString(R.string.removed_from_home, name),
                resources.getString(R.string.undo),
                duration = SnackbarDuration.Long,
            )
            // The instance is released only when it cannot come back; an interrupted wait is cleaned at the next start.
            val restored = if (result == SnackbarResult.ActionPerformed) {
                WidgetGrid.place(services.store.config.value?.widgets.orEmpty(), widget)
            } else {
                null
            }
            if (restored != null) services.store.update { it.copy(widgets = restored) } else widget.appWidgetId?.let(services.widgets::delete)
        }
    }

    val flowActions = FlowEditActions(
        onEdit = { path, change -> edit(path, change, LauncherTree.Flow) },
        onUndoable = { undoable(it, LauncherTree.Flow) },
        onMessage = ::message,
        onRename = { path, name -> services.trees.rename(LauncherTree.Flow, path, name) },
        onInfo = { services.launcher.showDetails(it) },
        onEditor = { editor -> services.store.update { it.copy(preferences = it.preferences.copy(flowEditor = editor)) } },
        nameOf = ::nameOf,
    )

    LaunchedEffect(requests) {
        requests.collect { request ->
            closeEverything()
            when (request) {
                is HomeRequest.Edit -> mode = request.mode
                HomeRequest.EditFlow -> flowRequested = true
                HomeRequest.Reset -> Unit
            }
        }
    }
    // Nothing stays pending behind another app: no half-open level, armed app or drag.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (picker == null && !pickingWidget) closeEverything() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { flow.cancel() }

    val status = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()
    val navigation = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val labelHeight = rememberLabelHeight()
    // The insets arrive just after the first frame: waiting for them avoids a visible jump.
    val patience by produceState(true) { delay(400); value = false }
    if (status == 0.dp && patience) return

    val covered by remember { derivedStateOf { flow.state.fold > 0.5f || drawer.progress > 0.9f } }
    val panel = rememberPanelColors(preferences)
    SystemBarsAppearance(covered, panel.scheme.onSurface)
    WallpaperBlur(panel.opacity < 1f) { maxOf(flow.state.fold, drawer.progress) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth.value
        val height = maxHeight.value
        val geometry = remember(width, height, status, navigation, labelHeight, preferences.hand, config.arcs) {
            HomeGeometry(width, height, status.value, navigation.value, labelHeight.value, preferences.hand, config.arcs ?: HomeArcs())
        }
        DisposableEffect(geometry, flowRoots, config.gestureProfile, density.density) {
            flow.configure(flowRoots, geometry.profile(config.gestureProfile, density.density), geometry.corner, geometry.viewport())
            onDispose { }
        }
        // Only here the Flow has its geometry, also when the request starts the launcher.
        LaunchedEffect(flowRequested) {
            if (!flowRequested) return@LaunchedEffect
            flowRequested = false
            flow.open()
            flowEdit.start(preferences.flowEditor)
        }
        val placed = remember(geometry, favorites.size) { geometry.favorites(favorites.size) }
        val slots = remember(placed, density) { iconSlots(placed.centers, placed.itemSize, placed.iconSize, density.density) }
        val zones = remember(geometry, config.widgets) {
            object : HomeZones {
                val cells = WidgetCells.of(geometry.widgets.width, geometry.widgets.height, Density(1f))
                val hosted = config.widgets.filter { it.builtIn == null }.map { cells.bounds(it).translate(geometry.widgets.topLeft) }
                override fun ownedByWidget(point: Offset) = hosted.any { point in it }
                override fun reservedToDrawer(point: Offset) = geometry.inDrawerZone(point)
            }
        }
        val folderOpen = folderPath.isNotEmpty()

        Box(
            Modifier
                .fillMaxSize()
                .launcherGestures(
                    flow = flow,
                    drawer = drawer,
                    zones = zones,
                    enabled = mode == HomeMode.Normal && !folderOpen && !drawer.visible && menuAt == null && !flowEdit.editing,
                    holdable = true,
                    onSwipeDown = if (preferences.swipeDownShade) ({ SystemIntents.expandNotifications(context) }) else null,
                )
                // While editing the whole allowance goes to the handles of the widgets.
                .then(if (mode == HomeMode.Normal) Modifier.dominantEdgeExclusion(preferences.hand, geometry.bottom) else Modifier),
        ) {
            // Home: it steps back while the Flow or the app list come forward.
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val away = maxOf(flow.state.fold, drawer.progress)
                        alpha = (1f - away * 1.35f).coerceIn(0f, 1f)
                        scaleX = 1f - 0.07f * away
                        scaleY = 1f - 0.07f * away
                        val radius = 14.dp.toPx() * flow.state.fold
                        renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Decal) else null
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { leaveEditing() },
                            onLongPress = {
                                haptics.longPress()
                                if (mode == HomeMode.Normal) menuAt = it
                            },
                        )
                    }
                    .then(
                        if (folderOpen || flow.open || drawer.open) {
                            Modifier.clearAndSetSemantics { }
                        } else {
                            Modifier.semantics {
                                onLongClick(resources.getString(R.string.home_menu)) { menuAt = Offset(width / 2, height / 3) * density.density; true }
                            }
                        },
                    ),
            ) {
                if (palette.content.luminance() > 0.5f) TopScrim(status + 40.dp)
                EditableNodes(
                    nodes = favorites,
                    slots = slots,
                    itemWidth = placed.itemSize.width.dp,
                    iconSize = placed.iconSize.dp,
                    labelHeight = labelHeight,
                    labelColor = palette.content,
                    labelShadow = palette.shadow,
                    editing = mode == HomeMode.EditFavorites,
                    nestedLimit = TreeLimits.Home.nested,
                    enabled = mode != HomeMode.EditWidgets,
                    selectedKey = selectedKey.takeIf { mode == HomeMode.EditFavorites },
                    actions = NodeActions(
                        onTap = { node, bounds ->
                            when {
                                mode == HomeMode.EditFavorites -> selectedKey = node.key.takeIf { it != selectedKey }
                                node is AppShortcut -> launch(node.app, bounds)
                                node is Folder -> { folderPath = listOf(node.id); folderEditing = false; folderSelection = null }
                            }
                        },
                        onEdit = { edit(emptyList(), it) },
                        onLongPress = { mode = HomeMode.EditFavorites; selectedKey = it.key },
                        onRemove = { remove(emptyList(), it) },
                    ),
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (mode == HomeMode.EditWidgets) 0.25f else 1f },
                )
                WidgetArea(
                    widgets = config.widgets,
                    clock = config.clock,
                    player = config.player,
                    host = services.widgets,
                    editing = mode == HomeMode.EditWidgets,
                    enabled = mode != HomeMode.EditFavorites,
                    selectedId = selectedWidget,
                    onSelect = { selectedWidget = it },
                    onEditRequest = { mode = HomeMode.EditWidgets; selectedWidget = it; selectedKey = null },
                    onChange = { widgets -> services.store.update { it.copy(widgets = widgets) } },
                    modifier = Modifier
                        .absoluteOffset(geometry.widgets.left.dp, geometry.widgets.top.dp)
                        .size(geometry.widgets.width.dp, geometry.widgets.height.dp)
                        .graphicsLayer { alpha = if (mode == HomeMode.EditFavorites) 0.25f else 1f },
                )
                AllAppsHandle(
                    onClick = drawer::open,
                    enabled = mode == HomeMode.Normal,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
                )
            }

            PanelTheme(panel) {
                Box(
                    Modifier
                        .fillMaxSize()
                        // An open Flow keeps every touch away from the Home, even outside its own area.
                        .then(if (flow.visible) Modifier.pointerInput(Unit) { } else Modifier)
                        .graphicsLayer { alpha = flow.state.fold.coerceIn(0f, 1f) * panel.opacity }
                        .background(panel.scheme.surfaceContainer),
                )
                val branches by animateFloatAsState(if (flowEdit.grid) 0f else 1f, motion.defaultEffectsSpec(), label = "branches")
                FlowGraph(
                    flow,
                    Modifier.graphicsLayer { alpha = branches * (1f - (drawer.progress * 2f).coerceIn(0f, 1f)) },
                    seedVisible = mode == HomeMode.Normal,
                    choosing = !flowEdit.editing,
                )
                if (mode == HomeMode.Normal && !flow.visible) SeedButton(geometry, flow::open)
                FlowContent(
                    flow, status, stringResource(R.string.flow_title),
                    editing = flowEdit.editing,
                    replaced = flowEdit.editing && flowEdit.settled,
                    branches = { branches },
                    editor = {
                        if (flowEdit.grid) FlowEditGrid(flow, flowEdit, flowLimits, top = status + 80.dp, flowActions)
                        else FlowEditNodes(flow, flowEdit, flowLimits, flowActions)
                    },
                ) { flowEdit.start(preferences.flowEditor) }
                if (!flowEdit.editing) FlowDock(
                    flow, recents,
                    onLaunch = { launch(it, null) },
                    onSettings = { openSettings() },
                )
            }

            HomeMenu(
                position = menuAt,
                onDismiss = { menuAt = null },
                onFavorites = { mode = HomeMode.EditFavorites },
                onWidgets = { mode = HomeMode.EditWidgets },
                onWallpaper = {
                    SystemIntents.start(context, Intent.createChooser(SystemIntents.wallpaper, resources.getString(R.string.wallpaper)))
                },
                onSettings = { openSettings() },
            )
        }

        FlowEditLayer(flow, flowEdit, flowLimits, top = status + 80.dp, flowActions)

        // Editing panels take the half of the screen that is not being edited.
        AnimatedVisibility(
            visible = mode == HomeMode.EditFavorites && !folderOpen,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = status + 12.dp),
            enter = slideInVertically(motion.defaultSpatialSpec()) { -it } + fadeIn(),
            exit = slideOutVertically(motion.defaultSpatialSpec()) { -it } + fadeOut(),
        ) {
            val selected = favorites.firstOrNull { it.key == selectedKey }
            EditPanel(
                title = selected?.label() ?: stringResource(R.string.edit_home),
                subtitle = when (selected) {
                    null -> stringResource(R.string.home_capacity, favorites.size, MAX_FAVORITES)
                    is Folder -> pluralStringResource(R.plurals.folder_items, selected.children.size, selected.children.size)
                    is AppShortcut -> stringResource(R.string.edit_hint)
                },
                actions = buildList {
                    add(PanelAction(PanelIcons.Add, stringResource(R.string.add), favorites.size < MAX_FAVORITES) { picker = PickerRequest.Add(emptyList()) })
                    when (selected) {
                        is Folder -> {
                            add(PanelAction(PanelIcons.Open, stringResource(R.string.open)) { folderPath = listOf(selected.id); folderEditing = true; folderSelection = null })
                            add(PanelAction(PanelIcons.Rename, stringResource(R.string.rename)) { renaming = listOf(selected.id) })
                        }
                        is AppShortcut -> {
                            add(PanelAction(PanelIcons.Wrap, stringResource(R.string.wrap)) { moveToFolder(selected) })
                            add(PanelAction(PanelIcons.Replace, stringResource(R.string.replace)) { picker = PickerRequest.Replace(selected.key) })
                            add(PanelAction(PanelIcons.Info, stringResource(R.string.info)) { services.launcher.showDetails(selected.app) })
                        }
                        null -> Unit
                    }
                    if (selected != null) add(PanelAction(PanelIcons.Remove, stringResource(R.string.remove)) { remove(emptyList(), selected) })
                },
                onDone = ::leaveEditing,
            )
        }

        val cells = remember(geometry, density) {
            WidgetCells.of(geometry.widgets.width * density.density, geometry.widgets.height * density.density, density)
        }
        val installer = rememberWidgetInstaller(services.widgets) { id, info ->
            val widget = services.widgets.placement(UUID.randomUUID().toString(), id, info, cells.width, cells.height, cells.gap)
            val current = services.store.config.value?.widgets.orEmpty()
            val updated = WidgetGrid.add(current, widget)
            if (updated == null) message(R.string.widget_no_space) else services.store.update { it.copy(widgets = updated) }
            mode = HomeMode.EditWidgets
            selectedWidget = widget.id.takeIf { updated != null }
            updated != null
        }
        var panelHeight by remember { mutableStateOf(0.dp) }
        AnimatedVisibility(
            visible = mode == HomeMode.EditWidgets,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)
                .onSizeChanged { panelHeight = with(density) { it.height.toDp() } },
            enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(),
            exit = slideOutVertically(motion.defaultSpatialSpec()) { it } + fadeOut(),
        ) {
            val selected = config.widgets.firstOrNull { it.id == selectedWidget }
            val name = when {
                selected == null -> stringResource(R.string.edit_widgets)
                selected.appWidgetId == null -> stringResource(selected.builtIn?.label ?: R.string.widget)
                else -> services.widgets.info(selected.appWidgetId)?.loadLabel(context.packageManager) ?: stringResource(R.string.widget)
            }
            val configurable = remember(selected?.id) {
                selected != null && (selected.appWidgetId == null || services.widgets.info(selected.appWidgetId)?.let(services.widgets::hasSettings) == true)
            }
            EditPanel(
                title = name,
                subtitle = stringResource(if (selected == null) R.string.widgets_hint else R.string.widget_selected_hint),
                actions = buildList {
                    add(PanelAction(PanelIcons.Add, stringResource(R.string.widget_add)) { pickingWidget = true })
                    if (selected != null && configurable) {
                        add(PanelAction(PanelIcons.Settings, stringResource(R.string.widget_settings)) {
                            val opened = when (val id = selected.appWidgetId) {
                                null -> { styling = selected.builtIn; true }
                                else -> activity != null && services.widgets.configure(activity, id, MainActivity.REQUEST_WIDGET_SETTINGS)
                            }
                            if (!opened) message(R.string.launch_failed)
                        })
                    }
                    add(PanelAction(PanelIcons.Remove, stringResource(R.string.remove), selected != null) {
                        selected?.let { removeWidget(it, name) }
                    })
                },
                onDone = ::leaveEditing,
            )
        }

        val folder = NodeTree.foldersOn(favorites, folderPath).takeIf { it.size == folderPath.size }?.lastOrNull()
        if (folderOpen && folder == null) LaunchedEffect(folderPath) {
            folderPath = folderPath.dropLast(1)
            folderSelection = null
            if (folderPath.isEmpty()) folderEditing = false
        }
        // Kept while the folder closes.
        var shownFolder by remember { mutableStateOf(folder) }
        var shownPath by remember { mutableStateOf(folderPath) }
        if (folder != null) { shownFolder = folder; shownPath = folderPath }
        val folderActions = NodeActions(
            onTap = { node, bounds ->
                when {
                    folderEditing -> folderSelection = node.key.takeIf { it != folderSelection }
                    node is Folder -> folderPath = shownPath + node.id
                    node is AppShortcut -> launch(node.app, bounds)
                }
            },
            onEdit = { change ->
                val key = (change as? NodeEdit.MoveOut)?.key
                val node = shownFolder?.children?.firstOrNull { it.key == key }
                // Out of a folder of the Home means on the Home, which may have no room left.
                if (node != null && shownPath.size == 1) {
                    extract(shownPath, node)
                    false
                } else {
                    edit(shownPath, change)
                }
            },
            onLongPress = { folderEditing = true; folderSelection = it.key },
            onRemove = { remove(shownPath, it) },
        )
        val canMoveOut = shownPath.size < 2 || shownFolder?.children?.size == 1 || NodeTree.childrenAt(favorites, shownPath.dropLast(1)).orEmpty().size < TreeLimits.Home.nested
        fun editFolder(editing: Boolean) { folderEditing = editing; folderSelection = null }
        fun folderBack() { folderPath = folderPath.dropLast(1); folderSelection = null }
        fun closeFolder() { folderPath = emptyList(); editFolder(false) }
        FolderLayer(
            visible = folderOpen && folder != null,
            // The wedge comes out of its corner, the panel grows in its place.
            origin = when {
                preferences.folderView == FolderView.Panel -> TransformOrigin.Center
                preferences.hand == Hand.Right -> TransformOrigin(1f, geometry.bottom / height)
                else -> TransformOrigin(0f, geometry.bottom / height)
            },
            onDismiss = ::closeFolder,
            modifier = Modifier.imePadding(),
        ) {
            shownFolder?.let { current ->
                when (preferences.folderView) {
                    // Below the center, closer to the thumb.
                    FolderView.Panel -> Box(Modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = BiasAlignment(0f, 0.6f)) {
                        FolderPanel(
                            folder = current,
                            path = shownPath,
                            editing = folderEditing,
                            selectedKey = folderSelection.takeIf { folderEditing },
                            canMoveOut = canMoveOut,
                            actions = folderActions,
                            onBack = ::folderBack,
                            onEditingChange = ::editFolder,
                            onRename = { renaming = shownPath },
                            modifier = Modifier.pointerInput(Unit) { detectTapGestures { } },
                        )
                    }
                    FolderView.Wedge -> FolderWedge(
                        folder = current,
                        path = shownPath,
                        geometry = geometry,
                        labelHeight = labelHeight,
                        editing = folderEditing,
                        selectedKey = folderSelection.takeIf { folderEditing },
                        canMoveOut = canMoveOut,
                        actions = folderActions,
                        onBack = ::folderBack,
                        onEditingChange = ::editFolder,
                        onRename = { renaming = shownPath },
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = folderOpen && folder != null && folderEditing,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = status + 12.dp),
            enter = slideInVertically(motion.defaultSpatialSpec()) { -it } + fadeIn(),
            exit = slideOutVertically(motion.defaultSpatialSpec()) { -it } + fadeOut(),
        ) {
            val current = shownFolder ?: return@AnimatedVisibility
            val selected = current.children.firstOrNull { it.key == folderSelection }
            EditPanel(
                title = selected?.label() ?: current.name,
                subtitle = when (selected) {
                    null -> stringResource(R.string.folder_edit_hint, current.children.size, TreeLimits.Home.nested)
                    is Folder -> pluralStringResource(R.plurals.folder_items, selected.children.size, selected.children.size)
                    is AppShortcut -> stringResource(R.string.edit_hint)
                },
                actions = buildList {
                    if (selected == null) {
                        add(PanelAction(PanelIcons.Add, stringResource(R.string.add), current.children.size < TreeLimits.Home.nested) { picker = PickerRequest.Add(shownPath) })
                        add(PanelAction(PanelIcons.Rename, stringResource(R.string.rename)) { renaming = shownPath })
                    } else {
                        add(PanelAction(PanelIcons.Extract, stringResource(R.string.extract)) { extract(shownPath, selected) })
                        when (selected) {
                            is Folder -> add(PanelAction(PanelIcons.Open, stringResource(R.string.open)) { folderPath = shownPath + selected.id; folderSelection = null })
                            is AppShortcut -> add(PanelAction(PanelIcons.Info, stringResource(R.string.info)) { services.launcher.showDetails(selected.app) })
                        }
                        add(PanelAction(PanelIcons.Remove, stringResource(R.string.remove)) { remove(shownPath, selected) })
                    }
                },
                onDone = { editFolder(false) },
            )
        }

        PanelTheme(panel) {
            Drawer(
                state = drawer,
                preferences = preferences,
                alpha = panel.opacity,
                onLaunch = ::launch,
                onInfo = { services.launcher.showDetails(it) },
                onAddToHome = { app: AppKey ->
                    if (edit(emptyList(), NodeEdit.Add(listOf(AppShortcut(app))))) message(R.string.added_to_home)
                }.takeIf { favorites.size < MAX_FAVORITES },
            )
        }

        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding()
                .padding(
                    bottom = when {
                        mode == HomeMode.EditWidgets -> panelHeight + 20.dp
                        flowEdit.grid || flowEdit.editing && flowEdit.path.isNotEmpty() -> flowEdit.covered + 20.dp
                        else -> 8.dp
                    },
                ),
        )

        picker?.let { request ->
            val path = (request as? PickerRequest.Add)?.path.orEmpty()
            val level = NodeTree.childrenAt(favorites, path).orEmpty()
            AppPicker(
                title = stringResource(if (request is PickerRequest.Replace) R.string.replace_app else R.string.add_apps),
                capacity = TreeLimits.Home.at(path.size) - level.size,
                excluded = remember(level) { level.map { it.key }.toSet() },
                folders = if (path.isEmpty()) config.home.parkedFolders else emptyList(),
                immediate = request is PickerRequest.Replace,
                onDismiss = { picker = null },
                onPick = { nodes ->
                    picker = null
                    when (request) {
                        is PickerRequest.Add -> edit(path, NodeEdit.Add(nodes))
                        is PickerRequest.Replace -> if (edit(emptyList(), NodeEdit.Replace(request.key, nodes.single()))) selectedKey = nodes.single().key
                    }
                },
            )
        }
        swapping?.let { request ->
            NodeSheet(
                title = stringResource(R.string.swap_title),
                text = stringResource(R.string.swap_text, request.node.label(), request.folder),
                nodes = favorites.filterIsInstance<AppShortcut>(),
                onDismiss = { swapping = null },
                onPick = { chosen ->
                    swapping = null
                    if (edit(request.path, NodeEdit.Extract(request.node.key, chosen.key))) {
                        folderSelection = null
                        undoable(resources.getString(R.string.swapped, nameOf(request.node), nameOf(chosen), request.folder))
                    }
                },
            )
        }
        moving?.let { app ->
            NodeSheet(
                title = stringResource(R.string.move_to_folder),
                text = stringResource(R.string.move_to_folder_text, app.label()),
                nodes = NodeTree.hosts(favorites, app.key, TreeLimits.Home.nested),
                onDismiss = { moving = null },
                onNew = { moving = null; wrap(app) },
                onPick = { host ->
                    moving = null
                    if (edit(emptyList(), NodeEdit.Merge(app.key, host.key))) {
                        selectedKey = host.key
                        undoable(resources.getString(R.string.moved_to_folder, nameOf(app), nameOf(host)))
                    }
                },
            )
        }
        if (pickingWidget) {
            WidgetPicker(
                host = services.widgets,
                cells = cells,
                builtIn = BuiltInWidget.entries.filter { widget -> config.widgets.none { it.builtIn == widget } },
                clock = config.clock,
                player = config.player,
                onDismiss = { pickingWidget = false },
                onBuiltIn = { widget ->
                    val updated = WidgetGrid.add(config.widgets, widget.initial)
                    if (updated == null) {
                        message(R.string.widget_no_space)
                    } else {
                        services.store.update { it.copy(widgets = updated) }
                        selectedWidget = widget.initial.id
                    }
                },
                onPick = { installer.install(it.info) },
            )
        }
        styling?.let { widget ->
            WidgetSettingsSheet(
                widget = widget,
                config = config,
                // Never less than half of the screen, for the shortest ones.
                maxHeight = (height - geometry.widgets.bottom).coerceAtLeast(height / 2).dp,
                onDismiss = { styling = null },
            )
        }
        renaming?.let { path ->
            NodeTree.foldersOn(config.home.favorites, path).lastOrNull()?.let { target ->
                RenameDialog(stringResource(R.string.rename_folder), target.name, { renaming = null }) {
                    services.trees.rename(LauncherTree.Home, path, it)
                }
            }
        }

        // The last registered handler wins: from the ordinary Home up to the topmost surface.
        BackHandler(flow.open) { if (flowEdit.editing && flowEdit.path.isEmpty()) flowEdit.stop() else flow.back() }
        BackHandler(mode != HomeMode.Normal) { leaveEditing() }
        BackHandler(folderOpen) {
            if (folderEditing) editFolder(false) else folderBack()
        }
        PredictiveBackHandler(drawer.open) { events ->
            try {
                events.collect { drawer.peek(it.progress) }
                drawer.close()
            } catch (cancelled: CancellationException) {
                drawer.open()
                throw cancelled
            }
        }
    }
}

/** Keeps the status bar readable when the upper part of the wallpaper is light. */
@Composable
private fun TopScrim(height: Dp) = Box(
    Modifier.fillMaxWidth().height(height).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Transparent))),
)

/** Touch area of the seed. The drawing belongs to the graph, which turns it into the first level. */
@Composable
fun SeedButton(geometry: HomeGeometry, onOpen: () -> Unit) {
    val side = 72.dp
    val shift = if (geometry.hand == Hand.Right) -10 else 10
    Box(
        Modifier
            .absoluteOffset(geometry.origin.x.dp - side / 2 + shift.dp, geometry.origin.y.dp - side / 2 - 10.dp)
            .size(side)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 38.dp),
                role = Role.Button,
                onClickLabel = stringResource(R.string.flow_open),
                onClick = onOpen,
            ),
    )
}

@Composable
private fun AllAppsHandle(onClick: () -> Unit, enabled: Boolean, modifier: Modifier) {
    Box(
        modifier.size(72.dp, 44.dp).clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(bounded = false, radius = 36.dp),
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.all_apps), Modifier.size(28.dp), tint = LocalWallpaperPalette.current.content)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FolderLayer(visible: Boolean, origin: TransformOrigin, onDismiss: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    AnimatedVisibility(visible, enter = fadeIn(motion.defaultEffectsSpec()), exit = fadeOut(motion.fastEffectsSpec())) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.38f)))
    }
    AnimatedVisibility(
        visible,
        // The folder takes the touches that fall on it, all the others close it.
        modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { currentOnDismiss() } },
        enter = scaleIn(motion.defaultSpatialSpec(), initialScale = 0.72f, transformOrigin = origin) + fadeIn(motion.fastEffectsSpec()),
        exit = scaleOut(motion.fastSpatialSpec(), targetScale = 0.86f, transformOrigin = origin) + fadeOut(motion.fastEffectsSpec()),
    ) { content() }
}

@Composable
private fun HomeMenu(
    position: Offset?,
    onDismiss: () -> Unit,
    onFavorites: () -> Unit,
    onWidgets: () -> Unit,
    onWallpaper: () -> Unit,
    onSettings: () -> Unit,
) {
    var anchor by remember { mutableStateOf(Offset.Zero) }
    if (position != null) anchor = position
    Box(Modifier.absoluteOffset { anchor.round() }.size(1.dp)) {
        DropdownMenu(position != null, onDismiss, shape = MaterialTheme.shapes.large) {
            @Composable
            fun Item(text: Int, icon: ImageVector, action: () -> Unit) = DropdownMenuItem(
                text = { Text(stringResource(text)) },
                onClick = { onDismiss(); action() },
                leadingIcon = { Icon(icon, null) },
            )
            Item(R.string.edit_home, Icons.Rounded.AppRegistration, onFavorites)
            Item(R.string.widgets, Icons.Rounded.Widgets, onWidgets)
            Item(R.string.wallpaper, Icons.Rounded.Palette, onWallpaper)
            Item(R.string.home_settings, Icons.Rounded.Settings, onSettings)
        }
    }
}
