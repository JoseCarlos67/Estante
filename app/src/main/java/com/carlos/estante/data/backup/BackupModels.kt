package com.carlos.estante.data.backup

import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.BookWithHistory
import com.carlos.estante.data.local.entity.ReadingHistoryEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import kotlinx.serialization.Serializable

@Serializable
data class EstanteBackup(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val annualReadingGoal: Int = 12,
    val books: List<BackupBook> = emptyList()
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
    val rereadCount: Int = 0,
    val lentTo: String? = null,
    val lentAt: Long? = null,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val history: List<BackupHistoryEntry> = emptyList()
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

fun BookWithHistory.toBackupBook(): BackupBook = BackupBook(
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
    }
)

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
