package com.bookreader.data.parser

import android.content.Context
import com.bookreader.domain.model.BookMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.RandomAccessFile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TxtParser @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun parseMetadata(filePath: String): Result<BookMetadata> {
        return try {
            val file = File(filePath)
            val title = file.nameWithoutExtension
            
            var author = "未知作者"
            var description: String? = null
            var totalLines = 0
            
            RandomAccessFile(file, "r").use { raf ->
                val fileLength = raf.length()
                val bufferSize = 64 * 1024
                
                if (fileLength < bufferSize) {
                    val bytes = ByteArray(fileLength.toInt())
                    raf.read(bytes)
                    val content = String(bytes, Charsets.UTF_8)
                    val lines = content.lines()
                    totalLines = lines.size
                    
                    if (lines.isNotEmpty() && lines[0].startsWith("作者：")) {
                        author = lines[0].removePrefix("作者：").trim()
                        description = lines.drop(1).take(3).joinToString("\n").take(200)
                    }
                } else {
                    raf.seek(0)
                    val startBuffer = ByteArray(bufferSize)
                    raf.read(startBuffer)
                    val startContent = String(startBuffer, Charsets.UTF_8)
                    val firstLines = startContent.lines().take(5)
                    
                    for (line in firstLines) {
                        if (line.startsWith("作者：")) {
                            author = line.removePrefix("作者：").trim()
                            break
                        }
                    }
                    
                    val totalBytes = raf.length()
                    val charsPerLine = 80
                    totalLines = (totalBytes / charsPerLine).toInt()
                }
            }

            Result.success(BookMetadata(
                title = title,
                author = author,
                description = description,
                coverBytes = null,
                totalPages = (totalLines / 30) + 1
            ))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getContent(filePath: String, pageIndex: Int, pageSize: Int = 30): Result<String> {
        return try {
            val file = File(filePath)
            val lines = file.readLines()
            val startLine = pageIndex * pageSize
            val endLine = minOf(startLine + pageSize, lines.size)
            
            if (startLine >= lines.size) {
                return Result.failure(Exception("Page out of range"))
            }
            
            Result.success(lines.subList(startLine, endLine).joinToString("\n"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getTotalPages(filePath: String, pageSize: Int = 30): Int {
        return try {
            val file = File(filePath)
            val lines = file.readLines().size
            (lines / pageSize) + 1
        } catch (e: Exception) {
            1
        }
    }

    fun getChapterList(filePath: String): Result<List<Pair<String, Int>>> {
        return try {
            val file = File(filePath)
            val lines = file.readLines()
            val chapters = mutableListOf<Pair<String, Int>>()
            
            var currentChapter: Pair<String, Int>? = null
            val pageSize = 30
            
            for ((index, line) in lines.withIndex()) {
                val trimmed = line.trim()
                if (trimmed.isNotEmpty() && (trimmed.startsWith("第") && trimmed.contains("章") ||
                    trimmed.startsWith("Chapter") || trimmed.startsWith("CHAPTER"))) {
                    currentChapter?.let { chapters.add(it) }
                    currentChapter = Pair(trimmed, index / pageSize)
                }
            }
            currentChapter?.let { chapters.add(it) }
            
            if (chapters.isEmpty()) {
                chapters.add(Pair("全文", 0))
            }
            
            Result.success(chapters)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
