package com.carlos.estante.data.backup

import com.carlos.estante.data.local.entity.BookCharacterEntity
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.BookWithHistory
import com.carlos.estante.data.local.entity.CharacterRelationEntity
import com.carlos.estante.data.local.entity.ReadingHistoryEntity
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.CharacterRole
import com.carlos.estante.data.local.model.HistoryEntryType
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.data.local.model.RelationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BackupManagerTest {

    @Test
    fun `exportToJson and parseFromJson preserve books, notes and annual goal`() {
        val manager = BackupManager()
        val book = BookEntity(
            id = 10,
            title = "O Nome do Vento",
            authors = "Patrick Rothfuss",
            isbn = "9788599296493",
            totalPages = 656,
            currentPage = 120,
            format = BookFormat.KINDLE,
            status = ReadingStatus.READING,
            rating = 5,
            reviewComment = "Fantasia envolvente",
            startedAt = LocalDate.of(2026, 12, 1).toEpochDay()
        )
        val history = listOf(
            ReadingHistoryEntity(
                id = 1,
                bookId = 10,
                recordedAt = 1700000000000L,
                pageNumber = 120,
                percentage = 18.29f,
                note = "Ótima introdução na pousada Marco do Percurso.",
                entryType = HistoryEntryType.PROGRESS
            )
        )

        val json = manager.exportToJson(
            booksWithHistory = listOf(BookWithHistory(book, history)),
            annualGoal = 24
        )
        val parsed = manager.parseFromJson(json)

        assertTrue(parsed.isSuccess)
        val backup = parsed.getOrThrow()
        assertEquals(24, backup.annualReadingGoal)
        assertEquals(1, backup.books.size)
        assertEquals("O Nome do Vento", backup.books[0].title)
        assertEquals(BookFormat.KINDLE, backup.books[0].format)
        assertEquals(1, backup.books[0].history.size)
        assertEquals("Ótima introdução na pousada Marco do Percurso.", backup.books[0].history[0].note)
    }

    @Test
    fun `mergeBackups preserves remote books when local library is empty`() {
        val manager = BackupManager()
        val remote = EstanteBackup(
            annualReadingGoal = 20,
            books = listOf(
                BackupBook(
                    title = "Duna",
                    authors = "Frank Herbert",
                    isbn = "9788576573135",
                    status = ReadingStatus.READ,
                    updatedAt = 1000L
                )
            )
        )
        val localEmpty = EstanteBackup(annualReadingGoal = 12, books = emptyList())

        val result = manager.mergeBackups(local = localEmpty, remote = remote)

        assertEquals(1, result.totalBooks)
        assertEquals(1, result.addedFromRemoteCount)
        assertEquals(20, result.mergedBackup.annualReadingGoal)
        assertEquals("Duna", result.mergedBackup.books.first().title)
    }

    @Test
    fun `mergeBackups combines remote-only, local-only, and merges history for shared book`() {
        val manager = BackupManager()
        val sharedRemote = BackupBook(
            title = "Torto Arado",
            authors = "Itamar Vieira Junior",
            isbn = "9786580309313",
            currentPage = 50,
            updatedAt = 1000L,
            history = listOf(
                BackupHistoryEntry(recordedAt = 1000L, pageNumber = 50, note = "Nota remota")
            )
        )
        val remoteOnly = BackupBook(
            title = "1984",
            authors = "George Orwell",
            isbn = "9788535914849",
            updatedAt = 900L
        )
        val sharedLocal = BackupBook(
            title = "Torto Arado",
            authors = "Itamar Vieira Junior",
            isbn = "9786580309313",
            currentPage = 140,
            updatedAt = 2000L,
            history = listOf(
                BackupHistoryEntry(recordedAt = 1000L, pageNumber = 50, note = "Nota remota"),
                BackupHistoryEntry(recordedAt = 2000L, pageNumber = 140, note = "Nota local nova")
            )
        )
        val localOnly = BackupBook(
            title = "O Hobbit",
            authors = "J.R.R. Tolkien",
            isbn = "9788595084742",
            updatedAt = 2500L
        )

        val result = manager.mergeBackups(
            local = EstanteBackup(books = listOf(sharedLocal, localOnly)),
            remote = EstanteBackup(books = listOf(sharedRemote, remoteOnly))
        )

        assertEquals(3, result.totalBooks)
        assertEquals(1, result.addedFromRemoteCount)
        assertTrue(result.hasRemoteChangesForLocal)
        val mergedTorto = result.mergedBackup.books.first { it.isbn == "9786580309313" }
        assertEquals(140, mergedTorto.currentPage)
        assertEquals(2, mergedTorto.history.size)
    }

    @Test
    fun `mergeBackups reports no remote changes when local is newer than remote`() {
        val manager = BackupManager()
        val remote = EstanteBackup(
            books = listOf(
                BackupBook(
                    title = "Dom Casmurro",
                    authors = "Machado de Assis",
                    isbn = "9788535914849",
                    totalPages = 200,
                    currentPage = 10,
                    updatedAt = 1000L,
                    history = listOf(
                        BackupHistoryEntry(recordedAt = 1000L, pageNumber = 10, note = "Início")
                    )
                )
            )
        )
        val local = EstanteBackup(
            books = listOf(
                BackupBook(
                    title = "Dom Casmurro",
                    authors = "Machado de Assis",
                    isbn = "9788535914849",
                    totalPages = 256,
                    currentPage = 45,
                    updatedAt = 2000L,
                    history = listOf(
                        BackupHistoryEntry(recordedAt = 1000L, pageNumber = 10, note = "Início"),
                        BackupHistoryEntry(recordedAt = 2000L, pageNumber = 45, note = "Editado agora")
                    )
                )
            )
        )

        val result = manager.mergeBackups(local = local, remote = remote)

        assertFalse(result.hasRemoteChangesForLocal)
        assertEquals(0, result.addedFromRemoteCount)
        assertEquals(0, result.updatedFromRemoteCount)
        assertEquals(256, result.mergedBackup.books.first().totalPages)
    }

    @Test
    fun `mergeBackups flags remote changes when remote book is newer`() {
        val manager = BackupManager()
        val local = EstanteBackup(
            books = listOf(
                BackupBook(
                    title = "Dom Casmurro",
                    authors = "Machado de Assis",
                    isbn = "9788535914849",
                    currentPage = 10,
                    updatedAt = 1000L
                )
            )
        )
        val remote = EstanteBackup(
            books = listOf(
                BackupBook(
                    title = "Dom Casmurro",
                    authors = "Machado de Assis",
                    isbn = "9788535914849",
                    currentPage = 90,
                    updatedAt = 3000L
                )
            )
        )

        val result = manager.mergeBackups(local = local, remote = remote)

        assertTrue(result.hasRemoteChangesForLocal)
        assertEquals(0, result.addedFromRemoteCount)
        assertEquals(1, result.updatedFromRemoteCount)
        assertEquals(90, result.mergedBackup.books.first().currentPage)
    }

    @Test
    fun `exportToJson and parseFromJson preserve characters and relations`() {
        val manager = BackupManager()
        val book = BookEntity(
            id = 42,
            title = "A Sociedade do Anel",
            authors = "J.R.R. Tolkien",
            isbn = "8595084750"
        )
        val characters = listOf(
            BookCharacterEntity(id = 1, bookId = 42, name = "Frodo", alias = "Portador do Anel", role = CharacterRole.PROTAGONIST, posX = 0f, posY = 0f),
            BookCharacterEntity(id = 2, bookId = 42, name = "Sam", description = "Melhor amigo de Frodo", role = CharacterRole.ALLY, posX = 200f, posY = 50f)
        )
        val relations = listOf(
            CharacterRelationEntity(
                id = 10,
                bookId = 42,
                fromCharacterId = 1,
                toCharacterId = 2,
                label = "melhor amigo",
                relationType = RelationType.ALLY,
                isDirected = false
            )
        )

        val json = manager.exportToJson(
            booksWithHistory = listOf(BookWithHistory(book, emptyList())),
            annualGoal = 12,
            charactersByBook = mapOf(42L to characters),
            relationsByBook = mapOf(42L to relations)
        )

        val parsed = manager.parseFromJson(json).getOrThrow()
        val savedBook = parsed.books.first()
        assertEquals(2, savedBook.characters.size)
        assertEquals("Portador do Anel", savedBook.characters.first { it.name == "Frodo" }.alias)
        assertEquals(1, savedBook.characterRelations.size)
        assertEquals("melhor amigo", savedBook.characterRelations.first().label)
        assertEquals("Frodo", savedBook.characterRelations.first().fromName)
        assertEquals("Sam", savedBook.characterRelations.first().toName)
    }

    @Test
    fun `mergeBackups does not resurrect a locally deleted book from remote Drive backup`() {
        val manager = BackupManager()
        val sofia = BackupBook(title = "O Mundo de Sofia", authors = "Jostein Gaarder", isbn = "8571644756", updatedAt = 1000L)
        val cortico = BackupBook(title = "O Cortiço", authors = "Aluísio Azevedo", updatedAt = 1000L)
        val corticoKey = manager.bookKey(cortico)

        val remote = EstanteBackup(books = listOf(sofia, cortico))
        val local = EstanteBackup(
            books = listOf(sofia),
            deletedBooks = mapOf(corticoKey to 2000L)
        )

        val result = manager.mergeBackups(local = local, remote = remote)

        assertEquals(1, result.totalBooks)
        assertEquals("O Mundo de Sofia", result.mergedBackup.books.single().title)
        assertEquals(2000L, result.mergedBackup.deletedBooks[corticoKey])
        assertFalse(result.hasRemoteChangesForLocal)
    }

    @Test
    fun `mergeBackups keeps a book re-added after an older deletion tombstone`() {
        val manager = BackupManager()
        val cortico = BackupBook(title = "O Cortiço", authors = "Aluísio Azevedo", updatedAt = 3000L)
        val corticoKey = manager.bookKey(cortico)

        val remote = EstanteBackup(
            books = emptyList(),
            deletedBooks = mapOf(corticoKey to 2000L)
        )
        val local = EstanteBackup(
            books = listOf(cortico),
            deletedBooks = emptyMap()
        )

        val result = manager.mergeBackups(local = local, remote = remote)

        assertEquals(1, result.totalBooks)
        assertEquals("O Cortiço", result.mergedBackup.books.single().title)
        assertFalse(corticoKey in result.mergedBackup.deletedBooks)
    }
}
