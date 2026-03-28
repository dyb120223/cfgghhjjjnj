package com.bookreader.data.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.bookreader.domain.model.BookMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PdfParser @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun parseMetadata(filePath: String): Result<BookMetadata> {
        return try {
            val file = File(filePath)
            val parcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val pdfRenderer = PdfRenderer(parcelFileDescriptor)
            
            val pageCount = pdfRenderer.pageCount
            val title = file.nameWithoutExtension
            
            pdfRenderer.close()
            parcelFileDescriptor.close()
            
            Result.success(BookMetadata(
                title = title,
                author = "未知作者",
                description = null,
                coverBytes = null,
                totalPages = pageCount
            ))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun renderPage(filePath: String, pageIndex: Int, width: Int): Result<Bitmap> {
        return try {
            val file = File(filePath)
            val parcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val pdfRenderer = PdfRenderer(parcelFileDescriptor)
            
            if (pageIndex >= pdfRenderer.pageCount) {
                pdfRenderer.close()
                parcelFileDescriptor.close()
                return Result.failure(Exception("Page not found"))
            }
            
            val page = pdfRenderer.openPage(pageIndex)
            val scale = width.toFloat() / page.width
            val height = (page.height * scale).toInt()
            
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            
            pdfRenderer.close()
            parcelFileDescriptor.close()
            
            Result.success(bitmap)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getTotalPages(filePath: String): Int {
        return try {
            val file = File(filePath)
            val parcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val pdfRenderer = PdfRenderer(parcelFileDescriptor)
            val count = pdfRenderer.pageCount
            pdfRenderer.close()
            parcelFileDescriptor.close()
            count
        } catch (e: Exception) {
            0
        }
    }

    fun getPageSize(filePath: String, pageIndex: Int): Pair<Int, Int>? {
        return try {
            val file = File(filePath)
            val parcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val pdfRenderer = PdfRenderer(parcelFileDescriptor)
            
            if (pageIndex >= pdfRenderer.pageCount) {
                pdfRenderer.close()
                parcelFileDescriptor.close()
                return null
            }
            
            val page = pdfRenderer.openPage(pageIndex)
            val size = Pair(page.width, page.height)
            page.close()
            
            pdfRenderer.close()
            parcelFileDescriptor.close()
            
            size
        } catch (e: Exception) {
            null
        }
    }
}
