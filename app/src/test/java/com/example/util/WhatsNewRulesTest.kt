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
        // Saw it on 1017; 5.5.1 (1018) keeps SHEET_VERSION at 1017
        assertFalse(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1017))
        assertFalse(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1018))
    }

    @Test fun someoneUpdatingFromBefore55StillSeesIt() {
        assertTrue(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1016))
    }
}
