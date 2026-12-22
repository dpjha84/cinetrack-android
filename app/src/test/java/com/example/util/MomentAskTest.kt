package com.example.util

import com.example.util.MomentAsk.Answers
import com.example.util.MomentAsk.Question
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class MomentAskTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    private fun may(q: Question, a: Answers = Answers(), asked: Boolean = false, at: Long = now) =
        MomentAsk.mayAsk(q, a, asked, at)

    @Test
    fun oneQuestionPerVisit() {
        Question.entries.forEach {
            assertTrue(may(it))
            assertFalse(may(it, asked = true))
        }
    }

    @Test
    fun noKeepsAQuestionAwayTwoDaysThenSevenThenForGood() {
        val first = Answers(noCount = 1, lastNoAt = now)
        assertFalse(may(Question.LIKED, first, at = now + 2 * day - 1))
        assertTrue(may(Question.LIKED, first, at = now + 2 * day))
        val second = Answers(noCount = 2, lastNoAt = now)
        assertFalse(may(Question.LIKED, second, at = now + 7 * day - 1))
        assertTrue(may(Question.LIKED, second, at = now + 7 * day))
        assertFalse(may(Question.LIKED, Answers(noCount = 3, lastNoAt = now), at = now + 900 * day))
    }

    @Test
    fun episodesAreAskedUntilYesOnceTheOthersKeepComing() {
        assertFalse(may(Question.EPISODES, Answers(saidYes = true)))
        assertTrue(may(Question.LIKED, Answers(saidYes = true)))
        assertTrue(may(Question.SEEN, Answers(saidYes = true)))
    }

    @Test
    fun aNewVisitStartsAfterHalfAnHourAway() {
        assertFalse(MomentAsk.isNewVisit(leftAt = 0L, now = now)) // never left
        assertFalse(MomentAsk.isNewVisit(leftAt = now - 29 * 60_000L, now = now))
        assertTrue(MomentAsk.isNewVisit(leftAt = now - 30 * 60_000L, now = now))
    }

    @Test
    fun answersAreKeptPerQuestionAndYesStartsTheWaitingOver() {
        val context = RuntimeEnvironment.getApplication()
        MomentAsk.recordNo(context, Question.LIKED, now)
        MomentAsk.recordNo(context, Question.LIKED, now + day)
        assertEquals(Answers(2, now + day, false), MomentAsk.answers(context, Question.LIKED))
        assertEquals(Answers(), MomentAsk.answers(context, Question.SEEN))
        MomentAsk.recordYes(context, Question.LIKED)
        assertEquals(Answers(0, 0L, true), MomentAsk.answers(context, Question.LIKED))
    }
}
