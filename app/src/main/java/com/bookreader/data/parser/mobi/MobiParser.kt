package com.bookreader.data.parser.mobi

import android.content.Context
import com.bookreader.domain.model.BookMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MobiParser @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val PDB_HEADER_SIZE = 78
        private const val MOBI_HEADER_SIZE = 132
        private const val EXTH_RECORD = 0x45585448
        private const val PDB_NAME_OFFSET = 60
        private const val PDB_NAME_LENGTH = 32
        private const val NUM_RECORDS_OFFSET = 68
    }

    fun parseMetadata(filePath: String): Result<BookMetadata> {
        return try {
            val file = File(filePath)
            RandomAccessFile(file, "r").use { raf ->
                val headerBytes = ByteArray(PDB_HEADER_SIZE)
                raf.readFully(headerBytes)
                
                val headerBuffer = ByteBuffer.wrap(headerBytes).order(ByteOrder.BIG_ENDIAN)
                
                headerBuffer.position(PDB_NAME_OFFSET)
                val docName = readPdbString(headerBuffer, PDB_NAME_LENGTH)
                
                val isMobi = docName == "BOOKMOBI" || docName == "TEXtREAd"
                
                if (!isMobi) {
                    return Result.failure(Exception("Not a valid MOBI/AZW3 file"))
                }
                
                headerBuffer.position(NUM_RECORDS_OFFSET)
                val numRecords = headerBuffer.short.toInt() and 0xFFFF
                
                raf.seek(0)
                val fileData = readAllBytes(raf)
                
                val mobiHeaderStart = findMobiHeaderStart(fileData)
                
                var title = file.nameWithoutExtension
                var author = "未知作者"
                var description: String? = null
                var totalPages = numRecords.coerceAtLeast(1)
                
                if (mobiHeaderStart > 0) {
                    val mobiInfo = parseMobiHeader(fileData, mobiHeaderStart)
                    title = mobiInfo.title ?: title
                    author = mobiInfo.author ?: author
                    description = mobiInfo.description
                    totalPages = mobiInfo.totalPages ?: numRecords
                }
                
                Result.success(BookMetadata(
                    title = title,
                    author = author,
                    description = description,
                    coverBytes = null,
                    totalPages = totalPages
                ))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private data class MobiInfo(
        val title: String?,
        val author: String?,
        val description: String?,
        val totalPages: Int?
    )

    private fun readAllBytes(raf: RandomAccessFile): ByteArray {
        val baos = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var bytesRead: Int
        while (raf.read(buffer).also { bytesRead = it } != -1) {
            baos.write(buffer, 0, bytesRead)
        }
        return baos.toByteArray()
    }

    private fun findMobiHeaderStart(data: ByteArray): Int {
        if (data.size < PDB_HEADER_SIZE + 4) return -1
        
        val buffer = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
        buffer.position(PDB_NAME_OFFSET)
        val docName = readPdbString(buffer, PDB_NAME_LENGTH)
        
        if (docName != "BOOKMOBI" && docName != "TEXtREAd") return -1
        
        buffer.position(PDB_NAME_OFFSET + PDB_NAME_LENGTH + 2)
        if (buffer.remaining() < 4) return -1
        
        val firstRecordOffset = buffer.short.toInt() and 0xFFFF
        
        return PDB_HEADER_SIZE + firstRecordOffset
    }

    private fun parseMobiHeader(data: ByteArray, mobiOffset: Int): MobiInfo {
        try {
            if (data.size < mobiOffset + MOBI_HEADER_SIZE) {
                return MobiInfo(null, null, null, null)
            }
            
            val mobiBuffer = ByteBuffer.wrap(data, mobiOffset, MOBI_HEADER_SIZE).order(ByteOrder.BIG_ENDIAN)
            
            val magic = mobiBuffer.int
            if (magic != 0x4D4F4249) {
                return MobiInfo(null, null, null, null)
            }
            
            mobiBuffer.position(48)
            val fullNameOffset = mobiBuffer.int
            val fullNameLength = mobiBuffer.short.toInt() and 0xFFFF
            
            var title: String? = null
            if (fullNameOffset > 0 && fullNameLength > 0) {
                val titleOffset = mobiOffset + fullNameOffset
                if (titleOffset + fullNameLength <= data.size) {
                    title = String(data, titleOffset, fullNameLength, Charsets.UTF_8).trim()
                    if (title.isEmpty()) title = null
                }
            }
            
            mobiBuffer.position(118)
            val uniqueId = mobiBuffer.int
            
            mobiBuffer.position(124)
            val fileVersion = mobiBuffer.int
            
            mobiBuffer.position(132)
            var totalPages: Int? = null
            if (mobiBuffer.hasRemaining()) {
                val clrf = mobiBuffer.short.toInt() and 0xFFFF
                if (clrf > 0) totalPages = clrf
            }
            
            var author: String? = null
            var description: String? = null
            
            val exthResult = findExthRecords(data, mobiOffset, MOBI_HEADER_SIZE)
            author = exthResult.first
            description = exthResult.second
            
            return MobiInfo(title, author, description, totalPages)
        } catch (e: Exception) {
            return MobiInfo(null, null, null, null)
        }
    }

    private fun findExthRecords(data: ByteArray, mobiOffset: Int, mobiHeaderSize: Int): Pair<String?, String?> {
        try {
            if (data.size < mobiOffset + mobiHeaderSize + 4) return Pair(null, null)
            
            val exthOffsetBuffer = ByteBuffer.wrap(data, mobiOffset + mobiHeaderSize - 4, 4).order(ByteOrder.BIG_ENDIAN)
            val exthOffset = exthOffsetBuffer.int
            
            if (exthOffset == 0) return Pair(null, null)
            
            val exthStart = mobiOffset + mobiHeaderSize + exthOffset
            if (exthStart + 12 > data.size) return Pair(null, null)
            
            val exthBuffer = ByteBuffer.wrap(data, exthStart, data.size - exthStart).order(ByteOrder.BIG_ENDIAN)
            
            val exthMagic = exthBuffer.int
            if (exthMagic != EXTH_RECORD) return Pair(null, null)
            
            val exthLength = exthBuffer.int
            val exthCount = exthBuffer.int
            
            var author: String? = null
            var description: String? = null
            
            for (i in 0 until exthCount) {
                if (exthBuffer.remaining() < 8) break
                
                val recType = exthBuffer.int
                val recLen = exthBuffer.int
                
                if (recLen < 4 || exthBuffer.remaining() < recLen - 4) break
                
                val recData = ByteArray(recLen - 4)
                exthBuffer.get(recData)
                
                when (recType) {
                    100 -> author = String(recData, Charsets.UTF_8).trim()
                    101 -> description = String(recData, Charsets.UTF_8).trim()
                    503 -> if (description == null) description = String(recData, Charsets.UTF_8).trim()
                }
            }
            
            return Pair(author, description)
        } catch (e: Exception) {
            return Pair(null, null)
        }
    }

    private fun readPdbString(buffer: ByteBuffer, maxLen: Int): String {
        val bytes = ByteArray(maxLen)
        buffer.get(bytes)
        val end = bytes.indexOf(0.toByte()).takeIf { it >= 0 } ?: maxLen
        return String(bytes, 0, end, Charsets.US_ASCII).trim()
    }

    fun getContent(filePath: String, pageIndex: Int, pageSize: Int = 30): Result<String> {
        return try {
            val file = File(filePath)
            val textContent = extractTextContent(file)
            val lines = textContent.lines()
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

    private fun extractTextContent(file: File): String {
        RandomAccessFile(file, "r").use { raf ->
            val fileData = readAllBytes(raf)
            val mobiOffset = findMobiHeaderStart(fileData)
            
            if (mobiOffset < 0) {
                return String(fileData, Charsets.UTF_8)
            }
            
            val textStart = mobiOffset + MOBI_HEADER_SIZE
            if (textStart >= fileData.size) {
                return String(fileData, Charsets.UTF_8)
            }
            
            val textEnd = findTextEnd(fileData, textStart)
            val textData = fileData.copyOfRange(textStart, textEnd.coerceAtMost(textStart + 500000))
            
            return decompressIfNeeded(textData)
        }
    }

    private fun findTextEnd(data: ByteArray, start: Int): Int {
        var end = data.size
        if (end > start + 100) {
            for (i in start + 50 until minOf(start + 1000, data.size - 4)) {
                if (data[i].toInt() == 0 && data[i + 1].toInt() == 0 && 
                    data[i + 2].toInt() == 0 && data[i + 3].toInt() == 0) {
                    end = i
                    break
                }
            }
        }
        return end
    }

    private fun decompressIfNeeded(data: ByteArray): String {
        if (data.size < 2) return String(data, Charsets.UTF_8)
        
        if (data[0].toInt() == 0x78 && (data[1].toInt() == 0x9C || data[1].toInt() == 0xDA || data[1].toInt() == 0x01)) {
            return try {
                val inflater = java.util.zip.Inflater()
                inflater.setInput(data)
                val output = ByteArray(data.size * 10)
                val count = inflater.inflate(output)
                inflater.end()
                String(output, 0, count, Charsets.UTF_8)
            } catch (e: Exception) {
                String(data, Charsets.UTF_8)
            }
        }
        
        return String(data, Charsets.UTF_8)
    }

    fun getTotalPages(filePath: String, pageSize: Int = 30): Int {
        return try {
            val file = File(filePath)
            val textContent = extractTextContent(file)
            val lines = textContent.lines().size
            (lines / pageSize) + 1
        } catch (e: Exception) {
            1
        }
    }

    fun getChapterList(filePath: String): Result<List<Pair<String, Int>>> {
        return try {
            val file = File(filePath)
            val textContent = extractTextContent(file)
            val lines = textContent.lines()
            val chapters = mutableListOf<Pair<String, Int>>()
            val pageSize = 30
            
            var currentChapter: Pair<String, Int>? = null
            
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
