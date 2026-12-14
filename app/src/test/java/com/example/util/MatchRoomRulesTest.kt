package com.example.util

import com.example.data.billing.MonetizationQuotaPolicy
import com.example.data.billing.QuotaCharge
import com.example.data.model.MatchCandidateCard
import com.example.data.model.MatchRoomState
import com.example.data.model.MonetizationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchRoomRulesTest {

    private fun card(id: String) = MatchCandidateCard(id, "Title $id", 2024, "MOVIE", "", 7f, "", "")

    private fun room(
        participants: List<String> = listOf("a", "b", "c"),
        swipes: Map<String, Set<String>> = emptyMap(),
        createdAt: Long = 0L,
        lastActivityAt: Long = 0L
    ) = MatchRoomState(
        roomCode = "AB23CD", hostUid = "a", hostName = "A", regionCode = "US",
        selectedProviders = emptyList(), status = "OPEN", participantUids = participants,
        candidates = listOf(card("m1"), card("m2"), card("m3"), card("m4")),
        swipesByUid = swipes, matchedMediaId = null, matchedTitle = null, matchedPosterUrl = null,
        createdAt = createdAt, lastActivityAt = lastActivityAt
    )

    @Test
    fun extractRoomCode_findsCodeInTypedTextOrPastedInvite() {
        assertEquals("AB23CD", MatchRoomRules.extractRoomCode(" ab23cd "))
        val invite = "Join my WatchPilot Swipe Match room. Room code: XY78QR\nOpen WatchPilot, tap Swipe Match " +
            "and enter the code. Get it here: https://play.google.com/store/apps/details?id=com.example" +
            "&referrer=utm_source%3Dmatch_room%26utm_medium%3Dshare%26utm_content%3DXY78QR"
        assertEquals("XY78QR", MatchRoomRules.extractRoomCode(invite))
        assertEquals("KM45TZ", MatchRoomRules.extractRoomCode("try KM45TZ tonight"))
        assertNull(MatchRoomRules.extractRoomCode("no code in here at all"))
        assertNull(MatchRoomRules.extractRoomCode("ABC12"))
    }

    @Test
    fun inviteCodeFromReferrer_onlyAcceptsMatchRoomInvites() {
        assertEquals(
            "AB23CD",
            MatchRoomRules.inviteCodeFromReferrer("utm_source=match_room&utm_medium=share&utm_content=ab23cd")
        )
        assertNull(MatchRoomRules.inviteCodeFromReferrer("utm_source=google-play&utm_medium=organic"))
        assertNull(MatchRoomRules.inviteCodeFromReferrer("utm_source=wrapped&utm_content=AB23CD"))
        assertNull(MatchRoomRules.inviteCodeFromReferrer("utm_source=match_room&utm_content=bad"))
        assertNull(MatchRoomRules.inviteCodeFromReferrer(null))
    }

    @Test
    fun shareLink_carriesRoomCodeThatReferrerParsingReadsBack() {
        val link = AppStoreActions.shareLink("com.example", MatchRoomRules.INVITE_SOURCE, "AB23CD")
        val referrer = java.net.URLDecoder.decode(link.substringAfter("&referrer="), "UTF-8")
        assertEquals("AB23CD", MatchRoomRules.inviteCodeFromReferrer(referrer))
        assertFalse(AppStoreActions.shareLink("com.example", "wrapped").contains("utm_content"))
    }

    @Test
    fun isExpired_usesLatestActivity() {
        val day = MatchRoomRules.ROOM_IDLE_EXPIRY_MS
        assertFalse(MatchRoomRules.isExpired(room(createdAt = 1_000L), 1_000L + day))
        assertTrue(MatchRoomRules.isExpired(room(createdAt = 1_000L), 1_001L + day))
        assertFalse(MatchRoomRules.isExpired(room(createdAt = 1_000L, lastActivityAt = 1_000L + day), 2_000L + day))
        assertFalse(MatchRoomRules.isExpired(room(), Long.MAX_VALUE))
    }

    @Test
    fun mostLiked_countsOnlyParticipantsAndOrdersByLikesThenDeck() {
        val tallies = MatchRoomRules.mostLiked(
            room(
                swipes = mapOf(
                    "a" to setOf("m3", "m2"),
                    "b" to setOf("m2", "m4"),
                    "c" to setOf("m3"),
                    "left" to setOf("m4", "m4x")
                )
            )
        )
        assertEquals(listOf("m2", "m3", "m4"), tallies.map { it.card.id })
        assertEquals(listOf(2, 2, 1), tallies.map { it.likes })
        assertTrue(MatchRoomRules.mostLiked(room()).isEmpty())
    }

    @Test
    fun matchRoomCharge_isRefundedWhenRoomCannotBeCreated() {
        val fresh = MonetizationState(quotaYearMonth = "2026-12", rewardedLastDayKey = "2026-12-02", rewardedMonthKey = "2026-12")
        assertEquals(QuotaCharge.FREE_QUOTA, MonetizationQuotaPolicy.matchRoomHostCharge(fresh, "2026-12-02", "2026-12"))
        assertEquals(QuotaCharge.NONE, MonetizationQuotaPolicy.matchRoomHostCharge(fresh.copy(isPro = true), "2026-12-02", "2026-12"))

        val used = fresh.copy(matchRoomsHosted = 1, rewardedTrialCredits = 1)
        assertEquals(QuotaCharge.TRIAL_CREDIT, MonetizationQuotaPolicy.matchRoomHostCharge(used, "2026-12-02", "2026-12"))

        val refunded = MonetizationQuotaPolicy.refundMatchRoomHost(used, QuotaCharge.FREE_QUOTA, "2026-12", "2026-12-02", "2026-12")
        assertEquals(0, refunded.matchRoomsHosted)
        // A charge from last month is not handed back on top of the new month's quota.
        val nextMonth = MonetizationQuotaPolicy.refundMatchRoomHost(used, QuotaCharge.FREE_QUOTA, "2026-11", "2026-12-02", "2026-12")
        assertEquals(1, nextMonth.matchRoomsHosted)

        val creditBack = MonetizationQuotaPolicy.refundMatchRoomHost(used, QuotaCharge.TRIAL_CREDIT, "2026-12", "2026-12-02", "2026-12")
        assertEquals(2, creditBack.rewardedTrialCredits)
    }
}
