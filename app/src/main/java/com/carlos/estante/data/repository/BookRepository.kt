package com.carlos.estante.data.repository

import com.carlos.estante.data.backup.BackupManager
import com.carlos.estante.data.backup.CsvImportSummary
import com.carlos.estante.data.backup.SkoobCsvImporter
import com.carlos.estante.data.backup.toBackupBook
import com.carlos.estante.data.backup.toEntityPair
import com.carlos.estante.data.remote.BookLookupService
import com.carlos.estante.data.local.AppColorPalette
import com.carlos.estante.data.local.AppThemeMode
import com.carlos.estante.data.local.BookDao
import com.carlos.estante.data.local.ShelfViewMode
import com.carlos.estante.data.local.UserPreferencesRepository
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.ReadingHistoryEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.domain.StatusTransitionHelper
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger

class BookRepository(
    private val bookDao: BookDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val backupManager: BackupManager = BackupManager()
) {
    fun observeAllBooks(): Flow<List<BookEntity>> = bookDao.observeAllBooks()

    fun observeNoteCounts(): Flow<Map<Long, Int>> =
        bookDao.observeNoteCountsByBook().map { list ->
            list.associate { it.bookId to it.noteCount }
        }

    fun observeRecentHistory(): Flow<List<ReadingHistoryEntity>> =
        bookDao.observeRecentHistory()

    fun observeBook(bookId: Long): Flow<BookEntity?> = bookDao.observeBook(bookId)

    fun observeHistoryForBook(bookId: Long): Flow<List<ReadingHistoryEntity>> =
        bookDao.observeHistoryForBook(bookId)

    val annualReadingGoal: Flow<Int> = preferencesRepository.annualReadingGoal

    val initialThemeMode: AppThemeMode
        get() = preferencesRepository.initialThemeMode

    val initialColorPalette: AppColorPalette
        get() = preferencesRepository.initialColorPalette

    val initialShelfViewMode: ShelfViewMode
        get() = preferencesRepository.initialShelfViewMode

    val themeMode: Flow<AppThemeMode> = preferencesRepository.themeMode

    val colorPalette: Flow<AppColorPalette> = preferencesRepository.colorPalette

    val shelfViewMode: Flow<ShelfViewMode> = preferencesRepository.shelfViewMode

    val lastDriveBackupAt: Flow<Long?> = preferencesRepository.lastDriveBackupAt

    val autoDriveBackupEnabled: Flow<Boolean> = preferencesRepository.autoDriveBackupEnabled

    val driveAccountEmail: Flow<String?> = preferencesRepository.driveAccountEmail

    suspend fun getDriveAccountEmail(): String? = preferencesRepository.getDriveAccountEmail()

    suspend fun setAnnualReadingGoal(goal: Int) {
        preferencesRepository.setAnnualReadingGoal(goal)
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        preferencesRepository.setThemeMode(mode)
    }

    suspend fun setColorPalette(palette: AppColorPalette) {
        preferencesRepository.setColorPalette(palette)
    }

    suspend fun setShelfViewMode(mode: ShelfViewMode) {
        preferencesRepository.setShelfViewMode(mode)
    }

    suspend fun setLastDriveBackupAt(timestampMillis: Long) {
        preferencesRepository.setLastDriveBackupAt(timestampMillis)
    }

    suspend fun setAutoDriveBackupEnabled(enabled: Boolean) {
        preferencesRepository.setAutoDriveBackupEnabled(enabled)
    }

    suspend fun setDriveAccountEmail(email: String?) {
        preferencesRepository.setDriveAccountEmail(email)
    }

    suspend fun addBook(book: BookEntity, today: LocalDate = LocalDate.now()): Long {
        val now = System.currentTimeMillis()
        val todayEpochDay = today.toEpochDay()
        val prepared = when (book.status) {
            ReadingStatus.READING -> book.copy(
                startedAt = book.startedAt ?: todayEpochDay,
                createdAt = now,
                updatedAt = now
            )
            ReadingStatus.READ -> book.copy(
                startedAt = book.startedAt ?: todayEpochDay,
                finishedAt = book.finishedAt ?: todayEpochDay,
                currentPage = if (book.totalPages > 0) book.totalPages else book.currentPage,
                currentDurationMinutes = if (book.totalDurationMinutes > 0) {
                    book.totalDurationMinutes
                } else {
                    book.currentDurationMinutes
                },
                createdAt = now,
                updatedAt = now
            )
            else -> book.copy(createdAt = now, updatedAt = now)
        }
        val bookId = bookDao.insertBook(prepared)

        when (prepared.status) {
            ReadingStatus.READING -> {
                bookDao.insertHistoryEntry(
                    ReadingHistoryEntity(
                        bookId = bookId,
                        recordedAt = now,
                        pageNumber = prepared.currentPage.takeIf { it > 0 },
                        note = "Leitura iniciada",
                        entryType = HistoryEntryType.STARTED
                    )
                )
            }
            ReadingStatus.READ -> {
                bookDao.insertHistoryEntry(
                    ReadingHistoryEntity(
                        bookId = bookId,
                        recordedAt = now,
                        pageNumber = prepared.totalPages.takeIf { it > 0 },
                        percentage = 100f,
                        note = "Leitura concluída",
                        entryType = HistoryEntryType.FINISHED
                    )
                )
            }
            else -> Unit
        }
        return bookId
    }

    suspend fun updateBook(book: BookEntity) {
        bookDao.updateBook(book.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateBookStatus(
        bookId: Long,
        newStatus: ReadingStatus,
        today: LocalDate = LocalDate.now()
    ) {
        val current = bookDao.getBookById(bookId) ?: return
        val now = System.currentTimeMillis()
        val transition = StatusTransitionHelper.transitionStatus(
            book = current,
            newStatus = newStatus,
            today = today,
            nowMillis = now
        )
        bookDao.updateBook(transition.updatedBook)
        if (newStatus == ReadingStatus.WANT_TO_READ) {
            val startOfTodayMillis = today
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            bookDao.deleteAutoStatusEntriesSince(bookId, startOfTodayMillis)
        }
        if (transition.autoHistoryType != null && transition.autoHistoryNote != null) {
            bookDao.insertHistoryEntry(
                ReadingHistoryEntity(
                    bookId = bookId,
                    recordedAt = now,
                    pageNumber = transition.updatedBook.currentPage.takeIf { it > 0 },
                    percentage = if (transition.updatedBook.totalPages > 0) {
                        transition.updatedBook.progressFraction * 100f
                    } else if (newStatus == ReadingStatus.READ) {
                        100f
                    } else {
                        null
                    },
                    note = transition.autoHistoryNote,
                    entryType = transition.autoHistoryType
                )
            )
        }
    }

    suspend fun updateBookFormat(bookId: Long, format: BookFormat) {
        val current = bookDao.getBookById(bookId) ?: return
        bookDao.updateBook(current.copy(format = format, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateBookTotalTarget(
        bookId: Long,
        totalPages: Int? = null,
        totalDurationMinutes: Int? = null
    ) {
        val current = bookDao.getBookById(bookId) ?: return
        val newTotalPages = totalPages?.coerceAtLeast(0) ?: current.totalPages
        val newTotalDuration = totalDurationMinutes?.coerceAtLeast(0) ?: current.totalDurationMinutes

        val adjustedPage = when {
            current.status == ReadingStatus.READ && newTotalPages > 0 -> newTotalPages
            newTotalPages > 0 -> current.currentPage.coerceIn(0, newTotalPages)
            else -> current.currentPage
        }
        val adjustedDuration = when {
            current.status == ReadingStatus.READ && newTotalDuration > 0 -> newTotalDuration
            newTotalDuration > 0 -> current.currentDurationMinutes.coerceIn(0, newTotalDuration)
            else -> current.currentDurationMinutes
        }

        bookDao.updateBook(
            current.copy(
                totalPages = newTotalPages,
                currentPage = adjustedPage,
                totalDurationMinutes = newTotalDuration,
                currentDurationMinutes = adjustedDuration,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateBookRatingAndReview(bookId: Long, rating: Float?, reviewComment: String?) {
        val current = bookDao.getBookById(bookId) ?: return
        val snapped = rating?.let { (kotlin.math.round(it * 2f) / 2f).coerceIn(0.5f, 5f) }
        bookDao.updateBook(
            current.copy(
                rating = snapped?.let { kotlin.math.round(it).toInt().coerceIn(1, 5) },
                halfStarRating = snapped,
                reviewComment = reviewComment?.trim()?.takeIf { it.isNotEmpty() },
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleFavorite(bookId: Long) {
        val current = bookDao.getBookById(bookId) ?: return
        bookDao.updateBook(
            current.copy(
                isFavorite = !current.isFavorite,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleOwned(bookId: Long) {
        val current = bookDao.getBookById(bookId) ?: return
        bookDao.updateBook(
            current.copy(
                isOwned = !current.isOwned,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateBookTags(bookId: Long, tags: List<String>) {
        val current = bookDao.getBookById(bookId) ?: return
        val cleaned = tags.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .joinToString(", ")
        bookDao.updateBook(
            current.copy(
                tags = cleaned,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateBookLoan(bookId: Long, lentTo: String?, lentAt: Long?) {
        val current = bookDao.getBookById(bookId) ?: return
        val cleanBorrower = lentTo?.trim()?.takeIf { it.isNotEmpty() }
        bookDao.updateBook(
            current.copy(
                lentTo = cleanBorrower,
                lentAt = if (cleanBorrower != null) (lentAt ?: LocalDate.now().toEpochDay()) else null,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun startReread(bookId: Long, today: LocalDate = LocalDate.now()) {
        val current = bookDao.getBookById(bookId) ?: return
        val now = System.currentTimeMillis()
        val nextReread = current.rereadCount + 1
        bookDao.runInTransaction {
            bookDao.updateBook(
                current.copy(
                    status = ReadingStatus.READING,
                    currentPage = 0,
                    currentDurationMinutes = 0,
                    rereadCount = nextReread,
                    startedAt = today.toEpochDay(),
                    finishedAt = null,
                    updatedAt = now
                )
            )
            bookDao.insertHistoryEntry(
                ReadingHistoryEntity(
                    bookId = bookId,
                    recordedAt = now,
                    pageNumber = 0,
                    percentage = 0f,
                    note = "Releitura #$nextReread iniciada",
                    entryType = HistoryEntryType.STARTED
                )
            )
        }
    }

    suspend fun exportCsv(csvImporter: SkoobCsvImporter = SkoobCsvImporter()): String {
        val all = bookDao.getAllBooksWithHistory().map { it.book }
        return csvImporter.exportToCsv(all)
    }

    suspend fun updateReadingDates(bookId: Long, startedAt: Long?, finishedAt: Long?) {
        val current = bookDao.getBookById(bookId) ?: return
        bookDao.updateBook(
            current.copy(
                startedAt = startedAt,
                finishedAt = finishedAt,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    /**
     * Adds a standalone note/quote (`HistoryEntryType.NOTE`) separate from reading progress.
     * An optional reference page can be recorded without altering the book's current progress.
     */
    suspend fun addBookNote(
        bookId: Long,
        note: String,
        referencePage: Int? = null,
        recordedAt: Long = System.currentTimeMillis()
    ) {
        val trimmed = note.trim()
        if (trimmed.isEmpty()) return
        val book = bookDao.getBookById(bookId) ?: return
        bookDao.insertHistoryEntry(
            ReadingHistoryEntity(
                bookId = bookId,
                recordedAt = recordedAt,
                pageNumber = referencePage?.takeIf { it > 0 },
                note = trimmed,
                entryType = HistoryEntryType.NOTE
            )
        )
        bookDao.updateBook(book.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun addReadingHistoryEntry(
        bookId: Long,
        pageNumber: Int? = null,
        durationMinutes: Int? = null,
        percentage: Float? = null,
        note: String = "",
        recordedAt: Long = System.currentTimeMillis()
    ) {
        val book = bookDao.getBookById(bookId) ?: return
        val (resolvedPage, resolvedDuration, resolvedPct) = if (book.isAudiobook && (durationMinutes != null || pageNumber == null)) {
            val (dur, pct) = StatusTransitionHelper.resolveAudioProgress(
                durationInput = durationMinutes,
                percentageInput = percentage,
                totalDurationMinutes = book.totalDurationMinutes
            )
            Triple(null, dur, pct)
        } else {
            val (pg, pct) = StatusTransitionHelper.resolveProgress(
                pageInput = pageNumber,
                percentageInput = percentage,
                totalPages = book.totalPages
            )
            Triple(pg, durationMinutes, pct)
        }

        val entryType = if (resolvedPage != null || resolvedDuration != null || resolvedPct != null) {
            HistoryEntryType.PROGRESS
        } else {
            HistoryEntryType.NOTE
        }

        bookDao.insertHistoryEntry(
            ReadingHistoryEntity(
                bookId = bookId,
                recordedAt = recordedAt,
                pageNumber = resolvedPage,
                durationMinutes = resolvedDuration,
                percentage = resolvedPct,
                note = note.trim(),
                entryType = entryType
            )
        )

        bookDao.updateBook(
            book.copy(
                currentPage = resolvedPage ?: book.currentPage,
                currentDurationMinutes = resolvedDuration ?: book.currentDurationMinutes,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateReadingHistoryEntry(entry: ReadingHistoryEntity) {
        if (entry.entryType == HistoryEntryType.NOTE) {
            bookDao.updateHistoryEntry(
                entry.copy(
                    pageNumber = entry.pageNumber?.takeIf { it > 0 },
                    durationMinutes = null,
                    percentage = null,
                    note = entry.note.trim()
                )
            )
            val book = bookDao.getBookById(entry.bookId)
            if (book != null) {
                bookDao.updateBook(book.copy(updatedAt = System.currentTimeMillis()))
            }
            return
        }

        val book = bookDao.getBookById(entry.bookId)
        val normalizedEntry = if (book != null) {
            if (book.isAudiobook && (entry.durationMinutes != null || entry.pageNumber == null)) {
                val (dur, pct) = StatusTransitionHelper.resolveAudioProgress(
                    durationInput = entry.durationMinutes,
                    percentageInput = entry.percentage,
                    totalDurationMinutes = book.totalDurationMinutes
                )
                entry.copy(pageNumber = null, durationMinutes = dur, percentage = pct)
            } else {
                val (pg, pct) = StatusTransitionHelper.resolveProgress(
                    pageInput = entry.pageNumber,
                    percentageInput = entry.percentage,
                    totalPages = book.totalPages
                )
                entry.copy(pageNumber = pg, percentage = pct)
            }
        } else {
            entry
        }
        bookDao.updateHistoryEntry(normalizedEntry)
        recalculateBookProgressFromHistory(entry.bookId)
    }

    suspend fun deleteReadingHistoryEntry(entryId: Long) {
        val existing = bookDao.getHistoryEntryById(entryId)
        bookDao.deleteHistoryEntryById(entryId)
        if (existing != null && existing.entryType != HistoryEntryType.NOTE) {
            recalculateBookProgressFromHistory(
                bookId = existing.bookId,
                deletedEntryType = existing.entryType
            )
        }
    }

    private suspend fun recalculateBookProgressFromHistory(
        bookId: Long,
        deletedEntryType: HistoryEntryType? = null
    ) {
        val book = bookDao.getBookById(bookId) ?: return
        val remaining = bookDao.getHistoryForBookOnce(bookId)
            .filter { it.entryType != HistoryEntryType.NOTE }

        var newStatus = book.status
        var newStartedAt = book.startedAt
        var newFinishedAt = book.finishedAt

        if (remaining.isEmpty()) {
            // Entire reading history was deleted -> book has no start/finish date and reverts to WANT_TO_READ
            newStatus = ReadingStatus.WANT_TO_READ
            newStartedAt = null
            newFinishedAt = null
        } else {
            if (deletedEntryType == HistoryEntryType.STARTED &&
                remaining.none { it.entryType == HistoryEntryType.STARTED }
            ) {
                newStartedAt = null
                if (newFinishedAt == null && newStatus == ReadingStatus.READING) {
                    newStatus = ReadingStatus.WANT_TO_READ
                }
            }
            if (deletedEntryType == HistoryEntryType.FINISHED &&
                remaining.none { it.entryType == HistoryEntryType.FINISHED }
            ) {
                newFinishedAt = null
                if (newStatus == ReadingStatus.READ) {
                    newStatus = if (newStartedAt != null) ReadingStatus.READING else ReadingStatus.WANT_TO_READ
                }
            }
            if (newStartedAt == null && newFinishedAt == null && newStatus != ReadingStatus.ABANDONED) {
                newStatus = ReadingStatus.WANT_TO_READ
            }
        }

        val clampedPage: Int
        val clampedDuration: Int
        if (newStatus == ReadingStatus.READ) {
            clampedPage = if (book.totalPages > 0) book.totalPages else book.currentPage
            clampedDuration = if (book.totalDurationMinutes > 0) book.totalDurationMinutes else book.currentDurationMinutes
        } else {
            val latestPage = remaining.firstNotNullOfOrNull { entry ->
                entry.pageNumber ?: entry.percentage?.let { pct ->
                    if (book.totalPages > 0) ((pct / 100f) * book.totalPages).toInt() else null
                }
            } ?: 0

            val latestDuration = remaining.firstNotNullOfOrNull { entry ->
                entry.durationMinutes ?: entry.percentage?.let { pct ->
                    if (book.totalDurationMinutes > 0) ((pct / 100f) * book.totalDurationMinutes).toInt() else null
                }
            } ?: 0

            clampedPage = if (book.totalPages > 0) latestPage.coerceIn(0, book.totalPages) else latestPage.coerceAtLeast(0)
            clampedDuration = if (book.totalDurationMinutes > 0) {
                latestDuration.coerceIn(0, book.totalDurationMinutes)
            } else {
                latestDuration.coerceAtLeast(0)
            }
        }

        if (book.status != newStatus ||
            book.startedAt != newStartedAt ||
            book.finishedAt != newFinishedAt ||
            book.currentPage != clampedPage ||
            book.currentDurationMinutes != clampedDuration
        ) {
            bookDao.updateBook(
                book.copy(
                    status = newStatus,
                    startedAt = newStartedAt,
                    finishedAt = newFinishedAt,
                    currentPage = clampedPage,
                    currentDurationMinutes = clampedDuration,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteBook(bookId: Long) {
        bookDao.deleteBookById(bookId)
    }

    suspend fun findByIsbn(isbn: String): BookEntity? {
        val normalized = StatusTransitionHelper.normalizeIsbn(isbn) ?: return null
        return bookDao.getBookByIsbn(normalized)
    }

    suspend fun exportBackupJson(): String {
        val all = bookDao.getAllBooksWithHistory()
        val goal = preferencesRepository.getAnnualReadingGoal()
        return backupManager.exportToJson(all, goal)
    }

    /**
     * Merges local books/history with an existing remote JSON backup (if any),
     * updates local Room DB if remote contained additional books/notes,
     * and returns the merged JSON ready to upload to Google Drive.
     */
    suspend fun mergeWithRemoteAndPrepareUpload(remoteRawJson: String?): Result<Pair<String, Int>> {
        return runCatching {
            val localBooks = bookDao.getAllBooksWithHistory()
            val localGoal = preferencesRepository.getAnnualReadingGoal()
            val localBackup = backupManager.buildBackup(localBooks, localGoal)

            if (remoteRawJson.isNullOrBlank()) {
                return@runCatching backupManager.serialize(localBackup) to localBackup.books.size
            }

            val remoteBackup = backupManager.parseFromJson(remoteRawJson).getOrNull()
                ?: return@runCatching backupManager.serialize(localBackup) to localBackup.books.size

            val merged = backupManager.mergeBackups(local = localBackup, remote = remoteBackup)

            // Only touch local Room DB if remote actually brought new books or newer fields/history.
            // Crucially, update existing books IN-PLACE inside a single transaction so Room IDs never change
            // and the UI updates atomically.
            if (merged.hasRemoteChangesForLocal) {
                val localByKey = localBooks.associateBy { backupManager.bookKey(it.toBackupBook()) }
                bookDao.runInTransaction {
                    merged.mergedBackup.books.forEach { mergedBook ->
                        val key = backupManager.bookKey(mergedBook)
                        val existingLocal = localByKey[key]
                        val (mergedEntity, mergedHistory) = mergedBook.toEntityPair()
                        if (existingLocal == null) {
                            val newId = bookDao.insertBook(mergedEntity.copy(id = 0))
                            mergedHistory.forEach { entry ->
                                bookDao.insertHistoryEntry(entry.copy(id = 0, bookId = newId))
                            }
                        } else {
                            val preservedBookId = existingLocal.book.id
                            if (existingLocal.toBackupBook() != mergedBook) {
                                bookDao.updateBook(mergedEntity.copy(id = preservedBookId))
                                val existingHistorySignatures = existingLocal.history.map { e ->
                                    listOf(e.recordedAt / 1000L, e.entryType.name, e.pageNumber, e.durationMinutes, e.note.trim())
                                }.toSet()
                                mergedHistory.forEach { entry ->
                                    val sig = listOf(
                                        entry.recordedAt / 1000L,
                                        entry.entryType.name,
                                        entry.pageNumber,
                                        entry.durationMinutes,
                                        entry.note.trim()
                                    )
                                    if (sig !in existingHistorySignatures) {
                                        bookDao.insertHistoryEntry(entry.copy(id = 0, bookId = preservedBookId))
                                    }
                                }
                            }
                        }
                    }
                }
                if (merged.mergedBackup.annualReadingGoal != localGoal) {
                    preferencesRepository.setAnnualReadingGoal(merged.mergedBackup.annualReadingGoal)
                }
            }

            backupManager.serialize(merged.mergedBackup) to merged.totalBooks
        }
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> {
        return backupManager.parseFromJson(rawJson).map { backup ->
            val pairs = backup.books.map { it.toEntityPair() }
            bookDao.replaceAllBooksWithHistory(pairs)
            preferencesRepository.setAnnualReadingGoal(backup.annualReadingGoal)
            backup.books.size
        }
    }

    /**
     * Imports books from a Skoob or Goodreads CSV export without deleting or duplicating
     * existing local books. Existing books only have missing metadata filled in-place.
     */
    suspend fun importFromCsv(
        rawCsv: String,
        csvImporter: SkoobCsvImporter = SkoobCsvImporter()
    ): Result<CsvImportSummary> {
        return csvImporter.parse(rawCsv).map { parsed ->
            val existingAll = bookDao.getAllBooksWithHistory()
            val existingByKey = existingAll
                .associateBy { backupManager.bookKey(it.toBackupBook()) }
                .toMutableMap()

            var added = 0
            var updated = 0
            var skipped = parsed.skippedRows
            val importedBookIds = mutableListOf<Long>()

            bookDao.runInTransaction {
                parsed.books.forEach { item ->
                    val incoming = item.book
                    val incomingKey = backupManager.bookKey(
                        com.carlos.estante.data.local.entity.BookWithHistory(incoming, emptyList()).toBackupBook()
                    )
                    val existing = existingByKey[incomingKey]

                    if (existing == null) {
                        val newId = bookDao.insertBook(incoming.copy(id = 0))
                        item.initialHistory?.let { entry ->
                            bookDao.insertHistoryEntry(entry.copy(id = 0, bookId = newId))
                        }
                        val savedEntity = incoming.copy(id = newId)
                        existingByKey[incomingKey] = com.carlos.estante.data.local.entity.BookWithHistory(
                            book = savedEntity,
                            history = emptyList()
                        )
                        importedBookIds.add(newId)
                        added++
                    } else {
                        val local = existing.book
                        val merged = local.copy(
                            isbn = local.isbn ?: incoming.isbn,
                            publisher = local.publisher ?: incoming.publisher,
                            publishedYear = local.publishedYear ?: incoming.publishedYear,
                            totalPages = if (local.totalPages > 0) local.totalPages else incoming.totalPages,
                            rating = local.rating ?: incoming.rating,
                            halfStarRating = local.halfStarRating ?: incoming.halfStarRating,
                            reviewComment = local.reviewComment ?: incoming.reviewComment,
                            isFavorite = local.isFavorite || incoming.isFavorite,
                            isOwned = local.isOwned || incoming.isOwned,
                            tags = local.tags.ifBlank { incoming.tags },
                            finishedAt = local.finishedAt ?: incoming.finishedAt,
                            updatedAt = System.currentTimeMillis()
                        )
                        val changed = merged.isbn != local.isbn ||
                            merged.publisher != local.publisher ||
                            merged.publishedYear != local.publishedYear ||
                            merged.totalPages != local.totalPages ||
                            merged.rating != local.rating ||
                            merged.halfStarRating != local.halfStarRating ||
                            merged.reviewComment != local.reviewComment ||
                            merged.isFavorite != local.isFavorite ||
                            merged.isOwned != local.isOwned ||
                            merged.tags != local.tags ||
                            merged.finishedAt != local.finishedAt

                        if (changed) {
                            bookDao.updateBook(merged)
                            existingByKey[incomingKey] = existing.copy(book = merged)
                            updated++
                        } else {
                            skipped++
                        }
                    }
                }
            }

            CsvImportSummary(
                addedCount = added,
                updatedCount = updated,
                skippedCount = skipped,
                importedBookIds = importedBookIds
            )
        }
    }

    /**
     * Fetches missing covers, page counts and descriptions for newly imported books
     * using bounded concurrency (up to 4 parallel requests) for fast imports without API throttling.
     */
    suspend fun enrichImportedBooks(
        bookIds: List<Long>,
        lookupService: BookLookupService,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ) {
        val total = bookIds.size
        if (total == 0) return

        val semaphore = Semaphore(permits = 4)
        val completed = AtomicInteger(0)

        coroutineScope {
            bookIds.map { id ->
                async {
                    semaphore.withPermit {
                        val current = bookDao.getBookById(id)
                        if (current != null && (current.coverUrl.isNullOrBlank() || (!current.isAudiobook && current.totalPages == 0))) {
                            val normalizedIsbn = current.isbn?.let { StatusTransitionHelper.normalizeIsbn(it) }
                            val lookupMatch = if (normalizedIsbn != null) {
                                lookupService.lookupByIsbn(normalizedIsbn).getOrNull()?.firstOrNull()
                            } else {
                                null
                            }

                            val resolvedCover = current.coverUrl?.takeIf { it.isNotBlank() }
                                ?: lookupMatch?.coverUrl?.takeIf { it.isNotBlank() }
                                ?: lookupService.resolveCoverUrl(
                                    isbn = normalizedIsbn,
                                    title = current.title,
                                    publisher = current.publisher
                                )

                            val resolvedPages = when {
                                current.isAudiobook -> current.totalPages
                                current.totalPages > 0 -> current.totalPages
                                (lookupMatch?.totalPages ?: 0) > 0 -> lookupMatch!!.totalPages
                                else -> lookupService.resolvePageCount(
                                    isbn = normalizedIsbn,
                                    title = current.title,
                                    authors = current.authors
                                )
                            }
                            val resolvedDescription = current.description?.takeIf { it.isNotBlank() }
                                ?: lookupMatch?.description?.takeIf { it.isNotBlank() }
                            val resolvedPublisher = current.publisher?.takeIf { it.isNotBlank() }
                                ?: lookupMatch?.publisher?.takeIf { it.isNotBlank() }
                            val resolvedYear = current.publishedYear ?: lookupMatch?.publishedYear

                            // Re-read to avoid overwriting any concurrent edits by the user
                            val latest = bookDao.getBookById(id)
                            if (latest != null) {
                                val newPages = if (latest.totalPages > 0) latest.totalPages else resolvedPages
                                val newCurrentPage = if (latest.status == ReadingStatus.READ && newPages > 0 && latest.currentPage == 0) {
                                    newPages
                                } else {
                                    latest.currentPage
                                }
                                val updatedBook = latest.copy(
                                    coverUrl = latest.coverUrl ?: resolvedCover,
                                    totalPages = newPages,
                                    currentPage = newCurrentPage,
                                    description = latest.description ?: resolvedDescription,
                                    publisher = latest.publisher ?: resolvedPublisher,
                                    publishedYear = latest.publishedYear ?: resolvedYear,
                                    updatedAt = System.currentTimeMillis()
                                )
                                if (updatedBook.coverUrl != latest.coverUrl ||
                                    updatedBook.totalPages != latest.totalPages ||
                                    updatedBook.currentPage != latest.currentPage ||
                                    updatedBook.description != latest.description ||
                                    updatedBook.publisher != latest.publisher ||
                                    updatedBook.publishedYear != latest.publishedYear
                                ) {
                                    bookDao.updateBook(updatedBook)
                                }
                            }
                        }
                        onProgress(completed.incrementAndGet(), total)
                    }
                }
            }.awaitAll()
        }
    }
}
