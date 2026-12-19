package com.example.util

import com.example.data.remote.tmdb.TmdbVideoDto

/** Which of a title's videos to play as its trailer (unit tested). Shared by the Trailers tab and the title page. */
object TrailerPick {

    fun isTeaser(video: TmdbVideoDto): Boolean = video.type.equals("Teaser", ignoreCase = true)

    /** Languages to ask TMDB for; "null" covers videos with no language set. */
    fun languagesToAsk(preferredLanguage: String?, originalLanguage: String?): String = listOfNotNull(
        primary(preferredLanguage),
        primary(originalLanguage),
        "en",
        "null"
    ).distinct().joinToString(",")

    /**
     * YouTube trailers and teasers only, best first: trailers before teasers, official before fan
     * uploads, then the person's language, the title's own language and English. Clips,
     * featurettes and behind-the-scenes videos are left out.
     */
    fun ranked(videos: List<TmdbVideoDto>, preferredLanguage: String?, originalLanguage: String?): List<TmdbVideoDto> {
        val preferred = primary(preferredLanguage)
        val original = primary(originalLanguage)
        return videos.filter {
            it.site.equals("YouTube", ignoreCase = true) &&
                it.key.isNotBlank() &&
                (it.type.equals("Trailer", ignoreCase = true) || isTeaser(it))
        }.sortedWith(
            compareBy<TmdbVideoDto>(
                { if (isTeaser(it)) 1 else 0 },
                { if (it.official != false) 0 else 1 },
                {
                    when (it.iso6391?.lowercase()) {
                        null -> 3
                        preferred -> 0
                        original -> 1
                        "en" -> 2
                        else -> 3
                    }
                }
            ).thenByDescending { it.size ?: 0 }
                .thenByDescending { it.publishedAt.orEmpty() }
        )
    }

    private fun primary(language: String?): String? =
        language?.substringBefore('|')?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "all" }
}
