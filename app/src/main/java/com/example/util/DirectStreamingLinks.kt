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
internal data class ShowLinksDto(val streamingOptions: Map<String, List<StreamingOptionDto>>? = null)

@JsonClass(generateAdapter = true)
internal data class StreamingOptionDto(
    val service: ServiceDto? = null,
    val addon: ServiceDto? = null,
    val type: String? = null,
    val link: String? = null
)

@JsonClass(generateAdapter = true)
internal data class ServiceDto(val id: String? = null, val name: String? = null)

/**
 * Best-effort one-tap title links from the Streaming Availability API (Movie of the Night).
 * Any miss or failure returns null so the caller can fall back to the TMDB watch page.
 * Lookups happen only on tap, to save quota.
 */
internal object DirectStreamingLinks {

    private const val TAG = "DirectStreamingLinks"
    private const val BASE_URL = "https://api.movieofthenight.com/v4/shows"

    private val client = OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS).build()
    private val adapter = Moshi.Builder().build().adapter(ShowLinksDto::class.java)

    // In memory only. Failures are not cached, so a later tap retries.
    private val cache = ConcurrentHashMap<String, List<StreamingOptionDto>>()

    suspend fun find(apiKey: String, mediaId: String, regionCode: String, providerName: String): String? {
        if (apiKey.isBlank() || apiKey == "YOUR_STREAMING_API_KEY" || providerName.isBlank()) return null
        val path = showPath(mediaId) ?: return null
        val country = regionCode.trim().lowercase(Locale.ROOT)
        if (country.length != 2) return null

        val options = cache["$path:$country"] ?: fetch(apiKey, path, country)?.also {
            cache["$path:$country"] = it
        } ?: return null
        return matchLink(options, providerName)
    }

    internal fun showPath(mediaId: String): String? {
        val match = Regex("""^tmdb_(m|tv)_(\d+)$""").find(mediaId.trim()) ?: return null
        val (kind, id) = match.destructured
        return (if (kind == "m") "movie/" else "tv/") + id
    }

    private suspend fun fetch(apiKey: String, path: String, country: String): List<StreamingOptionDto>? =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("$BASE_URL/$path?country=$country&series_granularity=show")
                    .header("X-API-Key", apiKey)
                    .build()
                client.newCall(request).execute().use { response ->
                    when {
                        response.code == 404 -> emptyList()
                        !response.isSuccessful -> {
                            Log.w(TAG, "Lookup failed with HTTP ${response.code} for $path ($country)")
                            null
                        }
                        else -> parse(response.body?.string().orEmpty(), country)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Lookup failed for $path ($country): ${e.message}")
                null
            }
        }

    internal fun parse(json: String, country: String): List<StreamingOptionDto>? {
        val dto = runCatching { adapter.fromJson(json) }.getOrNull() ?: return null
        return dto.streamingOptions?.get(country).orEmpty()
    }

    /**
     * Matches a TMDB provider name to an API option. "X Amazon Channel" and "X Apple TV Channel"
     * must match that add-on; any other name must match a service without an add-on.
     */
    internal fun matchLink(options: List<StreamingOptionDto>, providerName: String): String? {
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

        return matches
            .filter { it.link?.startsWith("https://") == true }
            .minByOrNull { if (it.type == "subscription" || it.type == "free") 0 else 1 }
            ?.link
    }

    private fun canonical(name: String): String {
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
