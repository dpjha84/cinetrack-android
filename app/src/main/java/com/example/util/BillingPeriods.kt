package com.example.util

/**
 * How often someone pays for a streaming app: every 1, 3, 6 or 12 months (unit tested).
 * Prices are stored as monthly amounts; the period only says how the person entered them,
 * so the editor can show the amount they actually pay.
 */
object BillingPeriods {
    const val MONTHLY = 1
    val OPTIONS = listOf(1, 3, 6, 12)

    fun normalize(months: Int?): Int = months?.takeIf { it in OPTIONS } ?: MONTHLY

    fun toMonthly(amount: Float, months: Int): Float = amount / normalize(months)

    fun fromMonthly(monthly: Float, months: Int): Float = monthly * normalize(months)

    /** Only non-monthly periods are stored: "IN|Netflix=3;US|Hulu=12". */
    fun encode(periods: Map<String, Int>): String =
        periods.filterValues { normalize(it) != MONTHLY }.entries.joinToString(";") { "${it.key}=${it.value}" }

    fun decode(encoded: String): Map<String, Int> =
        encoded.split(";").mapNotNull { entry ->
            val months = entry.substringAfterLast('=', "").toIntOrNull()?.takeIf { it in OPTIONS && it != MONTHLY }
            months?.let { entry.substringBeforeLast('=') to it }
        }.toMap()

    /** Before 5.6 only "annual" existed, stored as a set of price keys. */
    fun fromLegacyAnnualKeys(keys: Set<String>): Map<String, Int> = keys.associateWith { 12 }

    /** Short label for chips and price lines. */
    fun label(months: Int): String = when (normalize(months)) {
        1 -> "Monthly"
        3 -> "3 months"
        6 -> "6 months"
        else -> "Yearly"
    }

    /** "/mo", "/3 mo", "/6 mo", "/yr", appended to an amount. */
    fun perSuffix(months: Int): String = when (normalize(months)) {
        1 -> "/mo"
        12 -> "/yr"
        else -> "/${normalize(months)} mo"
    }
}
