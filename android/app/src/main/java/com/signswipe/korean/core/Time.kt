package com.signswipe.korean.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The only source of "now" (DESIGN 4): tests swap it for a fake. */
interface Clock {
    fun nowMillis(): Long
    fun zone(): ZoneId
}

object SystemClock : Clock {
    override fun nowMillis() = System.currentTimeMillis()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}

/** A study day starts at 4 AM local time (SRS FR-SR-05). */
object StudyDay {
    const val BOUNDARY_HOURS = 4L

    fun of(millis: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).minusHours(BOUNDARY_HOURS).toLocalDate()

    fun today(clock: Clock): LocalDate = of(clock.nowMillis(), clock.zone())

    /** A judgment can never be earlier than the last one, even if the device clock was turned back (SRS 15.12). */
    fun monotonic(now: Long, lastReviewAt: Long?): Long = if (lastReviewAt != null && now < lastReviewAt) lastReviewAt else now
}
