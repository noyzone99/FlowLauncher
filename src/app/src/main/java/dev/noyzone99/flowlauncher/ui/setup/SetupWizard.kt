package dev.noyzone99.flowlauncher.ui.setup

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.data.Catalog
import dev.noyzone99.flowlauncher.domain.gesture.Calibration
import dev.noyzone99.flowlauncher.domain.gesture.CalibrationGesture
import dev.noyzone99.flowlauncher.domain.gesture.GestureCorner
import dev.noyzone99.flowlauncher.domain.gesture.GestureProfile
import dev.noyzone99.flowlauncher.domain.gesture.GestureSample
import dev.noyzone99.flowlauncher.domain.gesture.MAX_CALIBRATION_SAMPLES
import dev.noyzone99.flowlauncher.domain.gesture.TracePoint
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.HomeArcs
import dev.noyzone99.flowlauncher.domain.model.LauncherConfig
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.platform.SystemIntents
import dev.noyzone99.flowlauncher.ui.common.LocalCatalog
import dev.noyzone99.flowlauncher.ui.common.LocalHaptics
import dev.noyzone99.flowlauncher.ui.common.LocalServices
import dev.noyzone99.flowlauncher.ui.editor.rememberLabelHeight
import dev.noyzone99.flowlauncher.ui.flow.FlowPractice
import dev.noyzone99.flowlauncher.ui.home.HomeGeometry

private enum class WizardStep(val title: Int, val text: Int, val gesture: CalibrationGesture? = null) {
    Hand(R.string.wizard_hand_title, R.string.wizard_hand_text),
    Outward(R.string.wizard_outward_title, R.string.wizard_outward_text, CalibrationGesture.Outward),
    Turn(R.string.wizard_turn_title, R.string.wizard_turn_text, CalibrationGesture.Turn),
    Inward(R.string.wizard_inward_title, R.string.wizard_inward_text, CalibrationGesture.Inward),
    Tap(R.string.wizard_tap_title, R.string.wizard_tap_text, CalibrationGesture.Tap),
    Reach(R.string.wizard_reach_title, R.string.wizard_reach_text, CalibrationGesture.Reach),
    Arcs(R.string.wizard_arcs_title, R.string.wizard_arcs_text),
    Practice(R.string.wizard_practice_title, R.string.wizard_practice_text),
    DefaultHome(R.string.wizard_home_title, R.string.wizard_home_text),
}

private enum class Feedback { None, Accepted, Rejected }

/**
 * Guided calibration. Nothing is stored until the last confirmation, so leaving halfway keeps the
 * previous profile; on the first run skipping keeps the default one and goes straight to the choice
 * of the Home app. Later every step can keep what it already has, to change only a part.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SetupWizard(config: LauncherConfig, firstRun: Boolean, onClose: () -> Unit) {
    val services = LocalServices.current
    val catalog = LocalCatalog.current
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val steps = remember {
        WizardStep.entries.filter { it != WizardStep.DefaultHome || (firstRun && !SystemIntents.isDefaultHome(context)) }
    }
    var position by remember { mutableIntStateOf(0) }
    var hand by remember { mutableStateOf(config.preferences.hand) }
    val samples = remember { mutableStateMapOf<CalibrationGesture, List<GestureSample>>() }
    var feedback by remember { mutableStateOf(Feedback.None) }
    var opened by remember { mutableStateOf<String?>(null) }
    var arcs by remember { mutableStateOf(config.arcs) }
    var manual by remember { mutableStateOf(false) }
    // Step where the calibration was skipped, to go back to it from the choice of the Home app.
    var skippedFrom by remember { mutableStateOf<Int?>(null) }
    val step = steps[position]

    fun finish(profile: GestureProfile?) {
        val skipped = skippedFrom != null
        services.store.update {
            it.copy(
                gestureProfile = profile.takeUnless { skipped },
                arcs = arcs.takeUnless { skipped },
                preferences = it.preferences.copy(hand = hand, setupCompleted = true),
            )
        }
        onClose()
    }

    fun go(target: Int) {
        feedback = Feedback.None
        opened = null
        position = target.coerceIn(steps.indices)
    }

    fun back() {
        go(skippedFrom ?: (position - 1))
        skippedFrom = null
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
        val navigation = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val corner = GestureCorner.of(maxWidth.value, (maxHeight - navigation).value, hand)
        val status = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()
        val labelHeight = rememberLabelHeight()
        val geometry = remember(maxWidth, maxHeight, status, navigation, labelHeight, hand) {
            HomeGeometry(maxWidth.value, maxHeight.value, status.value, navigation.value, labelHeight.value, hand)
        }
        val profile = remember(samples.toMap(), hand, maxWidth, maxHeight, density) {
            val previous = config.gestureProfile?.let { if (hand == config.preferences.hand) it else it.mirrored() }
            val changed = samples.any { (gesture, recorded) -> gesture != CalibrationGesture.Reach && recorded.isNotEmpty() }
            val current = previous ?: if (firstRun) null else GestureProfile.default(maxWidth.value, maxHeight.value, density)
            if (changed) Calibration.learn(samples, maxWidth.value, maxHeight.value, density, current) else previous
        }

        fun advance() = if (position == steps.lastIndex) finish(profile) else go(position + 1)
        val forward = stringResource(if (position == steps.lastIndex) R.string.save else R.string.next)

        val header = @Composable {
            WizardHeader(
                step = step,
                brief = step == WizardStep.Arcs && manual,
                progress = (position + 1f) / steps.size,
                canGoBack = position > 0 || !firstRun,
                onBack = { if (position > 0) back() else onClose() },
                // The choice of the Home app has its own button to say no.
                skipLabel = if (step == WizardStep.DefaultHome) null else stringResource(if (firstRun) R.string.skip else R.string.cancel),
                onSkip = {
                    if (firstRun) {
                        skippedFrom = position
                        if (steps.last() == WizardStep.DefaultHome) go(steps.lastIndex) else finish(null)
                    } else {
                        onClose()
                    }
                },
            )
        }

        val branch = stringResource(R.string.branch_work)
        val nested = stringResource(R.string.practice_nested)
        val practiceRoots = remember(catalog, branch, nested) { practiceTree(catalog, branch, nested) }
        val gesture = step.gesture
        when {
            gesture != null -> {
                // The arcs are measured from the seed, the gestures from the edges of the display.
                val pivot = if (gesture == CalibrationGesture.Reach) GestureCorner(geometry.origin, hand) else corner
                val recorded = samples[gesture].orEmpty()
                val full = recorded.size >= MAX_CALIBRATION_SAMPLES
                CalibrationPad(
                    gesture = gesture,
                    corner = pivot,
                    enabled = !full,
                    onGesture = { trace: List<TracePoint> ->
                        val sample = Calibration.measure(trace, pivot)
                        val valid = sample != null && sample.matches(gesture)
                        if (valid) samples[gesture] = samples[gesture].orEmpty() + sample
                        feedback = if (valid) Feedback.Accepted else Feedback.Rejected
                        if (valid) haptics.confirm() else haptics.reject()
                        valid
                    },
                )
                Column {
                    header()
                    SampleCounter(recorded.size, feedback, Modifier.padding(horizontal = 24.dp))
                    if (gesture == CalibrationGesture.Reach) {
                        TextButton({ manual = true; go(position + 1) }, Modifier.padding(horizontal = 12.dp)) { Text(stringResource(R.string.arcs_manual)) }
                    }
                    WizardButtons {
                        if (recorded.isEmpty() && !firstRun) {
                            FilledTonalButton({
                                // Without a new arc there is nothing to try either.
                                val reach = gesture == CalibrationGesture.Reach
                                if (reach) arcs = config.arcs
                                go(position + if (reach) 2 else 1)
                            }) { Text(stringResource(R.string.wizard_keep)) }
                        } else {
                            OutlinedButton({ samples[gesture] = recorded.dropLast(1); feedback = Feedback.None }, enabled = recorded.isNotEmpty()) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, null, Modifier.size(ButtonDefaults.IconSize))
                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                Text(stringResource(R.string.wizard_undo_last))
                            }
                        }
                        Button(
                            {
                                if (gesture == CalibrationGesture.Reach) {
                                    val outer = (Calibration.reach(samples) ?: geometry.area.widest) / geometry.area.widest
                                    arcs = geometry.area.nearest(HomeArcs(outer * HomeArcs().inner, outer))
                                    manual = false
                                }
                                go(position + 1)
                            },
                            enabled = recorded.isNotEmpty(),
                        ) { Text(stringResource(R.string.next)) }
                    }
                }
            }
            step == WizardStep.Arcs -> ArcsStep(
                geometry = geometry,
                arcs = arcs ?: HomeArcs(),
                manual = manual,
                forward = forward,
                header = header,
                onArcs = { arcs = it },
                onManual = { manual = it },
                onDone = ::advance,
            )
            step == WizardStep.Practice -> FlowPractice(
                roots = practiceRoots,
                profile = profile,
                hand = hand,
                title = stringResource(R.string.wizard_practice_flow),
                onOpened = { opened = it.label },
            ) {
                Column {
                    header()
                    opened?.let { StatusRow(stringResource(R.string.wizard_practice_done, it), false, Modifier.padding(horizontal = 24.dp)) }
                    WizardButtons {
                        OutlinedButton({ samples.clear(); go(1) }) { Text(stringResource(R.string.wizard_restart)) }
                        Button(::advance) { Text(forward) }
                    }
                }
            }
            step == WizardStep.DefaultHome -> Column {
                val request = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
                header()
                Spacer(Modifier.height(12.dp))
                WizardButtons {
                    OutlinedButton({ finish(profile) }) { Text(stringResource(R.string.later)) }
                    Button({
                        val role = SystemIntents.requestHomeRole(context)
                        if (role != null) request.launch(role) else SystemIntents.start(context, SystemIntents.homeSettings)
                        // Once chosen, the system replaces this activity with a new Home and no result
                        // arrives here: the calibration must already be stored.
                        finish(profile)
                    }) {
                        Icon(Icons.Rounded.Home, null, Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.set_default_home))
                    }
                }
            }
            else -> Column {
                header()
                HandChoice(hand, Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) { choice ->
                    if (choice != hand) samples.clear()
                    hand = choice
                    haptics.tick()
                }
                WizardButtons { Button({ go(position + 1) }) { Text(stringResource(R.string.next)) } }
            }
        }
    }
    BackHandler(position > 0) { back() }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WizardHeader(step: WizardStep, brief: Boolean, progress: Float, canGoBack: Boolean, onBack: () -> Unit, skipLabel: String?, onSkip: () -> Unit) {
    val shown by animateFloatAsState(progress, MaterialTheme.motionScheme.slowSpatialSpec(), label = "progress")
    Column(Modifier.statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            if (canGoBack) {
                IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) }
            } else {
                Spacer(Modifier.size(16.dp))
            }
            LinearWavyProgressIndicator({ shown.coerceIn(0f, 1f) }, Modifier.weight(1f).padding(horizontal = 8.dp))
            if (skipLabel != null) TextButton(onSkip) { Text(skipLabel) } else Spacer(Modifier.size(16.dp))
        }
        // The controls need the room of the instructions.
        if (!brief) AnimatedContent(
            step,
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (slideInHorizontally { it / 4 * direction } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 * direction } + fadeOut())
            },
            label = "instructions",
        ) { current ->
            Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(current.title), style = MaterialTheme.typography.headlineLargeEmphasized)
                Text(
                    stringResource(current.text, stringResource(R.string.app_name)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun WizardButtons(alignment: Alignment.Horizontal = Alignment.End, content: @Composable () -> Unit) {
    // With large fonts the buttons go on more lines instead of breaking their texts.
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, alignment),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun SampleCounter(count: Int, feedback: Feedback, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(MAX_CALIBRATION_SAMPLES) { index ->
                val color by animateColorAsState(
                    if (index < count) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    label = "sample",
                )
                Box(Modifier.size(10.dp).background(color, CircleShape))
            }
            Text(
                stringResource(R.string.wizard_samples, count, MAX_CALIBRATION_SAMPLES),
                Modifier.padding(start = 6.dp),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        StatusRow(
            text = stringResource(
                when {
                    count >= MAX_CALIBRATION_SAMPLES -> R.string.wizard_enough
                    feedback == Feedback.Accepted -> R.string.wizard_accepted
                    feedback == Feedback.Rejected -> R.string.wizard_rejected
                    else -> R.string.wizard_waiting
                },
            ),
            error = feedback == Feedback.Rejected,
            modifier = Modifier.graphicsLayer { alpha = if (feedback == Feedback.None && count < MAX_CALIBRATION_SAMPLES) 0.72f else 1f },
            icon = feedback != Feedback.None,
        )
    }
}

@Composable
internal fun StatusRow(text: String, error: Boolean, modifier: Modifier = Modifier, icon: Boolean = true) {
    val color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (icon) Icon(if (error) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle, null, Modifier.size(20.dp), tint = color)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = if (icon) color else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Two large cards, mirrored like the hands they stand for. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HandChoice(selected: Hand, modifier: Modifier = Modifier, onSelect: (Hand) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (hand in Hand.entries) {
            val active = hand == selected
            val container by animateColorAsState(if (active) colors.primaryContainer else colors.surfaceContainerHighest, label = "container")
            val corner by animateFloatAsState(if (active) 48f else 24f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "corner")
            Surface(
                selected = active,
                onClick = { onSelect(hand) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                shape = RoundedCornerShape(corner.coerceAtLeast(0f).dp),
                color = container,
            ) {
                Column(
                    Modifier.padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        Icons.Rounded.BackHand,
                        null,
                        Modifier.size(44.dp).graphicsLayer { scaleX = if (hand == Hand.Right) -1f else 1f },
                        tint = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    )
                    Text(
                        stringResource(if (hand == Hand.Right) R.string.hand_right else R.string.hand_left),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (active) colors.onPrimaryContainer else colors.onSurface,
                    )
                }
            }
        }
    }
}

/** Small tree of installed apps with a nested branch, used only to try the gestures. */
private fun practiceTree(catalog: Catalog, branch: String, nested: String): List<LauncherNode> {
    val apps = catalog.apps.filterNot { it.otherProfile }.take(11).map { AppShortcut(it.key) }
    if (apps.size < 6) return apps
    val inner = Folder("practice-nested", nested, apps.takeLast(3))
    val outer = Folder("practice", branch, apps.drop(3).take(2) + inner)
    return listOf(apps[0], apps[1], outer, apps[2])
}
