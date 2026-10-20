package com.signswipe.korean

import com.signswipe.korean.core.Clock
import com.signswipe.korean.domain.model.Rating
import com.signswipe.korean.domain.model.Review
import com.signswipe.korean.domain.model.ReviewMode
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger

class FakeClock(var millis: Long = 1_760_000_000_000L, var zoneId: ZoneId = ZoneId.of("Asia/Seoul")) : Clock {
    override fun nowMillis() = millis
    override fun zone(): ZoneId = zoneId
    fun advanceDays(days: Long) { millis += days * 86_400_000L }
}

private val seq = AtomicInteger()

fun review(
    cardId: String,
    rating: Rating,
    day: LocalDate,
    at: Long = day.toEpochDay() * 86_400_000L + 12 * 3_600_000L + seq.incrementAndGet(),
    mode: ReviewMode = ReviewMode.SCHEDULED,
    repeat: Boolean = false,
    voids: String? = null,
    id: String = "r" + seq.incrementAndGet(),
    retention: Double = 0.9,
) = Review(id, cardId, rating, false, mode, 1, repeat, voids, "s", at, day, retention)

val DAY0: LocalDate = LocalDate.of(2026, 10, 1)
