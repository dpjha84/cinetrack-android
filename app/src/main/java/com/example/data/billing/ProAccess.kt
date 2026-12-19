package com.example.data.billing

import com.example.data.model.MonetizationState
import com.example.data.model.PlanType

/**
 * While WatchPilot moves to its own catalog, every Pro feature is free for everyone and the paywall is hidden.
 * Google Play purchases still restore, so people who paid keep their plan. Set [FREE_FOR_EVERYONE] to false to sell Pro again.
 */
object ProAccess {
    const val FREE_FOR_EVERYONE = true

    /** What the app shows: the stored entitlement, or Pro for everyone while [freeForEveryone] is on. Never persisted. */
    fun effective(real: MonetizationState, freeForEveryone: Boolean = FREE_FOR_EVERYONE): MonetizationState =
        if (freeForEveryone && !real.isPro) real.copy(isPro = true, planType = PlanType.PRO_FREE_FOR_NOW) else real

    /** Whether streaming and new-season alerts run: the person turned them on and has Pro, paid or free for now. */
    fun alertsActive(storedIsPro: Boolean, alertsEnabled: Boolean, freeForEveryone: Boolean = FREE_FOR_EVERYONE): Boolean =
        alertsEnabled && (storedIsPro || freeForEveryone)
}
