package com.example.data.catalog

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Which parts of the app a switch covers. */
enum class WpSurface(val key: String, val label: String) {
    LISTS("lists", "Home rows and lists"),
    SEARCH("search", "Search"),
    DETAILS("details", "Title details and seasons"),
    WHERE_TO_WATCH("where_to_watch", "Where to watch"),
    EXTRAS("extras", "Trailers, images, reviews, similar titles"),
}

/**
 * The WatchPilot catalog switches. Remote Config parameter `wp_catalog` (JSON), for example:
 *
 * {"languages":["ta"],
 *  "surfaces":{"lists":"wp","search":"wp","details":"wp","where_to_watch":"wp","extras":"wp"},
 *  "fallback_to_tmdb":false}
 *
 * A title whose original language is in `languages` is served by the WatchPilot catalog on every
 * surface set to "wp". If the catalog has nothing for it, the title is left out, unless
 * `fallback_to_tmdb` is true. Everything else comes from TMDB as before. Empty languages = off.
 */
data class WpCatalogConfig(
    val languages: Set<String> = emptySet(),
    val surfaces: Map<WpSurface, Boolean> = WpSurface.entries.associateWith { true },
    val fallbackToTmdb: Boolean = false,
) {
    val active: Boolean get() = languages.isNotEmpty()
    fun routes(surface: WpSurface, language: String?): Boolean =
        active && language != null && language in languages && surfaces[surface] == true

    fun toJson(): String = JSONObject().apply {
        put("languages", JSONArray(languages.sorted()))
        put("surfaces", JSONObject().apply { surfaces.forEach { (s, on) -> put(s.key, if (on) "wp" else "tmdb") } })
        put("fallback_to_tmdb", fallbackToTmdb)
    }.toString()

    companion object {
        val OFF = WpCatalogConfig()

        fun parse(json: String?): WpCatalogConfig? {
            if (json.isNullOrBlank()) return null
            return try {
                val o = JSONObject(json)
                val langs = o.optJSONArray("languages")?.let { a -> (0 until a.length()).map { a.getString(it).trim().lowercase() } }.orEmpty()
                val s = o.optJSONObject("surfaces")
                WpCatalogConfig(
                    languages = langs.filter { it.isNotBlank() }.toSet(),
                    surfaces = WpSurface.entries.associateWith { (s?.optString(it.key, "wp") ?: "wp") == "wp" },
                    fallbackToTmdb = o.optBoolean("fallback_to_tmdb", false),
                )
            } catch (e: Exception) {
                Log.w("WpCatalogConfig", "Bad wp_catalog value: ${e.message}")
                null
            }
        }
    }
}

/** Where the active switches come from: this phone's test override first, then Remote Config. */
enum class WpConfigSource { REMOTE_CONFIG, PHONE_OVERRIDE }

object WpCatalogSwitches {
    private const val PREFS = "wp_catalog"
    private const val KEY_OVERRIDE = "override_json"
    private const val KEY_REMOTE = "remote_json"
    const val REMOTE_CONFIG_KEY = "wp_catalog"

    private val _config = MutableStateFlow(WpCatalogConfig.OFF)
    val config: StateFlow<WpCatalogConfig> = _config
    @Volatile var source: WpConfigSource = WpConfigSource.REMOTE_CONFIG
        private set
    @Volatile var remoteValue: String = ""
        private set

    /** Current switches; read on every request, so it must be cheap. */
    val current: WpCatalogConfig get() = _config.value

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        remoteValue = prefs.getString(KEY_REMOTE, "").orEmpty()
        apply(prefs.getString(KEY_OVERRIDE, null))
        fetchRemote(context)
    }

    private fun apply(overrideJson: String?) {
        val override = WpCatalogConfig.parse(overrideJson)
        source = if (override != null) WpConfigSource.PHONE_OVERRIDE else WpConfigSource.REMOTE_CONFIG
        _config.value = override ?: WpCatalogConfig.parse(remoteValue) ?: WpCatalogConfig.OFF
    }

    /**
     * Sets (or with null clears) this phone's override. Written synchronously: the test panel
     * restarts the process right after, and an async apply() could be lost.
     */
    fun setOverride(context: Context, config: WpCatalogConfig?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = prefs.edit().apply { if (config == null) remove(KEY_OVERRIDE) else putString(KEY_OVERRIDE, config.toJson()) }.commit()
        if (!saved) Log.w("WpCatalogSwitches", "Could not save the catalog override")
        apply(config?.toJson())
    }

    /**
     * Activates the last fetched Remote Config value now and fetches a new one for next time.
     * Builds without Firebase config simply keep the stored value.
     */
    private fun fetchRemote(context: Context) {
        try {
            val rc = com.google.firebase.remoteconfig.FirebaseRemoteConfig.getInstance()
            rc.setDefaultsAsync(mapOf(REMOTE_CONFIG_KEY to ""))
            rc.activate().addOnCompleteListener {
                storeRemote(context, rc.getString(REMOTE_CONFIG_KEY))
                rc.fetch(if (com.example.BuildConfig.DEBUG) 0L else 3600L)
            }
        } catch (e: Exception) {
            Log.w("WpCatalogSwitches", "Remote Config unavailable: ${e.message}")
        }
    }

    private fun storeRemote(context: Context, value: String) {
        if (value == remoteValue) return
        remoteValue = value
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_REMOTE, value).apply()
        val before = _config.value
        apply(prefs.getString(KEY_OVERRIDE, null))
        if (_config.value != before) clearCachedRows(context)
    }

    /** Home rows and search results cached under the old switches would mix sources; drop them. */
    private fun clearCachedRows(context: Context) {
        Thread {
            runCatching {
                kotlinx.coroutines.runBlocking {
                    val db = com.example.data.local.AppDatabase.getDatabase(context)
                    db.mediaDao().deleteAllUntouched()
                    db.mediaDao().clearAllFeedTags()
                    db.cachedSearchDao().clearAll()
                }
            }
        }.start()
    }
}
