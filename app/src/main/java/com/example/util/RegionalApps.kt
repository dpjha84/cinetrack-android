package com.example.util

import com.example.data.model.OttServiceCatalogItem
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * The streaming apps people can actually subscribe to in a country (unit tested), from TMDB's
 * per-country app list (JustWatch data). Outside India the app's own list of services is only used
 * for apps the country has, and the country's other apps are added, without a built-in price (the
 * user can add what they pay). Apps listed in most countries that aren't major ones are niche
 * worldwide apps and are left out; local apps also need [MIN_LOCAL_TITLES] subscription titles in
 * the country. Kept on the phone per country.
 */
object RegionalApps {
    /** Local apps added to the built-in ones, at most. */
    const val MAX_LOCAL_APPS = 8

    /** Subscription titles (movies and series) a local app needs in the country to be offered. */
    const val MIN_LOCAL_TITLES = 30

    /**
     * A non-major app TMDB lists in more countries than this is a worldwide niche app (free film
     * libraries, genre apps), not a local one, and is left out.
     */
    const val WORLDWIDE_COUNTRIES = 40

    /** How many apps, most popular first, get their titles counted. */
    const val MAX_COUNTED = 40

    /** One app in a country's list: its TMDB ids (an app can have several, e.g. an ad tier) and best priority. */
    data class Candidate(val item: OttServiceCatalogItem, val priority: Int, val ids: List<Int>)

    private val byRegion = ConcurrentHashMap<String, List<OttServiceCatalogItem>>()
    private val localByName = ConcurrentHashMap<String, OttServiceCatalogItem>()
    private val countedAt = ConcurrentHashMap<String, Long>()

    /** Titles are counted again after this long. */
    const val RECOUNT_MS = 7L * 24 * 60 * 60 * 1000

    fun markCounted(regionCode: String, atMs: Long = System.currentTimeMillis()) {
        countedAt[regionCode.uppercase(Locale.ROOT)] = atMs
    }

    fun countedAt(regionCode: String): Long = countedAt[regionCode.uppercase(Locale.ROOT)] ?: 0L

    fun isFresh(regionCode: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        forRegion(regionCode) != null && nowMs - countedAt(regionCode) < RECOUNT_MS

    /** Stores and add-on channels: places to rent or buy, or channels inside another app, not apps of their own. */
    fun isStoreOrChannel(name: String): Boolean {
        val n = name.trim().lowercase(Locale.ROOT)
        if (n.isBlank()) return true
        if ("channel" in n || " store" in n || n.endsWith("store")) return true
        return n in storeNames
    }

    private val storeNames = setOf(
        "google play movies", "google play", "youtube", "youtube premium", "microsoft store",
        "fandango at home", "vudu", "rakuten tv", "chili", "amazon video", "apple tv store", "itunes",
        "justwatch tv", "justwatch tv beta", "justwatch tv plus"
    )

    /** "Netflix Standard with Ads" → "Netflix Standard": one entry per app. */
    fun baseName(name: String): String =
        name.trim().replace(Regex("""\s+(basic|standard)?\s*with ads$""", RegexOption.IGNORE_CASE), "").trim()

    /** The built-in service a TMDB name is, by exact name or a name that starts with it ("Netflix Kids"); never a name that merely contains one ("Showmax" is not "Max"). */
    fun builtInFor(name: String): OttServiceCatalogItem? {
        val n = baseName(name).lowercase(Locale.ROOT)
        return OttMoneySaverCalculator.supportedServices.firstOrNull { service ->
            val names = (listOf(service.canonicalName) + service.aliases).map { it.lowercase(Locale.ROOT) }
            names.any { n == it || n.startsWith("$it ") }
        }
    }

    /**
     * One entry per app from a country's list, most popular first: stores, channels and ad tiers
     * folded away. [providers] are TMDB (name, display priority, id), movies and TV together.
     */
    fun candidates(
        providers: List<Triple<String, Int, Int?>>,
        countriesByName: Map<String, Int> = emptyMap()
    ): List<Candidate> {
        val best = LinkedHashMap<String, Candidate>()
        providers.forEach { (rawName, priority, id) ->
            if (isStoreOrChannel(rawName)) return@forEach
            val builtIn = builtInFor(rawName)
            if (builtIn == null && isWorldwide(rawName, countriesByName)) return@forEach
            val item = builtIn ?: localItem(baseName(rawName)) ?: return@forEach
            val key = item.canonicalName.lowercase(Locale.ROOT)
            val current = best[key]
            val ids = (current?.ids.orEmpty() + listOfNotNull(id)).distinct()
            best[key] = if (current == null || priority < current.priority) Candidate(item, priority, ids) else current.copy(ids = ids)
        }
        return best.values.sortedBy { it.priority }
    }

    /** A non-major app listed in more than [WORLDWIDE_COUNTRIES] countries. Unknown counts keep the app. */
    fun isWorldwide(name: String, countriesByName: Map<String, Int>): Boolean {
        val n = countriesByName[name] ?: countriesByName[baseName(name)] ?: return false
        return n > WORLDWIDE_COUNTRIES
    }

    /** How many countries each app is listed in, from TMDB's worldwide lists (movies and TV). */
    fun countriesByName(providers: List<Pair<String, Set<String>>>): Map<String, Int> {
        val countries = HashMap<String, MutableSet<String>>()
        providers.forEach { (name, codes) ->
            countries.getOrPut(name) { mutableSetOf() } += codes
            countries.getOrPut(baseName(name)) { mutableSetOf() } += codes
        }
        return countries.mapValues { it.value.size }
    }

    /**
     * The apps to offer, most popular first. [titleCounts] are subscription titles per app name in the
     * country; without them (a failed lookup) TMDB's order is used. Built-in apps the country lists stay
     * unless they have no titles; local ones need [MIN_LOCAL_TITLES], up to [MAX_LOCAL_APPS].
     */
    fun rank(candidates: List<Candidate>, titleCounts: Map<String, Int>): List<OttServiceCatalogItem> {
        val builtIn = OttMoneySaverCalculator.supportedServices.map { it.canonicalName }.toSet()
        if (titleCounts.isEmpty()) {
            val local = candidates.filter { it.item.canonicalName !in builtIn }.take(MAX_LOCAL_APPS).toSet()
            return candidates.filter { it.item.canonicalName in builtIn || it in local }.map { it.item }
        }
        fun count(c: Candidate) = titleCounts[c.item.canonicalName]
        val kept = candidates.filter { c ->
            val n = count(c)
            if (c.item.canonicalName in builtIn) n == null || n > 0 else n != null && n >= MIN_LOCAL_TITLES
        }
        // Niche worldwide apps are gone by now (see [isWorldwide]), so TMDB popularity order is the local order.
        val sorted = kept.sortedBy { it.priority }
        val local = sorted.filter { it.item.canonicalName !in builtIn }.take(MAX_LOCAL_APPS).toSet()
        return sorted.filter { it.item.canonicalName in builtIn || it in local }.map { it.item }
    }

    /** TMDB's order only (no title counts). */
    fun build(providers: List<Pair<String, Int>>): List<OttServiceCatalogItem> =
        rank(candidates(providers.map { Triple(it.first, it.second, null) }), emptyMap())

    private fun localItem(name: String): OttServiceCatalogItem? {
        if (name.isBlank()) return null
        return OttServiceCatalogItem(
            canonicalName = name,
            shortLabel = name,
            defaultMonthlyUsd = 0f,
            aliases = listOf(name.lowercase(Locale.ROOT))
        )
    }

    fun set(regionCode: String, apps: List<OttServiceCatalogItem>) {
        if (apps.isEmpty()) return
        byRegion[regionCode.uppercase(Locale.ROOT)] = apps
        apps.filter { OttMoneySaverCalculator.supportedServices.none { s -> s.canonicalName == it.canonicalName } }
            .forEach { localByName[it.canonicalName.lowercase(Locale.ROOT)] = it }
    }

    /** The country's apps, or null until they have been loaded. */
    fun forRegion(regionCode: String): List<OttServiceCatalogItem>? = byRegion[regionCode.uppercase(Locale.ROOT)]

    /** A local (not built-in) app loaded for any country, by exact name. */
    fun localApp(name: String): OttServiceCatalogItem? = localByName[baseName(name).lowercase(Locale.ROOT)]

    fun localApps(): Collection<OttServiceCatalogItem> = localByName.values

    /** For the phone's cache: the app names in order. */
    fun encode(apps: List<OttServiceCatalogItem>): String = apps.joinToString("|") { it.canonicalName }

    fun decode(saved: String?): List<OttServiceCatalogItem> =
        saved.orEmpty().split("|").map { it.trim() }.filter { it.isNotBlank() }.mapNotNull { name ->
            OttMoneySaverCalculator.supportedServices.firstOrNull { it.canonicalName == name } ?: localItem(name)
        }

    /** Tests only. */
    internal fun clear() {
        byRegion.clear()
        localByName.clear()
        countedAt.clear()
    }
}
