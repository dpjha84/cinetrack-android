package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.Locale

/**
 * Best effort one tap: opens the provider's title link when [DirectStreamingLinks] has one.
 * Otherwise opens the title's TMDB "where to watch" page, which carries the JustWatch links.
 * Provider URLs are never guessed, scraped or forced into an app.
 */
object WatchProviderLauncher {

    private const val TAG = "WatchProviderLauncher"
    private val tmdbMediaId = Regex("""^tmdb_(m|tv)_(\d+)$""")

    private val scope = MainScope()
    private var pending: Job? = null

    private suspend fun appCheckToken(): String? = withTimeoutOrNull(3_000) {
        runCatching { Firebase.appCheck.getAppCheckToken(false).await().token }.getOrNull()
    }

    fun launchProvider(
        context: Context,
        providerName: String,
        mediaId: String,
        title: String,
        releaseYear: Int = 0,
        webLink: String? = null,
        regionCode: String = "US",
        seasonNumber: Int? = null,
        episodeNumber: Int? = null
    ) {
        if (pending?.isActive == true) return // ignore repeat taps during a lookup
        val appContext = context.applicationContext
        pending = scope.launch {
            val direct = DirectStreamingLinks.find(
                apiKey = BuildConfig.STREAMING_API_KEY,
                mediaId = mediaId,
                regionCode = regionCode,
                providerName = providerName,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNumber,
                proxyUrl = BuildConfig.STREAMING_PROXY_URL,
                appCheckToken = ::appCheckToken
            )
            if (direct != null && open(appContext, direct.url)) {
                Log.d(TAG, "route=direct exact=${direct.exact} provider=$providerName url=${direct.url}")
                if (!direct.exact) {
                    Toast.makeText(
                        appContext,
                        "Choose Season $seasonNumber, Episode $episodeNumber in $providerName",
                        Toast.LENGTH_LONG
                    ).show()
                }
                return@launch
            }

            val watchPage = resolveWatchPageUrl(mediaId, webLink, regionCode)
            val url = watchPage ?: buildGoogleWatchSearchUrl(providerName, title, releaseYear)
            Log.d(TAG, "route=fallback provider=$providerName mediaId=$mediaId url=$url")
            if (!open(appContext, url)) {
                Toast.makeText(appContext, "No browser available to open this page", Toast.LENGTH_SHORT).show()
            } else if (watchPage != null && providerName.isNotBlank()) {
                Toast.makeText(appContext, "Choose $providerName on this page to watch", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun open(context: Context, url: String): Boolean = try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (e: Exception) {
        Log.w(TAG, "Unable to open $url", e)
        false
    }

    /**
     * Prefers the link TMDB returned. Before live data has loaded, builds the same page URL
     * from the TMDB id. Returns null for titles without a TMDB id.
     */
    internal fun resolveWatchPageUrl(mediaId: String, webLink: String?, regionCode: String): String? {
        val apiLink = webLink?.trim()
        if (apiLink != null && apiLink.startsWith("https://www.themoviedb.org/")) return apiLink

        val match = tmdbMediaId.find(mediaId.trim()) ?: return null
        val (kind, id) = match.destructured
        val path = if (kind == "m") "movie" else "tv"
        val region = regionCode.trim().uppercase(Locale.ROOT)
        val locale = if (region.length == 2) "?locale=$region" else ""
        return "https://www.themoviedb.org/$path/$id/watch$locale"
    }

    internal fun buildGoogleWatchSearchUrl(
        providerName: String,
        title: String,
        releaseYear: Int = 0
    ): String {
        val year = if (releaseYear > 1900) " $releaseYear" else ""
        val provider = if (providerName.isNotBlank()) " on ${providerName.trim()}" else ""
        val query = "watch ${title.trim()}$year$provider"
        return "https://www.google.com/search?q=" + URLEncoder.encode(query, "UTF-8")
    }
}
