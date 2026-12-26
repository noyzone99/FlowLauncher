package dev.noyzone99.flowlauncher.ui.widgets

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.os.BatteryManager
import android.os.SystemClock
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.widget.ClockAlign
import dev.noyzone99.flowlauncher.domain.widget.ClockColor
import dev.noyzone99.flowlauncher.domain.widget.ClockLayout
import dev.noyzone99.flowlauncher.domain.widget.ClockStyle
import dev.noyzone99.flowlauncher.domain.widget.TimeLeft
import dev.noyzone99.flowlauncher.platform.RunningTimer
import dev.noyzone99.flowlauncher.platform.SystemIntents
import dev.noyzone99.flowlauncher.ui.common.LocalServices
import dev.noyzone99.flowlauncher.ui.common.withShadow
import dev.noyzone99.flowlauncher.ui.theme.LocalWallpaperPalette
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.delay

/** Short information under the time: an alarm, a timer, the battery. */
private class ClockFact(val icon: ImageVector, val text: String, val action: String, val onClick: () -> Unit)

/** Clock drawn on the wallpaper, with what is worth knowing at a glance beside it. */
@Composable
fun ClockWidget(style: ClockStyle, interactive: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val density = LocalDensity.current
    val palette = LocalWallpaperPalette.current
    val time by rememberCurrentTime(style.showSeconds)
    // Only the digits change every second.
    val now = remember(time.truncatedTo(ChronoUnit.MINUTES)) { time.truncatedTo(ChronoUnit.MINUTES) }
    val seconds = if (style.showSeconds) "%02d".format(locale, time.second) else null
    val hours24 = DateFormat.is24HourFormat(context)
    val hours = now.format(remember(locale, hours24) { DateTimeFormatter.ofPattern(if (hours24) "HH" else "h", locale) })
    val minutes = now.format(remember(locale) { DateTimeFormatter.ofPattern("mm", locale) })
    val facts = clockFacts(style, now, locale)
    val dateStyle = MaterialTheme.typography.titleMedium.withShadow(palette.shadow)
    val factStyle = MaterialTheme.typography.labelLarge.withShadow(palette.shadow)
    val measurer = rememberTextMeasurer()
    val alignment = when (style.align) {
        ClockAlign.Start -> Alignment.Start
        ClockAlign.Center -> Alignment.CenterHorizontally
        ClockAlign.End -> Alignment.End
    }

    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
        val lines = (if (style.showDate) 1 else 0) + (if (facts.isNotEmpty()) 1 else 0)
        val beside = lines > 0 && maxHeight < 104.dp && maxWidth > 240.dp
        // In a small widget the date is enough.
        val shownFacts = if (lines < 2 || beside || maxHeight >= 104.dp) facts else emptyList()
        val rows = if (beside) 0 else (if (style.showDate) 1 else 0) + (if (shownFacts.isNotEmpty()) 1 else 0)
        val share = if (seconds == null) 0.56f else 0.64f
        val timeWidth = (if (beside) maxWidth * share else maxWidth) - 16.dp
        val sample = "0".repeat(hours.length) + if (seconds == null) ":00" else ":00:00"
        val face = remember(style, constraints, sample, rows, beside, density) {
            with(density) {
                ClockFitter(measurer, density).fit(
                    style = style,
                    sample = sample,
                    width = timeWidth.toPx(),
                    height = constraints.maxHeight - rows * (LINE.toPx() + 4.dp.toPx()) - 6.dp.toPx(),
                    largest = (if (style.layout == ClockLayout.Stacked) 150.dp else 128.dp).toPx(),
                )
            }
        }
        val detailsWidth = maxWidth * (1f - share) - 8.dp
        // Some fonts have digits of different widths: hours and minutes must not move with the seconds.
        val steady = if (seconds == null) {
            0.dp
        } else {
            remember(face, hours, minutes) { with(density) { measurer.measure("$hours:$minutes:00", face, softWrap = false).size.width.toDp() } }
        }
        val clock: @Composable () -> Unit = {
            val first = if (style.color == ClockColor.Accent) palette.accent else palette.content
            val second = if (style.color == ClockColor.Wallpaper) palette.content else palette.accent
            val stacked = style.layout == ClockLayout.Stacked
            val spoken = "$hours:$minutes"
            Column(
                Modifier.widgetAction(interactive, stringResource(R.string.open_alarms)) { SystemIntents.start(context, SystemIntents.alarms) }
                    .clearAndSetSemantics { contentDescription = spoken },
                horizontalAlignment = alignment,
            ) {
                val digits = face.withShadow(palette.shadow)
                if (stacked) {
                    Text(hours.padStart(2, '0'), Modifier.digitLine(style.font, face), style = digits, color = first, maxLines = 1, softWrap = false)
                    Text(minutes, Modifier.digitLine(style.font, face), style = digits, color = second, maxLines = 1, softWrap = false)
                    if (seconds != null) Text(seconds, Modifier.digitLine(style.font, face), style = digits, color = second, maxLines = 1, softWrap = false)
                } else {
                    val text = buildAnnotatedString {
                        withStyle(SpanStyle(first)) { append("$hours:") }
                        withStyle(SpanStyle(second)) { append(if (seconds == null) minutes else "$minutes:$seconds") }
                    }
                    Text(text, Modifier.digitLine(style.font, face).widthIn(min = steady), style = digits, maxLines = 1, softWrap = false)
                }
            }
        }
        val details: @Composable ColumnScope.() -> Unit = {
            if (style.showDate) {
                BoxWithConstraints(contentAlignment = Alignment.CenterStart) {
                    val room = constraints.maxWidth - with(density) { 16.dp.toPx() }
                    val date = remember(now.toLocalDate(), locale, room, dateStyle) {
                        val options = DATES.map { skeleton ->
                            now.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale))
                                .replaceFirstChar { it.titlecase(locale) }
                        }
                        options.firstOrNull { measurer.measure(it, dateStyle, softWrap = false).size.width <= room } ?: options.last()
                    }
                    Text(
                        date,
                        Modifier.widgetAction(interactive, stringResource(R.string.open_calendar)) {
                            SystemIntents.start(context, SystemIntents.calendar)
                        },
                        style = dateStyle,
                        color = palette.content,
                        maxLines = 1,
                    )
                }
            }
            if (shownFacts.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp, alignment),
                    maxLines = if (beside) 2 else 1,
                ) {
                    for (fact in shownFacts) {
                        Row(
                            Modifier.widgetAction(interactive, fact.action, fact.onClick),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(fact.icon, null, Modifier.size(16.dp), tint = palette.accent)
                            Text(fact.text, style = factStyle, color = palette.content, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (beside) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, alignment),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                clock()
                Column(Modifier.widthIn(max = detailsWidth), content = details)
            }
        } else {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = alignment) {
                clock()
                details()
            }
        }
    }
}

/** Text line of a detail, which follows the font size of the system, plus its padding. */
private val LINE = 24.sp
private val DATES = listOf("EEEEdMMMM", "EEEdMMM", "dMMM")

@Composable
private fun clockFacts(style: ClockStyle, now: LocalDateTime, locale: Locale): List<ClockFact> {
    val context = LocalContext.current
    val timers = if (style.showTimers) LocalServices.current.notifications.timers.collectAsStateWithLifecycle().value else emptyList()
    val elapsed by rememberSeconds(running = timers.any { it.paused == null })
    val alarm = if (style.showAlarm) rememberNextAlarm().value else null
    val battery = if (style.showCharge) rememberBattery().value else null
    val openTimer = stringResource(R.string.open_timer)
    val openAlarms = stringResource(R.string.open_alarms)
    val openBattery = stringResource(R.string.open_battery)
    return buildList {
        // First the countdown closest to its end, last what is paused.
        for (timer in timers.sortedWith(compareBy({ it.paused != null }, { !it.countDown }, { it.base }))) {
            add(ClockFact(timer.icon, timer.text(elapsed), openTimer) { timer.open?.let { SystemIntents.open(context, it) } })
        }
        if (alarm != null) {
            val left = remember(alarm.triggerTime, now, locale) { TimeLeft.of(alarm.triggerTime - System.currentTimeMillis()).spoken(locale) }
            add(ClockFact(Icons.Rounded.Alarm, stringResource(R.string.alarm_in, left), openAlarms) {
                val opened = alarm.showIntent?.let { SystemIntents.open(context, it) } ?: false
                if (!opened) SystemIntents.start(context, SystemIntents.alarms)
            })
        }
        if (battery != null) {
            val icon = if (battery.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull
            add(ClockFact(icon, stringResource(R.string.percent, battery.level), openBattery) { SystemIntents.start(context, SystemIntents.battery) })
        }
    }
}

private val RunningTimer.icon
    get() = when {
        paused != null -> Icons.Rounded.Pause
        countDown -> Icons.Rounded.HourglassTop
        else -> Icons.Rounded.Timer
    }

private fun RunningTimer.text(elapsed: Long): String =
    // A countdown is rounded up like in the clock apps, so it reaches zero when it rings.
    paused ?: TimeLeft.digits(if (countDown) base - elapsed + 999 else elapsed - base)

private fun TimeLeft.spoken(locale: Locale): String {
    val parts = listOf(days to MeasureUnit.DAY, hours to MeasureUnit.HOUR, minutes to MeasureUnit.MINUTE).filter { it.first > 0 }
    val shown = parts.ifEmpty { listOf(0 to MeasureUnit.MINUTE) }
    return MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT)
        .formatMeasures(*shown.map { (amount, unit) -> Measure(amount, unit) }.toTypedArray())
}

private fun Modifier.widgetAction(enabled: Boolean, label: String, onClick: () -> Unit): Modifier =
    clip(RoundedCornerShape(16.dp))
        .then(if (enabled) Modifier.clickable(onClickLabel = label, onClick = onClick) else Modifier)
        .padding(horizontal = 8.dp, vertical = 2.dp)

/** Follows the minute ticks of the system. A timer runs only for the [seconds], while they are visible. */
@Composable
private fun rememberCurrentTime(seconds: Boolean): State<LocalDateTime> {
    val minutes = rememberFromBroadcasts(Intent.ACTION_TIME_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED) { LocalDateTime.now() }
    if (!seconds) return minutes
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(LocalDateTime.now(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = LocalDateTime.now()
                // Together with the clock of the system, right after each second begins.
                delay(1000L - System.currentTimeMillis() % 1000)
            }
        }
    }
}

@Composable
private fun rememberNextAlarm(): State<AlarmManager.AlarmClockInfo?> =
    rememberFromBroadcasts(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED) { context ->
        context.getSystemService(AlarmManager::class.java).nextAlarmClock
    }

private data class Battery(val level: Int, val charging: Boolean)

@Composable
private fun rememberBattery(): State<Battery> = rememberFromBroadcasts(Intent.ACTION_BATTERY_CHANGED) { context ->
    val manager = context.getSystemService(BatteryManager::class.java)
    Battery(manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY), manager.isCharging)
}

@Composable
private fun <T> rememberFromBroadcasts(vararg actions: String, read: (Context) -> T): State<T> {
    val context = LocalContext.current
    return produceState(read(context), context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                value = read(context)
            }
        }
        val filter = IntentFilter().apply { actions.forEach(::addAction) }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        // What changed between the first reading and the registration.
        value = read(context)
        awaitDispose { context.unregisterReceiver(receiver) }
    }
}

/** Elapsed realtime, refreshed every second only while something is [running] and visible. */
@Composable
fun rememberSeconds(running: Boolean): State<Long> {
    val time = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(running, lifecycle) {
        if (!running) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                time.longValue = SystemClock.elapsedRealtime()
                delay(1000)
            }
        }
    }
    return time
}
