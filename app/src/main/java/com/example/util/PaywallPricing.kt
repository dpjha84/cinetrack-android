package com.example.util

/** Paywall maths (unit tested): the annual plan's saving against paying monthly for a year. */
object PaywallPricing {
    /** Below this the badge would oversell a small difference, so it is not shown. */
    const val MIN_SAVING_PERCENT = 5

    /**
     * Whole percent saved by Annual versus 12 × Monthly, rounded down so it never overstates.
     * Null when an amount is unknown, the currencies differ, or the saving is under [MIN_SAVING_PERCENT].
     */
    fun annualSavingPercent(
        monthlyMicros: Long,
        monthlyCurrency: String,
        annualMicros: Long,
        annualCurrency: String
    ): Int? {
        if (monthlyMicros <= 0L || annualMicros <= 0L) return null
        if (monthlyCurrency.isBlank() || !monthlyCurrency.equals(annualCurrency, ignoreCase = true)) return null
        val yearOfMonthly = monthlyMicros * 12
        if (annualMicros >= yearOfMonthly) return null
        val percent = ((yearOfMonthly - annualMicros) * 100 / yearOfMonthly).toInt()
        return percent.takeIf { it >= MIN_SAVING_PERCENT }
    }

    /** How many months of Monthly the annual price buys, rounded up (e.g. "the price of 6 months"). */
    fun annualInMonths(monthlyMicros: Long, annualMicros: Long): Int? {
        if (monthlyMicros <= 0L || annualMicros <= 0L) return null
        val months = (annualMicros + monthlyMicros - 1) / monthlyMicros
        return months.toInt().takeIf { it in 1..11 }
    }
}
