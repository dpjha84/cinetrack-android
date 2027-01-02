package com.example.ui.components

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.example.ui.theme.WatchPilotTheme
import com.example.ui.util.AdaptiveLayoutInfo
import com.example.ui.util.LocalAdaptiveLayoutInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What a person with a remote runs into, and the texts shared with the phone. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemoteControlTest {
    @get:Rule
    val compose = createComposeRule()

    private val keys = object : InputModeManager {
        override val inputMode = InputMode.Keyboard
        override fun requestInputMode(inputMode: InputMode) = true
    }

    private fun show(television: Boolean, content: @Composable () -> Unit) = compose.setContent {
        WatchPilotTheme {
            CompositionLocalProvider(
                LocalAdaptiveLayoutInfo provides AdaptiveLayoutInfo(isTelevision = television),
                LocalInputModeManager provides keys
            ) { content() }
        }
    }

    @Test
    fun theAppListCountsAnyNumberOfApps() {
        var chosen by mutableStateOf(setOf("Netflix"))
        show(television = false) { StreamingAppsSheet("IN", chosen, emptyMap(), onToggle = {}, onDone = {}, onDismiss = {}) }
        compose.onNodeWithText("Done · 1 app").assertExists()
        // Crashed in the first 5.10.0 build.
        chosen = setOf("Netflix", "Prime Video")
        compose.onNodeWithText("Done · 2 apps").assertExists()
        chosen = chosen + "Zee5"
        compose.onNodeWithText("Done · 3 apps").assertExists()
    }

    private var undone by mutableIntStateOf(0)
    private var opened by mutableIntStateOf(0)
    private var left by mutableStateOf(false)

    @Composable
    private fun Message() = MessageFrame(hasButtons = true, onLeave = { left = true }) {
        Row {
            TextButton({ undone++ }, Modifier.testTag("undo")) { Text("Undo") }
            TextButton({ opened++ }, Modifier.testTag("view")) { Text("View") }
        }
    }

    @Test
    fun aRemoteReachesTheButtonsOfAMessage() {
        show(television = true) { Message() }
        // The test device gives a second window no focus of its own, as a TV does.
        compose.onNodeWithTag("view").requestFocus()
        compose.onNodeWithTag("view").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.runOnIdle { assertEquals(1, opened) }
        compose.onNodeWithTag("view").performKeyInput { pressKey(Key.DirectionLeft) }
        compose.onNodeWithTag("undo").assertIsFocused()
        compose.onNodeWithTag("undo").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.runOnIdle { assertEquals(1, undone); assertFalse(left) }
        compose.onNodeWithTag("undo").performKeyInput { pressKey(Key.DirectionUp) }
        compose.runOnIdle { assertTrue(left) }
    }

    @Test
    fun onAPhoneAMessageTakesNothingOver() {
        show(television = false) { Message() }
        compose.onNodeWithTag("message_frame").assertDoesNotExist()
        compose.onNodeWithTag("view").assertIsDisplayed()
    }

    @Test
    fun aTvShowsNoBackArrow() {
        show(television = true) { SubScreenHeader("Tonight", "Three picks", onBack = {}) }
        compose.onNodeWithText("Tonight").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
    }

    @Test
    fun aPhoneShowsABackArrow() {
        show(television = false) { SubScreenHeader("Tonight", "Three picks", onBack = {}) }
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
    }
}
