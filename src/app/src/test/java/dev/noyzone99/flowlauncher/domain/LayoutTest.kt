package dev.noyzone99.flowlauncher.domain

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import dev.noyzone99.flowlauncher.domain.editor.DropTargets
import dev.noyzone99.flowlauncher.domain.layout.FavoritesArea
import dev.noyzone99.flowlauncher.domain.layout.FavoritesLayout
import dev.noyzone99.flowlauncher.domain.layout.FlowScene
import dev.noyzone99.flowlauncher.domain.layout.FlowViewport
import dev.noyzone99.flowlauncher.domain.layout.FolderWedgeLayout
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.HomeArcs
import dev.noyzone99.flowlauncher.domain.model.MAX_FAVORITES
import dev.noyzone99.flowlauncher.domain.widget.ResizeEdge
import dev.noyzone99.flowlauncher.domain.widget.WidgetGrid
import dev.noyzone99.flowlauncher.domain.widget.WidgetPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutTest {
    private val displays = listOf(360f to 740f, 384f to 832f, 407f to 890f, 412f to 915f, 448f to 997f)
    private fun app(name: String) = AppShortcut(AppKey("$name/Main#0"))
    private fun folder(id: String, vararg extra: Folder) =
        Folder(id, id, List(6 - extra.size) { app("$id$it") } + extra)

    private fun assertApart(rects: List<Rect>, message: String) {
        rects.forEachIndexed { i, a ->
            rects.drop(i + 1).forEachIndexed { j, b ->
                assertTrue("$message: $i and ${i + j + 1} overlap", !a.overlaps(b))
            }
        }
    }

    @Test
    fun favoritesNeverCollide() {
        for ((width, height) in displays) for (hand in Hand.entries) for (count in 1..8) {
            val origin = Offset(if (hand == Hand.Right) width - 38f else 38f, height - 24f - 46f)
            val layout = FavoritesLayout.compute(count, width, origin, height * 0.56f, 16f, hand)
            val message = "$count on ${width}x$height $hand"
            val icons = layout.centers.map {
                Rect(it - Offset(layout.iconSize / 2, layout.itemSize.height / 2), Size(layout.iconSize, layout.itemSize.height))
            }
            assertEquals(count, layout.centers.size)
            assertApart(icons, message)
            assertTrue(message, layout.top >= height * 0.56f - 1f)
            assertTrue(message, icons.all { it.left >= 0 && it.right <= width && it.bottom <= height })
            assertTrue(message, layout.centers.all { (it - origin).getDistance() > 70f })
        }
    }

    @Test
    fun flowIconsStayApartAtEveryDepth() {
        val roots = listOf(folder("a", folder("b", folder("c")))) + List(5) { folder("r$it") }
        for ((width, height) in displays) for (hand in Hand.entries) for (depth in 0..3) {
            val viewport = FlowViewport(width, 110f, Offset(if (hand == Hand.Right) width - 38f else 38f, height - 70f), hand, 46f, 68f)
            val scene = FlowScene.build(roots, listOf("a", "b", "c").take(depth), viewport)
            val shown = scene.nodes.map { it to scene.place(it, 1f, 1f) }.filter { it.second.alpha > 0.01f }
            shown.forEachIndexed { i, (_, a) ->
                shown.drop(i + 1).forEach { (node, b) ->
                    val distance = (a.center - b.center).getDistance()
                    assertTrue("depth $depth on ${width}x$height $hand: ${node.key}", distance > 46f * (a.scale + b.scale) / 2f)
                }
            }
            assertTrue(shown.all { (_, it) -> it.center.x - 23f >= 0 && it.center.x + 23f <= width && it.center.y >= 140f })
        }
    }

    @Test
    fun theSeedNeverHasMoreThanSixTips() {
        for (hand in Hand.entries) {
            assertEquals(listOf(1, 2, 3, 4, 5, 6, 4, 4, 5, 5), (1..10).map { FlowScene.seedOffsets(it, hand).distinct().size })
        }
    }

    @Test
    fun aFullFlowKeepsItsLabelsApart() {
        fun wide(id: String, vararg extra: Folder) = Folder(id, id, List(10 - extra.size) { app("$id$it") } + extra)
        val roots = listOf(wide("a", wide("b"))) + List(9) { folder("r$it") }
        for ((width, height) in displays) for (hand in Hand.entries) for (depth in 0..2) for (count in 7..10) {
            val icon = (width * 0.128f).coerceIn(42f, 56f)
            val viewport = FlowViewport(width, 120f, Offset(if (hand == Hand.Right) width - 36f else 36f, height - 58f), hand, icon, icon + 24f)
            val scene = FlowScene.build(roots.take(count), listOf("a", "b").take(depth), viewport)
            val name = "$count at depth $depth on ${width}x$height $hand"
            assertApart(scene.nodes.filter { it.depth == depth }.map { Rect(it.center - Offset(it.width / 2 - 2f, icon / 2 + 11f), Size(it.width - 4f, icon + 22f)) }, name)
            assertTrue(name, scene.nodes.all { it.width >= icon + 10f })
            assertTrue(name, scene.nodes.all { it.center.x - icon / 2 >= 0f && it.center.x + icon / 2 <= width && it.center.y >= 120f })
            val siblings = scene.nodes.filter { it.depth == depth }.sortedBy { it.index }
            assertTrue(name, siblings.zipWithNext().all { (a, b) -> b.center.x > a.center.x })
        }
    }

    @Test
    fun dominantSideHoldsTheHighestItem() {
        val viewport = FlowViewport(412f, 110f, Offset(374f, 845f), Hand.Right, 46f, 68f)
        val right = FlowScene.build(List(6) { app("$it") }, emptyList(), viewport).nodes.map { it.center }
        assertTrue(right.zipWithNext().all { (a, b) -> b.x > a.x && b.y < a.y })
        val left = FlowScene.build(List(6) { app("$it") }, emptyList(), viewport.copy(origin = Offset(38f, 845f), hand = Hand.Left))
            .nodes.map { it.center }
        assertTrue(left.zipWithNext().all { (a, b) -> b.x > a.x && b.y > a.y })
    }

    @Test
    fun iconCoreMergesAndGapsReorder() {
        val slots = List(3) { Rect(Offset(it * 100f, 0f), Size(50f, 50f)) }
        val icons = mapOf(1 to slots[1], 2 to slots[2])
        assertEquals(1, DropTargets.mergeTarget(Offset(125f, 25f), icons))
        assertEquals(1, DropTargets.mergeTarget(Offset(105f, 25f), icons))
        assertNull(DropTargets.mergeTarget(Offset(90f, 25f), icons))
        val zones = DropTargets.insertionZones(slots, listOf(0, 1, 2), 0, Rect(-50f, -50f, 350f, 100f))
        assertEquals(1, DropTargets.insertionTarget(Offset(175f, 25f), zones, icons))
        assertNull(DropTargets.insertionTarget(Offset(125f, 25f), zones, icons))
        assertEquals(listOf(1, 0, 2), DropTargets.projectedOrder(3, 0, 1))
    }

    private fun area(width: Float, height: Float, label: Float, hand: Hand) =
        FavoritesArea(width, origin(width, height, hand), height * 0.5f, label, hand)

    private fun origin(width: Float, height: Float, hand: Hand) =
        Offset(if (hand == Hand.Right) width - 36f else 36f, height - 24f - 34f)

    @Test
    fun everyArcTheUserCanChooseHoldsAFullHome() {
        for ((width, height) in displays) for (hand in Hand.entries) for (label in listOf(17f, 26f)) {
            val area = area(width, height, label, hand)
            for (outer in listOf(area.outerRange.start, (area.outerRange.start + 1f) / 2, 1f)) {
                val inner = area.innerRange(outer)!!
                for (arcs in listOf(HomeArcs(inner.start, outer), HomeArcs(inner.endInclusive, outer))) {
                    val message = "$arcs on ${width}x$height $hand"
                    assertTrue(message, arcs.isValid)
                    val layout = FavoritesLayout.compute(MAX_FAVORITES, width, origin(width, height, hand), height * 0.5f, label, hand, arcs)
                    val icons = layout.centers.map { Rect(it - Offset(layout.iconSize / 2, layout.itemSize.height / 2), Size(layout.iconSize, layout.itemSize.height)) }
                    assertApart(icons, message)
                    assertTrue(message, icons.all { it.left >= 0f && it.right <= width })
                    assertTrue(message, layout.top >= height * 0.5f)
                }
            }
        }
    }

    @Test
    fun arcsStayWithinTheDisplayAndInOrder() {
        val area = area(407f, 890f, 17f, Hand.Right)
        for (asked in listOf(HomeArcs(0.9f, 0.5f), HomeArcs(0.1f, 3f), HomeArcs(0f, 0f), HomeArcs(2f, 1f))) {
            val arcs = area.nearest(asked)
            assertTrue("$asked became $arcs", arcs.isValid && arcs.outer in area.outerRange && arcs.inner in area.innerRange(arcs.outer)!!)
        }
        assertEquals(HomeArcs(), area.nearest(HomeArcs()))
    }

    @Test
    fun folderWedgeHoldsEveryItem() {
        for ((width, height) in displays) for (hand in Hand.entries) for (label in listOf(17f, 26f)) {
            val area = area(width, height, label, hand)
            val closest = area.nearest(HomeArcs(0.3f, 0.3f))
            for (arcs in listOf(HomeArcs(), closest, area.nearest(HomeArcs(0.2f, 1f)))) for (count in 0..MAX_FAVORITES) {
                val bottom = height - 24f
                val wedge = FolderWedgeLayout.compute(count, width, origin(width, height, hand), 264f, bottom, label, hand, arcs, area.widest)
                val name = "$count with $arcs on ${width}x$height $hand"
                val margin = FolderWedgeLayout.MARGIN - 0.1f
                assertTrue(name, wedge.bounds.left >= margin && wedge.bounds.right <= width - margin)
                assertTrue(name, wedge.bounds.top >= 263.9f && wedge.bounds.bottom <= bottom - margin)
                assertEquals(name, count, wedge.centers.size)
                val icons = wedge.centers.map { Rect(it - Offset(wedge.iconSize / 2, wedge.itemSize.height / 2), Size(wedge.iconSize, wedge.itemSize.height)) }
                assertApart(icons, name)
                for (icon in icons) {
                    assertTrue(name, listOf(icon.topLeft, icon.topRight).all { it in wedge })
                    assertTrue(name, icon.bottom <= wedge.bounds.bottom - FolderWedgeLayout.STRIP)
                }
                // Towards the center of the screen, beyond the long side.
                assertTrue(name, Offset(if (hand == Hand.Right) wedge.bounds.left else wedge.bounds.right, wedge.bounds.top) !in wedge)
            }
        }
    }

    @Test
    fun draggingNearTheEndsScrollsTheContents() {
        assertEquals(0f, DropTargets.edgePush(500f, 0f, 1000f, 100f), 0f)
        assertEquals(0.5f, DropTargets.edgePush(950f, 0f, 1000f, 100f), 1e-4f)
        assertEquals(-1f, DropTargets.edgePush(-40f, 0f, 1000f, 100f), 0f)
        assertEquals(1f, DropTargets.edgePush(1200f, 0f, 1000f, 100f), 0f)
        // In a short area the middle never scrolls.
        assertEquals(0f, DropTargets.edgePush(75f, 0f, 150f, 100f), 0f)
    }

    @Test
    fun widgetsMakeRoomWithoutOverlapping() {
        val a = WidgetPlacement("a", 0, 2, 2, 2)
        val b = WidgetPlacement("b", 2, 2, 2, 2)
        val list = listOf(WidgetGrid.clock, a, b)
        val moved = WidgetGrid.place(list, a.copy(x = 2))!!
        assertEquals(listOf("clock", "a", "b"), moved.map { it.id })
        assertTrue(moved.none { x -> moved.any { it !== x && it.overlaps(x) } })
        assertEquals(WidgetGrid.clock, moved.first())
        assertNull(WidgetGrid.place(list, a.copy(x = 3)))
    }

    @Test
    fun fullGridRejectsNewWidgets() {
        val big = WidgetPlacement("big", 0, 2, 4, 3)
        assertNull(WidgetGrid.add(listOf(WidgetGrid.clock, big), WidgetPlacement("x", 0, 0, 1, 1)))
        assertNotNull(WidgetGrid.add(listOf(WidgetGrid.clock), WidgetPlacement("x", 0, 0, 4, 4, minW = 2, minH = 2)))
        assertEquals(1, WidgetGrid.sanitize(listOf(WidgetGrid.clock, WidgetGrid.clock.copy(id = "copy"))).size)
    }

    @Test
    fun resizeHonoursProviderLimits() {
        val widget = WidgetPlacement("a", 1, 1, 2, 2, minW = 2, maxH = 3)
        assertEquals(2, WidgetGrid.resize(widget, ResizeEdge.Right, -1, 0).w)
        assertEquals(3, WidgetGrid.resize(widget, ResizeEdge.Bottom, 0, 9).h)
        val left = WidgetGrid.resize(widget, ResizeEdge.Left, -3, 0)
        assertEquals(0 to 3, left.x to left.w)
    }
}
