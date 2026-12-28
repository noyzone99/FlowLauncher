package dev.noyzone99.flowlauncher.domain

import dev.noyzone99.flowlauncher.domain.editor.NodeEdit
import dev.noyzone99.flowlauncher.domain.editor.TreeEditor
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.MAX_FLOW_SIBLINGS
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import dev.noyzone99.flowlauncher.domain.model.TreeLimits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TreeEditorTest {
    private fun app(name: String) = AppShortcut(AppKey("$name/.Main#0"))
    private val gone = app("gone")
    private val editor = TreeEditor(TreeLimits.Flow, { it != gone.app }) { Folder("new", "Folder", it) }

    @Test
    fun `reordering keeps hidden apps in place`() {
        val (a, b, c) = listOf("a", "b", "c").map(::app)
        val result = editor.apply(listOf(a, gone, b, c), emptyList(), NodeEdit.Reorder(listOf(c.key, a.key, b.key)))
        assertEquals(listOf(c, gone, a, b), result)
    }

    @Test
    fun `a full level refuses a new app but reuses the slot of a missing one`() {
        val almost = List(MAX_FLOW_SIBLINGS - 1) { app("app$it") }
        val add = NodeEdit.Add(listOf(app("new")))
        assertNull(editor.apply(almost + app("last"), emptyList(), add))
        assertEquals(almost + app("new"), editor.apply(almost + gone, emptyList(), add))
    }

    @Test
    fun `merging two apps creates a folder in the position of the target`() {
        val (a, b, c) = listOf("a", "b", "c").map(::app)
        val result = editor.apply(listOf(a, b, c), emptyList(), NodeEdit.Merge(a.key, c.key))
        assertEquals(listOf(b, Folder("new", "Folder", listOf(c, a))), result)
    }

    @Test
    fun `an app goes into a new folder that takes its place`() {
        val (a, b, c) = listOf("a", "b", "c").map(::app)
        val result = editor.apply(listOf(a, b, c), emptyList(), NodeEdit.Wrap(b.key))
        assertEquals(listOf(a, Folder("new", "Folder", listOf(b)), c), result)
        assertNull(editor.apply(result!!, emptyList(), NodeEdit.Wrap("folder:new")))
    }

    @Test
    fun `an app can only go into the folders of its level with room`() {
        val full = Folder("full", "Full", List(MAX_FLOW_SIBLINGS) { app("app$it") })
        val free = Folder("free", "Free", listOf(app("b")))
        val level = listOf(app("a"), full, app("c"), free)
        assertEquals(listOf(free), NodeTree.hosts(level, app("a").key, MAX_FLOW_SIBLINGS))
        assertEquals(emptyList<Folder>(), NodeTree.hosts(level, app("missing").key, MAX_FLOW_SIBLINGS))
        // Where the app already is, there is nothing to make room for.
        assertEquals(listOf(full, free), NodeTree.hosts(level + app("app0"), app("app0").key, MAX_FLOW_SIBLINGS))
    }

    @Test
    fun `raising goes up one level and swaps when it is full`() {
        val inner = Folder("in", "In", listOf(app("x"), app("y")))
        val roots = listOf(Folder("out", "Out", listOf(app("a"), inner)))
        val raised = editor.apply(roots, listOf("out", "in"), NodeEdit.Raise(app("x").key))
        assertEquals(listOf(Folder("out", "Out", listOf(app("a"), inner.copy(children = listOf(app("y"))), app("x")))), raised)

        val full = listOf(Folder("out", "Out", List(MAX_FLOW_SIBLINGS - 1) { app("a$it") } + inner))
        assertNull(editor.apply(full, listOf("out", "in"), NodeEdit.Raise(app("x").key)))
        val swapped = editor.apply(full, listOf("out", "in"), NodeEdit.Raise(app("x").key, app("a0").key))
        val children = (swapped!!.single() as Folder).children
        assertEquals(app("x"), children.first())
        assertEquals(listOf(app("a0"), app("y")), (children.last() as Folder).children)
        assertNull(editor.apply(roots, emptyList(), NodeEdit.Raise(app("a").key)))
    }

    @Test
    fun `the last app raised takes the place of its folder`() {
        val roots = List(MAX_FLOW_SIBLINGS - 1) { app("a$it") } + Folder("in", "In", listOf(app("x")))
        assertEquals(List(MAX_FLOW_SIBLINGS - 1) { app("a$it") } + app("x"), editor.apply(roots, listOf("in"), NodeEdit.Raise(app("x").key)))
    }

    @Test
    fun `replacing with an app of the same level is refused`() {
        val (a, b) = listOf("a", "b").map(::app)
        assertNull(editor.apply(listOf(a, b), emptyList(), NodeEdit.Replace(a.key, b)))
    }
}
