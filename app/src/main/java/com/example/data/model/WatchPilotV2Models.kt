package com.example.data.model

import com.example.data.local.MediaEntity

enum class PlanType(val displayLabel: String) {
    FREE("WatchPilot Free"),
    PRO_MONTHLY("WatchPilot Pro • Monthly"),
    PRO_ANNUAL("WatchPilot Pro • Annual"),
    PRO_LIFETIME("WatchPilot Pro • Lifetime"),
    PRO_SANDBOX("WatchPilot Pro • Sandbox Preview"),
    /** Shown, never stored: Pro is free for everyone for now (see ProAccess). */
    PRO_FREE_FOR_NOW("WatchPilot Pro • Free for now")
}

enum class ProFeatureQuotaType {
    MATCH_ROOM_HOST
}

data class MonetizationState(
    val isPro: Boolean = false,
    val planType: PlanType = PlanType.FREE,
    val monthlyPriceLabel: String = "$1.99 / mo",
    val annualPriceLabel: String = "$9.99 / yr",
    val lifetimePriceLabel: String = "$24.99 once",
    /** Amounts behind the labels above (micros, ISO currency); the defaults match the default labels. */
    val monthlyPriceMicros: Long = 1_990_000L,
    val monthlyPriceCurrency: String = "USD",
    val annualPriceMicros: Long = 9_990_000L,
    val annualPriceCurrency: String = "USD",
    val isPlayBillingConnected: Boolean = false,
    val matchRoomsHosted: Int = 0,
    val quotaYearMonth: String = "",
    val rewardedTrialCredits: Int = 0,
    val rewardedAdsWatchedToday: Int = 0,
    val rewardedLastDayKey: String = "",
    val rewardedAdsWatchedThisMonth: Int = 0,
    val rewardedMonthKey: String = "",
    val subscribedProviders: Set<String> = emptySet(),
    /** Monthly prices the user entered, keyed by OttMoneySaverCalculator.priceKey (per country). */
    val customMonthlyPrices: Map<String, Float> = emptyMap(),
    /**
     * How often the user pays for each app, in months (3, 6 or 12), keyed like customMonthlyPrices.
     * Missing means monthly. The stored price is always the monthly amount.
     */
    val billingMonths: Map<String, Int> = emptyMap(),
    /** Day of the month (1–31) each monthly app renews on, keyed like customMonthlyPrices. For Autopilot reminders. */
    val renewalDays: Map<String, Int> = emptyMap(),
    /** Autopilot pace in hours a week; 0 works it out from what the person watched. */
    val plannerWeeklyHours: Int = 0,
    val streamOnMyAppsOnly: Boolean = false,
    val proAlertsEnabled: Boolean = false,
    val billingStatusMessage: String? = null
) {
    companion object {
        const val FREE_MATCH_ROOMS_LIMIT = 1
        const val FREE_CUSTOM_COLLECTIONS_LIMIT = 2

        const val MAX_REWARDED_ADS_PER_DAY = 1
        const val MAX_REWARDED_ADS_PER_MONTH = 3
        const val MAX_BANKED_TRIAL_CREDITS = 2
    }

    val remainingFreeHostedRooms: Int
        get() = (FREE_MATCH_ROOMS_LIMIT - matchRoomsHosted).coerceAtLeast(0)

    val remainingRewardedAdsToday: Int
        get() = (MAX_REWARDED_ADS_PER_DAY - rewardedAdsWatchedToday).coerceAtLeast(0)

    val remainingRewardedAdsThisMonth: Int
        get() = (MAX_REWARDED_ADS_PER_MONTH - rewardedAdsWatchedThisMonth).coerceAtLeast(0)

    val canWatchRewardedTrialAd: Boolean
        get() = !isPro &&
            rewardedTrialCredits < MAX_BANKED_TRIAL_CREDITS &&
            remainingRewardedAdsToday > 0 &&
            remainingRewardedAdsThisMonth > 0

    val canHostMatchRoom: Boolean
        get() = isPro || remainingFreeHostedRooms > 0 || rewardedTrialCredits > 0

    val rewardedCapStatusText: String
        get() = when {
            isPro -> "Pro active — unlimited access without ads"
            rewardedTrialCredits >= MAX_BANKED_TRIAL_CREDITS ->
                "$rewardedTrialCredits Ad Passes ready — use one before unlocking more"
            remainingRewardedAdsThisMonth <= 0 ->
                "Monthly ad trial cap reached ($MAX_REWARDED_ADS_PER_MONTH/$MAX_REWARDED_ADS_PER_MONTH used)"
            remainingRewardedAdsToday <= 0 ->
                "Daily ad trial used ($MAX_REWARDED_ADS_PER_DAY/1 today) • Resets tomorrow"
            else ->
                "$remainingRewardedAdsToday/1 available today • $remainingRewardedAdsThisMonth/$MAX_REWARDED_ADS_PER_MONTH this month"
        }
}

enum class OttRecommendation(val badgeText: String) {
    KEEP_ACTIVE("High Value • Keep"),
    CONSIDER_ROTATING("Low Usage • Rotate"),
    PAUSE_AND_SAVE("0 Matches • Pause & Save"),
    /** Some saved titles have not been checked in this region yet, so no pause or rotate advice. */
    NOT_CHECKED("Checking")
}

data class OttServiceCatalogItem(
    val canonicalName: String,
    val shortLabel: String,
    val defaultMonthlyUsd: Float,
    val aliases: List<String>,
    val regionalMonthlyPrices: Map<String, Float> = emptyMap()
)

data class OttAuditItem(
    val providerName: String,
    val monthlyCostEstimateUsd: Float,
    val matchingTitlesCount: Int,
    val matchingTitlesPreview: List<String>,
    val recommendation: OttRecommendation,
    val displayName: String = providerName,
    val monthlyCostLabel: String = ""
)

data class OttMoneySaverSummary(
    val subscribedCount: Int = 0,
    val estimatedMonthlySpendUsd: Float = 0f,
    val potentialMonthlySavingsUsd: Float = 0f,
    val coveredWatchlistCount: Int = 0,
    val totalAuditedWatchlistCount: Int = 0,
    val items: List<OttAuditItem> = emptyList(),
    val regionCode: String = "US",
    val currencySymbol: String = "$",
    val estimatedMonthlySpendLabel: String = "$0.00",
    val potentialMonthlySavingsLabel: String = "$0.00",
    val potentialMonthlySavingsShortLabel: String = "$0",
    /** Saved titles whose availability in this region is not known yet. */
    val uncheckedTitlesCount: Int = 0
)

enum class WatchAlertType(val badgeLabel: String) {
    NOW_ON_MY_APPS("NOW STREAMING"),
    NEW_SEASON("NEW SEASON")
}

data class WatchAlertEvent(
    val id: String,
    val mediaId: String,
    val title: String,
    val posterUrl: String,
    val alertType: WatchAlertType,
    val detailMessage: String,
    val detectedAtMs: Long = System.currentTimeMillis(),
    /** For the notification picture; not stored with the feed. */
    val backdropUrl: String = "",
    /** NEW_SEASON: the season that started. */
    val seasonNumber: Int = 0,
    /** NOW_ON_MY_APPS: the user's apps it streams on. */
    val apps: List<String> = emptyList()
)

data class MatchCandidateCard(
    val id: String,
    val title: String,
    val releaseYear: Int,
    val mediaType: String,
    val genres: String,
    val rating: Float,
    val posterUrl: String,
    val providersLabel: String
)

data class MatchRoomState(
    val roomCode: String,
    val hostUid: String,
    val hostName: String,
    val regionCode: String,
    val selectedProviders: List<String>,
    val status: String,
    val participantUids: List<String>,
    val candidates: List<MatchCandidateCard>,
    val swipesByUid: Map<String, Set<String>>,
    val matchedMediaId: String?,
    val matchedTitle: String?,
    val matchedPosterUrl: String?,
    val createdAt: Long,
    /** Server time of the last write to the room; rooms idle for a day expire. */
    val lastActivityAt: Long = 0L
)

sealed interface MatchRoomUiState {
    data object Idle : MatchRoomUiState
    data object Loading : MatchRoomUiState
    data class Active(val room: MatchRoomState) : MatchRoomUiState
    data class Error(val message: String) : MatchRoomUiState
}

data class CsvImportResult(
    val importedCount: Int,
    val enrichedCount: Int,
    val detectedFormat: String,
    val message: String
)
