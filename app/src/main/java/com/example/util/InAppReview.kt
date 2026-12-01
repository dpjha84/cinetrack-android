package com.example.util

import android.app.Activity
import android.util.Log
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Google Play's in-app review card. Play decides whether it is actually shown (it has a
 * quota) and never says whether the user rated, so callers must not depend on the outcome.
 */
object InAppReview {
    private const val TAG = "InAppReview"

    fun launch(activity: Activity) {
        runCatching {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { request ->
                if (request.isSuccessful && !activity.isFinishing && !activity.isDestroyed) {
                    manager.launchReviewFlow(activity, request.result)
                } else {
                    Log.d(TAG, "Review flow not available: ${request.exception?.message}")
                }
            }
        }.onFailure { Log.w(TAG, "Review request skipped: ${it.message}") }
    }
}
