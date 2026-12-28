package dev.noyzone99.flowlauncher.data

import android.content.Context
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.editor.NodeEdit
import dev.noyzone99.flowlauncher.domain.editor.TreeEditor
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.LauncherConfig
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import dev.noyzone99.flowlauncher.domain.model.TreeLimits
import java.util.UUID

/** The two independent structures that can be customized. */
enum class LauncherTree {
    Home,
    Flow;

    fun limits(config: LauncherConfig): TreeLimits = when (this) {
        Home -> TreeLimits.Home
        Flow -> if (config.preferences.wideFlow) TreeLimits.WideFlow else TreeLimits.Flow
    }

    fun roots(config: LauncherConfig): List<LauncherNode> = when (this) {
        Home -> config.home.favorites
        Flow -> config.flow
    }

    fun withRoots(config: LauncherConfig, roots: List<LauncherNode>): LauncherConfig = when (this) {
        Home -> config.copy(home = config.home.copy(favorites = roots))
        Flow -> config.copy(flow = roots)
    }
}

/** Atomic changes to the trees, shared by the Home and the settings. */
class TreeRepository(private val context: Context, private val store: ConfigStore, private val catalog: AppCatalog) {
    private val isAvailable = { key: AppKey -> catalog.catalog.value?.contains(key) != false }

    /** Returns false when the operation is not allowed, leaving the configuration untouched. */
    fun apply(tree: LauncherTree, path: List<String>, edit: NodeEdit): Boolean {
        val name = context.getString(if (tree == LauncherTree.Home) R.string.new_folder else R.string.new_branch)
        val config = store.config.value ?: return false
        val editor = TreeEditor(tree.limits(config), isAvailable) { Folder(UUID.randomUUID().toString(), name, it) }
        val roots = editor.apply(tree.roots(config), path, edit) ?: return false
        store.update { current ->
            val updated = tree.withRoots(current, roots)
            if (tree == LauncherTree.Home) updated.withParkedFolders(current, edit) else updated
        }
        return true
    }

    fun rename(tree: LauncherTree, path: List<String>, name: String) =
        store.update { tree.withRoots(it, NodeTree.rename(tree.roots(it), path, name)) }

    /** Restores a tree as it was before an edit that the user has undone. */
    fun restore(tree: LauncherTree, snapshot: LauncherConfig) = store.update { current ->
        val restored = tree.withRoots(current, tree.roots(snapshot))
        if (tree == LauncherTree.Home) {
            restored.copy(home = restored.home.copy(parkedFolders = snapshot.home.parkedFolders))
        } else {
            restored
        }
    }

    /** A folder removed from the Home stays available in the picker, with its contents. */
    private fun LauncherConfig.withParkedFolders(before: LauncherConfig, edit: NodeEdit): LauncherConfig {
        val key = (edit as? NodeEdit.Remove)?.key ?: (edit as? NodeEdit.Replace)?.key
        val removed = before.home.favorites.firstOrNull { it.key == key } as? Folder
        val present = home.favorites.map { it.key }.toSet()
        val parked = (home.parkedFolders + listOfNotNull(removed?.takeIf { it.children.isNotEmpty() }))
            .filter { it.key !in present }
            .distinctBy { it.key }
        return copy(home = home.copy(parkedFolders = parked))
    }
}
