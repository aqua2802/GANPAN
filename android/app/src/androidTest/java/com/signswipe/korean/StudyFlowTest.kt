package com.signswipe.korean

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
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
import com.signswipe.korean.ui.SessionRequest
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** End-to-end on a device: first run → home → study → "don't know" shows the back → next (FR-SW-05, FR-SW-13). */
@RunWith(AndroidJUnit4::class)
class StudyFlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun freshInstall() {
        // the app process outlives each test, so wipe through the app's own repositories:
        // deleting the files would leave the open Room / DataStore instances holding the old state
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SignSwipeApp
        runBlocking {
            app.container.learningRepository.deleteAll()
            app.container.settingsRepository.clear()
        }
        app.container.sessionHub.request = SessionRequest()
        app.container.sessionHub.outcome = null
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun close() { scenario?.close() }

    private fun waitFor(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test fun firstRunToStudyAndBack() {
        waitFor("Skip")
        compose.onNodeWithText("Skip").performClick()
        waitFor("Start swiping")
        compose.onNodeWithText("Start swiping").performClick()
        waitFor("Show meaning")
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

    // ---- dragging the card (FR-SW-03, FR-SW-05, FR-SW-08) ----

    private fun startStudy() {
        waitFor("Skip")
        compose.onNodeWithText("Skip").performClick()
        waitFor("Start swiping")
        compose.onNodeWithText("Start swiping").performClick()
        waitFor("Show meaning")
    }

    /** the top card is the only node carrying the know / don't know / save accessibility actions */
    private fun topCard() = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))

    private fun waitForCount(text: String) = compose.waitUntil(10_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    /**
     * Slow drag (600 ms) so only the distance rule applies, not the flick rule. Sent through the system input path
     * in real time: Compose's virtual-clock swipe() under-counted a 750 px upward drag as 460 px on the S25+,
     * while a real adb swipe of the same length read 717 px (2026-10-21).
     */
    private fun drag(dx: Float, dyDp: Float = 0f, whileHeld: () -> Unit = {}) {
        val b = topCard().fetchSemanticsNode().boundsInWindow
        val inst = InstrumentationRegistry.getInstrumentation()
        val density = inst.targetContext.resources.displayMetrics.density
        val sx = b.center.x
        val sy = b.center.y
        val ex = sx + b.width * dx
        val ey = sy + dyDp * density
        val down = SystemClock.uptimeMillis()
        fun send(action: Int, x: Float, y: Float) {
            val e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
            inst.sendPointerSync(e)
            e.recycle()
        }
        send(MotionEvent.ACTION_DOWN, sx, sy)
        val steps = 30
        for (i in 1..steps) {
            SystemClock.sleep(20)
            send(MotionEvent.ACTION_MOVE, sx + (ex - sx) * i / steps, sy + (ey - sy) * i / steps)
        }
        whileHeld()
        send(MotionEvent.ACTION_UP, ex, ey)
    }

    @Test fun dragRightPastThirtyPercentKnows() {
        startStudy()
        // a short drag springs back without judging
        drag(0.1f)
        compose.waitForIdle()
        compose.onAllNodes(hasText("0/10")).assertCountEquals(1)
        drag(0.45f)
        waitForCount("1/10")
        // a new card swiped "know" moves on without showing the meaning (D-15)
        compose.onNodeWithText("Next").assertDoesNotExistSafe()
    }

    @Test fun dragLeftShowsBackThenDragRightMovesOn() {
        startStudy()
        drag(-0.45f)
        waitFor("Next")
        compose.onAllNodes(hasText("0/10")).assertCountEquals(1)
        // on the waiting back, dragging right is "next"
        drag(0.45f)
        waitForCount("1/10")
    }

    @Test fun dragRightOnPeekedBackKnowsNotDontKnow() {
        startStudy()
        compose.onNodeWithText("Show meaning").performClick()
        compose.waitForIdle()
        // the flip must not mirror the gesture: right stays "know" on the back
        drag(0.45f, whileHeld = {
            compose.waitForIdle()
            compose.onNodeWithText("✓ KNOW").assertExists()
            compose.onNodeWithText("✕ DON'T KNOW").assertDoesNotExistSafe()
        })
        waitForCount("1/10")
    }

    @Test fun dragUpBookmarksWithoutJudging() {
        startStudy()
        compose.onNodeWithText("☆").assertExists()
        drag(0f, dyDp = -200f)
        compose.waitUntil(10_000) { compose.onAllNodesWithText("★").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasText("0/10")).assertCountEquals(1)
        compose.onNodeWithText("Next").assertDoesNotExistSafe()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertDoesNotExistSafe() = assertDoesNotExist()
}
