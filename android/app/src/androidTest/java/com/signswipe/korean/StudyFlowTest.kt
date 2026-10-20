package com.signswipe.korean

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** End-to-end on a device: first run → home → study → "don't know" shows the back → next (FR-SW-05, FR-SW-13). */
@RunWith(AndroidJUnit4::class)
class StudyFlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun freshInstall() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        ctx.deleteDatabase("signswipe.db")
        File(ctx.filesDir, "datastore").deleteRecursively()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun close() { scenario?.close() }

    private fun waitFor(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test fun firstRunToStudyAndBack() {
        waitFor("Skip")
        compose.onNodeWithText("Skip").performClick()
        waitFor("Start swiping")
        compose.onNodeWithText("Start swiping").performClick()
        waitFor("뜻 보기")
        // before judging, the meaning is nowhere on screen (FR-SW-13)
        compose.onNodeWithText("Next").assertDoesNotExistSafe()
        compose.onNodeWithContentDescription("Don't know").performClick()
        waitFor("Next")
        compose.onNodeWithText("Next").assertIsDisplayed()
        compose.onNodeWithText("Next").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("1/10")).fetchSemanticsNodes().isNotEmpty() }
        // undo brings the card back
        compose.onNode(hasContentDescription("Undo")).performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("0/10")).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertDoesNotExistSafe() = assertDoesNotExist()
}
