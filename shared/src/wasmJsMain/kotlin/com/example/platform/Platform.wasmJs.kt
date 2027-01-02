@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.example.platform

import kotlin.time.Clock

private fun browserLocale(): String = js("new Intl.Locale((typeof navigator !== 'undefined' && navigator.language) || 'en-US').toString()")
private fun localeLanguage(tag: String): String = js("new Intl.Locale(tag).language || ''")
private fun localeRegion(tag: String): String = js("new Intl.Locale(tag).region || ''")
private fun displayName(locale: String, kind: String, code: String): String? =
    js("{ try { return new Intl.DisplayNames([locale], { type: kind, fallback: 'none' }).of(code) || null; } catch (e) { return null; } }")
private fun nfd(text: String): String = js("text.normalize('NFD')")
private fun upper(text: String, locale: String): String = js("{ try { return text.toLocaleUpperCase(locale); } catch (e) { return text.toUpperCase(); } }")
private fun fixed(value: Double, digits: Int, locale: String): String =
    js("new Intl.NumberFormat(locale, { minimumFractionDigits: digits, maximumFractionDigits: digits, useGrouping: false }).format(value)")
private fun dayBefore(ms: Double, years: Int): String =
    js("{ const d = new Date(ms); const day = d.getDate(); d.setFullYear(d.getFullYear() - years); if (d.getDate() !== day) d.setDate(0); return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0'); }")

actual fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

actual fun deviceLanguage(): String = localeLanguage(browserLocale())

actual fun deviceCountry(): String = localeRegion(browserLocale())

actual fun countryName(code: String): String? = displayName("en", "region", code)

actual fun languageOwnName(code: String): String? = displayName(code, "language", code)

actual fun capitalizeFirst(text: String, code: String): String =
    if (text.isEmpty() || !text[0].isLowerCase()) text else upper(text.take(1), code) + text.drop(1)

actual fun separateAccents(text: String): String = nfd(text)

actual fun formatDecimals(value: Float, digits: Int, deviceStyle: Boolean): String =
    fixed(value.toDouble(), digits, if (deviceStyle) browserLocale() else "en-US")

actual fun isoDayYearsBefore(nowMs: Long, years: Int): String = dayBefore(nowMs.toDouble(), years)

/** Browsers don't say which currency a country uses. The web page shows no prices, so nothing asks yet. */
actual fun currencyOf(regionCode: String): DeviceCurrency? = null

/** A page runs on one thread. */
actual fun <K : Any, V : Any> sharedMapOf(): MutableMap<K, V> = mutableMapOf()

actual val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default
