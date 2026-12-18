package com.carlos.estante.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.ReadingStatus

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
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
    /** Comma-separated custom tags/shelves (e.g. "Ficção Científica, Clássicos") */
    val tags: String = "",
    val seriesName: String? = null,
    val seriesOrder: Float? = null,
    val rereadCount: Int = 0,
    val lentTo: String? = null,
    /** Stored as LocalDate.toEpochDay() */
    val lentAt: Long? = null,
    /** Stored as LocalDate.toEpochDay() */
    val startedAt: Long? = null,
    /** Stored as LocalDate.toEpochDay() */
    val finishedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isAudiobook: Boolean
        get() = format == BookFormat.AUDIOBOOK

    /** Exact star rating in 0.5 increments (0.5..5.0), falling back to legacy integer rating. */
    val effectiveRating: Float?
        get() = (halfStarRating ?: rating?.toFloat())?.coerceIn(0.5f, 5f)

    val tagList: List<String>
        get() = tags.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }

    val isLent: Boolean
        get() = !lentTo.isNullOrBlank()

    val formattedSeriesLabel: String?
        get() {
            val name = seriesName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val ord = seriesOrder?.takeIf { it > 0f } ?: return name
            val numStr = if (ord % 1f == 0f) ord.toInt().toString() else ord.toString()
            return "$name · #$numStr"
        }

    val progressFraction: Float
        get() = when {
            status == ReadingStatus.READ -> 1f
            isAudiobook -> if (totalDurationMinutes > 0) {
                (currentDurationMinutes.toFloat() / totalDurationMinutes.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            totalPages > 0 ->
                (currentPage.toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    val progressPercent: Int
        get() = kotlin.math.round(progressFraction * 100f).toInt().coerceIn(0, 100)
}
