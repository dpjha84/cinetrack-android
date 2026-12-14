package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.model.WatchStatus
import com.example.util.StreamingPlanner.Action
import com.example.util.StreamingPlanner.Kind
import com.example.util.StreamingPlanner.PlanService
import com.example.util.StreamingPlanner.PlanTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class StreamingPlannerTest {

    private fun title(
        id: String,
        minutes: Int,
        vararg providers: String,
        kind: Kind = Kind.WATCHLIST,
        from: Int = 0,
        splittable: Boolean = true
    ) = PlanTitle(id, id, "", providers.toSet(), minutes, kind, availableFromMonth = from, splittable = splittable)

    private fun svc(name: String, price: Float, subscribed: Boolean, lockedIn: Boolean = false) =
        PlanService(name, name, price, subscribed, lockedIn)

    // 230 min a week is a 996-minute monthly budget.
    private val pace = 230

    @Test fun keepsTheNeededAppAndPausesTheIdleOneOnce() {
        val plan = StreamingPlanner.plan(
            titles = listOf(title("long", 5000, "A")),
            services = listOf(svc("A", 10f, true), svc("B", 8f, true)),
            weeklyMinutes = pace
        )
        plan.months.forEach { month ->
            assertEquals(listOf("A"), month.picks.map { it.service.canonical })
            assertEquals(Action.KEEP, month.picks.single().action)
        }
        assertEquals(listOf("B"), plan.months[0].pause.map { it.canonical })
        assertTrue(plan.months[1].pause.isEmpty())
        assertEquals(30f, plan.planCost, 0.01f)
        assertEquals(24f, plan.savings, 0.01f)
        assertEquals(96f, plan.yearlySavings, 0.01f)
    }

    @Test fun rotatesOneAppAtATimeAndMarksRestartsAsStart() {
        val plan = StreamingPlanner.plan(
            titles = listOf(title("c", 900, "C"), title("d", 900, "D")),
            services = listOf(svc("C", 10f, true), svc("D", 12f, false)),
            weeklyMinutes = pace
        )
        assertEquals("C", plan.months[0].picks.single().service.canonical)
        assertEquals(Action.KEEP, plan.months[0].picks.single().action)
        assertEquals("D", plan.months[1].picks.single().service.canonical)
        assertEquals(Action.START, plan.months[1].picks.single().action)
        assertEquals(listOf("C"), plan.months[1].pause.map { it.canonical })
        assertTrue(plan.months[2].picks.isEmpty())
        assertEquals(listOf("D"), plan.months[2].pause.map { it.canonical })
        assertEquals(22f, plan.planCost, 0.01f)
    }

    @Test fun prepaidAppsAreUsedFirstAndNeverPaused() {
        val plan = StreamingPlanner.plan(
            titles = listOf(title("x", 600, "Prepaid", "Paid")),
            services = listOf(svc("Prepaid", 9f, true, lockedIn = true), svc("Paid", 5f, true)),
            weeklyMinutes = pace
        )
        val first = plan.months[0]
        assertEquals(Action.INCLUDED, first.picks.single().action)
        assertEquals("Prepaid", first.picks.single().service.canonical)
        assertEquals(listOf("Paid"), first.pause.map { it.canonical })
        assertTrue(plan.months.all { m -> m.pause.none { it.canonical == "Prepaid" } })
        assertTrue(first.paidCanonicals.isEmpty())
        // The prepaid cost is still counted every month.
        assertEquals(27f, plan.planCost, 0.01f)
    }

    @Test fun anAppAlreadyRunningWinsWhenItIsCloseEnough() {
        val plan = StreamingPlanner.plan(
            titles = listOf(title("mine", 900, "Mine"), title("other", 990, "Cheap")),
            services = listOf(svc("Mine", 15f, true), svc("Cheap", 5f, false)),
            weeklyMinutes = pace
        )
        assertEquals("Mine", plan.months[0].picks.first().service.canonical)
    }

    @Test fun picksTheCheaperOfTwoNearEqualNewApps() {
        val plan = StreamingPlanner.plan(
            titles = listOf(title("a", 950, "Pricey"), title("b", 900, "Cheap")),
            services = listOf(svc("Pricey", 15f, false), svc("Cheap", 5f, false)),
            weeklyMinutes = pace
        )
        assertEquals("Cheap", plan.months[0].picks.first().service.canonical)
    }

    @Test fun watchingComesBeforeTheWatchlist() {
        val plan = StreamingPlanner.plan(
            titles = listOf(title("list", 990, "L"), title("show", 500, "W", kind = Kind.WATCHING)),
            services = listOf(svc("L", 10f, false), svc("W", 10f, false)),
            weeklyMinutes = pace
        )
        assertEquals("W", plan.months[0].picks.first().service.canonical)
    }

    @Test fun newEpisodesWaitUntilTheyAir() {
        val plan = StreamingPlanner.plan(
            titles = listOf(title("s2", 320, "A", kind = Kind.NEW_EPISODES, from = 2)),
            services = listOf(svc("A", 10f, false)),
            weeklyMinutes = pace
        )
        assertTrue(plan.months[0].picks.isEmpty())
        assertTrue(plan.months[1].picks.isEmpty())
        assertEquals(Action.START, plan.months[2].picks.single().action)
    }

    @Test fun moviesAreNeverSplitButShowsAre() {
        // 60 min a week is the minimum pace: 260 minutes a month.
        val plan = StreamingPlanner.plan(
            titles = listOf(title("film", 300, "A", splittable = false), title("show", 400, "B")),
            services = listOf(svc("A", 10f, false), svc("B", 10f, false)),
            weeklyMinutes = 10
        )
        val planned = plan.months.flatMap { m -> m.picks.flatMap { it.slots } }
        assertTrue(planned.none { it.titleId == "film" })
        assertEquals(260, planned.first { it.titleId == "show" }.minutes)
        assertFalse(planned.first { it.titleId == "show" }.finishes)
        assertEquals(1, plan.titlesLeftOver)
    }

    @Test fun countsTitlesThatStreamNowhereKnown() {
        val plan = StreamingPlanner.plan(
            titles = listOf(title("lost", 100, "Unknown")),
            services = listOf(svc("A", 10f, true)),
            weeklyMinutes = pace
        )
        assertTrue(plan.isEmpty)
        assertEquals(1, plan.titlesNotStreaming)
        assertEquals(30f, plan.savings, 0.01f)
    }

    // ---- From the library ----

    private val now = 1_780_000_000_000L

    private fun media(id: String, type: String, status: WatchStatus, runtime: Int = 40, total: Int = 1, watched: Int = 0, completedOn: Long? = null) =
        MediaEntity(
            id = id, title = id, mediaType = type, releaseYear = 2024, genres = "", posterUrl = "", backdropUrl = "",
            overview = "", directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = runtime,
            status = status.name, totalEpisodes = total, watchedEpisodes = watched, completedOn = completedOn
        )

    private fun date(ms: Long) = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(ms))

    @Test fun titlesFromKeepsWatchingAndWatchlistOnly() {
        val items = listOf(
            media("w", "TV_SHOW", WatchStatus.WATCHING, total = 10, watched = 4),
            media("p", "MOVIE", WatchStatus.PLAN_TO_WATCH, runtime = 0),
            media("c", "MOVIE", WatchStatus.COMPLETED),
            media("h", "TV_SHOW", WatchStatus.ON_HOLD)
        )
        val titles = StreamingPlanner.titlesFrom(items, emptyMap(), { setOf("A") }, now).associateBy { it.id }
        assertEquals(setOf("w", "p"), titles.keys)
        assertEquals(6 * 40, titles.getValue("w").minutes)
        assertEquals(Kind.WATCHING, titles.getValue("w").kind)
        assertEquals(StreamingPlanner.DEFAULT_MOVIE_MINUTES, titles.getValue("p").minutes)
        assertFalse(titles.getValue("p").splittable)
    }

    @Test fun aLongRunningShowDoesNotFillEveryMonth() {
        // A daily show with thousands of episodes counts as at most MAX_PLANNED_EPISODES.
        val daily = media("daily", "TV_SHOW", WatchStatus.PLAN_TO_WATCH, runtime = 22, total = 9681)
        assertEquals(StreamingPlanner.MAX_PLANNED_EPISODES * 22, StreamingPlanner.minutesLeft(daily))
        val titles = StreamingPlanner.titlesFrom(
            listOf(daily, media("drama", "TV_SHOW", WatchStatus.PLAN_TO_WATCH, runtime = 30, total = 8)),
            emptyMap(),
            { if (it.id == "daily") setOf("A") else setOf("B") },
            now
        )
        val plan = StreamingPlanner.plan(titles, listOf(svc("A", 8f, false), svc("B", 9f, true)), weeklyMinutes = 120)
        val watched = plan.months.flatMap { m -> m.picks.flatMap { p -> p.slots.map { it.titleId } } }.toSet()
        assertTrue("drama" in watched)
    }

    @Test fun caughtUpShowsCountOnlyForEpisodesAiringInThePlan() {
        val items = listOf(
            media("soon", "TV_SHOW", WatchStatus.WATCHING),
            media("premiere", "TV_SHOW", WatchStatus.WATCHING),
            media("later", "TV_SHOW", WatchStatus.WATCHING),
            media("unknown", "TV_SHOW", WatchStatus.WATCHING)
        )
        val caughtUp = mapOf(
            "soon" to CaughtUpRules.State(true, date(now + 5 * StreamingPlanner.DAY_MS), 2, 5),
            "premiere" to CaughtUpRules.State(true, date(now + 40 * StreamingPlanner.DAY_MS), 3, 1),
            "later" to CaughtUpRules.State(true, date(now + 120 * StreamingPlanner.DAY_MS), 4, 1),
            "unknown" to CaughtUpRules.State(true, null, null, null)
        )
        val titles = StreamingPlanner.titlesFrom(items, caughtUp, { setOf("A") }, now).associateBy { it.id }
        assertEquals(setOf("soon", "premiere"), titles.keys)
        assertEquals(Kind.NEW_EPISODES, titles.getValue("soon").kind)
        assertEquals(0, titles.getValue("soon").availableFromMonth)
        assertEquals(StreamingPlanner.CONTINUING_EPISODES * 40, titles.getValue("soon").minutes)
        assertEquals(1, titles.getValue("premiere").availableFromMonth)
        assertEquals(StreamingPlanner.NEW_SEASON_EPISODES * 40, titles.getValue("premiere").minutes)
    }

    @Test fun paceFromHistoryCapsBingeDaysAndNeedsEnoughData() {
        val show = media("s", "TV_SHOW", WatchStatus.WATCHING, runtime = 40)
        // 16 episodes on 16 different days, plus one day where a whole season of 20 was marked at once.
        val spread = (1..16).map { TvProgressEntity("s", 1, it, "WATCHED", now - it * StreamingPlanner.DAY_MS) }
        val binge = (1..20).map { TvProgressEntity("s", 2, it, "WATCHED", now - 30 * StreamingPlanner.DAY_MS) }
        val weekly = StreamingPlanner.weeklyMinutesFromHistory(spread + binge, listOf(show), now)
        assertEquals((16 + 8) * 40 / 8, weekly)

        val old = TvProgressEntity("s", 1, 1, "WATCHED", now - 90 * StreamingPlanner.DAY_MS)
        assertNull(StreamingPlanner.weeklyMinutesFromHistory(listOf(old, spread.first()), listOf(show), now))
    }

    @Test fun effectivePacePrefersPresetThenHistoryThenDefault() {
        assertEquals(180, StreamingPlanner.effectiveWeeklyMinutes(3, 500))
        assertEquals(500, StreamingPlanner.effectiveWeeklyMinutes(0, 500))
        assertEquals(StreamingPlanner.DEFAULT_WEEKLY_MINUTES, StreamingPlanner.effectiveWeeklyMinutes(0, null))
    }

    // ---- Renewal dates ----

    private fun day(year: Int, month: Int, dayOfMonth: Int, hour: Int = 9): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, dayOfMonth, hour, 0, 0)
        }

    @Test fun nextRenewalHandlesShortMonthsAndToday() {
        val feb = StreamingPlanner.nextRenewal(31, day(2026, Calendar.FEBRUARY, 10))
        assertEquals(Calendar.FEBRUARY, feb.get(Calendar.MONTH))
        assertEquals(28, feb.get(Calendar.DAY_OF_MONTH))

        val today = StreamingPlanner.nextRenewal(31, day(2026, Calendar.JANUARY, 31))
        assertEquals(Calendar.JANUARY, today.get(Calendar.MONTH))
        assertEquals(31, today.get(Calendar.DAY_OF_MONTH))

        val next = StreamingPlanner.nextRenewal(3, day(2026, Calendar.FEBRUARY, 5))
        assertEquals(Calendar.MARCH, next.get(Calendar.MONTH))
        assertEquals(3, next.get(Calendar.DAY_OF_MONTH))

        val yearEnd = StreamingPlanner.nextRenewal(2, day(2026, Calendar.DECEMBER, 20))
        assertEquals(2027, yearEnd.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, yearEnd.get(Calendar.MONTH))
    }

    @Test fun daysBetweenCountsCalendarDays() {
        assertEquals(0, StreamingPlanner.daysBetween(day(2026, 2, 10, 23), day(2026, 2, 10, 0)))
        assertEquals(3, StreamingPlanner.daysBetween(day(2026, 2, 10, 23), day(2026, 2, 13, 0)))
    }
}
