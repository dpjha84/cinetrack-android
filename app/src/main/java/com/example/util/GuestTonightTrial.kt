package com.example.util

import android.content.Context

/**
 * Guests get [FREE_SESSIONS] Tonight sessions, then a free sign-in gives unlimited picks (decided for
 * 5.8). A session counts only once picks were shown, never just for opening the picker, and the ask
 * comes when Tonight is opened after the last free one, never in the middle of a pick (unit tested).
 *
 * A TV is never limited: signing in with a remote is too much to ask. Callers pass isSignedIn from [unlimited].
 */
object GuestTonightTrial {
    const val FREE_SESSIONS = 3

    private const val PREFS = "watchpilot_guest"
    private const val KEY_USED = "tonight_sessions_used"

    fun unlimited(context: Context, signedIn: Boolean): Boolean = signedIn || Television.isTelevision(context)

    fun remaining(used: Int): Int = (FREE_SESSIONS - used).coerceAtLeast(0)

    /** Signed-in people always can; guests while they have free sessions left. */
    fun canOpen(isSignedIn: Boolean, used: Int): Boolean = isSignedIn || used < FREE_SESSIONS

    /** Whether a session with picks shown should use up one of the guest's free sessions. */
    /** [firstOpening]: Tonight opened by first setup, which isn't one of the free sessions. */
    fun shouldCount(isSignedIn: Boolean, firstPicksInSession: Boolean, firstOpening: Boolean = false): Boolean =
        !isSignedIn && firstPicksInSession && !firstOpening

    /** The line in the picker for a guest, or null for signed-in people. */
    fun note(isSignedIn: Boolean, used: Int): String? {
        if (isSignedIn) return null
        return when (val left = remaining(used)) {
            0 -> "Last free pick · Sign in free for unlimited"
            1 -> "1 free pick left · Sign in free for unlimited"
            else -> "$left free picks left · Sign in free for unlimited"
        }
    }

    fun signInReason(titles: Int): String =
        if (titles > 0) "Sign in free for unlimited picks. Your $titles titles, apps and taste come with you."
        else "Sign in free for unlimited picks. Your apps and taste come with you."

    fun used(context: Context): Int =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_USED, 0)

    /** Records one used session and returns the new count. */
    fun recordSession(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = prefs.getInt(KEY_USED, 0) + 1
        prefs.edit().putInt(KEY_USED, next).apply()
        return next
    }
}
