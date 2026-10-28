package com.signswipe.korean.domain

import com.signswipe.korean.domain.model.Rating
import com.signswipe.korean.domain.model.ReviewMode
import com.signswipe.korean.domain.repository.WeakChange
import com.signswipe.korean.domain.session.Effect
import com.signswipe.korean.domain.session.Phase
import com.signswipe.korean.domain.session.SessionEngine as E
import com.signswipe.korean.domain.session.SessionState
import com.signswipe.korean.domain.session.Summaries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionEngineTest {
    private var n = 0
    private fun id() = "r${n++}"
    private fun start(vararg ids: String, mode: ReviewMode = ReviewMode.SCHEDULED, weak: Set<String> = emptySet()) =
        E.start(mode, ids.toList(), weak, emptySet(), newIds = ids.toSet())

    private fun record(t: com.signswipe.korean.domain.session.Transition) = t.effects.filterIsInstance<Effect.Record>().single()

    @Test fun knowWithoutPeekIsGoodAndMovesOn() {
        val t = E.know(start("a", "b"), id())
        assertEquals(Rating.GOOD, record(t).rating)
        assertEquals("b", t.state.current)
        assertEquals("a", t.state.knownChip)
    }

    @Test fun peekThenKnowIsHard() { // FR-SW-07
        val t = E.know(E.peek(start("a", "b")).state, id())
        assertEquals(Rating.HARD, record(t).rating)
        assertEquals(WeakChange.ADD, record(t).weak)
        assertNull(t.state.knownChip)
    }

    @Test fun dontKnowShowsTheBackAndWaits() { // FR-SW-05
        val t = E.dontKnow(start("a", "b"), id())
        assertEquals(Rating.AGAIN, record(t).rating)
        assertTrue(t.state.awaiting && t.state.flipped)
        assertEquals("a", t.state.current)
        val next = E.know(t.state, id()) // any move while waiting only advances
        assertTrue(next.effects.isEmpty())
        assertEquals("b", next.state.current)
    }

    @Test fun peekThenDontKnowGoesStraightOn() {
        val t = E.dontKnow(E.peek(start("a", "b")).state, id())
        assertEquals(Rating.AGAIN, record(t).rating)
        assertFalse(t.state.awaiting)
        assertEquals("b", t.state.current)
    }

    @Test fun missedCardsAreOfferedAgainOnceInOrder() { // D-31
        var s = start("a", "b", "c")
        s = E.next(E.dontKnow(s, id()).state).state
        s = E.know(E.peek(s).state, id()).state
        s = E.know(s, id()).state
        assertEquals(Phase.REDO_PROMPT, s.phase)
        s = E.startRedo(s).state
        assertEquals(listOf("a", "b"), s.queue)
        val t = E.know(s, id())
        assertTrue(record(t).isSessionRepeat)
        s = E.know(t.state, id()).state
        assertEquals(Phase.DONE, s.phase) // only one redo round
    }

    @Test fun noMissedCardsMeansNoRedoQuestion() {
        val s = E.know(E.know(start("a", "b"), id()).state, id()).state
        assertEquals(Phase.DONE, s.phase)
    }

    @Test fun skippingTheRedoEndsTheSession() {
        val s = E.next(E.dontKnow(start("a"), id()).state).state
        assertEquals(Phase.DONE, E.skipRedo(s).state.phase)
    }

    @Test fun undoThreeTimesRestoresEverything() { // FR-SW-09
        val s0 = start("a", "b", "c", "d")
        val ids = listOf(id(), id(), id())
        var s = E.know(s0, ids[0]).state
        s = E.next(E.dontKnow(s, ids[1]).state).state
        s = E.know(E.peek(s).state, ids[2]).state
        val voids = mutableListOf<String>()
        repeat(3) {
            val t = E.undo(s)
            voids += (t.effects.single() as Effect.Void).voidsReviewId
            s = t.state
        }
        assertEquals(ids.reversed(), voids)
        assertEquals(s0.queue, s.queue)
        assertTrue(s.results.isEmpty() && s.missed.isEmpty() && s.weak.isEmpty())
        assertFalse(s.canUndo)
    }

    @Test fun undoPutsTheWeakFlagBack() {
        val t = E.dontKnow(start("a", weak = setOf("a")), id())
        assertEquals(WeakChange.NONE, record(t).weak) // already weak
        val undo = E.undo(t.state).effects.single() as Effect.Void
        assertTrue(undo.weakBefore)
    }

    @Test fun bookmarkIsNotAJudgmentAndWorksAfterPeeking() { // FR-SW-08, QA Q09: only the swipe-up is front-only
        val t = E.toggleBookmark(start("a"))
        assertEquals(Effect.Bookmark("a", true), t.effects.single())
        assertEquals("a", t.state.current)
        assertEquals(Effect.Bookmark("a", false), E.toggleBookmark(E.peek(t.state).state).effects.single())
    }

    @Test fun weakListPracticeRemovesOnlyCleanKnows() { // FR-BM-03
        val s = start("a", "b", mode = ReviewMode.WEAK, weak = setOf("a", "b"))
        val t1 = E.know(s, id())
        assertEquals(WeakChange.REMOVE, record(t1).weak)
        val t2 = E.know(E.peek(t1.state).state, id())
        assertEquals(WeakChange.NONE, record(t2).weak)
        assertEquals(setOf("b"), t2.state.weak)
    }

    @Test fun summaryCountsFirstJudgmentsOnly() {
        var s: SessionState = start("a", "b", "c")
        s = E.next(E.dontKnow(s, id()).state).state // a missed
        s = E.know(s, id()).state // b known
        s = E.know(E.peek(s).state, id()).state // c peeked
        s = E.startRedo(s).state
        s = E.know(s, id()).state // a recovered
        s = E.next(E.dontKnow(s, id()).state).state // c still missed
        val sum = Summaries.of(s)
        assertEquals(5, sum.judged)
        assertEquals(33, sum.accuracyPercent)
        assertEquals(2, sum.newlyLearned)
        assertEquals(listOf("c"), sum.missedCards)
        assertEquals(1, sum.recovered)
    }

    @Test fun peekedKnowsStayInLookAgainLikeTheRedoPrompt() { // QA Q17
        var s: SessionState = start("a", "b")
        s = E.know(E.peek(s).state, id()).state // a peeked, then know (unsure)
        s = E.next(E.dontKnow(s, id()).state).state // b missed
        assertEquals(listOf("a", "b"), s.missed)
        s = E.skipRedo(s).state
        assertEquals(listOf("a", "b"), Summaries.of(s).missedCards)
    }

    @Test fun emptySessionIsDone() {
        assertEquals(Phase.DONE, start().phase)
        assertTrue(E.know(start(), id()).effects.isEmpty())
    }
}
