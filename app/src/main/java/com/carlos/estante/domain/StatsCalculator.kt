package com.carlos.estante.domain

import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.ReadingStatus
import java.time.LocalDate

data class ReadingStats(
    val year: Int,
    val totalBooks: Int,
    val booksReadThisYear: Int,
    val booksCurrentlyReading: Int,
    val totalPagesReadThisYear: Int,
    val totalPagesReadAllTime: Int,
    val totalAudioMinutesThisYear: Int,
    val totalAudioMinutesAllTime: Int,
    val countByFormat: Map<BookFormat, Int>,
    val countByStatus: Map<ReadingStatus, Int>,
    /** 12 elements, index 0 = January .. index 11 = December */
    val monthlyBooksFinished: List<Int>
)

object StatsCalculator {
    fun calculate(books: List<BookEntity>, year: Int = LocalDate.now().year): ReadingStats {
        val finishedInYear = books.filter { book ->
            book.status == ReadingStatus.READ &&
                book.finishedAt != null &&
                LocalDate.ofEpochDay(book.finishedAt).year == year
        }

        val monthly = MutableList(12) { 0 }
        finishedInYear.forEach { book ->
            val monthIndex = LocalDate.ofEpochDay(book.finishedAt!!).monthValue - 1
            if (monthIndex in 0..11) {
                monthly[monthIndex] = monthly[monthIndex] + 1
            }
        }

        val pagesReadThisYear = finishedInYear.sumOf { it.totalPages.coerceAtLeast(0) }
        val pagesReadAllTime = books.sumOf { book ->
            when (book.status) {
                ReadingStatus.READ -> book.totalPages.coerceAtLeast(book.currentPage)
                else -> book.currentPage.coerceAtLeast(0)
            }
        }

        val audioMinutesThisYear = books.filter { it.isAudiobook }.sumOf { book ->
            val finishedThisYear = book.status == ReadingStatus.READ &&
                book.finishedAt != null &&
                LocalDate.ofEpochDay(book.finishedAt).year == year
            val startedThisYear = book.startedAt != null &&
                LocalDate.ofEpochDay(book.startedAt).year == year
            when {
                finishedThisYear -> book.totalDurationMinutes.coerceAtLeast(book.currentDurationMinutes)
                startedThisYear -> book.currentDurationMinutes.coerceAtLeast(0)
                else -> 0
            }
        }

        val audioMinutesAllTime = books.filter { it.isAudiobook }.sumOf { book ->
            when (book.status) {
                ReadingStatus.READ -> book.totalDurationMinutes.coerceAtLeast(book.currentDurationMinutes)
                else -> book.currentDurationMinutes.coerceAtLeast(0)
            }
        }

        val byFormat = BookFormat.entries.associateWith { format ->
            books.count { it.format == format }
        }
        val byStatus = ReadingStatus.entries.associateWith { status ->
            books.count { it.status == status }
        }

        return ReadingStats(
            year = year,
            totalBooks = books.size,
            booksReadThisYear = finishedInYear.size,
            booksCurrentlyReading = books.count { it.status == ReadingStatus.READING },
            totalPagesReadThisYear = pagesReadThisYear,
            totalPagesReadAllTime = pagesReadAllTime,
            totalAudioMinutesThisYear = audioMinutesThisYear,
            totalAudioMinutesAllTime = audioMinutesAllTime,
            countByFormat = byFormat,
            countByStatus = byStatus,
            monthlyBooksFinished = monthly
        )
    }
}
