package com.bookreader.domain.usecase

import com.bookreader.domain.model.Book
import com.bookreader.domain.repository.BookRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetAllBooksUseCase @Inject constructor(
    private val repository: BookRepository
) {
    operator fun invoke(): Flow<List<Book>> = repository.getAllBooks()
}

class SearchBooksUseCase @Inject constructor(
    private val repository: BookRepository
) {
    operator fun invoke(query: String): Flow<List<Book>> = repository.searchBooks(query)
}

class ImportBookUseCase @Inject constructor(
    private val repository: BookRepository
) {
    suspend operator fun invoke(filePath: String): Result<Book> = repository.importBook(filePath)
}

class DeleteBookUseCase @Inject constructor(
    private val repository: BookRepository
) {
    suspend operator fun invoke(book: Book) = repository.deleteBook(book)
}

class UpdateReadingProgressUseCase @Inject constructor(
    private val repository: BookRepository
) {
    suspend operator fun invoke(bookId: Long, position: Int) =
        repository.updateReadingProgress(bookId, position)
}

class UpdateBookSortOrderUseCase @Inject constructor(
    private val repository: BookRepository
) {
    suspend operator fun invoke(books: List<Book>) = repository.updateSortOrders(books)
}
