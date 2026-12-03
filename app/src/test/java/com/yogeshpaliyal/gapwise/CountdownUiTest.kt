package com.yogeshpaliyal.gapwise

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.assertIsEnabled
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** New countdown from the editor: it shows days to go on home and opens its details. */
@RunWith(RobolectricTestRunner::class)
class CountdownUiTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Before
    fun skipWelcome() {
        ApplicationProvider.getApplicationContext<GapwiseApp>().prefs.welcomeSeen = true
    }

    private fun waitOrDump(what: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(10_000, condition)
        } catch (e: Throwable) {
            throw AssertionError("Timed out waiting for: $what\n" + compose.onRoot().printToString(maxDepth = 30), e)
        }
    }

    @Test
    fun countdownFromEditorToDetails() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithContentDescription("New event").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Countdown").performClick()
            compose.onNode(hasSetTextAction() and hasText("What do you want to track?")).performTextInput("Goa trip")
            compose.onNodeWithText("When is it?").performScrollTo().assertExists()
            compose.onNodeWithText("Pick a date").performScrollTo().performClick()
            compose.onNodeWithText("OK").performClick()
            compose.onNodeWithText("Add event").performScrollTo().assertIsEnabled().performClick()
            waitOrDump("countdown on home") { compose.onAllNodesWithText("days to go", substring = true).fetchSemanticsNodes().isNotEmpty() }
            compose.onAllNodesWithText("Goa trip")[0].performClick()
            waitOrDump("countdown details") { compose.onAllNodesWithText("Time left").fetchSemanticsNodes().isNotEmpty() }
        }
    }
}
