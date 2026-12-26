package com.example.data

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.MediaEntity
import com.example.data.local.UserPreferencesEntity
import com.example.data.model.TmdbSearchResultItem.Person
import com.example.data.repository.MediaRepository
import com.example.util.OnboardingRegionalPolicy
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Popular people starts with the country's own stars, also when their request fails at first. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CountryStarsTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: MediaRepository
    private var asked = 0
    /** What each request brings, in turn; the last one stays. */
    private var answers: List<List<Person>> = emptyList()

    private fun title(id: String, country: String, language: String) = MediaEntity(
        id = id, title = id, mediaType = "MOVIE", releaseYear = 2025, genres = "Drama", posterUrl = "p", backdropUrl = "b",
        overview = "", directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = 100,
        originCountry = country, originalLanguage = language
    )

    private val hindiFilm = title("tmdb_m_1", "IN", "hi")
    private val usFilm = title("tmdb_m_2", "US", "en")

    private fun people(ids: IntRange, film: MediaEntity) =
        ids.map { Person(id = it.toLong(), name = "p$it", profileUrl = "x", department = "Acting", knownFor = listOf(film), popularity = 1.0 * it) }

    private val indian = people(1..15, hindiFilm)
    private val american = people(101..120, usFilm)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Application>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = MediaRepository(
            db.mediaDao(), db.preferencesDao(), db.searchHistoryDao(), db.customCollectionDao(), db.tvProgressDao(), db.favoritePersonDao(),
            popularPersonDao = db.popularPersonDao()
        )
        repo.loadCountryStars = { _, _, _, _ -> answers[minOf(asked++, answers.lastIndex)] }
        languages("hi|en")
        runBlocking { db.mediaDao().insertAll(listOf(hindiFilm, usFilm)) }
    }

    @After fun tearDown() = db.close()

    private fun languages(codes: String) = runBlocking {
        db.preferencesDao().savePreferences(UserPreferencesEntity(id = 1, regionCode = "IN", languageCode = codes, autoDetect = false))
    }

    private fun home() = runBlocking { db.popularPersonDao().getPagedPopularPeople(null, limit = 50, offset = 0).map { it.personId } }
    private fun retry() = runBlocking { repo.awaitCountryStars("key", "en", "IN", List(5) { 0L }) }

    @Test fun starsThatFailTwiceStillComeFirst() {
        answers = listOf(emptyList(), emptyList(), indian)
        runBlocking { repo.savePeopleFirstPage(emptyList(), american, "IN") }
        assertTrue("only the worldwide list at first", home().all { it > 100 })
        assertEquals(indian, retry())
        assertEquals(3, asked)
        assertEquals(indian.map { it.id }.toSet(), home().take(15).toSet())
        assertTrue(runBlocking { repo.hasCountryStars("IN") })
    }

    @Test fun aListCutShortIsNotKept() {
        answers = listOf(indian.take(3), indian)
        assertEquals(15, retry().size)
        assertEquals(2, asked)
    }

    @Test fun aLanguageWithFewStarsIsNotAskedForEver() {
        answers = listOf(indian.take(3))
        assertEquals(3, retry().size)
        assertEquals("the same three twice is all there is", 2, asked)
    }

    @Test fun neverComingIsGivenUpAndKeepsTheList() {
        answers = listOf(emptyList())
        runBlocking { repo.savePeopleFirstPage(emptyList(), american, "IN") }
        assertTrue(retry().isEmpty())
        assertEquals(5, asked)
        assertEquals(20, home().size)
        assertFalse(runBlocking { repo.hasCountryStars("IN") })
    }

    @Test fun aFailedRefreshKeepsTheStarsFromBefore() = runBlocking {
        repo.savePeopleFirstPage(indian, american, "IN")
        repo.savePeopleFirstPage(emptyList(), american, "IN")
        assertEquals(indian.map { it.id }.toSet(), home().take(15).toSet())
        // But not for another language or country.
        languages("ta")
        repo.savePeopleFirstPage(emptyList(), american, "IN")
        assertTrue(home().all { it > 100 })
    }

    @Test fun someoneInBothListsMovesToTheFront() = runBlocking {
        repo.savePeopleFirstPage(emptyList(), american + indian.take(1), "IN")
        answers = listOf(indian)
        retry()
        assertTrue(1L in home().take(15))
    }

    @Test fun lateStarsDontMoveFacesOnScreen() {
        val late = OnboardingRegionalPolicy.withLateStars(american, indian, onScreen = true)
        assertEquals(american.take(12), late.take(12))
        assertEquals(indian, late.subList(12, 27))
        assertEquals(35, late.size)
        assertEquals(indian, OnboardingRegionalPolicy.withLateStars(american, indian, onScreen = false).take(15))
    }
}
