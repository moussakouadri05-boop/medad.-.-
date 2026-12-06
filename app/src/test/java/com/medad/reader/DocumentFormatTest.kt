package com.medad.reader

import com.medad.reader.domain.DocumentFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentFormatTest {
    @Test fun detectsPdfByExtension() = assertEquals(DocumentFormat.PDF, DocumentFormat.detect("كتاب.PDF", null))
    @Test fun detectsTxtByExtension() = assertEquals(DocumentFormat.TXT, DocumentFormat.detect("notes.txt", null))
    @Test fun fallsBackToMimeType() {
        assertEquals(DocumentFormat.PDF, DocumentFormat.detect("download", "application/pdf"))
        assertEquals(DocumentFormat.TXT, DocumentFormat.detect("download", "text/plain"))
    }
    @Test fun rejectsUnsupportedFormats() {
        assertEquals(DocumentFormat.UNSUPPORTED, DocumentFormat.detect("a.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
        assertEquals(DocumentFormat.UNSUPPORTED, DocumentFormat.detect("a.epub", null))
    }
    @Test fun keyRoundTrip() {
        DocumentFormat.values().forEach { assertEquals(it, DocumentFormat.fromKey(it.key)) }
        assertEquals(DocumentFormat.UNSUPPORTED, DocumentFormat.fromKey("nonsense"))
    }
}
