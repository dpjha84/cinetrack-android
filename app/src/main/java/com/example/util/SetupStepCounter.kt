package com.example.util

import com.example.util.SetupChecklist.Step

/**
 * Finds the setup steps that got done, for `setup_step_done`. It outlives the Home screen: the taste
 * and titles pages replace Home, and titles are added on other tabs, so Home alone missed those.
 */
class SetupStepCounter {
    private var missing: List<Step>? = null

    /** Steps done since the last call. The first call only sets what is still missing. */
    fun update(nowMissing: List<Step>, isSignedIn: Boolean): List<Step> {
        val done = missing.orEmpty().filter { step ->
            // Signing in is also no longer asked for when titles are removed; that isn't a step done.
            step !in nowMissing && (step != Step.SIGN_IN || isSignedIn)
        }
        missing = nowMissing
        return done
    }
}
