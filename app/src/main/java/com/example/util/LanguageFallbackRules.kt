package com.example.util

import com.example.data.local.MediaEntity

/**
 * When an app has few titles in the user's languages, the row keeps those first and then adds
 * titles in other languages, and says so, instead of silently swapping to every language
 * (unit tested). TMDB is the only catalog source, so some languages are thin; the app must not
 * look like it hides titles.
 */
object LanguageFallbackRules {

    /** Fewer titles than this in the user's languages and the row tops up with other languages. */
    const val MIN_IN_LANGUAGE = 8
    const val MAX_ITEMS = 80

    data class Mix(
        val items: List<MediaEntity>,
        /** How many leading [items] are in the user's languages. */
        val inLanguageCount: Int,
        /** True when titles in other languages were added after them. */
        val includesOtherLanguages: Boolean
    )

    /** [inLanguage] is null when no language filter applies. Titles without a poster are dropped. */
    fun mix(inLanguage: List<MediaEntity>?, anyLanguage: () -> List<MediaEntity>): Mix {
        fun clean(list: List<MediaEntity>) = list.filter { !it.posterUrl.isNullOrBlank() }.distinctBy { it.id }
        if (inLanguage == null) {
            val all = clean(anyLanguage()).take(MAX_ITEMS)
            return Mix(all, inLanguageCount = all.size, includesOtherLanguages = false)
        }
        val mine = clean(inLanguage).take(MAX_ITEMS)
        if (mine.size >= MIN_IN_LANGUAGE) return Mix(mine, mine.size, includesOtherLanguages = false)
        val ids = mine.map { it.id }.toHashSet()
        val others = clean(anyLanguage()).filter { it.id !in ids }
        val items = (mine + others).take(MAX_ITEMS)
        return Mix(items, inLanguageCount = mine.size, includesOtherLanguages = others.isNotEmpty())
    }
}
