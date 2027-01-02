package com.example.data.model

enum class MediaType(val label: String) {
    MOVIE("Movie"),
    TV_SHOW("TV Show")
}

enum class WatchStatus(val label: String) {
    NONE("Not tracked"),
    PLAN_TO_WATCH("Watchlist"),
    WATCHING("Watching"),
    COMPLETED("Completed"),
    ON_HOLD("On Hold"),
    DROPPED("Dropped")
}

enum class HomeCatalogSection(val feedTag: String, val displayPrefix: String) {
    POPULAR("POPULAR", "Popular"),
    NOW_PLAYING("NOW_PLAYING", "In cinemas"),
    UPCOMING("UPCOMING", "Upcoming"),
    POPULAR_PEOPLE("POPULAR_PEOPLE", "Popular People");

    fun formattedTitle(regionName: String, selectedType: MediaType?): String {
        if (this == POPULAR_PEOPLE) {
            return when (selectedType) {
                MediaType.MOVIE -> "Popular People in Movies"
                MediaType.TV_SHOW -> "Popular People in Shows"
                null -> "Popular People"
            }
        }
        // Movies here are in the country's cinemas; series are ones with new episodes streaming there.
        if (this == NOW_PLAYING) {
            return when (selectedType) {
                MediaType.MOVIE -> "In cinemas in $regionName"
                MediaType.TV_SHOW -> "New episodes in $regionName"
                null -> "In cinemas & new episodes"
            }
        }
        return when (selectedType) {
            MediaType.MOVIE -> "$displayPrefix Movies in $regionName"
            MediaType.TV_SHOW -> "$displayPrefix Shows in $regionName"
            null -> "$displayPrefix in $regionName"
        }
    }
}
