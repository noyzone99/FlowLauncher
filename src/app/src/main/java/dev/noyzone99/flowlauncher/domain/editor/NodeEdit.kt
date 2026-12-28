package dev.noyzone99.flowlauncher.domain.editor

import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import dev.noyzone99.flowlauncher.domain.model.TreeLimits

/**
 * Single operation confirmed by an editor on one level. Elements are identified by key because
 * the editor shows only the available apps, while the stored level may contain others.
 */
sealed interface NodeEdit {
    data class Reorder(val keys: List<String>) : NodeEdit
    data class Merge(val source: String, val target: String) : NodeEdit
    data class MoveOut(val key: String) : NodeEdit
    data class Remove(val key: String) : NodeEdit
    data class Add(val nodes: List<LauncherNode>) : NodeEdit
    /** Puts an app in a new folder that takes its place. */
    data class Wrap(val key: String) : NodeEdit

    /** Takes an element of a folder to the first level, in place of [swap] when it is full. */
    data class Extract(val key: String, val swap: String? = null) : NodeEdit

    /** Like [Extract], but only to the level above. */
    data class Raise(val key: String, val swap: String? = null) : NodeEdit
    data class Replace(val key: String, val node: LauncherNode) : NodeEdit
}

/** Applies [NodeEdit]s to a tree. Every invalid operation returns null and nothing is lost. */
class TreeEditor(
    private val limits: TreeLimits,
    private val isAvailable: (AppKey) -> Boolean = { true },
    private val newFolder: (List<LauncherNode>) -> Folder,
) {
    fun apply(roots: List<LauncherNode>, path: List<String>, edit: NodeEdit): List<LauncherNode>? {
        val level = NodeTree.childrenAt(roots, path) ?: return null
        val limit = limits.at(path.size)
        val edited = when (edit) {
            is NodeEdit.Reorder -> reorder(level, edit.keys)
            is NodeEdit.Merge ->
                NodeTree.merge(level, level.indexOfKey(edit.source), level.indexOfKey(edit.target), limits.nested, newFolder)
            is NodeEdit.MoveOut -> return NodeTree.moveOut(roots, path, level.indexOfKey(edit.key), limits, isAvailable)
            is NodeEdit.Extract -> return extract(roots, path, edit.key, limits, edit.swap)
            is NodeEdit.Raise -> {
                val above = path.dropLast(1)
                val parent = NodeTree.childrenAt(roots, above) ?: return null
                val raised = extract(parent, path.takeLast(1), edit.key, limits.copy(root = limits.at(above.size)), edit.swap) ?: return null
                return NodeTree.update(roots, above) { raised }
            }
            is NodeEdit.Wrap -> NodeTree.wrap(level, edit.key, newFolder)
            is NodeEdit.Remove -> level.filter { it.key != edit.key }.takeIf { it.size < level.size }
            is NodeEdit.Add -> edit.nodes.fold(level as List<LauncherNode>?) { current, node ->
                current?.let { NodeTree.add(it.withRoom(limit), node, limit) }
            }
            is NodeEdit.Replace -> level.takeIf { it.none { node -> node.key == edit.node.key } }
                ?.map { if (it.key == edit.key) edit.node else it }
        } ?: return null
        return NodeTree.update(roots, path) { edited }
    }

    private fun extract(roots: List<LauncherNode>, path: List<String>, key: String, limits: TreeLimits, swap: String?) =
        NodeTree.extract(roots, path, key, limits, swap, isAvailable)
            ?: NodeTree.extract(roots.withRoom(limits.root), path, key, limits, swap, isAvailable)

    /** Hidden elements keep their place, the visible ones take the new order around them. */
    private fun reorder(level: List<LauncherNode>, keys: List<String>): List<LauncherNode>? {
        val byKey = level.associateBy { it.key }
        val moved = keys.map { byKey[it] ?: return null }.iterator()
        val visible = keys.toSet()
        if (visible.size != keys.size) return null
        return level.map { if (it.key in visible) moved.next() else it }
    }

    /** A shortcut to an app that is gone gives its slot up only when the level is full. */
    private fun List<LauncherNode>.withRoom(limit: Int): List<LauncherNode> {
        if (size < limit) return this
        val stale = firstOrNull { it is AppShortcut && !isAvailable(it.app) } ?: return this
        return this - stale
    }

    private fun List<LauncherNode>.indexOfKey(key: String) = indexOfFirst { it.key == key }
}
