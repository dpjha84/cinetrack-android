package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TonightPickerTest {
    private fun movie(id: String, genres: String, runtime: Int = 100, rating: Float = 7f, providers: String = "IN:Hulu", status: String = WatchStatus.NONE.name) =
        MediaEntity(id = id, title = id, mediaType = "MOVIE", releaseYear = 2024, genres = genres, posterUrl = "p", backdropUrl = "",
            overview = "", directorOrCreator = "", cast = "", communityRating = rating, runtimeMinutes = runtime,
            streamingProviders = providers, status = status)

    private fun rank(c: List<MediaEntity>, mood: String = "Cozy Comedy", time: String = TonightOptions.budgets[1], aud: String = "Solo", subs: Set<String> = emptySet()) =
        TonightPicker.rank(c, mood, time, aud, emptySet(), emptySet(), subs, "IN")

    @Test fun moodGenreWins() {
        val r = rank(listOf(movie("a", "Horror"), movie("b", "Comedy")))
        assertEquals("b", r.first().media.id)
    }

    @Test fun longMoviesAreExcludedForUnderTwoHours() {
        val r = rank(listOf(movie("long", "Comedy", runtime = 160), movie("ok", "Comedy", runtime = 95)))
        assertEquals(listOf("ok"), r.map { it.media.id })
    }

    @Test fun familyNightSkipsDarkTitles() {
        val r = rank(listOf(movie("dark", "Thriller, Comedy"), movie("kid", "Family, Comedy")), aud = "Family")
        assertEquals(listOf("kid"), r.map { it.media.id })
    }

    @Test fun ownedAppBoostsAndExplains() {
        val r = rank(listOf(movie("x", "Comedy", providers = "IN:Netflix"), movie("y", "Comedy", providers = "IN:Hulu")), subs = setOf("Netflix"))
        assertEquals("x", r.first().media.id)
        // Availability shows as a tick on the "Watch on" line, never as the reason.
        assertEquals(setOf("Netflix"), r.first().ownedProviders)
        assertTrue(!r.first().reason.contains("Netflix"))
    }

    @Test fun completedTitlesNeverReturn() {
        val r = rank(listOf(movie("done", "Comedy", status = WatchStatus.COMPLETED.name)))
        assertTrue(r.isEmpty())
    }

    @Test fun sameInputsSameOrder() {
        val c = listOf(movie("a", "Comedy"), movie("b", "Comedy"), movie("c", "Comedy"))
        assertEquals(rank(c).map { it.media.id }, rank(c.reversed()).map { it.media.id })
    }

    @Test fun unknownRuntimeIsNeverShownForUnderTwoHours() {
        val r = rank(listOf(movie("unknown", "Comedy", runtime = 0), movie("known", "Comedy", runtime = 100)))
        assertEquals(listOf("known"), r.map { it.media.id })
    }

    @Test fun titlesNotStreamingInTheRegionAreDropped() {
        val r = rank(listOf(movie("away", "Comedy", providers = "US:Netflix"), movie("none", "Comedy", providers = ""), movie("here", "Comedy")))
        assertEquals(listOf("here"), r.map { it.media.id })
    }

    @Test fun bingeNeedsEnoughKnownEpisodes() {
        fun show(id: String, eps: Int) = movie(id, "Comedy").copy(mediaType = "TV_SHOW", totalEpisodes = eps)
        val r = rank(listOf(show("short", 3), show("long", 24)), time = TonightOptions.budgets[2])
        assertEquals(listOf("long"), r.map { it.media.id })
    }

    @Test fun myAppsOnlyKeepsJustTitlesOnTheUsersApps() {
        val c = listOf(movie("mine", "Comedy", providers = "IN:Netflix"), movie("other", "Comedy", providers = "IN:Hulu"))
        val r = TonightPicker.rank(c, "Cozy Comedy", TonightOptions.budgets[1], "Solo", emptySet(), emptySet(), setOf("Netflix"), "IN", myAppsOnly = true)
        assertEquals(listOf("mine"), r.map { it.media.id })
        assertEquals(listOf("Netflix"), r.first().providers)
    }

    @Test fun moodIsRequiredEvenWhenAnotherTitleIsOnTheUsersApp() {
        // The screenshot case: a family comedy on the user's app must not show for True Crime / Doc.
        val c = listOf(
            movie("manuranjan", "Comedy, Drama, Family", providers = "IN:Sony Liv"),
            movie("crime", "Crime, Thriller", providers = "IN:Hulu")
        )
        val r = TonightPicker.rank(c, "True Crime / Doc", TonightOptions.budgets[1], "Date Night", setOf("Comedy", "Drama"), emptySet(), setOf("Sony Liv"), "IN")
        assertEquals(listOf("crime"), r.map { it.media.id })
    }

    @Test fun poorlyRatedTitlesAreNotPicked() {
        val r = rank(listOf(movie("weak", "Comedy", rating = 3.7f), movie("fine", "Comedy", rating = 6.5f)))
        assertEquals(listOf("fine"), r.map { it.media.id })
    }

    @Test fun ratingFloorOnlyAppliesToVerifiedCandidates() {
        // The unverified shortlist may carry placeholder ratings, so it is not filtered on them.
        val r = TonightPicker.rank(listOf(movie("weak", "Comedy", rating = 3.7f)), "Cozy Comedy", TonightOptions.budgets[1], "Solo",
            emptySet(), emptySet(), emptySet(), "IN", strict = false)
        assertEquals(listOf("weak"), r.map { it.media.id })
    }

    @Test fun addOnChannelIsNotTheUsersAppAndIsHiddenWhenDirectExists() {
        val r = TonightPicker.rank(listOf(movie("x", "Comedy", providers = "IN:Sony Liv,Sonyliv Amazon Channel")), "Cozy Comedy",
            TonightOptions.budgets[1], "Solo", emptySet(), emptySet(), setOf("Sony Liv"), "IN")
        assertEquals(listOf("Sony Liv"), r.first().providers)

        val onlyChannel = TonightPicker.rank(listOf(movie("y", "Comedy", providers = "IN:Sonyliv Amazon Channel")), "Cozy Comedy",
            TonightOptions.budgets[1], "Solo", emptySet(), emptySet(), setOf("Sony Liv"), "IN")
        assertTrue(onlyChannel.first().reason.contains("which you have").not())
        assertEquals(listOf("Sonyliv Amazon Channel"), onlyChannel.first().providers)
    }

    @Test fun reasonFollowsFitPriority() {
        fun reasonFor(m: MediaEntity, liked: Set<String> = emptySet(), favs: Set<String> = emptySet(), aud: String = "Solo") =
            TonightPicker.rank(listOf(m), "Cozy Comedy", TonightOptions.budgets[1], aud, liked, favs, setOf("Hulu"), "IN").first().reason

        val base = movie("m", "Comedy, Romance")
        assertEquals("With Pankaj Tripathi, who you follow",
            reasonFor(base.copy(cast = "Pankaj Tripathi, Someone"), liked = setOf("Comedy"), favs = setOf("Pankaj Tripathi")))
        assertEquals("From your watchlist", reasonFor(movie("w", "Comedy", status = WatchStatus.PLAN_TO_WATCH.name), liked = setOf("Comedy")))
        assertEquals("You like Comedy", reasonFor(base, liked = setOf("Comedy")))
        assertEquals("Highly rated by viewers", reasonFor(movie("h", "Comedy", rating = 8.1f)))
        assertEquals("Good for date night", reasonFor(base, aud = "Date Night"))
        assertEquals("Fits a cozy comedy mood", reasonFor(base))
    }

    @Test fun reasonNeverMentionsAvailability() {
        val r = TonightPicker.rank(listOf(movie("x", "Comedy", providers = "IN:Netflix")), "Cozy Comedy", TonightOptions.budgets[1], "Solo",
            emptySet(), emptySet(), setOf("Netflix"), "IN").first()
        assertTrue(!r.reason.contains("which you have"))
        assertTrue(!r.reason.contains("Netflix"))
    }

    @Test fun voteCountFloor() {
        assertTrue(TonightPicker.hasEnoughVotes(TonightPicker.MIN_VOTES))
        assertTrue(!TonightPicker.hasEnoughVotes(5))
        assertTrue(!TonightPicker.hasEnoughVotes(null))
    }
}
