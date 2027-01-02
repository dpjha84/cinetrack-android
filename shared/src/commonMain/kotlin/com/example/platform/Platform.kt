package com.example.platform

/** What the phone and TV app and the web page each do in their own way. Keep this list short. */
expect fun nowMs(): Long

/** The device's first language ("en") and country ("US"); blank when it has none. */
expect fun deviceLanguage(): String
expect fun deviceCountry(): String

/** The English name of a two-letter country code, or null when it isn't a country. */
expect fun countryName(code: String): String?

/** What a language calls itself ("français"), or null when the device doesn't know. */
expect fun languageOwnName(code: String): String?

/** The first letter as a capital, by the rules of the language [code]. */
expect fun capitalizeFirst(text: String, code: String): String

/** Letters and their accents apart (Unicode NFD), so accents can be dropped for searching. */
expect fun separateAccents(text: String): String

/** [value] with [digits] decimals, rounded half up. [deviceStyle]: the decimal sign of the device's language instead of a point. */
expect fun formatDecimals(value: Float, digits: Int, deviceStyle: Boolean = false): String

/** The day [years] before [nowMs] on the device's calendar, "yyyy-MM-dd". */
expect fun isoDayYearsBefore(nowMs: Long, years: Int): String

class DeviceCurrency(val code: String, val symbol: String, val decimals: Int)

/** The currency of a country as the device writes it, or null when unknown. */
expect fun currencyOf(regionCode: String): DeviceCurrency?

/** A map several threads may use at once. */
expect fun <K : Any, V : Any> sharedMapOf(): MutableMap<K, V>

/** Where waiting for the network belongs. */
expect val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher

/** The day of [ms] on the device's calendar, "yyyy-MM-dd". */
fun isoDay(ms: Long): String = isoDayYearsBefore(ms, 0)
