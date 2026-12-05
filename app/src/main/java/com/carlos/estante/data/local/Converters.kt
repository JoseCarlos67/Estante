package com.carlos.estante.data.local

import androidx.room.TypeConverter
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus

class Converters {
    @TypeConverter
    fun fromBookFormat(value: BookFormat): String = value.name

    @TypeConverter
    fun toBookFormat(value: String): BookFormat =
        runCatching { BookFormat.valueOf(value) }.getOrDefault(BookFormat.PHYSICAL)

    @TypeConverter
    fun fromReadingStatus(value: ReadingStatus): String = value.name

    @TypeConverter
    fun toReadingStatus(value: String): ReadingStatus =
        runCatching { ReadingStatus.valueOf(value) }.getOrDefault(ReadingStatus.WANT_TO_READ)

    @TypeConverter
    fun fromHistoryEntryType(value: HistoryEntryType): String = value.name

    @TypeConverter
    fun toHistoryEntryType(value: String): HistoryEntryType =
        runCatching { HistoryEntryType.valueOf(value) }.getOrDefault(HistoryEntryType.PROGRESS)
}
