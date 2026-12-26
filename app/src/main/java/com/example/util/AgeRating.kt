package com.example.util

/** Reads a country's age certificate as the youngest age it is meant for. */
object AgeRating {
    private val named = mapOf(
        "G" to 0, "U" to 0, "L" to 0, "TV-Y" to 0, "TV-G" to 0, "ALL" to 0,
        "PG" to 8, "TV-PG" to 8, "UA" to 12, "M" to 15, "R" to 17, "A" to 18, "TV-MA" to 18, "X" to 18
    )

    /** Null when the certificate is missing or unknown ("NR"), never a guess. */
    fun minAge(certificate: String?): Int? {
        val c = certificate?.trim()?.uppercase().orEmpty()
        if (c.isEmpty()) return null
        return named[c] ?: Regex("\\d+").find(c)?.value?.toIntOrNull()?.takeIf { it in 0..21 }
    }

    /** From (country, certificate) pairs: the user's country first, then the US, which TMDB covers best. */
    fun forRegion(certificates: List<Pair<String, String?>>, region: String): Int? =
        listOf(region, "US").firstNotNullOfOrNull { r ->
            certificates.filter { it.first.equals(r, ignoreCase = true) }.firstNotNullOfOrNull { minAge(it.second) }
        }

    /** Made for small children (US "TV-Y" and "TV-Y7"). */
    fun isForSmallChildren(certificates: List<Pair<String, String?>>): Boolean =
        certificates.any { it.first == "US" && it.second?.trim()?.uppercase()?.startsWith("TV-Y") == true }
}
