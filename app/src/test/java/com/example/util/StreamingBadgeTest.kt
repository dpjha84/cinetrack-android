package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamingBadgeTest {
    private val netflix = "Netflix" to "nf.png"
    private val prime = "Amazon Prime Video" to "pv.png"
    private val tubi = "Tubi TV" to "tubi.png"
    private val channel = "Sonyliv Amazon Channel" to "ch.png"

    @Test fun anyAppCountsEvenIfNotTheUsers() {
        assertEquals("nf.png", StreamingBadge.pick(listOf(netflix), emptyList(), userApps = setOf("Hulu")))
    }

    @Test fun theUsersOwnAppWinsWhenOnSeveral() {
        assertEquals("pv.png", StreamingBadge.pick(listOf(netflix, prime), emptyList(), userApps = setOf("Prime Video")))
    }

    @Test fun subscriptionBeforeFreeUnlessFreeIsTheUsers() {
        assertEquals("nf.png", StreamingBadge.pick(listOf(netflix), listOf(tubi), userApps = emptySet()))
        assertEquals("tubi.png", StreamingBadge.pick(emptyList(), listOf(tubi), userApps = emptySet()))
    }

    @Test fun addOnChannelsAndMissingLogosAreSkipped() {
        assertNull(StreamingBadge.pick(listOf(channel), emptyList(), userApps = emptySet()))
        assertNull(StreamingBadge.pick(listOf("Netflix" to null), emptyList(), userApps = emptySet()))
        assertNull(StreamingBadge.pick(emptyList(), emptyList(), userApps = emptySet()))
    }
}
