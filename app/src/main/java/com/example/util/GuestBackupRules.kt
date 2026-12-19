package com.example.util

/** When a guest is asked to sign in and back up the library they keep on this phone (unit tested). */
object GuestBackupRules {
    /** Library sizes at which we ask, once each. */
    val MILESTONES = listOf(5, 15, 40)

    /** The milestone to ask about now, or null. [askedAt] is the last milestone already asked. */
    fun milestoneToAsk(librarySize: Int, askedAt: Int): Int? =
        MILESTONES.lastOrNull { librarySize >= it }?.takeIf { it > askedAt }

    fun message(librarySize: Int): String =
        "Save your $librarySize titles. Sign in free so they're safe if you change or reset your phone."
}
