package com.example.ui.util

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WatchPilotTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdaptiveLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    private fun info(width: Dp, height: Dp = 800.dp) = AdaptiveLayoutInfo(
        widthClass = when {
            width < 600.dp -> AdaptiveWidthClass.COMPACT
            width < 840.dp -> AdaptiveWidthClass.MEDIUM
            else -> AdaptiveWidthClass.EXPANDED
        },
        availableWidth = width,
        availableHeight = height
    )

    @Test
    fun `phones keep their columns and wider screens get more`() {
        assertEquals(listOf(2, 3, 1), info(400.dp).run { listOf(posterGridColumns, posterWallColumns, cardGridColumns) })
        assertEquals(listOf(3, 4, 2), info(700.dp).run { listOf(posterGridColumns, posterWallColumns, cardGridColumns) })
        assertEquals(listOf(8, 9, 4), info(1920.dp).run { listOf(posterGridColumns, posterWallColumns, cardGridColumns) })
    }

    @Test
    fun `the top picture leaves room on a low screen`() {
        assertEquals(280.dp, info(400.dp).bannerHeight(wide = 340.dp, narrow = 280.dp))
        assertEquals(340.dp, info(1280.dp).bannerHeight(wide = 340.dp, narrow = 280.dp))
        assertEquals(220.dp, info(900.dp, 400.dp).bannerHeight(wide = 340.dp, narrow = 280.dp))
    }

    @Test
    @Config(qualifiers = "w1920dp-h1080dp-mdpi")
    fun `content stops at its widest and sits in the middle`() {
        compose.setContent { Box(Modifier.fillMaxSize()) { Box(Modifier.contentWidth(1280.dp).height(10.dp).testTag("page")) } }
        compose.onNodeWithTag("page").assertWidthIsEqualTo(1280.dp).assertLeftPositionInRootIsEqualTo(320.dp)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-television-xhdpi")
    fun `a TV uses the whole screen, with margins where a page asks for them`() {
        var seen = AdaptiveLayoutInfo()
        compose.setContent {
            WatchPilotTheme { AdaptiveLayoutProvider {
                seen = LocalAdaptiveLayoutInfo.current
                Box(Modifier.fillMaxSize().testTag("page")) { Box(Modifier.televisionMargins().fillMaxSize().testTag("setup")) }
            } }
        }
        compose.onNodeWithTag("page").assertWidthIsEqualTo(960.dp).assertLeftPositionInRootIsEqualTo(0.dp)
        compose.onNodeWithTag("setup").assertWidthIsEqualTo(864.dp).assertLeftPositionInRootIsEqualTo(48.dp)
        assertTrue(seen.isTelevision)
    }

    @Test
    fun `a phone uses the whole screen`() {
        var seen = AdaptiveLayoutInfo(isTelevision = true)
        compose.setContent { WatchPilotTheme { AdaptiveLayoutProvider { seen = LocalAdaptiveLayoutInfo.current } } }
        compose.waitForIdle()
        assertFalse(seen.isTelevision)
    }

    @Test
    fun `the down arrow leaves a text field`() {
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalInputModeManager provides keys) {
                Column {
                    BasicTextField("", {}, Modifier.arrowsLeaveField().testTag("field"), singleLine = true)
                    Button({}, Modifier.testTag("below")) { Text("Below") }
                }
            }
        }
        compose.onNodeWithTag("field").requestFocus()
        compose.onNodeWithTag("field").performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("below").assertIsFocused()
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-television-xhdpi")
    fun `with a remote, a page starts on its main choice and Back returns to the opened card`() {
        var title by mutableStateOf<String?>(null)
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalInputModeManager provides keys) {
                AdaptiveLayoutProvider {
                    val memory = rememberPageFocusMemory()
                    // As in the app: the page left behind fades out before it goes.
                    AnimatedContent(title, label = "page") { shown ->
                        FocusedPage(memory, shown ?: "home", if (shown == null) 0 else 1, current = transition.targetState == EnterExitState.Visible) {
                            if (shown == null) {
                                // A lazy list, like Home.
                                LazyColumn {
                                    item { Button({}, Modifier.testTag("first")) { Text("First") } }
                                    items(3) { i -> Button({}, Modifier.returnFocus().testTag("card$i")) { Text("$i") } }
                                    // After the cards, so it must not take focus back from the one returned to.
                                    item { Button({}, Modifier.startFocus().testTag("main")) { Text("Main") } }
                                }
                            } else Column {
                                Button({}, Modifier.testTag("back")) { Text("Back") }
                                Button({}, Modifier.startFocus().testTag("watch")) { Text("Watch") }
                            }
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("main").assertIsFocused()
        compose.onNodeWithTag("card1").requestFocus()
        compose.runOnIdle { title = "a title" }
        compose.onNodeWithTag("watch").assertIsFocused()
        compose.runOnIdle { title = null }
        compose.onNodeWithTag("card1").assertIsFocused()
    }

    /** Buttons take focus only while keys are in use, as on a TV; the test device starts in touch mode. */
    private val keys = object : InputModeManager {
        override val inputMode = InputMode.Keyboard
        override fun requestInputMode(inputMode: InputMode) = true
    }
}
