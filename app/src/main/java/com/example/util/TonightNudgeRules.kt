package com.example.util

import java.util.Calendar

object TonightNudgeRules {
    const val MESSAGE = "It's Friday evening. Get a pick that is streaming on your apps tonight."

    /** Milliseconds from [now] until the next Friday at 18:00 on the device clock. */
    fun delayUntilFridayEvening(now: Calendar): Long {
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 18)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            while (get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY || timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return next.timeInMillis - now.timeInMillis
    }
}
