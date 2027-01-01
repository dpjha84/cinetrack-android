package com.example.util

import android.content.Context
import android.os.Bundle
import com.example.data.local.OnboardingPreferences
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus
import com.google.firebase.Firebase
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.analytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * Centralized Firebase Analytics instrumentation for WatchPilot.
 * Uses the configured Firebase project (`movieverse-dd226`) via Google Services
 * without emitting extra Logcat noise in debug builds (verify live events via Firebase DebugView).
 */
object AnalyticsTracker {

    @Volatile
    private var analyticsEnabled: Boolean = true

    /**
     * Optional test-only sink so JVM/Robolectric unit tests can inspect logged events
     * without requiring Google Play Services measurement binding.
     */
    @Volatile
    internal var testEventObserver: ((eventName: String, params: Map<String, String>) -> Unit)? = null

    /** The same for user properties. */
    @Volatile
    internal var testUserPropertyObserver: ((name: String, value: String) -> Unit)? = null

    /**
     * True on Google's test devices (Play pre-launch reports and Firebase Test Lab run there).
     * Their robot sessions would otherwise count as real installs in Analytics.
     */
    @Volatile private var onTestDevice = false

    fun isTestLabDevice(context: Context): Boolean = runCatching {
        android.provider.Settings.System.getString(context.contentResolver, "firebase.test.lab") == "true"
    }.getOrDefault(false)

    fun init(context: Context) {
        onTestDevice = isTestLabDevice(context)
        val enabled = OnboardingPreferences.isAnalyticsEnabled(context)
        analyticsEnabled = enabled
        // Label first, so no event sent once collection starts goes out unlabelled.
        applyInternalTraffic(OnboardingPreferences.isInternalTestDevice(context))
        applyCollectionEnabled(enabled)
    }

    /** Value of the `traffic_type` parameter on every event from a device marked as a test device. */
    const val INTERNAL_TRAFFIC_TYPE = "internal"

    /**
     * Marks (or unmarks) this device as the developer's own test device. Every event it sends then
     * carries `traffic_type=internal`, which a Google Analytics "Internal traffic" data filter
     * removes from reports, so they show real users only. Turned on by tapping the version 7 times
     * in Settings; it stays across app updates.
     */
    fun setInternalTestDevice(context: Context, internal: Boolean) {
        OnboardingPreferences.setInternalTestDevice(context, internal)
        applyInternalTraffic(internal)
    }

    /** The default parameters every event gets: `traffic_type` on a test device, none otherwise. */
    internal fun defaultEventParameters(internal: Boolean): Map<String, String> =
        if (internal) mapOf("traffic_type" to INTERNAL_TRAFFIC_TYPE) else emptyMap()

    private fun applyInternalTraffic(internal: Boolean) {
        runCatching {
            val params = defaultEventParameters(internal)
            Firebase.analytics.setDefaultEventParameters(
                if (params.isEmpty()) null else Bundle().apply { params.forEach { (k, v) -> putString(k, v) } }
            )
        }
        // Also a user property, to compare or exclude these users in explorations.
        runCatching { Firebase.analytics.setUserProperty("internal_tester", internal.toString()) }
        runCatching { FirebaseCrashlytics.getInstance().setCustomKey("internal_tester", internal) }
    }

    fun setCollectionEnabled(context: Context, enabled: Boolean) {
        OnboardingPreferences.setAnalyticsEnabled(context, enabled)
        analyticsEnabled = enabled
        applyCollectionEnabled(enabled)
    }

    private fun applyCollectionEnabled(userEnabled: Boolean) {
        // Debug builds and Google's test devices never send to Firebase, whatever the "Usage
        // analytics" switch says, so Google Analytics and Crashlytics show only real users. The
        // manifest starts collection off in every build (covering automatic events like first_open,
        // which Firebase holds until collection is turned on here); this turns it on when allowed.
        val enabled = userEnabled && !com.example.BuildConfig.DEBUG && !onTestDevice
        runCatching {
            Firebase.analytics.setAnalyticsCollectionEnabled(enabled)
        }
        // Lets debug-build testing be filtered out of production reports (register "build_type"
        // as a custom definition in Google Analytics to use it as a filter).
        val buildType = if (com.example.BuildConfig.DEBUG) "debug" else "release"
        runCatching { Firebase.analytics.setUserProperty("build_type", buildType) }
        runCatching { FirebaseCrashlytics.getInstance().setCustomKey("build_type", buildType) }
        // Crash reports follow the same "Usage analytics" switch.
        runCatching {
            FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = enabled
        }
    }

    fun setAuthModeUserProperty(isSignedIn: Boolean) {
        if (!analyticsEnabled) return
        val mode = if (isSignedIn) "google" else "guest"
        runCatching {
            Firebase.analytics.setUserProperty("auth_mode", mode)
        }
    }

    /** The install's channel from the Play referrer, set once; see [InstallSourceRules]. */
    fun setInstallSourceUserProperties(referrer: String?) {
        if (!analyticsEnabled) return
        val src = InstallSourceRules.fromReferrer(referrer)
        runCatching {
            Firebase.analytics.setUserProperty("install_source", src.source)
            Firebase.analytics.setUserProperty("install_medium", src.medium)
        }
    }

    /** How many languages are set, and whether by the app or the person; see [LanguageSelection.analyticsValue]. */
    fun setLanguagesUserProperty(value: String) {
        setUserProperty("languages_set", value)
    }

    /** Whether the system would show the app's notifications: "true" or "false". */
    fun setNotificationsAllowedUserProperty(allowed: Boolean) {
        setUserProperty("notif_allowed", allowed.toString())
    }

    private fun setUserProperty(name: String, value: String) {
        if (!analyticsEnabled) return
        testUserPropertyObserver?.invoke(name, value)
        // Shows them while testing: adb logcat -s WatchPilotEvents
        if (com.example.BuildConfig.DEBUG) runCatching { android.util.Log.d("WatchPilotEvents", "property $name=$value") }
        runCatching { Firebase.analytics.setUserProperty(name, value) }
    }

    fun setRegionUserProperty(regionCode: String) {
        if (!analyticsEnabled) return
        val clean = sanitizeParamValue(regionCode).ifBlank { "US" }
        runCatching {
            Firebase.analytics.setUserProperty("region_code", clean)
        }
    }

    // =========================================================================
    // 1. Screen Views & Navigation
    // =========================================================================

    fun logScreenView(screenName: String, screenClass: String = "WatchPilotCompose") {
        logEvent(
            name = FirebaseAnalytics.Event.SCREEN_VIEW,
            params = mapOf(
                FirebaseAnalytics.Param.SCREEN_NAME to screenName,
                FirebaseAnalytics.Param.SCREEN_CLASS to screenClass
            )
        )
    }

    // =========================================================================
    // 2. Onboarding Steps & Sign-In Choices
    // =========================================================================

    fun logShare(contentType: String) {
        logEvent(
            name = FirebaseAnalytics.Event.SHARE,
            params = mapOf(FirebaseAnalytics.Param.CONTENT_TYPE to contentType)
        )
    }

    fun logOnboardingBegin() {
        logEvent(FirebaseAnalytics.Event.TUTORIAL_BEGIN)
    }

    fun logOnboardingStep(stepIndex: Int, stepName: String) {
        logEvent(
            name = "onboarding_step",
            params = mapOf(
                "step_index" to stepIndex.toString(),
                "step_name" to stepName
            )
        )
    }

    fun logOnboardingComplete(genresCount: Int, starsCount: Int, authMode: String) {
        logEvent(
            name = FirebaseAnalytics.Event.TUTORIAL_COMPLETE,
            params = mapOf(
                "genres_count" to genresCount.toString(),
                "stars_count" to starsCount.toString(),
                "auth_mode" to authMode
            )
        )
    }

    fun logSignInChoice(method: String, isOnboarding: Boolean) {
        if (method == "google") {
            logEvent(
                name = FirebaseAnalytics.Event.LOGIN,
                params = mapOf(
                    FirebaseAnalytics.Param.METHOD to "google",
                    "entry_point" to if (isOnboarding) "onboarding" else "app"
                )
            )
        } else {
            logEvent(
                name = "auth_guest_continue",
                params = mapOf(
                    "entry_point" to if (isOnboarding) "onboarding" else "app"
                )
            )
        }
    }

    // =========================================================================
    // 3. Title Opens, Watchlist & Watched Saves
    // =========================================================================

    fun logTitleOpened(mediaId: String, title: String, mediaType: MediaType) {
        logEvent(
            name = FirebaseAnalytics.Event.SELECT_ITEM,
            params = mapOf(
                FirebaseAnalytics.Param.ITEM_ID to mediaId,
                FirebaseAnalytics.Param.ITEM_NAME to title,
                FirebaseAnalytics.Param.CONTENT_TYPE to if (mediaType == MediaType.TV_SHOW) "tv_show" else "movie"
            )
        )
    }

    /** A trailer was played; [surface] is trailers_tab or title_page, to compare the two. */
    fun logTrailerPlayed(mediaId: String, mediaType: MediaType, surface: String) {
        logEvent(
            name = "trailer_played",
            params = mapOf(
                FirebaseAnalytics.Param.ITEM_ID to mediaId,
                FirebaseAnalytics.Param.CONTENT_TYPE to if (mediaType == MediaType.TV_SHOW) "tv_show" else "movie",
                "surface" to surface
            )
        )
    }

    fun logPersonOpened(personId: Long, name: String) {
        logEvent(
            name = FirebaseAnalytics.Event.SELECT_ITEM,
            params = mapOf(
                FirebaseAnalytics.Param.ITEM_ID to "person_$personId",
                FirebaseAnalytics.Param.ITEM_NAME to name,
                FirebaseAnalytics.Param.CONTENT_TYPE to "person"
            )
        )
    }

    fun logWatchStatusChanged(
        mediaId: String,
        mediaType: MediaType,
        status: WatchStatus,
        source: String = "detail"
    ) {
        val eventName = when (status) {
            WatchStatus.PLAN_TO_WATCH -> "watchlist_added"
            WatchStatus.COMPLETED -> "title_watched"
            WatchStatus.NONE -> "watchlist_removed"
            else -> "media_status_updated"
        }
        logEvent(
            name = eventName,
            params = mapOf(
                FirebaseAnalytics.Param.ITEM_ID to mediaId,
                FirebaseAnalytics.Param.CONTENT_TYPE to if (mediaType == MediaType.TV_SHOW) "tv_show" else "movie",
                "watch_status" to status.name.lowercase(),
                "source" to source
            )
        )
    }

    fun logFavoriteToggled(mediaId: String, mediaType: MediaType, isFavorite: Boolean) {
        logEvent(
            name = "favorite_toggled",
            params = mapOf(
                FirebaseAnalytics.Param.ITEM_ID to mediaId,
                FirebaseAnalytics.Param.CONTENT_TYPE to if (mediaType == MediaType.TV_SHOW) "tv_show" else "movie",
                "is_favorite" to isFavorite.toString()
            )
        )
    }

    /**
     * [source] says which control logged it ("episode_list", "plus_one" or "season"); [count] is
     * how many episodes it covered (a whole season can log many at once).
     */
    fun logEpisodeLogged(
        mediaId: String,
        seasonNumber: Int,
        episodeNumber: Int,
        watched: Boolean,
        source: String = "episode_list",
        count: Int = 1
    ) {
        logEvent(
            name = "episode_logged",
            params = mapOf(
                FirebaseAnalytics.Param.ITEM_ID to mediaId,
                "season" to seasonNumber.toString(),
                "episode" to episodeNumber.toString(),
                "watched" to watched.toString(),
                "source" to source,
                "count" to count.toString()
            )
        )
    }

    // =========================================================================
    // 4. Search Queries, Filters & AI Picks
    // =========================================================================

    fun logSearch(query: String, category: String = "all", genre: String? = null) {
        val cleanQuery = sanitizeParamValue(query)
        val params = mutableMapOf(
            FirebaseAnalytics.Param.SEARCH_TERM to cleanQuery,
            "search_category" to category.lowercase()
        )
        if (!genre.isNullOrBlank()) {
            params["genre"] = genre
        }
        logEvent(FirebaseAnalytics.Event.SEARCH, params)
    }

    /** A search that ended in an opened title or person: [source] is "results" or "recent". */
    fun logSearchOpened(type: String, source: String) {
        logEvent("search_opened", mapOf("result_type" to type.lowercase(), "source" to source))
    }

    fun logCatalogFilterChanged(typeFilter: MediaType?, genreFilter: String?, surface: String) {
        logEvent(
            name = "catalog_filtered",
            params = mapOf(
                "media_type" to when (typeFilter) {
                    MediaType.MOVIE -> "movie"
                    MediaType.TV_SHOW -> "tv_show"
                    null -> "all"
                },
                "genre" to (genreFilter?.takeIf { it.isNotBlank() } ?: "all"),
                "surface" to surface
            )
        )
    }

    fun logRewardedTrialEarned(source: String) {
        logEvent(
            name = "rewarded_trial_pass_earned",
            params = mapOf("source" to source)
        )
    }

    fun logPaywallViewed(triggerReason: String?) {
        logEvent(
            name = "paywall_viewed",
            params = mapOf(
                "trigger_reason" to (triggerReason?.takeIf { it.isNotBlank() } ?: "direct")
            )
        )
    }

    fun logBeginCheckout(productId: String) {
        logEvent(
            name = FirebaseAnalytics.Event.BEGIN_CHECKOUT,
            params = mapOf(
                FirebaseAnalytics.Param.ITEM_ID to productId
            )
        )
    }

    /**
     * A new Google Play purchase (first seen, now acknowledged), as the standard `purchase` event
     * so Google Ads can import it with its value. [priceMicros] is what Play charges at purchase
     * time (0 for a free trial); value and currency are left out when the price is unknown.
     * Not logged for restores, renewals or the debug sandbox.
     */
    fun logPurchase(
        productId: String,
        orderId: String?,
        priceMicros: Long,
        currency: String,
        isFreeTrial: Boolean
    ) {
        val hasPrice = priceMicros >= 0 && currency.isNotBlank()
        logEvent(
            name = FirebaseAnalytics.Event.PURCHASE,
            params = buildMap {
                put(FirebaseAnalytics.Param.ITEM_ID, productId)
                if (!orderId.isNullOrBlank()) put(FirebaseAnalytics.Param.TRANSACTION_ID, orderId)
                if (hasPrice) put(FirebaseAnalytics.Param.CURRENCY, currency)
                put("is_free_trial", isFreeTrial.toString())
            },
            amounts = if (hasPrice) mapOf(FirebaseAnalytics.Param.VALUE to priceMicros / 1_000_000.0) else emptyMap()
        )
    }

    fun logProUnlocked(planTypeName: String, isRealPlayBilling: Boolean) {
        logEvent(
            name = "pro_plan_unlocked",
            params = mapOf(
                "plan_type" to planTypeName,
                "source" to if (isRealPlayBilling) "google_play" else "sandbox"
            )
        )
    }

    // =========================================================================
    // 5. Swipe-to-Match Rooms & Matches
    // =========================================================================

    fun logMatchRoomCreated(providersCount: Int) {
        logEvent(
            name = "match_room_created",
            params = mapOf("providers_count" to providersCount.toString())
        )
    }

    /** [via] is invite_install, pasted or typed; [roomSize] counts everyone in the room after joining. */
    fun logMatchRoomJoined(via: String, roomSize: Int) {
        logEvent("match_room_joined", mapOf("via" to via, "room_size" to roomSize.toString()))
    }

    /** The invite share sheet was opened for a room ([surface]: room or match). Android does not say whether it was sent. */
    fun logMatchInviteShared(surface: String) {
        logEvent("match_invite_shared", mapOf("surface" to surface))
    }

    fun logMatchCardSwiped(
        mediaId: String,
        mediaType: String,
        liked: Boolean,
        isMutualMatch: Boolean
    ) {
        logEvent(
            name = "match_card_swiped",
            params = mapOf(
                FirebaseAnalytics.Param.ITEM_ID to mediaId,
                FirebaseAnalytics.Param.CONTENT_TYPE to mediaType.lowercase(),
                "liked" to liked.toString(),
                "mutual_match" to isMutualMatch.toString()
            )
        )
        if (isMutualMatch) {
            logEvent(
                name = "match_found",
                params = mapOf(
                    FirebaseAnalytics.Param.ITEM_ID to mediaId,
                    FirebaseAnalytics.Param.CONTENT_TYPE to mediaType.lowercase()
                )
            )
        }
    }

    /** Records the library size bucket, and the first time it reaches three titles. */
    fun trackLibrarySize(context: Context, trackedCount: Int) {
        if (!analyticsEnabled) return
        val bucket = when {
            trackedCount <= 0 -> "0"
            trackedCount < 3 -> "1-2"
            else -> "3+"
        }
        runCatching { Firebase.analytics.setUserProperty("tracked_titles", bucket) }
        if (trackedCount >= 3) {
            val prefs = context.getSharedPreferences("watchpilot_analytics_flags", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("reached_three_titles", false)) {
                prefs.edit().putBoolean("reached_three_titles", true).apply()
                logEvent("reached_three_titles")
            }
        }
    }

    // =========================================================================
    // 6. Retention: first library, return visits, nudges and upgrade steps
    // =========================================================================

    /** How many titles the onboarding title step left in the library. */
    fun logOnboardingTitlesAdded(addedCount: Int, watchingCount: Int, watchlistCount: Int, isRetune: Boolean) {
        logEvent(
            name = "onboarding_titles_added",
            params = mapOf(
                "count" to addedCount.toString(),
                "watching" to watchingCount.toString(),
                "watchlist" to watchlistCount.toString(),
                "reached_goal" to OnboardingTitleGoal.reached(addedCount).toString(),
                "retune" to isRetune.toString()
            )
        )
    }

    /**
     * Once per calendar day: logs the return visit with days since install and since the last
     * visit, plus each retention milestone (day 1, 3, 7, 14, 30) the first time it is passed.
     */
    fun trackAppOpen(context: Context, installMs: Long, nowMs: Long = System.currentTimeMillis()) {
        if (!analyticsEnabled) return
        runCatching {
            val prefs = context.getSharedPreferences("watchpilot_analytics_flags", Context.MODE_PRIVATE)
            val today = AppOpenRules.epochDay(nowMs)
            val lastDay = prefs.getLong(KEY_LAST_OPEN_DAY, -1L)
            if (!AppOpenRules.isNewDay(lastDay, today)) return
            val dayIndex = AppOpenRules.dayIndex(installMs, nowMs)
            val logged = prefs.getStringSet(KEY_MILESTONES, emptySet()).orEmpty()
                .mapNotNull { it.toIntOrNull() }.toSet()
            val reached = AppOpenRules.newMilestones(dayIndex, logged)
            prefs.edit()
                .putLong(KEY_LAST_OPEN_DAY, today)
                .putStringSet(KEY_MILESTONES, (logged + reached).map { it.toString() }.toSet())
                .apply()
            logEvent(
                name = "app_open_day",
                params = mapOf(
                    "day_index" to dayIndex.toString(),
                    "gap_days" to AppOpenRules.gapDays(lastDay, today).toString()
                )
            )
            reached.forEach { logEvent("retained_day", mapOf("day" to it.toString())) }
        }
    }

    /**
     * Once per device: the first title the person saved while the library was empty (never a cloud
     * restore or an import). With `day_index` 0 this is "added a title in the first session/day".
     * [surface] is where: "status" (all that was counted up to 5.8), "setup", "quick_add", "favorite",
     * "rating", "episodes", "list" or "custom".
     */
    fun logFirstTitleAddedOnce(context: Context, status: WatchStatus, surface: String, isGuest: Boolean, installMs: Long, nowMs: Long = System.currentTimeMillis()) {
        if (!analyticsEnabled) return
        runCatching {
            val prefs = context.getSharedPreferences("watchpilot_analytics_flags", Context.MODE_PRIVATE)
            if (prefs.getBoolean(KEY_FIRST_TITLE_LOGGED, false)) return
            prefs.edit().putBoolean(KEY_FIRST_TITLE_LOGGED, true).apply()
            logEvent(
                name = "first_title_added",
                params = mapOf(
                    "status" to status.name.lowercase(),
                    "surface" to surface,
                    "auth_mode" to if (isGuest) "guest" else "google",
                    "day_index" to AppOpenRules.dayIndex(installMs, nowMs).toString()
                )
            )
        }
    }

    /** A setup step got done ([step]: apps, taste, titles, languages, sign_in), from [surface]: home, setup or app (elsewhere). */
    fun logSetupStepDone(step: String, surface: String, isGuest: Boolean) {
        logEvent(
            name = "setup_step_done",
            params = mapOf("step" to step, "surface" to surface, "auth_mode" to if (isGuest) "guest" else "google")
        )
    }

    /** One question at the right moment (see MomentAsk); [answer] is shown, yes or no. */
    fun logMomentAsk(question: String, answer: String) {
        logEvent("moment_ask", mapOf("question" to question, "answer" to answer))
    }

    /** The setup checklist in the bell: [action] is "shown" or "tapped". */
    fun logSetupChecklist(action: String, step: String? = null, doneCount: Int? = null, dismissCount: Int? = null) {
        val params = mutableMapOf("action" to action)
        step?.let { params["step"] = it }
        doneCount?.let { params["done_count"] = it.toString() }
        dismissCount?.let { params["dismiss_count"] = it.toString() }
        logEvent("setup_checklist", params)
    }

    /**
     * Tonight produced picks (or none). Logged on every mood/time/audience change;
     * [firstInSession] marks the first non-empty result since the picker opened.
     */
    fun logTonightPicksShown(
        count: Int,
        mood: String,
        timeBudget: String,
        audience: String,
        source: String,
        hasApps: Boolean,
        firstInSession: Boolean
    ) {
        logEvent(
            name = "tonight_picks_shown",
            params = mapOf(
                "count" to count.toString(),
                "mood" to mood,
                "time_budget" to timeBudget,
                "audience" to audience,
                "source" to source,
                "has_apps" to hasApps.toString(),
                "first_in_session" to firstInSession.toString()
            )
        )
    }

    /** The first pick of a Tonight opening is on screen; [prepared]: found while apps were still being chosen. */
    fun logTonightFirstPick(waitMs: Long, prepared: Boolean, source: String) {
        logEvent("tonight_first_pick", mapOf("wait" to FirstPicks.waitGroup(waitMs), "prepared" to prepared.toString(), "source" to source))
    }

    /** Tonight was left before any pick was on screen: [how] is "back" or "app_left". */
    fun logTonightLeftWaiting(waitMs: Long, how: String, source: String) {
        logEvent("tonight_left_waiting", mapOf("wait" to FirstPicks.waitGroup(waitMs), "how" to how, "source" to source))
    }

    /** "Show me others" on Tonight. [page] is the set they move to, counted from 1, so the first tap is 2. */
    fun logTonightMorePicks(page: Int, source: String) {
        logEvent("tonight_more_picks", mapOf("page" to page.toString(), "source" to source))
    }

    /** Someone acted on a Tonight pick: [action] is open, watchlist or watch. Used as the Ads in-app conversion. */
    fun logTonightPickChosen(mediaId: String, mediaType: MediaType, action: String, provider: String?, source: String) {
        val params = mutableMapOf(
            FirebaseAnalytics.Param.ITEM_ID to mediaId,
            FirebaseAnalytics.Param.CONTENT_TYPE to mediaType.name.lowercase(),
            "action" to action,
            "source" to source
        )
        provider?.takeIf { it.isNotBlank() }?.let { params["provider"] = it }
        logEvent("tonight_pick_chosen", params)
    }

    fun logNotificationPosted(type: String) {
        logEvent("notif_posted", mapOf("notif_type" to type.ifBlank { "other" }))
    }

    fun logNotificationOpened(type: String) {
        logEvent("notif_opened", mapOf("notif_type" to type.ifBlank { "other" }))
    }

    fun logCalendarOpened(source: String, itemCount: Int? = null) {
        val params = mutableMapOf("source" to source)
        itemCount?.let { params["items"] = it.toString() }
        logEvent("calendar_opened", params)
    }

    fun logPaywallPlanSelected(productId: String, triggerReason: String?) {
        logEvent(
            name = "paywall_plan_selected",
            params = mapOf(
                FirebaseAnalytics.Param.ITEM_ID to productId,
                "trigger_reason" to (triggerReason?.takeIf { it.isNotBlank() } ?: "direct")
            )
        )
    }

    private const val KEY_LAST_OPEN_DAY = "last_open_epoch_day"
    private const val KEY_MILESTONES = "retention_milestones"
    private const val KEY_FIRST_TITLE_LOGGED = "first_title_added_logged"

    // =========================================================================
    // Internal Dispatcher & Parameter Sanitization
    // =========================================================================

    /**
     * [amounts] are sent as numbers (Analytics and Google Ads read `value` only as a number);
     * the test observer sees them as text alongside [params].
     */
    internal fun logEvent(
        name: String,
        params: Map<String, String> = emptyMap(),
        amounts: Map<String, Double> = emptyMap()
    ) {
        if (!analyticsEnabled) return
        val safeName = sanitizeEventName(name)
        if (safeName.isBlank()) return

        val sanitizedMap = buildMap {
            params.entries.take(25).forEach { (rawKey, rawValue) ->
                val cleanKey = sanitizeParamKey(rawKey)
                val cleanVal = sanitizeParamValue(rawValue)
                if (cleanKey.isNotBlank() && cleanVal.isNotBlank()) {
                    put(cleanKey, cleanVal)
                }
            }
        }
        val sanitizedAmounts = amounts.entries
            .filter { it.value.isFinite() }
            .associate { sanitizeParamKey(it.key) to it.value }
            .filterKeys { it.isNotBlank() }

        testEventObserver?.invoke(safeName, sanitizedMap + sanitizedAmounts.mapValues { it.value.toString() })

        // Shows events while testing: adb logcat -s WatchPilotEvents
        if (com.example.BuildConfig.DEBUG) runCatching { android.util.Log.d("WatchPilotEvents", "$safeName $sanitizedMap") }

        runCatching {
            val bundle = Bundle().apply {
                sanitizedMap.forEach { (k, v) -> putString(k, v) }
                sanitizedAmounts.forEach { (k, v) -> putDouble(k, v) }
            }
            Firebase.analytics.logEvent(safeName, bundle)
        }
    }

    private fun sanitizeEventName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_]"), "_")
        return cleaned.take(40)
    }

    private fun sanitizeParamKey(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_]"), "_")
        return cleaned.take(40)
    }

    private fun sanitizeParamValue(raw: String): String {
        return raw.trim().take(100)
    }
}
