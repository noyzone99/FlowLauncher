// Only this controller reads shuffle and repeat from any kind of session without connecting a player to it.
@file:Suppress("DEPRECATION")

package dev.noyzone99.flowlauncher.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import dev.noyzone99.flowlauncher.domain.widget.PlayerSlot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Button defined by the app that is playing, with its own icon: favorite, speed, skip 15 seconds. */
class PlayerAction(val id: String, val label: String, val icon: ImageBitmap, val available: Boolean = true, val run: () -> Unit) {
    fun disabled() = PlayerAction(id, label, icon, available = false) { }
}

enum class RepeatMode { Off, All, One }

enum class Skip { Track, Time }

/** Where the contents of a player come from. */
enum class PlayerSource {
    /** The app is running. */
    Session,

    /** The app is not running, but it can start from here. */
    Resting,

    /** There is no player at all. */
    None,
}

/** What the device is playing. Times are in milliseconds, [updatedAt] on the elapsed-realtime clock. */
data class NowPlaying(
    val packageName: String,
    val app: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val playing: Boolean,
    val position: Long,
    val updatedAt: Long,
    val speed: Float,
    /** Zero for live streams. */
    val duration: Long,
    val canSeek: Boolean,
    /** Podcasts and audiobooks often move inside the track instead of changing it. */
    val previous: Skip?,
    val next: Skip?,
    /** Null when the app does not offer them, or offers them among its own [actions]. */
    val shuffle: Boolean?,
    val repeat: RepeatMode?,
    /** At most one for each place. The ones that the app has withdrawn stay, not available. */
    val actions: Map<PlayerSlot, PlayerAction>,
    val remote: PlayerRemote,
    val source: PlayerSource = PlayerSource.Session,
) {
    fun positionAt(elapsed: Long): Long {
        val moved = if (playing) ((elapsed - updatedAt).coerceAtLeast(0) * speed).toLong() else 0
        val current = (position + moved).coerceAtLeast(0)
        return if (duration > 0) current.coerceAtMost(duration) else current
    }

    companion object {
        /** With nothing but the texts. */
        fun idle(source: PlayerSource, packageName: String, app: String, title: String, artist: String, art: Bitmap?, remote: PlayerRemote) = NowPlaying(
            packageName, app, title, artist, art,
            playing = false, position = 0, updatedAt = 0, speed = 0f, duration = 0, canSeek = false,
            previous = null, next = null, shuffle = null, repeat = null, actions = emptyMap(), remote = remote, source = source,
        )
    }
}

/**
 * [current] is the app to show alone, among those that are running. [apps] has one element for each
 * app, in the order they appeared, with the ones that can start again. [latest] is the last one heard.
 */
data class Players(val current: NowPlaying? = null, val apps: List<NowPlaying> = emptyList(), val latest: String? = null)

/** Commands of a player. Those that an app does not offer do nothing. */
interface PlayerRemote {
    fun toggle(playing: Boolean) = Unit
    fun seek(position: Long) = Unit
    fun shuffle(on: Boolean) = Unit
    fun repeat(mode: RepeatMode) = Unit
    fun previous(skip: Skip) = Unit
    fun next(skip: Skip) = Unit
    fun open(context: Context) = Unit

    object None : PlayerRemote
}

/** Sends the commands to the app through its own media session. */
private class SessionRemote(private val controller: MediaControllerCompat) : PlayerRemote {
    private val transport get() = controller.transportControls

    override fun toggle(playing: Boolean) = if (playing) transport.pause() else transport.play()
    override fun seek(position: Long) = transport.seekTo(position)
    override fun shuffle(on: Boolean) =
        transport.setShuffleMode(if (on) PlaybackStateCompat.SHUFFLE_MODE_ALL else PlaybackStateCompat.SHUFFLE_MODE_NONE)

    override fun repeat(mode: RepeatMode) = transport.setRepeatMode(
        when (mode) {
            RepeatMode.Off -> PlaybackStateCompat.REPEAT_MODE_NONE
            RepeatMode.All -> PlaybackStateCompat.REPEAT_MODE_ALL
            RepeatMode.One -> PlaybackStateCompat.REPEAT_MODE_ONE
        },
    )

    override fun previous(skip: Skip) = if (skip == Skip.Track) transport.skipToPrevious() else transport.rewind()
    override fun next(skip: Skip) = if (skip == Skip.Track) transport.skipToNext() else transport.fastForward()

    override fun open(context: Context) {
        val opened = controller.sessionActivity?.let { SystemIntents.open(context, it) } ?: false
        if (!opened) context.packageManager.getLaunchIntentForPackage(controller.packageName)?.let { SystemIntents.start(context, it) }
    }
}

/** Follows the media sessions of every app, only while somebody is looking at them. */
@OptIn(ExperimentalCoroutinesApi::class)
class NowPlayingMonitor(private val context: Context, private val scope: CoroutineScope, private val access: NotificationAccess) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val icons = mutableMapOf<String, ActionIcon?>()

    private val starter = PlayerStarter(context, access)
    private val history = PlayerHistory(context, scope)
    private val requested = MutableStateFlow<String?>(null)
    private var start: Job? = null
    private var inFront = false

    /** Apps that have been asked while closed, which starts them for a moment: once is enough. */
    private val probed = mutableSetOf<String>()
    private val probing = mutableSetOf<String>()

    /** Session for which each app has already answered whether it can start again. */
    private val asked = mutableMapOf<String, MediaSession.Token>()

    /** Null until the first reading. */
    val players: StateFlow<Players?> = access.granted
        .flatMapLatest { granted -> if (granted) sessions() else flowOf(Players()) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    /** The app that has been asked to play and has not started yet. */
    val starting: StateFlow<String?> = requested.asStateFlow()

    private fun resume(packageName: String) {
        start?.cancel()
        inFront = true
        start = scope.launch {
            requested.value = packageName
            try {
                val started = starter.start(packageName, history.resumption(packageName)) { patience ->
                    withTimeoutOrNull(patience) { players.first { it?.apps?.any { app -> app.packageName == packageName && app.playing } == true } } != null
                }
                if (started) return@launch
                // An app that wants to be opened first, unless the user has gone elsewhere.
                val hidden = starter.hidden(packageName)
                if (!hidden) history.mark(packageName, Resumption.No)
                if (inFront) if (hidden) starter.openAndPlay(packageName) else starter.open(packageName)
            } finally {
                if (requested.value == packageName) requested.value = null
            }
        }
    }

    /** The Home is no longer visible: from now on nothing may open by itself. */
    fun leave() {
        inFront = false
    }

    fun forget() = history.clear()

    /** Session with its last known contents: reading them again crosses the process every time. */
    private inner class Tracked(framework: MediaController, val onChange: () -> Unit, val load: (Tracked, Uri) -> Unit) :
        MediaControllerCompat.Callback() {
        val controller = MediaControllerCompat(context, MediaSessionCompat.Token.fromToken(framework.sessionToken))
        val app = label(framework.packageName)
        var playback: PlaybackStateCompat? = controller.playbackState
        var metadata: MediaMetadataCompat? = controller.metadata
        var art: Bitmap? = null

        /** The last button seen in each place, for when the app withdraws it between two tracks. */
        val buttons = mutableMapOf<PlayerSlot, PlayerAction>()

        init {
            controller.registerCallback(this, Handler(Looper.getMainLooper()))
            readArt()
        }

        val playing get() = playback?.state in PLAYING
        val shown get() = !title.isNullOrBlank() && playback?.state.let { it != null && it != PlaybackStateCompat.STATE_NONE }
        val title get() = metadata?.title
        private val MediaMetadataCompat.title
            get() = getString(MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE) ?: getString(MediaMetadataCompat.METADATA_KEY_TITLE)

        private fun readArt() {
            val data = metadata
            art = ARTWORK.firstNotNullOfOrNull { data?.getBitmap(it) }
            if (art == null) ARTWORK_URIS.firstNotNullOfOrNull { data?.getString(it) }?.let { load(this, it.toUri()) }
        }

        /** Last time it was seen starting, or zero if it was already playing. */
        var startedAt = 0L

        override fun onPlaybackStateChanged(state: PlaybackStateCompat?) {
            val before = playing
            playback = state
            if (playing && !before) startedAt = SystemClock.elapsedRealtime()
            onChange()
        }

        override fun onMetadataChanged(changed: MediaMetadataCompat?) {
            // Between two tracks some apps publish nothing for a moment.
            if (changed?.title.isNullOrBlank() && !title.isNullOrBlank()) return
            metadata = changed
            readArt()
            onChange()
        }

        override fun onSessionReady() = onChange()
        override fun onShuffleModeChanged(shuffleMode: Int) = onChange()
        override fun onRepeatModeChanged(repeatMode: Int) = onChange()
        fun release() = controller.unregisterCallback(this)
    }

    private fun sessions(): Flow<Players> = callbackFlow {
        val tracked = LinkedHashMap<MediaSession.Token, Tracked>()
        var current: MediaSession.Token? = null
        // The system puts the last used first: here nobody changes place while the user scrolls.
        val order = mutableListOf<String>()
        history.load()
        // The ones already heard may be hidden at the moment.
        val candidates = withContext(Dispatchers.IO) {
            starter.candidates() + history.tracks.map { it.packageName }.filter(starter::installed)
        }.toMutableSet()
        val hidden = mutableSetOf<String>()
        fun hasTrack(name: String) = tracked.values.any { it.controller.packageName == name && it.shown }
        fun canRest(name: String) = name in candidates && when (history.resumption(name)) {
            in RESUMABLE -> true
            Resumption.Unknown -> name in hidden || name in probing || hasTrack(name)
            else -> name in probing || hasTrack(name)
        }
        lateinit var probe: (String) -> Unit

        fun publish() {
            // Whoever started playing last, then the one shown until now, then the most recent according to the system.
            val controls = access.players.value
            val open = tracked.entries.filter { (_, session) ->
                val name = session.controller.packageName
                // Without controls in the shade a paused app is closed, even if its session is still there.
                session.shown && (session.playing || controls == null || name in controls)
            }
            val chosen = open.filter { it.value.playing }.maxByOrNull { it.value.startedAt } ?: open.firstOrNull { it.key == current } ?: open.firstOrNull()
            current = chosen?.key
            val byApp = open.map { it.value }.groupBy { it.controller.packageName }
                .mapValues { (_, sessions) -> sessions.firstOrNull { it === chosen?.value } ?: sessions.firstOrNull { it.playing } ?: sessions.first() }
            val described = byApp.mapValues { (_, session) -> describe(session) }
            described.values.filter { it.packageName in candidates }.forEach { media ->
                history.record(media.packageName, media.title, media.artist, media.art, first = media.playing && media.packageName == chosen?.value?.controller?.packageName)
            }
            // Only what was heard on this device and can start again.
            val closed = history.tracks.map { it.packageName } - byApp.keys
            closed.filter { it in candidates && history.resumption(it) in UNCERTAIN && !hasTrack(it) && it !in probed }.forEach { name ->
                // It cannot be asked until the user opens it again.
                if (starter.hidden(name)) hidden += name else {
                    hidden -= name
                    probed += name
                    probe(name)
                }
            }
            val resting = closed.filter(::canRest)
            val shown = byApp.keys + resting.take((MAX_APPS - byApp.size).coerceAtLeast(0))
            order.retainAll(shown)
            order += shown - order.toSet()
            val apps = order.map { name -> described[name] ?: rest(name) }
            val playing = apps.firstOrNull { it.packageName == chosen?.value?.controller?.packageName }
            trySend(Players(playing, apps, playing?.packageName ?: history.tracks.firstOrNull()?.packageName))
        }

        suspend fun ask(name: String) {
            val answer = starter.ask(name)
            // Once seen starting again, an app does not lose this quality because it is open now.
            if (answer != Resumption.Unknown) history.mark(name, answer)
        }

        probe = { name ->
            probing += name
            launch {
                try {
                    ask(name)
                } finally {
                    probing -= name
                }
                publish()
            }
        }

        fun load(target: Tracked, uri: Uri) {
            if (uri.scheme != "content") return
            launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                            decoder.setTargetSampleSize((maxOf(info.size.width, info.size.height) / MAX_ART).coerceAtLeast(1))
                        }
                    }.getOrNull()
                } ?: return@launch
                if (ARTWORK_URIS.any { target.metadata?.getString(it) == uri.toString() }) {
                    target.art = loaded
                    publish()
                }
            }
        }

        fun update(controllers: List<MediaController>) {
            val previous = LinkedHashMap(tracked)
            tracked.clear()
            for (controller in controllers) {
                val name = controller.packageName
                // An app that was hidden until it was opened.
                if (controller.sessionToken !in previous && name !in candidates && !starter.hidden(name) && starter.installed(name)) candidates += name
                if (controller.sessionToken !in previous && name in candidates && name !in probing && asked[name] != controller.sessionToken) {
                    asked[name] = controller.sessionToken
                    if (history.resumption(name) !in PROVEN) launch { ask(name); publish() }
                }
                tracked[controller.sessionToken] = previous.remove(controller.sessionToken) ?: Tracked(controller, ::publish, ::load)
            }
            previous.values.forEach { it.release() }
            publish()
        }

        launch { access.players.collect { publish() } }

        val listener = MediaSessionManager.OnActiveSessionsChangedListener { update(it.orEmpty()) }
        try {
            manager.addOnActiveSessionsChangedListener(listener, access.listener, Handler(Looper.getMainLooper()))
            update(manager.getActiveSessions(access.listener))
        } catch (_: SecurityException) {
            // The permission was withdrawn meanwhile.
            trySend(Players())
        }
        awaitClose {
            manager.removeOnActiveSessionsChangedListener(listener)
            tracked.values.forEach { it.release() }
        }
    }.conflate()

    private fun label(packageName: String) = context.packageManager
        .runCatching { getApplicationInfo(packageName, 0).loadLabel(this).toString() }.getOrDefault(packageName)

    /** App without a session, with the last track that was heard from it. */
    private fun rest(packageName: String): NowPlaying {
        val app = label(packageName)
        val last = history.tracks.firstOrNull { it.packageName == packageName }
        val remote = object : PlayerRemote {
            override fun toggle(playing: Boolean) = resume(packageName)
            override fun open(context: Context) = starter.open(packageName)
        }
        return NowPlaying.idle(
            PlayerSource.Resting, packageName, app,
            title = last?.title ?: app,
            artist = last?.artist.orEmpty(),
            art = history.cover(packageName),
            remote = remote,
        )
    }

    private fun describe(session: Tracked): NowPlaying {
        val controller = session.controller
        val playback = session.playback
        val metadata = session.metadata
        val offered = playback?.actions ?: 0L
        fun offers(action: Long) = offered and action != 0L
        fun skip(track: Long, time: Long) = if (offers(track)) Skip.Track else if (offers(time)) Skip.Time else null

        val custom = playback?.customActions.orEmpty().mapNotNull { action ->
            icon(controller.packageName, action.icon)?.let { icon ->
                PlayerSlot.of(action.action, action.name?.toString().orEmpty(), icon.name) to
                    PlayerAction(action.action, action.name?.toString().orEmpty(), icon.image) {
                        controller.transportControls.sendCustomAction(action, action.extras)
                    }
            }
        }.groupBy({ it.first }, { it.second }).mapValues { (slot, actions) ->
            actions.firstOrNull { it.id == session.buttons[slot]?.id } ?: actions.first()
        }
        session.buttons.keys.minus(custom.keys).forEach { slot -> session.buttons[slot] = session.buttons.getValue(slot).disabled() }
        session.buttons += custom
        val duration = metadata?.getLong(MediaMetadataCompat.METADATA_KEY_DURATION)?.coerceAtLeast(0) ?: 0
        return NowPlaying(
            packageName = controller.packageName,
            app = session.app,
            title = session.title.orEmpty(),
            artist = metadata?.run {
                getString(MediaMetadataCompat.METADATA_KEY_ARTIST)
                    ?: getString(MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE)
                    ?: getString(MediaMetadataCompat.METADATA_KEY_ALBUM)
            }.orEmpty().ifBlank { session.app },
            art = session.art,
            playing = session.playing,
            position = playback?.position ?: 0,
            updatedAt = playback?.lastPositionUpdateTime?.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(),
            // While buffering the position stands still.
            speed = if (playback?.state == PlaybackStateCompat.STATE_PLAYING) playback.playbackSpeed.takeIf { it > 0f } ?: 1f else 0f,
            duration = duration,
            canSeek = duration > 0 && offers(PlaybackStateCompat.ACTION_SEEK_TO),
            previous = skip(PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS, PlaybackStateCompat.ACTION_REWIND),
            next = skip(PlaybackStateCompat.ACTION_SKIP_TO_NEXT, PlaybackStateCompat.ACTION_FAST_FORWARD),
            shuffle = controller.shuffleMode
                .takeIf { offers(PlaybackStateCompat.ACTION_SET_SHUFFLE_MODE) && it != PlaybackStateCompat.SHUFFLE_MODE_INVALID && PlayerSlot.Shuffle !in session.buttons }
                ?.let { it != PlaybackStateCompat.SHUFFLE_MODE_NONE },
            repeat = when (controller.repeatMode.takeIf { offers(PlaybackStateCompat.ACTION_SET_REPEAT_MODE) && PlayerSlot.Repeat !in session.buttons }) {
                PlaybackStateCompat.REPEAT_MODE_NONE -> RepeatMode.Off
                PlaybackStateCompat.REPEAT_MODE_ONE -> RepeatMode.One
                PlaybackStateCompat.REPEAT_MODE_ALL, PlaybackStateCompat.REPEAT_MODE_GROUP -> RepeatMode.All
                else -> null
            },
            actions = session.buttons.toMap(),
            remote = SessionRemote(controller),
        )
    }

    /** The name of the resource tells what a button does, whatever the language of the app is. */
    private class ActionIcon(val name: String, val image: ImageBitmap)

    private fun icon(packageName: String, resource: Int): ActionIcon? = icons.getOrPut("$packageName/$resource") {
        runCatching {
            val resources = context.packageManager.getResourcesForApplication(packageName)
            ResourcesCompat.getDrawable(resources, resource, null)
                ?.let { ActionIcon(resources.getResourceEntryName(resource), it.toBitmap(ICON_SIZE, ICON_SIZE).asImageBitmap()) }
        }.getOrNull()
    }

    private companion object {
        const val MAX_ART = 640
        const val MAX_APPS = 5
        val PROVEN = setOf(Resumption.Yes, Resumption.Loads)
        val RESUMABLE = PROVEN + Resumption.Refused
        val UNCERTAIN = setOf(Resumption.Unknown, Resumption.No)
        const val ICON_SIZE = 96
        val PLAYING = setOf(
            PlaybackStateCompat.STATE_PLAYING,
            PlaybackStateCompat.STATE_BUFFERING,
            PlaybackStateCompat.STATE_FAST_FORWARDING,
            PlaybackStateCompat.STATE_REWINDING,
            PlaybackStateCompat.STATE_SKIPPING_TO_NEXT,
            PlaybackStateCompat.STATE_SKIPPING_TO_PREVIOUS,
            PlaybackStateCompat.STATE_SKIPPING_TO_QUEUE_ITEM,
        )
        val ARTWORK = listOf(
            MediaMetadataCompat.METADATA_KEY_ALBUM_ART,
            MediaMetadataCompat.METADATA_KEY_ART,
            MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON,
        )
        val ARTWORK_URIS = listOf(
            MediaMetadataCompat.METADATA_KEY_ALBUM_ART_URI,
            MediaMetadataCompat.METADATA_KEY_ART_URI,
            MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON_URI,
        )
    }
}
