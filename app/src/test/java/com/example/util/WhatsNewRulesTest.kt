package com.example.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewRulesTest {
    @Test fun anUpdatedUserSeesItOnce() {
        assertTrue(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 0, sheetVersion = 1017))
        assertFalse(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1017, sheetVersion = 1017))
    }

    @Test fun aFreshInstallNeverSeesIt() {
        assertFalse(WhatsNewRules.shouldShow(onboardingCompleted = false, seenVersion = 0, sheetVersion = 1017))
    }

    @Test fun aLaterReleaseShowsItAgain() {
        assertTrue(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1017, sheetVersion = 1020))
    }

    @Test fun aBugFixReleaseDoesNotShowTheSameSheetAgain() {
        // Saw the 5.6 sheet on 1019; a 5.6.x bug fix keeps SHEET_VERSION at 1019
        assertFalse(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1019))
        // Someone who saw the 5.5 sheet gets the 5.6 one
        assertTrue(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1017))
    }

    @Test fun someoneUpdatingFromBefore55StillSeesIt() {
        assertTrue(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1016))
    }
}
