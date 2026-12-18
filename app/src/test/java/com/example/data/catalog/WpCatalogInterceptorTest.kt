package com.example.data.catalog

import com.example.data.remote.tmdb.TmdbMovieDetailDto
import com.example.data.remote.tmdb.TmdbSearchResponse
import com.example.data.remote.tmdb.TmdbTvDetailDto
import com.squareup.moshi.Moshi
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34]) // 34 runs on Java 17 as well as 21
class WpCatalogInterceptorTest {

    private val catalogJson = """
    {"v":1,"generated_at":"2026-12-18","genres":{"28":"Action","18":"Drama"},
     "providers":[{"k":"netflix","n":"Netflix","a":[]},{"k":"jiohotstar","n":"JioHotstar","a":["Disney+ Hotstar"]}],
     "titles":[
      {"id":101,"k":"m","l":"ta","t":"Old Tamil Film","d":"2019","g":[18],"q":"Q1"},
      {"id":102,"k":"m","l":"ta","t":"New Tamil Film","nt":"புதிய படம்","d":"2026-11-06","r":149,"g":[28,18],"dr":["A Director"],"c":["Star One","Star Two"],"im":"tt1","q":"Q2",
       "w":[{"p":"netflix","r":"IN","m":"","u":"https://www.netflix.com/in/title/1","f":""}],"dub":["hi","te"],"seen":"2026-12-18"},
      {"id":201,"k":"t","l":"ta","t":"Tamil Series","d":"2025-03-01","s":2,"g":[18],"q":"Q3"}
     ]}
    """.trimIndent()

    private val tmdbCalls = mutableListOf<String>()
    private var tmdbBody: String = """{"page":1,"results":[],"total_pages":1,"total_results":0}"""
    private var config = WpCatalogConfig(languages = setOf("ta"))
    private lateinit var data: WpCatalog.Data
    private val moshi = Moshi.Builder().build()

    /** Stands in for TMDB: records the call and returns [tmdbBody]. */
    private val fakeTmdb = Interceptor { chain ->
        tmdbCalls += chain.request().url.encodedPath + "?" + chain.request().url.query
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
            .body(tmdbBody.toResponseBody("application/json".toMediaType())).build()
    }

    private fun client() = OkHttpClient.Builder()
        .addInterceptor(WpCatalogInterceptor(config = { config }, catalog = { data }))
        .addInterceptor(fakeTmdb).build()

    private fun get(path: String): Response = client().newCall(Request.Builder().url("https://api.themoviedb.org/3/$path").build()).execute()
    private fun list(path: String): TmdbSearchResponse = moshi.adapter(TmdbSearchResponse::class.java).fromJson(get(path).body!!.string())!!

    @Before fun setUp() {
        data = WpCatalog.parse(catalogJson)
        WpCatalogStats.reset()
    }

    @Test fun `switched off - everything goes to TMDB unchanged`() {
        config = WpCatalogConfig.OFF
        list("discover/movie?with_original_language=ta")
        assertEquals(1, tmdbCalls.size)
    }

    @Test fun `Tamil discover is answered by the catalog without calling TMDB, newest first`() {
        val r = list("discover/movie?with_original_language=ta&sort_by=popularity.desc")
        assertEquals(0, tmdbCalls.size)
        assertEquals(listOf(102L, 101L), r.results.map { it.id })
        assertEquals("/wpcatalog/m102", r.results[0].posterPath)
        assertTrue(r.results[0].overview!!.contains("Directed by A Director"))
        assertEquals(2, WpCatalogStats.stats.value.total.wpItems)
    }

    @Test fun `discover date and genre filters apply`() {
        val r = list("discover/movie?with_original_language=ta&primary_release_date.gte=2025-12-18&with_genres=28")
        assertEquals(listOf(102L), r.results.map { it.id })
    }

    @Test fun `other languages still go to TMDB`() {
        list("discover/movie?with_original_language=hi")
        assertEquals(1, tmdbCalls.size)
    }

    @Test fun `discover by platform uses our checks`() {
        val r = list("discover/movie?with_original_language=ta&watch_region=IN&with_watch_providers=8&with_watch_monetization_types=flatrate")
        assertEquals(listOf(102L), r.results.map { it.id })
    }

    @Test fun `TMDB lists - Tamil titles swapped for ours or left out, others kept`() {
        tmdbBody = """{"page":1,"results":[
            {"id":102,"media_type":"movie","title":"TMDB name","original_language":"ta","poster_path":"/x.jpg"},
            {"id":999,"media_type":"movie","title":"Unknown Tamil","original_language":"ta"},
            {"id":5,"media_type":"movie","title":"Hindi Film","original_language":"hi"}],"total_pages":1,"total_results":3}"""
        val r = list("trending/all/day")
        assertEquals(listOf(102L, 5L), r.results.map { it.id })
        assertEquals("New Tamil Film", r.results[0].title)
        val total = WpCatalogStats.stats.value.total
        assertEquals(1, total.wpItems); assertEquals(1, total.tmdbItems); assertEquals(1, total.missingItems)
    }

    @Test fun `fallback keeps TMDB's version of titles the catalog lacks`() {
        config = config.copy(fallbackToTmdb = true)
        tmdbBody = """{"page":1,"results":[{"id":999,"media_type":"movie","title":"Unknown Tamil","original_language":"ta"}]}"""
        assertEquals(listOf(999L), list("trending/all/day").results.map { it.id })
    }

    @Test fun `details come from the catalog and parse into the app's DTO`() {
        val body = get("movie/102?append_to_response=credits,watch/providers,external_ids").body!!.string()
        assertEquals(0, tmdbCalls.size)
        val d = moshi.adapter(TmdbMovieDetailDto::class.java).fromJson(body)!!
        assertEquals("New Tamil Film", d.title)
        assertEquals(149, d.runtime)
        assertEquals(listOf("Star One", "Star Two"), d.credits!!.cast!!.map { it.name })
        assertEquals("Director", d.credits!!.crew!!.first().job)
        assertEquals("Netflix", d.watchProviders!!.results!!["IN"]!!.flatrate!!.first().providerName)
        assertEquals("tt1", d.imdbId)
    }

    @Test fun `series details parse, with seasons`() {
        val d = moshi.adapter(TmdbTvDetailDto::class.java).fromJson(get("tv/201?append_to_response=credits").body!!.string())!!
        assertEquals(2, d.numberOfSeasons)
        assertEquals(listOf(1, 2), d.seasons!!.map { it.seasonNumber })
    }

    @Test fun `a Tamil title the catalog lacks gives 404 without fallback, not a crash`() {
        tmdbBody = """{"id":999,"title":"Unknown Tamil","original_language":"ta"}"""
        val resp = get("movie/999")
        assertEquals(404, resp.code)
        assertTrue(WpCatalogStats.stats.value.recentMisses.first().what.contains("Unknown Tamil"))
    }

    @Test fun `details of other languages pass through`() {
        tmdbBody = """{"id":5,"title":"Hindi Film","original_language":"hi"}"""
        assertEquals(200, get("movie/5").code)
        assertEquals(1, tmdbCalls.size)
    }

    @Test fun `extras for catalog titles are empty, not TMDB`() {
        assertEquals("""{"results":[],"id":102}""", get("movie/102/videos").body!!.string())
        assertEquals(0, tmdbCalls.size)
    }

    @Test fun `search puts catalog matches first, by English or native title`() {
        tmdbBody = """{"page":1,"results":[{"id":5,"media_type":"movie","title":"Hindi Film","original_language":"hi"}]}"""
        assertEquals(listOf(102L, 5L), list("search/multi?query=new%20tamil").results.map { it.id })
        assertEquals(listOf(102L), list("search/multi?query=புதிய").results.map { it.id }.filter { it == 102L })
    }

    @Test fun `a surface switched to tmdb is left alone`() {
        config = config.copy(surfaces = config.surfaces + (WpSurface.LISTS to false))
        list("discover/movie?with_original_language=ta")
        assertEquals(1, tmdbCalls.size)
    }

    @Test fun `remote config value parses`() {
        val c = WpCatalogConfig.parse("""{"languages":["ta","ml"],"surfaces":{"search":"tmdb"},"fallback_to_tmdb":true}""")!!
        assertEquals(setOf("ta", "ml"), c.languages)
        assertEquals(false, c.surfaces[WpSurface.SEARCH]); assertEquals(true, c.surfaces[WpSurface.LISTS])
        assertTrue(c.fallbackToTmdb)
        assertEquals(c, WpCatalogConfig.parse(c.toJson()))
    }
}
