package com.example.data.remote.tmdb

/**
 * The language option for Indian languages picks which films are shown (their original
 * language). Titles and descriptions stay in English, so they are always readable.
 * Other languages still ask TMDB for translated text.
 */
object TmdbTextLanguage {
    private val indianLanguages = setOf("hi", "ta", "te", "ml", "kn", "bn", "mr", "pa", "gu", "or", "as")

    fun forRequest(code: String?): String? {
        if (code == null) return null
        val first = code.substringBefore('|').trim()
        val base = first.substringBefore('-').lowercase()
        return if (base in indianLanguages) "en" else first
    }
}
