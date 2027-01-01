package com.example.util

import com.example.data.local.SampleMediaData
import org.junit.Assert.assertEquals
import org.junit.Test

class FirstPicksTest {
    private val picks = SampleMediaData.getInitialCatalog().take(6).map { TonightPick(it, 5f, "", listOf("Netflix"), emptySet()) }

    @Test fun shownPicksStayInPlaceWhenABetterOneArrives() {
        val first = FirstPicks.next(emptyList(), listOf(picks[2]))
        assertEquals(listOf(picks[2]), first)
        assertEquals(listOf(picks[2], picks[0], picks[1]), FirstPicks.next(first, picks))
    }

    @Test fun onlyTheFirstPageFillsWhileLooking() {
        assertEquals(picks.take(3), FirstPicks.next(emptyList(), picks))
        assertEquals(picks.take(3), FirstPicks.next(picks.take(3), picks.reversed()))
    }

    @Test fun theFullListKeepsWhatWasShownAndRepeatsNothing() {
        val shown = listOf(picks[4], picks[1])
        assertEquals(listOf(picks[4], picks[1], picks[0], picks[2], picks[3], picks[5]), FirstPicks.finish(shown, picks))
        assertEquals("a quick answer keeps its ranking", picks, FirstPicks.finish(emptyList(), picks))
        assertEquals("nothing more found", shown, FirstPicks.finish(shown, emptyList()))
    }

    @Test fun waitsAreGrouped() {
        assertEquals(
            listOf("under 1 s", "1-3 s", "3-6 s", "6-10 s", "10-20 s", "over 20 s"),
            listOf(999L, 1_000L, 5_999L, 6_000L, 19_999L, 20_000L).map(FirstPicks::waitGroup)
        )
    }
}
