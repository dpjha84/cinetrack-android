package com.example.util

import com.example.data.local.HomeFeedEntryEntity
import com.example.data.local.MediaEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeFeedRulesTest {
    private fun media(id: String, type: String = "MOVIE", country: String = "IN") =
        MediaEntity(id = id, title = id, mediaType = type, releaseYear = 2026, genres = "", posterUrl = "p", backdropUrl = "",
            overview = "", directorOrCreator = "", cast = "", communityRating = 0f, runtimeMinutes = 0, originCountry = country)

    private fun entry(id: String, date: String = "2026-12-20", popularity: Double = 1.0, rating: Double = 7.0, votes: Int = 100) =
        HomeFeedEntryEntity("S", id, "IN|hi|true", date, popularity, rating, votes, 0L)

    private fun map(vararg e: HomeFeedEntryEntity) = e.associateBy { it.mediaId }
    private val local: (MediaEntity) -> Boolean = { it.originCountry == "IN" }

    @Test fun aPerfectScoreFromTwoVotesDoesNotLeadInCinemas() {
        val entries = map(entry("two_votes", rating = 10.0, votes = 2, popularity = 99.0), entry("hit", rating = 7.4, votes = 900), entry("weak", rating = 4.0, votes = 900))
        val r = HomeFeedRules.inCinemas(listOf("two_votes", "weak", "hit").map { media(it) }, entries, local)
        assertEquals(listOf("hit", "two_votes", "weak"), r.map { it.id })
    }

    @Test fun inCinemasPutsLocalThenPopularFirstAndAlternatesFilmsAndSeries() {
        val entries = map(entry("local_small", popularity = 5.0), entry("local_big", popularity = 50.0), entry("foreign", popularity = 500.0), entry("show", popularity = 900.0))
        val r = HomeFeedRules.inCinemas(
            listOf(media("foreign", country = "US"), media("local_small"), media("local_big"), media("show", type = "TV_SHOW")), entries, local)
        assertEquals(listOf("local_big", "show", "local_small", "foreign"), r.map { it.id })
    }

    @Test fun aNewSeriesComesBeforeADecadesOldOne() {
        val entries = map(entry("since_1989", popularity = 300.0), entry("new", popularity = 60.0))
        val r = HomeFeedRules.inCinemas(
            listOf(media("since_1989", type = "TV_SHOW").copy(releaseYear = 1989), media("new", type = "TV_SHOW")), entries, local)
        assertEquals(listOf("new", "since_1989"), r.map { it.id })
    }

    @Test fun upcomingStartsWithTheNearestDate() {
        val entries = map(entry("2028", "2028-10-01", popularity = 900.0), entry("tomorrow", "2026-12-23"), entry("tba", ""), entry("january", "2027-01-15"))
        val r = HomeFeedRules.upcoming(listOf("2028", "tba", "january", "tomorrow").map { media(it) }, entries, "2026-12-22", local)
        assertEquals(listOf("tomorrow", "january", "2028", "tba"), r.map { it.id })
    }

    @Test fun titlesAlreadyOutOrNoLongerListedAreNotUpcoming() {
        val entries = map(entry("out", "2026-12-21"), entry("today", "2026-12-22"))
        val r = HomeFeedRules.upcoming(listOf("out", "today", "unlisted").map { media(it) }, entries, "2026-12-22", local)
        assertEquals(listOf("today"), r.map { it.id })
    }
}
