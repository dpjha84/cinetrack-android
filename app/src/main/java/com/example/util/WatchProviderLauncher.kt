package com.example.util

import com.example.R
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.Locale

/**
 * Best effort one tap: opens the provider's title link when [DirectStreamingLinks] has one.
 * Otherwise opens the title's TMDB "where to watch" page, which carries the JustWatch links.
 * A TV never gets the web page: there the provider's installed app opens instead.
 * Provider URLs are never guessed, scraped or forced into an app.
 */
object WatchProviderLauncher {

    private const val TAG = "WatchProviderLauncher"
    private val tmdbMediaId = Regex("""^tmdb_(m|tv)_(\d+)$""")

    private val scope = MainScope()
    private var pending: Job? = null

    private val _opening = MutableStateFlow<String?>(null)

    /** Set from a tap until the provider app or page is opening; holds the provider's name. */
    val opening: StateFlow<String?> = _opening.asStateFlow()

    /** Long enough for the other app to cover this one, so the screen never looks idle. */
    private const val HANDOVER_MS = 1_500L

    /** Stops a lookup the user no longer wants. Nothing is opened. */
    fun cancel() {
        pending?.cancel()
        _opening.value = null
    }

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
        _opening.value = providerName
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
            ensureActive() // the user may have cancelled while we were looking
            if (direct != null && open(appContext, direct.url)) {
                OpenedInApp.save(appContext, mediaId)
                Log.d(TAG, "route=direct exact=${direct.exact} provider=$providerName url=${direct.url}")
                if (!direct.exact) {
                    Toast.makeText(
                        appContext,
                        appContext.getString(R.string.toast_choose_episode_in_app, seasonNumber, episodeNumber, providerName),
                        Toast.LENGTH_LONG
                    ).show()
                } else if (Television.isTelevision(appContext) && Television.isSameService("Prime Video", providerName)) {
                    // Seen on a Sony TV: Prime Video takes the link but may stay on its start page.
                    Toast.makeText(appContext, appContext.getString(R.string.toast_find_title_in_app, title, providerName), Toast.LENGTH_LONG).show()
                }
                delay(HANDOVER_MS)
                return@launch
            }

            if (Television.isTelevision(appContext)) {
                val opened = Television.openProviderApp(appContext, providerName)
                if (opened) OpenedInApp.save(appContext, mediaId)
                val message = if (opened) R.string.toast_find_title_in_app else R.string.toast_app_not_on_tv
                Toast.makeText(appContext, appContext.getString(message, title, providerName), Toast.LENGTH_LONG).show()
                delay(HANDOVER_MS)
                return@launch
            }

            val watchPage = resolveWatchPageUrl(mediaId, webLink, regionCode)
            val url = watchPage ?: buildGoogleWatchSearchUrl(providerName, title, releaseYear)
            Log.d(TAG, "route=fallback provider=$providerName mediaId=$mediaId url=$url")
            val opened = open(appContext, url)
            if (opened) OpenedInApp.save(appContext, mediaId)
            if (!opened) {
                Toast.makeText(appContext, R.string.toast_no_browser, Toast.LENGTH_SHORT).show()
            } else if (watchPage != null && providerName.isNotBlank()) {
                Toast.makeText(appContext, appContext.getString(R.string.toast_choose_app_on_page, providerName), Toast.LENGTH_LONG).show()
            }
            delay(HANDOVER_MS)
        }.also { job ->
            // Only the latest tap may clear the spinner.
            job.invokeOnCompletion { if (pending === job) _opening.value = null }
        }
    }

    private fun open(context: Context, url: String): Boolean =
        Television.start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })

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
