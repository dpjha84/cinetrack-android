package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogQualityTest {
    private val today = "2026-12-16"

    @Test fun lowRatedPopularTitlesAreDropped() {
        assertFalse(CatalogQuality.worthShowing(3.3, 400, "2000-07-03", today)) // a long-running soap
        assertFalse(CatalogQuality.worthShowing(5.9, 1000, "2010-01-01", today))
    }

    @Test fun aHighRatingFromAFewVotesIsNotEnough() {
        assertFalse(CatalogQuality.worthShowing(10.0, 1, "2026-03-01", today))
        assertFalse(CatalogQuality.worthShowing(0.0, 0, "2026-12-01", today)) // released, not rated yet
    }

    @Test fun wellRatedTitlesPass() {
        assertTrue(CatalogQuality.worthShowing(6.0, 20, "2020-01-03", today))
        assertTrue(CatalogQuality.worthShowing(8.2, 900, null, today))
    }

    @Test fun titlesNotOutYetHaveNothingToJudgeAndPass() {
        assertTrue(CatalogQuality.worthShowing(0.0, 0, "2027-05-01", today))
        assertFalse(CatalogQuality.worthShowing(0.0, 0, today, today)) // out today: needs votes
    }

    private fun score(r: Double, v: Int, date: String? = "2020-01-01") = CatalogQuality.score(r, v, date, today)

    @Test fun ratingAndVotesGoTogether() {
        // A 9.0 from 5 votes ranks below a 7.1 from thousands.
        assertTrue(score(7.1, 3000) > score(9.0, 5))
        // Among well-voted titles, the better rating wins.
        assertTrue(score(8.2, 900) > score(7.1, 900))
        // Low-rated titles stay rankable, just lower.
        assertTrue(score(5.4, 300) < score(6.9, 300))
        assertTrue(score(3.3, 400) < score(5.4, 300))
    }

    @Test fun fewVotesStayNearTheBar() {
        assertEquals(CatalogQuality.MIN_RATING, score(0.0, 0), 1e-9)
        assertEquals(CatalogQuality.MIN_RATING, score(0.0, 0, "2027-05-01"), 1e-9)
    }
}
