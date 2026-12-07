package com.example.util

import com.example.data.model.TitleReview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReviewTextTest {

    @Test fun stripsMarkdownAndHtml() {
        val raw = "**Great** film with _real_ heart.<br/>See [my blog](https://x.y) &amp; more.\n\n## Verdict\n> Worth it ![poster](https://p.png)"
        val c = ReviewText.clean(raw)
        assertEquals("Great film with real heart.\nSee my blog & more.\n\nVerdict\nWorth it", c)
    }

    @Test fun keepsWordsWithUnderscoresAndAsterisksInside() {
        assertEquals("file_name and 5*3*2", ReviewText.clean("file_name and 5*3*2"))
    }

    @Test fun collapsesExtraBlankLines() {
        assertEquals("One.\n\nTwo.", ReviewText.clean("One.\n\n\n\n  Two.  "))
    }

    @Test fun snippetIsOneBlockSoBlankLinesDontEatPreviewLines() {
        assertEquals("First paragraph. Second paragraph.", ReviewText.snippet("First paragraph.\n\nSecond paragraph."))
    }

    @Test fun paragraphsSplitOnBlankLines() {
        // Single line breaks are the author's (e.g. a list), so they stay.
        assertEquals(listOf("+ good\n- slow", "C."), ReviewText.paragraphs("+ good\n- slow\n\nC."))
    }

    @Test fun orderPrefersScoredThenReadableLengthThenNewest() {
        fun r(author: String, rating: Float?, len: Int, date: String) = TitleReview(author, rating, "x".repeat(len), date)
        val ordered = ReviewText.order(listOf(
            r("essay", 8f, 6000, "2025-06-01"),
            r("noScore", null, 500, "2025-07-01"),
            r("old", 7f, 500, "2023-01-01"),
            r("new", 6f, 500, "2025-05-01")
        )).map { it.author }
        assertEquals(listOf("new", "old", "essay", "noScore"), ordered)
    }

    @Test fun displayDate() {
        assertEquals("May 2025", ReviewText.displayDate("2025-05-02T10:00:00Z"))
        assertEquals("", ReviewText.displayDate(""))
        assertEquals("", ReviewText.displayDate("2025-13-01"))
        assertFalse(ReviewText.displayDate("2024-12-31").isEmpty())
    }
}
