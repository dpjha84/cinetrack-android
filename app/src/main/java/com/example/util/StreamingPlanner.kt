package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Streaming Autopilot (unit tested): a 3-month plan for which streaming apps to keep, start and pause,
 * so the person can watch what they saved at their own pace while paying for as few apps as possible.
 *
 * Nobody publishes when a title leaves a service, so the plan only uses where titles stream today and when
 * the next episode of a followed show airs. Each "month" is a 30-day window starting today.
 */
object StreamingPlanner {

    const val HORIZON_MONTHS = 3
    const val DAY_MS = 86_400_000L
    const val MONTH_MS = 30 * DAY_MS

    const val DEFAULT_WEEKLY_MINUTES = 360
    const val MIN_WEEKLY_MINUTES = 60
    const val MAX_WEEKLY_MINUTES = 1800

    /** Pace presets in hours a week; 0 means "work it out from what I watched". */
    val PACE_PRESET_HOURS = listOf(0, 3, 6, 12)

    const val MAX_PAID_PER_MONTH = 2
    private const val SECOND_PICK_MIN_SHARE = 0.2
    private const val SUBSCRIBED_PREFERENCE = 0.85
    private const val CHEAPER_WITHIN = 0.9

    const val DEFAULT_MOVIE_MINUTES = 120
    const val DEFAULT_EPISODE_MINUTES = 45
    const val DEFAULT_SEASON_EPISODES = 8
    const val NEW_SEASON_EPISODES = 8
    const val CONTINUING_EPISODES = 4
    /**
     * At most this many episodes of one show count toward the plan. A long-running or daily show
     * (thousands of episodes) would otherwise fill every month and keep an app running just for it.
     */
    const val MAX_PLANNED_EPISODES = 20

    private const val HISTORY_DAYS = 56
    private const val MAX_EPISODES_PER_DAY = 8
    private const val MAX_MOVIES_PER_DAY = 3
    private const val MIN_HISTORY_MINUTES = 60

    enum class Kind(val weight: Int, val order: Int) {
        /** A show or film the person is in the middle of. */
        WATCHING(3, 0),
        /** New episodes of a show they are caught up on. */
        NEW_EPISODES(3, 1),
        WATCHLIST(1, 2)
    }

    data class PlanTitle(
        val id: String,
        val title: String,
        val posterUrl: String,
        /** Canonical names of the apps it streams on in the person's country. */
        val providers: Set<String>,
        val minutes: Int,
        val kind: Kind,
        /** First month (0-based) it can be watched in; later for episodes that have not aired yet. */
        val availableFromMonth: Int = 0,
        /** Higher goes first among titles of the same kind (recent activity, or newest saved). */
        val sortKey: Long = 0L,
        /** Shows can be spread over several months; a film is watched in one go. */
        val splittable: Boolean = true
    )

    data class PlanService(
        val canonical: String,
        val displayName: String,
        val monthlyPrice: Float,
        val subscribed: Boolean,
        /** Paid ahead for several months: the money is spent, so it is never paused. */
        val lockedIn: Boolean = false
    ) {
        val freeToUse: Boolean get() = subscribed && (lockedIn || monthlyPrice <= 0f)
    }

    data class PlanSlot(
        val titleId: String,
        val title: String,
        val posterUrl: String,
        val minutes: Int,
        val kind: Kind,
        /** False when only part of a show fits this month; the rest carries over. */
        val finishes: Boolean
    )

    enum class Action {
        /** Running last month (or now, for the first month) and still needed. */
        KEEP,
        /** Not running: start (or restart) it this month. */
        START,
        /** Prepaid or free: costs nothing extra. */
        INCLUDED
    }

    data class PlanPick(val service: PlanService, val action: Action, val slots: List<PlanSlot>) {
        val minutes: Int get() = slots.sumOf { it.minutes }
    }

    data class PlanMonth(
        val index: Int,
        val picks: List<PlanPick>,
        /** Paid apps running last month (or now) that are not needed this month: cancel before they renew. */
        val pause: List<PlanService>,
        val cost: Float
    ) {
        val minutes: Int get() = picks.sumOf { it.minutes }
        val paidCanonicals: Set<String> get() = picks.filter { it.action != Action.INCLUDED }.map { it.service.canonical }.toSet()
    }

    data class StreamingPlan(
        val months: List<PlanMonth>,
        val currentMonthlySpend: Float,
        val planCost: Float,
        /** What the plan saves over [HORIZON_MONTHS] compared with keeping every app; negative when it costs more. */
        val savings: Float,
        val yearlySavings: Float,
        val weeklyMinutes: Int,
        val titlesPlanned: Int,
        /** Saved titles that still have time left after the plan ends. */
        val titlesLeftOver: Int,
        /** Saved titles that do not stream on any app the plan knows in this country. */
        val titlesNotStreaming: Int
    ) {
        val isEmpty: Boolean get() = months.all { it.picks.isEmpty() }
    }

    fun monthlyBudgetMinutes(weeklyMinutes: Int): Int = weeklyMinutes * 52 / 12

    fun plan(
        titles: List<PlanTitle>,
        services: List<PlanService>,
        weeklyMinutes: Int,
        horizon: Int = HORIZON_MONTHS
    ): StreamingPlan {
        val budget = monthlyBudgetMinutes(weeklyMinutes.coerceIn(MIN_WEEKLY_MINUTES, MAX_WEEKLY_MINUTES))
        val known = services.map { it.canonical }.toSet()
        val usable = titles.filter { it.minutes > 0 && it.providers.any { p -> p in known } }
        val remaining = usable.associate { it.id to it.minutes }.toMutableMap()
        val planned = mutableSetOf<String>()
        val freeServices = services.filter { it.freeToUse }
        val paidServices = services.filter { !it.freeToUse && it.monthlyPrice > 0f }
        val lockedCost = services.filter { it.subscribed && it.lockedIn }.sumOf { it.monthlyPrice.toDouble() }.toFloat()
        // Paid apps running going into each month: what the person has now, then what the plan kept.
        var activeBefore = paidServices.filter { it.subscribed }.map { it.canonical }.toSet()

        val months = (0 until horizon).map { month ->
            var left = budget
            val picks = mutableListOf<PlanPick>()

            freeServices
                .sortedByDescending { value(fill(usable, remaining, it, month, left)) }
                .forEach { svc ->
                    if (left <= 0) return@forEach
                    val slots = fill(usable, remaining, svc, month, left)
                    if (slots.isNotEmpty()) {
                        apply(slots, remaining, planned)
                        left -= slots.sumOf { it.minutes }
                        picks += PlanPick(svc, Action.INCLUDED, slots)
                    }
                }

            val chosen = mutableSetOf<String>()
            repeat(MAX_PAID_PER_MONTH) { round ->
                if (left <= 0) return@repeat
                if (round > 0 && left < budget * SECOND_PICK_MIN_SHARE) return@repeat
                val options = paidServices
                    .filter { it.canonical !in chosen }
                    .map { it to fill(usable, remaining, it, month, left) }
                    .filter { (_, slots) -> slots.isNotEmpty() }
                if (options.isEmpty()) return@repeat
                val best = choose(options, activeBefore) ?: return@repeat
                val slots = best.second
                if (round > 0 && slots.sumOf { it.minutes } < budget * SECOND_PICK_MIN_SHARE) return@repeat
                apply(slots, remaining, planned)
                left -= slots.sumOf { it.minutes }
                chosen += best.first.canonical
                picks += PlanPick(best.first, if (best.first.canonical in activeBefore) Action.KEEP else Action.START, slots)
            }

            val pause = paidServices
                .filter { it.canonical in activeBefore && it.canonical !in chosen }
                .sortedByDescending { it.monthlyPrice }
            activeBefore = chosen.toSet()
            val cost = lockedCost + paidServices.filter { it.canonical in chosen }.sumOf { it.monthlyPrice.toDouble() }.toFloat()
            PlanMonth(month, picks, pause, cost)
        }

        val currentSpend = services.filter { it.subscribed }.sumOf { it.monthlyPrice.toDouble() }.toFloat()
        val planCost = months.sumOf { it.cost.toDouble() }.toFloat()
        val savings = currentSpend * horizon - planCost
        return StreamingPlan(
            months = months,
            currentMonthlySpend = currentSpend,
            planCost = planCost,
            savings = savings,
            yearlySavings = if (horizon > 0) savings * 12f / horizon else 0f,
            weeklyMinutes = weeklyMinutes,
            titlesPlanned = planned.size,
            titlesLeftOver = usable.count { (remaining[it.id] ?: 0) > 0 },
            titlesNotStreaming = titles.count { it.minutes > 0 && it.providers.none { p -> p in known } }
        )
    }

    private fun value(slots: List<PlanSlot>): Int = slots.sumOf { it.minutes * it.kind.weight }

    /** Most watching value; an app already running wins if close, otherwise the cheaper of two near-equal options. */
    private fun choose(
        options: List<Pair<PlanService, List<PlanSlot>>>,
        activeBefore: Set<String>
    ): Pair<PlanService, List<PlanSlot>>? {
        val top = options.maxOfOrNull { value(it.second) } ?: return null
        options
            .filter { it.first.canonical in activeBefore && value(it.second) >= top * SUBSCRIBED_PREFERENCE }
            .maxByOrNull { value(it.second) }
            ?.let { return it }
        return options
            .filter { value(it.second) >= top * CHEAPER_WITHIN }
            .sortedWith(compareBy<Pair<PlanService, List<PlanSlot>>> { it.first.monthlyPrice }.thenByDescending { value(it.second) })
            .firstOrNull()
    }

    private fun fill(
        titles: List<PlanTitle>,
        remaining: Map<String, Int>,
        service: PlanService,
        month: Int,
        budget: Int
    ): List<PlanSlot> {
        var left = budget
        val slots = mutableListOf<PlanSlot>()
        titles
            .filter { service.canonical in it.providers && it.availableFromMonth <= month && (remaining[it.id] ?: 0) > 0 }
            .sortedWith(
                compareBy<PlanTitle> { it.kind.order }
                    .thenByDescending { it.sortKey }
                    .thenBy { remaining[it.id] ?: 0 }
            )
            .forEach { title ->
                if (left <= 0) return@forEach
                val need = remaining[title.id] ?: 0
                val take = when {
                    need <= left -> need
                    title.splittable -> left
                    else -> 0
                }
                if (take > 0) {
                    slots += PlanSlot(title.id, title.title, title.posterUrl, take, title.kind, finishes = take >= need)
                    left -= take
                }
            }
        return slots
    }

    private fun apply(slots: List<PlanSlot>, remaining: MutableMap<String, Int>, planned: MutableSet<String>) {
        slots.forEach { slot ->
            remaining[slot.titleId] = ((remaining[slot.titleId] ?: 0) - slot.minutes).coerceAtLeast(0)
            planned += slot.titleId
        }
    }

    // ---- From the library ----

    /** How many minutes of a title are left to watch. */
    fun minutesLeft(media: MediaEntity): Int {
        return if (media.getMediaTypeEnum() == MediaType.MOVIE) {
            media.runtimeMinutes.takeIf { it > 0 } ?: DEFAULT_MOVIE_MINUTES
        } else {
            val episodes = if (media.totalEpisodes <= 1) DEFAULT_SEASON_EPISODES else media.totalEpisodes
            val left = (episodes - media.watchedEpisodes).coerceIn(1, MAX_PLANNED_EPISODES)
            left * episodeMinutes(media)
        }
    }

    private fun episodeMinutes(media: MediaEntity): Int = media.runtimeMinutes.takeIf { it > 0 } ?: DEFAULT_EPISODE_MINUTES

    /**
     * Watching and Plan to watch titles, as plan input. Caught-up shows only count when their next episode
     * airs inside the plan. [providersOf] gives canonical app names for a title in the person's country.
     */
    fun titlesFrom(
        media: List<MediaEntity>,
        caughtUp: Map<String, CaughtUpRules.State>,
        providersOf: (MediaEntity) -> Set<String>,
        now: Long,
        horizon: Int = HORIZON_MONTHS
    ): List<PlanTitle> = media.mapNotNull { item ->
        val status = item.getWatchStatusEnum()
        if (status != WatchStatus.WATCHING && status != WatchStatus.PLAN_TO_WATCH) return@mapNotNull null
        val providers = providersOf(item)
        val state = caughtUp[item.id]
        if (status == WatchStatus.WATCHING && item.getMediaTypeEnum() == MediaType.TV_SHOW && state?.caughtUp == true) {
            val airs = parseDate(state.nextAirDate) ?: return@mapNotNull null
            val month = (((airs - now).coerceAtLeast(0L)) / MONTH_MS).toInt()
            if (month >= horizon) return@mapNotNull null
            val episodes = if (state.nextEpisode == 1) NEW_SEASON_EPISODES else CONTINUING_EPISODES
            return@mapNotNull PlanTitle(
                id = item.id,
                title = item.title,
                posterUrl = item.posterUrl,
                providers = providers,
                minutes = episodes * episodeMinutes(item),
                kind = Kind.NEW_EPISODES,
                availableFromMonth = month,
                sortKey = -airs
            )
        }
        PlanTitle(
            id = item.id,
            title = item.title,
            posterUrl = item.posterUrl,
            providers = providers,
            minutes = minutesLeft(item),
            kind = if (status == WatchStatus.WATCHING) Kind.WATCHING else Kind.WATCHLIST,
            sortKey = if (status == WatchStatus.WATCHING) item.lastWatchedDate ?: item.createdAt else item.createdAt,
            splittable = item.getMediaTypeEnum() != MediaType.MOVIE
        )
    }

    private fun parseDate(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(value)?.time
        }.getOrNull()
    }

    /**
     * Minutes a week the person watched over the last 8 weeks, or null with too little history to tell.
     * Marking a whole season at once is capped per day so it does not look like a binge.
     */
    fun weeklyMinutesFromHistory(
        progress: List<TvProgressEntity>,
        media: List<MediaEntity>,
        now: Long
    ): Int? {
        val since = now - HISTORY_DAYS * DAY_MS
        val byId = media.associateBy { it.id }
        val episodeMinutes = progress
            .filter { it.episodeNumber > 0 && it.status == "WATCHED" && it.updatedAt in since..now }
            .groupBy { it.updatedAt / DAY_MS }
            .values
            .sumOf { day ->
                day.take(MAX_EPISODES_PER_DAY).sumOf { ep -> byId[ep.mediaId]?.let(::episodeMinutes) ?: DEFAULT_EPISODE_MINUTES }
            }
        val movieMinutes = media
            .filter {
                it.getMediaTypeEnum() == MediaType.MOVIE &&
                    it.getWatchStatusEnum() == WatchStatus.COMPLETED &&
                    (it.completedOn ?: -1L) in since..now
            }
            .groupBy { (it.completedOn ?: 0L) / DAY_MS }
            .values
            .sumOf { day -> day.take(MAX_MOVIES_PER_DAY).sumOf { it.runtimeMinutes.takeIf { r -> r > 0 } ?: DEFAULT_MOVIE_MINUTES } }
        val total = episodeMinutes + movieMinutes
        if (total < MIN_HISTORY_MINUTES) return null
        return (total / (HISTORY_DAYS / 7)).coerceIn(MIN_WEEKLY_MINUTES, MAX_WEEKLY_MINUTES)
    }

    /** The pace the plan uses: the chosen preset, else history, else a typical 6 hours a week. */
    fun effectiveWeeklyMinutes(presetHours: Int, fromHistory: Int?): Int =
        if (presetHours > 0) (presetHours * 60).coerceIn(MIN_WEEKLY_MINUTES, MAX_WEEKLY_MINUTES)
        else fromHistory ?: DEFAULT_WEEKLY_MINUTES

    // ---- Renewal dates ----

    /** The next date (midnight, today included) the app renews on, for a day of the month 1–31. */
    fun nextRenewal(dayOfMonth: Int, today: Calendar): Calendar {
        val start = (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val day = dayOfMonth.coerceIn(1, 31)
        val candidate = (start.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.DAY_OF_MONTH, minOf(day, getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        if (!candidate.before(start)) return candidate
        return (start.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 1)
            set(Calendar.DAY_OF_MONTH, minOf(day, getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
    }

    /** Whole calendar days from [today] to [target]. */
    fun daysBetween(today: Calendar, target: Calendar): Int {
        val a = (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val b = (target.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        return Math.round((b.timeInMillis - a.timeInMillis) / DAY_MS.toDouble()).toInt()
    }
}
