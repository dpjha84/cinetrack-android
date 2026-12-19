package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Test

class InstallSourceRulesTest {

    @Test
    fun playOrganicReferrerKeepsSourceAndMedium() {
        val src = InstallSourceRules.fromReferrer("utm_source=google-play&utm_medium=organic")
        assertEquals("google_play", src.source)
        assertEquals("organic", src.medium)
    }

    @Test
    fun matchInviteReferrerIsItsOwnSource() {
        val link = MatchRoomRules.INVITE_SOURCE
        val src = InstallSourceRules.fromReferrer("utm_source=$link&utm_medium=share&utm_content=AB23CD")
        assertEquals("match_room", src.source)
        assertEquals("share", src.medium)
    }

    @Test
    fun googleAdsClickWithoutUtmCountsAsGoogleAds() {
        val src = InstallSourceRules.fromReferrer("gclid=Cj0KCQiA123&other=1")
        assertEquals("google_ads", src.source)
        assertEquals("cpc", src.medium)
    }

    @Test
    fun missingOrEmptyReferrerIsUnknown() {
        assertEquals(InstallSourceRules.Source("unknown", "unknown"), InstallSourceRules.fromReferrer(null))
        assertEquals(InstallSourceRules.Source("unknown", "unknown"), InstallSourceRules.fromReferrer(""))
    }

    @Test
    fun valuesAreCleanedAndCappedForGa4() {
        val long = "a".repeat(60)
        val src = InstallSourceRules.fromReferrer("utm_source=Indie%20Hackers!&utm_medium=$long")
        assertEquals("indie_hackers", src.source)
        assertEquals(36, src.medium.length)
    }
}
