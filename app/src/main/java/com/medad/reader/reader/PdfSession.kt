package com.medad.reader.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.math.roundToInt

/**
 * Wraps [PdfRenderer]. Pages are rendered lazily, one at a time (PdfRenderer allows only one open
 * page), into a size-limited bitmap cache so large documents never sit fully in memory.
 */
class PdfSession private constructor(
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    private val ratios: FloatArray,
) {
    private val mutex = Mutex()
    private val cache = object : LruCache<String, Bitmap>(cacheBytes()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    @Volatile
    private var closed = false

    val pageCount: Int get() = ratios.size

    /** Height / width of the page. */
    fun ratio(index: Int): Float = ratios.getOrElse(index) { DEFAULT_RATIO }

    fun cached(index: Int, widthPx: Int): Bitmap? = cache.get(key(index, widthPx))

    /** Renders a page at the given width; returns null if the session is closed or memory is short. */
    suspend fun render(index: Int, widthPx: Int): Bitmap? {
        cached(index, widthPx)?.let { return it }
        return mutex.withLock {
            if (closed) return@withLock null
            cached(index, widthPx)?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                try {
                    val page = renderer.openPage(index)
                    try {
                        val ratio = page.height.toFloat() / page.width.toFloat()
                        var w = widthPx.coerceAtLeast(1)
                        var h = (w * ratio).roundToInt().coerceAtLeast(1)
                        if (h > MAX_HEIGHT_PX) {
                            w = (w * MAX_HEIGHT_PX / h.toFloat()).roundToInt().coerceAtLeast(1)
                            h = MAX_HEIGHT_PX
                        }
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        cache.put(key(index, widthPx), bitmap)
                        bitmap
                    } finally {
                        page.close()
                    }
                } catch (e: OutOfMemoryError) {
                    cache.evictAll()
                    null
                }
            }
        }
    }

    fun close() {
        if (closed) return
        closed = true
        // Wait for any in-flight render before releasing the native renderer.
        closeScope.launch {
            mutex.withLock {
                cache.evictAll()
                renderer.close()
                descriptor.close()
            }
        }
    }

    private fun key(index: Int, widthPx: Int) = "$index@$widthPx"

    companion object {
        private const val DEFAULT_RATIO = 1.414f
        private const val MAX_HEIGHT_PX = 6000
        private val closeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private fun cacheBytes(): Int =
            (Runtime.getRuntime().maxMemory() / 6).coerceAtMost(96L * 1024 * 1024).toInt()

        /**
         * Opens a PDF from a content URI.
         * @throws SecurityException for password-protected files or lost permission
         * @throws FileNotFoundException if the file can no longer be opened
         * @throws IOException for corrupt files
         */
        suspend fun open(context: Context, uri: Uri): PdfSession = withContext(Dispatchers.IO) {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw FileNotFoundException(uri.toString())
            var renderer: PdfRenderer? = null
            try {
                val r = PdfRenderer(pfd)
                renderer = r
                if (r.pageCount <= 0) throw IOException("PDF has no pages")
                val ratios = FloatArray(r.pageCount)
                for (i in ratios.indices) {
                    ensureActive()
                    val page = r.openPage(i)
                    try {
                        ratios[i] = page.height.toFloat() / page.width.toFloat()
                    } finally {
                        page.close()
                    }
                }
                PdfSession(pfd, r, ratios)
            } catch (t: Throwable) {
                renderer?.close()
                pfd.close()
                throw t
            }
        }
    }
}
