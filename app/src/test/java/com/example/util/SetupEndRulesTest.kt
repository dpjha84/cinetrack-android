package com.example.util

import com.example.util.SetupEndRules.Next
import org.junit.Assert.assertEquals
import org.junit.Test

class SetupEndRulesTest {
    @Test fun aNewPersonWithAppsStartsOnTonight() =
        assertEquals(Next.TONIGHT, SetupEndRules.afterSignIn(hasApps = true, libraryEmpty = true))

    @Test fun aReturningPersonGoesHome() =
        assertEquals(Next.HOME, SetupEndRules.afterSignIn(hasApps = true, libraryEmpty = false))

    @Test fun withoutAppsTheQuestionComesFirst() {
        assertEquals(Next.ASK_APPS, SetupEndRules.afterSignIn(hasApps = false, libraryEmpty = true))
        assertEquals(Next.ASK_APPS, SetupEndRules.afterSignIn(hasApps = false, libraryEmpty = false))
    }
}
