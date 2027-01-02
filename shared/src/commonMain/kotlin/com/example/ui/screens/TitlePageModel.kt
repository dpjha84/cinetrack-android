package com.example.ui.screens

import com.example.data.local.MediaEntity
import com.example.data.local.UserPreferencesEntity
import com.example.data.model.CastMemberItem
import com.example.data.model.MonetizationState
import com.example.data.model.SeasonItem
import com.example.data.model.TitleImages
import com.example.data.model.TitleReview
import com.example.data.model.TvWatchStatus
import com.example.data.model.WatchProvidersInfo
import com.example.data.model.WatchStatus
import com.example.data.remote.tmdb.TmdbVideoDto
import kotlinx.coroutines.flow.StateFlow

/** What the title page shows and can change. Each version of the app brings its own. */
interface TitlePageModel {
    val activeWatchProviders: StateFlow<WatchProvidersInfo?>
    val isLoadingWatchProviders: StateFlow<Boolean>
    val currentMediaCast: StateFlow<List<CastMemberItem>>
    val currentTitleTrailer: StateFlow<TmdbVideoDto?>
    val currentTvSeasons: StateFlow<List<SeasonItem>>
    val isLoadingSeasons: StateFlow<Boolean>
    val userPreferences: StateFlow<UserPreferencesEntity>
    val monetizationState: StateFlow<MonetizationState>
    val titleReviews: StateFlow<Map<String, List<TitleReview>>>
    val similarTitles: StateFlow<Map<String, List<MediaEntity>>>
    val titleImages: StateFlow<Map<String, TitleImages>>

    fun updateStatus(id: String, status: WatchStatus)
    fun toggleFavorite(id: String, current: Boolean)
    fun updateRatingAndReview(id: String, rating: Float, review: String)
    fun setCustomWatchlist(id: String, watchlist: String?)
    fun setWatchedEpisodes(id: String, episodes: Int)
    fun incrementEpisode(id: String)
    fun setSeasonWatchStatus(media: MediaEntity, seasonNumber: Int, status: TvWatchStatus)
    fun loadSeasonsForMedia(media: MediaEntity)
    fun openSeasonDetail(media: MediaEntity, season: SeasonItem)
    fun openCastMember(member: CastMemberItem)
    fun openMediaFromDetail(entity: MediaEntity)
    fun openStreamingApps(source: String)
    fun loadTitleExtras(media: MediaEntity)
    fun loadTitleImages(media: MediaEntity)
    /** False, after asking them to sign in, for someone who has to first. */
    fun requireAccount(reason: String): Boolean
}

/** A title, or one episode of it, on a streaming app. An empty [providerName] means a search of the web. */
data class StreamingLink(
    val providerName: String,
    val mediaId: String,
    val title: String,
    val releaseYear: Int,
    val regionCode: String,
    val webLink: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null
)

/** What leaves the title page for another app or website, which each platform does its own way. */
interface TitlePageActions {
    /** Whether [open] can go to one episode; if not, the page doesn't ask which. */
    val opensEpisodes: Boolean get() = true
    fun open(link: StreamingLink)
    fun playTrailer(media: MediaEntity, videoKey: String)
    fun reportProblem(problem: String, media: MediaEntity, regionCode: String, shownProviders: String)
}
