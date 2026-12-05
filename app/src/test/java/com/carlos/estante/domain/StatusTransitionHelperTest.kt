package com.carlos.estante.domain

import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class StatusTransitionHelperTest {

    @Test
    fun `marking book as READING automatically sets startedAt to today`() {
        val book = BookEntity(
            id = 1,
            title = "Dom Casmurro",
            authors = "Machado de Assis",
            totalPages = 256,
            status = ReadingStatus.WANT_TO_READ
        )
        val today = LocalDate.of(2026, 12, 3)

        val result = StatusTransitionHelper.transitionStatus(book, ReadingStatus.READING, today)

        assertEquals(ReadingStatus.READING, result.updatedBook.status)
        assertEquals(today.toEpochDay(), result.updatedBook.startedAt)
        assertNull(result.updatedBook.finishedAt)
        assertEquals(HistoryEntryType.STARTED, result.autoHistoryType)
    }

    @Test
    fun `marking book as READ automatically sets finishedAt to today and completes pages`() {
        val startDate = LocalDate.of(2026, 11, 10)
        val finishDate = LocalDate.of(2026, 12, 3)
        val book = BookEntity(
            id = 1,
            title = "Grande Sertão: Veredas",
            authors = "Guimarães Rosa",
            totalPages = 608,
            currentPage = 420,
            status = ReadingStatus.READING,
            startedAt = startDate.toEpochDay()
        )

        val result = StatusTransitionHelper.transitionStatus(book, ReadingStatus.READ, finishDate)

        assertEquals(ReadingStatus.READ, result.updatedBook.status)
        assertEquals(startDate.toEpochDay(), result.updatedBook.startedAt)
        assertEquals(finishDate.toEpochDay(), result.updatedBook.finishedAt)
        assertEquals(608, result.updatedBook.currentPage)
        assertEquals(HistoryEntryType.FINISHED, result.autoHistoryType)
    }

    @Test
    fun `resolveProgress computes percentage from page and page from percentage`() {
        val (page1, pct1) = StatusTransitionHelper.resolveProgress(
            pageInput = 100,
            percentageInput = null,
            totalPages = 400
        )
        assertEquals(100, page1)
        assertEquals(25f, pct1!!, 0.01f)

        val (page2, pct2) = StatusTransitionHelper.resolveProgress(
            pageInput = null,
            percentageInput = 50f,
            totalPages = 300
        )
        assertEquals(150, page2)
        assertEquals(50f, pct2!!, 0.01f)
    }

    @Test
    fun `normalizeIsbn validates and cleans ISBN-13 and ISBN-10`() {
        assertEquals("9788535914849", StatusTransitionHelper.normalizeIsbn("978-85-359-1484-9"))
        assertEquals("8535914846", StatusTransitionHelper.normalizeIsbn("85-359-1484-6"))
        assertEquals("030640615X", StatusTransitionHelper.normalizeIsbn("0-306-40615-x"))
        assertNull(StatusTransitionHelper.normalizeIsbn("Dom Casmurro"))
        assertNull(StatusTransitionHelper.normalizeIsbn("12345"))
    }

    @Test
    fun `audiobook progress resolves duration and marks finished duration on READ`() {
        val (dur, pct) = StatusTransitionHelper.resolveAudioProgress(
            durationInput = 150,
            percentageInput = null,
            totalDurationMinutes = 600
        )
        assertEquals(150, dur)
        assertEquals(25f, pct!!, 0.01f)

        val audiobook = BookEntity(
            id = 2,
            title = "Duna",
            authors = "Frank Herbert",
            format = BookFormat.AUDIOBOOK,
            narrator = "Narrador Teste",
            totalDurationMinutes = 1260,
            currentDurationMinutes = 400,
            status = ReadingStatus.READING
        )
        val result = StatusTransitionHelper.transitionStatus(
            book = audiobook,
            newStatus = ReadingStatus.READ,
            today = LocalDate.of(2026, 12, 3)
        )
        assertEquals(1260, result.updatedBook.currentDurationMinutes)
        assertEquals(ReadingStatus.READ, result.updatedBook.status)
    }
}
