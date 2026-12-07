package com.medad.reader.domain

import java.text.Normalizer

/** A match. [position] is the page (PDF) or paragraph (TXT) index; [start]/[end] are offsets in the original text. */
data class TextMatch(val position: Int, val start: Int, val end: Int)

class NormalizedText(val text: String, private val originalIndex: IntArray) {
    fun originalStart(normalizedStart: Int): Int = originalIndex[normalizedStart]
    fun originalEnd(normalizedEndExclusive: Int): Int = originalIndex[normalizedEndExclusive - 1] + 1
}

/**
 * Arabic-aware search folding: drops diacritics and tatweel, unifies alef and yeh variants,
 * converts presentation forms (NFKC) and ignores case. Offsets map back to the original text.
 */
object SearchText {
    private const val MAX_MATCHES = 5000

    private fun isIgnorable(c: Char): Boolean =
        c.code in 0x064B..0x065F || c.code == 0x0670 || c.code == 0x0640 || c.code in 0x06D6..0x06ED

    private fun fold(c: Char): Char = when (c) {
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
        'ى' -> 'ي'
        else -> c.lowercaseChar()
    }

    fun normalize(text: String): NormalizedText {
        val out = StringBuilder(text.length)
        val map = IntArray(text.length * 3 + 1)
        var n = 0
        for (i in text.indices) {
            val c = text[i]
            if (isIgnorable(c)) continue
            val expanded = Normalizer.normalize(c.toString(), Normalizer.Form.NFKC)
            for (e in expanded) {
                if (isIgnorable(e)) continue
                if (n >= map.size) break
                out.append(fold(e))
                map[n++] = i
            }
        }
        return NormalizedText(out.toString(), map.copyOf(n))
    }

    fun normalizeQuery(query: String): String = normalize(query.trim()).text

    /** All non-overlapping matches of [query] in [text]. */
    fun findAll(text: String, query: String, position: Int, tryReversed: Boolean = false): List<TextMatch> {
        val q = normalizeQuery(query)
        if (q.isEmpty() || text.isEmpty()) return emptyList()
        val normalized = normalize(text)
        val found = scan(normalized, q, position)
        if (found.isNotEmpty() || !tryReversed) return found
        // Some PDF engines emit Arabic in visual (reversed) order, so retry with the reversed query.
        return scan(normalized, q.reversed(), position)
    }

    private fun scan(normalized: NormalizedText, q: String, position: Int): List<TextMatch> {
        val result = ArrayList<TextMatch>()
        var from = 0
        while (result.size < MAX_MATCHES) {
            val idx = normalized.text.indexOf(q, from)
            if (idx < 0) break
            result.add(TextMatch(position, normalized.originalStart(idx), normalized.originalEnd(idx + q.length)))
            from = idx + q.length
        }
        return result
    }

    /** Matches across a list of texts (paragraphs or pages), capped to keep memory bounded. */
    fun findInAll(texts: List<String>, query: String, tryReversed: Boolean = false): List<TextMatch> {
        val result = ArrayList<TextMatch>()
        for ((i, t) in texts.withIndex()) {
            if (result.size >= MAX_MATCHES) break
            result.addAll(findAll(t, query, i, tryReversed))
        }
        return result
    }
}
