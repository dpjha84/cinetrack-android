package com.example.util

import com.example.data.local.MediaEntity
import com.example.ui.viewmodel.MediaViewModel.HomeProviderRow
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * Home's app rows as last loaded, kept on the phone so opening the app shows them at once instead of
 * adding them above the other lists seconds later. Their titles are not in the database: storing
 * hundreds of them there would put them in the other lists too. Nothing personal about a title
 * (status, rating) is kept; Home adds that from the library.
 */
object HomeSnapshot {
    private const val FILE = "home_app_rows.json"
    private const val VERSION = 1

    data class Rows(
        /** Country, languages and the user's apps these rows were loaded for. */
        val key: String,
        val savedAt: Long,
        /** The user's own apps, then the country's most popular ones, by canonical name. */
        val mine: List<String>,
        val top: List<String>,
        val apps: Map<String, HomeProviderRow>
    )

    fun write(dir: File, rows: Rows) {
        // Written aside first, so closing the app halfway can't leave half a file.
        val temp = File(dir, "$FILE.tmp")
        temp.writeText(encode(rows))
        val target = File(dir, FILE)
        if (!temp.renameTo(target)) {
            target.delete()
            temp.renameTo(target)
        }
    }

    /** Null when nothing usable is saved. */
    fun read(dir: File): Rows? = File(dir, FILE).takeIf { it.exists() }?.let { file -> runCatching { decode(file.readText()) }.getOrNull() }

    fun clear(dir: File) {
        File(dir, FILE).delete()
    }

    /**
     * New results over the ones on screen: an app whose titles didn't load (a dropped connection)
     * keeps the titles it had, so its row doesn't vanish.
     */
    fun merge(fresh: Map<String, HomeProviderRow>, previous: Map<String, HomeProviderRow>): Map<String, HomeProviderRow> =
        fresh.mapValues { (name, row) -> if (row.items.isEmpty()) previous[name] ?: row else row }

    fun encode(rows: Rows): String {
        val titles = JSONObject()
        val apps = JSONArray()
        rows.apps.values.forEach { app ->
            app.items.forEach { if (!titles.has(it.id)) titles.put(it.id, title(it)) }
            apps.put(
                JSONObject()
                    .put("name", app.canonicalName)
                    .put("label", app.displayName)
                    .put("logo", app.logoUrl ?: "")
                    .put("mixed", app.includesOtherLanguages)
                    .put("ids", JSONArray(app.items.map { it.id }))
            )
        }
        return JSONObject()
            .put("version", VERSION).put("key", rows.key).put("savedAt", rows.savedAt)
            .put("mine", JSONArray(rows.mine)).put("top", JSONArray(rows.top))
            .put("titles", titles).put("apps", apps)
            .toString()
    }

    fun decode(raw: String): Rows? {
        val root = JSONObject(raw)
        if (root.optInt("version") != VERSION) return null
        val titles = root.getJSONObject("titles")
        val apps = root.getJSONArray("apps")
        return Rows(
            key = root.getString("key"),
            savedAt = root.getLong("savedAt"),
            mine = strings(root.getJSONArray("mine")),
            top = strings(root.getJSONArray("top")),
            apps = (0 until apps.length()).map { apps.getJSONObject(it) }.associate { app ->
                val name = app.getString("name")
                name to HomeProviderRow(
                    canonicalName = name,
                    displayName = app.getString("label"),
                    logoUrl = app.getString("logo").ifBlank { null },
                    items = strings(app.getJSONArray("ids")).mapNotNull { id -> titles.optJSONObject(id)?.let { title(id, it) } },
                    includesOtherLanguages = app.getBoolean("mixed")
                )
            }
        )
    }

    private fun strings(array: JSONArray): List<String> = (0 until array.length()).map { array.getString(it) }

    private fun title(m: MediaEntity) = JSONObject()
        .put("title", m.title).put("type", m.mediaType).put("year", m.releaseYear).put("genres", m.genres)
        .put("poster", m.posterUrl).put("backdrop", m.backdropUrl).put("overview", m.overview)
        .put("director", m.directorOrCreator).put("cast", m.cast).put("rating", m.communityRating.toDouble())
        .put("runtime", m.runtimeMinutes).put("seasons", m.totalSeasons).put("episodes", m.totalEpisodes)
        .put("network", m.networkOrStudio).put("language", m.originalLanguage).put("country", m.originCountry)
        .put("providers", m.streamingProviders).put("feeds", m.feedTags)

    private fun title(id: String, o: JSONObject) = MediaEntity(
        id = id, title = o.getString("title"), mediaType = o.getString("type"), releaseYear = o.getInt("year"),
        genres = o.getString("genres"), posterUrl = o.getString("poster"), backdropUrl = o.getString("backdrop"),
        overview = o.getString("overview"), directorOrCreator = o.getString("director"), cast = o.getString("cast"),
        communityRating = o.getDouble("rating").toFloat(), runtimeMinutes = o.getInt("runtime"),
        totalSeasons = o.getInt("seasons"), totalEpisodes = o.getInt("episodes"), networkOrStudio = o.getString("network"),
        originalLanguage = o.getString("language"), originCountry = o.getString("country"),
        streamingProviders = o.getString("providers"), feedTags = o.getString("feeds")
    )
}
