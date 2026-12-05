package com.carlos.estante.domain

import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StatsCalculatorTest {

    @Test
    fun `calculates yearly reads, pages, formats and monthly histogram`() {
        val books = listOf(
            BookEntity(
                id = 1,
                title = "Livro 1",
                authors = "Autor 1",
                totalPages = 200,
                currentPage = 200,
                format = BookFormat.PHYSICAL,
                status = ReadingStatus.READ,
                finishedAt = LocalDate.of(2026, 2, 14).toEpochDay()
            ),
            BookEntity(
                id = 2,
                title = "Livro 2",
                authors = "Autor 2",
                totalPages = 350,
                currentPage = 350,
                format = BookFormat.KINDLE,
                status = ReadingStatus.READ,
                finishedAt = LocalDate.of(2026, 2, 28).toEpochDay()
            ),
            BookEntity(
                id = 3,
                title = "Livro 3",
                authors = "Autor 3",
                totalPages = 180,
                currentPage = 90,
                format = BookFormat.MOBILE,
                status = ReadingStatus.READING,
                startedAt = LocalDate.of(2026, 12, 1).toEpochDay()
            ),
            BookEntity(
                id = 4,
                title = "Livro Ano Passado",
                authors = "Autor 4",
                totalPages = 400,
                currentPage = 400,
                format = BookFormat.PHYSICAL,
                status = ReadingStatus.READ,
                finishedAt = LocalDate.of(2025, 8, 10).toEpochDay()
            )
        )

        val stats = StatsCalculator.calculate(books, year = 2026)

        assertEquals(4, stats.totalBooks)
        assertEquals(2, stats.booksReadThisYear)
        assertEquals(1, stats.booksCurrentlyReading)
        assertEquals(550, stats.totalPagesReadThisYear)
        assertEquals(1040, stats.totalPagesReadAllTime)
        assertEquals(2, stats.countByFormat[BookFormat.PHYSICAL])
        assertEquals(1, stats.countByFormat[BookFormat.KINDLE])
        assertEquals(1, stats.countByFormat[BookFormat.MOBILE])
        assertEquals(2, stats.monthlyBooksFinished[1]) // February
        assertEquals(0, stats.monthlyBooksFinished[0]) // January
    }
}
