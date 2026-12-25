package dev.noyzone99.flowlauncher.domain.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.math.hypot

/** Point between two icons where the dragged element can be inserted at [index]. */
data class InsertionZone(val index: Int, val center: Offset, val radius: Float)

/** Geometry of drag and drop: the core of an icon merges, the space around the icons reorders. */
object DropTargets {
    /** Share of the icon reserved to merging. */
    private const val CORE = 0.9f

    /** Distance at which a free point attracts the finger, in icons. */
    const val REACH = 0.68f

    /** Covers the whole space around the icons. */
    const val WIDE_REACH = 1.1f

    fun projectedOrder(count: Int, from: Int, to: Int): List<Int> =
        (0 until count).toMutableList().apply { add(to, removeAt(from)) }

    /** Rounded core of an icon, following the shape of its mask. */
    fun inCore(point: Offset, icon: Rect): Boolean {
        val halfWidth = icon.width * CORE / 2f
        val halfHeight = icon.height * CORE / 2f
        val corner = minOf(halfWidth, halfHeight) * 0.34f
        val dx = abs(point.x - icon.center.x)
        val dy = abs(point.y - icon.center.y)
        if (dx > halfWidth || dy > halfHeight) return false
        return hypot(maxOf(0f, dx - halfWidth + corner), maxOf(0f, dy - halfHeight + corner)) <= corner
    }

    /** Item whose rendered icon is under the finger, wherever previous previews moved it. */
    fun mergeTarget(point: Offset, icons: Map<Int, Rect>): Int? =
        icons.filterValues { inCore(point, it) }.minByOrNull { (_, rect) -> (rect.center - point).getDistance() }?.key

    /**
     * Free points between consecutive icons for the current preview. [order] lists the original
     * indices in display order, [slots] are the fixed icon areas, [reach] sizes the zones.
     */
    fun insertionZones(slots: List<Rect>, order: List<Int>, dragged: Int, bounds: Rect, reach: Float = REACH): List<InsertionZone> {
        val icons = order.mapIndexed { position, item -> item to slots[position] }
        val rest = icons.filter { it.first != dragged }.map { it.second }
        val current = order.indexOf(dragged)
        if (current < 0) return emptyList()

        return order.indices.mapNotNull { index ->
            if (index == current) {
                val slot = slots[current]
                return@mapNotNull InsertionZone(index, slot.center, slot.width * 0.55f)
            }
            val before = rest.getOrNull(index - 1)
            val after = rest.getOrNull(index)
            val anchor = before ?: after ?: return@mapNotNull null
            val direction: Offset
            val base: Offset
            if (before != null && after != null) {
                direction = after.center - before.center
                base = (before.center + after.center) / 2f
            } else {
                val neighbour = if (before != null) rest.getOrNull(rest.size - 2) else rest.getOrNull(1)
                val away = neighbour?.let { anchor.center - it.center } ?: Offset(0f, -1f)
                direction = away.normalized()
                base = anchor.center + direction * (anchor.width * 0.72f)
            }
            val normal = direction.normalized().let { Offset(-it.y, it.x) }
            val step = anchor.width * 0.18f
            sequenceOf(0f, 1f, -1f, 2f, -2f, 3f, -3f, 4f, -4f)
                .map { shift ->
                    val point = base + normal * (shift * step)
                    Offset(
                        point.x.coerceIn(bounds.left, maxOf(bounds.left, bounds.right)),
                        point.y.coerceIn(bounds.top, maxOf(bounds.top, bounds.bottom)),
                    )
                }
                .firstOrNull { point -> rest.none { inCore(point, it) } }
                ?.let { InsertionZone(index, it, anchor.width * reach) }
        }
    }

    fun insertionTarget(point: Offset, zones: List<InsertionZone>, icons: Map<Int, Rect>): Int? {
        if (icons.values.any { inCore(point, it) }) return null
        return zones.map { it to (it.center - point).getDistance() }
            .filter { (zone, distance) -> distance <= zone.radius }
            .minByOrNull { it.second }
            ?.first?.index
    }

    /** Scrolling requested by a finger at [y]: from -1 to 1 near the ends of the visible area, 0 elsewhere. */
    fun edgePush(y: Float, top: Float, bottom: Float, edge: Float): Float {
        val reach = minOf(edge, (bottom - top) / 3f)
        if (reach <= 0f) return 0f
        return when {
            y < top + reach -> -((top + reach - y) / reach).coerceAtMost(1f)
            y > bottom - reach -> ((y - bottom + reach) / reach).coerceAtMost(1f)
            else -> 0f
        }
    }

    private fun Offset.normalized(): Offset {
        val length = getDistance()
        return if (length < 1e-3f) Offset(0f, -1f) else this / length
    }
}
