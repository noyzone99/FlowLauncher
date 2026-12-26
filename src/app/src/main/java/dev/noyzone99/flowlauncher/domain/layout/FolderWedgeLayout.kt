package dev.noyzone99.flowlauncher.domain.layout

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.HomeArcs
import dev.noyzone99.flowlauncher.domain.model.MAX_FAVORITES
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Folder of the Home in dp: a triangle in the corner of the hand whose long side is an arc. The
 * apps are on the same arcs as the favorites, above a strip with the name.
 */
data class FolderWedgeLayout(
    val iconSize: Float,
    val itemSize: Size,
    val centers: List<Offset>,
    /** Center of the arcs, slightly inside the [corner]. */
    val origin: Offset,
    val corner: Offset,
    /** Distance of the long side from the [origin]. */
    val radius: Float,
) {
    val bounds: Rect = run {
        val far = Offset(
            origin.x + (if (corner.x > origin.x) -1 else 1) * sqrt(radius * radius - (corner.y - origin.y).let { it * it }),
            origin.y - sqrt(radius * radius - (corner.x - origin.x).let { it * it }),
        )
        Rect(minOf(corner.x, far.x), far.y, maxOf(corner.x, far.x), corner.y)
    }

    operator fun contains(point: Offset) = point in bounds && (point - origin).getDistance() <= radius

    companion object {
        const val ROUNDING = 32f
        const val STRIP = 58f
        const val MARGIN = 12f

        /** Room between the icons and the long side. */
        private const val PADDING = 10f

        /** Enough for the name and the buttons, even with a single app. */
        private const val SMALLEST = 210f

        fun compute(
            count: Int,
            width: Float,
            origin: Offset,
            top: Float,
            bottom: Float,
            labelHeight: Float,
            hand: Hand,
            arcs: HomeArcs,
            widest: Float,
        ): FolderWedgeLayout {
            val reach = if (hand == Hand.Right) origin.x else width - origin.x
            val room = Room(width, minOf(reach - MARGIN, origin.y - top), bottom - MARGIN - STRIP - 4f, origin, labelHeight)
            val pattern = room.pattern(arcs.inner * widest, arcs.outer * widest)
            val side = if (hand == Hand.Right) -1 else 1
            return FolderWedgeLayout(
                iconSize = pattern.icon,
                itemSize = pattern.item,
                centers = pattern.points(count).map { Offset(origin.x + side * it.x, origin.y - it.y) },
                origin = origin,
                corner = Offset(if (hand == Hand.Right) width - MARGIN else MARGIN, bottom - MARGIN),
                radius = maxOf(pattern.extent(count), minOf(SMALLEST, room.radius)),
            )
        }

        /** Distance from the center reached by the items, with some air around. */
        private fun ArcPattern.extent(count: Int) =
            (points(count).maxOfOrNull { Offset(it.x + icon / 2, it.y + item.height / 2).getDistance() } ?: inner) + PADDING

        private class Room(val width: Float, val radius: Float, val strip: Float, val origin: Offset, val labelHeight: Float) {
            private val inset = minOf(origin.x, width - origin.x) - MARGIN

            /** The items next to the side of the hand move inwards, to stay whole. */
            private fun nearest(icon: Float) = (icon + 14f) / 2 + 4f - inset

            private fun at(inner: Float, outer: Float, icon: Float, split: Int): ArcPattern {
                val item = icon + FavoritesLayout.LABEL_SPACING + labelHeight
                return ArcPattern(icon, labelHeight, inner, outer, 1f, split, floor = origin.y - strip + item / 2, nearest = nearest(icon))
            }

            private fun fit(inner: Float, outer: Float, icon: Float) =
                ArcPattern.clear { at(inner, outer, icon, it) }?.takeIf { it.extent(MAX_FAVORITES) <= radius }

            /** The arcs of the Home, reduced together until they stay inside the margins. */
            fun pattern(inner: Float, outer: Float): ArcPattern {
                for (icon in ArcPattern.icons(width)) {
                    var scale = 1f
                    while (scale > 0.8f) {
                        fit(inner * scale, outer * scale, icon)?.let { return it }
                        scale -= 0.0125f
                    }
                }
                // The strip takes away the lowest part of the arcs: very close ones have to move a little.
                val icon = ArcPattern.SMALLEST_ICON
                val radii = generateSequence(60f) { it + 8f }.takeWhile { it < radius }.toList()
                val closest = radii.flatMap { near -> radii.filter { it > near + 40f }.map { near to it } }
                    .sortedBy { (near, far) -> abs(near - inner) + abs(far - outer) }
                    .firstOrNull { (near, far) -> fit(near, far, icon) != null }
                    ?: return at(inner, minOf(outer, radius - icon), icon, 3)
                return ArcPattern.icons(width).firstNotNullOf { fit(closest.first, closest.second, it) }
            }
        }
    }
}
