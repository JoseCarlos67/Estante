package com.carlos.estante.domain

import com.carlos.estante.data.local.entity.BookEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BookDuplicateMatcherTest {

    @Test
    fun detectsDuplicateByNormalizedIsbn() {
        val existing = listOf(
            BookEntity(id = 1, title = "O Mundo de Sofia", authors = "Jostein Gaarder", isbn = "8571644756")
        )
        val candidate = BookEntity(
            id = 0,
            title = "O Mundo de Sofia (Edição Especial)",
            authors = "Gaarder",
            isbn = "85-7164-475-6"
        )
        val match = BookDuplicateMatcher.findDuplicate(candidate, existing)
        assertNotNull(match)
        assertEquals(1L, match?.id)
    }

    @Test
    fun detectsDuplicateByAccentAndCaseInsensitiveTitleAndAuthor() {
        val existing = listOf(
            BookEntity(id = 2, title = "O Cortiço", authors = "Aluísio Azevedo")
        )
        val candidate = BookEntity(
            id = 0,
            title = "  o cortico  ",
            authors = "Aluisio Azevedo"
        )
        val match = BookDuplicateMatcher.findDuplicate(candidate, existing)
        assertNotNull(match)
        assertEquals(2L, match?.id)
    }

    @Test
    fun allowsDifferentBooksBySameAuthor() {
        val existing = listOf(
            BookEntity(id = 3, title = "Eu, Robô", authors = "Isaac Asimov", isbn = "9788576572008")
        )
        val candidate = BookEntity(
            id = 0,
            title = "Fundação",
            authors = "Isaac Asimov",
            isbn = "9788576570660"
        )
        assertNull(BookDuplicateMatcher.findDuplicate(candidate, existing))
    }

    @Test
    fun ignoresSelfWhenEditingExistingBook() {
        val existing = listOf(
            BookEntity(id = 5, title = "Duna", authors = "Frank Herbert", isbn = "9788576573135")
        )
        val editing = BookEntity(id = 5, title = "Duna", authors = "Frank Herbert", isbn = "9788576573135")
        assertNull(BookDuplicateMatcher.findDuplicate(editing, existing))
    }
}
