package dev.noyzone99.flowlauncher.ui.widgets

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.widget.FrameLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.widget.BuiltInWidget
import dev.noyzone99.flowlauncher.domain.widget.ClockStyle
import dev.noyzone99.flowlauncher.domain.widget.PlayerStyle
import dev.noyzone99.flowlauncher.domain.widget.ResizeEdge
import dev.noyzone99.flowlauncher.domain.widget.WidgetGrid
import dev.noyzone99.flowlauncher.domain.widget.WidgetPlacement
import dev.noyzone99.flowlauncher.domain.widget.builtIn
import dev.noyzone99.flowlauncher.platform.WidgetHost
import dev.noyzone99.flowlauncher.ui.common.LocalHaptics
import kotlin.math.roundToInt

/** Corners that the system gives to every widget: cells, frame and cards share them, so that they coincide. */
@Composable
fun widgetShape(): Shape {
    val resources = LocalResources.current
    // Not with the local density, or the miniatures would keep the corners of the full size.
    return RoundedCornerShape((resources.getDimension(android.R.dimen.system_app_widget_background_radius) / resources.displayMetrics.density).dp)
}

/** Conversion between cells and px inside an area of the given size. */
data class WidgetCells(val width: Float, val height: Float, val gap: Float) {
    fun bounds(widget: WidgetPlacement) = Rect(
        left = widget.x * (width + gap),
        top = widget.y * (height + gap),
        right = (widget.x + widget.w) * (width + gap) - gap,
        bottom = (widget.y + widget.h) * (height + gap) - gap,
    )

    fun columns(px: Float) = (px / (width + gap)).roundToInt()
    fun rows(px: Float) = (px / (height + gap)).roundToInt()

    companion object {
        fun of(areaWidth: Float, areaHeight: Float, density: Density): WidgetCells {
            val gap = with(density) { 8.dp.toPx() }
            return WidgetCells(
                (areaWidth - gap * (WidgetGrid.COLUMNS - 1)) / WidgetGrid.COLUMNS,
                (areaHeight - gap * (WidgetGrid.ROWS - 1)) / WidgetGrid.ROWS,
                gap,
            )
        }
    }
}

/**
 * Widgets of the Home. While editing, the arrangement is a preview that is stored only on release;
 * an interrupted gesture brings the previous one back.
 */
@Composable
fun WidgetArea(
    widgets: List<WidgetPlacement>,
    clock: ClockStyle,
    player: PlayerStyle,
    host: WidgetHost,
    editing: Boolean,
    /** False while something else is being edited: the widgets are only a picture. */
    enabled: Boolean,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onEditRequest: (String) -> Unit,
    onChange: (List<WidgetPlacement>) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val cells = remember(constraints, density) {
            WidgetCells.of(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), density)
        }
        var preview by remember(widgets) { mutableStateOf<List<WidgetPlacement>?>(null) }
        if (editing) EmptyCells(cells)
        for (widget in preview ?: widgets) key(widget.id) {
            WidgetFrame(
                widget = widget,
                stored = widgets.first { it.id == widget.id },
                cells = cells,
                editing = editing,
                enabled = enabled,
                selected = editing && widget.id == selectedId,
                onSelect = { onSelect(widget.id) },
                onEditRequest = { onEditRequest(widget.id) },
                onPreview = { desired -> WidgetGrid.place(widgets, desired)?.let { preview = it } },
                onDrop = { preview?.let(onChange) },
                onCancel = { preview = null },
            ) {
                when (widget.builtIn) {
                    BuiltInWidget.Clock -> ClockWidget(clock, enabled && !editing)
                    BuiltInWidget.Player -> PlayerWidget(player, enabled && !editing)
                    null -> HostedWidget(widget.appWidgetId ?: AppWidgetManager.INVALID_APPWIDGET_ID, host)
                }
            }
        }
    }
}

@Composable
private fun EmptyCells(cells: WidgetCells) {
    val density = LocalDensity.current
    val color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val shape = widgetShape()
    for (y in 0 until WidgetGrid.ROWS) for (x in 0 until WidgetGrid.COLUMNS) {
        val cell = cells.bounds(WidgetPlacement("", x, y, 1, 1))
        with(density) {
            Box(
                Modifier.absoluteOffset(cell.left.toDp(), cell.top.toDp())
                    .size(cell.width.toDp(), cell.height.toDp())
                    .border(1.dp, color, shape),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WidgetFrame(
    widget: WidgetPlacement,
    stored: WidgetPlacement,
    cells: WidgetCells,
    editing: Boolean,
    enabled: Boolean,
    selected: Boolean,
    onSelect: () -> Unit,
    onEditRequest: () -> Unit,
    onPreview: (WidgetPlacement) -> Unit,
    onDrop: () -> Unit,
    onCancel: () -> Unit,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHaptics.current
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val target = cells.bounds(widget)
    val position = remember { Animatable(target.topLeft, Offset.VectorConverter) }
    var drag by remember { mutableStateOf<Offset?>(null) }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    /** The widget follows the finger, so only the distance on the screen is meaningful. */
    fun onScreen(point: Offset) = coordinates?.takeIf { it.isAttached }?.localToRoot(point) ?: point
    val lift by animateFloatAsState(if (drag != null) 1f else 0f, motion.fastSpatialSpec(), label = "lift")
    val placement = motion.defaultSpatialSpec<Offset>()
    LaunchedEffect(target.topLeft, drag != null) { if (drag == null) position.animateTo(target.topLeft, placement) }

    val isEditing by rememberUpdatedState(editing)
    val origin by rememberUpdatedState(stored)
    val select by rememberUpdatedState(onSelect)
    val requestEdit by rememberUpdatedState(onEditRequest)
    val preview by rememberUpdatedState(onPreview)
    val drop by rememberUpdatedState(onDrop)
    val cancel by rememberUpdatedState(onCancel)
    val name = stringResource(widget.builtIn?.label ?: R.string.widget)
    val editLabel = stringResource(R.string.edit_widgets)

    Box(
        Modifier
            .zIndex(if (drag != null) 1f else 0f)
            .absoluteOffset {
                val start = cells.bounds(origin).topLeft
                val current = drag?.let { start + it } ?: position.value
                IntOffset(current.x.roundToInt(), current.y.roundToInt())
            }
            .size(with(density) { target.width.toDp() }, with(density) { target.height.toDp() })
            .graphicsLayer {
                scaleX = 1f + 0.03f * lift
                scaleY = 1f + 0.03f * lift
                alpha = 1f - 0.12f * lift
            }
            .semantics {
                contentDescription = name
                if (enabled && !editing) onLongClick(editLabel) { onEditRequest(); true }
            }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { coordinates = it }
                // The Initial pass comes before the hosted view, which receives a cancellation if the drag wins.
                .pointerInput(cells, enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val start = onScreen(down.position)
                        if (isEditing) {
                            select()
                        } else {
                            val interrupted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                while (true) {
                                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed || change.isConsumed ||
                                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                                    ) {
                                        break
                                    }
                                }
                                true
                            }
                            if (interrupted == true) return@awaitEachGesture
                            haptics.longPress()
                            requestEdit()
                        }
                        var last: WidgetPlacement? = null
                        var completed = false
                        try {
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed) break
                                change.consume()
                                if (!change.pressed) {
                                    completed = true
                                    break
                                }
                                val travelled = onScreen(change.position) - start
                                if (drag == null && travelled.getDistance() < viewConfiguration.touchSlop) continue
                                drag = travelled
                                val desired = origin.copy(
                                    x = (origin.x + cells.columns(travelled.x)).coerceIn(0, WidgetGrid.COLUMNS - origin.w),
                                    y = (origin.y + cells.rows(travelled.y)).coerceIn(0, WidgetGrid.ROWS - origin.h),
                                )
                                if (desired != last) {
                                    if (last != null) haptics.tick()
                                    last = desired
                                    preview(desired)
                                }
                            }
                        } finally {
                            val moved = drag
                            drag = null
                            if (completed && moved != null) drop() else cancel()
                        }
                    }
                },
        ) {
            val inert = editing || !enabled
            Box(if (inert) Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) { content() }
            // Lying over the content, it is what the finger finds: no button, slider or hosted view gets the
            // touch, and it does not count as a tap on the background, which would end the editing.
            if (inert) Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } })
        }
        // Above the content and not inside it, or the drag of the widget would take the touches of the handles.
        if (selected) ResizeFrame(widget, origin, cells, onPreview, onDrop, onCancel)
    }
}

@Composable
private fun BoxScope.ResizeFrame(
    widget: WidgetPlacement,
    stored: WidgetPlacement,
    cells: WidgetCells,
    onPreview: (WidgetPlacement) -> Unit,
    onDrop: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().border(2.dp, colors.primary, widgetShape()))
    val edges = buildList {
        if (widget.minW < widget.maxW) addAll(listOf(ResizeEdge.Left to Alignment.CenterStart, ResizeEdge.Right to Alignment.CenterEnd))
        if (widget.minH < widget.maxH) addAll(listOf(ResizeEdge.Top to Alignment.TopCenter, ResizeEdge.Bottom to Alignment.BottomCenter))
    }
    for ((edge, alignment) in edges) key(edge) {
        ResizeHandle(edge, stored, cells, onPreview, onDrop, onCancel, Modifier.align(alignment))
    }
}

@Composable
private fun ResizeHandle(
    edge: ResizeEdge,
    stored: WidgetPlacement,
    cells: WidgetCells,
    onPreview: (WidgetPlacement) -> Unit,
    onDrop: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier,
) {
    val haptics = LocalHaptics.current
    val origin by rememberUpdatedState(stored)
    val preview by rememberUpdatedState(onPreview)
    val drop by rememberUpdatedState(onDrop)
    val cancel by rememberUpdatedState(onCancel)
    val outside = when (edge) {
        ResizeEdge.Left -> IntOffset(-1, 0)
        ResizeEdge.Right -> IntOffset(1, 0)
        ResizeEdge.Top -> IntOffset(0, -1)
        ResizeEdge.Bottom -> IntOffset(0, 1)
    }
    Box(
        modifier
            .absoluteOffset((outside.x * 10).dp, (outside.y * 10).dp)
            .size(44.dp)
            // The side handles sit where the system listens for the back gesture.
            .systemGestureExclusion()
            .pointerInput(edge, cells) {
                var travelled = Offset.Zero
                var applied: WidgetPlacement? = null
                detectDragGestures(
                    onDragStart = { travelled = Offset.Zero; applied = null },
                    onDragEnd = { drop() },
                    onDragCancel = { cancel() },
                ) { change, amount ->
                    change.consume()
                    travelled += amount
                    val desired = WidgetGrid.resize(origin, edge, cells.columns(travelled.x), cells.rows(travelled.y))
                    if (desired != applied) {
                        if (applied != null) haptics.tick()
                        applied = desired
                        preview(desired)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(16.dp).background(MaterialTheme.colorScheme.primary, CircleShape)
                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
        )
    }
}

@Composable
private fun HostedWidget(appWidgetId: Int, host: WidgetHost) {
    if (host.info(appWidgetId) == null) {
        Surface(Modifier.fillMaxSize(), shape = widgetShape(), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Box(contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.widget_unavailable), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth.value
        val height = maxHeight.value
        AndroidView(
            factory = { context -> FrameLayout(context).apply { host.createView(context, appWidgetId)?.let(::addView) } },
            modifier = Modifier.fillMaxSize(),
            update = { frame ->
                val view = frame.getChildAt(0) as? AppWidgetHostView
                val size = width to height
                if (view != null && frame.tag != size) {
                    frame.tag = size
                    view.setPadding(0, 0, 0, 0)
                    host.updateSize(view, width, height)
                }
            },
        )
    }
}
