package com.carlos.estante.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

data class BookWithHistory(
    @Embedded
    val book: BookEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "bookId"
    )
    val history: List<ReadingHistoryEntity>
)
