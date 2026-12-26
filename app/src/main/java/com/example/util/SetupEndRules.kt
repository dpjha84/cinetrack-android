package com.example.util

/** Where first setup goes once someone is signed in on Welcome (unit tested). */
object SetupEndRules {
    enum class Next { ASK_APPS, TONIGHT, HOME }

    /**
     * [libraryEmpty] must be read after the account's library has been restored, or a returning
     * person looks new. New people always start on Tonight; only a library of their own leads Home.
     */
    fun afterSignIn(hasApps: Boolean, libraryEmpty: Boolean): Next = when {
        !hasApps -> Next.ASK_APPS
        libraryEmpty -> Next.TONIGHT
        else -> Next.HOME
    }
}
