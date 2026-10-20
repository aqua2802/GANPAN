package com.signswipe.korean.domain

import com.signswipe.korean.DAY0
import com.signswipe.korean.domain.model.Rating
import com.signswipe.korean.domain.model.ReviewMode
import com.signswipe.korean.domain.scheduler.Fsrs45Scheduler
import com.signswipe.korean.domain.scheduler.ReplayEngine
import com.signswipe.korean.review
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class ReplayEngineTest {
    private val sched = Fsrs45Scheduler()
    private val replay = ReplayEngine(sched)

    @Test fun onlyTheFirstJudgmentOfTheDayCounts() {
        val st = replay.replay(listOf(review("a", Rating.AGAIN, DAY0), review("a", Rating.GOOD, DAY0)))["a"]!!
        assertEquals(Rating.AGAIN, st.lastRating)
        assertEquals(1, st.reps)
    }

    @Test fun voidedReviewIsSkippedAndTheNextOneCountsInstead() {
        val first = review("a", Rating.AGAIN, DAY0, id = "x1")
        val voidRow = review("a", Rating.AGAIN, DAY0, voids = "x1")
        val again = review("a", Rating.GOOD, DAY0)
        val st = replay.replay(listOf(first, voidRow, again))["a"]!!
        assertEquals(Rating.GOOD, st.lastRating)
    }

    @Test fun undoingTheOnlyReviewLeavesTheCardNew() {
        val first = review("a", Rating.GOOD, DAY0, id = "y1")
        assertNull(replay.replayCard("a", listOf(first, review("a", Rating.GOOD, DAY0, voids = "y1"))))
    }

    @Test fun practiceWeakAndRedoJudgmentsDoNotSchedule() {
        val st = replay.replay(
            listOf(
                review("a", Rating.GOOD, DAY0),
                review("a", Rating.AGAIN, DAY0.plusDays(1), mode = ReviewMode.PRACTICE),
                review("a", Rating.AGAIN, DAY0.plusDays(2), mode = ReviewMode.WEAK),
                review("a", Rating.AGAIN, DAY0.plusDays(3), repeat = true),
            ),
        )["a"]!!
        assertEquals(1, st.reps)
        assertEquals(Rating.GOOD, st.lastRating)
    }

    @Test fun inputOrderDoesNotMatter() {
        val rnd = Random(7)
        val log = (0 until 300).map { i ->
            review("c${i % 9}", Rating.entries[rnd.nextInt(3)], DAY0.plusDays((i / 9).toLong()), at = i * 1000L)
        }
        val expected = replay.replay(log)
        repeat(5) { assertEquals(expected, replay.replay(log.shuffled(Random(it)))) }
    }

    @Test fun cardByCardReplayEqualsFullReplay() {
        val rnd = Random(3)
        val log = (0 until 200).map { i ->
            review("c${rnd.nextInt(6)}", Rating.entries[rnd.nextInt(3)], DAY0.plusDays((i / 5).toLong()), at = i * 1000L)
        }
        val full = replay.replay(log)
        full.keys.forEach { id -> assertEquals(full[id], replay.replayCard(id, log)) }
    }
}
