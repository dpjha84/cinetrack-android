package com.example.data.billing

import com.example.data.model.MonetizationState
import com.example.data.model.ProFeatureQuotaType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure Kotlin quota & anti-abuse policy for WatchPilot 5.1.0:
 * - Free monthly quotas automatically reset on calendar month rollover ("YYYY-MM").
 * - Hybrid "Watch an Ad to Try Pro Once" is strictly capped at 1 ad/day & 3 ads/month,
 *   with max 2 banked passes to prevent abuse.
 */
object MonetizationQuotaPolicy {

    fun currentDayKey(nowMs: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date(nowMs))
    }

    fun currentMonthKey(nowMs: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyy-MM", Locale.US)
        return formatter.format(Date(nowMs))
    }

    fun normalizeForDate(
        state: MonetizationState,
        dayKey: String = currentDayKey(),
        monthKey: String = currentMonthKey()
    ): MonetizationState {
        var next = state
        if (next.quotaYearMonth != monthKey) {
            next = next.copy(
                matchRoomsHosted = 0,
                quotaYearMonth = monthKey
            )
        }
        if (next.rewardedLastDayKey != dayKey) {
            next = next.copy(
                rewardedAdsWatchedToday = 0,
                rewardedLastDayKey = dayKey
            )
        }
        if (next.rewardedMonthKey != monthKey) {
            next = next.copy(
                rewardedAdsWatchedThisMonth = 0,
                rewardedMonthKey = monthKey
            )
        }
        return next
    }

    fun recordRewardedAdEarned(
        state: MonetizationState,
        dayKey: String = currentDayKey(),
        monthKey: String = currentMonthKey()
    ): MonetizationState {
        val normalized = normalizeForDate(state, dayKey, monthKey)
        if (!normalized.canWatchRewardedTrialAd) return normalized
        return normalized.copy(
            rewardedTrialCredits = (normalized.rewardedTrialCredits + 1)
                .coerceAtMost(MonetizationState.MAX_BANKED_TRIAL_CREDITS),
            rewardedAdsWatchedToday = normalized.rewardedAdsWatchedToday + 1,
            rewardedLastDayKey = dayKey,
            rewardedAdsWatchedThisMonth = normalized.rewardedAdsWatchedThisMonth + 1,
            rewardedMonthKey = monthKey
        )
    }

    fun consumeFeatureUse(
        state: MonetizationState,
        feature: ProFeatureQuotaType,
        dayKey: String = currentDayKey(),
        monthKey: String = currentMonthKey()
    ): MonetizationState {
        val normalized = normalizeForDate(state, dayKey, monthKey)
        if (normalized.isPro) return normalized

        return when (feature) {
            ProFeatureQuotaType.MATCH_ROOM_HOST -> {
                if (normalized.remainingFreeHostedRooms > 0) {
                    normalized.copy(matchRoomsHosted = normalized.matchRoomsHosted + 1)
                } else if (normalized.rewardedTrialCredits > 0) {
                    normalized.copy(rewardedTrialCredits = normalized.rewardedTrialCredits - 1)
                } else normalized
            }

        }
    }

    /** What hosting one more match room would use up, so it can be given back if the room is never made. */
    fun matchRoomHostCharge(
        state: MonetizationState,
        dayKey: String = currentDayKey(),
        monthKey: String = currentMonthKey()
    ): QuotaCharge {
        val normalized = normalizeForDate(state, dayKey, monthKey)
        return when {
            normalized.isPro -> QuotaCharge.NONE
            normalized.remainingFreeHostedRooms > 0 -> QuotaCharge.FREE_QUOTA
            normalized.rewardedTrialCredits > 0 -> QuotaCharge.TRIAL_CREDIT
            else -> QuotaCharge.NONE
        }
    }

    /** Gives back a match room charge. A free room charged last month is not returned after the monthly reset. */
    fun refundMatchRoomHost(
        state: MonetizationState,
        charge: QuotaCharge,
        chargedMonthKey: String,
        dayKey: String = currentDayKey(),
        monthKey: String = currentMonthKey()
    ): MonetizationState {
        val normalized = normalizeForDate(state, dayKey, monthKey)
        return when (charge) {
            QuotaCharge.NONE -> normalized
            QuotaCharge.FREE_QUOTA ->
                if (chargedMonthKey == normalized.quotaYearMonth) {
                    normalized.copy(matchRoomsHosted = (normalized.matchRoomsHosted - 1).coerceAtLeast(0))
                } else normalized
            QuotaCharge.TRIAL_CREDIT -> normalized.copy(
                rewardedTrialCredits = (normalized.rewardedTrialCredits + 1)
                    .coerceAtMost(MonetizationState.MAX_BANKED_TRIAL_CREDITS)
            )
        }
    }
}

enum class QuotaCharge { NONE, FREE_QUOTA, TRIAL_CREDIT }

