package com.example.util

/**
 * Catalog languages for a fresh install, so a new install in India does not open on a global
 * catalog (unit tested). Used only when the preferences row is first created: people who already use
 * the app keep what they have, a cloud restore replaces it, and "All languages" chosen later stays.
 */
object RegionLanguageDefaults {

    /** Indian languages the app curates; the phone's language is added when it is one of them. */
    private val indianRegional = setOf("ta", "te", "ml", "kn", "bn", "mr", "pa", "gu")

    /**
     * Defaults for [regionCode], or empty when the region has none (the catalog stays global).
     * India: the phone's Indian language first when it has one, then Hindi and English.
     */
    fun defaultsFor(regionCode: String?, deviceLanguage: String?): List<String> {
        if (!regionCode.equals("IN", ignoreCase = true)) return emptyList()
        val device = deviceLanguage?.trim()?.lowercase()?.substringBefore('-')
        val first = listOfNotNull(device?.takeIf { it in indianRegional })
        return (first + listOf("hi", "en")).distinct().take(LanguageSelection.MAX_LANGUAGES)
    }
}
