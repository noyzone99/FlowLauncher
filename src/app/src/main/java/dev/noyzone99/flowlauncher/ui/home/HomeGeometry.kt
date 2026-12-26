package dev.noyzone99.flowlauncher.ui.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import dev.noyzone99.flowlauncher.domain.gesture.GestureCorner
import dev.noyzone99.flowlauncher.domain.gesture.GestureProfile
import dev.noyzone99.flowlauncher.domain.layout.FavoritesArea
import dev.noyzone99.flowlauncher.domain.layout.FavoritesLayout
import dev.noyzone99.flowlauncher.domain.layout.FlowViewport
import dev.noyzone99.flowlauncher.domain.layout.FolderWedgeLayout
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.HomeArcs
import kotlin.math.abs

/** Regions of the Home in dp, derived from the usable area of the window. */
class HomeGeometry(
    val width: Float,
    val height: Float,
    private val topInset: Float,
    bottomInset: Float,
    private val labelHeight: Float,
    val hand: Hand,
    private val arcs: HomeArcs = HomeArcs(),
) {
    /** Lower edge of what the launcher can use; the rest belongs to the system navigation. */
    val bottom = height - bottomInset
    val corner = GestureCorner.of(width, bottom, hand)

    /** Center of the seed, slightly inside the corner where the gestures originate. */
    val origin = Offset(if (hand == Hand.Right) width - 36f else 36f, bottom - 34f)

    val widgets: Rect = run {
        val top = topInset + 12f
        Rect(16f, top, width - 16f, top + (bottom - top) * 0.47f)
    }

    /** Where the arcs of the favorites can be placed. */
    val area = FavoritesArea(width, origin, widgets.bottom + 6f, labelHeight, hand)

    fun favorites(count: Int, arcs: HomeArcs = this.arcs) =
        FavoritesLayout.compute(count, width, origin, widgets.bottom + 6f, labelHeight, hand, arcs)

    /** The space above the wedge holds the editing panel and the destination of the moves to the upper level. */
    val folderTop = topInset + 12f + 160f + 40f

    fun folderWedge(count: Int) =
        FolderWedgeLayout.compute(count, width, origin, folderTop, bottom, labelHeight, hand, arcs, area.widest)

    fun viewport(): FlowViewport {
        val icon = (width * 0.128f).coerceIn(42f, 56f)
        return FlowViewport(
            width = width,
            top = topInset + 84f,
            origin = origin,
            hand = hand,
            iconSize = icon,
            nodeHeight = icon + 7f + labelHeight,
        )
    }

    fun profile(stored: GestureProfile?, density: Float): GestureProfile =
        stored?.adaptedTo(width, height, density) ?: GestureProfile.default(width, height, density)

    fun inDrawerZone(point: Offset) = abs(point.x - width / 2f) < width * 0.17f && point.y > bottom - 80f
}
