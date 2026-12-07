package com.example.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared by every sponsored banner slot. After a banner fails to load for a reason that means
 * ads can't be served (for example a suspended AdMob account) the slots stay hidden and stop
 * asking for ads for a while; the first successful load brings them back.
 * Kept in memory only, so every app start tries again.
 */
object BannerAdAvailability {
    private val _unavailable = MutableStateFlow(false)
    val unavailable: StateFlow<Boolean> = _unavailable.asStateFlow()

    @Volatile
    private var lastFailureAtMs: Long = 0L

    /** False while ads are known to be unavailable and the wait before the next try isn't over. */
    fun shouldShowSlot(nowEpochMs: Long = System.currentTimeMillis()): Boolean =
        !_unavailable.value || AdLoadBackoff.shouldAttemptLoad(lastFailureAtMs, nowEpochMs)

    fun onLoaded() {
        lastFailureAtMs = 0L
        _unavailable.value = false
    }

    /** Returns true when the slot should hide itself. */
    fun onFailed(errorCode: Int): Boolean {
        lastFailureAtMs = System.currentTimeMillis()
        val unavailable = AdLoadBackoff.meansAdsUnavailable(errorCode)
        _unavailable.value = unavailable
        return unavailable
    }
}
