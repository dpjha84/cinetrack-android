package com.example.util

/** When Home's lists need fetching again (unit tested). */
object HomeFreshness {
    const val STALE_AFTER_MS = 6L * 60 * 60 * 1000

    /** Never-loaded (0) is not stale: the first load is already on its way. */
    fun isStale(loadedAtMs: Long, nowMs: Long): Boolean =
        loadedAtMs > 0L && nowMs - loadedAtMs >= STALE_AFTER_MS
}
