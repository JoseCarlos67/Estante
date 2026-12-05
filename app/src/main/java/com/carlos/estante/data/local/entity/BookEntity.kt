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
    val reviewComment: String? = null,
    /** Stored as LocalDate.toEpochDay() */
    val startedAt: Long? = null,
    /** Stored as LocalDate.toEpochDay() */
    val finishedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isAudiobook: Boolean
        get() = format == BookFormat.AUDIOBOOK

    val progressFraction: Float
        get() = when {
            status == ReadingStatus.READ -> 1f
            isAudiobook && totalDurationMinutes > 0 ->
                (currentDurationMinutes.toFloat() / totalDurationMinutes.toFloat()).coerceIn(0f, 1f)
            totalPages > 0 ->
                (currentPage.toFloat() / totalPages.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt()
}
