package com.example.util

/**
 * Picks the app logo shown on a poster card: the app a title streams on in the user's country.
 * Subscription apps come before free or ad-supported ones, and one of the user's own apps wins
 * when the title is on several. Add-on channels (e.g. "Sonyliv Amazon Channel") are skipped
 * because they are sold inside another store.
 */
object StreamingBadge {

    /** [subscription] and [freeOrAds] are (provider name, logo URL) pairs in TMDB's order. */
    fun pick(
        subscription: List<Pair<String, String?>>,
        freeOrAds: List<Pair<String, String?>>,
        userApps: Set<String>
    ): String? {
        val mine = userApps.map { OttMoneySaverCalculator.canonicalizeProvider(it).lowercase() }.toSet()
        val candidates = (subscription + freeOrAds)
            .filter { (name, logo) -> !logo.isNullOrBlank() && !name.lowercase().contains("channel") }
        val own = candidates.firstOrNull { OttMoneySaverCalculator.canonicalizeProvider(it.first).lowercase() in mine }
        return (own ?: candidates.firstOrNull())?.second
    }
}
