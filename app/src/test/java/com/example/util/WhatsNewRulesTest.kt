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
        // Saw the 5.8 sheet on 1026; a 5.8.x bug fix keeps SHEET_VERSION at 1026
        assertFalse(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1026))
        assertFalse(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1027))
    }

    @Test fun someoneOn57GetsThe58Sheet() {
        // 5.7 stored 1025 when its sheet was dismissed
        assertTrue(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1025))
    }

    @Test fun someoneUpdatingFromBefore55StillSeesIt() {
        assertTrue(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1016))
    }
}
