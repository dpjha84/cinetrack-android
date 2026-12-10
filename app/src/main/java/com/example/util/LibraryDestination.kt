package com.example.util

import com.example.data.model.WatchStatus
import com.example.ui.viewmodel.LibraryTab

/** The Library tab where a title with [status] is listed; null when it left the library. */
fun libraryTabFor(status: WatchStatus): LibraryTab? = when (status) {
    WatchStatus.PLAN_TO_WATCH -> LibraryTab.PLAN_TO_WATCH
    WatchStatus.WATCHING -> LibraryTab.WATCHING
    WatchStatus.COMPLETED -> LibraryTab.COMPLETED
    // These two have no tab of their own.
    WatchStatus.ON_HOLD, WatchStatus.DROPPED -> LibraryTab.ALL_TRACKED
    WatchStatus.NONE -> null
}

/** Something the user just added, to confirm on screen with a link to the [tab] that lists it. */
sealed interface LibraryNotice {
    val tab: LibraryTab

    data class Status(
        val status: WatchStatus,
        override val tab: LibraryTab,
        /** Set when this is a show being watched that has no episode alert yet. */
        val alertShowId: String? = null,
        /** True when new-episode alerts were switched on for this show automatically. */
        val alertsTurnedOn: Boolean = false
    ) : LibraryNotice

    data object FavoriteTitle : LibraryNotice {
        override val tab = LibraryTab.FAVORITES
    }

    data class FavoritePerson(val name: String) : LibraryNotice {
        override val tab = LibraryTab.FAVORITES
    }
}
