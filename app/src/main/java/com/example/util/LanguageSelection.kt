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

    /**
     * How many languages are set, for analytics: "default_2" while they are what the app fills in for
     * the country ([defaults]), "chosen_2" once they differ. "chosen_0" is every language.
     */
    fun analyticsValue(stored: String?, defaults: List<String>): String {
        val selected = parse(stored)
        return (if (selected == parse(defaults.joinToString(SEPARATOR))) "default_" else "chosen_") + selected.size
    }

    /** True when the title's original language is one the user chose (or no language is chosen). */
    fun matches(stored: String?, originalLanguage: String?): Boolean {
        val selected = parse(stored)
        if (selected.isEmpty()) return true
        return originalLanguage?.trim()?.lowercase() in selected
    }

    /** The language buttons on the apps page: the chosen ones, then the region's own, [atLeast] in all. */
    fun quickChoices(selected: List<String>, regionCode: String?, atLeast: Int = 4): List<String> =
        (selected + suggestedFor(regionCode)).distinct().take(maxOf(atLeast, selected.size))

    /** Languages worth offering first for a region, before the full list. */
    fun suggestedFor(regionCode: String?): List<String> {
        val device = com.example.data.model.RegionalDefaults.normalizeLanguageCode(com.example.data.model.RegionalDefaults.deviceLocale().language)
        val regional = when (regionCode?.uppercase()) {
            "IN" -> listOf("hi", "en", "ta", "te", "ml", "kn", "bn", "mr", "pa", "gu")
            "DE", "AT" -> listOf("de", "en")
            "CH" -> listOf("de", "fr", "it", "en")
            "FR", "MC" -> listOf("fr", "en")
            "BE" -> listOf("nl", "fr", "en")
            "CA" -> listOf("en", "fr")
            "ES" -> listOf("es", "ca", "en")
            "MX", "AR", "CO", "CL", "PE", "VE", "EC", "UY", "PY", "BO", "CR", "GT", "HN", "NI", "PA", "SV", "DO", "CU" -> listOf("es", "en")
            "BR", "PT", "AO", "MZ", "CV" -> listOf("pt", "en")
            "IT", "SM", "VA" -> listOf("it", "en")
            "NL" -> listOf("nl", "en")
            "JP" -> listOf("ja", "en")
            "KR" -> listOf("ko", "en")
            "TW" -> listOf("zh", "en")
            "HK" -> listOf("cn", "zh", "en")
            "SG", "MY" -> listOf("en", "zh", "ms", "ta")
            "ID" -> listOf("id", "en")
            "TH" -> listOf("th", "en")
            "PH" -> listOf("tl", "en")
            "PK" -> listOf("ur", "pa", "en", "hi")
            "TR" -> listOf("tr", "en")
            "RU", "BY" -> listOf("ru", "en")
            "UA" -> listOf("uk", "ru", "en")
            "PL" -> listOf("pl", "en")
            "SE" -> listOf("sv", "en")
            "NO" -> listOf("no", "en")
            "DK" -> listOf("da", "en")
            "FI" -> listOf("fi", "sv", "en")
            "GR", "CY" -> listOf("el", "en")
            "IL" -> listOf("he", "en")
            "AE", "SA", "EG", "QA", "KW", "BH", "OM", "JO", "LB", "IQ", "MA", "DZ", "TN", "LY", "YE", "PS" -> listOf("ar", "en")
            else -> listOf("en")
        }
        return (listOfNotNull(device) + regional + listOf("en", "es", "hi", "ja", "ko", "fr", "de", "it")).distinct()
    }
}