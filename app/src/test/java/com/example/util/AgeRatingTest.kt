package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgeRatingTest {
    @Test fun certificatesBecomeAges() {
        val expected = mapOf("U" to 0, "UA" to 12, "UA 16+" to 16, "UA 7+" to 7, "A" to 18, "18+" to 18, "PG-13" to 13, "PG" to 8,
            "R" to 17, "NC-17" to 17, "TV-MA" to 18, "TV-14" to 14, "TV-Y7" to 7, "12A" to 12, "MA15+" to 15, "NR" to null, "" to null, null to null)
        expected.forEach { (cert, age) -> assertEquals("$cert", age, AgeRating.minAge(cert)) }
    }

    @Test fun theUsersCountryDecidesThenTheUs() {
        val c = listOf("US" to "R", "IN" to "", "IN" to "UA", "DE" to "16")
        assertEquals(12, AgeRating.forRegion(c, "in"))
        assertEquals(17, AgeRating.forRegion(c, "FR"))
        assertEquals(null, AgeRating.forRegion(listOf("DE" to "16"), "IN"))
    }

    @Test fun smallChildrensShows() {
        assertTrue(AgeRating.isForSmallChildren(listOf("US" to "TV-Y7")))
        assertFalse(AgeRating.isForSmallChildren(listOf("US" to "TV-G")))
    }
}
