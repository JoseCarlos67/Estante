package com.carlos.estante.data.backup

import com.carlos.estante.data.local.entity.BookCharacterEntity
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.BookWithHistory
import com.carlos.estante.data.local.entity.CharacterRelationEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class MergeResult(
    val mergedBackup: EstanteBackup,
    val addedFromRemoteCount: Int,
    val updatedFromRemoteCount: Int,
    val deletedFromRemoteCount: Int = 0,
    val totalBooks: Int
) {
    val hasRemoteChangesForLocal: Boolean
        get() = addedFromRemoteCount > 0 || updatedFromRemoteCount > 0 || deletedFromRemoteCount > 0
}

class BackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun buildBackup(
        booksWithHistory: List<BookWithHistory>,
        annualGoal: Int,
        exportedAt: Long = System.currentTimeMillis(),
        charactersByBook: Map<Long, List<BookCharacterEntity>> = emptyMap(),
        relationsByBook: Map<Long, List<CharacterRelationEntity>> = emptyMap(),
        deletedBooks: Map<String, Long> = emptyMap()
    ): EstanteBackup = EstanteBackup(
        schemaVersion = 2,
        exportedAt = exportedAt,
        annualReadingGoal = annualGoal,
        books = booksWithHistory.map { item ->
            item.toBackupBook(
                characters = charactersByBook[item.book.id].orEmpty(),
                relations = relationsByBook[item.book.id].orEmpty()
            )
        },
        deletedBooks = deletedBooks
    )

    fun serialize(backup: EstanteBackup): String = json.encodeToString(backup)

    fun exportToJson(
        booksWithHistory: List<BookWithHistory>,
        annualGoal: Int,
        exportedAt: Long = System.currentTimeMillis(),
        charactersByBook: Map<Long, List<BookCharacterEntity>> = emptyMap(),
        relationsByBook: Map<Long, List<CharacterRelationEntity>> = emptyMap(),
        deletedBooks: Map<String, Long> = emptyMap()
    ): String {
        val backup = buildBackup(
            booksWithHistory = booksWithHistory,
            annualGoal = annualGoal,
            exportedAt = exportedAt,
            charactersByBook = charactersByBook,
            relationsByBook = relationsByBook,
            deletedBooks = deletedBooks
        )
        return serialize(backup)
    }

    fun parseFromJson(rawJson: String): Result<EstanteBackup> = runCatching {
        json.decodeFromString<EstanteBackup>(rawJson)
    }

    /**
     * Non-destructive merge between local data and an existing remote Drive backup,
     * respecting explicit deletion tombstones so deleted books never resurrect.
     * - Books present only in remote (and NOT tombstoned) are preserved.
     * - Books explicitly deleted (tombstone >= book.updatedAt) are excluded on both sides.
     * - Books re-added after a deletion (book.updatedAt > tombstone) win and clear the tombstone.
     * - Books present in both keep the newest fields (by updatedAt) and merge all unique history/characters.
     */
    fun mergeBackups(
        local: EstanteBackup,
        remote: EstanteBackup,
        mergedAt: Long = System.currentTimeMillis()
    ): MergeResult {
        val mergedDeleted = LinkedHashMap<String, Long>()
        remote.deletedBooks.forEach { (key, ts) -> mergedDeleted[key] = ts }
        local.deletedBooks.forEach { (key, ts) ->
            val prev = mergedDeleted[key] ?: 0L
            if (ts > prev) mergedDeleted[key] = ts
        }

        val mergedByKey = LinkedHashMap<String, BackupBook>()
        var updatedFromRemote = 0
        var deletedFromRemote = 0

        // Start with non-deleted remote books so nothing already in Drive is lost on a fresh install
        remote.books.forEach { remoteBook ->
            val key = bookKey(remoteBook)
            val deletedAt = mergedDeleted[key]
            if (deletedAt == null || remoteBook.updatedAt > deletedAt) {
                mergedByKey[key] = remoteBook
                if (deletedAt != null) mergedDeleted.remove(key)
            }
        }

        // Merge each local book on top
        local.books.forEach { localBook ->
            val key = bookKey(localBook)
            val deletedAt = mergedDeleted[key]
            if (deletedAt != null && localBook.updatedAt <= deletedAt) {
                deletedFromRemote++
                return@forEach
            }
            if (deletedAt != null) {
                // Re-added locally after an older deletion
                mergedDeleted.remove(key)
            }
            val existingRemote = mergedByKey[key]
            if (existingRemote == null) {
                mergedByKey[key] = localBook
            } else {
                val mergedBook = mergeSingleBook(localBook, existingRemote)
                val normalizedLocal = localBook.copy(
                    history = localBook.history.sortedByDescending { it.recordedAt }
                )
                if (mergedBook != normalizedLocal) {
                    updatedFromRemote++
                }
                mergedByKey[key] = mergedBook
            }
        }

        val localKeys = local.books.map(::bookKey).toSet()
        val addedFromRemote = mergedByKey.keys.count { it !in localKeys }

        val mergedGoal = if (local.books.isEmpty() && mergedByKey.isNotEmpty()) {
            remote.annualReadingGoal
        } else {
            local.annualReadingGoal
        }

        val mergedBackup = EstanteBackup(
            schemaVersion = maxOf(local.schemaVersion, remote.schemaVersion),
            exportedAt = mergedAt,
            annualReadingGoal = mergedGoal,
            books = mergedByKey.values.sortedByDescending { it.updatedAt },
            deletedBooks = mergedDeleted
        )

        return MergeResult(
            mergedBackup = mergedBackup,
            addedFromRemoteCount = addedFromRemote,
            updatedFromRemoteCount = updatedFromRemote,
            deletedFromRemoteCount = deletedFromRemote,
            totalBooks = mergedBackup.books.size
        )
    }

    fun bookKey(book: BookEntity): String = bookKey(book.isbn, book.title, book.authors)

    fun bookKey(book: BackupBook): String = bookKey(book.isbn, book.title, book.authors)

    private fun bookKey(isbn: String?, title: String, authors: String): String {
        val normalizedIsbn = isbn
            ?.replace("-", "")
            ?.replace(" ", "")
            ?.trim()
            ?.uppercase()
            ?.takeIf { it.length == 10 || it.length == 13 }
        if (normalizedIsbn != null) {
            return "isbn:$normalizedIsbn"
        }
        val cleanTitle = title.trim().lowercase()
        val cleanAuthor = authors.trim().lowercase()
        return "title:$cleanTitle|author:$cleanAuthor"
    }

    private fun mergeSingleBook(local: BackupBook, remote: BackupBook): BackupBook {
        val primary = if (local.updatedAt >= remote.updatedAt) local else remote
        val secondary = if (local.updatedAt >= remote.updatedAt) remote else local

        val mergedHistory = (local.history + remote.history)
            .distinctBy { entry ->
                listOf(
                    entry.recordedAt / 1000L, // 1-second tolerance
                    entry.entryType.name,
                    entry.pageNumber,
                    entry.durationMinutes,
                    entry.note.trim()
                )
            }
            .sortedByDescending { it.recordedAt }

        val mergedCharacters = (primary.characters + secondary.characters)
            .distinctBy { it.name.trim().lowercase() }
        val mergedRelations = (primary.characterRelations + secondary.characterRelations)
            .distinctBy {
                listOf(
                    it.fromName.trim().lowercase(),
                    it.toName.trim().lowercase(),
                    it.label.trim().lowercase()
                )
            }

        return primary.copy(
            isbn = primary.isbn ?: secondary.isbn,
            publisher = primary.publisher ?: secondary.publisher,
            publishedYear = primary.publishedYear ?: secondary.publishedYear,
            totalPages = if (primary.totalPages > 0) primary.totalPages else secondary.totalPages,
            narrator = primary.narrator ?: secondary.narrator,
            totalDurationMinutes = if (primary.totalDurationMinutes > 0) {
                primary.totalDurationMinutes
            } else {
                secondary.totalDurationMinutes
            },
            coverUrl = primary.coverUrl ?: secondary.coverUrl,
            description = primary.description ?: secondary.description,
            rating = primary.rating ?: secondary.rating,
            halfStarRating = primary.halfStarRating ?: secondary.halfStarRating,
            reviewComment = primary.reviewComment ?: secondary.reviewComment,
            isFavorite = primary.isFavorite || secondary.isFavorite,
            isOwned = primary.isOwned || secondary.isOwned,
            tags = primary.tags.ifBlank { secondary.tags },
            rereadCount = maxOf(primary.rereadCount, secondary.rereadCount),
            lentTo = primary.lentTo ?: secondary.lentTo,
            lentAt = primary.lentAt ?: secondary.lentAt,
            startedAt = primary.startedAt ?: secondary.startedAt,
            finishedAt = primary.finishedAt ?: secondary.finishedAt,
            history = mergedHistory,
            characters = mergedCharacters,
            characterRelations = mergedRelations
        )
    }
}
