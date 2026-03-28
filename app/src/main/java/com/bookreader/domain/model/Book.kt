package com.bookreader.domain.model

enum class BookFormat {
    EPUB,
    TXT,
    PDF,
    MOBI,
    AZW3,
    DJVU,
    PDG,
    CAJ
}

data class Book(
    val id: Long = 0,
    val title: String,
    val author: String = "未知作者",
    val coverPath: String? = null,
    val filePath: String,
    val format: BookFormat,
    val description: String? = null,
    val totalPages: Int = 0,
    val currentPosition: Int = 0,
    val lastReadTime: Long = 0,
    val addedTime: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0
)

data class BookMetadata(
    val title: String,
    val author: String,
    val description: String?,
    val coverBytes: ByteArray?,
    val totalPages: Int = 0
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as BookMetadata
        return title == other.title && author == other.author &&
               description == other.description && totalPages == other.totalPages
    }

    override fun hashCode(): Int {
        var result = title.hashCode()
        result = 31 * result + author.hashCode()
        result = 31 * result + (description?.hashCode() ?: 0)
        result = 31 * result + totalPages
        return result
    }
}

data class Chapter(
    val id: String,
    val title: String,
    val index: Int,
    val startPage: Int,
    val endPage: Int
)

data class ReadingProgress(
    val bookId: Long,
    val currentPage: Int,
    val totalPages: Int,
    val lastReadTime: Long
)
