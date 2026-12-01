package com.example.data.ai

import android.graphics.Bitmap
import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.TitleAiBrief

/**
 * Placeholder for the AI features, which are switched off (see FeatureFlags.ENABLE_AI_FEATURES).
 * The Firebase AI library was removed to keep the app small; restore it with the earlier
 * implementation from git history before switching the features on.
 */
class WatchPilotAiService {

    data class RawScannedItem(
        val title: String,
        val releaseYear: Int?,
        val mediaType: MediaType,
        val note: String
    )

    data class RawConciergePick(
        val title: String,
        val releaseYear: Int,
        val mediaType: MediaType,
        val whyItFits: String,
        val matchScore: Int
    )

    suspend fun extractMediaFromScreenshot(bitmap: Bitmap): Result<List<RawScannedItem>> =
        Result.failure(IllegalStateException("AI features are not available in this version."))

    suspend fun generateConciergePicks(
        mood: String,
        timeBudget: String,
        audience: String,
        regionCode: String,
        subscribedProviders: Set<String>,
        favoriteAndTopRatedTitles: List<String>,
        unwatchedWatchlistTitles: List<String>
    ): Result<List<RawConciergePick>> =
        Result.failure(IllegalStateException("AI features are not available in this version."))

    suspend fun generateTitleAiBrief(
        media: MediaEntity,
        favoriteAndTopRatedTitles: List<String>,
        subscribedProviders: Set<String>
    ): Result<TitleAiBrief> =
        Result.failure(IllegalStateException("AI features are not available in this version."))
}
