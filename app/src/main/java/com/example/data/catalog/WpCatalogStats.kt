package com.example.data.catalog

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Counts of titles shown per source, for the test panel ("x% from the WatchPilot catalog"). */
data class WpSurfaceCounts(
    val wpItems: Int = 0,          // titles served from the WatchPilot catalog
    val tmdbItems: Int = 0,        // titles in other languages, from TMDB
    val fallbackItems: Int = 0,    // switched-language titles that came from TMDB because of fallback
    val missingItems: Int = 0,     // switched-language titles left out: not in the WatchPilot catalog
    val wpRequests: Int = 0,       // requests answered without calling TMDB
    val tmdbRequests: Int = 0,
)

data class WpMiss(val surface: WpSurface, val what: String)

data class WpStats(
    val bySurface: Map<WpSurface, WpSurfaceCounts> = emptyMap(),
    val recentMisses: List<WpMiss> = emptyList(),
) {
    val total: WpSurfaceCounts get() = bySurface.values.fold(WpSurfaceCounts()) { a, b ->
        WpSurfaceCounts(a.wpItems + b.wpItems, a.tmdbItems + b.tmdbItems, a.fallbackItems + b.fallbackItems,
            a.missingItems + b.missingItems, a.wpRequests + b.wpRequests, a.tmdbRequests + b.tmdbRequests)
    }
}

object WpCatalogStats {
    private val _stats = MutableStateFlow(WpStats())
    val stats: StateFlow<WpStats> = _stats

    fun record(
        surface: WpSurface,
        wp: Int = 0, tmdb: Int = 0, fallback: Int = 0, missing: Int = 0,
        wpRequest: Boolean = false, tmdbRequest: Boolean = false,
        misses: List<String> = emptyList(),
    ) {
        _stats.update { s ->
            val c = s.bySurface[surface] ?: WpSurfaceCounts()
            val n = c.copy(
                wpItems = c.wpItems + wp, tmdbItems = c.tmdbItems + tmdb, fallbackItems = c.fallbackItems + fallback,
                missingItems = c.missingItems + missing,
                wpRequests = c.wpRequests + if (wpRequest) 1 else 0, tmdbRequests = c.tmdbRequests + if (tmdbRequest) 1 else 0,
            )
            s.copy(
                bySurface = s.bySurface + (surface to n),
                recentMisses = (misses.map { WpMiss(surface, it) } + s.recentMisses).distinct().take(60),
            )
        }
    }

    fun reset() { _stats.value = WpStats() }
}
