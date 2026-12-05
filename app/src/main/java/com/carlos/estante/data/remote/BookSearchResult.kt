package com.carlos.estante.data.remote

import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.ReadingStatus

/**
 * Normalized book search result returned by BrasilAPI, Google Books, or Open Library.
 */
data class BookSearchResult(
    val title: String,
    val authors: String,
    val isbn: String? = null,
    val publisher: String? = null,
    val publishedYear: String? = null,
    val totalPages: Int = 0,
    val coverUrl: String? = null,
    val description: String? = null,
    val source: String
) {
    fun toBookEntity(
        format: BookFormat = BookFormat.PHYSICAL,
        status: ReadingStatus = ReadingStatus.WANT_TO_READ
    ): BookEntity = BookEntity(
        title = title,
        authors = authors.ifBlank { "Autor desconhecido" },
        isbn = isbn,
        publisher = publisher,
        publishedYear = publishedYear,
        totalPages = totalPages,
        coverUrl = coverUrl,
        description = description,
        format = format,
        status = status
    )
}
