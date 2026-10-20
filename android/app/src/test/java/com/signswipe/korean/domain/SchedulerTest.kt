package com.signswipe.korean.domain

import com.signswipe.korean.DAY0
import com.signswipe.korean.domain.model.Rating
import com.signswipe.korean.domain.scheduler.Fsrs45Scheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulerTest {
    private val s = Fsrs45Scheduler()

    @Test fun newCardKnownComesBackAfterAtLeastSevenDays() { // D-32
        val st = s.next("c", null, Rating.GOOD, DAY0, 0.9)
        assertTrue(st.intervalDays >= 7)
        assertEquals(DAY0, st.introducedDay)
    }

    @Test fun newCardMissedComesBackTomorrow() {
        val st = s.next("c", null, Rating.AGAIN, DAY0, 0.9)
        assertEquals(1, st.intervalDays)
        assertEquals(1, st.lapses)
        assertFalse(st.isLearned)
    }

    @Test fun peekThenKnowIsShorterThanKnow() {
        val hard = s.next("c", null, Rating.HARD, DAY0, 0.9)
        val good = s.next("c", null, Rating.GOOD, DAY0, 0.9)
        assertTrue(hard.intervalDays < good.intervalDays)
        assertTrue(hard.isLearned)
    }

    @Test fun intervalsGrowWithEachSuccessfulReview() {
        var st = s.next("c", null, Rating.GOOD, DAY0, 0.9)
        var last = st.intervalDays
        repeat(4) {
            st = s.next("c", st, Rating.GOOD, st.dueDay, 0.9)
            assertTrue("interval should grow: ${st.intervalDays} > $last", st.intervalDays > last)
            last = st.intervalDays
        }
        assertTrue(st.isMastered)
    }

    @Test fun forgettingAMasteredCardResetsToOneDayAndUnmasters() {
        var st = s.next("c", null, Rating.GOOD, DAY0, 0.9)
        repeat(4) { st = s.next("c", st, Rating.GOOD, st.dueDay, 0.9) }
        val lapse = s.next("c", st, Rating.AGAIN, st.dueDay, 0.9)
        assertEquals(1, lapse.intervalDays)
        assertFalse(lapse.isMastered)
        assertTrue(lapse.stability <= st.stability)
    }

    @Test fun higherTargetMemoryMeansShorterIntervals() {
        val base = s.next("c", null, Rating.GOOD, DAY0, 0.9)
        val low = s.next("c", base, Rating.GOOD, base.dueDay, 0.80)
        val high = s.next("c", base, Rating.GOOD, base.dueDay, 0.95)
        assertTrue(high.intervalDays < low.intervalDays)
    }

    @Test fun sameInputGivesSameOutput() {
        val a = s.next("c", null, Rating.GOOD, DAY0, 0.9)
        val b = s.next("c", null, Rating.GOOD, DAY0, 0.9)
        assertEquals(a, b)
        assertEquals(s.next("c", a, Rating.HARD, a.dueDay, 0.9), s.next("c", b, Rating.HARD, b.dueDay, 0.9))
    }

    @Test fun goldenValuesAreFixed() { // changing the formula or the parameters must be a deliberate decision
        assertEquals(4, Fsrs45Scheduler.intervalFor(3.7145, 0.9))
        assertEquals(1, Fsrs45Scheduler.intervalFor(1.4003, 0.9))
        assertEquals(0.9, Fsrs45Scheduler.retrievability(10.0, 10.0), 1e-9)
        val second = s.next("c", s.next("c", null, Rating.GOOD, DAY0, 0.9), Rating.GOOD, DAY0.plusDays(7), 0.9)
        assertEquals(DAY0.plusDays(7 + second.intervalDays), second.dueDay)
        assertEquals("fsrs-4.5-default+d32", s.version)
    }
}
