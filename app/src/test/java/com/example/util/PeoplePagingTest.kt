package com.example.util

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeoplePagingTest {
    /** People stored per page, standing in for the popular_people table. */
    private class Store(vararg pages: Pair<Int, Int>) {
        val stored = pages.toMap().toMutableMap()
        val asked = mutableListOf<Int>()

        suspend fun load(newOnPage: (Int) -> Int?): Boolean = PeoplePaging.loadMore(
            storedPage = { stored.filterValues { it > 0 }.keys.maxOrNull() ?: 0 },
            storedCount = { stored.values.sum() },
            fetchPage = { page ->
                asked += page
                newOnPage(page)?.let { stored[page] = it } != null
            }
        )
    }

    @Test fun startsAfterThePagesHomeAlreadyRead() = runTest {
        val store = Store(1 to 6, 2 to 7)
        assertTrue(store.load { 12 })
        assertEquals(listOf(3), store.asked)
    }

    @Test fun readsOnWhenPagesHaveFewPeople() = runTest {
        val store = Store(1 to 13)
        assertTrue(store.load { 5 })
        assertEquals(listOf(2, 3, 4), store.asked)
    }

    @Test fun aPageOfRepeatsDoesNotEndTheList() = runTest {
        val store = Store(1 to 13)
        assertTrue(store.load { if (it == 2) 0 else 12 })
        assertEquals(listOf(2, 3), store.asked)
    }

    @Test fun stopsAfterFourPagesButKeepsLoadMore() = runTest {
        val store = Store(1 to 13)
        assertTrue(store.load { 0 })
        assertEquals(listOf(2, 3, 4, 5), store.asked)
    }

    @Test fun aFailedPageCanBeTriedAgain() = runTest {
        val store = Store(1 to 13)
        assertTrue(store.load { null })
        assertTrue(store.load { 12 })
        assertEquals(listOf(2, 2), store.asked)
    }

    @Test fun startsOverAfterARefreshClearsTheStore() = runTest {
        val store = Store(1 to 6, 9 to 10)
        store.stored.clear()
        store.stored[1] = 6
        store.load { 12 }
        assertEquals(listOf(2), store.asked)
    }

    @Test fun endsAtTheLastPage() = runTest {
        val store = Store(PeoplePaging.LAST_PAGE to 10)
        assertFalse(store.load { 12 })
        assertEquals(emptyList<Int>(), store.asked)
        assertFalse(Store(PeoplePaging.LAST_PAGE - 1 to 10).load { 12 })
    }
}
