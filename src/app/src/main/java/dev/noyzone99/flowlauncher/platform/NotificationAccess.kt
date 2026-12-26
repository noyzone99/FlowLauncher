package dev.noyzone99.flowlauncher.platform

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.TextView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Timer or stopwatch of a clock app. [base] is on the elapsed-realtime clock. */
data class RunningTimer(
    val key: String,
    val base: Long,
    val countDown: Boolean,
    /** Text shown by the app while it is paused. */
    val paused: String?,
    val open: PendingIntent?,
)

/**
 * Optional permission granted by the user in the system settings. Android requires it to follow
 * the media sessions of the other apps, and clock apps publish their timers only as notifications.
 */
class NotificationAccess(private val context: Context) {
    private val component = ComponentName(context, FlowNotificationListener::class.java)
    private val state = MutableStateFlow(false)
    val granted: StateFlow<Boolean> = state.asStateFlow()
    val timers: StateFlow<List<RunningTimer>> = FlowNotificationListener.timers.asStateFlow()

    /** Apps with media controls among the notifications, or null while they are not known. */
    val players: StateFlow<Set<String>?> = FlowNotificationListener.players.asStateFlow()

    init {
        refresh()
    }

    /** The system does not announce the change: it is read again whenever the Home comes back. */
    fun refresh() {
        state.value = context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(component)
    }

    val listener: ComponentName get() = component

    val settings: Intent
        get() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
}

/** Reads only the notifications of the clock apps, and which apps show media controls. Nothing is stored or sent. */
class FlowNotificationListener : NotificationListenerService() {
    private val clocks = mutableMapOf<String, Boolean>()
    private val media = mutableMapOf<String, String>()

    override fun onListenerConnected() {
        val found = runCatching { activeNotifications.orEmpty().toList() }.getOrDefault(emptyList())
        timers.value = found.mapNotNull(::timer)
        media.clear()
        found.filter { it.hasMedia }.forEach { media[it.key] = it.packageName }
        players.value = media.values.toSet()
    }

    override fun onListenerDisconnected() {
        timers.value = emptyList()
        players.value = null
    }

    override fun onNotificationPosted(notification: StatusBarNotification) {
        if (notification.hasMedia) media[notification.key] = notification.packageName else media.remove(notification.key)
        players.value = media.values.toSet()
        if (!isClock(notification.packageName)) return
        val timer = timer(notification)
        val others = timers.value.filter { it.key != notification.key }
        timers.value = if (timer == null) others else others + timer
    }

    override fun onNotificationRemoved(notification: StatusBarNotification) {
        timers.value = timers.value.filter { it.key != notification.key }
        media.remove(notification.key)
        players.value = media.values.toSet()
    }

    private val StatusBarNotification.hasMedia get() = notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)

    private fun isClock(packageName: String) = clocks.getOrPut(packageName) {
        packageManager.resolveActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).setPackage(packageName), 0) != null
    }

    private fun timer(posted: StatusBarNotification): RunningTimer? {
        val notification = posted.notification
        if (!isClock(posted.packageName) || notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        fun timer(base: Long, countDown: Boolean, paused: String? = null) =
            RunningTimer(posted.key, base, countDown, paused, notification.contentIntent)

        if (notification.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)) {
            val base = notification.`when` - System.currentTimeMillis() + SystemClock.elapsedRealtime()
            return timer(base, notification.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        }
        // Most clock apps draw their own layout: the time is in the chronometer inside it.
        @Suppress("DEPRECATION")
        val layout = notification.contentView ?: notification.bigContentView ?: return null
        val views = runCatching { layout.apply(this, FrameLayout(this)).flatten() }.getOrNull() ?: return null
        views.firstNotNullOfOrNull { it as? Chronometer }?.let { return timer(it.base, it.isCountDown) }
        val text = views.firstNotNullOfOrNull { view -> (view as? TextView)?.text?.toString()?.takeIf(CLOCK::matches) }
        return text?.let { timer(0, countDown = true, paused = it) }
    }

    private fun View.flatten(): List<View> = when {
        visibility != View.VISIBLE -> emptyList()
        this is ViewGroup -> listOf(this) + (0 until childCount).flatMap { getChildAt(it).flatten() }
        else -> listOf(this)
    }

    companion object {
        internal val players = MutableStateFlow<Set<String>?>(null)
        internal val timers = MutableStateFlow<List<RunningTimer>>(emptyList())
        private val CLOCK = Regex("""[-−]?\d{1,2}(:\d{2}){1,2}([.,]\d+)?""")
    }
}
