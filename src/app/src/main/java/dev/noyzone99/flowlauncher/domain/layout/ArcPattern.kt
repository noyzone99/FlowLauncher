package dev.noyzone99.flowlauncher.domain.layout

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import dev.noyzone99.flowlauncher.domain.model.MAX_FAVORITES
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.ceil

/**
 * Items on two arcs with the same center, in dp. Points have the origin in the center and both
 * axes entering the screen, so the pattern is the same for both hands.
 */
internal data class ArcPattern(
    val icon: Float,
    val labelHeight: Float,
    val inner: Float,
    val outer: Float,
    /** Height of the arcs for a width of one. */
    val stretch: Float,
    /** Items on the inner arc when all the places are taken. */
    val split: Int,
    /** Lowest height of a center, for whatever lies below the arcs. */
    val floor: Float = 0f,
    /** Smallest distance of a center from the side of the hand. */
    val nearest: Float = 0f,
) {
    val item = Size(icon + 14f, icon + FavoritesLayout.LABEL_SPACING + labelHeight)

    fun points(count: Int): List<Offset> {
        val near = if (count <= split) count else minOf(split, ceil(count * split / MAX_FAVORITES.toFloat()).toInt())
        return (arc(near, inner, INNER_FROM) + arc(count - near, outer, OUTER_FROM)).map { Offset(maxOf(it.x, nearest), it.y) }
    }

    private fun arc(count: Int, radius: Float, from: Float): List<Offset> {
        val height = radius * stretch
        val lowest = if (floor > 0f) asin((floor / height).coerceIn(0f, 1f)) * 180f / Math.PI.toFloat() else 0f
        return Arcs.quarter(count, radius, height, maxOf(from, lowest), 90f)
    }

    /** No icon touches another one, nor the seed in the corner. */
    fun isClear(count: Int): Boolean {
        val points = points(count)
        return points.none(::coversSeed) && points.indices.all { i ->
            (0 until i).all { j -> abs(points[i].x - points[j].x) >= icon || abs(points[i].y - points[j].y) >= item.height }
        }
    }

    /** The seed grows from the center towards the screen. A folder has its strip there. */
    private fun coversSeed(point: Offset) = floor == 0f && point.x - item.width / 2 < SEED_WIDTH && point.y - item.height / 2 < SEED_HEIGHT

    val isClear: Boolean get() = isClear(MAX_FAVORITES) && (1 until MAX_FAVORITES).all(::isClear)

    companion object {
        const val SMALLEST_ICON = 40f
        private const val INNER_FROM = 25f
        private const val OUTER_FROM = 8f
        private const val SEED_WIDTH = 42f
        private const val SEED_HEIGHT = 52f
        private val SPLITS = listOf(3, 2, 4)

        fun largestIcon(width: Float) = (width * 0.14f).coerceIn(44f, 58f)

        fun icons(width: Float) = generateSequence(largestIcon(width)) { it - 2f }.takeWhile { it >= SMALLEST_ICON } + SMALLEST_ICON

        /** The first way of sharing the items between the arcs that keeps them apart. */
        fun clear(pattern: (split: Int) -> ArcPattern): ArcPattern? = SPLITS.firstNotNullOfOrNull { split -> pattern(split).takeIf { it.isClear } }
    }
}
