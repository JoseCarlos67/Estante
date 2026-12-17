package com.carlos.estante.data.backup

import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.ReadingHistoryEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.domain.StatusTransitionHelper
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class ImportedCsvBook(
    val book: BookEntity,
    val initialHistory: ReadingHistoryEntity? = null
)

data class CsvParseResult(
    val books: List<ImportedCsvBook>,
    val skippedRows: Int
)

data class CsvImportSummary(
    val addedCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
    val importedBookIds: List<Long>
)

/**
 * Parser for Skoob and Goodreads CSV exports (RFC-4180 compliant, supports `,` and `;`).
 */
class SkoobCsvImporter {

    private val unicodeEscapeRegex = Regex("""\\u([0-9a-fA-F]{4})""")
    private val brDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val slashIsoDateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")

    fun parse(rawCsv: String, nowMillis: Long = System.currentTimeMillis()): Result<CsvParseResult> = runCatching {
        val cleanedInput = rawCsv.removePrefix("\uFEFF")
        require(cleanedInput.isNotBlank()) { "O arquivo CSV está vazio." }

        val firstLine = cleanedInput.lineSequence().firstOrNull { it.isNotBlank() }
            ?: error("O arquivo CSV não contém cabeçalho.")
        val delimiter = if (firstLine.count { it == ';' } > firstLine.count { it == ',' }) ';' else ','

        val rows = parseCsvRows(cleanedInput, delimiter)
        require(rows.size >= 2) { "O arquivo CSV precisa ter cabeçalho e ao menos um livro." }

        val headers = rows.first().map { it.trim().lowercase() }
        val colIndex = headers.withIndex().associate { it.value to it.index }

        fun List<String>.col(vararg names: String): String {
            for (name in names) {
                val idx = colIndex[name]
                if (idx != null && idx < size) {
                    val value = decodeText(this[idx].trim())
                    if (value.isNotEmpty()) return value
                }
            }
            return ""
        }

        val hasTitleColumn = colIndex.keys.any { it in setOf("title", "titulo", "título") }
        require(hasTitleColumn) {
            "Cabeçalho CSV não reconhecido (coluna 'Title' ou 'Título' não encontrada)."
        }

        val parsedBooks = mutableListOf<ImportedCsvBook>()
        var skipped = 0

        for (rowIdx in 1 until rows.size) {
            val row = rows[rowIdx]
            if (row.all { it.isBlank() }) continue

            val title = row.col("title", "titulo", "título")
            if (title.isBlank()) {
                skipped++
                continue
            }

            val authors = row.col("author", "authors", "autor", "autores")
                .ifBlank { "Autor desconhecido" }

            val rawIsbn13 = cleanIsbnField(row.col("isbn13"))
            val rawIsbn = cleanIsbnField(row.col("isbn", "isbn10"))
            val chosenRawIsbn = rawIsbn13.ifBlank { rawIsbn }
            val normalizedIsbn = StatusTransitionHelper.normalizeIsbn(chosenRawIsbn)
                ?: chosenRawIsbn.takeIf { it.isNotBlank() }

            val publisher = row.col("publisher", "editora").takeIf { it.isNotBlank() }
            val yearStr = row.col("year published", "original publication year", "ano", "year")
            val publishedYear = Regex("""\d{4}""").find(yearStr)?.value

            val pages = row.col("number of pages", "pages", "paginas", "páginas")
                .filter { it.isDigit() }
                .toIntOrNull()
                ?.coerceAtLeast(0) ?: 0

            val ratingRaw = row.col("my rating", "rating", "nota", "avaliacao", "avaliação")
            val review = row.col("my review", "review", "resenha", "comentario", "comentário")
                .takeIf { it.isNotBlank() }
            val halfStarRating = extractSkoobHalfStarFromReview(review) ?: parseHalfStarRating(ratingRaw)
            val rating = halfStarRating?.let { kotlin.math.round(it).toInt().coerceIn(1, 5) }

            val dateRead = parseDate(row.col("date read", "data de leitura", "data leitura", "finished"))
            val dateAdded = parseDate(row.col("date added", "data adicionada", "added"))

            val primaryShelf = row.col("exclusive shelf", "shelves", "shelf", "status", "estante")
            val secondaryShelves = row.col("bookshelves", "prateleiras", "tags")
            val status = resolveStatus(primaryShelf, secondaryShelves, dateRead != null)

            val allShelfTokens = "$primaryShelf $secondaryShelves"
                .lowercase()
                .split(',', ';', ' ', '\t')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val isFavorite = allShelfTokens.any { it in setOf("skoob-favoritos", "favoritos", "favorites", "favorite") }
            val isOwned = allShelfTokens.any { it in setOf("skoob-tenho", "tenho", "owned") }
            val customTags = extractCustomTags(secondaryShelves)

            val binding = row.col("binding", "format", "formato")
            val format = resolveFormat(binding, chosenRawIsbn)

            val startedAt = when (status) {
                ReadingStatus.READING -> (dateAdded ?: LocalDate.now()).toEpochDay()
                else -> null
            }
            val finishedAt = if (status == ReadingStatus.READ) dateRead?.toEpochDay() else null
            val currentPage = if (status == ReadingStatus.READ && pages > 0) pages else 0

            val book = BookEntity(
                title = title,
                authors = authors,
                isbn = normalizedIsbn,
                publisher = publisher,
                publishedYear = publishedYear,
                totalPages = pages,
                currentPage = currentPage,
                format = format,
                status = status,
                rating = rating,
                halfStarRating = halfStarRating,
                reviewComment = review,
                isFavorite = isFavorite,
                isOwned = isOwned,
                tags = customTags,
                startedAt = startedAt,
                finishedAt = finishedAt,
                createdAt = dateAdded?.toEpochMillis() ?: nowMillis,
                updatedAt = nowMillis
            )

            val historyEntry = when {
                status == ReadingStatus.READ && dateRead != null -> ReadingHistoryEntity(
                    bookId = 0,
                    recordedAt = dateRead.toEpochMillis(),
                    pageNumber = pages.takeIf { it > 0 },
                    percentage = 100f,
                    note = "Leitura concluída (importado do Skoob)",
                    entryType = HistoryEntryType.FINISHED
                )
                status == ReadingStatus.READING -> ReadingHistoryEntity(
                    bookId = 0,
                    recordedAt = (dateAdded ?: LocalDate.now()).toEpochMillis(),
                    note = "Leitura iniciada (importado do Skoob)",
                    entryType = HistoryEntryType.STARTED
                )
                status == ReadingStatus.ABANDONED -> ReadingHistoryEntity(
                    bookId = 0,
                    recordedAt = (dateAdded ?: LocalDate.now()).toEpochMillis(),
                    note = "Leitura abandonada (importado do Skoob)",
                    entryType = HistoryEntryType.NOTE
                )
                else -> null
            }

            parsedBooks.add(ImportedCsvBook(book = book, initialHistory = historyEntry))
        }

        require(parsedBooks.isNotEmpty()) { "Nenhum livro válido foi encontrado no CSV." }
        CsvParseResult(books = parsedBooks, skippedRows = skipped)
    }

    private fun resolveStatus(
        primaryShelf: String,
        secondaryShelves: String,
        hasDateRead: Boolean
    ): ReadingStatus {
        fun matchShelfTokens(raw: String): ReadingStatus? {
            val tokens = raw
                .lowercase()
                .split(',', ';', '\t')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            return when {
                tokens.any { it in setOf("currently-reading", "lendo", "reading", "skoob-lendo") } -> ReadingStatus.READING
                tokens.any {
                    it in setOf(
                        "abandoned",
                        "did-not-finish",
                        "dnf",
                        "abandonado",
                        "abandonados",
                        "skoob-abandonados"
                    )
                } -> ReadingStatus.ABANDONED
                tokens.any { it in setOf("to-read", "quero-ler", "vou-ler", "skoob-quero-ler", "skoob-vou-ler") } ->
                    ReadingStatus.WANT_TO_READ
                tokens.any { it in setOf("read", "lido", "lidos", "skoob-lidos") } -> ReadingStatus.READ
                else -> null
            }
        }

        // Primary Exclusive Shelf always takes precedence over custom tags/bookshelves
        matchShelfTokens(primaryShelf)?.let { return it }
        matchShelfTokens(secondaryShelves)?.let { return it }
        return if (hasDateRead) ReadingStatus.READ else ReadingStatus.WANT_TO_READ
    }

    private fun resolveFormat(binding: String, rawIsbn: String): BookFormat {
        val lower = binding.lowercase()
        return when {
            "audio" in lower -> BookFormat.AUDIOBOOK
            "kindle" in lower || "ebook" in lower || "e-book" in lower -> BookFormat.KINDLE
            "celular" in lower || "mobile" in lower || "pdf" in lower -> BookFormat.MOBILE
            rawIsbn.length == 10 && rawIsbn.startsWith("B0", ignoreCase = true) -> BookFormat.KINDLE
            else -> BookFormat.PHYSICAL
        }
    }

    private fun parseHalfStarRating(raw: String): Float? {
        if (raw.isBlank()) return null
        val normalized = raw.replace(',', '.')
        val numeric = normalized.toFloatOrNull() ?: return null
        if (numeric <= 0f) return null
        val snapped = (kotlin.math.round(numeric * 2f) / 2f).coerceIn(0.5f, 5f)
        return snapped
    }

    private fun extractSkoobHalfStarFromReview(review: String?): Float? {
        if (review.isNullOrBlank()) return null
        val match = Regex("""Nota original no Skoob:\s*([0-5](?:[.,]5)?)/5""", RegexOption.IGNORE_CASE)
            .find(review) ?: return null
        return parseHalfStarRating(match.groupValues[1])
    }

    private fun extractCustomTags(secondaryShelves: String): String {
        if (secondaryShelves.isBlank()) return ""
        val ignored = setOf(
            "read", "to-read", "currently-reading", "abandoned", "did-not-finish", "dnf",
            "skoob-favoritos", "skoob-tenho", "skoob-abandonados", "skoob-lidos", "skoob-lendo",
            "skoob-quero-ler", "skoob-vou-ler", "favoritos", "favorites", "favorite", "tenho", "owned"
        )
        return secondaryShelves
            .split(',', ';')
            .flatMap { part ->
                if (part.trim().startsWith("skoob-", ignoreCase = true)) {
                    part.trim().split(' ')
                } else {
                    listOf(part.trim())
                }
            }
            .map { it.trim().removePrefix("skoob-") }
            .filter { it.isNotEmpty() && it.lowercase() !in ignored && "skoob-${it.lowercase()}" !in ignored }
            .distinctBy { it.lowercase() }
            .joinToString(", ")
    }

    fun exportToCsv(books: List<BookEntity>): String {
        val header = listOf(
            "Title",
            "Author",
            "ISBN",
            "My Rating",
            "Publisher",
            "Binding",
            "Number of Pages",
            "Year Published",
            "Date Read",
            "Date Added",
            "Exclusive Shelf",
            "Bookshelves",
            "Favorite",
            "Owned",
            "Rereads",
            "Lent To",
            "My Review"
        ).joinToString(",")

        val rows = books.map { book ->
            val shelf = when (book.status) {
                ReadingStatus.READ -> "read"
                ReadingStatus.READING -> "currently-reading"
                ReadingStatus.WANT_TO_READ -> "to-read"
                ReadingStatus.ABANDONED -> "abandoned"
            }
            val bookshelves = buildList {
                if (book.isFavorite) add("favoritos")
                if (book.isOwned) add("tenho")
                addAll(book.tagList)
            }.joinToString(", ")
            val ratingText = book.effectiveRating?.let { r ->
                if (r % 1f == 0f) r.toInt().toString() else r.toString()
            }.orEmpty()
            val dateRead = book.finishedAt?.let { LocalDate.ofEpochDay(it).toString() }.orEmpty()
            val dateAdded = java.time.Instant.ofEpochMilli(book.createdAt)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .toString()

            listOf(
                book.title,
                book.authors,
                book.isbn.orEmpty(),
                ratingText,
                book.publisher.orEmpty(),
                book.format.label,
                if (book.totalPages > 0) book.totalPages.toString() else "",
                book.publishedYear.orEmpty(),
                dateRead,
                dateAdded,
                shelf,
                bookshelves,
                if (book.isFavorite) "Sim" else "Não",
                if (book.isOwned) "Sim" else "Não",
                book.rereadCount.toString(),
                book.lentTo.orEmpty(),
                book.reviewComment.orEmpty()
            ).joinToString(",") { escapeCsvField(it) }
        }

        return (listOf(header) + rows).joinToString("\n")
    }

    private fun escapeCsvField(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }

    private fun parseDate(raw: String): LocalDate? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val datePart = trimmed.take(10)
        return runCatching { LocalDate.parse(datePart) }.getOrNull()
            ?: runCatching { LocalDate.parse(datePart, slashIsoDateFormatter) }.getOrNull()
            ?: runCatching { LocalDate.parse(datePart, brDateFormatter) }.getOrNull()
    }

    private fun LocalDate.toEpochMillis(): Long =
        atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun cleanIsbnField(raw: String): String {
        return raw.trim()
            .removePrefix("=")
            .trim('"')
            .trim()
    }

    private fun decodeText(value: String): String {
        val unescapedUnicode = unicodeEscapeRegex.replace(value) { match ->
            match.groupValues[1].toInt(16).toChar().toString()
        }
        return unescapedUnicode
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("<br/>", "\n")
            .replace("<br>", "\n")
    }

    private fun parseCsvRows(input: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < input.length) {
            val c = input[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> {
                        if (field.isEmpty()) {
                            inQuotes = true
                        } else {
                            field.append(c)
                        }
                    }
                    delimiter -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < input.length && input[i + 1] == '\n') {
                            i++
                        }
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }
}
