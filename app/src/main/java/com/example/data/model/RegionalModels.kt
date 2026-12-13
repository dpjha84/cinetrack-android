package com.example.data.model

import java.util.Locale

data class RegionOption(
    val code: String,
    val name: String,
    val flag: String
)

data class LanguageOption(
    val code: String,
    val name: String,
    val nativeName: String,
    val flag: String
)

object RegionalDefaults {
    private val featuredRegions = listOf(
        RegionOption("US", "United States", "🇺🇸"),
        RegionOption("GB", "United Kingdom", "🇬🇧"),
        RegionOption("IN", "India", "🇮🇳"),
        RegionOption("JP", "Japan", "🇯🇵"),
        RegionOption("KR", "South Korea", "🇰🇷"),
        RegionOption("FR", "France", "🇫🇷"),
        RegionOption("DE", "Germany", "🇩🇪"),
        RegionOption("ES", "Spain", "🇪🇸"),
        RegionOption("CA", "Canada", "🇨🇦"),
        RegionOption("AU", "Australia", "🇦🇺"),
        RegionOption("BR", "Brazil", "🇧🇷"),
        RegionOption("MX", "Mexico", "🇲🇽"),
        RegionOption("IT", "Italy", "🇮🇹")
    )

    /** Countries TMDB has where-to-watch (JustWatch) data for, beyond [featuredRegions]. */
    private val watchProviderCountryCodes = listOf(
        "AD", "AE", "AG", "AL", "AO", "AR", "AT", "AZ", "BA", "BB", "BE", "BF", "BG", "BH", "BM",
        "BO", "BS", "BY", "BZ", "CD", "CH", "CI", "CL", "CM", "CO", "CR", "CU", "CV", "CY", "CZ",
        "DK", "DO", "DZ", "EC", "EE", "EG", "FI", "FJ", "GF", "GG", "GH", "GI", "GQ", "GR", "GT",
        "GY", "HK", "HN", "HR", "HU", "ID", "IE", "IL", "IQ", "IS", "JM", "JO", "KE", "KW", "LB",
        "LC", "LI", "LT", "LU", "LV", "LY", "MA", "MC", "MD", "ME", "MG", "MK", "ML", "MT", "MU",
        "MW", "MY", "MZ", "NE", "NG", "NI", "NL", "NO", "NZ", "OM", "PA", "PE", "PF", "PG", "PH",
        "PK", "PL", "PS", "PT", "PY", "QA", "RO", "RS", "RU", "SA", "SC", "SE", "SG", "SI", "SK",
        "SM", "SN", "SV", "TC", "TD", "TH", "TN", "TR", "TT", "TW", "TZ", "UA", "UG", "UY", "VA",
        "VE", "YE", "ZA", "ZM", "ZW"
    )

    val globalRegion = RegionOption("GLOBAL", "Worldwide / Global", "🌐")

    val supportedRegions: List<RegionOption> =
        featuredRegions +
            watchProviderCountryCodes.map { code ->
                RegionOption(code, Locale("", code).getDisplayCountry(Locale.ENGLISH).ifBlank { code }, flagFor(code))
            } +
            globalRegion

    /** Flag emoji for a two-letter country code (regional indicator pair); a globe otherwise. */
    fun flagFor(code: String): String {
        val clean = code.trim().uppercase()
        if (clean.length != 2 || !clean.all { it in 'A'..'Z' }) return "🌐"
        return clean.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")
    }

    /**
     * Countries for the picker, A to Z, matching [query] by name (accents ignored) or by code.
     * Worldwide stays last.
     */
    fun searchRegions(query: String): List<RegionOption> {
        val needle = foldForSearch(query)
        val countries = supportedRegions.filter { it.code != globalRegion.code }.sortedBy { foldForSearch(it.name) }
        val all = countries + globalRegion
        if (needle.isEmpty()) return all
        return all.filter { foldForSearch(it.name).contains(needle) || it.code.equals(query.trim(), ignoreCase = true) }
    }

    private fun foldForSearch(text: String): String =
        java.text.Normalizer.normalize(text.trim(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT)

    val supportedLanguages = listOf(
        LanguageOption("all", "All Languages", "All", "🌐"),
        LanguageOption("en", "English", "English", "🇺🇸"),
        LanguageOption("ja", "Japanese", "日本語", "🇯🇵"),
        LanguageOption("ko", "Korean", "한국어", "🇰🇷"),
        LanguageOption("es", "Spanish", "Español", "🇪🇸"),
        LanguageOption("hi", "Hindi", "हिन्दी", "🇮🇳"),
        LanguageOption("ta", "Tamil", "தமிழ்", "🇮🇳"),
        LanguageOption("te", "Telugu", "తెలుగు", "🇮🇳"),
        LanguageOption("ml", "Malayalam", "മലയാളം", "🇮🇳"),
        LanguageOption("kn", "Kannada", "ಕನ್ನಡ", "🇮🇳"),
        LanguageOption("bn", "Bengali", "বাংলা", "🇮🇳"),
        LanguageOption("mr", "Marathi", "मराठी", "🇮🇳"),
        LanguageOption("pa", "Punjabi", "ਪੰਜਾਬੀ", "🇮🇳"),
        LanguageOption("gu", "Gujarati", "ગુજરાતી", "🇮🇳"),
        LanguageOption("fr", "French", "Français", "🇫🇷"),
        LanguageOption("de", "German", "Deutsch", "🇩🇪"),
        LanguageOption("it", "Italian", "Italiano", "🇮🇹")
    )

    fun detectDeviceRegion(): RegionOption {
        val deviceCountry = Locale.getDefault().country.uppercase()
        return supportedRegions.find { it.code.equals(deviceCountry, ignoreCase = true) }
            ?: if (deviceCountry.isBlank()) {
                featuredRegions.first()
            } else {
                RegionOption(deviceCountry, Locale.getDefault().displayCountry.ifBlank { deviceCountry }, flagFor(deviceCountry))
            }
    }

    fun detectDeviceLanguage(): LanguageOption {
        val deviceLang = Locale.getDefault().language.lowercase()
        return supportedLanguages.find { it.code.equals(deviceLang, ignoreCase = true) }
            ?: LanguageOption(deviceLang.ifBlank { "en" }, Locale.getDefault().displayLanguage.ifBlank { "English" }, Locale.getDefault().displayLanguage, "🌐")
    }

    fun getLanguageLabel(code: String): String {
        val codes = com.example.util.LanguageSelection.parse(code)
        if (codes.size > 1) return codes.joinToString(", ") { c -> supportedLanguages.find { it.code == c }?.nativeName ?: c.uppercase() }
        val found = supportedLanguages.find { it.code.equals(code, ignoreCase = true) }
        return found?.let { "${it.flag} ${it.nativeName}" } ?: code.uppercase()
    }

    fun getRegionLabel(code: String): String {
        val found = supportedRegions.find { it.code.equals(code, ignoreCase = true) }
        return found?.let { "${it.flag} ${it.name}" } ?: code.uppercase()
    }
}
