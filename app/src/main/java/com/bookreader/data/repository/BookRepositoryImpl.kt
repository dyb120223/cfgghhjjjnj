package com.bookreader.data.repository

import android.content.Context
import android.net.Uri
import com.bookreader.data.local.BookDao
import com.bookreader.data.local.BookEntity
import com.bookreader.data.parser.EpubParser
import com.bookreader.data.parser.PdfParser
import com.bookreader.data.parser.TxtParser
import com.bookreader.data.parser.mobi.MobiParser
import com.bookreader.domain.model.Book
import com.bookreader.domain.model.BookFormat
import com.bookreader.domain.model.BookMetadata
import com.bookreader.domain.repository.BookRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bookDao: BookDao,
    private val epubParser: EpubParser,
    private val txtParser: TxtParser,
    private val pdfParser: PdfParser,
    private val mobiParser: MobiParser
) : BookRepository {

    private val booksDir: File by lazy {
        File(context.filesDir, "books").also { if (!it.exists()) it.mkdirs() }
    }

    override fun getAllBooks(): Flow<List<Book>> {
        return bookDao.getAllBooks().map { entities -> entities.map { it.toDomain() } }
    }

    override fun searchBooks(query: String): Flow<List<Book>> {
        return bookDao.searchBooks(query).map { entities -> entities.map { it.toDomain() } }
    }

    override suspend fun getBookById(id: Long): Book? {
        return bookDao.getBookById(id)?.toDomain()
    }

    override suspend fun insertBook(book: Book): Long {
        return bookDao.insertBook(BookEntity.fromDomain(book))
    }

    override suspend fun updateBook(book: Book) {
        bookDao.updateBook(BookEntity.fromDomain(book))
    }

    override suspend fun deleteBook(book: Book) {
        val file = File(book.filePath)
        if (file.exists()) file.delete()
        book.coverPath?.let { File(it).delete() }
        bookDao.deleteBook(BookEntity.fromDomain(book))
    }

    override suspend fun updateReadingProgress(bookId: Long, position: Int) {
        bookDao.updateReadingProgress(bookId, position, System.currentTimeMillis())
    }

    override suspend fun updateSortOrders(books: List<Book>) {
        val entities = books.mapIndexed { index, book -> 
            BookEntity.fromDomain(book.copy(sortOrder = index))
        }
        bookDao.updateBooks(entities)
    }

    override suspend fun importBook(filePath: String): Result<Book> = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(filePath)
            val fileName = getFileName(uri) ?: "unknown"
            val format = getFormatFromFileName(fileName)
            
            val metadataResult = parseBookMetadata(filePath)
            val metadata = metadataResult.getOrThrow()
            
            val destFile = File(booksDir, "${System.currentTimeMillis()}_$fileName")
            copyFile(uri, destFile)
            
            val sortOrder = bookDao.getNextSortOrder()
            
            val book = Book(
                title = metadata.title,
                author = metadata.author,
                filePath = destFile.absolutePath,
                format = format,
                description = metadata.description,
                totalPages = metadata.totalPages,
                sortOrder = sortOrder
            )
            
            val bookId = insertBook(book)
            
            if (format == BookFormat.EPUB) {
                val coverPath = epubParser.saveCover(destFile.absolutePath, bookId)
                if (coverPath != null) {
                    updateBook(book.copy(id = bookId, coverPath = coverPath))
                }
            }
            
            Result.success(book.copy(id = bookId, coverPath = book.coverPath))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun parseBookMetadata(filePath: String): Result<BookMetadata> {
        return try {
            val format = getFormatFromFileName(File(filePath).name)
            when (format) {
                BookFormat.EPUB -> epubParser.parseMetadata(filePath)
                BookFormat.TXT -> txtParser.parseMetadata(filePath)
                BookFormat.PDF -> pdfParser.parseMetadata(filePath)
                BookFormat.MOBI, BookFormat.AZW3 -> mobiParser.parseMetadata(filePath)
                else -> Result.failure(Exception("Unsupported format"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun getFileName(uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            cursor.moveToFirst()
            if (nameIndex >= 0) cursor.getString(nameIndex) else null
        }
    }

    private fun getFormatFromFileName(fileName: String): BookFormat {
        val ext = fileName.substringAfterLast('.', "").uppercase()
        return try {
            BookFormat.valueOf(ext)
        } catch (e: Exception) {
            throw Exception("不支持的文件格式: $ext")
        }
    }

    private fun copyFile(uri: Uri, destFile: File) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        }
    }
}
