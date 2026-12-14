package com.example.data.remote.tmdb

import com.example.data.model.TmdbCatalog

/**
 * The language option for Indian languages picks which films are shown (their original
 * language). Titles and descriptions stay in English, so they are always readable.
 * Languages TMDB has no translations for also get English text. Others ask TMDB for translated text.
 */
object TmdbTextLanguage {
    private val indianLanguages = setOf("hi", "ta", "te", "ml", "kn", "bn", "mr", "pa", "gu", "or", "as")

    /** TMDB languages it has no translated titles or descriptions for; asking for them returns blanks. */
    private val untranslated: Set<String> by lazy {
        TmdbCatalog.languages.map { it.first }.filterNot { it in TmdbCatalog.translatedLanguages }.toSet()
    }

    fun forRequest(code: String?): String? {
        if (code == null) return null
        val first = code.substringBefore('|').trim()
        val base = first.substringBefore('-').lowercase()
        return if (base in indianLanguages || base in untranslated) "en" else first
    }
}
