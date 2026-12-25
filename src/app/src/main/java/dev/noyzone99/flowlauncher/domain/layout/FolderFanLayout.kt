package dev.noyzone99.flowlauncher.domain.layout

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import dev.noyzone99.flowlauncher.domain.gesture.toDeg
import dev.noyzone99.flowlauncher.domain.gesture.toRad
import dev.noyzone99.flowlauncher.domain.model.Hand
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Position in dp of the elements of a folder, on arcs concentric to the corner of the hand.
 * What does not fit in one fan goes to further pages, which turn around the same corner.
 */
class FolderFanLayout private constructor(
    val iconSize: Float,
    val itemSize: Size,
    val pageSize: Int,
    private val origin: Offset,
    private val side: Int,
    private val spots: List<Spot>,
) {
    private class Spot(val page: Int, val radius: Size, val angle: Float)

    val pages: Int get() = (spots.lastOrNull()?.page ?: 0) + 1

    /** Whether a single arc holds everything, so that the branches from the corner cross nothing. */
    val branched: Boolean get() = spots.all { it.page == 0 && it.radius == spots.first().radius }

    /** Upper edge of the composition, the same for every page. */
    val top: Float
        get() = origin.y - (spots.maxOfOrNull { it.radius.height } ?: 0f) - itemSize.height / 2f

    /** Centers of all the elements when the fan is turned to [page], possibly between two pages. */
    fun centers(page: Float): List<Offset> = spots.map { spot ->
        // Farther pages wait next to the closest one instead of turning back into view.
        val away = (spot.page - page).coerceIn(-1f, 1f)
        val angle = (spot.angle - away * PAGE_ANGLE).toRad()
        val radius = spot.radius * (1f + 0.4f * abs(away))
        Offset(origin.x + side * radius.width * cos(angle), origin.y - radius.height * sin(angle))
    }

    companion object {
        /** Turn that takes a whole page out of the screen, while the arcs widen a little. */
        private const val PAGE_ANGLE = 145f
        private const val EDGE = 4f
        private const val LARGEST_PAGE = 18

        /** Radii of the arcs, as shares of the outermost one: from the most comfortable to the largest set. */
        private val RINGS = listOf(listOf(0.66f), listOf(0.86f), listOf(0.50f, 0.92f), listOf(0.36f, 0.68f, 1f))

        fun compute(
            count: Int,
            width: Float,
            origin: Offset,
            topLimit: Float,
            labelHeight: Float,
            hand: Hand,
        ): FolderFanLayout {
            val iconSize = (width * 0.14f).coerceIn(44f, 58f)
            val item = Size(iconSize + 14f, iconSize + FavoritesLayout.LABEL_SPACING + labelHeight)
            val reach = if (hand == Hand.Right) origin.x else width - origin.x
            val outerX = (reach - item.width / 2 - EDGE).coerceAtLeast(65f)
            val outer = Size(outerX, minOf(outerX * 1.2f, origin.y - topLimit - item.height / 2).coerceAtLeast(90f))

            val pageSize = (LARGEST_PAGE downTo 1).firstOrNull { pack(it, outer, item) != null } ?: 1
            val spots = List(count) { it }.chunked(pageSize).flatMapIndexed { page, items ->
                pack(items.size, outer, item).orEmpty().map { (radius, angle) -> Spot(page, radius, angle) }
            }
            return FolderFanLayout(iconSize, item, pageSize, origin, if (hand == Hand.Right) -1 else 1, spots)
        }

        /** Radius and angle of each element on the first set of arcs that keeps icons and labels apart. */
        private fun pack(count: Int, outer: Size, item: Size): List<Pair<Size, Float>>? = RINGS
            .filter { it.size <= count }
            .firstNotNullOfOrNull { rings ->
                val placed = share(count, rings).flatMapIndexed { index, amount ->
                    val radius = outer * rings[index]
                    // The lowest icons stay above the bottom edge, and above the corner when a branch reaches them.
                    val lift = if (rings.size == 1) 0.85f else 0.6f
                    val from = atan2(item.height * lift, radius.height).toDeg()
                    Arcs.quarter(amount, radius.width, radius.height, from, 90f).map { point ->
                        radius to atan2(point.y / radius.height, point.x / radius.width).toDeg()
                    }
                }
                placed.takeIf { apart(it, item) }
            }

        /** Splits [count] in proportion to the length of the arcs; the remainder goes to the outer ones. */
        private fun share(count: Int, rings: List<Float>): List<Int> {
            var left = count
            var length = rings.sum()
            return rings.map { ring ->
                val amount = (left * ring / length).roundToInt().coerceAtLeast(1)
                left -= amount
                length -= ring
                amount
            }
        }

        private fun apart(placed: List<Pair<Size, Float>>, item: Size): Boolean {
            val points = placed.map { (radius, angle) -> Offset(radius.width * cos(angle.toRad()), radius.height * sin(angle.toRad())) }
            return points.indices.all { i ->
                (i + 1..points.lastIndex).all { j ->
                    abs(points[i].x - points[j].x) >= item.width || abs(points[i].y - points[j].y) >= item.height
                }
            }
        }
    }
}
