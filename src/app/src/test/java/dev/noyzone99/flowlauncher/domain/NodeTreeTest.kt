package dev.noyzone99.flowlauncher.domain

import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.LauncherConfig
import dev.noyzone99.flowlauncher.domain.model.MAX_FLOW_SIBLINGS
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import dev.noyzone99.flowlauncher.domain.model.TreeLimits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeTreeTest {
    private fun app(name: String) = AppShortcut(AppKey("$name/Main#0"))
    private fun apps(count: Int) = List(count) { app("app$it") }
    private fun folder(id: String, vararg children: dev.noyzone99.flowlauncher.domain.model.LauncherNode) =
        Folder(id, id, children.toList())

    @Test
    fun mergingTwoAppsCreatesAFolderInPlaceOfTheTarget() {
        val result = NodeTree.merge(listOf(app("a"), app("b"), app("c")), 0, 2, 6) { Folder("new", "New", it) }!!
        assertEquals(listOf(app("b"), folder("new").copy(name = "New", children = listOf(app("c"), app("a")))), result)
    }

    @Test
    fun foldersNestWithoutFlatteningAndNeverWrapApps() {
        val level = listOf(folder("a", app("x")), folder("b"), app("c"))
        val nested = NodeTree.merge(level, 0, 1, 6) { error("unexpected") }!!
        assertEquals(folder("b", folder("a", app("x"))), nested.first())
        assertFalse(NodeTree.canMerge(level, 0, 2, 6))
    }

    @Test
    fun fullFoldersRejectNewItemsButAbsorbDuplicates() {
        val full = Folder("f", "f", apps(MAX_FLOW_SIBLINGS))
        assertFalse(NodeTree.canMerge(listOf(app("new"), full), 0, 1, MAX_FLOW_SIBLINGS))
        val merged = NodeTree.merge(listOf(app("app0"), full), 0, 1, MAX_FLOW_SIBLINGS) { error("unexpected") }
        assertEquals(listOf(full), merged)
        assertNull(NodeTree.add(apps(6), app("new"), 6))
    }

    @Test
    fun movingOutRespectsCapacityAndDuplicates() {
        val roots = listOf(folder("f", app("x"), app("y")), app("y"))
        assertEquals(
            listOf(folder("f", app("y")), app("y"), app("x")),
            NodeTree.moveOut(roots, listOf("f"), 0, TreeLimits.Flow),
        )
        assertEquals(
            listOf(folder("f", app("x")), app("y")),
            NodeTree.moveOut(roots, listOf("f"), 1, TreeLimits.Flow),
        )
        val full = listOf(folder("f", app("x"))) + apps(5)
        assertNull(NodeTree.moveOut(full, listOf("f"), 0, TreeLimits.Flow))
    }

    @Test
    fun updatesReachNestedLevels() {
        val roots = listOf(folder("a", folder("b", app("x"))))
        val renamed = NodeTree.rename(roots, listOf("a", "b"), "  Docs ")
        assertEquals("Docs", NodeTree.foldersOn(renamed, listOf("a", "b")).last().name)
        assertEquals(renamed, NodeTree.rename(renamed, listOf("a", "b"), "  "))
    }

    @Test
    fun sanitizeRestoresInvariants() {
        val broken = apps(9) + app("app0") + folder("f", app("x"), app("x"))
        assertEquals(6, NodeTree.sanitize(broken, TreeLimits.Flow).size)
        val clean = NodeTree.sanitize(listOf(folder("f", app("x"), app("x"), folder("f"))), TreeLimits.Flow)
        assertEquals(listOf(folder("f", app("x"))), clean)
    }

    @Test
    fun recentsAreDistinctAndBounded() {
        var config = LauncherConfig()
        "abcdefa".forEach { config = config.withRecent(AppKey("$it")) }
        assertEquals(listOf("a", "f", "e", "d", "c"), config.recents.map { it.value })
    }

    @Test
    fun hiddenAppsKeepTheStructure() {
        val roots = listOf(folder("f", app("x"), app("y")), app("z"))
        val visible = NodeTree.visible(roots) { it.packageName == "y" }
        assertEquals(listOf(folder("f", app("y"))), visible)
        assertTrue(roots.first() == folder("f", app("x"), app("y")))
    }
}
