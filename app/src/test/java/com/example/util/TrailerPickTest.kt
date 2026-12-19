package com.example.util

import com.example.data.remote.tmdb.TmdbVideoDto
import org.junit.Assert.assertEquals
import org.junit.Test

class TrailerPickTest {
    private fun video(
        key: String, type: String = "Trailer", lang: String? = "en", official: Boolean? = true,
        site: String = "YouTube", size: Int = 1080, published: String = "2026-01-01"
    ) = TmdbVideoDto(key = key, name = key, site = site, size = size, type = type, official = official, iso6391 = lang, publishedAt = published)

    private fun keys(vararg videos: TmdbVideoDto, lang: String? = "hi", original: String? = "ta") =
        TrailerPick.ranked(videos.toList(), lang, original).map { it.key }

    @Test fun clipsAndOtherSitesAreLeftOut() {
        assertEquals(
            listOf("a"),
            keys(video("clip", type = "Clip"), video("bts", type = "Behind the Scenes"), video("f", type = "Featurette"),
                video("v", site = "Vimeo"), video(" "), video("a"))
        )
    }

    @Test fun anyTrailerComesBeforeATeaser() {
        assertEquals(listOf("trailer", "teaser"), keys(video("teaser", type = "Teaser", lang = "hi"), video("trailer", lang = "fr", official = false)))
    }

    @Test fun officialComesBeforeAFanUpload() {
        assertEquals(listOf("official", "fan"), keys(video("fan", lang = "hi", official = false), video("official", lang = "en")))
    }

    @Test fun ownLanguageThenOriginalThenEnglish() {
        assertEquals(listOf("hi", "ta", "en", "fr"), keys(video("fr", lang = "fr"), video("en"), video("ta", lang = "ta"), video("hi", lang = "hi")))
    }

    @Test fun theFirstOfSeveralLanguagesCounts() {
        assertEquals(listOf("te", "en"), keys(video("en"), video("te", lang = "te"), lang = "te|hi|en"))
    }

    @Test fun sharperThenNewerWins() {
        assertEquals(
            listOf("new", "old", "small"),
            keys(video("small", size = 480, published = "2026-09-09"), video("old", published = "2025-01-01"), video("new"))
        )
    }

    @Test fun languagesToAskHaveNoRepeats() {
        assertEquals("hi,en,null", TrailerPick.languagesToAsk("hi|en", "hi"))
        assertEquals("en,null", TrailerPick.languagesToAsk("all", null))
    }
}
