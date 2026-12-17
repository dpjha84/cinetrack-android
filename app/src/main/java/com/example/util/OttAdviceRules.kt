package com.example.util

import com.example.data.model.OttAuditItem
import com.example.data.model.OttMoneySaverSummary
import com.example.data.model.OttRecommendation

/** Plain-language advice for the Money saver page (unit tested). */
object OttAdviceRules {

    /**
     * Saved titles needed before any keep / pause advice. With fewer, "pause" would only mean the
     * user hasn't saved anything yet, which is what a brand-new user saw right after adding an app.
     */
    const val MIN_TITLES_FOR_ADVICE = 3

    fun hasEnoughTitles(summary: OttMoneySaverSummary): Boolean =
        summary.totalAuditedWatchlistCount >= MIN_TITLES_FOR_ADVICE

    /** Chooses one value per supported service from the providers TMDB lists for a region. */
    fun <T : Any> pickBest(providers: List<Pair<String, T>>): Map<String, T> {
        val result = mutableMapOf<String, T>()
        (OttMoneySaverCalculator.supportedServices + RegionalApps.localApps()).forEach { service ->
            val names = (listOf(service.canonicalName) + service.aliases).map { it.lowercase() }
            val matches = providers.filter { (name, _) ->
                OttMoneySaverCalculator.canonicalizeProvider(name) == service.canonicalName
            }
            // Exact name first. Otherwise a name that starts with the service ("Netflix Kids"),
            // never one that merely contains it ("Cinemax" is not "Max").
            val best = matches.firstOrNull { it.first.lowercase() in names }
                ?: matches.filter { m -> names.any { m.first.lowercase().startsWith(it) } }
                    .minByOrNull { it.first.length }
            if (best != null) result[service.canonicalName] = best.second
        }
        return result
    }

    fun pickLogos(providers: List<Pair<String, String>>): Map<String, String> =
        pickBest(providers.filter { it.second.isNotBlank() })

    /**
     * Supported services in order of popularity in a region, from TMDB's per-country display priority
     * (lower is more popular). Services with no priority keep [fallbackOrder] and come after ranked ones.
     */
    fun rankByPopularity(priorities: List<Pair<String, Int>>, fallbackOrder: List<String>): List<String> {
        val lowestPerName = priorities.groupBy({ it.first }, { it.second }).map { (name, p) -> name to p.min() }
        val priority = pickBest(lowestPerName)
        fun fallbackIndex(name: String) = fallbackOrder.indexOf(name).let { if (it < 0) Int.MAX_VALUE else it }
        return (priority.keys + fallbackOrder).distinct().sortedWith(
            compareBy<String>({ priority[it] ?: Int.MAX_VALUE }, { fallbackIndex(it) })
        )
    }

    private fun titles(count: Int) = if (count == 1) "1 title" else "$count titles"

    private fun joinNames(names: List<String>): String = when (names.size) {
        0 -> ""
        1 -> names[0]
        2 -> "${names[0]} and ${names[1]}"
        else -> "${names[0]}, ${names[1]} and ${names.size - 2} more"
    }

    /** The one-line suggestion at the top of the page, or null when no app is chosen. */
    fun headline(summary: OttMoneySaverSummary): String? {
        if (summary.subscribedCount == 0) return null
        if (!hasEnoughTitles(summary)) {
            return "Save a few titles you want to watch, and Money saver will show which of your apps are worth paying for."
        }
        val pause = summary.items.filter { it.recommendation == OttRecommendation.PAUSE_AND_SAVE }
        val rotate = summary.items.filter { it.recommendation == OttRecommendation.CONSIDER_ROTATING }
        return when {
            // Never advise pausing on a guess: wait until every saved title has been checked.
            summary.uncheckedTitlesCount > 0 ->
                "Checking where ${titles(summary.uncheckedTitlesCount)} you saved stream in ${summary.regionCode}. Advice appears once that is done."
            pause.isNotEmpty() ->
                "Pause ${joinNames(pause.map { it.displayName })} and save about ${summary.potentialMonthlySavingsLabel} a month."
            rotate.isNotEmpty() ->
                "Nothing to pause yet. ${joinNames(rotate.map { it.displayName })} ${if (rotate.size == 1) "has" else "have"} little left to watch: finish ${if (rotate.size == 1) "it" else "them"}, then pause."
            else -> "Every app you pay for has something waiting. Nothing to cut right now."
        }
    }

    /** Short action word for an app's badge. */
    fun action(recommendation: OttRecommendation): String = when (recommendation) {
        OttRecommendation.PAUSE_AND_SAVE -> "Pause"
        OttRecommendation.CONSIDER_ROTATING -> "Rotate"
        OttRecommendation.KEEP_ACTIVE -> "Keep"
        OttRecommendation.NOT_CHECKED -> "Checking"
    }

    /** One or two sentences explaining the advice for a single app. */
    fun reason(item: OttAuditItem, priceLabel: String, regionCode: String): String = when (item.recommendation) {
        OttRecommendation.PAUSE_AND_SAVE ->
            "Nothing on your watchlist or in progress streams here in $regionCode. Pausing saves about $priceLabel a month."
        OttRecommendation.NOT_CHECKED ->
            if (item.matchingTitlesCount == 0) "Still checking where your titles stream in $regionCode."
            else "${titles(item.matchingTitlesCount).replaceFirstChar { it.uppercase() }} waiting so far. Still checking where the rest stream in $regionCode."
        OttRecommendation.CONSIDER_ROTATING ->
            "Only ${titles(item.matchingTitlesCount)} waiting: ${item.matchingTitlesPreview.joinToString(", ")}. Watch ${if (item.matchingTitlesCount == 1) "it" else "them"}, then pause."
        OttRecommendation.KEEP_ACTIVE ->
            "${titles(item.matchingTitlesCount).replaceFirstChar { it.uppercase() }} waiting, including ${item.matchingTitlesPreview.joinToString(", ")}. Worth keeping."
    }
}
