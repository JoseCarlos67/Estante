package com.carlos.estante.ui.characters

import com.carlos.estante.data.local.entity.BookCharacterEntity
import com.carlos.estante.data.local.entity.CharacterRelationEntity
import com.carlos.estante.data.local.model.CharacterRole
import com.carlos.estante.data.local.model.RelationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CharacterGraphPhysicsTest {

    @Test
    fun forceDirectedLayoutPreventsAllNodeOverlaps() {
        val chars = (1L..14L).map { id ->
            BookCharacterEntity(
                id = id,
                bookId = 1L,
                name = "Personagem $id",
                role = if (id == 1L) CharacterRole.PROTAGONIST else CharacterRole.SUPPORTING,
                posX = 0f,
                posY = 0f
            )
        }
        val rels = listOf(
            CharacterRelationEntity(id = 1, bookId = 1, fromCharacterId = 1, toCharacterId = 2, label = "amigo", relationType = RelationType.ALLY),
            CharacterRelationEntity(id = 2, bookId = 1, fromCharacterId = 1, toCharacterId = 3, label = "mãe", relationType = RelationType.FAMILY),
            CharacterRelationEntity(id = 3, bookId = 1, fromCharacterId = 4, toCharacterId = 5, label = "escola", relationType = RelationType.ALLY),
            CharacterRelationEntity(id = 4, bookId = 1, fromCharacterId = 6, toCharacterId = 7, label = "opostos", relationType = RelationType.CONFLICT)
        )

        val positions = CharacterGraphPhysics.computeForceDirectedLayout(chars, rels)
        assertEquals(14, positions.size)

        val list = positions.values.toList()
        for (i in list.indices) {
            for (j in i + 1 until list.size) {
                val dx = abs(list[j].first - list[i].first)
                val dy = abs(list[j].second - list[i].second)
                val separated = dx >= CharacterGraphPhysics.MIN_SEP_X - 1f || dy >= CharacterGraphPhysics.MIN_SEP_Y - 1f
                assertTrue("Nodes $i and $j overlapped: dx=$dx, dy=$dy", separated)
            }
        }
    }

    @Test
    fun dragRepulsionPinsDraggedNodeAndPushesNeighborAway() {
        val initial = mapOf(
            1L to (0f to 0f),
            2L to (220f to 0f)
        )
        // Drag node 1 right next to node 2
        val updated = CharacterGraphPhysics.applyDragRepulsion(
            positions = initial,
            draggedId = 1L,
            targetX = 180f,
            targetY = 0f
        )

        val p1 = updated.getValue(1L)
        val p2 = updated.getValue(2L)
        assertEquals(180f, p1.first, 0.01f)
        assertEquals(0f, p1.second, 0.01f)

        val dx = abs(p2.first - p1.first)
        val dy = abs(p2.second - p1.second)
        assertTrue(
            "Neighbor should be pushed out of clearance zone: dx=$dx, dy=$dy",
            dx >= CharacterGraphPhysics.MIN_SEP_X - 1f || dy >= CharacterGraphPhysics.MIN_SEP_Y - 1f
        )
    }
}
