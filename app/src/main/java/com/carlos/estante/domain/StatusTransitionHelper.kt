package com.carlos.estante.domain

import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import java.time.LocalDate

data class StatusTransitionResult(
    val updatedBook: BookEntity,
    val autoHistoryType: HistoryEntryType?,
    val autoHistoryNote: String?
)

object StatusTransitionHelper {

    /**
     * Applies status transition rules:
     * - Marking as READING automatically sets startedAt = today (if not already set, or if restarting from WANT_TO_READ/ABANDONED/READ)
     * - Marking as READ automatically sets finishedAt = today, and sets currentPage = totalPages if totalPages > 0
     */
    fun transitionStatus(
        book: BookEntity,
        newStatus: ReadingStatus,
        today: LocalDate = LocalDate.now(),
        nowMillis: Long = System.currentTimeMillis()
    ): StatusTransitionResult {
        if (book.status == newStatus) {
            return StatusTransitionResult(book, null, null)
        }

        val todayEpochDay = today.toEpochDay()

        return when (newStatus) {
            ReadingStatus.READING -> {
                val newStartedAt = todayEpochDay
                val newFinishedAt = if (book.status == ReadingStatus.READ) null else book.finishedAt
                val updated = book.copy(
                    status = ReadingStatus.READING,
                    startedAt = newStartedAt,
                    finishedAt = newFinishedAt,
                    updatedAt = nowMillis
                )
                StatusTransitionResult(
                    updatedBook = updated,
                    autoHistoryType = HistoryEntryType.STARTED,
                    autoHistoryNote = "Leitura iniciada"
                )
            }

            ReadingStatus.READ -> {
                val updatedPage = if (book.totalPages > 0) book.totalPages else book.currentPage
                val updatedDuration = if (book.totalDurationMinutes > 0) {
                    book.totalDurationMinutes
                } else {
                    book.currentDurationMinutes
                }
                val updated = book.copy(
                    status = ReadingStatus.READ,
                    startedAt = book.startedAt ?: todayEpochDay,
                    finishedAt = todayEpochDay,
                    currentPage = updatedPage,
                    currentDurationMinutes = updatedDuration,
                    updatedAt = nowMillis
                )
                StatusTransitionResult(
                    updatedBook = updated,
                    autoHistoryType = HistoryEntryType.FINISHED,
                    autoHistoryNote = "Leitura concluída"
                )
            }

            ReadingStatus.WANT_TO_READ -> {
                val updated = book.copy(
                    status = ReadingStatus.WANT_TO_READ,
                    startedAt = null,
                    finishedAt = null,
                    currentPage = 0,
                    currentDurationMinutes = 0,
                    updatedAt = nowMillis
                )
                StatusTransitionResult(
                    updatedBook = updated,
                    autoHistoryType = null,
                    autoHistoryNote = null
                )
            }

            ReadingStatus.ABANDONED -> {
                val updated = book.copy(
                    status = ReadingStatus.ABANDONED,
                    updatedAt = nowMillis
                )
                StatusTransitionResult(
                    updatedBook = updated,
                    autoHistoryType = HistoryEntryType.STATUS_CHANGE,
                    autoHistoryNote = "Leitura marcada como abandonada"
                )
            }
        }
    }

    /**
     * Resolves pageNumber and percentage consistently given the book's totalPages.
     */
    fun resolveProgress(
        pageInput: Int?,
        percentageInput: Float?,
        totalPages: Int
    ): Pair<Int?, Float?> {
        if (pageInput != null) {
            val clampedPage = if (totalPages > 0) pageInput.coerceIn(0, totalPages) else pageInput.coerceAtLeast(0)
            val pct = if (totalPages > 0) {
                ((clampedPage.toFloat() / totalPages.toFloat()) * 100f).coerceIn(0f, 100f)
            } else {
                percentageInput?.coerceIn(0f, 100f)
            }
            return clampedPage to pct
        }

        if (percentageInput != null) {
            val clampedPct = percentageInput.coerceIn(0f, 100f)
            val derivedPage = if (totalPages > 0) {
                ((clampedPct / 100f) * totalPages).toInt().coerceIn(0, totalPages)
            } else {
                null
            }
            return derivedPage to clampedPct
        }

        return null to null
    }

    /**
     * Resolves durationMinutes and percentage consistently given totalDurationMinutes.
     */
    fun resolveAudioProgress(
        durationInput: Int?,
        percentageInput: Float?,
        totalDurationMinutes: Int
    ): Pair<Int?, Float?> {
        if (durationInput != null) {
            val clamped = if (totalDurationMinutes > 0) {
                durationInput.coerceIn(0, totalDurationMinutes)
            } else {
                durationInput.coerceAtLeast(0)
            }
            val pct = if (totalDurationMinutes > 0) {
                ((clamped.toFloat() / totalDurationMinutes.toFloat()) * 100f).coerceIn(0f, 100f)
            } else {
                percentageInput?.coerceIn(0f, 100f)
            }
            return clamped to pct
        }

        if (percentageInput != null) {
            val clampedPct = percentageInput.coerceIn(0f, 100f)
            val derivedMinutes = if (totalDurationMinutes > 0) {
                ((clampedPct / 100f) * totalDurationMinutes).toInt().coerceIn(0, totalDurationMinutes)
            } else {
                null
            }
            return derivedMinutes to clampedPct
        }

        return null to null
    }

    /**
     * Normalizes an ISBN string by stripping hyphens and spaces.
     * Returns null if not a valid 10 or 13 character ISBN format.
     */
    fun normalizeIsbn(raw: String): String? {
        val cleaned = raw.replace("-", "").replace(" ", "").trim().uppercase()
        val isIsbn13 = cleaned.length == 13 && cleaned.all { it.isDigit() }
        val isIsbn10 = cleaned.length == 10 &&
            cleaned.substring(0, 9).all { it.isDigit() } &&
            (cleaned[9].isDigit() || cleaned[9] == 'X')
        return if (isIsbn13 || isIsbn10) cleaned else null
    }
}
