package com.example.util

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesFreshnessTest {
    private val now = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }.parse("2026-12-07")!!.time

    @Test fun brandNewSeriesCounts() {
        assertTrue(SeriesFreshness.isFresh("2026-10-01", emptyList(), now))
    }

    @Test fun recentSeasonPremiereCounts() {
        val seasons = listOf(
            SeriesFreshness.SeasonStart(1, "2020-04-03"),
            SeriesFreshness.SeasonStart(5, "2026-11-10")
        )
        assertTrue(SeriesFreshness.isFresh("2020-04-03", seasons, now))
    }

    @Test fun longRunningShowWithOnlyWeeklyEpisodesDoesNot() {
        // Season started 71 days ago: outside the 60-day new-season window.
        val seasons = listOf(
            SeriesFreshness.SeasonStart(37, "2025-09-28"),
            SeriesFreshness.SeasonStart(38, "2026-09-27")
        )
        assertFalse(SeriesFreshness.isFresh("1989-12-17", seasons, now))
    }

    @Test fun specialsSeasonZeroIgnoredAndFutureDatesIgnored() {
        val seasons = listOf(
            SeriesFreshness.SeasonStart(0, "2026-12-01"),
            SeriesFreshness.SeasonStart(3, "2027-02-01")
        )
        assertFalse(SeriesFreshness.isFresh("2018-01-01", seasons, now))
    }
}
