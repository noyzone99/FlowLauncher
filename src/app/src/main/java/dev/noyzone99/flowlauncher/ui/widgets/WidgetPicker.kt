package dev.noyzone99.flowlauncher.ui.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.data.normalizedForSearch
import dev.noyzone99.flowlauncher.domain.widget.BuiltInWidget
import dev.noyzone99.flowlauncher.domain.widget.ClockStyle
import dev.noyzone99.flowlauncher.domain.widget.PlayerStyle
import dev.noyzone99.flowlauncher.platform.WidgetHost
import dev.noyzone99.flowlauncher.platform.WidgetProvider
import dev.noyzone99.flowlauncher.ui.common.SearchField
import dev.noyzone99.flowlauncher.ui.theme.LocalWallpaperPalette
import dev.noyzone99.flowlauncher.ui.theme.WallpaperPalette
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Catalog of the widgets available on the device, starting with the ones of the launcher. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WidgetPicker(
    host: WidgetHost,
    cells: WidgetCells,
    builtIn: List<BuiltInWidget>,
    clock: ClockStyle,
    player: PlayerStyle,
    onDismiss: () -> Unit,
    onBuiltIn: (BuiltInWidget) -> Unit,
    onPick: (WidgetProvider) -> Unit,
) {
    val sheet = rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val providers by produceState<List<WidgetProvider>?>(null) { value = withContext(Dispatchers.IO) { host.providers() } }
    val search = rememberTextFieldState()
    val query = search.text.toString()
    val shown = remember(providers, query) {
        val text = query.normalizedForSearch().trim()
        providers.orEmpty().filter { text in it.appLabel.normalizedForSearch() || text in it.label.normalizedForSearch() }
    }

    val names = builtIn.associateWith { stringResource(it.label) }
    val ours = builtIn.filter { query.normalizedForSearch().trim() in names.getValue(it).normalizedForSearch() }

    fun finish(action: () -> Unit) {
        scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss(); action() }
    }

    ModalBottomSheet(onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxHeight(0.92f).imePadding()) {
            Text(
                stringResource(R.string.widget_add),
                Modifier.padding(horizontal = 24.dp),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (providers == null) LoadingIndicator(Modifier.align(Alignment.Center))
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(ours, key = { it.name }) { widget ->
                        val size = widget.initial
                        WidgetCard(stringResource(widget.label), stringResource(R.string.app_name), size.w, size.h, stringResource(widget.description), { finish { onBuiltIn(widget) } }) {
                            BuiltInPreview(widget, clock, player)
                        }
                    }
                    items(shown, key = { "${it.info.provider.flattenToString()}#${it.info.profile.hashCode()}" }) { provider ->
                        val size = remember(provider) {
                            host.placement("", null, provider.info, cells.width, cells.height, cells.gap)
                        }
                        WidgetCard(provider.label, provider.appLabel, size.w, size.h, provider.description, { finish { onPick(provider) } }) {
                            WidgetPreview(provider)
                        }
                    }
                }
            }
            SearchField(
                search, stringResource(R.string.search_widgets),
                Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun WidgetCard(
    title: String,
    app: String,
    columns: Int,
    rows: Int,
    description: String?,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerHighest) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 112.dp).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(132.dp, 92.dp), contentAlignment = Alignment.Center) { preview() }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.widget_size, app, columns, rows),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                if (!description.isNullOrBlank()) {
                    Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** The widget itself in miniature, with the style it will have: only the colors suit the card instead of the wallpaper. */
@Composable
private fun BuiltInPreview(widget: BuiltInWidget, clock: ClockStyle, player: PlayerStyle) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current.density
    Box(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        CompositionLocalProvider(
            LocalDensity provides Density(density * MINIATURE, fontScale = 1f),
            LocalWallpaperPalette provides WallpaperPalette(colors.onSurface, colors.primary, Color.Transparent),
        ) {
            when (widget) {
                BuiltInWidget.Clock -> ClockWidget(clock, interactive = false)
                BuiltInWidget.Player -> PlayerSample(player)
            }
        }
        // Over its buttons, so that every touch belongs to the card.
        Box(Modifier.matchParentSize().pointerInput(Unit) { })
    }
}

@Composable
private fun WidgetPreview(provider: WidgetProvider) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, provider) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = provider.info.loadPreviewImage(context, 0) ?: provider.info.loadIcon(context, 0)
                drawable?.let {
                    // Previews can be huge: keep only what the card shows.
                    val width = it.intrinsicWidth.coerceAtLeast(1)
                    val height = it.intrinsicHeight.coerceAtLeast(1)
                    val scale = minOf(1f, MAX_PREVIEW / maxOf(width, height))
                    it.toBitmap((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1)).asImageBitmap()
                }
            }.getOrNull()
        }
    }
    val bitmap = image
    if (bitmap == null) {
        Icon(Icons.Rounded.Widgets, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        Image(bitmap, null, contentScale = ContentScale.Fit)
    }
}

private val BuiltInWidget.description
    get() = when (this) {
        BuiltInWidget.Clock -> R.string.widget_clock_text
        BuiltInWidget.Player -> R.string.widget_player_text
    }

private const val MAX_PREVIEW = 480f

/** Scale of the previews of the launcher. */
private const val MINIATURE = 0.5f
