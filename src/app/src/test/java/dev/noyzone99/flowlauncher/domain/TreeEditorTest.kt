package dev.noyzone99.flowlauncher.domain

import dev.noyzone99.flowlauncher.domain.editor.NodeEdit
import dev.noyzone99.flowlauncher.domain.editor.TreeEditor
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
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
        val five = List(5) { app("app$it") }
        val add = NodeEdit.Add(listOf(app("new")))
        assertNull(editor.apply(five + app("last"), emptyList(), add))
        assertEquals(five + app("new"), editor.apply(five + gone, emptyList(), add))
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
    fun `raising goes up one level and swaps when it is full`() {
        val inner = Folder("in", "In", listOf(app("x"), app("y")))
        val roots = listOf(Folder("out", "Out", listOf(app("a"), inner)))
        val raised = editor.apply(roots, listOf("out", "in"), NodeEdit.Raise(app("x").key))
        assertEquals(listOf(Folder("out", "Out", listOf(app("a"), inner.copy(children = listOf(app("y"))), app("x")))), raised)

        val full = listOf(Folder("out", "Out", List(5) { app("a$it") } + inner))
        assertNull(editor.apply(full, listOf("out", "in"), NodeEdit.Raise(app("x").key)))
        val swapped = editor.apply(full, listOf("out", "in"), NodeEdit.Raise(app("x").key, app("a0").key))
        val children = (swapped!!.single() as Folder).children
        assertEquals(app("x"), children.first())
        assertEquals(listOf(app("a0"), app("y")), (children.last() as Folder).children)
        assertNull(editor.apply(roots, emptyList(), NodeEdit.Raise(app("a").key)))
    }

    @Test
    fun `the last app raised takes the place of its folder`() {
        val roots = List(5) { app("a$it") } + Folder("in", "In", listOf(app("x")))
        assertEquals(List(5) { app("a$it") } + app("x"), editor.apply(roots, listOf("in"), NodeEdit.Raise(app("x").key)))
    }

    @Test
    fun `replacing with an app of the same level is refused`() {
        val (a, b) = listOf("a", "b").map(::app)
        assertNull(editor.apply(listOf(a, b), emptyList(), NodeEdit.Replace(a.key, b)))
    }
}
