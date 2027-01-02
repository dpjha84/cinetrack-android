package com.example.ui.screens

import com.example.data.local.MediaEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.UserPreferencesEntity
import com.example.data.model.MultiSearchCategory
import com.example.data.model.SearchCounts
import com.example.data.model.TmdbSearchResultItem
import kotlinx.coroutines.flow.StateFlow

enum class TopRatedTab(val label: String) {
    MOVIES("Top Rated Movies"),
    TV_SERIES("Top Rated Series")
}

/** What [SearchScreen] shows and can do. Each version of the app brings its own. */
interface SearchModel {
    val multiSearchQuery: StateFlow<String>
    val selectedSearchGenre: StateFlow<String?>
    val selectedSearchCategory: StateFlow<MultiSearchCategory>
    val filteredMultiSearchResults: StateFlow<List<TmdbSearchResultItem>>
    val searchCounts: StateFlow<SearchCounts>
    val isMultiSearching: StateFlow<Boolean>
    val searchChipOrder: StateFlow<List<MultiSearchCategory>>
    val searchHistory: StateFlow<List<SearchHistoryEntity>>
    val isOffline: StateFlow<Boolean>
    val isTmdbConfigured: StateFlow<Boolean>
    val userPreferences: StateFlow<UserPreferencesEntity>
    val effectiveRegionCode: StateFlow<String>
    val allMedia: StateFlow<List<MediaEntity>>
    val selectedTopRatedTab: StateFlow<TopRatedTab>
    val currentTopRatedList: StateFlow<List<MediaEntity>>
    val isTopRatedLoading: StateFlow<Boolean>

    fun setMultiSearchQuery(query: String)
    fun submitMultiSearch(query: String)
    fun setMultiSearchCategory(category: MultiSearchCategory)
    fun selectSearchGenre(genre: String)
    fun clearSearchGenre()
    fun openRecentSearch(entry: SearchHistoryEntity)
    fun deleteRecentSearch(entry: SearchHistoryEntity)
    fun clearAllSearchHistory()
    fun setTopRatedTab(tab: TopRatedTab)
    fun openMediaFromSearch(entity: MediaEntity)
    fun openSearchResult(media: MediaEntity)
    fun openSearchResult(person: TmdbSearchResultItem.Person)
    fun toggleWatchlistQuick(entity: MediaEntity)
    fun saveLocalization(regionCode: String, autoDetect: Boolean, languageCode: String, filterOnly: Boolean, tmdbKey: String)
}
