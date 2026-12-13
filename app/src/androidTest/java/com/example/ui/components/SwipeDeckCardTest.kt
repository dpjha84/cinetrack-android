package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ui.theme.WatchPilotTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Pass / Watch tonight buttons and swipes keep working card after card (5.6 bug: taps stopped after the first card). */
@RunWith(AndroidJUnit4::class)
class SwipeDeckCardTest {
    @get:Rule val rule = createComposeRule()
    private var back by androidx.compose.runtime.mutableStateOf(false)

    @Test
    fun buttonsDecide() {
        val decisions = mutableListOf<Boolean>()
        rule.setContent {
            var index by remember { mutableIntStateOf(0) }
            if (back) { back = false; index -= 1 }
            WatchPilotTheme {
                Column {
                    SwipeDeckCard(cardKey = "$index", nudge = index == 0, onDecision = { decisions += it; index++ }) { decide ->
                        Card {
                            Column {
                                Text("Card $index")
                                Row {
                                    OutlinedButton(onClick = { decide(false) }, modifier = Modifier.testTag("pass")) { Text("Pass") }
                                    Button(onClick = { decide(true) }, modifier = Modifier.testTag("like")) { Text("Watch tonight") }
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithTag("like").performClick()
        rule.waitForIdle(); Thread.sleep(500); rule.waitForIdle()
        assertEquals("after like", listOf(true), decisions)
        rule.onNodeWithText("Card 1").assertExists()
        rule.onNodeWithTag("pass").performClick()
        rule.waitForIdle(); Thread.sleep(500); rule.waitForIdle()
        assertEquals("after pass", listOf(true, false), decisions)

        // Swipe, then tap, then swipe again.
        rule.onNodeWithTag("swipe_deck_card").performTouchInput { swipeRight() }
        rule.waitForIdle(); Thread.sleep(500); rule.waitForIdle()
        rule.onNodeWithTag("like").performClick()
        rule.waitForIdle(); Thread.sleep(500); rule.waitForIdle()
        rule.onNodeWithTag("swipe_deck_card").performTouchInput { swipeLeft() }
        rule.waitForIdle(); Thread.sleep(500); rule.waitForIdle()
        rule.onNodeWithTag("pass").performClick()
        rule.waitForIdle(); Thread.sleep(500); rule.waitForIdle()
        assertEquals("mixed", listOf(true, false, true, true, false, false), decisions)

        // A card that comes back (failed save) can be decided again.
        back = true
        rule.waitForIdle()
        rule.onNodeWithText("Card 5").assertExists()
        rule.onNodeWithTag("like").performClick()
        rule.waitForIdle(); Thread.sleep(500); rule.waitForIdle()
        assertEquals("came back", 7, decisions.size)
    }
}
