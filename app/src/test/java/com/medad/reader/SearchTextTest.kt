package com.medad.reader

import com.medad.reader.domain.SearchText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTextTest {
    @Test fun findsPlainLatinCaseInsensitive() {
        val m = SearchText.findAll("Hello hello HELLO", "hello", 3)
        assertEquals(3, m.size)
        assertEquals(listOf(0, 6, 12), m.map { it.start })
        assertTrue(m.all { it.position == 3 && it.end - it.start == 5 })
    }

    @Test fun ignoresArabicDiacriticsAndMapsOffsetsBack() {
        val text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ"
        val m = SearchText.findAll(text, "الله", 0)
        assertEquals(1, m.size)
        assertEquals("اللَّه", text.substring(m[0].start, m[0].end))
    }

    @Test fun unifiesAlefVariantsAndYeh() {
        assertEquals(1, SearchText.findAll("أحمد", "احمد", 0).size)
        assertEquals(1, SearchText.findAll("إلى مصر", "الي", 0).size)
    }

    @Test fun ignoresTatweel() {
        assertEquals(1, SearchText.findAll("مـــداد", "مداد", 0).size)
    }

    @Test fun convertsArabicPresentationForms() {
        // U+FEE3 U+FEA3 U+FEE3 U+FEA9 is "محمد" in presentation forms.
        assertEquals(1, SearchText.findAll("\uFEE3\uFEA3\uFEE3\uFEA9", "محمد", 0).size)
    }

    @Test fun reversedFallbackOnlyWhenRequested() {
        val visualOrder = "دادم"
        assertEquals(0, SearchText.findAll(visualOrder, "مداد", 0).size)
        assertEquals(1, SearchText.findAll(visualOrder, "مداد", 0, tryReversed = true).size)
    }

    @Test fun blankQueryHasNoMatches() {
        assertTrue(SearchText.findAll("abc", "  ", 0).isEmpty())
    }

    @Test fun findInAllReportsPositionsForNavigation() {
        val m = SearchText.findInAll(listOf("a b", "none", "b b"), "b")
        assertEquals(listOf(0, 2, 2), m.map { it.position })
    }
}
