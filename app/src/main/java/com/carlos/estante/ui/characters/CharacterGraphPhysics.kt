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
    /** Minimum center-to-center horizontal spacing (dp). Card max width is ~138dp -> ~20dp gap. */
    const val MIN_SEP_X = 158f

    /** Minimum center-to-center vertical spacing (dp). Card height is ~50dp -> ~30dp gap. */
    const val MIN_SEP_Y = 80f

    /** Ideal resting length (dp) for a connected relation edge. */
    const val IDEAL_EDGE_LENGTH = 158f

    /**
     * Computes a compact force-directed layout with balanced pairwise repulsion, spring attraction
     * along edges (grouping related characters), gentle centering gravity, and hard overlap separation.
     */
    fun computeForceDirectedLayout(
        characters: List<BookCharacterEntity>,
        relations: List<CharacterRelationEntity>
    ): Map<Long, Pair<Float, Float>> {
        if (characters.isEmpty()) return emptyMap()
        if (characters.size == 1) return mapOf(characters[0].id to (0f to 0f))

        val ordered = characters.sortedWith(
            compareBy<BookCharacterEntity> {
                when (it.role) {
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
            }.thenBy { it.name.lowercase() }
        )

        val n = ordered.size
        val indexById = ordered.withIndex().associate { (idx, ch) -> ch.id to idx }
        val px = FloatArray(n)
        val py = FloatArray(n)

        // Compact deterministic initial placement
        for (i in 0 until n) {
            if (i == 0 && n >= 4 && ordered[0].role == CharacterRole.PROTAGONIST) {
                px[i] = 0f
                py[i] = 0f
            } else {
                val ring = (i / 6) + 1
                val angle = (2.0 * PI * i / max(1, min(n, 7))) - PI / 2.0 + ring * 0.45
                val radius = ring * 165f
                px[i] = (radius * cos(angle)).toFloat()
                py[i] = (radius * sin(angle)).toFloat()
            }
        }

        val edges = relations.mapNotNull { rel ->
            val u = indexById[rel.fromCharacterId] ?: return@mapNotNull null
            val v = indexById[rel.toCharacterId] ?: return@mapNotNull null
            if (u == v) null else u to v
        }

        val fx = FloatArray(n)
        val fy = FloatArray(n)
        val iterations = 140
        // Balanced repulsion: keeps nodes clearly separated without blowing clusters apart
        val kRepel = 68f * 68f

        for (iter in 0 until iterations) {
            fx.fill(0f)
            fy.fill(0f)

            // 1. Pairwise Coulomb repulsion + rectangular personal-space push
            for (i in 0 until n) {
                for (j in i + 1 until n) {
                    var dx = px[j] - px[i]
                    var dy = py[j] - py[i]
                    if (abs(dx) < 0.01f && abs(dy) < 0.01f) {
                        dx = ((i - j) % 3 + 1) * 1.5f
                        dy = ((j % 2) * 2 - 1) * 1.5f
                    }
                    val dist = hypot(dx, dy).coerceAtLeast(1f)
                    val ux = dx / dist
                    val uy = dy / dist

                    val repelMag = (kRepel / dist).coerceAtMost(280f)
                    var rfx = ux * repelMag
                    var rfy = uy * repelMag

                    val overlapX = MIN_SEP_X - abs(dx)
                    val overlapY = MIN_SEP_Y - abs(dy)
                    if (overlapX > 0f && overlapY > 0f) {
                        val pushScale = 1.8f
                        if (overlapX < overlapY) {
                            rfx += (if (dx >= 0f) 1f else -1f) * overlapX * pushScale
                        } else {
                            rfy += (if (dy >= 0f) 1f else -1f) * overlapY * pushScale
                        }
                    }

                    fx[i] -= rfx
                    fy[i] -= rfy
                    fx[j] += rfx
                    fy[j] += rfy
                }
            }

            // 2. Spring attraction along edges toward IDEAL_EDGE_LENGTH
            for ((u, v) in edges) {
                val dx = px[v] - px[u]
                val dy = py[v] - py[u]
                val dist = hypot(dx, dy).coerceAtLeast(1f)
                val displacement = dist - IDEAL_EDGE_LENGTH
                val springForce = displacement * 0.65f
                val sfx = (dx / dist) * springForce
                val sfy = (dy / dist) * springForce
                fx[u] += sfx
                fy[u] += sfy
                fx[v] -= sfx
                fy[v] -= sfy
            }

            // 3. Portrait-friendly centering gravity so the graph fits naturally on vertical phone screens
            for (i in 0 until n) {
                fx[i] -= px[i] * 0.24f
                fy[i] -= py[i] * 0.11f
            }

            // 4. Integrate with cooling schedule
            val progress = iter.toFloat() / iterations.toFloat()
            val maxStep = (1f - progress * 0.85f) * 32f
            for (i in 0 until n) {
                val mag = hypot(fx[i], fy[i])
                if (mag > 0.001f) {
                    val step = min(mag * 0.14f, maxStep)
                    px[i] += (fx[i] / mag) * step
                    py[i] += (fy[i] / mag) * step
                }
            }
        }

        // 5. Final hard collision separation passes so no two cards ever overlap
        resolveCollisionsInPlace(px, py, pinnedIndex = -1, passes = 24)

        // 6. Re-center graph bounding box around (0, 0)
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
