package com.carlos.estante.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.entity.BookWithHistory
import com.carlos.estante.data.local.entity.ReadingHistoryEntity
import kotlinx.coroutines.flow.Flow

data class BookNoteCount(
    val bookId: Long,
    val noteCount: Int
)

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY updatedAt DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query(
        "SELECT bookId, COUNT(*) AS noteCount FROM reading_history " +
            "WHERE entryType = 'NOTE' OR (entryType = 'PROGRESS' AND TRIM(note) != '') " +
            "GROUP BY bookId"
    )
    fun observeNoteCountsByBook(): Flow<List<BookNoteCount>>

    @Query("SELECT * FROM reading_history ORDER BY recordedAt DESC, id DESC LIMIT 50")
    fun observeRecentHistory(): Flow<List<ReadingHistoryEntity>>

    @Query("SELECT * FROM reading_history ORDER BY recordedAt DESC, id DESC")
    fun observeAllHistory(): Flow<List<ReadingHistoryEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId")
    fun observeBook(bookId: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :bookId")
    suspend fun getBookById(bookId: Long): BookEntity?

    @Query("SELECT * FROM books WHERE isbn = :isbn LIMIT 1")
    suspend fun getBookByIsbn(isbn: String): BookEntity?

    @Transaction
    @Query("SELECT * FROM books ORDER BY updatedAt DESC")
    suspend fun getAllBooksWithHistory(): List<BookWithHistory>

    @Query("SELECT * FROM reading_history WHERE bookId = :bookId ORDER BY recordedAt DESC, id DESC")
    fun observeHistoryForBook(bookId: Long): Flow<List<ReadingHistoryEntity>>

    @Query("SELECT * FROM reading_history WHERE bookId = :bookId ORDER BY recordedAt DESC, id DESC")
    suspend fun getHistoryForBookOnce(bookId: Long): List<ReadingHistoryEntity>

    @Query("SELECT * FROM reading_history WHERE id = :entryId LIMIT 1")
    suspend fun getHistoryEntryById(entryId: Long): ReadingHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Update
    suspend fun updateBook(book: BookEntity)

    @Delete
    suspend fun deleteBook(book: BookEntity)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryEntry(entry: ReadingHistoryEntity): Long

    @Update
    suspend fun updateHistoryEntry(entry: ReadingHistoryEntity)

    @Delete
    suspend fun deleteHistoryEntry(entry: ReadingHistoryEntity)

    @Query("DELETE FROM reading_history WHERE id = :entryId")
    suspend fun deleteHistoryEntryById(entryId: Long)

    @Query(
        "DELETE FROM reading_history WHERE bookId = :bookId " +
            "AND entryType IN ('STARTED', 'FINISHED', 'STATUS_CHANGE') " +
            "AND recordedAt >= :sinceMillis"
    )
    suspend fun deleteAutoStatusEntriesSince(bookId: Long, sinceMillis: Long)

    @Query("DELETE FROM books")
    suspend fun deleteAllBooks()

    @Transaction
    suspend fun runInTransaction(block: suspend () -> Unit) {
        block()
    }

    @Transaction
    suspend fun replaceAllBooksWithHistory(items: List<Pair<BookEntity, List<ReadingHistoryEntity>>>) {
        deleteAllBooks()
        items.forEach { (book, historyEntries) ->
            val insertedBookId = insertBook(book.copy(id = 0))
            historyEntries.forEach { entry ->
                insertHistoryEntry(entry.copy(id = 0, bookId = insertedBookId))
            }
        }
    }
}
