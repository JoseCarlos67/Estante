package com.carlos.estante.data.repository

import com.carlos.estante.data.backup.BackupCharacter
import com.carlos.estante.data.backup.BackupCharacterRelation
import com.carlos.estante.data.backup.BackupManager
import com.carlos.estante.data.backup.CharacterMapExchange
import com.carlos.estante.data.backup.CsvImportSummary
import com.carlos.estante.data.backup.SkoobCsvImporter
import com.carlos.estante.data.backup.toBackupBook
import com.carlos.estante.data.backup.toEntityPair
import com.carlos.estante.data.remote.BookLookupService
import com.carlos.estante.data.local.AppColorPalette
import com.carlos.estante.data.local.AppThemeMode
import com.carlos.estante.data.local.BookDao
import com.carlos.estante.data.local.CharacterDao
import com.carlos.estante.data.local.ShelfViewMode
import com.carlos.estante.data.local.UserPreferencesRepository
import com.carlos.estante.data.local.entity.BookCharacterEntity
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.CharacterRelationEntity
import com.carlos.estante.data.local.entity.ReadingHistoryEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.CharacterRole
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.data.local.model.RelationType
import com.carlos.estante.ui.characters.CharacterGraphPhysics
import com.carlos.estante.domain.BookDuplicateMatcher
import com.carlos.estante.domain.StatusTransitionHelper
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

sealed class AddBookResult {
    data class Added(val bookId: Long) : AddBookResult()
    data class Duplicate(val existingBook: BookEntity) : AddBookResult()
}

class BookRepository(
    private val bookDao: BookDao,
    private val characterDao: CharacterDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val backupManager: BackupManager = BackupManager()
) {
    private val addBookMutex = Mutex()
    private val syncMutex = Mutex()
    fun observeAllBooks(): Flow<List<BookEntity>> = bookDao.observeAllBooks()

    fun observeNoteCounts(): Flow<Map<Long, Int>> =
        bookDao.observeNoteCountsByBook().map { list ->
            list.associate { it.bookId to it.noteCount }
        }

    fun observeRecentHistory(): Flow<List<ReadingHistoryEntity>> =
        bookDao.observeRecentHistory()

    fun observeAllHistory(): Flow<List<ReadingHistoryEntity>> =
        bookDao.observeAllHistory()

    fun observeBook(bookId: Long): Flow<BookEntity?> = bookDao.observeBook(bookId)

    fun observeHistoryForBook(bookId: Long): Flow<List<ReadingHistoryEntity>> =
        bookDao.observeHistoryForBook(bookId)

    val annualReadingGoal: Flow<Int> = preferencesRepository.annualReadingGoal

    val initialThemeMode: AppThemeMode
        get() = preferencesRepository.initialThemeMode

    val initialColorPalette: AppColorPalette
        get() = preferencesRepository.initialColorPalette

    val initialAppIconStyle: com.carlos.estante.data.local.AppIconStyle
        get() = preferencesRepository.initialAppIconStyle

    val initialShelfViewMode: ShelfViewMode
        get() = preferencesRepository.initialShelfViewMode

    val themeMode: Flow<AppThemeMode> = preferencesRepository.themeMode

    val colorPalette: Flow<AppColorPalette> = preferencesRepository.colorPalette

    val appIconStyle: Flow<com.carlos.estante.data.local.AppIconStyle> = preferencesRepository.appIconStyle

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

    suspend fun setAppIconStyle(style: com.carlos.estante.data.local.AppIconStyle) {
        preferencesRepository.setAppIconStyle(style)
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

    suspend fun addBook(book: BookEntity, today: LocalDate = LocalDate.now()): AddBookResult =
        addBookMutex.withLock {
            val existingBooks = bookDao.getAllBooksWithHistory().map { it.book }
            val duplicate = BookDuplicateMatcher.findDuplicate(book, existingBooks)
            if (duplicate != null) {
                return@withLock AddBookResult.Duplicate(duplicate)
            }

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
            preferencesRepository.clearDeletedBookTombstone(backupManager.bookKey(prepared))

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
            AddBookResult.Added(bookId)
        }

    suspend fun updateBook(book: BookEntity) {
        val now = System.currentTimeMillis()
        val previous = bookDao.getBookById(book.id)
        val normalizedIsbn = book.isbn?.let { StatusTransitionHelper.normalizeIsbn(it) ?: it.trim().ifBlank { null } }
        val updated = book.copy(isbn = normalizedIsbn, updatedAt = now)
        if (previous != null) {
            val oldKey = backupManager.bookKey(previous)
            val newKey = backupManager.bookKey(updated)
            if (oldKey != newKey) {
                preferencesRepository.recordDeletedBookTombstone(oldKey, now)
                preferencesRepository.clearDeletedBookTombstone(newKey)
            }
        }
        bookDao.updateBook(updated)
    }

    suspend fun updateBookSeries(bookId: Long, seriesName: String?, seriesOrder: Float?) {
        val current = bookDao.getBookById(bookId) ?: return
        val cleanName = seriesName?.trim()?.takeIf { it.isNotEmpty() }
        val cleanOrder = if (cleanName != null) seriesOrder?.takeIf { it > 0f && it.isFinite() } else null
        bookDao.updateBook(
            current.copy(
                seriesName = cleanName,
                seriesOrder = cleanOrder,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun exportBookNotesMarkdown(bookId: Long): String {
        val book = bookDao.getBookById(bookId) ?: error("Livro não encontrado")
        val history = bookDao.getHistoryForBookOnce(bookId)
        val notes = history.filter {
            it.entryType == HistoryEntryType.NOTE ||
                (it.entryType == HistoryEntryType.PROGRESS && it.note.isNotBlank())
        }
        val dateFmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")
        val sb = StringBuilder()
        sb.append("# ${book.title}\n\n")
        sb.append("- **Autor(es):** ${book.authors}\n")
        book.formattedSeriesLabel?.let { sb.append("- **Série:** $it\n") }
        book.publisher?.takeIf { it.isNotBlank() }?.let { sb.append("- **Editora:** $it\n") }
        book.effectiveRating?.let { r ->
            val rStr = if (r % 1f == 0f) "${r.toInt()}" else String.format(java.util.Locale.US, "%.1f", r)
            sb.append("- **Avaliação:** $rStr / 5\n")
        }
        sb.append("- **Status:** ${book.status.label}\n")
        if (book.tagList.isNotEmpty()) {
            sb.append("- **Tags:** ${book.tagList.joinToString(", ") { "#${it.replace(" ", "_")}" }}\n")
        }
        sb.append("\n")
        book.reviewComment?.takeIf { it.isNotBlank() }?.let { review ->
            sb.append("## Resenha / Impressões\n\n")
            sb.append("$review\n\n")
        }
        sb.append("## Notas e Citações (${notes.size})\n\n")
        if (notes.isEmpty()) {
            sb.append("_Nenhuma nota registrada ainda._\n")
        } else {
            notes.reversed().forEach { entry ->
                val dateStr = java.time.Instant.ofEpochMilli(entry.recordedAt)
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDate()
                    .format(dateFmt)
                val loc = when {
                    entry.pageNumber != null -> "Pág. ${entry.pageNumber}"
                    entry.percentage != null -> "${kotlin.math.round(entry.percentage).toInt()}%"
                    else -> null
                }
                val header = listOfNotNull(loc, dateStr).joinToString(" · ")
                sb.append("### $header\n\n")
                entry.note.trim().lines().forEach { line ->
                    sb.append("> $line\n")
                }
                sb.append("\n")
            }
        }
        return sb.toString()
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
            // Only revert to WANT_TO_READ if the book wasn't already READ (unless its FINISHED entry was deleted)
            // and wasn't ABANDONED.
            if (book.status != ReadingStatus.ABANDONED &&
                (book.status != ReadingStatus.READ || deletedEntryType == HistoryEntryType.FINISHED)
            ) {
                newStatus = ReadingStatus.WANT_TO_READ
                newStartedAt = null
                newFinishedAt = null
            }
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
            if (newStartedAt == null &&
                newFinishedAt == null &&
                newStatus != ReadingStatus.ABANDONED &&
                newStatus != ReadingStatus.READ
            ) {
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
                    if (book.totalPages > 0) kotlin.math.round((pct / 100f) * book.totalPages).toInt() else null
                }
            } ?: 0

            val latestDuration = remaining.firstNotNullOfOrNull { entry ->
                entry.durationMinutes ?: entry.percentage?.let { pct ->
                    if (book.totalDurationMinutes > 0) kotlin.math.round((pct / 100f) * book.totalDurationMinutes).toInt() else null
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
        val existing = bookDao.getBookById(bookId)
        if (existing != null) {
            preferencesRepository.recordDeletedBookTombstone(
                bookKey = backupManager.bookKey(existing),
                deletedAt = System.currentTimeMillis()
            )
        }
        bookDao.deleteBookById(bookId)
    }

    suspend fun findByIsbn(isbn: String): BookEntity? {
        val normalized = StatusTransitionHelper.normalizeIsbn(isbn) ?: return null
        return bookDao.getBookByIsbn(normalized)
    }

    suspend fun exportBackupJson(): String {
        val all = bookDao.getAllBooksWithHistory()
        val goal = preferencesRepository.getAnnualReadingGoal()
        val charsByBook = characterDao.getAllCharactersOnce().groupBy { it.bookId }
        val relsByBook = characterDao.getAllRelationsOnce().groupBy { it.bookId }
        val tombstones = preferencesRepository.getDeletedBookTombstones()
        val charMapTs = preferencesRepository.getCharacterMapUpdatedAtMap()
        return backupManager.exportToJson(
            booksWithHistory = all,
            annualGoal = goal,
            charactersByBook = charsByBook,
            relationsByBook = relsByBook,
            deletedBooks = tombstones,
            characterMapUpdatedAtByKey = charMapTs
        )
    }

    /**
     * Merges local books/history/characters with an existing remote JSON backup (if any),
     * respecting deletion tombstones so deleted books never resurrect.
     * Updates local Room DB in-place if remote contained additions, updates, or deletions,
     * and returns the merged JSON ready to upload to Google Drive.
     */
    suspend fun mergeWithRemoteAndPrepareUpload(remoteRawJson: String?): Result<Pair<String, Int>> =
        syncMutex.withLock {
            runCatching {
                val localBooks = bookDao.getAllBooksWithHistory()
                val localGoal = preferencesRepository.getAnnualReadingGoal()
                val localCharsByBook = characterDao.getAllCharactersOnce().groupBy { it.bookId }
                val localRelsByBook = characterDao.getAllRelationsOnce().groupBy { it.bookId }
                val localTombstones = preferencesRepository.getDeletedBookTombstones()
                val localCharMapTs = preferencesRepository.getCharacterMapUpdatedAtMap()
                val localBackup = backupManager.buildBackup(
                    booksWithHistory = localBooks,
                    annualGoal = localGoal,
                    charactersByBook = localCharsByBook,
                    relationsByBook = localRelsByBook,
                    deletedBooks = localTombstones,
                    characterMapUpdatedAtByKey = localCharMapTs
                )

                if (remoteRawJson.isNullOrBlank()) {
                    return@runCatching backupManager.serialize(localBackup) to localBackup.books.size
                }

                // Never silently overwrite remote backup if remote JSON fails to parse
                val remoteBackup = backupManager.parseFromJson(remoteRawJson).getOrThrow()

                val merged = backupManager.mergeBackups(local = localBackup, remote = remoteBackup)

                if (merged.mergedBackup.deletedBooks != localTombstones) {
                    preferencesRepository.setDeletedBookTombstones(merged.mergedBackup.deletedBooks)
                }

                // Only touch local Room DB if remote actually brought new books, newer fields/history, or deletions.
                // Crucially, update existing books IN-PLACE inside a single transaction so Room IDs never change
                // and the UI updates atomically.
                if (merged.hasRemoteChangesForLocal) {
                    val localByKey = localBooks.associateBy {
                        backupManager.bookKey(
                            it.toBackupBook(
                                characters = localCharsByBook[it.book.id].orEmpty(),
                                relations = localRelsByBook[it.book.id].orEmpty()
                            )
                        )
                    }
                    val mergedKeys = merged.mergedBackup.books.map { backupManager.bookKey(it) }.toSet()

                    bookDao.runInTransaction {
                        // Remove any local book that was deleted remotely (tombstoned)
                        localByKey.forEach { (key, localItem) ->
                            if (key !in mergedKeys) {
                                bookDao.deleteBookById(localItem.book.id)
                            }
                        }

                        merged.mergedBackup.books.forEach { mergedBook ->
                            val key = backupManager.bookKey(mergedBook)
                            val existingLocal = localByKey[key]
                            val (mergedEntity, mergedHistory) = mergedBook.toEntityPair()
                            if (existingLocal == null) {
                                val newId = bookDao.insertBook(mergedEntity.copy(id = 0))
                                mergedHistory.forEach { entry ->
                                    bookDao.insertHistoryEntry(entry.copy(id = 0, bookId = newId))
                                }
                                insertBackupCharactersAndRelations(
                                    bookId = newId,
                                    backupCharacters = mergedBook.characters,
                                    backupRelations = mergedBook.characterRelations
                                )
                            } else {
                                val preservedBookId = existingLocal.book.id
                                val existingBackup = existingLocal.toBackupBook(
                                    characters = localCharsByBook[preservedBookId].orEmpty(),
                                    relations = localRelsByBook[preservedBookId].orEmpty()
                                )
                                if (existingBackup != mergedBook) {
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
                                    syncBackupCharactersIntoBook(
                                        bookId = preservedBookId,
                                        backupCharacters = mergedBook.characters,
                                        backupRelations = mergedBook.characterRelations
                                    )
                                }
                            }
                        }
                    }
                    merged.mergedBackup.books.forEach { mergedBook ->
                        if (mergedBook.characterMapUpdatedAt > 0L) {
                            preferencesRepository.recordCharacterMapUpdatedAt(
                                backupManager.bookKey(mergedBook),
                                mergedBook.characterMapUpdatedAt
                            )
                        }
                    }
                    if (merged.mergedBackup.annualReadingGoal != localGoal) {
                        preferencesRepository.setAnnualReadingGoal(merged.mergedBackup.annualReadingGoal)
                    }
                }

                backupManager.serialize(merged.mergedBackup) to merged.totalBooks
            }
        }

    suspend fun importBackupJson(rawJson: String): Result<Int> = syncMutex.withLock {
        backupManager.parseFromJson(rawJson).map { backup ->
            val now = System.currentTimeMillis()
            val previousLocalBooks = bookDao.getAllBooksWithHistory().map { it.book }
            val importedKeys = backup.books.map { backupManager.bookKey(it) }.toSet()
            val updatedTombstones = preferencesRepository.getDeletedBookTombstones().toMutableMap()
            backup.deletedBooks.forEach { (key, ts) ->
                val prev = updatedTombstones[key] ?: 0L
                if (ts > prev) updatedTombstones[key] = ts
            }
            // Mark any previously present local book that was intentionally removed by this restore as deleted
            previousLocalBooks.forEach { oldBook ->
                val key = backupManager.bookKey(oldBook)
                if (key !in importedKeys) {
                    updatedTombstones[key] = now
                }
            }
            // Clear tombstones for books that are present in the imported backup
            importedKeys.forEach { updatedTombstones.remove(it) }

            // Persist tombstones BEFORE replacing Room rows so auto-sync never observes the new DB state without them
            preferencesRepository.setDeletedBookTombstones(updatedTombstones)
            bookDao.runInTransaction {
                bookDao.deleteAllBooks()
                backup.books.forEach { backupBook ->
                    val (bookEntity, historyEntities) = backupBook.toEntityPair()
                    val insertedBookId = bookDao.insertBook(bookEntity.copy(id = 0))
                    historyEntities.forEach { entry ->
                        bookDao.insertHistoryEntry(entry.copy(id = 0, bookId = insertedBookId))
                    }
                    insertBackupCharactersAndRelations(
                        bookId = insertedBookId,
                        backupCharacters = backupBook.characters,
                        backupRelations = backupBook.characterRelations
                    )
                }
            }
            preferencesRepository.setAnnualReadingGoal(backup.annualReadingGoal)
            backup.books.size
        }
    }

    // --- Character Map & Relations ---

    fun observeCharactersForBook(bookId: Long): Flow<List<BookCharacterEntity>> =
        characterDao.observeCharactersForBook(bookId)

    fun observeRelationsForBook(bookId: Long): Flow<List<CharacterRelationEntity>> =
        characterDao.observeRelationsForBook(bookId)

    fun observeCharacterCount(bookId: Long): Flow<Int> =
        characterDao.observeCharacterCount(bookId)

    fun observeRelationCount(bookId: Long): Flow<Int> =
        characterDao.observeRelationCount(bookId)

    fun observeCharacterCountsByBook(): Flow<Map<Long, Int>> =
        characterDao.observeCharacterCountsByBook().map { list ->
            list.associate { it.bookId to it.characterCount }
        }

    suspend fun addCharacter(
        bookId: Long,
        name: String,
        alias: String?,
        description: String,
        role: CharacterRole,
        customGroup: String? = null,
        customColorHex: String? = null
    ): Long {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "O nome do personagem não pode ficar vazio." }
        val existing = characterDao.getCharactersForBookOnce(bookId)
        val duplicate = existing.firstOrNull { it.name.trim().equals(trimmedName, ignoreCase = true) }
        if (duplicate != null) return duplicate.id
        val (spawnX, spawnY) = CharacterGraphPhysics.computeNonOverlappingSpawn(existing)
        val now = System.currentTimeMillis()
        val id = characterDao.insertCharacter(
            BookCharacterEntity(
                bookId = bookId,
                name = trimmedName,
                alias = alias?.trim()?.takeIf { it.isNotEmpty() },
                description = description.trim(),
                role = role,
                customGroup = customGroup?.trim()?.takeIf { it.isNotEmpty() },
                customColorHex = customColorHex?.trim()?.takeIf { it.isNotEmpty() },
                posX = spawnX,
                posY = spawnY,
                createdAt = now,
                updatedAt = now
            )
        )
        touchBookUpdatedAt(bookId, markCharacterMapUpdated = true)
        return id
    }

    suspend fun updateCharacter(character: BookCharacterEntity) {
        val trimmedName = character.name.trim()
        require(trimmedName.isNotEmpty()) { "O nome do personagem não pode ficar vazio." }
        characterDao.updateCharacter(
            character.copy(
                name = trimmedName,
                alias = character.alias?.trim()?.takeIf { it.isNotEmpty() },
                description = character.description.trim(),
                customGroup = character.customGroup?.trim()?.takeIf { it.isNotEmpty() },
                customColorHex = character.customColorHex?.trim()?.takeIf { it.isNotEmpty() },
                updatedAt = System.currentTimeMillis()
            )
        )
        touchBookUpdatedAt(character.bookId, markCharacterMapUpdated = true)
    }

    suspend fun updateCharacterPosition(characterId: Long, posX: Float, posY: Float, bookId: Long? = null) {
        if (!posX.isFinite() || !posY.isFinite()) return
        characterDao.updateCharacterPosition(characterId, posX, posY)
        if (bookId != null) {
            touchBookUpdatedAt(bookId, markCharacterMapUpdated = true)
        }
    }

    suspend fun updateCharacterPositions(positions: Map<Long, Pair<Float, Float>>, bookId: Long? = null) {
        val safePositions = positions.filterValues { (x, y) -> x.isFinite() && y.isFinite() }
        if (safePositions.isEmpty()) return
        val now = System.currentTimeMillis()
        characterDao.runInTransaction {
            safePositions.forEach { (id, pos) ->
                characterDao.updateCharacterPosition(id, pos.first, pos.second, now)
            }
        }
        val resolvedBookId = bookId ?: characterDao.getAllCharactersOnce()
            .firstOrNull { it.id in safePositions.keys }?.bookId
        if (resolvedBookId != null) {
            touchBookUpdatedAt(resolvedBookId, markCharacterMapUpdated = true)
        }
    }

    suspend fun deleteCharacter(bookId: Long, characterId: Long) {
        characterDao.deleteCharacterById(characterId)
        touchBookUpdatedAt(bookId, markCharacterMapUpdated = true)
    }

    suspend fun addRelation(
        bookId: Long,
        fromCharacterId: Long,
        toCharacterId: Long,
        label: String,
        relationType: RelationType,
        isDirected: Boolean
    ): Long {
        if (fromCharacterId == toCharacterId) return -1L
        val id = characterDao.insertRelation(
            CharacterRelationEntity(
                bookId = bookId,
                fromCharacterId = fromCharacterId,
                toCharacterId = toCharacterId,
                label = label.trim().ifBlank { relationType.label },
                relationType = relationType,
                isDirected = isDirected
            )
        )
        touchBookUpdatedAt(bookId, markCharacterMapUpdated = true)
        return id
    }

    suspend fun updateRelation(relation: CharacterRelationEntity) {
        characterDao.updateRelation(
            relation.copy(label = relation.label.trim().ifBlank { relation.relationType.label })
        )
        touchBookUpdatedAt(relation.bookId, markCharacterMapUpdated = true)
    }

    suspend fun deleteRelation(bookId: Long, relationId: Long) {
        characterDao.deleteRelationById(relationId)
        touchBookUpdatedAt(bookId, markCharacterMapUpdated = true)
    }

    /**
     * Arranges all characters of a book using force-directed physics (strong pairwise repulsion +
     * spring attraction along relations + overlap separation) so nodes never crowd or overlap.
     */
    suspend fun autoLayoutCharacters(bookId: Long) {
        val characters = characterDao.getCharactersForBookOnce(bookId)
        if (characters.isEmpty()) return
        val relations = characterDao.getRelationsForBookOnce(bookId)
        val layout = CharacterGraphPhysics.computeForceDirectedLayout(characters, relations)

        val now = System.currentTimeMillis()
        characterDao.runInTransaction {
            layout.forEach { (id, pos) ->
                if (pos.first.isFinite() && pos.second.isFinite()) {
                    characterDao.updateCharacterPosition(id, pos.first, pos.second, now)
                }
            }
        }
        touchBookUpdatedAt(bookId, markCharacterMapUpdated = true)
    }

    /**
     * Imports characters and their relations from another book (ideal for book series/trilogies),
     * skipping duplicates by normalized name and remapping relation IDs cleanly.
     */
    suspend fun importCharactersFromBook(sourceBookId: Long, targetBookId: Long): Pair<Int, Int> {
        if (sourceBookId == targetBookId) return 0 to 0
        val sourceChars = characterDao.getCharactersForBookOnce(sourceBookId)
        if (sourceChars.isEmpty()) return 0 to 0
        val sourceRels = characterDao.getRelationsForBookOnce(sourceBookId)

        var addedChars = 0
        var addedRels = 0
        characterDao.runInTransaction {
            val targetExistingChars = characterDao.getCharactersForBookOnce(targetBookId)
            val targetIdByNormName = targetExistingChars
                .associate { it.name.trim().lowercase() to it.id }
                .toMutableMap()
            val sourceToTargetId = mutableMapOf<Long, Long>()

            sourceChars.forEach { src ->
                val norm = src.name.trim().lowercase()
                val existingTargetId = targetIdByNormName[norm]
                if (existingTargetId != null) {
                    sourceToTargetId[src.id] = existingTargetId
                } else {
                    val newId = characterDao.insertCharacter(
                        src.copy(
                            id = 0,
                            bookId = targetBookId,
                            createdAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    targetIdByNormName[norm] = newId
                    sourceToTargetId[src.id] = newId
                    addedChars++
                }
            }

            val existingTargetRelSigs = characterDao.getRelationsForBookOnce(targetBookId).map {
                listOf(it.fromCharacterId, it.toCharacterId, it.label.trim().lowercase())
            }.toMutableSet()

            sourceRels.forEach { rel ->
                val newFrom = sourceToTargetId[rel.fromCharacterId] ?: return@forEach
                val newTo = sourceToTargetId[rel.toCharacterId] ?: return@forEach
                val sig = listOf(newFrom, newTo, rel.label.trim().lowercase())
                if (newFrom != newTo && sig !in existingTargetRelSigs) {
                    characterDao.insertRelation(
                        rel.copy(
                            id = 0,
                            bookId = targetBookId,
                            fromCharacterId = newFrom,
                            toCharacterId = newTo,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                    existingTargetRelSigs.add(sig)
                    addedRels++
                }
            }
        }

        if (addedChars > 0 || addedRels > 0) {
            touchBookUpdatedAt(targetBookId)
        }
        return addedChars to addedRels
    }

    suspend fun exportCharacterMapJson(bookId: Long): String {
        val book = bookDao.getBookById(bookId)
        val chars = characterDao.getCharactersForBookOnce(bookId)
        val rels = characterDao.getRelationsForBookOnce(bookId)
        val nameById = chars.associate { it.id to it.name }
        val payload = CharacterMapExchange(
            bookTitle = book?.title.orEmpty(),
            characters = chars.map {
                BackupCharacter(
                    name = it.name,
                    alias = it.alias,
                    description = it.description,
                    role = it.role,
                    customGroup = it.customGroup,
                    customColorHex = it.customColorHex,
                    posX = it.posX,
                    posY = it.posY,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt
                )
            },
            relations = rels.mapNotNull { rel ->
                val from = nameById[rel.fromCharacterId] ?: return@mapNotNull null
                val to = nameById[rel.toCharacterId] ?: return@mapNotNull null
                BackupCharacterRelation(
                    fromName = from,
                    toName = to,
                    label = rel.label,
                    relationType = rel.relationType,
                    isDirected = rel.isDirected,
                    createdAt = rel.createdAt
                )
            }
        )
        val json = kotlinx.serialization.json.Json {
            prettyPrint = true
            encodeDefaults = true
        }
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            json.encodeToString(CharacterMapExchange.serializer(), payload)
        }
    }

    suspend fun importCharacterMapJson(bookId: Long, rawJson: String): Result<Pair<Int, Int>> =
        syncMutex.withLock {
            runCatching {
                val json = kotlinx.serialization.json.Json {
                    ignoreUnknownKeys = true
                    coerceInputValues = true
                }
                val payload = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    json.decodeFromString(CharacterMapExchange.serializer(), rawJson)
                }
                val validChars = payload.characters
                    .filter { it.name.isNotBlank() }
                    .distinctBy { it.name.trim().lowercase() }
                require(validChars.isNotEmpty()) { "O arquivo JSON não contém personagens." }

                val beforeChars = characterDao.getCharactersForBookOnce(bookId).size
                val beforeRels = characterDao.getRelationsForBookOnce(bookId).size
                val allAtOrigin = validChars.all { it.posX == 0f && it.posY == 0f }

                characterDao.runInTransaction {
                    mergeBackupCharactersIntoBook(
                        bookId = bookId,
                        backupCharacters = validChars,
                        backupRelations = payload.relations
                    )
                }

                if (allAtOrigin && beforeChars == 0) {
                    autoLayoutCharacters(bookId)
                }

                val afterChars = characterDao.getCharactersForBookOnce(bookId).size
                val afterRels = characterDao.getRelationsForBookOnce(bookId).size
                val addedChars = (afterChars - beforeChars).coerceAtLeast(0)
                val addedRels = (afterRels - beforeRels).coerceAtLeast(0)
                touchBookUpdatedAt(bookId, markCharacterMapUpdated = true)
                addedChars to addedRels
            }
        }

    private suspend fun touchBookUpdatedAt(bookId: Long, markCharacterMapUpdated: Boolean = false) {
        val book = bookDao.getBookById(bookId) ?: return
        val now = System.currentTimeMillis()
        bookDao.updateBook(book.copy(updatedAt = now))
        if (markCharacterMapUpdated) {
            preferencesRepository.recordCharacterMapUpdatedAt(backupManager.bookKey(book), now)
        }
    }

    private suspend fun insertBackupCharactersAndRelations(
        bookId: Long,
        backupCharacters: List<BackupCharacter>,
        backupRelations: List<BackupCharacterRelation>
    ) {
        if (backupCharacters.isEmpty()) return
        val idByName = mutableMapOf<String, Long>()
        backupCharacters.forEach { ch ->
            val newId = characterDao.insertCharacter(
                BookCharacterEntity(
                    bookId = bookId,
                    name = ch.name,
                    alias = ch.alias,
                    description = ch.description,
                    role = ch.role,
                    customGroup = ch.customGroup,
                    customColorHex = ch.customColorHex,
                    posX = ch.posX,
                    posY = ch.posY,
                    createdAt = ch.createdAt,
                    updatedAt = ch.updatedAt
                )
            )
            idByName[ch.name.trim().lowercase()] = newId
        }
        backupRelations.forEach { rel ->
            val fromId = idByName[rel.fromName.trim().lowercase()] ?: return@forEach
            val toId = idByName[rel.toName.trim().lowercase()] ?: return@forEach
            if (fromId != toId) {
                characterDao.insertRelation(
                    CharacterRelationEntity(
                        bookId = bookId,
                        fromCharacterId = fromId,
                        toCharacterId = toId,
                        label = rel.label,
                        relationType = rel.relationType,
                        isDirected = rel.isDirected,
                        createdAt = rel.createdAt
                    )
                )
            }
        }
    }

    /**
     * Authoritative sync used by Google Drive merge: brings local Room characters & relations
     * for [bookId] into exact agreement with [backupCharacters] and [backupRelations],
     * including deletions, renames, position moves, and relation type/direction edits.
     */
    private suspend fun syncBackupCharactersIntoBook(
        bookId: Long,
        backupCharacters: List<BackupCharacter>,
        backupRelations: List<BackupCharacterRelation>
    ) {
        val dedupedChars = backupCharacters
            .filter { it.name.isNotBlank() }
            .distinctBy { it.name.trim().lowercase() }
        val targetNormNames = dedupedChars.map { it.name.trim().lowercase() }.toSet()

        val existingChars = characterDao.getCharactersForBookOnce(bookId)
        val existingByName = mutableMapOf<String, BookCharacterEntity>()
        existingChars.forEach { ch ->
            val norm = ch.name.trim().lowercase()
            if (norm !in targetNormNames || norm in existingByName) {
                characterDao.deleteCharacterById(ch.id)
            } else {
                existingByName[norm] = ch
            }
        }

        val idByName = mutableMapOf<String, Long>()
        dedupedChars.forEach { ch ->
            val norm = ch.name.trim().lowercase()
            val safeX = if (ch.posX.isFinite()) ch.posX else 0f
            val safeY = if (ch.posY.isFinite()) ch.posY else 0f
            val existing = existingByName[norm]
            if (existing == null) {
                val newId = characterDao.insertCharacter(
                    BookCharacterEntity(
                        bookId = bookId,
                        name = ch.name.trim(),
                        alias = ch.alias?.trim()?.takeIf { it.isNotEmpty() },
                        description = ch.description.trim(),
                        role = ch.role,
                        customGroup = ch.customGroup?.trim()?.takeIf { it.isNotEmpty() },
                        customColorHex = ch.customColorHex?.trim()?.takeIf { it.isNotEmpty() },
                        posX = safeX,
                        posY = safeY,
                        createdAt = ch.createdAt,
                        updatedAt = ch.updatedAt
                    )
                )
                idByName[norm] = newId
            } else {
                characterDao.updateCharacter(
                    existing.copy(
                        name = ch.name.trim(),
                        alias = ch.alias?.trim()?.takeIf { it.isNotEmpty() },
                        description = ch.description.trim(),
                        role = ch.role,
                        customGroup = ch.customGroup?.trim()?.takeIf { it.isNotEmpty() },
                        customColorHex = ch.customColorHex?.trim()?.takeIf { it.isNotEmpty() },
                        posX = safeX,
                        posY = safeY,
                        updatedAt = ch.updatedAt
                    )
                )
                idByName[norm] = existing.id
            }
        }

        val targetRelBySig = LinkedHashMap<List<Any>, BackupCharacterRelation>()
        backupRelations.forEach { rel ->
            val fromId = idByName[rel.fromName.trim().lowercase()] ?: return@forEach
            val toId = idByName[rel.toName.trim().lowercase()] ?: return@forEach
            if (fromId != toId) {
                val sig = listOf<Any>(fromId, toId, rel.label.trim().lowercase())
                targetRelBySig.putIfAbsent(sig, rel)
            }
        }

        val existingRels = characterDao.getRelationsForBookOnce(bookId)
        val existingRelBySig = mutableMapOf<List<Any>, CharacterRelationEntity>()
        existingRels.forEach { rel ->
            val sig = listOf<Any>(rel.fromCharacterId, rel.toCharacterId, rel.label.trim().lowercase())
            if (sig !in targetRelBySig || sig in existingRelBySig) {
                characterDao.deleteRelationById(rel.id)
            } else {
                existingRelBySig[sig] = rel
            }
        }

        targetRelBySig.forEach { (sig, rel) ->
            val fromId = sig[0] as Long
            val toId = sig[1] as Long
            val existing = existingRelBySig[sig]
            if (existing == null) {
                characterDao.insertRelation(
                    CharacterRelationEntity(
                        bookId = bookId,
                        fromCharacterId = fromId,
                        toCharacterId = toId,
                        label = rel.label.trim(),
                        relationType = rel.relationType,
                        isDirected = rel.isDirected,
                        createdAt = rel.createdAt
                    )
                )
            } else if (existing.relationType != rel.relationType ||
                existing.isDirected != rel.isDirected ||
                existing.label != rel.label.trim()
            ) {
                characterDao.updateRelation(
                    existing.copy(
                        label = rel.label.trim(),
                        relationType = rel.relationType,
                        isDirected = rel.isDirected
                    )
                )
            }
        }
    }

    private suspend fun mergeBackupCharactersIntoBook(
        bookId: Long,
        backupCharacters: List<BackupCharacter>,
        backupRelations: List<BackupCharacterRelation>
    ) {
        if (backupCharacters.isEmpty()) return
        val existingChars = characterDao.getCharactersForBookOnce(bookId)
        val existingByName = existingChars.associateBy { it.name.trim().lowercase() }.toMutableMap()
        val idByName = existingChars.associate { it.name.trim().lowercase() to it.id }.toMutableMap()

        backupCharacters
            .filter { it.name.isNotBlank() }
            .distinctBy { it.name.trim().lowercase() }
            .forEach { ch ->
                val norm = ch.name.trim().lowercase()
                val safeX = if (ch.posX.isFinite()) ch.posX else 0f
                val safeY = if (ch.posY.isFinite()) ch.posY else 0f
                val existing = existingByName[norm]
                if (existing == null) {
                    val entity = BookCharacterEntity(
                        bookId = bookId,
                        name = ch.name.trim(),
                        alias = ch.alias?.trim()?.takeIf { it.isNotEmpty() },
                        description = ch.description.trim(),
                        role = ch.role,
                        customGroup = ch.customGroup?.trim()?.takeIf { it.isNotEmpty() },
                        customColorHex = ch.customColorHex?.trim()?.takeIf { it.isNotEmpty() },
                        posX = safeX,
                        posY = safeY,
                        createdAt = ch.createdAt,
                        updatedAt = ch.updatedAt
                    )
                    val newId = characterDao.insertCharacter(entity)
                    idByName[norm] = newId
                    existingByName[norm] = entity.copy(id = newId)
                } else if (ch.updatedAt > existing.updatedAt) {
                    val updated = existing.copy(
                        alias = ch.alias?.trim()?.takeIf { it.isNotEmpty() },
                        description = ch.description.trim(),
                        role = ch.role,
                        customGroup = ch.customGroup?.trim()?.takeIf { it.isNotEmpty() },
                        customColorHex = ch.customColorHex?.trim()?.takeIf { it.isNotEmpty() },
                        posX = safeX,
                        posY = safeY,
                        updatedAt = ch.updatedAt
                    )
                    characterDao.updateCharacter(updated)
                    existingByName[norm] = updated
                }
            }

        val existingRelsBySig = characterDao.getRelationsForBookOnce(bookId)
            .associateBy { listOf<Any>(it.fromCharacterId, it.toCharacterId, it.label.trim().lowercase()) }
            .toMutableMap()

        backupRelations.forEach { rel ->
            val fromId = idByName[rel.fromName.trim().lowercase()] ?: return@forEach
            val toId = idByName[rel.toName.trim().lowercase()] ?: return@forEach
            val sig = listOf<Any>(fromId, toId, rel.label.trim().lowercase())
            if (fromId == toId) return@forEach
            val existing = existingRelsBySig[sig]
            if (existing == null) {
                val entity = CharacterRelationEntity(
                    bookId = bookId,
                    fromCharacterId = fromId,
                    toCharacterId = toId,
                    label = rel.label.trim(),
                    relationType = rel.relationType,
                    isDirected = rel.isDirected,
                    createdAt = rel.createdAt
                )
                val newId = characterDao.insertRelation(entity)
                existingRelsBySig[sig] = entity.copy(id = newId)
            } else if (existing.relationType != rel.relationType || existing.isDirected != rel.isDirected) {
                val updated = existing.copy(relationType = rel.relationType, isDirected = rel.isDirected)
                characterDao.updateRelation(updated)
                existingRelsBySig[sig] = updated
            }
        }
    }

    /**
     * Imports books from a Skoob or Goodreads CSV export without deleting or duplicating
     * existing local books. Existing books only have missing metadata filled in-place.
     */
    suspend fun importFromCsv(
        rawCsv: String,
        csvImporter: SkoobCsvImporter = SkoobCsvImporter()
    ): Result<CsvImportSummary> = syncMutex.withLock {
        csvImporter.parse(rawCsv).map { parsed ->
            val existingAll = bookDao.getAllBooksWithHistory()
            val existingByKey = existingAll
                .associateBy { backupManager.bookKey(it.toBackupBook()) }
                .toMutableMap()

            var added = 0
            var updated = 0
            var skipped = parsed.skippedRows
            val importedBookIds = mutableListOf<Long>()
            val importedKeys = mutableListOf<String>()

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
                        importedKeys.add(incomingKey)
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

            importedKeys.forEach { key ->
                preferencesRepository.clearDeletedBookTombstone(key)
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
