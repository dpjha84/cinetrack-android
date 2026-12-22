package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TonightPickerTest {
    private fun movie(id: String, genres: String, runtime: Int = 100, rating: Float = 7f, providers: String = "IN:Hulu", status: String = WatchStatus.NONE.name) =
        MediaEntity(id = id, title = id, mediaType = "MOVIE", releaseYear = 2024, genres = genres, posterUrl = "p", backdropUrl = "",
            overview = "", directorOrCreator = "", cast = "", communityRating = rating, runtimeMinutes = runtime,
            streamingProviders = providers, status = status)

    private fun rank(c: List<MediaEntity>, mood: String = "Make Me Laugh", time: String = TonightOptions.budgets[1], aud: String = "Solo", subs: Set<String> = emptySet()) =
        TonightPicker.rank(c, mood, time, aud, emptySet(), emptySet(), subs, "IN")

    @Test fun followedActorAndDirectorReasonsNameTheirRole() {
        val acted = movie("acted", "Comedy").copy(cast = "Nazriya Nazim, Fahadh Faasil")
        val directed = movie("directed", "Comedy").copy(directorOrCreator = "Dileesh Pothan")
        val r = TonightPicker.rank(listOf(acted, directed), "Make Me Laugh", TonightOptions.budgets[1], "Solo",
            emptySet(), setOf("Nazriya Nazim", "Dileesh Pothan"), emptySet(), "IN")
        assertEquals("With Nazriya Nazim, who you follow", r.first { it.media.id == "acted" }.reason)
        assertEquals("Directed by Dileesh Pothan, who you follow", r.first { it.media.id == "directed" }.reason)
    }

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
        // Availability shows as the app chip, never as the reason.
        assertEquals(setOf("Netflix"), r.first().ownedProviders)
        assertTrue(!r.first().reason.contains("Netflix"))
    }

    @Test fun withAppsSetOnlyTheUsersAppsAreShownOnTheCard() {
        // The Devil Wears Prada case: on Netflix (the user's), Disney Plus and Hulu (not theirs).
        val m = movie("prada", "Comedy", providers = "IN:Netflix,Disney Plus,Hulu,Netflix Standard with Ads")
        assertEquals(listOf("Netflix"), rank(listOf(m), subs = setOf("Netflix", "Amazon Prime Video")).first().providers)
        // With no apps chosen, every app it streams on is shown.
        assertEquals(listOf("Netflix", "Disney Plus", "Hulu"), rank(listOf(m)).first().providers)
    }

    @Test fun aTitleFinishedInTheLibraryIsDroppedFromFetchedCopies() {
        // Fetched copies always arrive without a status, whatever the library says.
        val fetched = listOf(movie("done", "Comedy"), movie("dropped", "Comedy"), movie("rated", "Comedy"), movie("new", "Comedy"))
        val library = listOf(
            movie("done", "Comedy", status = WatchStatus.COMPLETED.name),
            movie("dropped", "Comedy", status = WatchStatus.DROPPED.name),
            movie("rated", "Comedy").copy(userRating = 4f)
        )
        assertEquals(listOf("new"), TonightPicker.candidatesWithLibraryStatus(fetched, library).map { it.id })
    }

    @Test fun aFinishedTitleSavedUnderAnotherIdIsDroppedButItsRemakeIsNot() {
        val library = listOf(movie("csv_1", "Comedy", status = WatchStatus.COMPLETED.name).copy(title = "Don", releaseYear = 2006))
        val fetched = listOf(
            movie("tmdb_m_1", "Comedy").copy(title = "DON", releaseYear = 2006),
            movie("tmdb_m_2", "Comedy").copy(title = "Don", releaseYear = 1978)
        )
        assertEquals(listOf("tmdb_m_2"), TonightPicker.candidatesWithLibraryStatus(fetched, library).map { it.id })
    }

    @Test fun picksOnScreenFollowTheLibrary() {
        val picks = rank(listOf(movie("a", "Comedy"), movie("b", "Comedy"), movie("c", "Comedy", status = WatchStatus.PLAN_TO_WATCH.name)))
        val library = listOf(
            movie("a", "Comedy", status = WatchStatus.COMPLETED.name),
            movie("b", "Comedy", status = WatchStatus.PLAN_TO_WATCH.name)
        )
        val now = TonightPicker.picksWithLibraryStatus(picks, library).associate { it.media.id to it.media.status }
        // Finished leaves, saved shows as saved, and one taken off the watchlist no longer does.
        assertEquals(mapOf("b" to WatchStatus.PLAN_TO_WATCH.name, "c" to WatchStatus.NONE.name), now)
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
        val r = rank(listOf(show("short", 3), show("long", 24)), time = TonightOptions.WEEKEND_BINGE)
        assertEquals(listOf("long"), r.map { it.media.id })
    }

    @Test fun withAppsSetOnlyTitlesOnTheUsersAppsArePicked() {
        val c = listOf(movie("mine", "Comedy", providers = "IN:Netflix"), movie("other", "Comedy", providers = "IN:Hulu"))
        val r = TonightPicker.rank(c, "Make Me Laugh", TonightOptions.budgets[1], "Solo", emptySet(), emptySet(), setOf("Netflix"), "IN")
        assertEquals(listOf("mine"), r.map { it.media.id })
        assertEquals(listOf("Netflix"), r.first().providers)
    }

    @Test fun withNoAppsSetAnyServiceInTheRegionCounts() {
        val c = listOf(movie("a", "Comedy", providers = "IN:Netflix"), movie("b", "Comedy", providers = "IN:Hulu"))
        assertEquals(setOf("a", "b"), rank(c).map { it.media.id }.toSet())
    }

    @Test fun shortlistKeepsOtherServicesSoVerificationCanRefreshThem() {
        // Stored providers can be stale; the unverified shortlist must not drop them yet.
        val c = listOf(movie("other", "Comedy", providers = "IN:Hulu"))
        val r = TonightPicker.rank(c, "Make Me Laugh", TonightOptions.budgets[1], "Solo", emptySet(), emptySet(), setOf("Netflix"), "IN", strict = false)
        assertEquals(listOf("other"), r.map { it.media.id })
    }

    @Test fun moodIsRequiredEvenWhenAnotherTitleIsOnTheUsersApp() {
        // The screenshot case: a family comedy on the user's app must not show for True Crime / Doc.
        val c = listOf(
            movie("manuranjan", "Comedy, Drama, Family", providers = "IN:Sony Liv"),
            movie("crime", "Crime, Thriller", providers = "IN:Hulu")
        )
        val r = TonightPicker.rank(c, "Thriller", TonightOptions.budgets[1], "Date Night", setOf("Comedy", "Drama"), emptySet(), setOf("Sony Liv", "Hulu"), "IN")
        assertEquals(listOf("crime"), r.map { it.media.id })
    }

    @Test fun poorlyRatedTitlesAreNotPicked() {
        val r = rank(listOf(movie("weak", "Comedy", rating = 3.7f), movie("fine", "Comedy", rating = 6.5f)))
        assertEquals(listOf("fine"), r.map { it.media.id })
    }

    @Test fun ratingFloorOnlyAppliesToVerifiedCandidates() {
        // The unverified shortlist may carry placeholder ratings, so it is not filtered on them.
        val r = TonightPicker.rank(listOf(movie("weak", "Comedy", rating = 3.7f)), "Make Me Laugh", TonightOptions.budgets[1], "Solo",
            emptySet(), emptySet(), emptySet(), "IN", strict = false)
        assertEquals(listOf("weak"), r.map { it.media.id })
    }

    @Test fun addOnChannelIsNotTheUsersAppAndIsHiddenWhenDirectExists() {
        val r = TonightPicker.rank(listOf(movie("x", "Comedy", providers = "IN:Sony Liv,Sonyliv Amazon Channel")), "Make Me Laugh",
            TonightOptions.budgets[1], "Solo", emptySet(), emptySet(), setOf("Sony Liv"), "IN")
        assertEquals(listOf("Sony Liv"), r.first().providers)

        val onlyChannel = TonightPicker.rank(listOf(movie("y", "Comedy", providers = "IN:Sonyliv Amazon Channel")), "Make Me Laugh",
            TonightOptions.budgets[1], "Solo", emptySet(), emptySet(), setOf("Sony Liv"), "IN")
        // Only an add-on channel: not on the user's app, so not a pick for tonight.
        assertTrue(onlyChannel.isEmpty())
        val noApps = TonightPicker.rank(listOf(movie("y", "Comedy", providers = "IN:Sonyliv Amazon Channel")), "Make Me Laugh",
            TonightOptions.budgets[1], "Solo", emptySet(), emptySet(), emptySet(), "IN")
        assertEquals(listOf("Sonyliv Amazon Channel"), noApps.first().providers)
    }

    @Test fun reasonFollowsFitPriority() {
        fun reasonFor(m: MediaEntity, liked: Set<String> = emptySet(), favs: Set<String> = emptySet(), aud: String = "Solo") =
            TonightPicker.rank(listOf(m), "Make Me Laugh", TonightOptions.budgets[1], aud, liked, favs, setOf("Hulu"), "IN").first().reason

        val base = movie("m", "Comedy, Romance")
        assertEquals("With Pankaj Tripathi, who you follow",
            reasonFor(base.copy(cast = "Pankaj Tripathi, Someone"), liked = setOf("Comedy"), favs = setOf("Pankaj Tripathi")))
        assertEquals("From your watchlist", reasonFor(movie("w", "Comedy", status = WatchStatus.PLAN_TO_WATCH.name), liked = setOf("Comedy")))
        assertEquals("You like Comedy", reasonFor(base, liked = setOf("Comedy")))
        assertEquals("Highly rated by viewers", reasonFor(movie("h", "Comedy", rating = 8.1f)))
        assertEquals("Good for date night", reasonFor(base, aud = "Date Night"))
        assertEquals("Matches your “Make Me Laugh” mood", reasonFor(base))
    }

    @Test fun reasonNeverMentionsAvailability() {
        val r = TonightPicker.rank(listOf(movie("x", "Comedy", providers = "IN:Netflix")), "Make Me Laugh", TonightOptions.budgets[1], "Solo",
            emptySet(), emptySet(), setOf("Netflix"), "IN").first()
        assertTrue(!r.reason.contains("which you have"))
        assertTrue(!r.reason.contains("Netflix"))
    }

    @Test fun voteCountFloor() {
        assertTrue(TonightPicker.hasEnoughVotes(TonightPicker.MIN_VOTES))
        assertTrue(!TonightPicker.hasEnoughVotes(5))
        assertTrue(!TonightPicker.hasEnoughVotes(null))
    }

    @Test fun moodsMapToGenresWithoutSpillingAcross() {
        fun fits(genres: String, mood: String) =
            TonightPicker.fitsMood(genres.split(",").map { it.trim().lowercase() }.toSet(), mood)
        // Emotional is drama without the dark or loud kinds.
        assertTrue(fits("Drama, Romance", "Emotional"))
        assertTrue(!fits("Drama, Crime", "Emotional"))
        // Make Me Laugh never turns into a horror-comedy or war film.
        assertTrue(fits("Comedy", "Make Me Laugh"))
        assertTrue(!fits("Comedy, Horror", "Make Me Laugh"))
        // Action stays action: sci-fi, fantasy and animated films go to their own moods.
        assertTrue(fits("Action, Thriller", "Action"))
        assertTrue(!fits("Action, Adventure, Science Fiction", "Action")) // Superman
        assertTrue(fits("Action, Adventure, Science Fiction", "Sci-Fi & Fantasy"))
        assertTrue(!fits("Animation, Action, Adventure, Science Fiction", "Action")) // Spider-Verse
        assertTrue(fits("Animation, Family, Comedy, Fantasy", "Feel-Good"))
        // TV genre names from TMDB count too.
        assertTrue(fits("Action & Adventure", "Action"))
        assertTrue(!fits("Action & Adventure, Sci-Fi & Fantasy", "Action"))
        assertTrue(fits("Sci-Fi & Fantasy", "Sci-Fi & Fantasy"))
        assertTrue(fits("Kids", "Feel-Good"))
        assertTrue(fits("Documentary", "Real Stories"))
        assertTrue(fits("Romance, Comedy", "Love Story"))
        assertTrue(fits("Horror", "Scary"))
        assertTrue(!fits("Horror, Thriller", "Thriller"))
        assertTrue(!fits("Comedy", "Thriller"))
    }

    @Test fun surpriseMeAppliesNoMoodFilter() {
        val r = rank(listOf(movie("a", "Horror"), movie("b", "Drama")), mood = TonightOptions.SURPRISE_ME)
        assertEquals(setOf("a", "b"), r.map { it.media.id }.toSet())
        assertTrue(r.none { it.reason.contains("mood") })
    }

    @Test fun everyMoodOptionHasARuleExceptSurprise() {
        TonightOptions.moods.filter { it != TonightOptions.SURPRISE_ME }.forEach { mood ->
            assertTrue("$mood should filter", !TonightPicker.fitsMood(setOf("reality"), mood))
        }
    }

    private fun series(id: String, seasons: Int, eps: Int) =
        movie(id, "Comedy").copy(mediaType = "TV_SHOW", totalSeasons = seasons, totalEpisodes = eps, runtimeMinutes = 40)

    @Test fun anyLengthMovieAllowsLongFilmsButNotUnknownRuntime() {
        val r = rank(listOf(movie("long", "Comedy", runtime = 175), movie("unknown", "Comedy", runtime = 0),
            series("show", 1, 8)), time = TonightOptions.ANY_LENGTH_MOVIE)
        assertEquals(listOf("long"), r.map { it.media.id })
    }

    @Test fun shortSeriesIsOneSeasonOfAtMostTenEpisodes() {
        val r = rank(listOf(series("mini", 1, 6), series("tenEps", 1, 10), series("longSeason", 1, 22),
            series("twoSeasons", 2, 16), movie("film", "Comedy")), time = TonightOptions.SHORT_SERIES)
        assertEquals(setOf("mini", "tenEps"), r.map { it.media.id }.toSet())
    }

    @Test fun weekendBingeIsLongerThanAShortSeries() {
        val r = rank(listOf(series("mini", 1, 6), series("longSeason", 1, 22), series("twoSeasons", 2, 16)),
            time = TonightOptions.WEEKEND_BINGE)
        assertEquals(setOf("longSeason", "twoSeasons"), r.map { it.media.id }.toSet())
    }

    @Test fun everyTimeOptionHasARule() {
        // A title of the wrong kind is rejected by every option, so none falls through to "anything goes".
        TonightOptions.budgets.forEach { t ->
            val movieFits = TonightPicker.fitsTime(movie("m", "Comedy"), true, t, strict = true)
            val seriesFits = TonightPicker.fitsTime(series("s", 1, 6), false, t, strict = true)
            assertTrue("$t should choose movies or series", movieFits != seriesFits || (!movieFits && !seriesFits))
        }
    }

    @Test fun savedTitlesComeBeforeBetterRatedNewOnes() {
        val saved = movie("saved", "Comedy", rating = 6.2f, status = WatchStatus.PLAN_TO_WATCH.name)
        val newer = movie("new", "Comedy", rating = 9f)
        val r = rank(listOf(newer, saved))
        assertEquals(listOf("saved", "new"), r.map { it.media.id })
    }

    @Test fun newTitlesStillFillAfterSavedOnes() {
        val r = rank(listOf(movie("a", "Comedy", rating = 6.5f), movie("b", "Comedy", rating = 8f, status = WatchStatus.PLAN_TO_WATCH.name), movie("c", "Comedy", rating = 9f)))
        assertEquals("b", r.first().media.id)
        assertEquals(3, r.size)
    }

    @Test fun sameTitleUnderTwoIdsIsShownOnce() {
        val a = movie("tmdb_m_1", "Comedy").copy(title = "Same Film", releaseYear = 2023)
        val b = movie("custom_1", "Comedy", status = WatchStatus.PLAN_TO_WATCH.name).copy(title = "same film ", releaseYear = 2023)
        val r = rank(listOf(a, b))
        assertEquals(1, r.size)
        assertEquals("custom_1", r.first().media.id)
    }

    private val hindiThenEnglish = LanguageSelection.join(listOf("hi", "en"))

    @Test fun firstChosenLanguageComesBeforeABetterRatedSecondLanguageTitle() {
        val english = movie("english", "Comedy", rating = 8.6f).copy(originalLanguage = "en")
        val hindi = movie("hindi", "Comedy", rating = 7.2f).copy(originalLanguage = "hi")
        val r = TonightPicker.rank(listOf(english, hindi), "Make Me Laugh", TonightOptions.budgets[1], "Solo",
            emptySet(), emptySet(), emptySet(), "IN", hindiThenEnglish)
        assertEquals(listOf("hindi", "english"), r.map { it.media.id })
    }

    @Test fun languageBoostOnlyWithMoreThanOneLanguage() {
        assertEquals(TonightPicker.FIRST_LANGUAGE_BOOST, TonightPicker.languageBoost(hindiThenEnglish, "hi"))
        assertEquals(0f, TonightPicker.languageBoost(hindiThenEnglish, "en"))
        assertEquals(0f, TonightPicker.languageBoost(LanguageSelection.join(listOf("hi")), "hi"))
        assertEquals(0f, TonightPicker.languageBoost(null, "hi"))
    }

    @Test fun boostNeverLetsATitleSkipTheRules() {
        // Wrong mood and too low a rating: still never picked, whatever its language.
        val wrongMood = movie("wrongMood", "Horror").copy(originalLanguage = "hi")
        val lowRated = movie("lowRated", "Comedy", rating = 5f).copy(originalLanguage = "hi")
        val r = TonightPicker.rank(listOf(wrongMood, lowRated), "Make Me Laugh", TonightOptions.budgets[1], "Solo",
            emptySet(), emptySet(), emptySet(), "IN", hindiThenEnglish)
        assertTrue(r.isEmpty())
    }

    @Test fun poolLanguageIsTheFirstChosen() {
        assertEquals("hi", TonightPicker.poolLanguage(hindiThenEnglish))
        assertEquals(null, TonightPicker.poolLanguage(null))
        assertEquals(null, TonightPicker.poolLanguage(LanguageSelection.ALL))
    }

    @Test fun moodPoolForEveryMoodWithALanguage() {
        assertTrue(TonightPicker.wantsMoodPool("hi", "Make Me Laugh"))
        assertTrue(TonightPicker.wantsMoodPool("hi", "Scary"))
        assertFalse(TonightPicker.wantsMoodPool(null, "Scary"))
        assertFalse(TonightPicker.wantsMoodPool("hi", TonightOptions.SURPRISE_ME))
    }

    @Test fun moodGenreIdsMatchTmdbAndTvHasNoHorror() {
        assertEquals("878|14", TonightPicker.moodGenreIds("Sci-Fi & Fantasy", isMovie = true))
        assertEquals("10765", TonightPicker.moodGenreIds("Sci-Fi & Fantasy", isMovie = false))
        assertEquals("27", TonightPicker.moodGenreIds("Scary", isMovie = true))
        assertEquals(null, TonightPicker.moodGenreIds("Scary", isMovie = false))
        assertEquals(null, TonightPicker.moodGenreIds(TonightOptions.SURPRISE_ME, isMovie = true))
    }

    @Test fun moodQueryAsksOnlyForKindsTheTimeAllows() {
        assertTrue(TonightPicker.allowsMovies(TonightOptions.ANY_LENGTH_MOVIE))
        assertFalse(TonightPicker.allowsSeries(TonightOptions.ANY_LENGTH_MOVIE))
        assertTrue(TonightPicker.allowsSeries(TonightOptions.QUICK_EPISODE))
        assertFalse(TonightPicker.allowsMovies(TonightOptions.QUICK_EPISODE))
    }

    @Test fun titlesFetchedPerAppAreMarkedOnThoseApps() {
        val stree = movie("stree", "Horror", providers = "").copy(originalLanguage = "hi")
        val known = movie("known", "Horror", providers = "IN:Netflix")
        val out = TonightPicker.onApps(listOf("Prime Video" to listOf(stree, known), "JioHotstar" to listOf(stree)), "in")
        assertEquals(listOf("stree", "known"), out.map { it.id })
        assertEquals("IN:Prime Video,JioHotstar", out[0].streamingProviders)
        assertEquals("IN:Netflix", out[1].streamingProviders)
    }

    @Test fun aMarkedFirstLanguageTitleRanksAboveAnEnglishOneOnTheSameApp() {
        val hi = TonightPicker.onApps(listOf("Prime Video" to listOf(movie("stree", "Horror", providers = "").copy(originalLanguage = "hi"))), "IN")
        val en = movie("mummy", "Horror", rating = 7.5f, providers = "IN:Prime Video")
        val picks = TonightPicker.rank(hi + en, "Scary", TonightOptions.ANY_LENGTH_MOVIE, "Solo", emptySet(), emptySet(),
            setOf("prime video"), "IN", hindiThenEnglish, strict = false)
        assertEquals("stree", picks.first().media.id)
    }

    private fun pick(id: String, year: Int, lang: String = "hi", score: Float = 1f, status: String = WatchStatus.NONE.name) =
        TonightPick(movie(id, "Comedy", status = status).copy(releaseYear = year, originalLanguage = lang), score, "")

    @Test fun aRecentTitleTakesTheThirdPickWhenTheTopThreeAreOld() {
        val picks = listOf(pick("ddlj", 1995), pick("dangal", 2016), pick("pk", 2014), pick("old4", 2010), pick("new", 2026))
        assertEquals(listOf("ddlj", "dangal", "new", "pk", "old4"),
            TonightPicker.withRecentPick(picks, hindiThenEnglish, thisYear = 2026).map { it.media.id })
    }

    @Test fun classicsKeepTheLeadAndNothingMovesWhenARecentOneIsAlreadyShown() {
        val picks = listOf(pick("tumbbad", 2018), pick("new", 2025), pick("pk", 2014), pick("new2", 2026))
        assertEquals(picks, TonightPicker.withRecentPick(picks, hindiThenEnglish, thisYear = 2026))
    }

    @Test fun aRecentTitleInALessPreferredLanguageDoesNotReplaceAFirstLanguageOne() {
        val picks = listOf(pick("a", 2001), pick("b", 2002), pick("c", 2003), pick("hollywood", 2026, lang = "en"))
        assertEquals(picks, TonightPicker.withRecentPick(picks, hindiThenEnglish, thisYear = 2026))
    }

    @Test fun aSavedTitleInTheThirdPlaceKeepsIt() {
        val picks = listOf(pick("a", 2001), pick("b", 2002), pick("saved", 2003, status = WatchStatus.PLAN_TO_WATCH.name), pick("new", 2026))
        assertEquals(picks, TonightPicker.withRecentPick(picks, hindiThenEnglish, thisYear = 2026))
    }
}
