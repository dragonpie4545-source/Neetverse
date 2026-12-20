package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Thread-safe wrapper around Android's native [PdfRenderer].
 * Opens only user-picked or permitted content:// PDF URIs via ContentResolver —
 * zero broad storage permissions and zero bundled dummy PDFs.
 */
class PdfBookSession(
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
) {
    private val mutex = Mutex()
    val pageCount: Int get() = renderer.pageCount

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int = 1280): Result<Bitmap> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                runCatching {
                    val safeIndex = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                    renderer.openPage(safeIndex).use { page ->
                        val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = (page.width * scale).toInt().coerceIn(200, 2400)
                        val h = (page.height * scale).toInt().coerceIn(200, 3400)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }

    fun close() {
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}

object PdfBookOpener {
    suspend fun openFromUri(context: Context, uriString: String): Result<PdfBookSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(uriString.isNotBlank()) { "No PDF file is linked to this book yet. Tap 'Link PDF' to select a file." }
                val uri = Uri.parse(uriString)
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: error("Could not open PDF file. Permission may have expired — tap 'Re-link PDF'.")
                val renderer = PdfRenderer(pfd)
                if (renderer.pageCount <= 0) {
                    renderer.close()
                    pfd.close()
                    error("This PDF has no readable pages.")
                }
                PdfBookSession(pfd, renderer)
            }
        }

    suspend fun inspectPageCount(context: Context, uriString: String): Int =
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { it.pageCount }
                } ?: 0
            }.getOrDefault(0)
        }
}
