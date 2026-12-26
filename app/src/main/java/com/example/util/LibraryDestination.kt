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

/** Something the user just changed, to confirm on screen with a link to the [tab] that lists it. */
sealed interface LibraryNotice {
    /** Null when there is no tab to show, as after removing a title. */
    val tab: LibraryTab?

    /** Set when the change can be undone from the message. */
    val undoToken: Long?

    data class Status(
        val status: WatchStatus,
        override val tab: LibraryTab,
        /** Set when this is a show being watched that has no episode alert yet. */
        val alertShowId: String? = null,
        /** True when new-episode alerts were switched on for this show automatically. */
        val alertsTurnedOn: Boolean = false,
        override val undoToken: Long? = null,
        val mediaId: String? = null,
        /** Asked in the same message, with buttons that answer it. */
        val question: MomentAsk.Question? = null
    ) : LibraryNotice

    /** Only the question: a series ticked on the titles page, asked once back on Home. */
    data class AskEpisodes(val showId: String, val title: String) : LibraryNotice {
        override val tab: LibraryTab? = null
        override val undoToken: Long? = null
    }

    /** Back from a streaming app with this title: "Watching it?", or for a film "Watched it?". */
    data class AskStarted(val mediaId: String, val title: String, val isMovie: Boolean) : LibraryNotice {
        override val tab: LibraryTab? = null
        override val undoToken: Long? = null
    }

    data object FavoriteTitle : LibraryNotice {
        override val tab = LibraryTab.FAVORITES
        override val undoToken: Long? = null
    }

    data class FavoritePerson(val name: String) : LibraryNotice {
        override val tab = LibraryTab.FAVORITES
        override val undoToken: Long? = null
    }

    data class Removed(override val undoToken: Long?, val fromWatchlist: Boolean = false) : LibraryNotice {
        override val tab: LibraryTab? = null
    }

    /** Several episodes ticked at once, up to [season] x [episode]. */
    data class EpisodesMarked(
        val count: Int,
        val season: Int,
        val episode: Int,
        override val tab: LibraryTab,
        override val undoToken: Long?
    ) : LibraryNotice
}
