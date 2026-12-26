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
    fun `replacing with an app of the same level is refused`() {
        val (a, b) = listOf("a", "b").map(::app)
        assertNull(editor.apply(listOf(a, b), emptyList(), NodeEdit.Replace(a.key, b)))
    }
}
