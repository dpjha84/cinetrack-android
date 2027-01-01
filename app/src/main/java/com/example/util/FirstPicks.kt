package com.example.util

/**
 * How Tonight fills its first page while titles are still being checked (unit tested): confirmed
 * picks appear one by one and never move or disappear, so nothing jumps under a finger.
 */
object FirstPicks {
    /** Below this wait the best three appear together; after it, each pick is shown once confirmed. */
    const val TOGETHER_MS = 1_500L

    /** [shown] stay where they are; the best of [ranked] not shown yet fill up the first page. */
    fun next(shown: List<TonightPick>, ranked: List<TonightPick>): List<TonightPick> {
        val ids = shown.mapTo(HashSet()) { it.media.id }
        return shown + ranked.filter { ids.add(it.media.id) }.take((TonightPicker.PAGE - shown.size).coerceAtLeast(0))
    }

    /** Everything found: [shown] first and in place, then the rest by rank. */
    fun finish(shown: List<TonightPick>, ranked: List<TonightPick>): List<TonightPick> {
        val ids = shown.mapTo(HashSet()) { it.media.id }
        return shown + ranked.filter { ids.add(it.media.id) }
    }

    /** The wait in a few groups, so Analytics can show it as a short table. */
    fun waitGroup(ms: Long): String = when {
        ms < 1_000 -> "under 1 s"
        ms < 3_000 -> "1-3 s"
        ms < 6_000 -> "3-6 s"
        ms < 10_000 -> "6-10 s"
        ms < 20_000 -> "10-20 s"
        else -> "over 20 s"
    }
}
