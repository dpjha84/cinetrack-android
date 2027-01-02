package com.example.platform

import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object DeviceLocale {
    @Volatile private var appContext: android.content.Context? = null

    /** Called once from the Application, so the phone's languages can be read (see [current]). */
    fun attach(context: android.content.Context) {
        appContext = context.applicationContext
    }

    /**
     * The phone's first language and country. Not Locale.getDefault(): the app ships only a few UI
     * languages, so on a phone set to, say, Romanian with English (US) added, Android picks en-US
     * for the app and the user would be treated as being in the United States. Order: a language
     * chosen for this app (Android 13+), then the phone's own list, then the default.
     */
    fun current(): Locale {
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

    /**
     * A TV has no SIM, and its language says little: many in India are set to English (United Kingdom).
     * Its clock is set for where it stands, so on a TV the time zone names the country.
     */
    fun country(): String {
        val television = appContext?.let {
            it.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_TYPE_MASK ==
                android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
        } == true
        return (if (television) countryOfTimeZone(java.util.TimeZone.getDefault().id) else null) ?: current().country
    }

    /** "IN" for Asia/Kolkata; null for a time zone that belongs to no single country, such as UTC. */
    internal fun countryOfTimeZone(id: String): String? =
        runCatching { android.icu.util.TimeZone.getRegion(id) }.getOrNull()
            ?.takeIf { region -> region.length == 2 && region.all { it in 'A'..'Z' } }
}

actual fun nowMs(): Long = System.currentTimeMillis()

actual fun deviceLanguage(): String = DeviceLocale.current().language

actual fun deviceCountry(): String = DeviceLocale.country()

actual fun countryName(code: String): String? = Locale("", code).getDisplayCountry(Locale.ENGLISH)
    .takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }

actual fun languageOwnName(code: String): String? = Locale(code).let { it.getDisplayLanguage(it) }
    .takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }

actual fun capitalizeFirst(text: String, code: String): String =
    text.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale(code)) else it.toString() }

actual fun separateAccents(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)

actual fun formatDecimals(value: Float, digits: Int, deviceStyle: Boolean): String =
    String.format(if (deviceStyle) Locale.getDefault() else Locale.US, "%.${digits}f", value)

actual fun isoDayYearsBefore(nowMs: Long, years: Int): String {
    val day = Calendar.getInstance().apply { timeInMillis = nowMs; add(Calendar.YEAR, -years) }
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(day.timeInMillis))
}

actual fun currencyOf(regionCode: String): DeviceCurrency? = runCatching {
    val currency = Currency.getInstance(Locale("", regionCode))
    val symbol = currency.getSymbol(Locale(deviceLanguage().ifBlank { "en" }, regionCode)).ifBlank { currency.currencyCode }
    DeviceCurrency(currency.currencyCode, symbol, currency.defaultFractionDigits)
}.getOrNull()

actual fun <K : Any, V : Any> sharedMapOf(): MutableMap<K, V> = ConcurrentHashMap()

actual val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.IO
