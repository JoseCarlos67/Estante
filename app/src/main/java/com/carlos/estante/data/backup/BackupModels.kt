package com.carlos.estante.data.backup

import com.carlos.estante.data.local.entity.BookCharacterEntity
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.BookWithHistory
import com.carlos.estante.data.local.entity.CharacterRelationEntity
import com.carlos.estante.data.local.entity.ReadingHistoryEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.CharacterRole
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.data.local.model.RelationType
import kotlinx.serialization.Serializable

@Serializable
data class EstanteBackup(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val annualReadingGoal: Int = 12,
    val books: List<BackupBook> = emptyList(),
    val deletedBooks: Map<String, Long> = emptyMap()
)

@Serializable
data class BackupBook(
    val title: String,
    val authors: String,
    val isbn: String? = null,
    val publisher: String? = null,
    val publishedYear: String? = null,
    val totalPages: Int = 0,
    val currentPage: Int = 0,
    val narrator: String? = null,
    val totalDurationMinutes: Int = 0,
    val currentDurationMinutes: Int = 0,
    val coverUrl: String? = null,
    val description: String? = null,
    val format: BookFormat = BookFormat.PHYSICAL,
    val status: ReadingStatus = ReadingStatus.WANT_TO_READ,
    val rating: Int? = null,
    val halfStarRating: Float? = null,
    val reviewComment: String? = null,
    val isFavorite: Boolean = false,
    val isOwned: Boolean = false,
    val tags: String = "",
    val seriesName: String? = null,
    val seriesOrder: Float? = null,
    val rereadCount: Int = 0,
    val lentTo: String? = null,
    val lentAt: Long? = null,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val history: List<BackupHistoryEntry> = emptyList(),
    val characters: List<BackupCharacter> = emptyList(),
    val characterRelations: List<BackupCharacterRelation> = emptyList(),
    val characterMapUpdatedAt: Long = 0L
)

@Serializable
data class BackupCharacter(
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

@Serializable
data class BackupCharacterRelation(
    val fromName: String,
    val toName: String,
    val label: String,
    val relationType: RelationType = RelationType.NEUTRAL,
    val isDirected: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class CharacterMapExchange(
    val bookTitle: String = "",
    val characters: List<BackupCharacter> = emptyList(),
    val relations: List<BackupCharacterRelation> = emptyList()
)

@Serializable
data class BackupHistoryEntry(
    val recordedAt: Long,
    val pageNumber: Int? = null,
    val durationMinutes: Int? = null,
    val percentage: Float? = null,
    val note: String = "",
    val entryType: HistoryEntryType = HistoryEntryType.PROGRESS
)

fun BookWithHistory.toBackupBook(
    characters: List<BookCharacterEntity> = emptyList(),
    relations: List<CharacterRelationEntity> = emptyList(),
    characterMapUpdatedAt: Long = 0L
): BackupBook {
    val nameById = characters.associate { it.id to it.name }
    val effectiveCharMapTs = maxOf(
        characterMapUpdatedAt,
        characters.maxOfOrNull { it.updatedAt } ?: 0L
    )
    return BackupBook(
        title = book.title,
        authors = book.authors,
        isbn = book.isbn,
        publisher = book.publisher,
        publishedYear = book.publishedYear,
        totalPages = book.totalPages,
        currentPage = book.currentPage,
        narrator = book.narrator,
        totalDurationMinutes = book.totalDurationMinutes,
        currentDurationMinutes = book.currentDurationMinutes,
        coverUrl = book.coverUrl,
        description = book.description,
        format = book.format,
        status = book.status,
        rating = book.rating,
        halfStarRating = book.halfStarRating,
        reviewComment = book.reviewComment,
        isFavorite = book.isFavorite,
        isOwned = book.isOwned,
        tags = book.tags,
        seriesName = book.seriesName,
        seriesOrder = book.seriesOrder,
        rereadCount = book.rereadCount,
        lentTo = book.lentTo,
        lentAt = book.lentAt,
        startedAt = book.startedAt,
        finishedAt = book.finishedAt,
        createdAt = book.createdAt,
        updatedAt = book.updatedAt,
        history = history.map {
            BackupHistoryEntry(
                recordedAt = it.recordedAt,
                pageNumber = it.pageNumber,
                durationMinutes = it.durationMinutes,
                percentage = it.percentage,
                note = it.note,
                entryType = it.entryType
            )
        },
        characters = characters.map {
            BackupCharacter(
                name = it.name,
                alias = it.alias,
                description = it.description,
                role = it.role,
                customGroup = it.customGroup,
                customColorHex = it.customColorHex,
                posX = it.posX,
                posY = it.posY,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        },
        characterRelations = relations.mapNotNull { rel ->
            val from = nameById[rel.fromCharacterId] ?: return@mapNotNull null
            val to = nameById[rel.toCharacterId] ?: return@mapNotNull null
            BackupCharacterRelation(
                fromName = from,
                toName = to,
                label = rel.label,
                relationType = rel.relationType,
                isDirected = rel.isDirected,
                createdAt = rel.createdAt
            )
        },
        characterMapUpdatedAt = effectiveCharMapTs
    )
}

fun BackupBook.toEntityPair(): Pair<BookEntity, List<ReadingHistoryEntity>> {
    val bookEntity = BookEntity(
        title = title,
        authors = authors,
        isbn = isbn,
        publisher = publisher,
        publishedYear = publishedYear,
        totalPages = totalPages,
        currentPage = currentPage,
        narrator = narrator,
        totalDurationMinutes = totalDurationMinutes,
        currentDurationMinutes = currentDurationMinutes,
        coverUrl = coverUrl,
        description = description,
        format = format,
        status = status,
        rating = rating,
        halfStarRating = halfStarRating,
        reviewComment = reviewComment,
        isFavorite = isFavorite,
        isOwned = isOwned,
        tags = tags,
        seriesName = seriesName,
        seriesOrder = seriesOrder,
        rereadCount = rereadCount,
        lentTo = lentTo,
        lentAt = lentAt,
        startedAt = startedAt,
        finishedAt = finishedAt,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
    val historyEntities = history.map {
        ReadingHistoryEntity(
            bookId = 0,
            recordedAt = it.recordedAt,
            pageNumber = it.pageNumber,
            durationMinutes = it.durationMinutes,
            percentage = it.percentage,
            note = it.note,
            entryType = it.entryType
        )
    }
    return bookEntity to historyEntities
}
