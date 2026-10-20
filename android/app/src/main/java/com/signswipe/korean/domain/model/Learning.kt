package com.signswipe.korean.domain.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How a judgment maps to the scheduler (SRS FR-SR-02). */
enum class Rating(val value: Int) {
    AGAIN(1), HARD(2), GOOD(3);

    companion object {
        fun of(value: Int) = entries.first { it.value == value }
    }
}

/** Where a judgment was made. Only SCHEDULED judgments change the long-term schedule (FR-SR-04). */
enum class ReviewMode { SCHEDULED, PRACTICE, WEAK, ESSENTIAL }

/** One judgment. Reviews are append-only; undo appends a row that voids an earlier one (FR-OF-06). */
data class Review(
    val id: String,
    val cardId: String,
    val rating: Rating,
    val flippedBefore: Boolean,
    val mode: ReviewMode,
    val level: Int,
    val isSessionRepeat: Boolean,
    val voidsReviewId: String?,
    val sessionId: String,
    val reviewedAt: Long,
    val studyDay: LocalDate,
    val retention: Double,
) {
    val isVoid: Boolean get() = voidsReviewId != null
    val countsForSchedule: Boolean get() = !isVoid && !isSessionRepeat && (mode == ReviewMode.SCHEDULED || mode == ReviewMode.ESSENTIAL)
}

/** Scheduler state of one card; a cache that can always be rebuilt from reviews (FR-OF-04a). */
data class CardState(
    val cardId: String,
    val stability: Double,
    val difficulty: Double,
    val dueDay: LocalDate,
    val lastReviewDay: LocalDate,
    val introducedDay: LocalDate,
    val reps: Int,
    val lapses: Int,
    val lastRating: Rating,
    val schedulerVersion: String,
) {
    val intervalDays: Long get() = ChronoUnit.DAYS.between(lastReviewDay, dueDay)
    /** "learned": the latest counted judgment was know or hard (SRS 13.2) */
    val isLearned: Boolean get() = lastRating != Rating.AGAIN
    /** "mastered": learned and the next interval is 21 days or more (FR-SR-06) */
    val isMastered: Boolean get() = isLearned && intervalDays >= 21
    fun isDue(today: LocalDate) = !dueDay.isAfter(today)
}
