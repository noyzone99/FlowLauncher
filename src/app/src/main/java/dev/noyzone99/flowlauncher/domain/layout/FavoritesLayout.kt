package dev.noyzone99.flowlauncher.domain.layout

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import dev.noyzone99.flowlauncher.domain.model.Hand
import kotlin.math.ceil

/** Position in dp of the favorites, on two arcs concentric to the Flow origin. */
data class FavoritesLayout(val iconSize: Float, val itemSize: Size, val centers: List<Offset>) {
    /** Upper edge of the composition. */
    val top: Float get() = (centers.minOfOrNull { it.y } ?: Float.MAX_VALUE) - itemSize.height / 2f

    companion object {
        private const val EDGE = 4f
        private const val GAP = 8f

        fun compute(
            count: Int,
            width: Float,
            origin: Offset,
            topLimit: Float,
            labelHeight: Float,
            hand: Hand,
        ): FavoritesLayout {
            val iconSize = (width * 0.14f).coerceIn(44f, 58f)
            val item = Size(iconSize + 14f, iconSize + LABEL_SPACING + labelHeight)
            val reachX = if (hand == Hand.Right) origin.x else width - origin.x
            val outerX = (reachX - item.width / 2 - EDGE).coerceIn(65f, 340f)
            val outerY = (origin.y - topLimit - item.height / 2 - GAP).coerceIn(90f, maxOf(90f, outerX * 1.05f))

            val inner = if (count <= 3) count else minOf(3, ceil(count * 3 / 8f).toInt())
            val points = Arcs.quarter(inner, outerX * 0.55f, outerY * 0.53f, 25f, 90f) +
                Arcs.quarter(count - inner, outerX, outerY, 8f, 90f)
            val side = if (hand == Hand.Right) -1 else 1
            val half = item.width / 2 + EDGE
            return FavoritesLayout(
                iconSize = iconSize,
                itemSize = item,
                centers = points.map {
                    Offset((origin.x + side * it.x).coerceIn(half, width - half), origin.y - it.y)
                },
            )
        }

        const val LABEL_SPACING = 6f
    }
}
