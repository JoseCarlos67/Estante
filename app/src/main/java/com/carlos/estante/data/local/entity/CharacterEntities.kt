package com.carlos.estante.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.carlos.estante.data.local.model.CharacterRole
import com.carlos.estante.data.local.model.RelationType

@Entity(
    tableName = "book_characters",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["bookId"])]
)
data class BookCharacterEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val bookId: Long,
    val name: String,
    val alias: String? = null,
    val description: String = "",
    val role: CharacterRole = CharacterRole.SUPPORTING,
    val customGroup: String? = null,
    val customColorHex: String? = null,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "character_relations",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = BookCharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromCharacterId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = BookCharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["toCharacterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["bookId"]),
        Index(value = ["fromCharacterId"]),
        Index(value = ["toCharacterId"])
    ]
)
data class CharacterRelationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val bookId: Long,
    val fromCharacterId: Long,
    val toCharacterId: Long,
    val label: String,
    val relationType: RelationType = RelationType.NEUTRAL,
    val isDirected: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
