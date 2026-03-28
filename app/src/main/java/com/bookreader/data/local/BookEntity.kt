package com.bookreader.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.bookreader.domain.model.Book
import com.bookreader.domain.model.BookFormat

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val author: String,
    val coverPath: String?,
    val filePath: String,
    val format: String,
    val description: String?,
    val totalPages: Int,
    val currentPosition: Int,
    val lastReadTime: Long,
    val addedTime: Long,
    val sortOrder: Int
) {
    fun toDomain(): Book = Book(
        id = id,
        title = title,
        author = author,
        coverPath = coverPath,
        filePath = filePath,
        format = BookFormat.valueOf(format),
        description = description,
        totalPages = totalPages,
        currentPosition = currentPosition,
        lastReadTime = lastReadTime,
        addedTime = addedTime,
        sortOrder = sortOrder
    )

    companion object {
        fun fromDomain(book: Book): BookEntity = BookEntity(
            id = book.id,
            title = book.title,
            author = book.author,
            coverPath = book.coverPath,
            filePath = book.filePath,
            format = book.format.name,
            description = book.description,
            totalPages = book.totalPages,
            currentPosition = book.currentPosition,
            lastReadTime = book.lastReadTime,
            addedTime = book.addedTime,
            sortOrder = book.sortOrder
        )
    }
}
