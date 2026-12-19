package com.example.util

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionalAppsTest {
    @After fun tearDown() = RegionalApps.clear()

    // Roughly TMDB's New Zealand list (name to display priority).
    private val nz = listOf(
        "Netflix" to 0, "Amazon Prime Video" to 1, "Disney Plus" to 2, "Apple TV Store" to 3,
        "Google Play Movies" to 4, "Neon" to 5, "TVNZ+" to 6, "ThreeNow" to 7, "Sky Go" to 8,
        "Netflix Standard with Ads" to 9, "Paramount Plus Apple TV Channel" to 10, "YouTube" to 11,
        "Apple TV+" to 12, "Crunchyroll" to 13, "Hayu Amazon Channel" to 14, "Shudder" to 15
    )

    @Test fun aCountryGetsItsOwnAppsInPopularityOrder() {
        val names = RegionalApps.build(nz).map { it.canonicalName }
        assertEquals(
            listOf("Netflix", "Prime Video", "Disney+ / Hotstar", "Neon", "TVNZ+", "ThreeNow", "Sky Go", "Apple TV+", "Crunchyroll", "Shudder"),
            names
        )
    }

    @Test fun appsTheCountryDoesNotHaveAreLeftOut() {
        val names = RegionalApps.build(nz).map { it.canonicalName }
        listOf("Hulu", "Peacock", "JioCinema", "SonyLIV", "ZEE5", "Max").forEach { assertFalse(it, it in names) }
    }

    @Test fun storesChannelsAndAdTiersAreNotSeparateApps() {
        assertTrue(RegionalApps.isStoreOrChannel("Apple TV Store"))
        assertTrue(RegionalApps.isStoreOrChannel("Hayu Amazon Channel"))
        assertTrue(RegionalApps.isStoreOrChannel("Google Play Movies"))
        assertFalse(RegionalApps.isStoreOrChannel("Showmax"))
        assertEquals(1, RegionalApps.build(nz).count { it.canonicalName == "Netflix" })
    }

    @Test fun showmaxIsNotMax() {
        assertNull(RegionalApps.builtInFor("Showmax"))
        assertEquals("Max", RegionalApps.builtInFor("HBO Max")?.canonicalName)
        RegionalApps.set("ZA", RegionalApps.build(listOf("Netflix" to 0, "Showmax" to 1)))
        assertEquals("Showmax", OttMoneySaverCalculator.canonicalizeProvider("Showmax"))
    }

    @Test fun appsAreRankedByTheirTitlesInTheCountry() {
        // Romania-like: niche worldwide apps rank high in TMDB order but carry few titles there.
        val providers = listOf(
            Triple("Netflix", 0, 8), Triple("Curiosity Stream", 1, 190), Triple("DOCSVILLE", 2, 475),
            Triple("Amazon Prime Video", 3, 119), Triple("Filmzie", 4, 1), Triple("Voyo", 20, 2), Triple("SkyShowtime", 25, 3)
        )
        val counts = mapOf("Netflix" to 6000, "Prime Video" to 3000, "Voyo" to 1200, "SkyShowtime" to 900,
            "Curiosity Stream" to 25, "DOCSVILLE" to 4, "Filmzie" to 0)
        val names = RegionalApps.rank(RegionalApps.candidates(providers), counts).map { it.canonicalName }
        assertEquals(listOf("Netflix", "Prime Video", "Voyo", "SkyShowtime"), names)
    }

    @Test fun withoutCountsTmdbOrderIsUsed() {
        val c = RegionalApps.candidates(listOf(Triple("Netflix", 0, 8), Triple("Voyo", 3, 2)))
        assertEquals(listOf("Netflix", "Voyo"), RegionalApps.rank(c, emptyMap()).map { it.canonicalName })
    }

    @Test fun anAdTierAddsItsIdToTheSameApp() {
        val c = RegionalApps.candidates(listOf(Triple("Netflix", 0, 8), Triple("Netflix Standard with Ads", 5, 1796)))
        assertEquals(1, c.size)
        assertEquals(listOf(8, 1796), c.first().ids)
    }

    @Test fun worldwideNicheAppsAreLeftOutButMajorAppsStay() {
        // South Africa, from TMDB: niche apps listed in 120+ countries, local ones in a few.
        val countries = RegionalApps.countriesByName(listOf(
            "Netflix" to (1..131).map { "C$it" }.toSet(),
            "Sun Nxt" to (1..120).map { "C$it" }.toSet(),
            "Bloodstream" to (1..139).map { "C$it" }.toSet(),
            "IROKOTV" to (1..19).map { "C$it" }.toSet()
        ))
        val providers = listOf(Triple("Netflix", 0, 8), Triple("Sun Nxt", 1, 309), Triple("Bloodstream", 2, 1), Triple("IROKOTV", 3, 2))
        assertEquals(listOf("Netflix", "IROKOTV"), RegionalApps.candidates(providers, countries).map { it.item.canonicalName })
        assertTrue(RegionalApps.isWorldwide("Sun Nxt", countries))
        assertFalse(RegionalApps.isWorldwide("Unknown App", countries))
    }

    @Test fun localAppsAreCapped() {
        val many = (1..20).map { "Local App $it" to it }
        assertEquals(RegionalApps.MAX_LOCAL_APPS, RegionalApps.build(many).size)
    }

    @Test fun theServicesForACountryFollowTheLoadedList() {
        RegionalApps.set("NZ", RegionalApps.build(nz))
        val names = OttMoneySaverCalculator.servicesForRegion("NZ").map { it.canonicalName }
        assertTrue("Neon" in names)
        assertFalse("Hulu" in names)
        // India keeps its own list.
        assertTrue("SonyLIV" in OttMoneySaverCalculator.servicesForRegion("IN").map { it.canonicalName })
    }

    @Test fun theListSurvivesThePhoneCache() {
        val apps = RegionalApps.build(nz)
        assertEquals(apps.map { it.canonicalName }, RegionalApps.decode(RegionalApps.encode(apps)).map { it.canonicalName })
    }

    @Test fun noUsPricesWhereTheAppHasNoPriceList() {
        val netflix = OttMoneySaverCalculator.supportedServices.first { it.canonicalName == "Netflix" }
        assertEquals(0f, OttMoneySaverCalculator.monthlyPriceForRegion(netflix, "NZ"))
        assertEquals(0f, OttMoneySaverCalculator.monthlyPriceForRegion(netflix, "PK"))
        assertEquals(16.49f, OttMoneySaverCalculator.monthlyPriceForRegion(netflix, "CA"))
        assertEquals(199f, OttMoneySaverCalculator.monthlyPriceForRegion(netflix, "IN"))
    }

    @Test fun amountsUseTheCountrysCurrency() {
        assertTrue(OttMoneySaverCalculator.formatAmount(169f, "ZA").startsWith("R"))
        assertEquals("Rs 1,099", OttMoneySaverCalculator.formatAmount(1099f, "PK"))
        assertEquals("CA$16.49", OttMoneySaverCalculator.formatAmount(16.49f, "CA"))
        assertEquals("₹199", OttMoneySaverCalculator.formatAmount(199f, "IN"))
    }
}
