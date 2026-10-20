package com.signswipe.korean.domain

import com.signswipe.korean.core.StudyDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class StudyDayTest {
    private val seoul = ZoneId.of("Asia/Seoul")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int, zone: ZoneId = seoul) =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    @Test fun before4amBelongsToThePreviousDay() {
        assertEquals(LocalDate.of(2026, 10, 20), StudyDay.of(at(2026, 10, 21, 3, 59), seoul))
    }

    @Test fun from4amIsTheNewDay() {
        assertEquals(LocalDate.of(2026, 10, 21), StudyDay.of(at(2026, 10, 21, 4, 0), seoul))
    }

    @Test fun sameInstantGivesTheLocalStudyDayInEachZone() {
        val t = at(2026, 10, 21, 10, 0) // 10:00 in Seoul = 21:00 the day before in New York
        assertEquals(LocalDate.of(2026, 10, 21), StudyDay.of(t, seoul))
        assertEquals(LocalDate.of(2026, 10, 20), StudyDay.of(t, ZoneId.of("America/New_York")))
    }

    @Test fun clockTurnedBackKeepsTheOrder() {
        assertEquals(1000L, StudyDay.monotonic(now = 500L, lastReviewAt = 1000L))
        assertEquals(2000L, StudyDay.monotonic(now = 2000L, lastReviewAt = 1000L))
        assertEquals(10L, StudyDay.monotonic(now = 10L, lastReviewAt = null))
    }
}
