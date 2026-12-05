package com.carlos.estante.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.carlos.estante.data.local.model.HistoryEntryType

@Entity(
    tableName = "reading_history",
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
data class ReadingHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val bookId: Long,
    /** Epoch milliseconds when this entry was recorded */
    val recordedAt: Long = System.currentTimeMillis(),
    val pageNumber: Int? = null,
    val durationMinutes: Int? = null,
    val percentage: Float? = null,
    val note: String = "",
    val entryType: HistoryEntryType = HistoryEntryType.PROGRESS
)
