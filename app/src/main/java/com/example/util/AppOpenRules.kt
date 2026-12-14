package com.example.util

import java.util.TimeZone

/** Calendar-day maths for return visits (unit tested). Days follow the phone's local time. */
object AppOpenRules {
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Retention checkpoints, in days since install. */
    val MILESTONES = listOf(1, 3, 7, 14, 30)

    fun epochDay(ms: Long, zone: TimeZone = TimeZone.getDefault()): Long =
        (ms + zone.getOffset(ms)).floorDiv(DAY_MS)

    /** Day 0 is the install day. Unknown or future install times count as day 0. */
    fun dayIndex(installMs: Long, nowMs: Long, zone: TimeZone = TimeZone.getDefault()): Int {
        if (installMs <= 0L || nowMs < installMs) return 0
        return (epochDay(nowMs, zone) - epochDay(installMs, zone)).toInt().coerceAtLeast(0)
    }

    /** True for the first open of a calendar day; [lastDay] is -1 when there was none. */
    fun isNewDay(lastDay: Long, today: Long): Boolean = lastDay < 0L || today > lastDay

    /** Days since the previous visit; 0 for the first visit ever. */
    fun gapDays(lastDay: Long, today: Long): Int =
        if (lastDay < 0L) 0 else (today - lastDay).toInt().coerceAtLeast(0)

    /** Milestones passed by [dayIndex] that were not logged yet, in order. */
    fun newMilestones(dayIndex: Int, alreadyLogged: Set<Int>): List<Int> =
        MILESTONES.filter { it <= dayIndex && it !in alreadyLogged }
}
