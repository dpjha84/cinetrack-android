package com.example.util

import com.example.ui.components.isBeyondWatchlist
import com.example.ui.components.quickButtonLabel
import com.example.ui.viewmodel.LibraryTab
import com.example.data.model.WatchStatus
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAndWrappedTest {
    @Test
    fun themeFollowsTheSystemUnlessTheUserChose() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.from(null, null))
        assertEquals(ThemeMode.DARK, ThemeMode.from(null, true))
        assertEquals(ThemeMode.LIGHT, ThemeMode.from(null, false))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.from("SYSTEM", true))
        assertTrue(ThemeMode.SYSTEM.isDark(true))
        assertFalse(ThemeMode.SYSTEM.isDark(false))
        assertFalse(ThemeMode.LIGHT.isDark(true))
    }

    @Test
    fun wrappedIsPromotedOnlyInDecemberAndJanuary() {
        val utc = TimeZone.getTimeZone("UTC")
        fun at(month: Int) = Calendar.getInstance(utc).apply {
            clear()
            set(2026, month, 15)
        }.timeInMillis
        assertTrue(YearWrapped.isSeason(at(Calendar.DECEMBER), utc))
        assertTrue(YearWrapped.isSeason(at(Calendar.JANUARY), utc))
        assertFalse(YearWrapped.isSeason(at(Calendar.NOVEMBER), utc))
    }

    @Test
    fun everyStatusLeadsToALibraryTab() {
        assertEquals(LibraryTab.PLAN_TO_WATCH, libraryTabFor(WatchStatus.PLAN_TO_WATCH))
        assertEquals(LibraryTab.WATCHING, libraryTabFor(WatchStatus.WATCHING))
        assertEquals(LibraryTab.COMPLETED, libraryTabFor(WatchStatus.COMPLETED))
        assertEquals(LibraryTab.ALL_TRACKED, libraryTabFor(WatchStatus.DROPPED))
        assertEquals(null, libraryTabFor(WatchStatus.NONE))
    }

    @Test
    fun quickButtonNamesTheRealStatus() {
        assertEquals("+ Watchlist", WatchStatus.NONE.quickButtonLabel("+ Watchlist"))
        assertEquals("In Watchlist", WatchStatus.PLAN_TO_WATCH.quickButtonLabel("+ Watchlist"))
        assertEquals("Completed", WatchStatus.COMPLETED.quickButtonLabel("+ Watchlist"))
        assertEquals(false, WatchStatus.PLAN_TO_WATCH.isBeyondWatchlist)
        assertEquals(true, WatchStatus.COMPLETED.isBeyondWatchlist)
    }
}
