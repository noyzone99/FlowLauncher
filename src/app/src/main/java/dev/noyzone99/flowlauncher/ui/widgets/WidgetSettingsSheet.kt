package dev.noyzone99.flowlauncher.ui.widgets

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.WidthFull
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Square
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WidthNormal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.model.LauncherConfig
import dev.noyzone99.flowlauncher.domain.widget.ArtworkShape
import dev.noyzone99.flowlauncher.domain.widget.BuiltInWidget
import dev.noyzone99.flowlauncher.domain.widget.ClockAlign
import dev.noyzone99.flowlauncher.domain.widget.ClockColor
import dev.noyzone99.flowlauncher.domain.widget.ClockFont
import dev.noyzone99.flowlauncher.domain.widget.ClockLayout
import dev.noyzone99.flowlauncher.domain.widget.ClockStyle
import dev.noyzone99.flowlauncher.domain.widget.PlayerBackdrop
import dev.noyzone99.flowlauncher.domain.widget.PlayerStyle
import dev.noyzone99.flowlauncher.platform.SystemIntents
import dev.noyzone99.flowlauncher.ui.common.LocalServices
import dev.noyzone99.flowlauncher.ui.settings.ChoiceRow
import dev.noyzone99.flowlauncher.ui.settings.SettingsGroup
import dev.noyzone99.flowlauncher.ui.settings.SettingsRow
import dev.noyzone99.flowlauncher.ui.settings.SliderRow
import kotlin.math.roundToInt

val BuiltInWidget.label: Int
    get() = when (this) {
        BuiltInWidget.Clock -> R.string.widget_clock
        BuiltInWidget.Player -> R.string.widget_player
    }

/**
 * Settings of a widget of the launcher. There is no scrim and the sheet stays below the widgets,
 * no taller than [maxHeight]: the preview is the widget itself.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WidgetSettingsSheet(widget: BuiltInWidget, config: LauncherConfig, maxHeight: Dp, onDismiss: () -> Unit) {
    val store = LocalServices.current.store
    val sheet = rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismiss, sheetState = sheet, scrimColor = Color.Transparent, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        // The handle of the sheet takes the rest.
        Column(Modifier.heightIn(max = maxHeight - 48.dp)) {
            Row(Modifier.padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(widget.label), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmallEmphasized)
                TextButton({
                    store.update {
                        when (widget) {
                            BuiltInWidget.Clock -> it.copy(clock = ClockStyle())
                            BuiltInWidget.Player -> it.copy(player = PlayerStyle())
                        }
                    }
                }) { Text(stringResource(R.string.reset)) }
            }
            Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
                when (widget) {
                    BuiltInWidget.Clock -> ClockSettings(config.clock) { change -> store.update { it.copy(clock = change(it.clock)) } }
                    BuiltInWidget.Player -> PlayerSettings(config.player) { change -> store.update { it.copy(player = change(it.player)) } }
                }
            }
        }
    }
}

@Composable
private fun ClockSettings(style: ClockStyle, change: ((ClockStyle) -> ClockStyle) -> Unit) {
    val resources = LocalResources.current
    val granted by LocalServices.current.notifications.granted.collectAsStateWithLifecycle()
    SettingsGroup(stringResource(R.string.clock_text)) {
        row { FontRow(style) { font -> change { it.copy(font = font) } } }
        if (style.font.weights.size > 1) row { WeightRow(style) { weight -> change { it.copy(weight = weight) } } }
        if (style.font == ClockFont.Flex && !style.fill) row {
            SliderRow(Icons.Rounded.WidthNormal, R.string.clock_width, style.width.toFloat(), ClockStyle.WIDTHS.toFloats(), "${style.width}%") { value ->
                change { it.copy(width = value.roundToInt()) }
            }
        }
        row {
            SliderRow(Icons.Rounded.SpaceBar, R.string.clock_spacing, style.spacing, ClockStyle.SPACINGS, "${(style.spacing * 100).roundToInt()}%") { value ->
                change { it.copy(spacing = value) }
            }
        }
        row {
            SliderRow(Icons.Rounded.FormatSize, R.string.clock_size, style.size, ClockStyle.SIZES, "${(style.size * 100).roundToInt()}%") { value ->
                change { it.copy(size = value) }
            }
        }
    }
    SettingsGroup(stringResource(R.string.clock_arrangement)) {
        switch(Icons.Rounded.AvTimer, resources.getString(R.string.clock_seconds), resources.getString(R.string.clock_seconds_text), style.showSeconds) { value ->
            change { it.copy(showSeconds = value) }
        }
        switch(Icons.Rounded.WidthFull, resources.getString(R.string.clock_fill), resources.getString(R.string.clock_fill_text), style.fill) { value ->
            change { it.copy(fill = value) }
        }
        row {
            ChoiceRow(Icons.Rounded.ViewAgenda, R.string.clock_layout, ClockLayout.entries, style.layout, { it.label }) { value ->
                change { it.copy(layout = value) }
            }
        }
        row {
            ChoiceRow(Icons.Rounded.FormatAlignCenter, R.string.clock_align, ClockAlign.entries, style.align, { it.label }, { it.icon }) { value ->
                change { it.copy(align = value) }
            }
        }
        row {
            ChoiceRow(Icons.Rounded.Palette, R.string.widget_color, ClockColor.entries, style.color, { it.label }) { value ->
                change { it.copy(color = value) }
            }
        }
    }
    SettingsGroup(stringResource(R.string.clock_details)) {
        switch(Icons.Rounded.CalendarToday, resources.getString(R.string.clock_date), null, style.showDate) { value -> change { it.copy(showDate = value) } }
        switch(Icons.Rounded.Alarm, resources.getString(R.string.clock_alarm), resources.getString(R.string.clock_alarm_text), style.showAlarm) { value ->
            change { it.copy(showAlarm = value) }
        }
        switch(Icons.Rounded.HourglassTop, resources.getString(R.string.clock_timers), resources.getString(R.string.clock_timers_text), style.showTimers) { value ->
            change { it.copy(showTimers = value) }
        }
        if (style.showTimers && !granted) row { AccessRow(R.string.access_timers) }
        switch(Icons.Rounded.BatteryFull, resources.getString(R.string.clock_battery), null, style.showCharge) { value -> change { it.copy(showCharge = value) } }
    }
}

@Composable
private fun PlayerSettings(style: PlayerStyle, change: ((PlayerStyle) -> PlayerStyle) -> Unit) {
    val resources = LocalResources.current
    val granted by LocalServices.current.notifications.granted.collectAsStateWithLifecycle()
    if (!granted) SettingsGroup(stringResource(R.string.access_section)) { row { AccessRow(R.string.access_player) } }
    SettingsGroup(stringResource(R.string.section_appearance)) {
        row {
            ChoiceRow(Icons.Rounded.Palette, R.string.player_backdrop, PlayerBackdrop.entries, style.backdrop, { it.label }, { it.icon }) { value ->
                change { it.copy(backdrop = value) }
            }
        }
        row {
            ChoiceRow(Icons.Rounded.Category, R.string.player_shape, ArtworkShape.entries, style.shape, { it.label }, { it.icon }) { value ->
                change { it.copy(shape = value) }
            }
        }
    }
    SettingsGroup(stringResource(R.string.player_controls)) {
        switch(Icons.Rounded.ViewCarousel, resources.getString(R.string.player_separate), resources.getString(R.string.player_separate_text), style.separate) { value ->
            change { it.copy(separate = value) }
        }
        switch(Icons.Rounded.Schedule, resources.getString(R.string.player_times), resources.getString(R.string.player_times_text), style.showTimes) { value ->
            change { it.copy(showTimes = value) }
        }
        switch(Icons.Rounded.Shuffle, resources.getString(R.string.player_extras), resources.getString(R.string.player_extras_text), style.showExtras) { value ->
            change { it.copy(showExtras = value) }
        }
    }
}

/** Leads to the permission of the system. */
@Composable
fun AccessRow(reason: Int) {
    val context = LocalContext.current
    val access = LocalServices.current.notifications
    SettingsRow(
        Icons.Rounded.Notifications,
        stringResource(R.string.access_title),
        stringResource(reason),
    ) { TextButton({ SystemIntents.start(context, access.settings) }) { Text(stringResource(R.string.allow)) } }
}

@Composable
private fun FontRow(style: ClockStyle, onSelect: (ClockFont) -> Unit) = SpecimenRow(
    Icons.Rounded.TextFields, R.string.clock_font, ClockFont.entries, style.font, { it.label }, { style.copy(font = it) }, onSelect,
)

@Composable
private fun WeightRow(style: ClockStyle, onSelect: (Int) -> Unit) = SpecimenRow(
    Icons.Rounded.FormatBold, R.string.clock_weight, style.font.weights, style.shownWeight, ::weightLabel, { style.copy(weight = it) }, onSelect,
)

private fun weightLabel(weight: Int) = when (weight) {
    300 -> R.string.weight_light
    400 -> R.string.weight_regular
    600 -> R.string.weight_semibold
    700 -> R.string.weight_bold
    else -> R.string.weight_extrabold
}

/** Choice between styles of the digits, each one written in its own style. */
@Composable
private fun <T> SpecimenRow(
    icon: ImageVector,
    title: Int,
    options: List<T>,
    current: T,
    label: (T) -> Int,
    style: (T) -> ClockStyle,
    onSelect: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(bottom = 16.dp)) {
        SettingsRow(icon, stringResource(title), stringResource(label(current)))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (option in options) {
                val selected = option == current
                val shown = style(option)
                val shape = RoundedCornerShape(if (selected) 28.dp else 16.dp)
                Column(
                    Modifier
                        .clip(shape)
                        .border(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
                        .selectable(selected, role = Role.RadioButton) { onSelect(option) }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "12",
                        style = TextStyle(
                            fontFamily = shown.font.family(shown.shownWeight, 100),
                            fontWeight = FontWeight(shown.shownWeight),
                            fontSize = 30.sp,
                            lineHeight = 38.sp,
                        ),
                        color = if (selected) colors.primary else colors.onSurface,
                    )
                    Text(stringResource(label(option)), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

private fun IntRange.toFloats() = first.toFloat()..last.toFloat()

private val ClockLayout.label
    get() = when (this) {
        ClockLayout.Line -> R.string.clock_layout_line
        ClockLayout.Stacked -> R.string.clock_layout_stacked
    }

private val ClockAlign.label
    get() = when (this) {
        ClockAlign.Start -> R.string.align_start
        ClockAlign.Center -> R.string.align_center
        ClockAlign.End -> R.string.align_end
    }

private val ClockAlign.icon
    get() = when (this) {
        ClockAlign.Start -> Icons.AutoMirrored.Rounded.FormatAlignLeft
        ClockAlign.Center -> Icons.Rounded.FormatAlignCenter
        ClockAlign.End -> Icons.AutoMirrored.Rounded.FormatAlignRight
    }

private val ClockColor.label
    get() = when (this) {
        ClockColor.Wallpaper -> R.string.color_wallpaper
        ClockColor.Accent -> R.string.color_accent
        ClockColor.Duo -> R.string.color_duo
    }

private val PlayerBackdrop.label
    get() = when (this) {
        PlayerBackdrop.Colors -> R.string.backdrop_colors
        PlayerBackdrop.Artwork -> R.string.backdrop_artwork
        PlayerBackdrop.Theme -> R.string.backdrop_theme
        PlayerBackdrop.Clear -> R.string.backdrop_clear
    }

private val PlayerBackdrop.icon
    get() = when (this) {
        PlayerBackdrop.Colors -> Icons.Rounded.Colorize
        PlayerBackdrop.Artwork -> Icons.Rounded.Image
        PlayerBackdrop.Theme -> Icons.Rounded.FormatPaint
        PlayerBackdrop.Clear -> Icons.Rounded.Wallpaper
    }

private val ArtworkShape.label
    get() = when (this) {
        ArtworkShape.Rounded -> R.string.shape_rounded
        ArtworkShape.Circle -> R.string.shape_circle
        ArtworkShape.Cookie -> R.string.shape_cookie
        ArtworkShape.Clover -> R.string.shape_clover
    }

private val ArtworkShape.icon
    get() = when (this) {
        ArtworkShape.Rounded -> Icons.Rounded.Square
        ArtworkShape.Circle -> Icons.Rounded.Circle
        ArtworkShape.Cookie -> Icons.Rounded.Settings
        ArtworkShape.Clover -> Icons.Rounded.LocalFlorist
    }
