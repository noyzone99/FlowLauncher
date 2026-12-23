package dev.noyzone99.flowlauncher.ui.widgets

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.platform.SystemIntents
import dev.noyzone99.flowlauncher.ui.common.withShadow
import dev.noyzone99.flowlauncher.ui.theme.LocalWallpaperPalette
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Clock and date drawn on the wallpaper. They open the alarms and the calendar of the system. */
@Composable
fun ClockWidget(interactive: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val palette = LocalWallpaperPalette.current
    val now by rememberCurrentTime()
    val hours24 = DateFormat.is24HourFormat(context)
    val time = remember(locale, hours24) { DateTimeFormatter.ofPattern(if (hours24) "HH:mm" else "h:mm", locale) }
    val dates = remember(locale) {
        listOf("EEEEdMMMM", "EEEdMMM").map { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, it), locale) }
    }
    val timeText = now.format(time)
    val (longDate, shortDate) = dates.map { format -> now.format(format).replaceFirstChar { it.titlecase(locale) } }

    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
        val dateStyle = MaterialTheme.typography.titleMedium.withShadow(palette.shadow)
        val base = MaterialTheme.typography.displayLarge
            .copy(fontWeight = FontWeight.Medium, letterSpacing = (-0.03).em)
            .withShadow(palette.shadow)
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        // The largest size that fits both the width and the height of the widget.
        val style = remember(constraints, timeText.length, density, base) {
            val reference = base.copy(fontSize = 100.sp, lineHeight = 100.sp)
            val measured = measurer.measure("0".repeat(timeText.length - 1) + ":", reference, softWrap = false).size
            val room = with(density) { constraints.maxHeight - 44.dp.toPx() }
            val scale = minOf((constraints.maxWidth - with(density) { 32.dp.toPx() }) / measured.width, room / measured.height)
            val size = (100f * scale).coerceIn(24f, 104f / density.fontScale)
            base.copy(fontSize = size.sp, lineHeight = size.sp)
        }
        val dateText = remember(constraints, longDate, shortDate, density, dateStyle) {
            val room = constraints.maxWidth - with(density) { 32.dp.toPx() }
            if (measurer.measure(longDate, dateStyle, softWrap = false).size.width <= room) longDate else shortDate
        }
        Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.Center) {
            Text(
                timeText,
                Modifier.widgetAction(interactive, stringResource(R.string.open_alarms)) {
                    SystemIntents.start(context, SystemIntents.alarms)
                },
                style = style,
                color = palette.content,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                dateText,
                Modifier.widgetAction(interactive, stringResource(R.string.open_calendar)) {
                    SystemIntents.start(context, SystemIntents.calendar)
                },
                style = dateStyle,
                color = palette.content,
                maxLines = 1,
            )
        }
    }
}

private fun Modifier.widgetAction(enabled: Boolean, label: String, onClick: () -> Unit): Modifier =
    clip(RoundedCornerShape(16.dp))
        .then(if (enabled) Modifier.clickable(onClickLabel = label, onClick = onClick) else Modifier)
        .padding(horizontal = 8.dp, vertical = 2.dp)

/** Follows the minute ticks of the system instead of keeping a timer alive. */
@Composable
private fun rememberCurrentTime() = LocalContext.current.let { context ->
    produceState(LocalDateTime.now(), context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                value = LocalDateTime.now()
            }
        }
        val filter = IntentFilter(Intent.ACTION_TIME_TICK).apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        awaitDispose { context.unregisterReceiver(receiver) }
    }
}
