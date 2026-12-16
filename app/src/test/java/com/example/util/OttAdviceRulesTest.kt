package com.example.util

import com.example.data.model.OttAuditItem
import com.example.data.model.OttMoneySaverSummary
import com.example.data.model.OttRecommendation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OttAdviceRulesTest {
    private fun item(name: String, rec: OttRecommendation, n: Int = 0, preview: List<String> = emptyList()) =
        OttAuditItem(name, 199f, n, preview, rec, displayName = name)

    private fun summary(vararg items: OttAuditItem, total: Int = 5) = OttMoneySaverSummary(
        subscribedCount = items.size,
        items = items.toList(),
        totalAuditedWatchlistCount = total,
        potentialMonthlySavingsLabel = "₹199"
    )

    @Test
    fun noAppsNoHeadline() {
        assertNull(OttAdviceRules.headline(OttMoneySaverSummary()))
    }

    @Test
    fun pauseComesFirst() {
        val s = summary(item("Hulu", OttRecommendation.PAUSE_AND_SAVE), item("Netflix", OttRecommendation.KEEP_ACTIVE, 4, listOf("A")))
        assertEquals("Pause Hulu and save about ₹199 a month.", OttAdviceRules.headline(s))
    }

    @Test
    fun noPauseAdviceUntilThreeTitlesAreSaved() {
        // A new user who just added Netflix with nothing saved must not be told to pause it.
        listOf(0, 2).forEach { n ->
            val s = summary(item("Netflix", OttRecommendation.PAUSE_AND_SAVE), total = n)
            assertEquals(
                "Save a few titles you want to watch, and Money saver will show which of your apps are worth paying for.",
                OttAdviceRules.headline(s)
            )
        }
        assertTrue(OttAdviceRules.headline(summary(item("Netflix", OttRecommendation.PAUSE_AND_SAVE), total = 3))!!.startsWith("Pause Netflix"))
    }

    @Test
    fun keepsEverythingWhenAllUsed() {
        val s = summary(item("Netflix", OttRecommendation.KEEP_ACTIVE, 4, listOf("A")))
        assertTrue(OttAdviceRules.headline(s)!!.startsWith("Every app you pay for has something waiting"))
    }

    @Test
    fun reasonsAreSpecific() {
        val pause = OttAdviceRules.reason(item("Hulu", OttRecommendation.PAUSE_AND_SAVE), "₹199", "IN")
        assertEquals("Nothing on your watchlist or in progress streams here in IN. Pausing saves about ₹199 a month.", pause)
        val rotate = OttAdviceRules.reason(item("Zee5", OttRecommendation.CONSIDER_ROTATING, 1, listOf("Show")), "₹299", "IN")
        assertEquals("Only 1 title waiting: Show. Watch it, then pause.", rotate)
    }

    @Test
    fun picksOneLogoPerServiceAndPrefersTheExactName() {
        val logos = OttAdviceRules.pickLogos(
            listOf(
                "Netflix Kids" to "/kids.jpg",
                "Netflix" to "/netflix.jpg",
                "Amazon Prime Video" to "/prime.jpg",
                "Some Other App" to "/other.jpg"
            )
        )
        assertEquals("/netflix.jpg", logos["Netflix"])
        assertEquals("/prime.jpg", logos["Prime Video"])
        assertNull(logos["Hulu"])
    }

    @Test
    fun picksProviderIdsAndIgnoresLookAlikes() {
        val ids = OttAdviceRules.pickBest(
            listOf("Cinemax" to 1, "Netflix" to 8, "Amazon Prime Video" to 9, "Netflix Kids" to 175)
        )
        assertEquals(8, ids["Netflix"])
        assertEquals(9, ids["Prime Video"])
        assertNull(ids["Max"])
    }

    @Test
    fun ranksAppsByRegionPopularityThenFallbackOrder() {
        val order = OttAdviceRules.rankByPopularity(
            priorities = listOf("Netflix" to 7, "Amazon Prime Video" to 4, "Netflix" to 2, "Cinemax" to 0),
            fallbackOrder = listOf("Max", "Prime Video", "Apple TV+", "Netflix")
        )
        // Lowest priority per app wins, look-alikes ("Cinemax") don't rank "Max", unranked apps keep fallback order.
        assertEquals(listOf("Netflix", "Prime Video", "Max", "Apple TV+"), order)
    }
}
