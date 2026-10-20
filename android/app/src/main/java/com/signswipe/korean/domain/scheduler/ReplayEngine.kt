package com.signswipe.korean.domain.scheduler

import com.signswipe.korean.domain.model.CardState
import com.signswipe.korean.domain.model.Review

/**
 * Rebuilds card states from the append-only review log (FR-OF-04a). Rules:
 * voided reviews and void rows are skipped, practice / weak-list / redo judgments do not schedule,
 * and only the first counted judgment of a card per study day is applied (FR-SR-04).
 */
class ReplayEngine(private val scheduler: Scheduler) {

    fun replay(reviews: List<Review>): Map<String, CardState> {
        val voided = reviews.mapNotNull { it.voidsReviewId }.toSet()
        val states = HashMap<String, CardState>()
        reviews.asSequence()
            .filter { it.countsForSchedule && it.id !in voided }
            .sortedWith(compareBy<Review>({ it.reviewedAt }, { it.id }))
            .forEach { r ->
                val prev = states[r.cardId]
                if (prev != null && prev.lastReviewDay == r.studyDay) return@forEach // already judged this study day
                states[r.cardId] = scheduler.next(r.cardId, prev, r.rating, r.studyDay, r.retention)
            }
        return states
    }

    fun replayCard(cardId: String, reviews: List<Review>): CardState? = replay(reviews.filter { it.cardId == cardId })[cardId]
}
