package dev.noyzone99.flowlauncher.domain.layout

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import dev.noyzone99.flowlauncher.domain.gesture.FlowHighlight
import dev.noyzone99.flowlauncher.domain.gesture.toRad
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.Hand
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.domain.model.NodeTree
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import androidx.compose.ui.util.lerp as lerpFloat

/** Space available to the Flow, in dp. */
data class FlowViewport(
    val width: Float,
    /** First usable y below the heading. */
    val top: Float,
    /** Center of the Flow origin. */
    val origin: Offset,
    val hand: Hand,
    val iconSize: Float,
    val nodeHeight: Float,
)

data class ScenePlacement(val center: Offset, val scale: Float, val alpha: Float)

enum class EdgeEmphasis { Idle, Path, Highlighted }

/** [alpha] only tells how much of it is there: how strong it looks is up to who draws it. */
data class SceneEdge(val curve: FlowCurve, val emphasis: EdgeEmphasis, val alpha: Float, val dimmed: Float = 0f)

/** Point above an open folder where its branches start, like the origin for the first level. */
data class SceneHub(val center: Offset, val alpha: Float)

data class SceneNode(
    val node: LauncherNode,
    /** Level of the element and its position among siblings; together they match [FlowHighlight]. */
    val depth: Int,
    val index: Int,
    val role: Role,
    val center: Offset,
    /** Width of the element with its label, smaller on the fullest levels. */
    val width: Float = FlowScene.NODE_WIDTH,
) {
    enum class Role {
        /** First level, unfolding from the seed. */
        Root,

        /** Element of the deepest level in the scene. */
        Leaf,

        /** Previous level, leaving room to the one being opened. */
        Outgoing,

        /** Open folder that moves from its arc to the compact position on the trunk. */
        Trunk,

        /** Folder that occupied the trunk before [Trunk]. */
        OutgoingTrunk,
    }

    /** Stable across scenes, so a node keeps its identity while it changes role. */
    val key: String get() = "$depth/${node.key}"
}

/**
 * Geometry of the active path. The scene is built once per path; every frame only interpolates it
 * with `fold` (Home to Flow) and `child` (deepest branch), so all transitions can be reversed.
 */
class FlowScene private constructor(
    private val viewport: FlowViewport,
    /** Tip of the seed that each root comes out of. */
    private val seeds: List<Offset>,
    val nodes: List<SceneNode>,
    private val activeRoot: SceneNode?,
    private val trunk: SceneNode?,
    private val trunkFrom: Offset?,
    private val junction: Offset?,
) {
    fun place(node: SceneNode, fold: Float, child: Float): ScenePlacement {
        val e = easeRoot(fold)
        val q = easeChild(child)
        return when (node.role) {
            SceneNode.Role.Root -> {
                val seed = seeds[node.index]
                val dimmed = activeRoot != null && activeRoot !== node
                val dim = if (!dimmed) 0f else if (trunk == null) q else 1f
                ScenePlacement(
                    center = lerp(viewport.origin + seed, node.center, e),
                    scale = lerpFloat(0.20f, 1f, e) * lerpFloat(1f, 0.88f, dim),
                    alpha = reveal(e) * lerpFloat(1f, 0.55f, dim),
                )
            }
            SceneNode.Role.Leaf -> ScenePlacement(
                center = lerp(branchBase(e, q), node.center, q),
                scale = lerpFloat(0.20f, 1f, q),
                alpha = reveal(q) * reveal(e),
            )
            SceneNode.Role.Outgoing -> ScenePlacement(
                center = node.center,
                scale = lerpFloat(1f, 0.85f, q),
                alpha = (1f - q * 1.6f).coerceIn(0f, 1f) * reveal(e),
            )
            SceneNode.Role.Trunk -> ScenePlacement(
                center = lerp(trunkFrom!!, node.center, q),
                scale = lerpFloat(1f, TRUNK_SCALE, q),
                alpha = reveal(e),
            )
            SceneNode.Role.OutgoingTrunk -> ScenePlacement(
                center = node.center,
                scale = TRUNK_SCALE,
                alpha = (1f - q * 1.6f).coerceIn(0f, 1f) * reveal(e),
            )
        }
    }

    fun edges(fold: Float, child: Float, highlight: FlowHighlight?): List<SceneEdge> {
        val e = easeRoot(fold)
        val q = easeChild(child)
        val half = viewport.nodeHeight / 2f
        val result = mutableListOf<SceneEdge>()

        fun add(start: Offset, end: Offset, emphasis: EdgeEmphasis, alpha: Float, dimmed: Float = 0f, lift: Float = FlowCurve.ROOT_LIFT) {
            if (alpha > 0.01f && (end - start).getDistance() > 1f) result += SceneEdge(FlowCurve.between(start, end, lift), emphasis, alpha, dimmed)
        }

        fun emphasis(node: SceneNode, otherwise: EdgeEmphasis) =
            if (highlight?.depth == node.depth && highlight.index == node.index) EdgeEmphasis.Highlighted else otherwise

        for (node in nodes.filter { it.role == SceneNode.Role.Root }) {
            val onPath = node === activeRoot
            val dimmed = if (activeRoot == null || onPath) 0f else if (trunk == null) q else 1f
            val kind = if (onPath) EdgeEmphasis.Path else emphasis(node, EdgeEmphasis.Idle)
            add(viewport.origin, dock(place(node, fold, child).center, viewport.origin, e), kind, 1f, dimmed)
        }

        val root = activeRoot ?: return result
        val rootTop = root.center - Offset(0f, half * e)
        val outgoing = nodes.filter { it.role == SceneNode.Role.Outgoing }
        val fading = (1f - q * 1.6f).coerceIn(0f, 1f)

        if (trunk != null) {
            val trunkPlace = place(trunk, fold, child)
            val trunkBottom = trunkPlace.center + Offset(0f, half * trunkPlace.scale)
            val previous = nodes.firstOrNull { it.role == SceneNode.Role.OutgoingTrunk }
            val outgoingBase = outgoingBase()
            if (previous != null) add(rootTop, previous.center + Offset(0f, half * TRUNK_SCALE), EdgeEmphasis.Path, fading)
            for (node in outgoing) {
                add(outgoingBase, dock(node.center, outgoingBase, 1f), EdgeEmphasis.Idle, fading, lift = LEAF_LIFT)
            }
            // The link of the opened folder straightens into the trunk while the folder moves down.
            val start = lerp(outgoingBase, rootTop, q)
            add(start, trunkBottom, EdgeEmphasis.Path, 1f)
        }
        val base = branchBase(e, q)
        for (node in nodes.filter { it.role == SceneNode.Role.Leaf }) {
            val kind = emphasis(node, EdgeEmphasis.Idle)
            add(base, dock(place(node, fold, child).center, base, q), kind, q, lift = LEAF_LIFT)
        }
        return result
    }

    /**
     * Where a line coming [from] a point stops, just before the icon and the label around [center].
     * The outline is a rounded box, so the end slides along it as the direction changes.
     */
    private fun dock(center: Offset, from: Offset, scale: Float): Offset {
        val direction = from - center
        if (scale <= 0f || direction.getDistance() < 1f) return center
        val x = abs(direction.x) / (DOCK_WIDTH * scale)
        val y = abs(direction.y) / ((viewport.nodeHeight / 2f + 6f) * scale)
        val distance = (x.pow(4) + y.pow(4)).pow(0.25f)
        return if (distance <= 1f) from else center + direction / distance
    }

    /** The hub of the deepest level, and the one of the level that it replaces. */
    fun hubs(fold: Float, child: Float): List<SceneHub> {
        if (activeRoot == null) return emptyList()
        val e = easeRoot(fold)
        val q = easeChild(child)
        val current = SceneHub(branchBase(e, q), q * e)
        return if (trunk == null) listOf(current) else listOf(SceneHub(outgoingBase(), (1f - q * 1.6f).coerceIn(0f, 1f) * e), current)
    }

    private fun outgoingBase(): Offset =
        nodes.firstOrNull { it.role == SceneNode.Role.OutgoingTrunk }?.let { above(it.center, TRUNK_SCALE) } ?: junction!!

    private fun above(center: Offset, scale: Float) = center - Offset(0f, viewport.nodeHeight * (scale / 2f + HUB_GAP))

    /** Point the deepest level unfolds from. */
    private fun branchBase(e: Float, q: Float): Offset {
        val root = activeRoot ?: return viewport.origin
        trunk?.let {
            val center = lerp(trunkFrom!!, it.center, q)
            return above(center, lerpFloat(1f, TRUNK_SCALE, q))
        }
        return lerp(root.center - Offset(0f, 24f * e), junction!!, q)
    }

    /** Topmost selectable element whose touch area contains [point], for direct taps. */
    fun hit(point: Offset, depth: Int): Int? {
        val halfWidth = maxOf(24f, viewport.iconSize / 2f + 4f)
        val halfHeight = viewport.nodeHeight / 2f + 2f
        return nodes.filter { it.depth == depth && it.role.selectable }
            .filter { abs(point.x - it.center.x) <= halfWidth && abs(point.y - it.center.y) <= halfHeight }
            .minByOrNull { (it.center - point).getDistance() }
            ?.index
    }

    companion object {
        const val TRUNK_SCALE = 0.76f
        const val NODE_WIDTH = 74f
        private const val SEED_SPREAD = 86f

        /** Most elements whose labels fit on one arc, and on two arcs with the shape of a single one. */
        private const val SINGLE_ARC = 6
        private const val TWO_ARCS = 8

        /** Half of the widest label, with some room. */
        private const val DOCK_WIDTH = 41f

        /** The branches of a folder go further up than the ones of the first level. */
        private const val LEAF_LIFT = 0.45f

        /** Distance of a hub from its folder, as a part of the height of an element. */
        private const val HUB_GAP = 0.15f
        private const val SEED_RADIUS = 31f

        /** Room for a label, and the space wanted between two elements on different arcs. */
        private const val LABEL_WIDTH = 72f
        private const val STAGGER_GAP = 2f

        private val SceneNode.Role.selectable
            get() = this == SceneNode.Role.Root || this == SceneNode.Role.Leaf

        private fun easeRoot(fold: Float) = 1f - (1f - fold.coerceIn(0f, 1f)).pow(1.55f)
        private fun easeChild(child: Float) = 1f - (1f - child.coerceIn(0f, 1f)).pow(1.5f)
        private fun reveal(part: Float) = ((part - 0.12f) / 0.65f).coerceIn(0f, 1f)

        /**
         * Tips of the branched seed, tilted towards the area where the first level appears. They are half of
         * the elements when these take two arcs: each tip then opens into two of them.
         */
        fun seedOffsets(count: Int, hand: Hand, radius: Float = SEED_RADIUS): List<Offset> {
            val middle = if (hand == Hand.Left) -45f else -135f
            val tips = if (count > SINGLE_ARC) (count + 1) / 2 else count
            return List(tips) { index ->
                val angle = (middle + if (tips <= 1) 0f else index * SEED_SPREAD / (tips - 1) - SEED_SPREAD / 2f).toRad()
                Offset(cos(angle) * radius, sin(angle) * radius)
            }
        }

        /** Places of the elements of a level, and the width that each one can take. */
        private class Places(val centers: List<Offset>, val width: Float = NODE_WIDTH)

        private fun places(count: Int, viewport: FlowViewport, top: Float, bottom: Float, margin: Float): Places {
            if (count <= SINGLE_ARC) return Places(Arcs.fan(count, viewport.width, top, bottom, viewport.hand, margin))
            if (count <= TWO_ARCS) {
                return Places(spaced(viewport, top, bottom, LABEL_WIDTH) { Arcs.staggered(count, viewport.width, top, bottom, viewport.hand, margin, it) })
            }
            val side = minOf(margin, NODE_WIDTH / 2f)
            val step = (viewport.width - 2f * side) / (count - 1)
            val width = minOf(NODE_WIDTH, 2f * step - STAGGER_GAP)
            return Places(spaced(viewport, top, bottom, width - 0.1f) { Arcs.packed(count, step, top, bottom, viewport.hand, side, it) }, width)
        }

        private fun spaced(viewport: FlowViewport, top: Float, bottom: Float, width: Float, arrange: (row: Float) -> List<Offset>): List<Offset> {
            // The two arcs are as close as the elements allow, or at the distance that keeps them furthest apart.
            var best = emptyList<Offset>()
            var most = Float.NEGATIVE_INFINITY
            var row = 0f
            while (row <= bottom - top) {
                val arcs = arrange(row)
                val gap = gap(arcs, width, viewport.nodeHeight)
                if (gap > most) { best = arcs; most = gap }
                if (gap >= STAGGER_GAP) break
                row += 4f
            }
            return best
        }

        /** Smallest space between two elements with their labels, negative when they overlap. */
        private fun gap(centers: List<Offset>, width: Float, height: Float): Float {
            var smallest = Float.POSITIVE_INFINITY
            for (i in centers.indices) for (j in 0 until i) {
                val away = centers[i] - centers[j]
                smallest = minOf(smallest, maxOf(abs(away.x) - width, abs(away.y) - height))
            }
            return smallest
        }

        fun build(roots: List<LauncherNode>, path: List<String>, viewport: FlowViewport): FlowScene {
            val span = maxOf(210f, viewport.origin.y - viewport.top)
            val margin = viewport.iconSize / 2f + 13f
            val rootPlaces = places(
                roots.size,
                viewport,
                top = viewport.origin.y - span * 0.50f,
                bottom = viewport.origin.y - span * 0.18f,
                margin = margin,
            )
            val rootNodes = roots.mapIndexed { i, node -> SceneNode(node, 0, i, SceneNode.Role.Root, rootPlaces.centers[i], rootPlaces.width) }
            val folders = NodeTree.foldersOn(roots, path)
            val tips = seedOffsets(roots.size, viewport.hand)
            val seeds = roots.indices.map { tips[it * tips.size / roots.size] }
            val activeRoot = folders.firstOrNull()?.let { open -> rootNodes.first { it.node === open } }
                ?: return FlowScene(viewport, seeds, rootNodes, null, null, null, null)

            val rootTop = rootPlaces.centers.minOf { it.y }
            val trunkCenter = Offset(activeRoot.center.x, rootTop - viewport.nodeHeight * 1.12f)
            val junction = Offset(activeRoot.center.x, rootTop - viewport.nodeHeight * (0.5f + HUB_GAP))

            fun level(folder: Folder, depth: Int, role: SceneNode.Role): List<SceneNode> {
                val first = viewport.top + viewport.nodeHeight / 2f
                // Deeper levels leave space for the trunk, but keep the same shape.
                val limit = trunkCenter.y - viewport.nodeHeight * 1.25f
                val arch = (limit - first).coerceIn(20f, 210f)
                val places = places(folder.children.size, viewport, first, first + arch, margin)
                return folder.children.mapIndexed { i, node -> SceneNode(node, depth, i, role, places.centers[i], places.width) }
            }

            val leaves = level(folders.last(), folders.size, SceneNode.Role.Leaf)
            if (folders.size == 1) {
                return FlowScene(viewport, seeds, rootNodes + leaves, activeRoot, null, null, junction)
            }
            val previous = level(folders[folders.size - 2], folders.size - 1, SceneNode.Role.Outgoing)
            val opened = previous.first { it.node === folders.last() }
            val trunk = opened.copy(role = SceneNode.Role.Trunk, center = trunkCenter, width = NODE_WIDTH)
            val oldTrunk = folders.getOrNull(folders.size - 2)?.takeIf { folders.size > 2 }?.let {
                SceneNode(it, folders.size - 2, 0, SceneNode.Role.OutgoingTrunk, trunkCenter)
            }
            return FlowScene(
                viewport = viewport,
                seeds = seeds,
                nodes = rootNodes + previous.filter { it !== opened } + listOfNotNull(oldTrunk) + trunk + leaves,
                activeRoot = activeRoot,
                trunk = trunk,
                trunkFrom = opened.center,
                junction = junction,
            )
        }
    }
}
