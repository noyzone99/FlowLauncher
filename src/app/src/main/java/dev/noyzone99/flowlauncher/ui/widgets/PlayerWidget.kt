package dev.noyzone99.flowlauncher.ui.widgets

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButtonShapes
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.data.AppInfo
import dev.noyzone99.flowlauncher.domain.widget.ArtworkShape
import dev.noyzone99.flowlauncher.domain.widget.PlayerBackdrop
import dev.noyzone99.flowlauncher.domain.widget.PlayerControls
import dev.noyzone99.flowlauncher.domain.widget.PlayerSlot
import dev.noyzone99.flowlauncher.domain.widget.PlayerStyle
import dev.noyzone99.flowlauncher.domain.widget.TimeLeft
import dev.noyzone99.flowlauncher.platform.NowPlaying
import dev.noyzone99.flowlauncher.platform.PlayerRemote
import dev.noyzone99.flowlauncher.platform.PlayerSource
import dev.noyzone99.flowlauncher.platform.Players
import dev.noyzone99.flowlauncher.platform.RepeatMode
import dev.noyzone99.flowlauncher.platform.Skip
import dev.noyzone99.flowlauncher.platform.SystemIntents
import dev.noyzone99.flowlauncher.ui.common.AppIcon
import dev.noyzone99.flowlauncher.ui.common.IconShape
import dev.noyzone99.flowlauncher.ui.common.LocalCatalog
import dev.noyzone99.flowlauncher.ui.common.LocalServices
import dev.noyzone99.flowlauncher.ui.common.PageDots
import dev.noyzone99.flowlauncher.ui.theme.LocalWallpaperPalette
import dev.noyzone99.flowlauncher.ui.theme.rememberArtworkScheme
import kotlinx.coroutines.delay

/** Colors of the card, whatever its backdrop is. */
@Immutable
private data class PlayerColors(val card: Color, val content: Color, val muted: Color, val button: Color, val onButton: Color) {
    val off get() = content.copy(alpha = 0.38f)
}

/**
 * Controls whatever the device is playing, with a single card or one for each app. With nothing
 * playing it offers the players that can start again, like the system.
 */
@Composable
fun PlayerWidget(style: PlayerStyle, interactive: Boolean, modifier: Modifier = Modifier) {
    val monitor = LocalServices.current.nowPlaying
    val players = monitor.players.collectAsStateWithLifecycle().value ?: return
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { monitor.leave() }
    val current = players.current
    when {
        !style.separate && current != null -> PlayerCard(current, style, interactive, modifier)
        players.apps.isEmpty() -> PlayerCard(emptyPlayer(), style, interactive = false, modifier)
        players.apps.size == 1 -> PlayerCard(players.apps.single(), style, interactive, modifier)
        else -> PlayerPager(players, style, interactive, modifier)
    }
}

/** The player with an example track, whatever the device is playing and even without the access it needs. */
@Composable
fun PlayerSample(style: PlayerStyle, modifier: Modifier = Modifier) {
    val title = stringResource(R.string.player_sample_title)
    val artist = stringResource(R.string.player_sample_artist)
    val media = remember(title, artist) {
        NowPlaying(
            packageName = "", app = "", title = title, artist = artist, art = null,
            playing = true, position = 84_000, updatedAt = 0, speed = 0f, duration = 215_000, canSeek = true,
            previous = Skip.Track, next = Skip.Track, shuffle = false, repeat = RepeatMode.Off,
            actions = emptyMap(), remote = PlayerRemote.None,
        )
    }
    PlayerCard(media, style, interactive = false, modifier, sample = true)
}

/** Same shape as the others, without anything to press. */
@Composable
private fun emptyPlayer(): NowPlaying {
    val title = stringResource(R.string.player_idle)
    val text = stringResource(R.string.player_idle_text)
    return remember(title, text) { NowPlaying.idle(PlayerSource.None, "", "", title, text, null, PlayerRemote.None) }
}

/**
 * Cards that scroll sideways, like the ones of the system. Whoever starts playing comes into view, and
 * comes back a few seconds after the last touch.
 */
@Composable
private fun PlayerPager(players: Players, style: PlayerStyle, interactive: Boolean, modifier: Modifier) {
    val apps = players.apps
    val playing = players.current?.takeIf { it.playing }?.packageName
    val pager = rememberPagerState(apps.indexOfFirst { it.packageName == players.latest }.coerceAtLeast(0)) { apps.size }
    LaunchedEffect(playing) {
        val page = apps.indexOfFirst { it.packageName == playing }
        if (page >= 0) pager.animateScrollToPage(page)
    }
    val starting by LocalServices.current.nowPlaying.starting.collectAsStateWithLifecycle()
    var touching by remember { mutableStateOf(false) }
    val target = apps.indexOfFirst { it.packageName == playing }
    LaunchedEffect(target, pager.settledPage, touching, starting) {
        if (target < 0 || target == pager.settledPage || touching || starting != null) return@LaunchedEffect
        delay(RETURN_MILLIS)
        pager.animateScrollToPage(target)
    }
    val touches = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            touching = true
            try {
                do { val event = awaitPointerEvent(PointerEventPass.Final) } while (event.changes.any { it.pressed })
            } finally {
                touching = false
            }
        }
    }
    Column(modifier.fillMaxSize().then(touches), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).clip(widgetShape()),
            pageSpacing = 8.dp,
            key = { apps[it].packageName },
            userScrollEnabled = interactive,
        ) { page -> PlayerCard(apps[page], style, interactive) }
        PageDots(apps.size, { pager.currentPage + pager.currentPageOffsetFraction }, LocalWallpaperPalette.current.content, Modifier.align(Alignment.CenterHorizontally))
    }
}

/** What is shown depends on the size of the card. A badge on the cover tells which app it belongs to. */
@Composable
private fun PlayerCard(media: NowPlaying, style: PlayerStyle, interactive: Boolean, modifier: Modifier = Modifier, sample: Boolean = false) {
    val services = LocalServices.current
    val context = LocalContext.current
    val granted by services.notifications.granted.collectAsStateWithLifecycle()
    val catalog = LocalCatalog.current
    val app = remember(catalog, media.packageName) { catalog.apps.firstOrNull { it.key.packageName == media.packageName } }
    val art = media.art
    val overArt = style.backdrop == PlayerBackdrop.Artwork && art != null
    val darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val extracted by rememberArtworkScheme(art, dark = darkTheme || overArt)
    val colors = playerColors(style.backdrop, extracted, overArt)
    val card by animateColorAsState(colors.card, MaterialTheme.motionScheme.slowEffectsSpec(), label = "card")

    Box(modifier.fillMaxSize().clip(widgetShape()).background(card)) {
        if (overArt) ArtBackdrop(art, card)
        val open = if (interactive) {
            Modifier.clickable(onClickLabel = stringResource(R.string.open_app_named, media.app)) { media.remote.open(context) }
        } else {
            Modifier
        }
        BoxWithConstraints(Modifier.fillMaxSize().then(open)) {
            when {
                !granted && !sample -> PlayerMessage(colors, maxWidth, maxHeight, stringResource(R.string.player_access), stringResource(R.string.allow)) {
                    SystemIntents.start(context, services.notifications.settings)
                }
                maxHeight < 112.dp -> MiniPlayer(media, app, style, colors, maxWidth)
                maxHeight >= 300.dp || maxWidth < 220.dp && maxHeight >= 220.dp -> TallPlayer(media, app, style, colors, maxWidth)
                else -> CardPlayer(media, app, style, colors, maxWidth, dense = maxHeight < 200.dp)
            }
        }
    }
}

@Composable
private fun playerColors(backdrop: PlayerBackdrop, artwork: ColorScheme?, overArt: Boolean): PlayerColors {
    val theme = MaterialTheme.colorScheme
    val palette = LocalWallpaperPalette.current
    return when (backdrop) {
        PlayerBackdrop.Clear -> {
            val onAccent = if (palette.accent.luminance() > 0.4f) Color(0xFF1B1C1E) else Color.White
            PlayerColors(Color.Transparent, palette.content, palette.content.copy(alpha = 0.78f), palette.accent, onAccent)
        }
        PlayerBackdrop.Theme -> PlayerColors(theme.surfaceContainerHigh, theme.onSurface, theme.onSurfaceVariant, theme.primary, theme.onPrimary)
        else -> {
            val scheme = artwork ?: theme
            if (overArt) {
                PlayerColors(scheme.surfaceContainerLowest, Color.White, Color.White.copy(alpha = 0.8f), scheme.primary, scheme.onPrimary)
            } else {
                PlayerColors(
                    scheme.primaryContainer,
                    scheme.onPrimaryContainer,
                    scheme.onPrimaryContainer.copy(alpha = 0.78f),
                    // On a container of the same hue the inverted pair stands out more than the primary.
                    scheme.onPrimaryContainer,
                    scheme.primaryContainer,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.ArtBackdrop(art: Bitmap, scrim: Color) {
    Crossfade(art, Modifier.matchParentSize(), label = "backdrop") { bitmap ->
        Image(remember(bitmap) { BitmapPainter(bitmap.asImageBitmap()) }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    // Dark enough for white texts, even on a white cover.
    val shade = scrim.copy(alpha = 0.55f).compositeOver(Color.Black)
    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(shade.copy(alpha = 0.55f), shade.copy(alpha = 0.82f)))))
}

/** One line: cover, title and the essential controls, with the progress along the lower edge. */
@Composable
private fun MiniPlayer(media: NowPlaying, app: AppInfo?, style: PlayerStyle, colors: PlayerColors, width: Dp) {
    val position by rememberPosition(media)
    val texts = width >= 230.dp
    Row(
        Modifier.fillMaxSize()
            .drawWithContent {
                drawContent()
                if (media.duration > 0) {
                    val stroke = 3.dp.toPx()
                    drawRect(colors.muted.copy(alpha = 0.3f), Offset(0f, size.height - stroke), Size(size.width, stroke))
                    drawRect(colors.button, Offset(0f, size.height - stroke), Size(size.width * position / media.duration, stroke))
                }
            }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Artwork(media, app, style.shape, colors, Modifier.fillMaxHeight().widthIn(max = 64.dp).aspectRatio(1f, matchHeightConstraintsFirst = true))
        if (texts) Titles(media, colors, Modifier.weight(1f))
        // The extras would leave no room to the title.
        Controls(media, colors, PlayerControls.fit((if (texts) width / 2 else width - 84.dp).value, 48f, 44f, extras = false), 48.dp, 44.dp)
    }
}

/** Cover beside the title, then progress and controls. */
@Composable
private fun CardPlayer(media: NowPlaying, app: AppInfo?, style: PlayerStyle, colors: PlayerColors, width: Dp, dense: Boolean) {
    val wide = width >= 220.dp
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = if (dense) 10.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(if (dense) 1.dp else 6.dp)) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Artwork(media, app, style.shape, colors, Modifier.fillMaxHeight().widthIn(max = width * 0.4f).aspectRatio(1f, matchHeightConstraintsFirst = true))
            Titles(media, colors, Modifier.weight(1f))
        }
        if (wide) Progress(media, style, colors, if (dense) 26.dp else 32.dp)
        PlayerButtons(media, style, colors, width - 28.dp, if (wide && !dense) 56.dp else 48.dp, if (wide) 48.dp else 44.dp)
    }
}

/** The cover takes all the room left by the controls. */
@Composable
private fun TallPlayer(media: NowPlaying, app: AppInfo?, style: PlayerStyle, colors: PlayerColors, width: Dp) {
    val wide = width >= 220.dp
    Column(
        Modifier.fillMaxSize().padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Artwork(media, app, style.shape, colors, Modifier.aspectRatio(1f))
        }
        Titles(media, colors, Modifier.fillMaxWidth(), centered = true)
        if (wide) Progress(media, style, colors, 32.dp)
        PlayerButtons(media, style, colors, width - 28.dp, if (wide) 56.dp else 48.dp, if (wide) 48.dp else 44.dp)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArtworkShape.shape(): Shape = when (this) {
    ArtworkShape.Rounded -> RoundedCornerShape(16.dp)
    ArtworkShape.Circle -> MaterialShapes.Circle.toShape()
    ArtworkShape.Cookie -> MaterialShapes.Cookie9Sided.toShape()
    ArtworkShape.Clover -> MaterialShapes.Clover4Leaf.toShape()
}

@Composable
private fun Artwork(media: NowPlaying, app: AppInfo?, shape: ArtworkShape, colors: PlayerColors, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val badge = (maxWidth * 0.34f).coerceIn(18.dp, 34.dp)
        // Without a cover the icon of the app takes its place.
        val alone = app.takeIf { media.source == PlayerSource.Resting && media.art == null }
        Crossfade(media.art, Modifier.fillMaxSize().clip(shape.shape()), label = "artwork") { art ->
            if (alone != null) {
                Box(Modifier.fillMaxSize().background(colors.content.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                    AppIcon(alone, this@BoxWithConstraints.maxWidth * 0.62f)
                }
            } else if (media.source == PlayerSource.None) {
                Box(Modifier.fillMaxSize().background(colors.content.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MusicNote, null, Modifier.fillMaxSize(0.5f), tint = colors.muted)
                }
            } else if (art == null) {
                Box(Modifier.fillMaxSize().background(colors.button), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.MusicNote, null, Modifier.fillMaxSize(0.5f), tint = colors.onButton)
                }
            } else {
                Image(remember(art) { BitmapPainter(art.asImageBitmap()) }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        if (app != null && alone == null) {
            Box(
                Modifier.align(Alignment.BottomEnd).offset(5.dp, 5.dp).background(colors.card, IconShape).padding(2.dp),
            ) { AppIcon(app, badge) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Titles(media: NowPlaying, colors: PlayerColors, modifier: Modifier, centered: Boolean = false) {
    BoxWithConstraints(modifier) {
        // With large fonts a small widget keeps only the title.
        val both = maxHeight >= with(LocalDensity.current) { 24.sp.toDp() + 20.sp.toDp() }
        AnimatedContent(media.title to media.artist, label = "track") { (title, artist) ->
            Column(Modifier.fillMaxWidth(), horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
                val shape = if (centered) Modifier else Modifier.fillMaxWidth().fadingEnd()
                Text(title, shape.basicMarquee(iterations = 1), style = MaterialTheme.typography.titleMediumEmphasized, color = colors.content, maxLines = 1)
                if (both) Text(artist, style = MaterialTheme.typography.bodyMedium, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A long title fades out instead of being cut. */
private fun Modifier.fadingEnd() = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val edge = 12.dp.toPx()
    drawRect(
        Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - edge, endX = size.width),
        topLeft = Offset(size.width - edge, 0f), size = Size(edge, size.height), blendMode = BlendMode.DstIn,
    )
}

/** The wave of the system media controls, which lies flat while paused. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Progress(media: NowPlaying, style: PlayerStyle, colors: PlayerColors, height: Dp) {
    // The place of the bar stays, so that nothing moves between a track and the next one.
    if (media.duration <= 0) {
        Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(colors.muted.copy(alpha = 0.3f), RoundedCornerShape(2.dp)))
        }
    }
    if (media.duration <= 0) return
    val position by rememberPosition(media)
    var dragged by remember { mutableStateOf<Float?>(null) }
    // Until the app confirms, the thumb stays where it was dropped.
    LaunchedEffect(media.updatedAt, media.position, media.title) { dragged = null }
    val fraction = dragged ?: (position.toFloat() / media.duration)
    val shown = (fraction * media.duration).toLong()
    val name = stringResource(R.string.player_position)
    val spoken = "${TimeLeft.digits(shown)} / ${TimeLeft.digits(media.duration)}"
    val amplitude by animateFloatAsState(if (media.playing && dragged == null) 1f else 0f, label = "wave")
    val track = colors.muted.copy(alpha = 0.3f)

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (style.showTimes) Time(TimeLeft.digits(shown), TimeLeft.digits(media.duration), colors)
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            if (media.canSeek) {
                val slider = remember { SliderState(fraction) }
                SideEffect { slider.value = fraction }
                Slider(
                    state = slider,
                    onValueChange = { dragged = it },
                    onValueChangeFinished = { dragged?.let { media.remote.seek((it * media.duration).toLong()) } },
                    modifier = Modifier.weight(1f).height(height).semantics { contentDescription = name; stateDescription = spoken },
                    thumb = { Box(Modifier.size(4.dp, 20.dp).background(colors.button, RoundedCornerShape(2.dp))) },
                    track = { Wave(it.value, amplitude, colors.button, track) },
                )
            } else {
                Box(Modifier.weight(1f).height(height), contentAlignment = Alignment.Center) { Wave(fraction, amplitude, colors.button, track) }
            }
        }
        if (style.showTimes) Time(TimeLeft.digits(media.duration), TimeLeft.digits(media.duration), colors)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Wave(progress: Float, amplitude: Float, color: Color, track: Color) {
    LinearWavyProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth(),
        color = color,
        trackColor = track,
        amplitude = { amplitude },
        // A flat wave would keep drawing the same frame.
        waveSpeed = if (amplitude > 0f) WavyProgressIndicatorDefaults.LinearDeterminateWavelength else 0.dp,
        gapSize = 6.dp,
    )
}

/** [widest] keeps the bar still while the digits change. */
@Composable
private fun Time(text: String, widest: String, colors: PlayerColors) {
    val style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", textAlign = TextAlign.Center)
    Box(contentAlignment = Alignment.Center) {
        Text(widest, Modifier.clearAndSetSemantics { }, style = style, color = Color.Transparent, maxLines = 1)
        Text(text, style = style, color = colors.muted, maxLines = 1)
    }
}

/** Every button has its own place, which does not depend on what the app offers for the current track. */
@Composable
private fun PlayerButtons(media: NowPlaying, style: PlayerStyle, colors: PlayerColors, width: Dp, play: Dp, button: Dp) {
    val fit = PlayerControls.fit(width.value, play.value, button.value, style.showExtras)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        fit.before.forEach { SlotButton(media, it, colors, button) }
        Controls(media, colors, fit, play, button)
        fit.after.forEach { SlotButton(media, it, colors, button) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Controls(media: NowPlaying, colors: PlayerColors, fit: PlayerControls, play: Dp, button: Dp) {
    val starting by LocalServices.current.nowPlaying.starting.collectAsStateWithLifecycle()
    if (fit.previous) {
        val track = steady(media, media.previous) != Skip.Time
        PlayerButton(
            rememberVectorPainter(if (track) Icons.Rounded.SkipPrevious else Icons.Rounded.FastRewind),
            stringResource(if (track) R.string.player_previous else R.string.player_rewind),
            media, media.previous != null, colors, button, iconSize = 30.dp,
        ) { media.previous?.let(media.remote::previous) }
    }
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        // Round while paused, square while playing: the shape follows the state like in the system controls.
        if (starting == media.packageName && media.source == PlayerSource.Resting) {
            ContainedLoadingIndicator(Modifier.size(play), containerColor = colors.button, indicatorColor = colors.onButton)
        } else {
            FilledIconToggleButton(
                enabled = media.source != PlayerSource.None,
                checked = media.playing,
                onCheckedChange = { media.remote.toggle(media.playing) },
                shapes = IconToggleButtonShapes(
                    shape = RoundedCornerShape(50),
                    pressedShape = RoundedCornerShape(12.dp),
                    checkedShape = RoundedCornerShape(16.dp),
                ),
                modifier = Modifier.size(play),
                colors = IconButtonDefaults.filledIconToggleButtonColors(
                    containerColor = colors.button,
                    contentColor = colors.onButton,
                    checkedContainerColor = colors.button,
                    checkedContentColor = colors.onButton,
                    disabledContainerColor = colors.content.copy(alpha = 0.10f),
                    disabledContentColor = colors.off,
                ),
            ) {
                Icon(
                    if (media.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    stringResource(if (media.playing) R.string.player_pause else R.string.player_play),
                    Modifier.size(30.dp),
                )
            }
        }
    }
    if (fit.next) {
        val track = steady(media, media.next) != Skip.Time
        PlayerButton(
            rememberVectorPainter(if (track) Icons.Rounded.SkipNext else Icons.Rounded.FastForward),
            stringResource(if (track) R.string.player_next else R.string.player_forward),
            media, media.next != null, colors, button, iconSize = 30.dp,
        ) { media.next?.let(media.remote::next) }
    }
}

/** Last value that the app has given, for when it withdraws it. */
@Composable
private fun <T : Any> steady(media: NowPlaying, value: T?): T? {
    val last = remember(media.packageName) { arrayOfNulls<Any>(1) }
    if (value != null) last[0] = value
    @Suppress("UNCHECKED_CAST")
    return last[0] as T?
}

/** The button of the app if it has one of that kind, otherwise the standard one. */
@Composable
private fun SlotButton(media: NowPlaying, slot: PlayerSlot, colors: PlayerColors, size: Dp) {
    val action = media.actions[slot]
    val repeat = media.repeat
    val label = when (slot) {
        PlayerSlot.Shuffle -> stringResource(R.string.player_shuffle)
        PlayerSlot.Favorite -> stringResource(R.string.player_favorite)
        PlayerSlot.Other -> stringResource(R.string.player_other)
        PlayerSlot.Repeat -> stringResource(if (repeat == RepeatMode.One) R.string.player_repeat_one else R.string.player_repeat)
    }
    val standard = when (slot) {
        PlayerSlot.Shuffle -> Icons.Rounded.Shuffle
        PlayerSlot.Favorite -> Icons.Rounded.FavoriteBorder
        PlayerSlot.Repeat -> if (repeat == RepeatMode.One) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
        PlayerSlot.Other -> Icons.Rounded.MoreHoriz
    }
    when {
        action != null -> PlayerButton(remember(action.icon) { BitmapPainter(action.icon) }, action.label, media, action.available, colors, size, onClick = action.run)
        else -> {
            val active = when (slot) {
                PlayerSlot.Shuffle -> media.shuffle
                PlayerSlot.Repeat -> repeat?.let { it != RepeatMode.Off }
                else -> null
            }
            PlayerButton(rememberVectorPainter(standard), label, media, active != null, colors, size, active) {
                when (slot) {
                    PlayerSlot.Shuffle -> media.shuffle?.let { media.remote.shuffle(!it) }
                    PlayerSlot.Repeat -> repeat?.let { media.remote.repeat(RepeatMode.entries[(it.ordinal + 1) % RepeatMode.entries.size]) }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun PlayerButton(
    icon: Painter,
    label: String,
    media: NowPlaying,
    available: Boolean,
    colors: PlayerColors,
    size: Dp,
    active: Boolean? = null,
    iconSize: Dp = 24.dp,
    onClick: () -> Unit,
) {
    // Many apps withdraw their buttons for an instant at every change of track: only a lasting change is shown.
    var enabled by remember(media.packageName, media.source) { mutableStateOf(available) }
    LaunchedEffect(available, media.packageName, media.source) {
        if (!available) delay(SETTLING_MILLIS)
        enabled = available
    }
    val state = active?.let { stringResource(if (it) R.string.player_on else R.string.player_off) }
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        IconButton(
            onClick,
            Modifier.size(size).semantics { if (state != null) stateDescription = state },
            enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (active == true) colors.content.copy(alpha = 0.16f) else Color.Transparent,
                contentColor = if (active == false) colors.muted else colors.content,
                disabledContentColor = colors.off,
            ),
        ) { Icon(icon, label, Modifier.size(iconSize)) }
    }
}

private const val SETTLING_MILLIS = 900L
private const val RETURN_MILLIS = 6_000L

/** Nothing to control yet: it says why, with the only useful action. */
@Composable
private fun PlayerMessage(colors: PlayerColors, width: Dp, height: Dp, text: String, action: String, onClick: () -> Unit) {
    val button: @Composable () -> Unit = {
        Button(onClick, colors = ButtonDefaults.buttonColors(colors.button, colors.onButton)) { Text(action, maxLines = 1) }
    }
    val label: @Composable (Modifier, TextAlign) -> Unit = { modifier, align ->
        Text(
            text, modifier,
            style = MaterialTheme.typography.titleSmall, color = colors.content, textAlign = align,
            maxLines = if (height < 112.dp) 2 else 4, overflow = TextOverflow.Ellipsis,
        )
    }
    if (height < 112.dp) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        ) {
            if (width >= 230.dp) {
                Icon(Icons.Rounded.MusicNote, null, Modifier.size(28.dp), tint = colors.content)
                label(Modifier.weight(1f), TextAlign.Start)
            }
            button()
        }
    } else {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            if (height >= 190.dp) Icon(Icons.Rounded.MusicNote, null, Modifier.size(32.dp), tint = colors.content)
            // On a small widget with large fonts the text gives way to the button.
            label(Modifier.weight(1f, fill = false), TextAlign.Center)
            button()
        }
    }
}

/** The app publishes the position only when something changes: in between it is computed. */
@Composable
private fun rememberPosition(media: NowPlaying): State<Long> {
    val position = remember(media) { mutableLongStateOf(media.positionAt(SystemClock.elapsedRealtime())) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(media, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                position.longValue = media.positionAt(SystemClock.elapsedRealtime())
                delay(500)
            } while (media.playing)
        }
    }
    return position
}
