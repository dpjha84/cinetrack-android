package com.example.data.catalog

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/** Where a title is streaming, as we checked it on the platform's own page. */
data class WpAvailability(
    val providerKey: String,
    val region: String,
    val monetization: String,   // "" = not recorded
    val evidenceUrl: String,
    val availableFrom: String,  // "" = not recorded
)

/** One title in the WatchPilot catalog (POC: Wikidata CC0 + our platform-page checks). */
data class WpTitle(
    val tmdbId: Long,           // the key the app already uses; >= 900000000 for titles only we know
    val isMovie: Boolean,
    val language: String,
    val title: String,
    val nativeTitle: String?,
    val date: String?,          // "2026-11-06", "2026-11" or "2026"
    val runtime: Int?,
    val genreIds: List<Int>,
    val directors: List<String>,
    val cast: List<String>,
    val seasons: Int?,
    val episodes: Int?,
    val imdbId: String?,
    val wikidataId: String?,
    val firstSeen: String?,     // first time our checks saw it on a platform
    val availability: List<WpAvailability>,
    val dubs: List<String>,
) {
    val year: String? get() = date?.take(4)
    /** Date used for "recent" filters and sorting: release date, else when we first saw it streaming. */
    val sortDate: String get() = date ?: firstSeen ?: ""
}

data class WpProvider(val key: String, val name: String, val aliases: List<String>)

/**
 * The catalog file bundled with the app (assets/wp_catalog.json, built by
 * tools/catalog/build-app-asset.mjs). Loaded once, on first use, off the main thread.
 */
object WpCatalog {
    private const val TAG = "WpCatalog"
    private const val ASSET = "wp_catalog.json"

    @Volatile private var appContext: Context? = null
    @Volatile private var loaded: Data? = null

    class Data(
        val titles: List<WpTitle>,
        val genres: Map<Int, String>,
        val providers: List<WpProvider>,
        val generatedAt: String,
    ) {
        private val byKey = titles.associateBy { key(it.isMovie, it.tmdbId) }
        private val byLanguage = titles.groupBy { it.language }
        private val searchKeys = titles.associateWith { t -> listOfNotNull(t.title, t.nativeTitle).map(::fold) }

        fun find(isMovie: Boolean, tmdbId: Long): WpTitle? = byKey[key(isMovie, tmdbId)]
        fun inLanguage(lang: String): List<WpTitle> = byLanguage[lang].orEmpty()
        fun countByLanguage(): Map<String, Int> = byLanguage.mapValues { it.value.size }

        fun search(query: String, languages: Set<String>): List<WpTitle> {
            val q = fold(query)
            if (q.length < 2) return emptyList()
            return titles.asSequence()
                .filter { it.language in languages }
                .mapNotNull { t ->
                    val keys = searchKeys[t].orEmpty()
                    when {
                        keys.any { it == q } -> t to 0
                        keys.any { it.startsWith(q) } -> t to 1
                        keys.any { it.contains(q) } -> t to 2
                        else -> null
                    }
                }
                .sortedWith(compareBy<Pair<WpTitle, Int>> { it.second }.thenByDescending { it.first.sortDate })
                .map { it.first }
                .take(40)
                .toList()
        }

        /** Our provider key for a platform name such as "Netflix" or "Disney+ Hotstar"; null if unknown. */
        fun providerKeyFor(name: String): String? {
            val n = fold(name)
            return providers.firstOrNull { p -> fold(p.name) == n || p.aliases.any { fold(it) == n } }?.key
        }
        fun providerName(key: String): String = providers.firstOrNull { it.key == key }?.name ?: key
    }

    fun init(context: Context) { appContext = context.applicationContext }

    /** The catalog, loading it on first call; null if the file is missing or unreadable. */
    fun data(): Data? {
        loaded?.let { return it }
        synchronized(this) {
            loaded?.let { return it }
            val ctx = appContext ?: return null
            return try {
                val text = ctx.assets.open(ASSET).bufferedReader().use { it.readText() }
                parse(text).also { loaded = it }
            } catch (e: Exception) {
                Log.w(TAG, "WatchPilot catalog not loaded: ${e.message}")
                null
            }
        }
    }

    /** For tests. */
    fun setForTest(data: Data?) { loaded = data }

    fun parse(text: String): Data {
        val root = JSONObject(text)
        val genres = root.optJSONObject("genres")?.let { g -> g.keys().asSequence().associate { it.toInt() to g.getString(it) } }.orEmpty()
        val providers = root.optJSONArray("providers").objects().map { p ->
            WpProvider(p.getString("k"), p.getString("n"), p.optJSONArray("a").strings())
        }
        val titles = root.getJSONArray("titles").objects().map { o ->
            WpTitle(
                tmdbId = o.getLong("id"),
                isMovie = o.getString("k") == "m",
                language = o.getString("l"),
                title = o.getString("t"),
                nativeTitle = o.optStringOrNull("nt"),
                date = o.optStringOrNull("d"),
                runtime = o.optIntOrNull("r"),
                genreIds = o.optJSONArray("g")?.let { a -> (0 until a.length()).map { a.getInt(it) } }.orEmpty(),
                directors = o.optJSONArray("dr").strings(),
                cast = o.optJSONArray("c").strings(),
                seasons = o.optIntOrNull("s"),
                episodes = o.optIntOrNull("e"),
                imdbId = o.optStringOrNull("im"),
                wikidataId = o.optStringOrNull("q"),
                firstSeen = o.optStringOrNull("seen"),
                availability = o.optJSONArray("w").objects().map { w ->
                    WpAvailability(w.getString("p"), w.getString("r"), w.optString("m"), w.optString("u"), w.optString("f"))
                },
                dubs = o.optJSONArray("dub").strings(),
            )
        }
        return Data(titles, genres, providers, root.optString("generated_at"))
    }

    private fun key(isMovie: Boolean, id: Long) = if (isMovie) id else -id
    fun fold(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFKC).lowercase()
        .replace(Regex("[\\p{Punct}\\u2018\\u2019]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun JSONArray?.objects(): List<JSONObject> = this?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()
    private fun JSONArray?.strings(): List<String> = this?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
    private fun JSONObject.optStringOrNull(k: String): String? = if (has(k) && !isNull(k)) getString(k).takeIf { it.isNotBlank() } else null
    private fun JSONObject.optIntOrNull(k: String): Int? = if (has(k) && !isNull(k)) getInt(k) else null
}
