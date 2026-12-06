package com.medad.reader.domain

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

data class DecodedText(val text: String, val charsetName: String)

/** Decodes plain-text bytes: BOM detection, strict UTF-8, then Windows-1256 (Arabic) fallback. */
object TextDecoder {
    fun decode(bytes: ByteArray): DecodedText {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return DecodedText(String(bytes, 3, bytes.size - 3, Charsets.UTF_8), "UTF-8")
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return DecodedText(String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE), "UTF-16LE")
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return DecodedText(String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE), "UTF-16BE")
        }
        return try {
            val text = Charsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
            DecodedText(text, "UTF-8")
        } catch (e: CharacterCodingException) {
            // Not valid UTF-8: legacy Arabic text files are usually Windows-1256.
            DecodedText(String(bytes, Charset.forName("windows-1256")), "windows-1256")
        }
    }

    fun splitParagraphs(text: String): List<String> =
        text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
}
