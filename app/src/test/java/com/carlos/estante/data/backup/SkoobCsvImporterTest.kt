package com.carlos.estante.data.backup

import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SkoobCsvImporterTest {

    private val importer = SkoobCsvImporter()

    @Test
    fun `parses real Skoob CSV with quoted commas, unicode escapes, shelves and dates`() {
        val sampleCsv = """
            Title, Author, ISBN, My Rating, Average Rating, Publisher, Binding, Year Published, Original Publication Year, Date Read, Date Added,Shelves, Bookshelves, My Review
            1984,George Orwell,6555522267,5,4.4,Ciranda Cultural,,2021,,,,to-read,skoob-tenho,
            "Eu, robô",Isaac Asimov,8576572001,4,4.3,Aleph,,2014,,2026-03-30,,read,,
            O Mundo de Sofia,Jostein Gaarder,8571644756,5,4.2,Companhia das Letras,,1995,,,,currently-reading,skoob-tenho,
            O Programador Pragmático,"David Thomas, Andrew Hunt",8577807002,0,4.4,Bookman,,2010,,,,,skoob-abandonados,
            O Cortiço,Aluísio Azevedo,B07SLSBXXW,4,3.8,Objetivo,,2008,,2026-10-29,,read,skoob-tenho,"Nota original no Skoob: 3,5/5."
            Thunderhead (Scythe #2),Neal Shusterman,1442472456,5,4.4,Simon \u0026 Schuster Books For Young Readers,,2018,,2022-03-08,,read,skoob-tenho,
            Um estudo em vermelho (Coleção L\u0026PM Pocket #82),Sir Arthur Conan Doyle,8506029945,5,4.2,Melhoramentos,,2010,,,,read,skoob-tenho,"Nota original no Skoob: 4,5/5."
            A Perseguição (The Chase),Sidney Sheldon,8501041297,5,3.6,Record,,2011,,,,,skoob-tenho,
            One Piece #2,Eiichiro Oda,,4,4.6,Conrad,,2002,,,,read,,
        """.trimIndent()

        val result = importer.parse(sampleCsv)
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertEquals(9, parsed.books.size)
        assertEquals(0, parsed.skippedRows)

        val euRobo = parsed.books.first { it.book.title == "Eu, robô" }
        assertEquals("Isaac Asimov", euRobo.book.authors)
        assertEquals(ReadingStatus.READ, euRobo.book.status)
        assertEquals(4, euRobo.book.rating)
        assertEquals(LocalDate.of(2026, 3, 30).toEpochDay(), euRobo.book.finishedAt)
        assertEquals(HistoryEntryType.FINISHED, euRobo.initialHistory?.entryType)

        val sofia = parsed.books.first { it.book.title == "O Mundo de Sofia" }
        assertEquals(ReadingStatus.READING, sofia.book.status)
        assertEquals(HistoryEntryType.STARTED, sofia.initialHistory?.entryType)

        val pragmatico = parsed.books.first { it.book.title == "O Programador Pragmático" }
        assertEquals("David Thomas, Andrew Hunt", pragmatico.book.authors)
        assertEquals(ReadingStatus.ABANDONED, pragmatico.book.status)
        assertNull(pragmatico.book.rating)

        val cortico = parsed.books.first { it.book.title == "O Cortiço" }
        assertEquals(BookFormat.KINDLE, cortico.book.format)
        assertEquals("Nota original no Skoob: 3,5/5.", cortico.book.reviewComment)
        assertEquals(3.5f, cortico.book.effectiveRating)
        assertTrue(cortico.book.isOwned)

        val thunderhead = parsed.books.first { it.book.title == "Thunderhead (Scythe #2)" }
        assertEquals("Simon & Schuster Books For Young Readers", thunderhead.book.publisher)

        val estudo = parsed.books.first { it.book.title.startsWith("Um estudo em vermelho") }
        assertEquals("Um estudo em vermelho (Coleção L&PM Pocket #82)", estudo.book.title)
        assertEquals(4.5f, estudo.book.effectiveRating)

        // Export round-trip check
        val exportedCsv = importer.exportToCsv(parsed.books.map { it.book })
        val reimported = importer.parse(exportedCsv).getOrThrow()
        assertEquals(parsed.books.size, reimported.books.size)
        val reimportedEstudo = reimported.books.first { it.book.title.startsWith("Um estudo em vermelho") }
        assertEquals(4.5f, reimportedEstudo.book.effectiveRating)

        val perseguicao = parsed.books.first { it.book.title == "A Perseguição (The Chase)" }
        assertEquals(ReadingStatus.WANT_TO_READ, perseguicao.book.status)

        val onePiece2 = parsed.books.first { it.book.title == "One Piece #2" }
        assertNull(onePiece2.book.isbn)
        assertEquals(ReadingStatus.READ, onePiece2.book.status)
    }

    @Test
    fun `parses Goodreads CSV with formula-wrapped ISBN13, page counts and slash dates`() {
        val goodreadsCsv = listOf(
            "Title,Author,ISBN,ISBN13,My Rating,Publisher,Binding,Number of Pages,Year Published,Date Read,Date Added,Exclusive Shelf,My Review",
            "\"Dune\",\"Frank Herbert\",\"=\"\"0441172717\"\"\",\"=\"\"9780441172719\"\"\",5,\"Ace\",\"Paperback\",688,1990,2025/08/14,2025/07/01,read,\"Obra-prima!\""
        ).joinToString("\n")

        val parsed = importer.parse(goodreadsCsv).getOrThrow()
        assertEquals(1, parsed.books.size)
        val book = parsed.books.first().book
        assertEquals("9780441172719", book.isbn)
        assertEquals(688, book.totalPages)
        assertEquals(688, book.currentPage)
        assertEquals(LocalDate.of(2025, 8, 14).toEpochDay(), book.finishedAt)
        assertEquals("Obra-prima!", book.reviewComment)
    }
}
