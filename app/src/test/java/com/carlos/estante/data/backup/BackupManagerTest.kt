package com.carlos.estante.data.backup

import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.BookWithHistory
import com.carlos.estante.data.local.entity.ReadingHistoryEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupManagerTest {

    @Test
    fun `exportToJson and parseFromJson preserve books, notes and annual goal`() {
        val manager = BackupManager()
        val book = BookEntity(
            id = 10,
            title = "O Nome do Vento",
            authors = "Patrick Rothfuss",
            isbn = "9788599296493",
            totalPages = 656,
            currentPage = 120,
            format = BookFormat.KINDLE,
            status = ReadingStatus.READING,
            rating = 5,
            reviewComment = "Fantasia envolvente",
            startedAt = LocalDate.of(2026, 12, 1).toEpochDay()
        )
        val history = listOf(
            ReadingHistoryEntity(
                id = 1,
                bookId = 10,
                recordedAt = 1700000000000L,
                pageNumber = 120,
                percentage = 18.29f,
                note = "Ótima introdução na pousada Marco do Percurso.",
                entryType = HistoryEntryType.PROGRESS
            )
        )

        val json = manager.exportToJson(
            booksWithHistory = listOf(BookWithHistory(book, history)),
            annualGoal = 24
        )
        val parsed = manager.parseFromJson(json)

        assertTrue(parsed.isSuccess)
        val backup = parsed.getOrThrow()
        assertEquals(24, backup.annualReadingGoal)
        assertEquals(1, backup.books.size)
        assertEquals("O Nome do Vento", backup.books[0].title)
        assertEquals(BookFormat.KINDLE, backup.books[0].format)
        assertEquals(1, backup.books[0].history.size)
        assertEquals("Ótima introdução na pousada Marco do Percurso.", backup.books[0].history[0].note)
    }
}
