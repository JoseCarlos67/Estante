package com.carlos.estante.ui.characters

import com.carlos.estante.data.local.entity.BookCharacterEntity
import com.carlos.estante.data.local.entity.CharacterRelationEntity
import com.carlos.estante.data.local.model.CharacterRole
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure Kotlin force-directed layout & collision/repulsion solver in world `dp` coordinates.
 * Balances compact readability with guaranteed non-overlapping personal space around each node.
 */
object CharacterGraphPhysics {
    /** Minimum center-to-center horizontal spacing (dp). Card max width is ~168dp -> ~32dp gap. */
    const val MIN_SEP_X = 200f

    /** Minimum center-to-center vertical spacing (dp). Card height is ~56dp -> ~30dp gap. */
    const val MIN_SEP_Y = 86f

    /** Vertical spacing (dp) between connected hierarchy rows so relation pills sit in open space. */
    private const val LAYER_STEP_Y = 176f

    /** Vertical spacing (dp) between standalone grid rows. */
    private const val GRID_STEP_Y = 96f

    /**
     * Computes a clean, compact, portrait-friendly hierarchical layout:
     * 1. Connected components are layered top-to-bottom via BFS starting from the most central
     *    protagonist/hub, keeping related characters close with short, readable arrows.
     * 2. Standalone (unconnected) characters are arranged in a neat, aligned 2-column grid
     *    grouped by role/group right below the connected tree — never blasted into outer orbit.
     */
    fun computeForceDirectedLayout(
        characters: List<BookCharacterEntity>,
        relations: List<CharacterRelationEntity>
    ): Map<Long, Pair<Float, Float>> {
        if (characters.isEmpty()) return emptyMap()
        if (characters.size == 1) return mapOf(characters[0].id to (0f to 0f))

        fun rolePriority(ch: BookCharacterEntity): Int = when (ch.role) {
            CharacterRole.PROTAGONIST -> 0
            CharacterRole.FAMILY -> 1
            CharacterRole.ROMANCE -> 2
            CharacterRole.MENTOR -> 3
            CharacterRole.ALLY -> 4
            CharacterRole.RIVAL -> 5
            CharacterRole.ANTAGONIST -> 6
            CharacterRole.HISTORICAL -> 7
            CharacterRole.FACTION -> 8
            CharacterRole.SUPPORTING -> 9
        }

        val ordered = characters.sortedWith(
            compareBy<BookCharacterEntity> { rolePriority(it) }
                .thenBy { it.customGroup?.lowercase().orEmpty() }
                .thenBy { it.name.lowercase() }
        )

        val n = ordered.size
        val indexById = ordered.withIndex().associate { (idx, ch) -> ch.id to idx }
        val adj = Array(n) { mutableListOf<Int>() }
        for (rel in relations) {
            val u = indexById[rel.fromCharacterId] ?: continue
            val v = indexById[rel.toCharacterId] ?: continue
            if (u != v) {
                if (v !in adj[u]) adj[u].add(v)
                if (u !in adj[v]) adj[v].add(u)
            }
        }

        val visited = BooleanArray(n)
        val connectedComponents = mutableListOf<List<Int>>()
        val isolatedNodes = mutableListOf<Int>()

        for (i in 0 until n) {
            if (visited[i]) continue
            if (adj[i].isEmpty()) {
                visited[i] = true
                isolatedNodes.add(i)
                continue
            }
            val comp = mutableListOf<Int>()
            val queue = ArrayDeque<Int>()
            visited[i] = true
            queue.addLast(i)
            while (queue.isNotEmpty()) {
                val curr = queue.removeFirst()
                comp.add(curr)
                for (nxt in adj[curr]) {
                    if (!visited[nxt]) {
                        visited[nxt] = true
                        queue.addLast(nxt)
                    }
                }
            }
            connectedComponents.add(comp)
        }

        // Largest connected component first
        connectedComponents.sortByDescending { it.size }

        val px = FloatArray(n)
        val py = FloatArray(n)
        var cursorY = 0f

        // 1. Place each connected component as a clean top-to-bottom BFS tree (max 3 per row)
        for (comp in connectedComponents) {
            // Pick root: protagonist first, then highest degree, then role priority
            val root = comp.minWith(
                compareBy<Int> { if (ordered[it].role == CharacterRole.PROTAGONIST) 0 else 1 }
                    .thenByDescending { adj[it].size }
                    .thenBy { rolePriority(ordered[it]) }
            )

            val layerOf = mutableMapOf<Int, Int>()
            val parentOf = mutableMapOf<Int, Int>()
            val layers = mutableListOf<MutableList<Int>>()
            val q = ArrayDeque<Int>()
            layerOf[root] = 0
            q.addLast(root)
            while (q.isNotEmpty()) {
                val curr = q.removeFirst()
                val lvl = layerOf[curr]!!
                while (layers.size <= lvl) layers.add(mutableListOf())
                layers[lvl].add(curr)
                // Sort neighbors by degree desc & role priority for visual symmetry
                val neighbors = adj[curr].sortedWith(
                    compareByDescending<Int> { adj[it].size }.thenBy { rolePriority(ordered[it]) }
                )
                for (nxt in neighbors) {
                    if (nxt !in layerOf) {
                        layerOf[nxt] = lvl + 1
                        parentOf[nxt] = curr
                        q.addLast(nxt)
                    }
                }
            }

            // Lay out each BFS layer cleanly: allow up to 5 on one row with gentle arc stagger so edges never cross intermediate rows
            val maxPerRow = 5
            for ((lvlIdx, nodesInLayer) in layers.withIndex()) {
                // Order nodes by their parent's X position to minimize edge crossings
                val sortedLayer = if (lvlIdx == 0) {
                    nodesInLayer
                } else {
                    nodesInLayer.sortedBy { node -> parentOf[node]?.let { px[it] } ?: 0f }
                }

                val rows = sortedLayer.chunked(maxPerRow)
                for (row in rows) {
                    val rowW = (row.size - 1) * MIN_SEP_X
                    val startX = -rowW / 2f
                    val midIdx = (row.size - 1) / 2f
                    row.forEachIndexed { colIdx, nodeIdx ->
                        px[nodeIdx] = startX + colIdx * MIN_SEP_X
                        // Slight downward fan stagger on wide rows so adjacent pills never touch
                        val staggerY = if (row.size >= 4) {
                            kotlin.math.abs(colIdx - midIdx) * 22f
                        } else {
                            0f
                        }
                        py[nodeIdx] = cursorY + staggerY
                    }
                    cursorY += LAYER_STEP_Y + if (row.size >= 4) 32f else 0f
                }
            }
            cursorY += 24f // small visual breathing room between separate components
        }

        // 2. Place standalone (unconnected) characters in a clean, aligned 2-column grid right below
        if (isolatedNodes.isNotEmpty()) {
            if (connectedComponents.isNotEmpty()) {
                cursorY += 12f
            }
            val cols = if (isolatedNodes.size <= 4) 2 else if (isolatedNodes.size <= 9) 2 else 3
            val rows = isolatedNodes.chunked(cols)
            for (row in rows) {
                val rowW = (row.size - 1) * MIN_SEP_X
                val startX = -rowW / 2f
                row.forEachIndexed { colIdx, nodeIdx ->
                    px[nodeIdx] = startX + colIdx * MIN_SEP_X
                    py[nodeIdx] = cursorY
                }
                cursorY += GRID_STEP_Y
            }
        }

        // 3. Re-center graph bounding box around (0, 0)
        val minX = px.min()
        val maxX = px.max()
        val minY = py.min()
        val maxY = py.max()
        val cx = (minX + maxX) / 2f
        val cy = (minY + maxY) / 2f

        val result = LinkedHashMap<Long, Pair<Float, Float>>(n)
        for (i in 0 until n) {
            result[ordered[i].id] = (px[i] - cx) to (py[i] - cy)
        }
        return result
    }

    /**
     * Applies live personal-space repulsion while dragging [draggedId] to ([targetX], [targetY]).
     * The dragged node stays pinned under the user's finger while nearby nodes gently slide away
     * to maintain minimum card clearance (including chain-reaction separation).
     */
    fun applyDragRepulsion(
        positions: Map<Long, Pair<Float, Float>>,
        draggedId: Long,
        targetX: Float,
        targetY: Float,
        passes: Int = 6
    ): Map<Long, Pair<Float, Float>> {
        if (positions.isEmpty()) return emptyMap()
        val ids = positions.keys.toList()
        val n = ids.size
        val px = FloatArray(n)
        val py = FloatArray(n)
        var pinnedIdx = -1

        for (i in 0 until n) {
            val id = ids[i]
            if (id == draggedId) {
                pinnedIdx = i
                px[i] = targetX
                py[i] = targetY
            } else {
                val p = positions[id] ?: (0f to 0f)
                px[i] = p.first
                py[i] = p.second
            }
        }

        resolveCollisionsInPlace(px, py, pinnedIndex = pinnedIdx, passes = passes)

        val updated = LinkedHashMap<Long, Pair<Float, Float>>(n)
        for (i in 0 until n) {
            updated[ids[i]] = px[i] to py[i]
        }
        return updated
    }

    /**
     * Resolves rectangular personal-space overlaps for a newly spawned node against existing nodes.
     */
    fun computeNonOverlappingSpawn(
        existing: List<BookCharacterEntity>
    ): Pair<Float, Float> {
        if (existing.isEmpty()) return 0f to 0f
        val count = existing.size
        val ring = ((count - 1) / 6) + 1
        val posInRing = (count - 1) % 6
        val angle = (2.0 * PI * posInRing / 6.0) - PI / 2.0 + (ring * 0.35)
        val radius = ring * 185f
        var x = (radius * cos(angle)).toFloat()
        var y = (radius * sin(angle)).toFloat()

        repeat(16) {
            var collided = false
            for (ch in existing) {
                val dx = x - ch.posX
                val dy = y - ch.posY
                val overlapX = MIN_SEP_X - abs(dx)
                val overlapY = MIN_SEP_Y - abs(dy)
                if (overlapX > 0f && overlapY > 0f) {
                    collided = true
                    if (overlapX < overlapY) {
                        x += (if (dx >= 0f) 1f else -1f) * (overlapX + 8f)
                    } else {
                        y += (if (dy >= 0f) 1f else -1f) * (overlapY + 8f)
                    }
                }
            }
            if (!collided) return x to y
        }
        return x to y
    }

    private fun resolveCollisionsInPlace(
        px: FloatArray,
        py: FloatArray,
        pinnedIndex: Int,
        passes: Int
    ) {
        val n = px.size
        if (n < 2) return

        repeat(passes) {
            var anyMoved = false
            for (i in 0 until n) {
                for (j in i + 1 until n) {
                    var dx = px[j] - px[i]
                    var dy = py[j] - py[i]
                    if (abs(dx) < 0.001f && abs(dy) < 0.001f) {
                        dx = 1f
                        dy = 0.5f
                    }

                    val overlapX = MIN_SEP_X - abs(dx)
                    val overlapY = MIN_SEP_Y - abs(dy)
                    if (overlapX > 0f && overlapY > 0f) {
                        anyMoved = true
                        val pushX: Float
                        val pushY: Float
                        if (overlapX < overlapY) {
                            pushX = (if (dx >= 0f) 1f else -1f) * (overlapX + 1.5f)
                            pushY = 0f
                        } else {
                            pushX = 0f
                            pushY = (if (dy >= 0f) 1f else -1f) * (overlapY + 1.5f)
                        }

                        when {
                            i == pinnedIndex -> {
                                px[j] += pushX
                                py[j] += pushY
                            }
                            j == pinnedIndex -> {
                                px[i] -= pushX
                                py[i] -= pushY
                            }
                            else -> {
                                px[i] -= pushX * 0.5f
                                py[i] -= pushY * 0.5f
                                px[j] += pushX * 0.5f
                                py[j] += pushY * 0.5f
                            }
                        }
                    }
                }
            }
            if (!anyMoved) return
        }
    }
}
