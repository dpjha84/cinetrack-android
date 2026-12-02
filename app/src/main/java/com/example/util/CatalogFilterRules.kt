package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.MediaType

/** Filtering used by every "See all" grid, so new criteria (rating, year) are added in one place. */
object CatalogFilterRules {

    fun apply(
        items: List<MediaEntity>,
        type: MediaType? = null,
        genre: String? = null,
        language: String? = null,
        appId: String? = null,
        appsByItem: Map<String, Set<String>> = emptyMap()
    ): List<MediaEntity> = items.filter { m ->
        (type == null || m.getMediaTypeEnum() == type) &&
            (genre == null || m.getGenreList().any { it.equals(genre, ignoreCase = true) }) &&
            (language == null || m.originalLanguage.equals(language, ignoreCase = true)) &&
            (appId == null || appsByItem[m.id]?.contains(appId) == true)
    }

    /** Language codes present in the list, most common first. */
    fun languagesIn(items: List<MediaEntity>): List<String> =
        items.map { it.originalLanguage.trim().lowercase() }
            .filter { it.isNotBlank() }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .map { it.key }

    /** Genres present in the list, most common first. */
    fun genresIn(items: List<MediaEntity>): List<String> =
        items.flatMap { it.getGenreList() }
            .filter { it.isNotBlank() }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .map { it.key }
}
