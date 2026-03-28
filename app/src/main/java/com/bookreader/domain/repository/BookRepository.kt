package com.bookreader.domain.repository

import com.bookreader.domain.model.Book
import com.bookreader.domain.model.BookMetadata
import com.bookreader.domain.model.ReadingProgress
import kotlinx.coroutines.flow.Flow

interface BookRepository {
    fun getAllBooks(): Flow<List<Book>>
    fun searchBooks(query: String): Flow<List<Book>>
    suspend fun getBookById(id: Long): Book?
    suspend fun insertBook(book: Book): Long
    suspend fun updateBook(book: Book)
    suspend fun deleteBook(book: Book)
    suspend fun updateReadingProgress(bookId: Long, position: Int)
    suspend fun updateSortOrders(books: List<Book>)
    suspend fun importBook(filePath: String): Result<Book>
    suspend fun parseBookMetadata(filePath: String): Result<BookMetadata>
}
