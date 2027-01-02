package com.example.data.catalog

import com.example.data.model.MultiSearchCategory
import com.example.data.model.TmdbSearchResultItem
import com.example.data.remote.tmdb.*
import com.example.util.SearchRanking
import com.example.util.TonightAsk
import com.example.util.TonightFinder
import com.example.util.TonightOptions
import com.example.util.TonightPick
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The lookups phone, TV and web share, against made-up TMDB answers. */
class SharedLookupsTest {
    private val asked = CopyOnWriteArrayList<String>()

    /** Answers by the name of the question; any question a test didn't expect fails like a broken connection. */
    private fun tmdb(vararg answers: Pair<String, (List<Any?>) -> Any>): TmdbApi {
        val known = ConcurrentHashMap(answers.toMap())
        return Proxy.newProxyInstance(
            TmdbApi::class.java.classLoader, arrayOf(TmdbApi::class.java),
            InvocationHandler { _, method, arguments ->
                asked += method.name
                (known[method.name] ?: error("no answer for ${method.name}")).invoke(arguments.orEmpty().toList())
            }
        ) as TmdbApi
    }

    private fun page(vararg items: TmdbMediaDto) = TmdbSearchResponse(results = items.toList())
    private fun film(id: Long, title: String = "Film $id", popularity: Double = 10.0) = TmdbMediaDto(
        id = id, title = title, mediaType = "movie", popularity = popularity, voteAverage = 7.5, voteCount = 2_000,
        releaseDate = "2020-01-01", genreIds = listOf(18), originalLanguage = "en", posterPath = "/p$id.jpg"
    )

    private fun detail(id: Long, app: String?, runtime: Int? = 110, votes: Int = 2_000) = TmdbMovieDetailDto(
        id = id, title = "Film $id", runtime = runtime, voteAverage = 7.5, voteCount = votes,
        genres = listOf(TmdbGenreDto(18, "Drama")), originalLanguage = "en",
        watchProviders = TmdbWatchProvidersResponse(
            results = app?.let { mapOf("US" to TmdbCountryProvidersDto(flatrate = listOf(TmdbProviderDto(providerId = 8, providerName = it)))) }.orEmpty()
        )
    )

    private val netflix = TmdbProviderListResponse(results = listOf(TmdbProviderDto(providerId = 8, providerName = "Netflix", logoPath = "/n.jpg")))

    private fun ask(apps: Set<String> = setOf("Netflix")) = TonightAsk(
        TonightOptions.SURPRISE_ME, TonightOptions.ANY_LENGTH_MOVIE, TonightOptions.audiences[0], false, apps, null, "US"
    )

    @Test
    fun `tonight shows only what really streams, has a length and enough votes`() = runBlocking {
        val api = tmdb(
            "getMovieProviderList" to { _ -> netflix }, "getTvProviderList" to { _ -> netflix },
            "discoverMovies" to { _ -> page(film(1), film(2), film(3), film(4), film(5)) },
            "getMovieDetails" to { a ->
                when (val id = a[0] as Long) {
                    1L, 2L -> detail(id, "Netflix")
                    3L -> detail(id, app = null)
                    4L -> detail(id, "Netflix", runtime = 0)
                    else -> detail(id, "Netflix", votes = 1)
                }
            }
        )
        val steps = CopyOnWriteArrayList<List<TonightPick>>()
        val picks = TonightFinder(StreamingCatalog(api, api), apiKey = { "key" }).find(ask(), 1L, emptySet()) { steps += it }
        assertEquals(setOf("tmdb_m_1", "tmdb_m_2"), picks.map { it.media.id }.toSet())
        assertEquals(listOf("Netflix"), picks.first().providers)
        assertEquals("grows as titles are confirmed", listOf(1, 2), steps.map { it.size })
    }

    @Test
    fun `tonight finds nothing rather than failing when TMDB can't be reached`() = runBlocking {
        val api = tmdb()
        val picks = TonightFinder(StreamingCatalog(api, api), apiKey = { "key" }).find(ask(), 1L, emptySet()) { }
        assertEquals(emptyList<TonightPick>(), picks)
        assertTrue(asked.isNotEmpty())
    }

    @Test
    fun `without a key nothing is asked`() = runBlocking {
        val api = tmdb()
        TonightFinder(StreamingCatalog(api, api), apiKey = { "" }).find(ask(apps = emptySet()), 1L, emptySet()) { }
        assertEquals(emptyList<String>(), asked.toList())
    }

    @Test
    fun `search tells films, series and people apart`() = runBlocking {
        val titles = TitleCatalog(tmdb("searchMulti" to { _ ->
            page(
                film(1, "Dune"),
                TmdbMediaDto(id = 2, name = "Dune: Prophecy", mediaType = "tv", popularity = 9.0, voteCount = 900),
                TmdbMediaDto(id = 3, name = "Denis Villeneuve", mediaType = "person", popularity = 5.0)
            )
        }), isPlayable = { true })
        val found = titles.search("dune", "key", "all", null)
        assertEquals("Dune", (found.first() as TmdbSearchResultItem.Media).entity.title)
        val counts = SearchRanking.counts(found)
        assertEquals(listOf(3, 1, 1, 1), listOf(counts.all, counts.movies, counts.tvShows, counts.people))
        assertEquals(3L, (SearchRanking.inCategory(found, MultiSearchCategory.PEOPLE).single() as TmdbSearchResultItem.Person).id)
    }

    @Test
    fun `a genre shows films and series in turn, and one half when the other fails`() = runBlocking {
        val both = TitleCatalog(tmdb(
            "discoverMovies" to { _ -> page(film(1), film(2)) },
            "discoverTv" to { _ -> page(TmdbMediaDto(id = 7, name = "Series")) }
        ), isPlayable = { true })
        fun ids(found: List<TmdbSearchResultItem>) = found.map { (it as TmdbSearchResultItem.Media).entity.id }
        assertEquals(listOf("tmdb_m_1", "tmdb_tv_7", "tmdb_m_2"), ids(both.ofGenre("Drama", "key", null, "US")))
        val half = TitleCatalog(tmdb("discoverMovies" to { _ -> page(film(1)) }), isPlayable = { true })
        assertEquals(listOf("tmdb_m_1"), ids(half.ofGenre("Drama", "key", null, "US")))
    }

    @Test
    fun `a trailer that no longer plays gives way to the next one`() = runBlocking {
        fun video(key: String) = TmdbVideoDto(key = key, name = key, site = "YouTube", type = "Trailer", official = true, iso6391 = "en")
        val titles = TitleCatalog(
            tmdb("getMovieVideos" to { _ -> TmdbVideosResponse(results = listOf(video("gone"), video("plays"))) }),
            isPlayable = { it != "gone" }
        )
        assertEquals("plays", titles.fetchTitleTrailer("tmdb_m_1", "key", "en", "en")?.key)
    }

    @Test
    fun `several languages are asked one by one and put together in order`() = runBlocking {
        val languages = CopyOnWriteArrayList<String?>()
        val answer = askPerLanguage("hi|mr|hi| ", "popularity.desc") { one ->
            languages += one
            if (one == "hi") page(film(1, popularity = 5.0), film(2, popularity = 1.0)) else page(film(3, popularity = 3.0), film(1, popularity = 5.0))
        }
        assertEquals(listOf("hi", "mr"), languages.sortedBy { it })
        assertEquals(listOf(1L, 3L, 2L), answer.results.map { it.id })
    }

    @Test
    fun `one language failing leaves the others, all failing is a failure`() = runBlocking {
        val some = askPerLanguage("hi|mr", "popularity.desc") { if (it == "mr") error("busy") else page(film(1)) }
        assertEquals(listOf(1L), some.results.map { it.id })
        try {
            askPerLanguage("hi|mr", "popularity.desc") { error("busy") }
            fail("should have failed")
        } catch (e: IllegalStateException) {
            assertEquals("busy", e.message)
        }
    }

    @Test
    fun `one language or none is a single question`() = runBlocking {
        val sent = mutableListOf<String?>()
        for (chosen in listOf(null, "hi", "hi|")) askPerLanguage(chosen, "popularity.desc") { sent += it; page() }
        assertEquals(listOf(null, "hi", "hi"), sent)
    }
}
