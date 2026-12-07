package com.example.util

/**
 * The media languages a user watches in, stored in one string: "all", one code ("de") or several
 * joined with "|" ("hi|en|mr"). The first code is the primary language. Old versions of the app
 * only ever read a single code, so only the primary is synced to them.
 */
object LanguageSelection {
    const val ALL = "all"
    const val SEPARATOR = "|"
    const val MAX_LANGUAGES = 4

    fun parse(stored: String?): List<String> {
        if (stored.isNullOrBlank()) return emptyList()
        return stored.split(SEPARATOR, ",")
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() && it != ALL }
            .distinct()
            .take(MAX_LANGUAGES)
    }

    fun join(codes: List<String>): String {
        val clean = parse(codes.joinToString(SEPARATOR))
        return if (clean.isEmpty()) ALL else clean.joinToString(SEPARATOR)
    }

    /** First selected language, or "all". Used as the text language and wherever one code is needed. */
    fun primary(stored: String?): String = parse(stored).firstOrNull() ?: ALL

    fun isAll(stored: String?): Boolean = parse(stored).isEmpty()

    /** True when the title's original language is one the user chose (or no language is chosen). */
    fun matches(stored: String?, originalLanguage: String?): Boolean {
        val selected = parse(stored)
        if (selected.isEmpty()) return true
        return originalLanguage?.trim()?.lowercase() in selected
    }

    /** Languages worth offering first for a region, before the full list. */
    fun suggestedFor(regionCode: String?): List<String> {
        val device = java.util.Locale.getDefault().language.lowercase()
        val regional = when (regionCode?.uppercase()) {
            "IN" -> listOf("hi", "en", "ta", "te", "ml", "kn", "bn", "mr", "pa", "gu")
            "DE", "AT", "CH" -> listOf("de", "en", "fr")
            "FR" -> listOf("fr", "en")
            "ES" -> listOf("es", "en")
            "IT" -> listOf("it", "en")
            "JP" -> listOf("ja", "en")
            "KR" -> listOf("ko", "en")
            else -> listOf("en")
        }
        return (listOf(device) + regional + listOf("en", "es", "hi", "ja", "ko", "fr", "de", "it")).distinct()
    }
}
