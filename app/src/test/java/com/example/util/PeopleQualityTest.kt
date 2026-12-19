package com.example.util

import com.example.data.remote.tmdb.TmdbKnownForDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeopleQualityTest {
    private val year = 2026
    private fun title(date: String?, votes: Int?, tv: Boolean = false) =
        if (tv) TmdbKnownForDto(id = 1, name = "x", firstAirDate = date, voteCount = votes)
        else TmdbKnownForDto(id = 1, title = "x", releaseDate = date, voteCount = votes)

    @Test fun anActorKnownOnlyFor1930sFilmsIsLeftOut() {
        assertFalse(PeopleQuality.isCurrent(listOf(title("1946-12-20", 5000), title("1938-09-01", 900)), year))
    }

    @Test fun oneWellKnownRecentTitleIsEnough() {
        assertTrue(PeopleQuality.isCurrent(listOf(title("1989-07-13", 2000), title("2019-04-24", 25000)), year))
        assertTrue(PeopleQuality.isCurrent(listOf(title("2022-02-20", 800, tv = true)), year))
    }

    @Test fun aRecentTitleFewPeopleRatedDoesNotCount() {
        assertFalse(PeopleQuality.isCurrent(listOf(title("2026-01-10", 12)), year))
        assertFalse(PeopleQuality.isCurrent(listOf(title("2026-01-10", null)), year))
    }

    @Test fun noKnownTitlesIsNotCurrent() {
        assertFalse(PeopleQuality.isCurrent(null, year))
        assertFalse(PeopleQuality.isCurrent(listOf(title(null, 5000)), year))
    }

    @Test fun keepsCurrentPeopleInTmdbOrderAndNeverEmptiesTheRow() {
        val people = listOf("old" to listOf(title("1936-01-01", 900)), "rdj" to listOf(title("2019-04-24", 25000)), "pugh" to listOf(title("2021-07-07", 9000)))
        assertEquals(listOf("rdj", "pugh"), PeopleQuality.keepCurrent(people, { it.second }, year).map { it.first })
        val allOld = listOf("a" to listOf(title("1936-01-01", 900)))
        assertEquals(listOf("a"), PeopleQuality.keepCurrent(allOld, { it.second }, year).map { it.first })
    }
}
