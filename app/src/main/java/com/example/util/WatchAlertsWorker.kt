package com.example.util

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.data.billing.MonetizationManager
import com.example.data.local.AppDatabase
import com.example.data.model.RegionalDefaults
import com.example.data.model.WatchStatus
import com.example.data.repository.MediaRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

/** Twice-daily check for new episodes, new seasons and streaming arrivals, with the app closed. */
class WatchAlertsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val providers = MonetizationManager.alertProviders(applicationContext)
        val pickedShows = EpisodeAlerts.selected(applicationContext)
        if (providers == null && pickedShows.isEmpty()) return Result.success()
        return try {
            val db = AppDatabase.getDatabase(applicationContext)
            val repository = MediaRepository(
                db.mediaDao(),
                db.preferencesDao(),
                db.searchHistoryDao(),
                db.customCollectionDao(),
                db.tvProgressDao(),
                db.favoritePersonDao()
            )
            val preferences = db.preferencesDao().getPreferencesDirect()
            val region = if (
                preferences == null || preferences.autoDetect ||
                preferences.regionCode.equals("AUTO", ignoreCase = true)
            ) {
                RegionalDefaults.detectDeviceRegion().code
            } else {
                preferences.regionCode
            }
            val apiKey = preferences?.customTmdbApiKey?.trim().orEmpty()
                .ifBlank { BuildConfig.TMDB_API_KEY.trim() }
            val watching = db.mediaDao().getAllMediaList()
                .filter { it.getWatchStatusEnum() == WatchStatus.WATCHING }
                .map { it.id }
            val shows = EpisodeAlertRules.showsToCheck(
                selected = pickedShows,
                watching = watching,
                isPro = MonetizationManager.isProCached(applicationContext),
                proAlertsOn = providers != null
            )
            EpisodeAlerts.check(applicationContext, shows, apiKey)
            if (providers != null) {
                WatchAlertsManager.checkNow(
                    applicationContext, repository, providers, region, apiKey,
                    episodeAlertShows = shows.toSet()
                )
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "watchpilot_daily_alerts"

        fun setScheduled(context: Context, enabled: Boolean) {
            // WorkManager is not initialised in local unit tests.
            runCatching {
                val workManager = WorkManager.getInstance(context.applicationContext)
                if (enabled) {
                    val request = PeriodicWorkRequestBuilder<WatchAlertsWorker>(12, TimeUnit.HOURS)
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                        .build()
                    workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
                } else {
                    workManager.cancelUniqueWork(WORK_NAME)
                }
            }
        }
    }
}
