package com.example.util

import android.util.Log
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
internal data class ShowLinksDto(
    val streamingOptions: Map<String, List<StreamingOptionDto>>? = null,
    val seasons: List<SeasonLinksDto>? = null
)

@JsonClass(generateAdapter = true)
internal data class SeasonLinksDto(
    val title: String? = null,
    val streamingOptions: Map<String, List<StreamingOptionDto>>? = null,
    val episodes: List<EpisodeLinksDto>? = null
)

@JsonClass(generateAdapter = true)
internal data class EpisodeLinksDto(val streamingOptions: Map<String, List<StreamingOptionDto>>? = null)

@JsonClass(generateAdapter = true)
internal data class StreamingOptionDto(
    val service: ServiceDto? = null,
    val addon: ServiceDto? = null,
    val type: String? = null,
    val link: String? = null,
    val videoLink: String? = null
)

@JsonClass(generateAdapter = true)
internal data class ServiceDto(val id: String? = null, val name: String? = null)

/** [exact] is false when an episode was asked for but only a season or series link exists. */
internal data class DirectLink(val url: String, val exact: Boolean)

/**
 * Best-effort one-tap title links from the Streaming Availability API (Movie of the Night).
 * Any miss or failure returns null so the caller can fall back to the TMDB watch page.
 * Lookups happen only on tap, to save quota.
 */
internal object DirectStreamingLinks {

    private const val TAG = "DirectStreamingLinks"
    private const val BASE_URL = "https://api.movieofthenight.com/v4/shows"

    private val client = OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS).build()
    // Episode-level responses are much larger.
    private val episodeClient = client.newBuilder().callTimeout(6, TimeUnit.SECONDS).build()
    private val adapter = Moshi.Builder().build().adapter(ShowLinksDto::class.java)

    // In memory only. Failures are not cached, so a later tap retries.
    private val cache = ConcurrentHashMap<String, ShowLinksDto>()

    suspend fun find(
        apiKey: String,
        mediaId: String,
        regionCode: String,
        providerName: String,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        proxyUrl: String = "",
        appCheckToken: suspend () -> String? = { null }
    ): DirectLink? {
        val proxy = proxyUrl.trim().trimEnd('/').takeIf { it.startsWith("https://") }
        val hasKey = apiKey.isNotBlank() && apiKey != "YOUR_STREAMING_API_KEY"
        if ((proxy == null && !hasKey) || providerName.isBlank()) return null
        val path = showPath(mediaId) ?: return null
        val country = regionCode.trim().lowercase(Locale.ROOT)
        if (country.length != 2) return null

        val episodes = path.startsWith("tv/") && seasonNumber != null && episodeNumber != null
        val granularity = if (episodes) "episode" else "show"
        val key = "$path:$country:$granularity"
        val show = cache[key] ?: fetch(proxy, apiKey, appCheckToken, path, country, granularity)?.also {
            cache[key] = it
        } ?: return null
        return resolve(show, country, providerName, seasonNumber, episodeNumber)
    }

    /** Episode link, else season link, else series or movie link. */
    internal fun resolve(
        show: ShowLinksDto,
        country: String,
        providerName: String,
        seasonNumber: Int?,
        episodeNumber: Int?
    ): DirectLink? {
        val wantsEpisode = seasonNumber != null && episodeNumber != null && !show.seasons.isNullOrEmpty()
        if (wantsEpisode) {
            val season = findSeason(show.seasons.orEmpty(), seasonNumber!!)
            // The API does not number episodes; they are listed in order.
            val episode = season?.episodes?.getOrNull(episodeNumber!! - 1)
            matchLink(episode?.streamingOptions?.get(country).orEmpty(), providerName, preferVideo = true)
                ?.let { return DirectLink(it, exact = true) }
            matchLink(season?.streamingOptions?.get(country).orEmpty(), providerName)
                ?.let { return DirectLink(it, exact = false) }
        }
        return matchLink(show.streamingOptions?.get(country).orEmpty(), providerName)
            ?.let { DirectLink(it, exact = seasonNumber == null || episodeNumber == null) }
    }

    /** By "Season N" title; by position only when no season title carries a number. */
    private fun findSeason(seasons: List<SeasonLinksDto>, number: Int): SeasonLinksDto? {
        val numbered = seasons.mapNotNull { season ->
            Regex("""^Season\s+(\d+)$""", RegexOption.IGNORE_CASE).find(season.title.orEmpty().trim())
                ?.let { it.groupValues[1].toInt() to season }
        }
        return if (numbered.isNotEmpty()) {
            numbered.firstOrNull { it.first == number }?.second
        } else {
            seasons.getOrNull(number - 1)
        }
    }

    internal fun showPath(mediaId: String): String? {
        val match = Regex("""^tmdb_(m|tv)_(\d+)$""").find(mediaId.trim()) ?: return null
        val (kind, id) = match.destructured
        return (if (kind == "m") "movie/" else "tv/") + id
    }

    /** Through [proxy] the API key stays on the server and App Check identifies the app. */
    private suspend fun fetch(
        proxy: String?,
        apiKey: String,
        appCheckToken: suspend () -> String?,
        path: String,
        country: String,
        granularity: String
    ): ShowLinksDto? {
        val token = if (proxy != null) appCheckToken() else null
        return withContext(Dispatchers.IO) {
            try {
                val base = if (proxy != null) "$proxy/v4/shows" else BASE_URL
                val request = Request.Builder()
                    .url("$base/$path?country=$country&series_granularity=$granularity")
                    .apply {
                        if (proxy == null) header("X-API-Key", apiKey)
                        else if (token != null) header("X-Firebase-AppCheck", token)
                    }
                    .build()
                (if (granularity == "episode") episodeClient else client).newCall(request).execute().use { response ->
                    when {
                        response.code == 404 -> ShowLinksDto()
                        !response.isSuccessful -> {
                            Log.w(TAG, "Lookup failed with HTTP ${response.code} for $path ($country)")
                            null
                        }
                        else -> parse(response.body?.string().orEmpty())
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Lookup failed for $path ($country): ${e.message}")
                null
            }
        }
    }

    internal fun parse(json: String): ShowLinksDto? = runCatching { adapter.fromJson(json) }.getOrNull()

    /**
     * Matches a TMDB provider name to an API option. "X Amazon Channel" and "X Apple TV Channel"
     * must match that add-on; any other name must match a service without an add-on.
     */
    internal fun matchLink(
        options: List<StreamingOptionDto>,
        providerName: String,
        preferVideo: Boolean = false
    ): String? {
        val name = providerName.trim()
        val channel = Regex("""^(.*?)\s+(Amazon|Apple TV) Channel$""", RegexOption.IGNORE_CASE).find(name)

        val matches = if (channel != null) {
            val addon = canonical(channel.groupValues[1])
            val host = if (channel.groupValues[2].equals("Amazon", ignoreCase = true)) "primevideo" else "appletv"
            options.filter {
                canonical(it.service?.name.orEmpty()) == host && canonical(it.addon?.name.orEmpty()) == addon
            }
        } else {
            val wanted = canonical(name)
            options.filter { it.addon == null && canonical(it.service?.name.orEmpty()) == wanted }
        }

        // For episodes, "link" can be the series page while "videoLink" is the episode itself.
        return matches
            .sortedBy { if (it.type == "subscription" || it.type == "free") 0 else 1 }
            .firstNotNullOfOrNull { option ->
                val candidates = if (preferVideo) listOf(option.videoLink, option.link) else listOf(option.link)
                candidates.firstOrNull { it?.startsWith("https://") == true }
            }
    }

    internal fun canonical(name: String): String {
        val key = name.lowercase(Locale.ROOT)
            .replace("+", "plus")
            .replace(Regex("[^a-z0-9]"), "")
            .removeSuffix("withads")
            .removeSuffix("standard")
            .removeSuffix("basic")
        return when (key) {
            "amazonprimevideo", "amazonvideo", "prime" -> "primevideo"
            "appletvplus", "appletvstore", "apple" -> "appletv"
            "hotstar", "jiocinema", "disneyplushotstar" -> "jiohotstar"
            "hbomax" -> "max"
            else -> key
        }
    }
}
