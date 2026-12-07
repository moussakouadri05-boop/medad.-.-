package com.medad.reader.reader

import android.content.Context
import android.net.Uri
import android.util.Log
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/**
 * Extracts the text layer of PDF pages with PdfBox-Android (Apache 2.0), fully offline.
 * Scanned pages without a text layer simply yield empty text.
 */
object PdfTextIndexer {
    private const val TAG = "PdfTextIndexer"

    suspend fun extract(
        context: Context,
        uri: Uri,
        pages: List<Int>,
        onPage: suspend (page: Int, text: String) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
        input.use { stream ->
            val document = PDDocument.load(stream, MemoryUsageSetting.setupMixed(32L * 1024 * 1024))
            try {
                val stripper = PDFTextStripper()
                for (page in pages) {
                    ensureActive()
                    val text = try {
                        stripper.startPage = page + 1
                        stripper.endPage = page + 1
                        stripper.getText(document).replace("\r\n", " ").replace('\n', ' ').trim()
                    } catch (e: Exception) {
                        Log.w(TAG, "Text extraction failed on page $page", e)
                        ""
                    }
                    onPage(page, text)
                }
            } finally {
                document.close()
            }
        }
    }
}
