package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GuestBackupRulesTest {
    @Test
    fun asksOncePerMilestone() {
        assertNull(GuestBackupRules.milestoneToAsk(4, 0))
        assertEquals(5, GuestBackupRules.milestoneToAsk(5, 0))
        assertNull(GuestBackupRules.milestoneToAsk(9, 5))
        assertEquals(15, GuestBackupRules.milestoneToAsk(16, 5))
        // Someone who jumped past two milestones is asked once, for the highest.
        assertEquals(40, GuestBackupRules.milestoneToAsk(41, 5))
        assertNull(GuestBackupRules.milestoneToAsk(100, 40))
    }
}
