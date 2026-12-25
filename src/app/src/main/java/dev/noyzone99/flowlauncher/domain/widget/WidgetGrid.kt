package dev.noyzone99.flowlauncher.domain.widget

import kotlin.math.abs
import kotlinx.serialization.Serializable

/** A widget on the Home grid. [appWidgetId] is null for the ones of the launcher, see [builtIn]. */
@Serializable
data class WidgetPlacement(
    val id: String,
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val minW: Int = 1,
    val minH: Int = 1,
    val maxW: Int = WidgetGrid.COLUMNS,
    val maxH: Int = WidgetGrid.ROWS,
    val appWidgetId: Int? = null,
    val provider: String? = null,
) {
    fun overlaps(other: WidgetPlacement) =
        x < other.x + other.w && x + w > other.x && y < other.y + other.h && y + h > other.y
}

enum class ResizeEdge { Left, Top, Right, Bottom }

/** Small bounded grid with deterministic placement, independent from pixels. */
object WidgetGrid {
    const val COLUMNS = 4
    const val ROWS = 5
    const val CLOCK_ID = "clock"
    const val PLAYER_ID = "player"

    val clock = WidgetPlacement(id = CLOCK_ID, x = 0, y = 0, w = 4, h = 2, minW = 2, minH = 1)
    val player = WidgetPlacement(id = PLAYER_ID, x = 0, y = 2, w = 4, h = 2, minW = 2, minH = 1)
    val default = listOf(clock)

    fun fits(widget: WidgetPlacement): Boolean = with(widget) {
        x >= 0 && y >= 0 && w in minW..maxW && h in minH..maxH && w > 0 && h > 0 &&
            x + w <= COLUMNS && y + h <= ROWS
    }

    fun sanitize(widgets: List<WidgetPlacement>): List<WidgetPlacement> =
        widgets.fold(emptyList()) { accepted, widget ->
            val valid = fits(widget) && accepted.none { it.id == widget.id || it.overlaps(widget) }
            if (valid) accepted + widget else accepted
        }

    /**
     * Puts [desired] exactly where requested and relocates only the widgets it collides with,
     * as little as possible. Returns null when there is no arrangement without overlaps.
     */
    fun place(widgets: List<WidgetPlacement>, desired: WidgetPlacement): List<WidgetPlacement>? {
        if (!fits(desired)) return null
        val rest = widgets.filter { it.id != desired.id }
        if (rest.sumOf { it.w * it.h } + desired.w * desired.h > COLUMNS * ROWS) return null

        // Untouched widgets first, so they keep their cells, then the largest ones.
        val pending = rest.sortedWith(compareBy({ it.overlaps(desired) }, { -it.w * it.h }))
        val options = pending.map { widget ->
            cellsFor(widget).sortedBy { abs(it.x - widget.x) + abs(it.y - widget.y) }
        }
        val placed = mutableListOf(desired)
        var attempts = 0

        fun fit(index: Int): Boolean {
            if (index == pending.size) return true
            if (++attempts > MAX_ATTEMPTS) return false
            for (candidate in options[index]) {
                if (placed.any { it.overlaps(candidate) }) continue
                placed += candidate
                if (fit(index + 1)) return true
                placed.removeAt(placed.lastIndex)
            }
            return false
        }
        if (!fit(0)) return null
        val order = widgets.map { it.id }.let { if (desired.id in it) it else it + desired.id }
        return order.map { id -> placed.first { it.id == id } }
    }

    /** Adds a widget in the first free area, falling back to its minimum size. */
    fun add(widgets: List<WidgetPlacement>, widget: WidgetPlacement): List<WidgetPlacement>? {
        if (widgets.any { it.id == widget.id }) return null
        val sizes = listOf(widget, widget.copy(w = widget.minW, h = widget.minH)).distinct()
        for (size in sizes) {
            cellsFor(size).firstOrNull { cell -> fits(cell) && widgets.none { it.overlaps(cell) } }
                ?.let { return widgets + it }
        }
        return null
    }

    fun resize(widget: WidgetPlacement, edge: ResizeEdge, dx: Int, dy: Int): WidgetPlacement = with(widget) {
        when (edge) {
            ResizeEdge.Right -> copy(w = (w + dx).within(minW, minOf(maxW, COLUMNS - x)))
            ResizeEdge.Bottom -> copy(h = (h + dy).within(minH, minOf(maxH, ROWS - y)))
            ResizeEdge.Left -> {
                val left = (x + dx).within(maxOf(0, x + w - maxW), x + w - minW)
                copy(x = left, w = x + w - left)
            }
            ResizeEdge.Top -> {
                val top = (y + dy).within(maxOf(0, y + h - maxH), y + h - minH)
                copy(y = top, h = y + h - top)
            }
        }
    }

    private fun cellsFor(widget: WidgetPlacement): List<WidgetPlacement> =
        (0..ROWS - widget.h).flatMap { y -> (0..COLUMNS - widget.w).map { x -> widget.copy(x = x, y = y) } }

    private fun Int.within(low: Int, high: Int) = coerceIn(low, maxOf(low, high))

    private const val MAX_ATTEMPTS = 20_000
}
