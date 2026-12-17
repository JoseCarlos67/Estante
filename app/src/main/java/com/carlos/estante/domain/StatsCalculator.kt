package com.carlos.estante.domain

import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.ReadingHistoryEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.ReadingStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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
    val monthlyBooksFinished: List<Int>,
    val averageRatingThisYear: Float? = null,
    val averageRatingAllTime: Float? = null,
    val averagePagesPerDay: Float = 0f,
    val averageBooksPerMonth: Float = 0f,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val topAuthors: List<Pair<String, Int>> = emptyList(),
    val topPublishers: List<Pair<String, Int>> = emptyList(),
    val favoriteBooksInYear: List<BookEntity> = emptyList(),
    val totalFavorites: Int = 0,
    val totalLent: Int = 0
)

object StatsCalculator {
    fun calculate(
        books: List<BookEntity>,
        year: Int = LocalDate.now().year,
        history: List<ReadingHistoryEntity> = emptyList(),
        today: LocalDate = LocalDate.now()
    ): ReadingStats {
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

        val pagesReadThisYear = finishedInYear
            .filterNot { it.isAudiobook }
            .sumOf { it.totalPages.coerceAtLeast(it.currentPage).coerceAtLeast(0) }
        val pagesReadAllTime = books
            .filterNot { it.isAudiobook }
            .sumOf { book ->
                when (book.status) {
                    ReadingStatus.READ -> book.totalPages.coerceAtLeast(book.currentPage).coerceAtLeast(0)
                    else -> book.currentPage.coerceAtLeast(0)
                }
            }

        val audioMinutesThisYear = books.filter { it.isAudiobook }.sumOf { book ->
            val finishedYear = book.finishedAt?.let { LocalDate.ofEpochDay(it).year }
            val finishedThisYear = book.status == ReadingStatus.READ && finishedYear == year
            val startedThisYear = book.startedAt != null &&
                LocalDate.ofEpochDay(book.startedAt).year == year
            when {
                finishedThisYear -> book.totalDurationMinutes.coerceAtLeast(book.currentDurationMinutes).coerceAtLeast(0)
                // Only count in-progress audio in startedYear if it wasn't finished in another year
                startedThisYear && (book.status != ReadingStatus.READ || finishedYear == null) ->
                    book.currentDurationMinutes.coerceAtLeast(0)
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

        val ratingsInYear = finishedInYear.mapNotNull { it.effectiveRating }
        val ratingsAllTime = books.mapNotNull { it.effectiveRating }
        val avgRatingYear = ratingsInYear.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        val avgRatingAll = ratingsAllTime.takeIf { it.isNotEmpty() }?.average()?.toFloat()

        val daysElapsed = if (year == today.year) {
            today.dayOfYear.coerceAtLeast(1)
        } else {
            java.time.Year.of(year).length()
        }
        val monthsElapsed = if (year == today.year) today.monthValue.coerceAtLeast(1) else 12
        val avgPagesPerDay = pagesReadThisYear.toFloat() / daysElapsed.toFloat()
        val avgBooksPerMonth = finishedInYear.size.toFloat() / monthsElapsed.toFloat()

        val (currentStreak, longestStreak) = calculateStreaks(history, today)

        val readBooks = books.filter { it.status == ReadingStatus.READ }
        val topAuthors = readBooks
            .flatMap { it.authors.split(",").map { a -> a.trim() } }
            .filter { it.isNotEmpty() && !it.equals("Autor desconhecido", ignoreCase = true) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(5)
            .map { it.key to it.value }

        val topPublishers = readBooks
            .mapNotNull { it.publisher?.trim()?.takeIf { p -> p.isNotEmpty() } }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(5)
            .map { it.key to it.value }

        val favoriteBooksInYear = finishedInYear
            .sortedWith(
                compareByDescending<BookEntity> { it.isFavorite }
                    .thenByDescending { it.effectiveRating ?: 0f }
                    .thenByDescending { it.finishedAt ?: 0L }
            )
            .take(4)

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
            monthlyBooksFinished = monthly,
            averageRatingThisYear = avgRatingYear,
            averageRatingAllTime = avgRatingAll,
            averagePagesPerDay = avgPagesPerDay,
            averageBooksPerMonth = avgBooksPerMonth,
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            topAuthors = topAuthors,
            topPublishers = topPublishers,
            favoriteBooksInYear = favoriteBooksInYear,
            totalFavorites = books.count { it.isFavorite },
            totalLent = books.count { it.isLent }
        )
    }

    private fun calculateStreaks(
        history: List<ReadingHistoryEntity>,
        today: LocalDate
    ): Pair<Int, Int> {
        if (history.isEmpty()) return 0 to 0
        val zone = ZoneId.systemDefault()
        val uniqueDays = history
            .map { Instant.ofEpochMilli(it.recordedAt).atZone(zone).toLocalDate() }
            .distinct()
            .sorted()

        var longest = 1
        var run = 1
        for (i in 1 until uniqueDays.size) {
            if (uniqueDays[i] == uniqueDays[i - 1].plusDays(1)) {
                run++
                if (run > longest) longest = run
            } else {
                run = 1
            }
        }

        val daySet = uniqueDays.toHashSet()
        var cursor = when {
            today in daySet -> today
            today.minusDays(1) in daySet -> today.minusDays(1)
            else -> return 0 to longest
        }
        var current = 0
        while (cursor in daySet) {
            current++
            cursor = cursor.minusDays(1)
        }
        return current to longest
    }
}
