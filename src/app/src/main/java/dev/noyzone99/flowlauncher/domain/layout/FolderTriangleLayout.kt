package dev.noyzone99.flowlauncher.domain.layout

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import dev.noyzone99.flowlauncher.domain.model.Hand
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.tan

/**
 * Right triangle in the corner of the hand, in dp, just large enough for the elements of a folder:
 * rows that shorten upwards above a footer with the name. The round corners do not reach the
 * vertices, so [vertices] fall outside [bounds], which is what is really seen.
 */
class FolderTriangleLayout private constructor(
    val iconSize: Float,
    val itemSize: Size,
    val bounds: Rect,
    /** Corner of the hand, then the upper vertex, then the far one. */
    val vertices: List<Offset>,
    val centers: List<Offset>,
    /** Distance of the footer contents from the far side of [bounds], where the triangle is too thin. */
    val footerInset: Float,
) {
    operator fun contains(point: Offset): Boolean {
        val (corner, upper, far) = vertices
        val base = (point.x - corner.x) / (far.x - corner.x)
        val side = (point.y - corner.y) / (upper.y - corner.y)
        return point in bounds && base + side <= 1f
    }

    companion object {
        const val RADIUS = 32f
        const val FOOTER = 68f
        const val MARGIN = 12f
        private const val INSET = 6f
        private const val ROW_GAP = 6f

        /** Distance of the icons from the long side. Their own round corners add a little. */
        private const val CLEARANCE = 3f

        /** Room for the name and the buttons, even with a single app. */
        private const val FOOTER_WIDTH = 210f
        private const val LONGEST_ROW = 5

        /** Height of the triangle for a base of one. The best one looks right, the others only save room. */
        private const val BEST_SLOPE = 1.1f
        private val SLOPES = List(13) { 0.9f + it * 0.05f }

        fun compute(count: Int, width: Float, top: Float, bottom: Float, labelHeight: Float, hand: Hand): FolderTriangleLayout {
            val largest = (width * 0.14f).coerceIn(44f, 58f)
            val room = Size(width - 2 * MARGIN, bottom - MARGIN - top)
            val sizes = generateSequence(largest) { it - 2f }.takeWhile { it >= largest * 0.7f }
            val fit = sizes.firstNotNullOfOrNull { icon -> fit(count, icon, labelHeight, room) }
                ?: requireNotNull(fit(count, sizes.last(), labelHeight, Size(Float.MAX_VALUE, Float.MAX_VALUE)))

            // Computed with the origin in the corner and both axes entering the screen.
            val corner = Offset(if (hand == Hand.Right) width - MARGIN else MARGIN, bottom - MARGIN)
            val side = if (hand == Hand.Right) -1 else 1
            fun place(x: Float, y: Float) = Offset(corner.x + side * x, corner.y - y)
            val far = place(fit.seen.width, fit.seen.height)
            val centers = fit.rows.flatMapIndexed { row, amount ->
                List(amount) { index ->
                    place(INSET + (index + 0.5f) * fit.item.width, FOOTER + row * (fit.item.height + ROW_GAP) + fit.item.height / 2)
                }.sortedBy { it.x }.map { row to it }
            }
            return FolderTriangleLayout(
                iconSize = fit.icon,
                itemSize = fit.item,
                bounds = Rect(minOf(corner.x, far.x), far.y, maxOf(corner.x, far.x), corner.y),
                vertices = listOf(corner, place(0f, fit.legs.height), place(fit.legs.width, 0f)),
                // Read like any other grid, from the upper row.
                centers = centers.sortedByDescending { it.first }.map { it.second },
                footerInset = (fit.legs.width * (FOOTER * 0.7f) / fit.legs.height - (fit.legs.width - fit.seen.width)).coerceAtLeast(0f) + 12f,
            )
        }

        private class Fit(val icon: Float, val item: Size, val rows: List<Int>, val legs: Size, val seen: Size)

        /** The smallest triangle, among every way of sharing the elements between the rows. */
        private fun fit(count: Int, icon: Float, labelHeight: Float, room: Size): Fit? {
            val item = Size(icon + 12f, icon + FavoritesLayout.LABEL_SPACING + labelHeight)
            return rows(count, LONGEST_ROW).flatMap { rows ->
                SLOPES.mapNotNull { slope ->
                    val corners = rows.mapIndexed { row, amount ->
                        Offset(INSET + amount * item.width - (item.width - icon) / 2, FOOTER + row * (item.height + ROW_GAP) + item.height)
                    } + Offset(FOOTER_WIDTH, FOOTER - 14f)
                    val base = corners.maxOf { it.x + CLEARANCE + (it.y + CLEARANCE) / slope }
                    val legs = Size(base, base * slope)
                    val seen = Size(base - tip(slope), legs.height - tip(1 / slope))
                    Fit(icon, item, rows, legs, seen).takeIf { seen.width <= room.width && seen.height <= room.height }
                }
            }.minByOrNull { it.seen.width * it.seen.height * (1f + abs(it.legs.height / it.legs.width - BEST_SLOPE)) }
        }

        /** Part of a vertex that its round corner leaves out, along the side it lies on. */
        private fun tip(slope: Float) = RADIUS / tan(atan(slope) / 2) - RADIUS

        /** Every way to split [count] in rows that never grow upwards. */
        private fun rows(count: Int, longest: Int): List<List<Int>> =
            if (count <= 0) listOf(emptyList())
            else (minOf(count, longest) downTo 1).flatMap { first -> rows(count - first, first).map { listOf(first) + it } }
    }
}
