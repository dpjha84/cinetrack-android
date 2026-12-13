package com.example.util

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TonightNudgeRulesTest {
    @Test fun cloudChoicesAreAdoptedOnlyWhenNewerThanThisDevice() {
        assertTrue(AlertChoices.shouldAdoptCloud(localChangedAt = 100, cloudUpdatedAt = 200))
        assertEquals(false, AlertChoices.shouldAdoptCloud(localChangedAt = 300, cloudUpdatedAt = 200))
        assertEquals(false, AlertChoices.shouldAdoptCloud(localChangedAt = 0, cloudUpdatedAt = 0))
    }
}
