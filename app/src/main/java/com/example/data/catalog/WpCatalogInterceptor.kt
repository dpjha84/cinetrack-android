package com.example.data.catalog

import android.util.Log
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Routes TMDB API requests to the WatchPilot catalog (POC).
 *
 * Sits in TMDB's OkHttp chain after the multi-language split, so it sees one language at a time.
 * For a title whose original language is switched on (see [WpCatalogConfig]):
 * - lists and details are answered from the WatchPilot catalog in TMDB's JSON shape, so the rest
 *   of the app works unchanged, and TMDB is not called;
 * - in TMDB lists (trending, popular, search...), such titles are swapped for the catalog's
 *   version, or left out when the catalog doesn't have them (unless fallback is on).
 * Images: none. Poster paths point at "/wpcatalog/...", which [WpPosterCards] draws as a text card.
 * Any error in here falls back to the untouched TMDB request, so it can't break the app.
 */
class WpCatalogInterceptor(
    private val config: () -> WpCatalogConfig = { WpCatalogSwitches.current },
    private val catalog: () -> WpCatalog.Data? = { WpCatalog.data() },
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val cfg = config()
        val request = chain.request()
        if (!cfg.active) return chain.proceed(request)
        val data = catalog() ?: return chain.proceed(request)
        val seg = request.url.pathSegments.let { if (it.firstOrNull() == "3") it.drop(1) else it }
        val head = seg.firstOrNull()
        return when {
            head == "discover" && seg.size == 2 -> discover(chain, request, seg[1] == "movie", cfg, data)
            head == "search" && seg.getOrNull(1) == "multi" -> search(chain, request, cfg, data)
            head == "watch" && seg.getOrNull(1) == "providers" -> learnProviders(chain.proceed(request), data)
            (head == "movie" || head == "tv") && seg.getOrNull(1)?.toLongOrNull() != null ->
                titleScoped(chain, request, head == "movie", seg[1].toLong(), seg.drop(2), cfg, data)
            else -> filterList(chain.proceed(request), WpSurface.LISTS, null, cfg, data)
        }
    }

    // ---------- lists ----------

    private fun discover(chain: Interceptor.Chain, req: Request, isMovie: Boolean, cfg: WpCatalogConfig, data: WpCatalog.Data): Response {
        val lang = req.url.queryParameter("with_original_language")
        if (!cfg.routes(WpSurface.LISTS, lang)) return filterList(chain.proceed(req), WpSurface.LISTS, isMovie, cfg, data)
        val (items, why) = safe { discoverItems(req, isMovie, lang!!, data) } ?: return chain.proceed(req)
        val page = (req.url.queryParameter("page")?.toIntOrNull() ?: 1).coerceAtLeast(1)
        val pageItems = items.drop((page - 1) * PAGE).take(PAGE)
        if (pageItems.isEmpty() && cfg.fallbackToTmdb) {
            val resp = chain.proceed(req)
            WpCatalogStats.record(WpSurface.LISTS, fallback = countResults(resp), tmdbRequest = true)
            return resp
        }
        WpCatalogStats.record(
            WpSurface.LISTS, wp = pageItems.size, wpRequest = true,
            misses = if (items.isEmpty() && page == 1) listOf("No ${if (isMovie) "films" else "series"} in $lang for: ${why ?: describe(req)}") else emptyList(),
        )
        return json(req, listJson(pageItems, page, items.size, data))
    }

    /** Titles matching a discover query, newest first, plus a reason when a filter can't be served. */
    internal fun discoverItems(req: Request, isMovie: Boolean, lang: String, data: WpCatalog.Data): Pair<List<WpTitle>, String?> {
        val q = req.url
        var why: String? = null
        val gte = q.queryParameter(if (isMovie) "primary_release_date.gte" else "first_air_date.gte") ?: q.queryParameter("air_date.gte")
        val lte = q.queryParameter(if (isMovie) "primary_release_date.lte" else "first_air_date.lte") ?: q.queryParameter("air_date.lte")
        val genres = q.queryParameter("with_genres")
        val providers = q.queryParameter("with_watch_providers")
        val region = q.queryParameter("watch_region")
        val types = q.queryParameter("with_watch_monetization_types")?.split('|', ',')?.toSet()
        val people = listOf("with_people", "with_cast", "with_crew").mapNotNull { q.queryParameter(it) }
        if (people.isNotEmpty()) return emptyList<WpTitle>() to "people filters (no person IDs in the catalog)"

        val providerKeys = providers?.split('|', ',')?.mapNotNull { id -> providerKey(id.trim().toIntOrNull(), data) }?.toSet()
        if (providers != null && providerKeys.isNullOrEmpty()) why = "platform $providers (not known)"

        var list = data.inLanguage(lang).asSequence().filter { it.isMovie == isMovie }
        if (gte != null) list = list.filter { it.sortDate.isNotEmpty() && it.sortDate >= gte.take(it.sortDate.length.coerceAtMost(10)) }
        if (lte != null) list = list.filter { it.sortDate.isNotEmpty() && it.sortDate.take(10) <= lte }
        if (genres != null) {
            val all = genres.contains(',')
            val wanted = genres.split(',', '|').mapNotNull { it.trim().toIntOrNull() }
            list = list.filter { t -> if (all) wanted.all { it in t.genreIds } else wanted.any { it in t.genreIds } }
        }
        if (providers != null) {
            list = list.filter { t ->
                t.availability.any { a ->
                    a.providerKey in providerKeys.orEmpty() && (region == null || a.region == region) &&
                        (types == null || a.monetization.isEmpty() || a.monetization in types)
                }
            }
        }
        val asc = q.queryParameter("sort_by")?.endsWith(".asc") == true
        val sorted = list.toList().sortedWith(compareBy<WpTitle> { it.sortDate.isEmpty() }.thenBy { if (asc) it.sortDate else "" }
            .thenByDescending { if (asc) "" else it.sortDate }.thenBy { it.title })
        return sorted to why
    }

    private fun search(chain: Interceptor.Chain, req: Request, cfg: WpCatalogConfig, data: WpCatalog.Data): Response {
        if (cfg.surfaces[WpSurface.SEARCH] != true) return chain.proceed(req)
        val page = req.url.queryParameter("page")?.toIntOrNull() ?: 1
        val ours = if (page == 1) safe { data.search(req.url.queryParameter("query").orEmpty(), cfg.languages) }.orEmpty() else emptyList()
        val resp = chain.proceed(req)
        val ourIds = ours.map { it.isMovie to it.tmdbId }.toSet()
        return rewrite(resp) { body ->
            val kept = JSONArray()
            var tmdb = 0; var fallback = 0; var missing = 0
            val misses = mutableListOf<String>()
            body.optJSONArray("results").forEachObject { item ->
                val lang = item.optString("original_language")
                val isMovie = isMovieItem(item, null)
                when {
                    item.optString("media_type") == "person" || !cfg.routes(WpSurface.SEARCH, lang) -> { kept.put(item); if (item.optString("media_type") != "person") tmdb++ }
                    (isMovie to item.optLong("id")) in ourIds -> Unit
                    cfg.fallbackToTmdb -> { kept.put(item); fallback++ }
                    else -> { missing++; misses += titleOf(item) }
                }
            }
            val merged = JSONArray()
            ours.forEach { merged.put(listItem(it, data)) }
            for (i in 0 until kept.length()) merged.put(kept.get(i))
            WpCatalogStats.record(WpSurface.SEARCH, wp = ours.size, tmdb = tmdb, fallback = fallback, missing = missing,
                tmdbRequest = true, misses = misses.map { "Search: $it" })
            body.put("results", merged)
        }
    }

    /** Swaps switched-language titles in a TMDB list for the catalog's version, or drops them. */
    private fun filterList(resp: Response, surface: WpSurface, isMovieDefault: Boolean?, cfg: WpCatalogConfig, data: WpCatalog.Data): Response =
        rewrite(resp) { body ->
            val results = body.optJSONArray("results") ?: return@rewrite
            val out = JSONArray()
            var wp = 0; var tmdb = 0; var fallback = 0; var missing = 0
            val misses = mutableListOf<String>()
            results.forEachObject { item ->
                if (!item.has("original_language")) { out.put(item); return@forEachObject }
                val lang = item.optString("original_language")
                if (!cfg.routes(surface, lang)) { out.put(item); tmdb++; return@forEachObject }
                val ours = data.find(isMovieItem(item, isMovieDefault), item.optLong("id"))
                when {
                    ours != null -> { out.put(listItem(ours, data)); wp++ }
                    cfg.fallbackToTmdb -> { out.put(item); fallback++ }
                    else -> { missing++; misses += titleOf(item) }
                }
            }
            WpCatalogStats.record(surface, wp = wp, tmdb = tmdb, fallback = fallback, missing = missing, tmdbRequest = true, misses = misses)
            body.put("results", out)
        }

    // ---------- one title ----------

    private fun titleScoped(
        chain: Interceptor.Chain, req: Request, isMovie: Boolean, id: Long, rest: List<String>,
        cfg: WpCatalogConfig, data: WpCatalog.Data,
    ): Response {
        val ours = data.find(isMovie, id)
        val lang = ours?.language
        val label = ours?.title ?: "${if (isMovie) "film" else "series"} $id"
        when {
            rest.isEmpty() -> {
                if (ours != null && cfg.routes(WpSurface.DETAILS, lang)) {
                    val append = req.url.queryParameter("append_to_response").orEmpty()
                    val body = safe { detailJson(ours, append, cfg, data) } ?: return chain.proceed(req)
                    WpCatalogStats.record(WpSurface.DETAILS, wp = 1, wpRequest = true)
                    return json(req, body)
                }
                if (ours != null) return chain.proceed(req).also { WpCatalogStats.record(WpSurface.DETAILS, tmdb = 1, tmdbRequest = true) }
                // Not in the catalog: only TMDB's answer tells us its language.
                val resp = chain.proceed(req)
                val text = resp.peekBody(MAX_PEEK).string()
                val tmdbLang = runCatching { JSONObject(text).optString("original_language") }.getOrNull()
                if (!cfg.routes(WpSurface.DETAILS, tmdbLang)) return resp.also { WpCatalogStats.record(WpSurface.DETAILS, tmdb = 1, tmdbRequest = true) }
                val name = runCatching { titleOf(JSONObject(text)) }.getOrDefault(label)
                if (cfg.fallbackToTmdb) return resp.also { WpCatalogStats.record(WpSurface.DETAILS, fallback = 1, tmdbRequest = true) }
                resp.close()
                WpCatalogStats.record(WpSurface.DETAILS, missing = 1, tmdbRequest = true, misses = listOf("Details: $name ($tmdbLang, TMDB $id)"))
                return notFound(req)
            }
            rest == listOf("watch", "providers") -> {
                if (ours != null && cfg.routes(WpSurface.WHERE_TO_WATCH, lang)) {
                    WpCatalogStats.record(WpSurface.WHERE_TO_WATCH, wp = 1, wpRequest = true,
                        misses = if (ours.availability.isEmpty()) listOf("Where to watch: $label (not checked yet)") else emptyList())
                    return json(req, JSONObject().put("id", id).put("results", providersJson(ours, data)))
                }
                return chain.proceed(req)
            }
            rest.first() == "season" -> {
                if (ours != null && cfg.routes(WpSurface.DETAILS, lang)) {
                    if (cfg.fallbackToTmdb) return chain.proceed(req).also { WpCatalogStats.record(WpSurface.DETAILS, fallback = 1, tmdbRequest = true) }
                    val n = rest.getOrNull(1)?.toIntOrNull() ?: 1
                    WpCatalogStats.record(WpSurface.DETAILS, missing = 1, wpRequest = true, misses = listOf("Episodes: $label season $n"))
                    return json(req, JSONObject().put("name", "Season $n").put("season_number", n).put("episodes", JSONArray()))
                }
                return chain.proceed(req)
            }
            rest.first() == "recommendations" -> {
                if (ours != null && cfg.routes(WpSurface.EXTRAS, lang)) {
                    val similar = safe { similar(ours, data) }.orEmpty()
                    WpCatalogStats.record(WpSurface.EXTRAS, wp = similar.size, wpRequest = true)
                    return json(req, listJson(similar, 1, similar.size, data))
                }
                return filterList(chain.proceed(req), WpSurface.LISTS, isMovie, cfg, data)
            }
            rest.first() in setOf("videos", "images", "reviews") -> {
                if (ours != null && cfg.routes(WpSurface.EXTRAS, lang)) {
                    if (cfg.fallbackToTmdb) return chain.proceed(req).also { WpCatalogStats.record(WpSurface.EXTRAS, fallback = 1, tmdbRequest = true) }
                    WpCatalogStats.record(WpSurface.EXTRAS, missing = 1, wpRequest = true, misses = listOf("${rest.first().replaceFirstChar { it.uppercase() }}: $label"))
                    val empty = if (rest.first() == "images") JSONObject().put("posters", JSONArray()).put("backdrops", JSONArray())
                    else JSONObject().put("results", JSONArray())
                    return json(req, empty.put("id", id))
                }
                return chain.proceed(req)
            }
            else -> return chain.proceed(req)
        }
    }

    private fun similar(t: WpTitle, data: WpCatalog.Data): List<WpTitle> =
        data.inLanguage(t.language).asSequence()
            .filter { it.isMovie == t.isMovie && it.tmdbId != t.tmdbId && it.genreIds.any { g -> g in t.genreIds } }
            .sortedByDescending { it.sortDate }.take(20).toList()

    // ---------- JSON in TMDB's shape ----------

    internal fun listItem(t: WpTitle, data: WpCatalog.Data): JSONObject = JSONObject().apply {
        put("id", t.tmdbId)
        put("media_type", if (t.isMovie) "movie" else "tv")
        put(if (t.isMovie) "title" else "name", t.title)
        put(if (t.isMovie) "original_title" else "original_name", t.nativeTitle ?: t.title)
        put("overview", overview(t, data))
        put("poster_path", WpPosterCards.path(t))
        put("backdrop_path", WpPosterCards.path(t))
        put("popularity", 0)
        put(if (t.isMovie) "release_date" else "first_air_date", t.date ?: "")
        put("genre_ids", JSONArray(t.genreIds))
        put("original_language", t.language)
        put("origin_country", JSONArray(listOf("IN")))
    }

    private fun listJson(items: List<WpTitle>, page: Int, total: Int, data: WpCatalog.Data) = JSONObject().apply {
        put("page", page)
        put("results", JSONArray().also { a -> items.forEach { a.put(listItem(it, data)) } })
        put("total_results", total)
        put("total_pages", ((total + PAGE - 1) / PAGE).coerceAtLeast(1))
    }

    internal fun detailJson(t: WpTitle, append: String, cfg: WpCatalogConfig, data: WpCatalog.Data): JSONObject = listItem(t, data).apply {
        remove("genre_ids"); remove("media_type")
        put("genres", JSONArray().also { a -> t.genreIds.forEach { g -> a.put(JSONObject().put("id", g).put("name", data.genres[g] ?: "")) } })
        put("vote_count", 0)
        put("imdb_id", t.imdbId ?: JSONObject.NULL)
        put("external_ids", JSONObject().put("imdb_id", t.imdbId ?: JSONObject.NULL))
        if (t.isMovie) {
            put("runtime", t.runtime ?: 0)
            put("production_countries", JSONArray().put(JSONObject().put("iso_3166_1", "IN").put("name", "India")))
        } else {
            put("episode_run_time", JSONArray(listOfNotNull(t.runtime)))
            t.seasons?.let { put("number_of_seasons", it) }
            t.episodes?.let { put("number_of_episodes", it) }
            put("seasons", JSONArray().also { a ->
                for (n in 1..(t.seasons ?: 0)) a.put(JSONObject().put("name", "Season $n").put("season_number", n))
            })
        }
        if ("credits" in append) put("credits", JSONObject().apply {
            put("cast", JSONArray().also { a -> t.cast.forEach { a.put(JSONObject().put("name", it).put("known_for_department", "Acting")) } })
            put("crew", JSONArray().also { a -> t.directors.forEach { a.put(JSONObject().put("name", it).put("job", "Director")) } })
        })
        if ("watch/providers" in append && cfg.routes(WpSurface.WHERE_TO_WATCH, t.language)) {
            put("watch/providers", JSONObject().put("results", providersJson(t, data)))
        }
    }

    /** Our platform checks in TMDB's watch-providers shape. A blank monetization is listed as streaming. */
    private fun providersJson(t: WpTitle, data: WpCatalog.Data): JSONObject {
        val out = JSONObject()
        t.availability.groupBy { it.region }.forEach { (region, list) ->
            val country = JSONObject().put("link", list.first().evidenceUrl)
            list.groupBy { it.monetization.ifEmpty { "flatrate" } }.forEach { (type, entries) ->
                country.put(type, JSONArray().also { a ->
                    entries.forEachIndexed { i, e ->
                        a.put(JSONObject().put("provider_id", providerIdFor(e.providerKey) ?: JSONObject.NULL)
                            .put("provider_name", data.providerName(e.providerKey)).put("display_priority", i))
                    }
                })
            }
            out.put(region, country)
        }
        return out
    }

    private fun overview(t: WpTitle, data: WpCatalog.Data): String = buildString {
        append(LANGUAGE_NAMES[t.language] ?: t.language.uppercase()).append(if (t.isMovie) " film" else " series")
        t.year?.let { append(", ").append(it) }
        append('.')
        if (t.directors.isNotEmpty()) append(" Directed by ").append(t.directors.joinToString(", ")).append('.')
        if (t.cast.isNotEmpty()) append(" With ").append(t.cast.take(4).joinToString(", ")).append('.')
        if (t.dubs.isNotEmpty()) append(" Also in ").append(t.dubs.joinToString(", ") { LANGUAGE_NAMES[it] ?: it }).append('.')
        t.availability.firstOrNull()?.let { a -> append(" On ").append(data.providerName(a.providerKey)).append(" in ").append(a.region).append('.') }
    }

    // ---------- providers ----------

    private val learnedProviders = ConcurrentHashMap<Int, String>(KNOWN_PROVIDER_IDS)

    private fun providerKey(tmdbProviderId: Int?, data: WpCatalog.Data): String? = tmdbProviderId?.let { learnedProviders[it] }
    private fun providerIdFor(key: String): Int? = learnedProviders.entries.firstOrNull { it.value == key }?.key

    /** Remembers TMDB's provider IDs by name as provider lists pass through, to read discover filters. */
    private fun learnProviders(resp: Response, data: WpCatalog.Data): Response {
        runCatching {
            JSONObject(resp.peekBody(MAX_PEEK).string()).optJSONArray("results").forEachObject { p ->
                val key = data.providerKeyFor(p.optString("provider_name")) ?: return@forEachObject
                learnedProviders[p.optInt("provider_id")] = key
            }
        }
        return resp
    }

    // ---------- plumbing ----------

    private fun rewrite(resp: Response, edit: (JSONObject) -> Unit): Response {
        if (!resp.isSuccessful) return resp
        val text = resp.body?.string() ?: return resp
        val out = try { JSONObject(text).also(edit).toString() } catch (e: Exception) { Log.w(TAG, "left unchanged: ${e.message}"); text }
        return resp.newBuilder().body(out.toResponseBody(JSON)).build()
    }

    private fun json(req: Request, body: JSONObject): Response = Response.Builder()
        .request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .header("X-WatchPilot-Source", "watchpilot-catalog")
        .body(body.toString().toResponseBody(JSON)).build()

    private fun notFound(req: Request): Response = Response.Builder()
        .request(req).protocol(Protocol.HTTP_1_1).code(404).message("Not in the WatchPilot catalog")
        .header("X-WatchPilot-Source", "watchpilot-catalog")
        .body("""{"status_message":"Not in the WatchPilot catalog yet"}""".toResponseBody(JSON)).build()

    private fun countResults(resp: Response): Int =
        runCatching { JSONObject(resp.peekBody(MAX_PEEK).string()).optJSONArray("results")?.length() ?: 0 }.getOrDefault(0)

    private fun describe(req: Request) = req.url.queryParameterNames.filter { it != "api_key" && it != "language" && it != "page" }
        .joinToString(", ") { "$it=${req.url.queryParameter(it)}" }

    private fun isMovieItem(item: JSONObject, default: Boolean?): Boolean = when (item.optString("media_type")) {
        "movie" -> true
        "tv" -> false
        else -> default ?: item.has("title")
    }

    private fun titleOf(item: JSONObject) = item.optString("title").ifBlank { item.optString("name") }.ifBlank { "#${item.optLong("id")}" } +
        " (${item.optString("original_language")})"

    private inline fun <T> safe(block: () -> T): T? = try { block() } catch (e: Exception) { Log.w(TAG, "fell back to TMDB: ${e.message}"); null }

    private inline fun JSONArray?.forEachObject(block: (JSONObject) -> Unit) {
        if (this == null) return
        for (i in 0 until length()) optJSONObject(i)?.let(block)
    }

    companion object {
        private const val TAG = "WpCatalog"
        private const val PAGE = 20
        private const val MAX_PEEK = 4L * 1024 * 1024
        private val JSON = "application/json".toMediaType()
        /** TMDB provider IDs we're sure of; the rest are learned from TMDB's provider lists at runtime. */
        private val KNOWN_PROVIDER_IDS = mapOf(8 to "netflix", 9 to "prime-video", 119 to "prime-video")
        val LANGUAGE_NAMES = mapOf(
            "hi" to "Hindi", "ta" to "Tamil", "te" to "Telugu", "ml" to "Malayalam", "kn" to "Kannada", "bn" to "Bengali",
            "mr" to "Marathi", "pa" to "Punjabi", "gu" to "Gujarati", "or" to "Odia", "as" to "Assamese", "en" to "English",
        )
    }
}
