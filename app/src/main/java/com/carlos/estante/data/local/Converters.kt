package com.carlos.estante.data.local

import androidx.room.TypeConverter
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.CharacterRole
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.data.local.model.RelationType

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

    @TypeConverter
    fun fromCharacterRole(value: CharacterRole): String = value.name

    @TypeConverter
    fun toCharacterRole(value: String): CharacterRole =
        runCatching { CharacterRole.valueOf(value) }.getOrDefault(CharacterRole.SUPPORTING)

    @TypeConverter
    fun fromRelationType(value: RelationType): String = value.name

    @TypeConverter
    fun toRelationType(value: String): RelationType =
        runCatching { RelationType.valueOf(value) }.getOrDefault(RelationType.NEUTRAL)
}
