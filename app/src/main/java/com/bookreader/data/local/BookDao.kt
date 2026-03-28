package com.bookreader.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY sortOrder ASC, addedTime DESC")
    fun getAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE title LIKE '%' || :query || '%' OR author LIKE '%' || :query || '%' ORDER BY sortOrder ASC")
    fun searchBooks(query: String): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getBookById(id: Long): BookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Update
    suspend fun updateBook(book: BookEntity)

    @Delete
    suspend fun deleteBook(book: BookEntity)

    @Query("UPDATE books SET currentPosition = :position, lastReadTime = :time WHERE id = :bookId")
    suspend fun updateReadingProgress(bookId: Long, position: Int, time: Long)

    @Update
    suspend fun updateBooks(books: List<BookEntity>)

    @Query("SELECT COALESCE(MAX(sortOrder), 0) + 1 FROM books")
    suspend fun getNextSortOrder(): Int
}
