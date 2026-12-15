package com.example.util

/**
 * Where an install came from, read once from the Play install referrer and kept as the
 * `install_source` / `install_medium` user properties. A backup to GA4's own first-touch
 * attribution, so retention can be split by channel (unit tested).
 */
object InstallSourceRules {

    data class Source(val source: String, val medium: String)

    private const val MAX_LEN = 36 // GA4 user property value limit

    /**
     * `utm_source` and `utm_medium` from [referrer], cleaned for GA4. A Google Ads click id
     * without a source counts as `google_ads`; no referrer at all is `unknown`.
     */
    fun fromReferrer(referrer: String?): Source {
        val params = MatchRoomRules.referrerParams(referrer)
        val rawSource = params["utm_source"].orEmpty().ifBlank {
            if (params["gclid"].orEmpty().isNotBlank()) "google_ads" else ""
        }
        val rawMedium = params["utm_medium"].orEmpty().ifBlank {
            if (params["gclid"].orEmpty().isNotBlank()) "cpc" else ""
        }
        return Source(source = clean(rawSource), medium = clean(rawMedium))
    }

    private fun clean(raw: String): String =
        raw.trim().lowercase()
            .replace(Regex("[^a-z0-9_]"), "_")
            .trim('_')
            .take(MAX_LEN)
            .ifBlank { "unknown" }
}
