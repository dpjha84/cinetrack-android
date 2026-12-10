package com.example.util

import android.content.Context

/** When ads may show at all (unit tested). Banners and full-screen ads both follow it. */
object AdPolicy {
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** New people get a clean first week: no ads of any kind. */
    const val AD_FREE_DAYS = 7

    /** At most one full-screen ad a day. */
    const val INTERSTITIAL_COOLDOWN_MS = DAY_MS

    fun inAdFreeWeek(firstInstallMs: Long, nowMs: Long): Boolean =
        firstInstallMs > 0L && nowMs >= firstInstallMs && nowMs - firstInstallMs < AD_FREE_DAYS * DAY_MS

    fun firstInstallMs(context: Context): Long = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
    }.getOrDefault(0L)

    fun adsAllowed(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean =
        !inAdFreeWeek(firstInstallMs(context), nowMs)
}
