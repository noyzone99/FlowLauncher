package dev.noyzone99.flowlauncher.domain.layout

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.HomeArcs

/** Position in dp of the favorites, on two arcs concentric to the Flow origin. */
data class FavoritesLayout(
    val iconSize: Float,
    val itemSize: Size,
    val centers: List<Offset>,
    /** Half axes of the arcs, the inner one first. */
    val arcs: List<Size>,
) {
    /** Upper edge of the composition. */
    val top: Float get() = (centers.minOfOrNull { it.y } ?: Float.MAX_VALUE) - itemSize.height / 2f

    companion object {
        const val LABEL_SPACING = 6f

        fun compute(
            count: Int,
            width: Float,
            origin: Offset,
            topLimit: Float,
            labelHeight: Float,
            hand: Hand,
            arcs: HomeArcs = HomeArcs(),
        ): FavoritesLayout {
            val area = FavoritesArea(width, origin, topLimit, labelHeight, hand)
            val pattern = area.pattern(arcs)
            val side = if (hand == Hand.Right) -1 else 1
            return FavoritesLayout(
                iconSize = pattern.icon,
                itemSize = pattern.item,
                centers = pattern.points(count).map { Offset(origin.x + side * it.x, origin.y - it.y) },
                arcs = listOf(pattern.inner, pattern.outer).map { Size(it, it * pattern.stretch) },
            )
        }
    }
}

/** Room for the arcs of the Home, and what can be done with it. */
class FavoritesArea(
    private val width: Float,
    private val origin: Offset,
    private val topLimit: Float,
    private val labelHeight: Float,
    hand: Hand,
) {
    private val reach = if (hand == Hand.Right) origin.x else width - origin.x

    /** Radius of the widest arc that keeps its icons on the display. */
    val widest = reach - (ArcPattern.largestIcon(width) + 14f) / 2 - EDGE

    /** The arcs always fit: when they are close to each other, the icons are smaller. */
    internal fun pattern(arcs: HomeArcs): ArcPattern =
        ArcPattern.icons(width).firstNotNullOfOrNull { icon -> ArcPattern.clear { at(arcs, icon, it) } }
            ?: at(arcs, ArcPattern.SMALLEST_ICON, 3)

    private fun at(arcs: HomeArcs, icon: Float, split: Int): ArcPattern {
        val outer = arcs.outer * widest
        val room = origin.y - topLimit - (icon + FavoritesLayout.LABEL_SPACING + labelHeight) / 2 - GAP
        val height = minOf(outer * 1.05f, maxOf(room, 90f))
        // Next to the side of the hand the items move inwards, to stay whole.
        val nearest = (icon + 14f) / 2 + EDGE - (width - reach)
        return ArcPattern(icon, labelHeight, arcs.inner * widest, outer, height / outer, split, nearest = nearest)
    }

    private fun fits(arcs: HomeArcs) = arcs.isValid && ArcPattern.clear { at(arcs, ArcPattern.SMALLEST_ICON, it) } != null

    /** Inner radii that leave every icon apart with this outer one, or null when there are none. */
    fun innerRange(outer: Float): ClosedFloatingPointRange<Float>? {
        val fitting = steps(0.15f, outer - 0.05f).filter { fits(HomeArcs(it, outer)) }
        return if (fitting.isEmpty()) null else fitting.first()..fitting.last()
    }

    /** From the closest arc that still holds a full Home to the width of the display. */
    val outerRange: ClosedFloatingPointRange<Float> by lazy {
        (steps(0.4f, 1f).firstOrNull { innerRange(it) != null } ?: 1f)..1f
    }

    /** The closest arcs to the requested ones among those that can be used. */
    fun nearest(arcs: HomeArcs): HomeArcs {
        val outer = arcs.outer.coerceIn(outerRange)
        val range = innerRange(outer) ?: innerRange(steps(outer, 1f).firstOrNull { innerRange(it) != null } ?: 1f) ?: return HomeArcs()
        return HomeArcs(arcs.inner.coerceIn(range), outer)
    }

    private fun steps(from: Float, to: Float) = generateSequence(from) { it + STEP }.takeWhile { it <= to + 1e-4f }.toList()

    private companion object {
        const val EDGE = 4f
        const val GAP = 8f
        const val STEP = 0.02f
    }
}
