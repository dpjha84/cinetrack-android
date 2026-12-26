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
        // Saw the 5.9 sheet on 1029; later 5.9 builds keep SHEET_VERSION at 1029
        assertFalse(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1029))
        assertFalse(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1030))
    }

    @Test fun someoneOn58GetsThe59Sheet() {
        // 5.8 stored 1026 or 1027 when its sheet was dismissed, 5.8.1 stored 1028
        for (seen in 1026..1028) assertTrue(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = seen))
    }

    @Test fun someoneUpdatingFromBefore55StillSeesIt() {
        assertTrue(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1016))
    }
}
