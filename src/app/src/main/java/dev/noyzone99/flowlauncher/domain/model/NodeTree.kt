package dev.noyzone99.flowlauncher.domain.model

const val MAX_FAVORITES = 8
const val MAX_FLOW_SIBLINGS = 10
const val MAX_RECENTS = 5
const val MAX_FOLDER_NAME = 24

/** Capacity of a tree. A folder of the Home holds as much as the Home itself, and every Flow level the same. */
data class TreeLimits(val root: Int, val nested: Int) {
    fun at(depth: Int) = if (depth == 0) root else nested

    companion object {
        val Home = TreeLimits(root = MAX_FAVORITES, nested = MAX_FAVORITES)
        val Flow = TreeLimits(root = MAX_FLOW_SIBLINGS, nested = MAX_FLOW_SIBLINGS)
    }
}

/** Pure operations on immutable trees. Invalid requests return null and leave the input untouched. */
object NodeTree {

    fun childrenAt(roots: List<LauncherNode>, path: List<String>): List<LauncherNode>? {
        var level = roots
        for (id in path) level = level.folder(id)?.children ?: return null
        return level
    }

    /** Folders crossed by [path], stopping at the first one that no longer exists. */
    fun foldersOn(roots: List<LauncherNode>, path: List<String>): List<Folder> {
        val result = mutableListOf<Folder>()
        var level = roots
        for (id in path) {
            val folder = level.folder(id) ?: break
            result += folder
            level = folder.children
        }
        return result
    }

    fun update(
        roots: List<LauncherNode>,
        path: List<String>,
        transform: (List<LauncherNode>) -> List<LauncherNode>,
    ): List<LauncherNode> {
        if (path.isEmpty()) return transform(roots)
        return roots.map { node ->
            if (node is Folder && node.id == path.first()) {
                node.copy(children = update(node.children, path.drop(1), transform))
            } else {
                node
            }
        }
    }

    fun rename(roots: List<LauncherNode>, path: List<String>, name: String): List<LauncherNode> {
        val clean = name.trim().take(MAX_FOLDER_NAME)
        val id = path.lastOrNull() ?: return roots
        if (clean.isEmpty()) return roots
        return update(roots, path.dropLast(1)) { level ->
            level.map { if (it is Folder && it.id == id) it.copy(name = clean) else it }
        }
    }

    fun move(level: List<LauncherNode>, from: Int, to: Int): List<LauncherNode>? {
        if (from == to || from !in level.indices || to !in level.indices) return null
        return level.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun add(level: List<LauncherNode>, node: LauncherNode, limit: Int): List<LauncherNode>? = when {
        level.any { it.key == node.key } -> null
        level.size >= limit -> null
        else -> level + node
    }

    /** App on app and anything on a folder can merge; a folder on an app only reorders. */
    fun canMerge(level: List<LauncherNode>, from: Int, to: Int, nestedLimit: Int): Boolean {
        val source = level.getOrNull(from) ?: return false
        val target = level.getOrNull(to) ?: return false
        if (from == to) return false
        return when (target) {
            is Folder -> target.children.any { it.key == source.key } || target.children.size < nestedLimit
            is AppShortcut -> source is AppShortcut
        }
    }

    /** Folders of the level where an app can be put. */
    fun hosts(level: List<LauncherNode>, key: String, nestedLimit: Int): List<Folder> {
        val from = level.indexOfFirst { it.key == key }
        return level.filterIndexed { to, _ -> canMerge(level, from, to, nestedLimit) }.filterIsInstance<Folder>()
    }

    fun merge(
        level: List<LauncherNode>,
        from: Int,
        to: Int,
        nestedLimit: Int,
        newFolder: (List<LauncherNode>) -> Folder,
    ): List<LauncherNode>? {
        if (!canMerge(level, from, to, nestedLimit)) return null
        val source = level[from]
        val merged = when (val target = level[to]) {
            is Folder ->
                if (target.children.any { it.key == source.key }) target
                else target.copy(children = target.children + source)
            is AppShortcut -> newFolder(listOf(target, source))
        }
        return level.toMutableList().apply {
            this[to] = merged
            removeAt(from)
        }
    }

    fun canMoveOut(roots: List<LauncherNode>, path: List<String>, index: Int, limits: TreeLimits): Boolean {
        if (path.isEmpty()) return false
        val item = childrenAt(roots, path)?.getOrNull(index) ?: return false
        val parent = childrenAt(roots, path.dropLast(1)) ?: return false
        return parent.any { it.key == item.key } || parent.size < limits.at(path.size - 1) || emptied(roots, path, item.key) < path.size
    }

    /**
     * Level of the outermost folder on [path] left without anything available once [key] goes away,
     * or the size of [path] when they all keep something.
     */
    private fun emptied(roots: List<LauncherNode>, path: List<String>, key: String, isAvailable: (AppKey) -> Boolean = { true }): Int {
        var first = path.size
        var leaving = key
        for (folder in foldersOn(roots, path).asReversed()) {
            if (visible(folder.children.filter { it.key != leaving }, isAvailable).isNotEmpty()) break
            leaving = folder.key
            first--
        }
        return first
    }

    /** Whether the first folder on [path] would be empty without [key], which can then take its place. */
    fun leavesNothing(roots: List<LauncherNode>, path: List<String>, key: String) = path.isNotEmpty() && emptied(roots, path, key) == 0

    /** Puts [item] in the place of a folder, unless the level already has it. */
    private fun List<LauncherNode>.replaceFolder(id: String, item: LauncherNode): List<LauncherNode> =
        if (any { it.key == item.key }) filterNot { it is Folder && it.id == id } else map { if (it is Folder && it.id == id) item else it }

    /**
     * Moves an element one level up. A duplicate shortcut in the parent simply absorbs it, and a
     * folder that would be left empty gives its place to the element.
     */
    fun moveOut(
        roots: List<LauncherNode>,
        path: List<String>,
        index: Int,
        limits: TreeLimits,
        isAvailable: (AppKey) -> Boolean = { true },
    ): List<LauncherNode>? {
        val item = childrenAt(roots, path)?.getOrNull(index) ?: return null
        if (path.isEmpty()) return null
        if (emptied(roots, path, item.key, isAvailable) < path.size) {
            return update(roots, path.dropLast(1)) { it.replaceFolder(path.last(), item) }
        }
        if (!canMoveOut(roots, path, index, limits)) return null
        val without = update(roots, path) { it.filterIndexed { i, _ -> i != index } }
        return update(without, path.dropLast(1)) { parent ->
            if (parent.any { it.key == item.key }) parent else parent + item
        }
    }

    /**
     * Takes an element from any depth straight to the first level. When there is no room, [swap] is
     * the element of the first level that leaves its place to it and goes where it was. Folders do
     * not stay empty: one of the first level gives its place to the element, the others go away.
     */
    fun extract(
        roots: List<LauncherNode>,
        path: List<String>,
        key: String,
        limits: TreeLimits,
        swap: String?,
        isAvailable: (AppKey) -> Boolean = { true },
    ): List<LauncherNode>? {
        if (path.isEmpty()) return null
        val item = childrenAt(roots, path)?.firstOrNull { it.key == key } ?: return null
        val present = roots.any { it.key == key }
        if (present || swap == null) {
            val empty = emptied(roots, path, key, isAvailable)
            if (empty == 0) return roots.replaceFolder(path.first(), item)
            if (!present && roots.size >= limits.root) return null
            val gone = if (empty < path.size) foldersOn(roots, path)[empty].key else key
            val without = update(roots, path.take(empty)) { level -> level.filter { it.key != gone } }
            return if (present) without else without + item
        }
        val leaving = roots.firstOrNull { it.key == swap }?.takeIf { it !is Folder || it.id != path.first() } ?: return null
        return update(roots, path) { level ->
            if (level.any { it.key == swap }) level.filter { it.key != key } else level.map { if (it.key == key) leaving else it }
        }.map { if (it.key == swap) item else it }
    }

    /** Puts an app alone in a new folder, in the same place. */
    fun wrap(level: List<LauncherNode>, key: String, newFolder: (List<LauncherNode>) -> Folder): List<LauncherNode>? =
        if (level.none { it is AppShortcut && it.key == key }) null
        else level.map { if (it.key == key) newFolder(listOf(it)) else it }

    /** Hides unavailable apps while preserving the stored structure around them. */
    fun visible(level: List<LauncherNode>, isAvailable: (AppKey) -> Boolean): List<LauncherNode> =
        level.mapNotNull { node ->
            when (node) {
                is AppShortcut -> node.takeIf { isAvailable(it.app) }
                is Folder -> node.copy(children = visible(node.children, isAvailable))
            }
        }

    /**
     * Repairs a stored tree: capacity, duplicated siblings, blank names and repeated folder ids. What
     * no longer fits in a folder goes to a folder inside it, so nothing is lost.
     */
    fun sanitize(roots: List<LauncherNode>, limits: TreeLimits, fallbackName: String = "Folder"): List<LauncherNode> {
        val usedIds = mutableSetOf<String>()

        fun clean(level: List<LauncherNode>, depth: Int): List<LauncherNode> {
            val keys = mutableSetOf<String>()
            return level.mapNotNull { node ->
                when (node) {
                    is AppShortcut -> node.takeIf { keys.add(it.key) }
                    is Folder ->
                        if (node.id.isBlank() || !usedIds.add(node.id)) {
                            null
                        } else {
                            val name = node.name.trim().take(MAX_FOLDER_NAME).ifEmpty { fallbackName }
                            val limit = limits.at(depth + 1)
                            val children = if (node.children.size <= limit) {
                                node.children
                            } else {
                                node.children.take(limit - 1) + Folder("${node.id}+", name, node.children.drop(limit - 1))
                            }
                            node.copy(name = name, children = clean(children, depth + 1))
                        }
                }
            }.take(limits.at(depth))
        }
        return clean(roots, 0)
    }

    fun List<LauncherNode>.folder(id: String): Folder? =
        firstNotNullOfOrNull { node -> (node as? Folder)?.takeIf { it.id == id } }
}
