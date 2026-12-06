package com.example.util

/**
 * Decides when a failed ad load may be retried, and whether a failure means ads are
 * unavailable (account suspended, no fill, invalid request) rather than a passing glitch.
 *
 * Nothing here is stored: after a restart the first load is tried again straight away, so
 * ads come back by themselves once the AdMob account is reinstated, with no new release.
 */
object AdLoadBackoff {
    const val RETRY_AFTER_FAILURE_MS: Long = 30L * 60L * 1000L // 30 minutes

    // Values of AdRequest.ERROR_CODE_*; kept as plain numbers so this stays unit-testable.
    private const val ERROR_INTERNAL = 0
    private const val ERROR_NETWORK = 2

    /** True when no load has failed yet, the last failure is old enough, or the clock moved back. */
    fun shouldAttemptLoad(
        lastFailureEpochMs: Long,
        nowEpochMs: Long,
        retryAfterMs: Long = RETRY_AFTER_FAILURE_MS
    ): Boolean {
        if (lastFailureEpochMs <= 0L) return true
        val elapsed = nowEpochMs - lastFailureEpochMs
        if (elapsed < 0L) return true
        return elapsed >= retryAfterMs
    }

    /** Network and internal errors are passing; anything else means ads can't be served now. */
    fun meansAdsUnavailable(errorCode: Int): Boolean =
        errorCode != ERROR_NETWORK && errorCode != ERROR_INTERNAL
}
