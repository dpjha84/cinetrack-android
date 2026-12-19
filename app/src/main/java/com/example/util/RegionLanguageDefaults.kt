package com.example.util

/**
 * Catalog languages for a country, so the catalog opens on what people there watch rather than a
 * global one (unit tested). Used when the preferences row is first created (people who already use
 * the app keep what they have, a cloud restore replaces it) and whenever the user picks another
 * country in Region & language, where they can still edit the list.
 *
 * Rules: the phone's language goes first when it is one of the country's languages; then the
 * country's main languages; then English where it isn't one of them. A country not listed gets the
 * phone's language, then English. At most [LanguageSelection.MAX_LANGUAGES].
 */
object RegionLanguageDefaults {

    /** Indian languages the app curates; the phone's language is added when it is one of them. */
    private val indianRegional = setOf("ta", "te", "ml", "kn", "bn", "mr", "pa", "gu")

    private val spanishLatinAmerica = setOf(
        "MX", "AR", "CO", "CL", "PE", "VE", "EC", "UY", "PY", "BO", "CR", "GT", "HN", "NI", "PA", "SV", "DO", "CU"
    )

    private val arabicCountries = setOf(
        "SA", "AE", "EG", "QA", "KW", "BH", "OM", "JO", "LB", "IQ", "LY", "SY", "YE", "PS", "SD"
    )

    /**
     * Main catalog languages per country, most watched first (English added after, where missing).
     * TMDB codes: "cn" is Cantonese, "zh" Mandarin, "no" Norwegian, "tl" Filipino.
     */
    private fun countryLanguages(region: String): List<String>? = when (region) {
        "CA" -> listOf("en", "fr")
        "US", "GB", "AU", "NZ", "IE" -> listOf("en")
        "BE" -> listOf("nl", "fr")
        "CH" -> listOf("de", "fr", "it")
        "FR" -> listOf("fr")
        "DE", "AT" -> listOf("de")
        "IT" -> listOf("it")
        "ES" -> listOf("es")
        "PT", "BR" -> listOf("pt")
        "JP" -> listOf("ja")
        "KR" -> listOf("ko")
        in spanishLatinAmerica -> listOf("es")
        // Europe
        "LU" -> listOf("fr", "de")
        "NL" -> listOf("nl")
        "PL" -> listOf("pl")
        "RO" -> listOf("ro")
        "MD" -> listOf("ro", "ru")
        "SE" -> listOf("sv")
        "NO" -> listOf("no")
        "DK" -> listOf("da")
        "FI" -> listOf("fi")
        "IS" -> listOf("is")
        "CZ" -> listOf("cs")
        "SK" -> listOf("sk", "cs")
        "HU" -> listOf("hu")
        "GR", "CY" -> listOf("el")
        "TR" -> listOf("tr")
        "BG" -> listOf("bg")
        "RS", "ME" -> listOf("sr")
        "HR" -> listOf("hr")
        "SI" -> listOf("sl")
        "BA" -> listOf("bs", "hr", "sr")
        "UA" -> listOf("uk")
        "RU", "BY", "KZ" -> listOf("ru")
        "LT" -> listOf("lt")
        "LV" -> listOf("lv")
        "EE" -> listOf("et")
        // Middle East and North Africa
        "IL" -> listOf("he")
        in arabicCountries -> listOf("ar")
        "MA", "DZ", "TN" -> listOf("ar", "fr")
        "IR" -> listOf("fa")
        // South Asia: Indian films and shows are widely watched next door.
        "PK" -> listOf("ur", "hi")
        "BD" -> listOf("bn", "hi")
        "NP" -> listOf("ne", "hi")
        "LK" -> listOf("si", "ta")
        // East and South-East Asia
        "CN", "TW" -> listOf("zh")
        "HK", "MO" -> listOf("cn", "zh")
        "TH" -> listOf("th")
        "VN" -> listOf("vi")
        "ID" -> listOf("id")
        "MY" -> listOf("ms", "zh")
        "SG" -> listOf("en", "zh")
        "PH" -> listOf("tl", "en")
        // Africa (English-speaking countries just get English)
        "ZA", "NG", "GH", "UG", "ZW", "ZM" -> listOf("en")
        "KE", "TZ" -> listOf("en", "sw")
        "SN", "CI", "CM" -> listOf("fr")
        else -> null
    }

    fun defaultsFor(regionCode: String?, deviceLanguage: String?): List<String> {
        val region = regionCode?.trim()?.uppercase().orEmpty()
        val device = com.example.data.model.RegionalDefaults.normalizeLanguageCode(deviceLanguage)
        if (region == "IN") {
            // India: the phone's Indian language first when it has one, then Hindi and English.
            val first = listOfNotNull(device?.takeIf { it in indianRegional })
            return (first + listOf("hi", "en")).distinct().take(LanguageSelection.MAX_LANGUAGES)
        }
        if (region.isBlank()) return emptyList()
        val country = countryLanguages(region)
            ?: return listOfNotNull(device, "en").distinct().take(LanguageSelection.MAX_LANGUAGES)
        val first = listOfNotNull(device?.takeIf { it in country })
        return (first + country + "en").distinct().take(LanguageSelection.MAX_LANGUAGES)
    }
}
