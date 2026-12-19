package com.example.util

/**
 * Which pages "Popular People > See all" reads next (unit tested). Home also reads pages to fill its
 * own row, and a refresh starts over from page 1, so the next page always follows what is stored.
 */
object PeoplePaging {
    const val LAST_PAGE = 40
    const val MIN_NEW_PEOPLE = 12
    const val MAX_PAGES_PER_LOAD = 4

    /**
     * Reads on until [MIN_NEW_PEOPLE] people were added. PeopleQuality leaves some pages with only a
     * few people, and a page can repeat people already stored; neither means the list has ended.
     * A page that can't be read stops this load only, so the person can try again.
     *
     * @return false when the last page was reached, so there is nothing more to load
     */
    suspend fun loadMore(
        storedPage: suspend () -> Int,
        storedCount: suspend () -> Int,
        fetchPage: suspend (page: Int) -> Boolean
    ): Boolean {
        val before = storedCount()
        var page = storedPage()
        repeat(MAX_PAGES_PER_LOAD) {
            page = maxOf(page, storedPage()) + 1
            if (page > LAST_PAGE) return false
            if (!fetchPage(page)) return true
            if (storedCount() - before >= MIN_NEW_PEOPLE) return page < LAST_PAGE
        }
        return page < LAST_PAGE
    }
}
