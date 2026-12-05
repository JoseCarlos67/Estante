package com.carlos.estante.data.backup

import com.carlos.estante.data.local.entity.BookWithHistory
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportToJson(
        booksWithHistory: List<BookWithHistory>,
        annualGoal: Int,
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val backup = EstanteBackup(
            schemaVersion = 1,
            exportedAt = exportedAt,
            annualReadingGoal = annualGoal,
            books = booksWithHistory.map { it.toBackupBook() }
        )
        return json.encodeToString(backup)
    }

    fun parseFromJson(rawJson: String): Result<EstanteBackup> = runCatching {
        json.decodeFromString<EstanteBackup>(rawJson)
    }
}
