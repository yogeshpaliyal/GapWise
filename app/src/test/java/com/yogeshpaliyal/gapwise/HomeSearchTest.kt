package com.yogeshpaliyal.gapwise

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.yogeshpaliyal.gapwise.data.EventEntity
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The search bar is on home from the start, and filters as you type. */
@RunWith(RobolectricTestRunner::class)
class HomeSearchTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Before
    fun seed() {
        val app = ApplicationProvider.getApplicationContext<GapwiseApp>()
        app.prefs.welcomeSeen = true
        val day = 24 * 60 * 60 * 1000L
        runBlocking {
            app.repository.createEvent(EventEntity(name = "Haircut", emoji = "💇", color = 0xFF8B5CF6, category = "Self-care"), System.currentTimeMillis() - 20 * day)
            app.repository.createEvent(EventEntity(name = "Oil change", emoji = "🛢️", color = 0xFF3B82F6, category = "Vehicle"), System.currentTimeMillis() - 90 * day)
        }
    }

    private fun waitOrDump(what: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(10_000, condition)
        } catch (e: Throwable) {
            throw AssertionError("Timed out waiting for: $what\n" + compose.onRoot().printToString(maxDepth = 30), e)
        }
    }

    private fun shown(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun searchBarFiltersHome() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitOrDump("home") { shown("Haircut") }
            // Search hides behind the icon in the top bar.
            compose.onNodeWithContentDescription("Search").performClick()
            compose.onNode(hasSetTextAction()).performTextInput("oil")
            // Oil change can sit below the fold until the search leaves it alone on screen.
            waitOrDump("only the match") { shown("Oil change") && !shown("Haircut") }
            compose.onNodeWithContentDescription("Close search").performClick()
            waitOrDump("search closed, all back") { shown("Haircut") }
        }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsAndInput(text: String) {
        assertExists()
        compose.onNode(hasSetTextAction()).performTextInput(text)
    }
}
