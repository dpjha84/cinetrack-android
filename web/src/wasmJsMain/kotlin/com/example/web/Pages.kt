package com.example.web

/** The pages and their addresses, so Back, Forward, reload and shared links all work. */
sealed interface Page {
    val hash: String

    data object Tonight : Page { override val hash = "#/" }
    data object Search : Page { override val hash = "#/search" }
    data object About : Page { override val hash = "#/about" }
    data class Title(val id: String) : Page { override val hash = "#/title/$id" }

    companion object {
        private val titleId = Regex("tmdb_(m|tv)_\\d{1,10}")

        /** Tonight for any address that isn't one of ours. */
        fun of(hash: String): Page = when {
            hash == Search.hash -> Search
            hash == About.hash -> About
            hash.startsWith("#/title/") -> hash.removePrefix("#/title/").takeIf { titleId.matches(it) }?.let { Title(it) } ?: Tonight
            else -> Tonight
        }
    }
}
