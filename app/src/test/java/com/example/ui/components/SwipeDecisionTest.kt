package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwipeDecisionTest {
    @Test
    fun farEnoughRightIsWatchTonight() = assertEquals(true, swipeDecision(300f, 1000f))

    @Test
    fun farEnoughLeftIsPass() = assertEquals(false, swipeDecision(-300f, 1000f))

    @Test
    fun shortDragSnapsBack() {
        assertNull(swipeDecision(299f, 1000f))
        assertNull(swipeDecision(-120f, 1000f))
        assertNull(swipeDecision(500f, 0f))
    }
}
