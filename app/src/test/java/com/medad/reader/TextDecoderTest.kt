package com.medad.reader

import com.medad.reader.domain.TextDecoder
import org.junit.Assert.assertEquals
import org.junit.Test

class TextDecoderTest {
    private val arabic = "بسم الله الرحمن الرحيم Hello 123"

    @Test fun decodesUtf8Arabic() {
        val r = TextDecoder.decode(arabic.toByteArray(Charsets.UTF_8))
        assertEquals(arabic, r.text)
        assertEquals("UTF-8", r.charsetName)
    }

    @Test fun stripsUtf8Bom() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + arabic.toByteArray(Charsets.UTF_8)
        assertEquals(arabic, TextDecoder.decode(bytes).text)
    }

    @Test fun decodesUtf16WithBom() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + arabic.toByteArray(Charsets.UTF_16LE)
        val r = TextDecoder.decode(bytes)
        assertEquals(arabic, r.text)
        assertEquals("UTF-16LE", r.charsetName)
    }

    @Test fun fallsBackToWindows1256() {
        val text = "مرحبا بالعالم"
        val r = TextDecoder.decode(text.toByteArray(charset("windows-1256")))
        assertEquals(text, r.text)
        assertEquals("windows-1256", r.charsetName)
    }

    @Test fun splitsParagraphsOnAllLineEndings() {
        assertEquals(listOf("a", "b", "c", ""), TextDecoder.splitParagraphs("a\r\nb\rc\n"))
    }
}
