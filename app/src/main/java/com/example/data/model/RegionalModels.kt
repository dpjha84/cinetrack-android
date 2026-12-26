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
    @Volatile private var appContext: android.content.Context? = null

    /** Called once from the Application, so the phone's languages can be read (see [deviceLocale]). */
    fun attach(context: android.content.Context) {
        appContext = context.applicationContext
    }

    /**
     * The phone's first language and country. Not Locale.getDefault(): the app ships only a few UI
     * languages, so on a phone set to, say, Romanian with English (US) added, Android picks en-US
     * for the app and the user would be treated as being in the United States. Order: a language
     * chosen for this app (Android 13+), then the phone's own list, then the default.
     */
    fun deviceLocale(): Locale {
        val perApp = runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                appContext?.getSystemService(android.app.LocaleManager::class.java)
                    ?.applicationLocales?.takeIf { !it.isEmpty }?.get(0)
            } else null
        }.getOrNull()
        val system = runCatching {
            android.content.res.Resources.getSystem().configuration.locales.takeIf { !it.isEmpty }?.get(0)
        }.getOrNull()
        return perApp ?: system ?: Locale.getDefault()
    }

    /** Popular countries listed first in [supportedRegions]; all are TMDB watch regions. */
    private val featuredCodes = listOf("US", "GB", "IN", "JP", "KR", "FR", "DE", "ES", "CA", "AU", "BR", "MX", "IT")

    /** Clearer names where TMDB's English name is dated or long. */
    private val regionNameOverrides = mapOf(
        "MK" to "North Macedonia",
        "CD" to "DR Congo"
    )

    /** Saved by older versions; not a TMDB region, so it is no longer offered but still shown and handled. */
    val globalRegion = RegionOption("GLOBAL", "Worldwide / Global", "🌐")

    /** Countries TMDB has where-to-watch data for. The only ones the app offers; popular ones first. */
    val supportedRegions: List<RegionOption> = run {
        val all = TmdbCatalog.watchRegions.map { (code, name) ->
            RegionOption(code, regionNameOverrides[code] ?: name, flagFor(code))
        }
        val featured = featuredCodes.mapNotNull { code -> all.find { it.code == code } }
        featured + all.filter { it !in featured }
    }

    fun isSupportedRegion(code: String?): Boolean {
        val clean = code?.trim()?.uppercase() ?: return false
        return supportedRegions.any { it.code == clean }
    }

    /**
     * Display info for a saved or origin country code: a TMDB region, the old Worldwide value, or any
     * other ISO country (for a title's origin). Null for blank, "AUTO" or unknown codes.
     */
    fun regionFor(code: String?): RegionOption? {
        val clean = code?.trim()?.uppercase().orEmpty()
        if (clean.isBlank() || clean == "AUTO") return null
        if (clean == globalRegion.code) return globalRegion
        supportedRegions.find { it.code == clean }?.let { return it }
        if (clean.length != 2 || !clean.all { it in 'A'..'Z' }) return null
        val name = Locale("", clean).getDisplayCountry(Locale.ENGLISH)
            .takeIf { it.isNotBlank() && !it.equals(clean, ignoreCase = true) } ?: return null
        return RegionOption(clean, name, flagFor(clean))
    }

    /** Flag emoji for a two-letter country code (regional indicator pair); a globe otherwise. */
    fun flagFor(code: String): String {
        val clean = code.trim().uppercase()
        if (clean.length != 2 || !clean.all { it in 'A'..'Z' }) return "🌐"
        return clean.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")
    }

    /** Countries for the picker, A to Z, matching [query] by name (accents ignored) or by code. */
    fun searchRegions(query: String): List<RegionOption> {
        val needle = foldForSearch(query)
        val all = supportedRegions.sortedBy { foldForSearch(it.name) }
        if (needle.isEmpty()) return all
        return all.filter { foldForSearch(it.name).contains(needle) || it.code.equals(query.trim(), ignoreCase = true) }
    }

    private fun foldForSearch(text: String): String =
        java.text.Normalizer.normalize(text.trim(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT)

    /** Native names and flags the app has always shown for its original languages. */
    private val curatedLanguages = mapOf(
        "en" to ("English" to "🇺🇸"),
        "ja" to ("日本語" to "🇯🇵"),
        "ko" to ("한국어" to "🇰🇷"),
        "es" to ("Español" to "🇪🇸"),
        "hi" to ("हिन्दी" to "🇮🇳"),
        "ta" to ("தமிழ்" to "🇮🇳"),
        "te" to ("తెలుగు" to "🇮🇳"),
        "ml" to ("മലയാളം" to "🇮🇳"),
        "kn" to ("ಕನ್ನಡ" to "🇮🇳"),
        "bn" to ("বাংলা" to "🇮🇳"),
        "mr" to ("मराठी" to "🇮🇳"),
        "pa" to ("ਪੰਜਾਬੀ" to "🇮🇳"),
        "gu" to ("ગુજરાતી" to "🇮🇳"),
        "fr" to ("Français" to "🇫🇷"),
        "de" to ("Deutsch" to "🇩🇪"),
        "it" to ("Italiano" to "🇮🇹")
    )

    val allLanguagesOption = LanguageOption("all", "All Languages", "All", "🌐")

    /** "all" first, then every language TMDB knows, A to Z by English name. */
    val supportedLanguages: List<LanguageOption> = listOf(allLanguagesOption) +
        TmdbCatalog.languages.map { (code, english, native) ->
            val curated = curatedLanguages[code]
            LanguageOption(code, english, curated?.first ?: nativeNameFor(code, english, native), curated?.second ?: "")
        }.sortedBy { foldForSearch(it.name) }

    private fun nativeNameFor(code: String, english: String, tmdbNative: String): String {
        val locale = Locale(code)
        val name = tmdbNative.ifBlank {
            locale.getDisplayLanguage(locale).takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) } ?: english
        }
        return name.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    fun languageFor(code: String?): LanguageOption? {
        val clean = normalizeLanguageCode(code) ?: return null
        return supportedLanguages.find { it.code == clean }
    }

    /** Android still reports a few retired ISO 639 codes; TMDB uses the current ones. */
    fun normalizeLanguageCode(code: String?): String? {
        val clean = code?.trim()?.substringBefore('-')?.substringBefore('_')?.lowercase()
        if (clean.isNullOrBlank()) return null
        return when (clean) {
            "iw" -> "he"
            "in" -> "id"
            "ji" -> "yi"
            else -> clean
        }
    }

    /** Languages for the picker (never "all"), A to Z, matching [query] by English or native name, or by code. */
    fun searchLanguages(query: String): List<LanguageOption> {
        val all = supportedLanguages.filter { it.code != allLanguagesOption.code }
        val needle = foldForSearch(query)
        if (needle.isEmpty()) return all
        return all.filter {
            foldForSearch(it.name).contains(needle) ||
                foldForSearch(it.nativeName).contains(needle) ||
                it.code.equals(query.trim(), ignoreCase = true)
        }
    }

    /**
     * The phone's country when TMDB has where-to-watch data for it. A phone set to a country TMDB
     * doesn't cover gets Worldwide, so lists aren't filtered to a region with no data.
     */
    fun detectDeviceRegion(): RegionOption {
        val deviceCountry = deviceLocale().country.uppercase()
        if (deviceCountry.isBlank()) return supportedRegions.first()
        return supportedRegions.find { it.code == deviceCountry } ?: globalRegion
    }

    /** The phone's country name, even when TMDB doesn't cover it. Blank if the phone has none. */
    fun deviceCountryName(): String = deviceLocale().getDisplayCountry(Locale.ENGLISH)

    fun detectDeviceLanguage(): LanguageOption {
        val locale = deviceLocale()
        val deviceLang = normalizeLanguageCode(locale.language)
        return languageFor(deviceLang)
            ?: LanguageOption(deviceLang ?: "en", locale.displayLanguage.ifBlank { "English" }, locale.displayLanguage, "")
    }

    fun getLanguageLabel(code: String): String {
        val codes = com.example.util.LanguageSelection.parse(code)
        if (codes.size > 1) return codes.joinToString(", ") { c -> languageFor(c)?.nativeName ?: c.uppercase() }
        val found = supportedLanguages.find { it.code.equals(code.trim(), ignoreCase = true) }
        return found?.let { "${it.flag} ${it.nativeName}".trim() } ?: code.uppercase()
    }

    /** For one-line places: the first two languages and how many more, e.g. "हिन्दी, English +2". */
    fun getShortLanguageLabel(code: String): String {
        val codes = com.example.util.LanguageSelection.parse(code)
        if (codes.size <= 2) return getLanguageLabel(code)
        return "${getLanguageLabel(codes.take(2).joinToString("|"))} +${codes.size - 2}"
    }

    fun getRegionLabel(code: String): String {
        val found = regionFor(code)
        return found?.let { "${it.flag} ${it.name}" } ?: code.uppercase()
    }
}
