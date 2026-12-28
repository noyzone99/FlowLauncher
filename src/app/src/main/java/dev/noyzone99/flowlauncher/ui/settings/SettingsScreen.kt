package dev.noyzone99.flowlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AppRegistration
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.SwipeDown
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.noyzone99.flowlauncher.BuildConfig
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.ResetScope
import dev.noyzone99.flowlauncher.data.LauncherTree
import dev.noyzone99.flowlauncher.domain.model.Accent
import dev.noyzone99.flowlauncher.domain.model.BACKDROP_OPACITIES
import dev.noyzone99.flowlauncher.domain.model.FolderView
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.LauncherConfig
import dev.noyzone99.flowlauncher.domain.model.LauncherPreferences
import dev.noyzone99.flowlauncher.domain.model.MAX_FAVORITES
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import dev.noyzone99.flowlauncher.domain.model.ThemeMode
import dev.noyzone99.flowlauncher.platform.SystemIntents
import dev.noyzone99.flowlauncher.ui.common.LocalCatalog
import dev.noyzone99.flowlauncher.ui.common.LocalServices
import dev.noyzone99.flowlauncher.ui.flow.FlowPractice
import dev.noyzone99.flowlauncher.ui.setup.HandChoice
import dev.noyzone99.flowlauncher.ui.theme.seed
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    config: LauncherConfig,
    onBack: () -> Unit,
    onEditor: (LauncherTree) -> Unit,
    onWidgets: () -> Unit,
    onPractice: () -> Unit,
    onWizard: () -> Unit,
    onGuide: () -> Unit,
) {
    val services = LocalServices.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val preferences = config.preferences
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    var changingHand by remember { mutableStateOf(false) }
    var askCalibration by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf(false) }
    var isDefault by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        isDefault = SystemIntents.isDefaultHome(context)
        onPauseOrDispose { }
    }

    fun change(transform: (LauncherPreferences) -> LauncherPreferences) =
        services.store.update { it.copy(preferences = transform(it.preferences)) }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)) {
            if (!isDefault) {
                SettingsGroup(stringResource(R.string.section_start)) {
                    link(Icons.Rounded.Home, resources.getString(R.string.set_default_home), resources.getString(R.string.set_default_home_text, resources.getString(R.string.app_name))) {
                        SystemIntents.start(context, SystemIntents.homeSettings)
                    }
                }
            }
            SettingsGroup(stringResource(R.string.home)) {
                link(
                    Icons.Rounded.AppRegistration,
                    resources.getString(R.string.settings_favorites),
                    resources.getString(R.string.home_capacity, config.home.favorites.size, MAX_FAVORITES),
                ) { onEditor(LauncherTree.Home) }
                link(Icons.Rounded.Widgets, resources.getString(R.string.widgets), resources.getString(R.string.settings_widgets_text), onWidgets)
                row {
                    ChoiceRow(Icons.Rounded.FolderOpen, R.string.settings_folder_view, FolderView.entries, preferences.folderView, { it.label }) { value ->
                        change { it.copy(folderView = value) }
                    }
                }
            }
            SettingsGroup(stringResource(R.string.flow_title)) {
                link(Icons.Rounded.AccountTree, resources.getString(R.string.edit_flow), resources.getString(R.string.settings_flow_text)) {
                    onEditor(LauncherTree.Flow)
                }
                link(Icons.Rounded.TouchApp, resources.getString(R.string.settings_practice), resources.getString(R.string.settings_practice_text), onPractice)
                switch(Icons.Rounded.Science, resources.getString(R.string.settings_wide_flow), resources.getString(R.string.settings_wide_flow_text), preferences.wideFlow) { value ->
                    change { it.copy(wideFlow = value) }
                }
            }
            SettingsGroup(stringResource(R.string.section_gestures)) {
                link(
                    Icons.Rounded.WavingHand,
                    resources.getString(R.string.settings_hand),
                    resources.getString(if (preferences.hand == Hand.Right) R.string.hand_right else R.string.hand_left),
                ) { changingHand = true }
                link(
                    Icons.Rounded.Gesture,
                    resources.getString(R.string.settings_calibration),
                    resources.getString(if (config.gestureProfile == null && config.arcs == null) R.string.calibration_default else R.string.calibration_personal),
                    onWizard,
                )
                switch(Icons.Rounded.SwipeDown, resources.getString(R.string.settings_shade), resources.getString(R.string.settings_shade_text), preferences.swipeDownShade) { value ->
                    change { it.copy(swipeDownShade = value) }
                }
            }
            SettingsGroup(stringResource(R.string.all_apps)) {
                switch(Icons.Rounded.SortByAlpha, resources.getString(R.string.settings_index), resources.getString(R.string.settings_index_text), preferences.alphabetIndex) { value ->
                    change { it.copy(alphabetIndex = value) }
                }
                switch(Icons.Rounded.Keyboard, resources.getString(R.string.settings_keyboard), resources.getString(R.string.settings_keyboard_text), preferences.keyboardOnSwipe) { value ->
                    change { it.copy(keyboardOnSwipe = value) }
                }
            }
            SettingsGroup(stringResource(R.string.section_appearance)) {
                row {
                    ChoiceRow(Icons.Rounded.Contrast, R.string.settings_theme, ThemeMode.entries, preferences.themeMode, { it.label }) { value ->
                        change { it.copy(themeMode = value) }
                    }
                }
                row {
                    val percent = (preferences.backdropOpacity * 100).roundToInt()
                    SliderRow(Icons.Rounded.Opacity, R.string.settings_opacity, preferences.backdropOpacity, BACKDROP_OPACITIES, resources.getString(R.string.percent, percent)) { value ->
                        change { it.copy(backdropOpacity = (value * 100).roundToInt() / 100f) }
                    }
                }
                row { AccentRow(preferences.accent) { value -> change { it.copy(accent = value) } } }
                switch(Icons.Rounded.Style, resources.getString(R.string.settings_themed_icons), resources.getString(R.string.settings_themed_icons_text), preferences.themedIcons) { value ->
                    change { it.copy(themedIcons = value) }
                }
                link(Icons.Rounded.Wallpaper, resources.getString(R.string.wallpaper)) { SystemIntents.start(context, SystemIntents.wallpaper) }
            }
            SettingsGroup(stringResource(R.string.section_feedback)) {
                switch(Icons.Rounded.Vibration, resources.getString(R.string.settings_haptics), resources.getString(R.string.settings_haptics_text), preferences.haptics) { value ->
                    change { it.copy(haptics = value) }
                }
            }
            SettingsGroup(stringResource(R.string.section_system)) {
                link(Icons.AutoMirrored.Rounded.HelpOutline, resources.getString(R.string.settings_guide), resources.getString(R.string.settings_guide_text), onGuide)
                link(Icons.Rounded.PhoneAndroid, resources.getString(R.string.settings_android)) { SystemIntents.start(context, SystemIntents.settings) }
                if (isDefault) {
                    link(Icons.Rounded.Home, resources.getString(R.string.settings_default_home), resources.getString(R.string.app_name)) {
                        SystemIntents.start(context, SystemIntents.homeSettings)
                    }
                }
                link(Icons.Rounded.RestartAlt, resources.getString(R.string.settings_reset), resources.getString(R.string.settings_reset_text)) { resetting = true }
            }
            Text(
                stringResource(R.string.version, BuildConfig.VERSION_NAME),
                Modifier.fillMaxWidth().padding(24.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (changingHand) {
        AlertDialog(
            onDismissRequest = { changingHand = false },
            title = { Text(stringResource(R.string.settings_hand)) },
            text = {
                HandChoice(preferences.hand) { hand ->
                    changingHand = false
                    if (hand != preferences.hand) {
                        services.store.update {
                            it.copy(gestureProfile = it.gestureProfile?.mirrored(), preferences = it.preferences.copy(hand = hand))
                        }
                        askCalibration = true
                    }
                }
            },
            confirmButton = { TextButton({ changingHand = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (askCalibration) {
        AlertDialog(
            onDismissRequest = { askCalibration = false },
            icon = { Icon(Icons.Rounded.Gesture, null) },
            title = { Text(stringResource(R.string.recalibrate_title)) },
            text = { Text(stringResource(R.string.recalibrate_text)) },
            confirmButton = { TextButton({ askCalibration = false; onWizard() }) { Text(stringResource(R.string.calibrate)) } },
            dismissButton = { TextButton({ askCalibration = false }) { Text(stringResource(R.string.later)) } },
        )
    }
    if (resetting) ResetDialog({ resetting = false }, services::reset)
}

@Composable
private fun AccentRow(selected: Accent, onSelect: (Accent) -> Unit) {
    val context = LocalContext.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val dynamic = remember(context, dark) { if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context) }
    Column(Modifier.padding(bottom = 16.dp)) {
        SettingsRow(Icons.Rounded.Palette, stringResource(R.string.settings_accent), stringResource(selected.label))
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (accent in Accent.entries) {
                val brush = accent.seed?.let(::SolidColor)
                    ?: Brush.sweepGradient(listOf(dynamic.primary, dynamic.tertiary, dynamic.secondary, dynamic.primary))
                val name = stringResource(accent.label)
                val active = accent == selected
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .selectable(active, role = Role.RadioButton) { onSelect(accent) }
                        .semantics { contentDescription = name }
                        .then(if (active) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                        .padding(if (active) 6.dp else 2.dp)
                        .background(brush, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (active) Icon(Icons.Rounded.Check, null, tint = Color.White)
                }
            }
        }
    }
}

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.System -> R.string.theme_system
        ThemeMode.Light -> R.string.theme_light
        ThemeMode.Dark -> R.string.theme_dark
    }

private val FolderView.label: Int
    get() = when (this) {
        FolderView.Panel -> R.string.folder_view_panel
        FolderView.Wedge -> R.string.folder_view_wedge
    }

private val Accent.label: Int
    get() = when (this) {
        Accent.Dynamic -> R.string.accent_dynamic
        Accent.Sage -> R.string.accent_sage
        Accent.Ocean -> R.string.accent_ocean
        Accent.Lagoon -> R.string.accent_lagoon
        Accent.Lavender -> R.string.accent_lavender
        Accent.Orchid -> R.string.accent_orchid
        Accent.Coral -> R.string.accent_coral
        Accent.Amber -> R.string.accent_amber
        Accent.Graphite -> R.string.accent_graphite
    }

/** Restores only what the user ticks: nothing is selected in advance. */
@Composable
private fun ResetDialog(onDismiss: () -> Unit, onReset: (Set<ResetScope>) -> Unit) {
    var selected by remember { mutableStateOf(emptySet<ResetScope>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.RestartAlt, null) },
        title = { Text(stringResource(R.string.settings_reset)) },
        text = {
            Column {
                Text(stringResource(R.string.reset_text))
                Spacer(Modifier.height(12.dp))
                for (scope in ResetScope.entries) {
                    Row(
                        Modifier.fillMaxWidth().clip(CircleShape)
                            .toggleable(scope in selected, role = Role.Checkbox) { selected = if (it) selected + scope else selected - scope },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(scope in selected, null, Modifier.padding(12.dp))
                        Text(
                            stringResource(
                                when (scope) {
                                    ResetScope.Home -> R.string.settings_favorites
                                    ResetScope.Flow -> R.string.reset_flow
                                    ResetScope.Widgets -> R.string.widgets
                                    ResetScope.Gestures -> R.string.settings_calibration
                                    ResetScope.Preferences -> R.string.reset_preferences
                                    ResetScope.Recents -> R.string.reset_recents
                                },
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton({ onReset(selected); onDismiss() }, enabled = selected.isNotEmpty()) { Text(stringResource(R.string.reset)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The configured Flow, to try the gestures without opening anything. */
@Composable
fun PracticeScreen(config: LauncherConfig, onBack: () -> Unit) {
    val catalog = LocalCatalog.current
    var opened by remember { mutableStateOf<String?>(null) }
    val roots = remember(config.flow, catalog) { NodeTree.visible(config.flow) { it in catalog } }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
        FlowPractice(roots, config.gestureProfile, config.preferences.hand, stringResource(R.string.flow_title), { opened = it.label }) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding().padding(8.dp)) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_practice), style = MaterialTheme.typography.headlineMedium)
                    Text(
                        opened?.let { stringResource(R.string.practice_opened, it) } ?: stringResource(R.string.practice_text),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
