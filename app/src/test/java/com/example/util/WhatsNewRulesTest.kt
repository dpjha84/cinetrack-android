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
        // Saw the 5.10 sheet on 1041; later 5.10 builds keep SHEET_VERSION at 1041
        assertFalse(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1041))
        assertFalse(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1042))
    }

    @Test fun someoneOn59GetsThe510Sheet() {
        // 5.9 stored 1029 to 1040 when its sheet was dismissed
        for (seen in 1029..1040) assertTrue(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = seen))
    }

    @Test fun theSheetIsNeverNewerThanTheApp() {
        assertTrue(WhatsNewRules.SHEET_VERSION <= com.example.BuildConfig.VERSION_CODE)
    }

    @Test fun someoneUpdatingFromBefore55StillSeesIt() {
        assertTrue(WhatsNewRules.shouldShow(onboardingCompleted = true, seenVersion = 1016))
    }
}
