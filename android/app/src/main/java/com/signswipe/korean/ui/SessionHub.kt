package com.signswipe.korean.ui

import com.signswipe.korean.domain.model.ReviewMode
import com.signswipe.korean.domain.session.SessionSummary

/** What the next study session should contain. Null cardIds means "plan a regular session now". */
data class SessionRequest(
    val cardIds: List<String>? = null,
    val mode: ReviewMode = ReviewMode.SCHEDULED,
    val nothingDue: Boolean = false,
    /** "10 more": go past today's share in the trip-date mode (FR-MD-04) */
    val extra: Boolean = false,
)

data class SessionOutcome(
    val summary: SessionSummary,
    val completed: Boolean,
    val practice: Boolean,
    val durationMs: Long,
    val streak: Int,
    val streakCountedToday: Boolean,
    val dueTomorrow: Int,
    /** offer a harder or easier level after this batch (D-34) */
    val levelOffer: com.signswipe.korean.domain.session.LevelOffer? = null,
    /** a card the learner just got right, used for the example question */
    val sampleCardId: String? = null,
)

/** Hands the session request from Home/Saved to Study, and the outcome from Study to Summary. */
class SessionHub {
    var request: SessionRequest = SessionRequest()
    var outcome: SessionOutcome? = null
}
