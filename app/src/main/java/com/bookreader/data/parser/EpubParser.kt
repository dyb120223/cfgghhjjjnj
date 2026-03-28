package com.bookreader.data.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.bookreader.domain.model.Book
import com.bookreader.domain.model.BookFormat
import com.bookreader.domain.model.BookMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EpubParser @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun parseMetadata(filePath: String): Result<BookMetadata> {
        return try {
            val zipFile = ZipFile(filePath)
            val opfContent = findOpfContent(zipFile) ?: return Result.failure(Exception("Invalid EPUB: No OPF found"))
            val opfDoc = Jsoup.parse(opfContent)

            val title = opfDoc.select("dc|title, title").first()?.text() ?: 
                        File(filePath).nameWithoutExtension
            val author = opfDoc.select("dc|creator, creator").first()?.text() ?: "未知作者"
            val description = opfDoc.select("dc|description, description").first()?.text()

            var coverBytes: ByteArray? = null
            val coverMeta = opfDoc.select("meta[name=cover]").first()
            val coverId = coverMeta?.attr("content")
            if (coverId != null) {
                val coverItem = opfDoc.getElementById(coverId)
                val coverHref = coverItem?.attr("href")
                if (coverHref != null) {
                    coverBytes = readZipEntry(zipFile, coverHref)
                }
            }
            if (coverBytes == null) {
                coverBytes = findCoverImage(zipFile, opfDoc)
            }

            val totalPages = countChapters(zipFile, opfDoc)

            zipFile.close()

            Result.success(BookMetadata(
                title = title,
                author = author,
                description = description,
                coverBytes = coverBytes,
                totalPages = totalPages
            ))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun findOpfContent(zipFile: ZipFile): String? {
        val container = zipFile.getEntry("META-INF/container.xml") ?: return null
        val containerDoc = Jsoup.parse(zipFile.getInputStream(container).bufferedReader().readText())
        val rootfilePath = containerDoc.select("rootfile").first()?.attr("full-path") ?: return null
        val rootfile = zipFile.getEntry(rootfilePath) ?: return null
        return zipFile.getInputStream(rootfile).bufferedReader().readText()
    }

    private fun findCoverImage(zipFile: ZipFile, opfDoc: Document): ByteArray? {
        val coverItem = opfDoc.select("item[properties~=cover-image]").first()
        val href = coverItem?.attr("href")
        return if (href != null) readZipEntry(zipFile, href) else null
    }

    private fun countChapters(zipFile: ZipFile, opfDoc: Document): Int {
        val manifestItems = opfDoc.select("manifest item")
        return manifestItems.count { item ->
            val href = item.attr("href")
            val mediaType = item.attr("media-type")
            mediaType.contains("html") || mediaType.contains("xml")
        }.coerceAtLeast(1)
    }

    private fun readZipEntry(zipFile: ZipFile, path: String): ByteArray? {
        val entry = zipFile.getEntry(path) ?: return null
        return zipFile.getInputStream(entry).use { it.readBytes() }
    }

    fun getContent(filePath: String, chapterIndex: Int): Result<String> {
        return try {
            val zipFile = ZipFile(filePath)
            val opfContent = findOpfContent(zipFile) ?: return Result.failure(Exception("Invalid EPUB"))
            val opfDoc = Jsoup.parse(opfContent)
            
            val spineItems = opfDoc.select("spine itemref")
            if (chapterIndex >= spineItems.size) {
                zipFile.close()
                return Result.failure(Exception("Chapter not found"))
            }

            val itemref = spineItems[chapterIndex]
            val idref = itemref.attr("idref")
            val manifestItem = opfDoc.getElementById(idref)
            val href = manifestItem?.attr("href") ?: return Result.failure(Exception("Invalid spine"))

            val contentEntry = zipFile.getEntry(href)
            if (contentEntry != null) {
                val content = zipFile.getInputStream(contentEntry).bufferedReader().readText()
                zipFile.close()
                Result.success(content)
            } else {
                zipFile.close()
                Result.failure(Exception("Content not found"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getChapterList(filePath: String): Result<List<Pair<String, String>>> {
        return try {
            val zipFile = ZipFile(filePath)
            val opfContent = findOpfContent(zipFile) ?: return Result.failure(Exception("Invalid EPUB"))
            val opfDoc = Jsoup.parse(opfContent)
            
            val spineItems = opfDoc.select("spine itemref")
            val chapters = mutableListOf<Pair<String, String>>()

            for ((index, itemref) in spineItems.withIndex()) {
                val idref = itemref.attr("idref")
                val manifestItem = opfDoc.getElementById(idref)
                val href = manifestItem?.attr("href") ?: continue
                
                val navPoints = opfDoc.select("navPoint")
                val title = navPoints.getOrNull(index)?.select("navLabel text")?.first()?.text() 
                           ?: "Chapter ${index + 1}"
                
                chapters.add(Pair(title, href))
            }

            zipFile.close()
            Result.success(chapters)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun saveCover(filePath: String, bookId: Long): String? {
        val result = parseMetadata(filePath)
        val coverBytes = result.getOrNull()?.coverBytes ?: return null
        
        return try {
            val coverDir = File(context.filesDir, "covers")
            if (!coverDir.exists()) coverDir.mkdirs()
            val coverFile = File(coverDir, "cover_$bookId.jpg")
            FileOutputStream(coverFile).use { it.write(coverBytes) }
            coverFile.absolutePath
        } catch (e: Exception) {
            null
        }
    }
}
