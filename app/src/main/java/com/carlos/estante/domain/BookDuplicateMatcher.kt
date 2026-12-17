package com.carlos.estante.domain

import com.carlos.estante.data.local.entity.BookEntity
import java.text.Normalizer

/**
 * Detects whether a candidate book is already present in the user's library,
 * matching by normalized ISBN first, then by accent/case-insensitive title + author.
 */
object BookDuplicateMatcher {

    fun findDuplicate(candidate: BookEntity, existing: List<BookEntity>): BookEntity? {
        val candidateIsbn = candidate.isbn?.let { canonicalIsbn(it) }
        if (candidateIsbn != null) {
            val isbnMatch = existing.firstOrNull { book ->
                book.id != candidate.id &&
                    book.isbn?.let { canonicalIsbn(it) } == candidateIsbn
            }
            if (isbnMatch != null) return isbnMatch
        }

        val candidateTitle = normalizeText(candidate.title)
        if (candidateTitle.isBlank()) return null
        val candidateAuthor = normalizeAuthor(candidate.authors)

        return existing.firstOrNull { book ->
            if (book.id == candidate.id) return@firstOrNull false
            val existingTitle = normalizeText(book.title)
            if (existingTitle != candidateTitle) return@firstOrNull false

            val existingAuthor = normalizeAuthor(book.authors)
            authorsMatch(candidateAuthor, existingAuthor)
        }
    }

    private fun canonicalIsbn(raw: String): String? {
        val normalized = StatusTransitionHelper.normalizeIsbn(raw) ?: return null
        if (normalized.length == 13) return normalized
        // Convert ISBN-10 to ISBN-13 (978 prefix + 9 body digits + check digit)
        val body12 = "978" + normalized.substring(0, 9)
        var sum = 0
        for (i in body12.indices) {
            val digit = body12[i] - '0'
            sum += if (i % 2 == 0) digit else digit * 3
        }
        val check = (10 - (sum % 10)) % 10
        return body12 + check
    }

    private fun authorsMatch(a: String, b: String): Boolean {
        if (a.isBlank() || b.isBlank()) return true
        if (a == "autor desconhecido" || b == "autor desconhecido") return true
        if (a == b) return true

        val tokensA = a.split(" ").filter { it.length >= 2 }.toSet()
        val tokensB = b.split(" ").filter { it.length >= 2 }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return true
        return tokensA == tokensB || tokensA.containsAll(tokensB) || tokensB.containsAll(tokensA)
    }

    internal fun normalizeText(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
        val withoutAccents = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return withoutAccents
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalizeAuthor(raw: String): String = normalizeText(raw)
}
