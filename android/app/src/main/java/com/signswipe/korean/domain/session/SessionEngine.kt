package com.signswipe.korean.domain.session

import com.signswipe.korean.domain.model.Rating
import com.signswipe.korean.domain.model.ReviewMode
import com.signswipe.korean.domain.repository.WeakChange

enum class Phase { CARD, REDO_PROMPT, DONE }

data class Judgment(val cardId: String, val rating: Rating, val flipped: Boolean, val firstInSession: Boolean, val round: Int)

/** What the caller must store. The engine itself never touches storage (DESIGN 7.5). */
sealed interface Effect {
    data class Record(
        val reviewId: String,
        val cardId: String,
        val rating: Rating,
        val flipped: Boolean,
        val mode: ReviewMode,
        val isSessionRepeat: Boolean,
        val weak: WeakChange,
    ) : Effect

    data class Void(val voidsReviewId: String, val cardId: String, val weakBefore: Boolean) : Effect
    data class Bookmark(val cardId: String, val on: Boolean) : Effect
}

private data class UndoEntry(val before: SessionState, val reviewId: String, val cardId: String, val weakBefore: Boolean)

data class SessionState(
    val mode: ReviewMode,
    val queue: List<String>,
    val round: Int = 1,
    val phase: Phase = if (queue.isEmpty()) Phase.DONE else Phase.CARD,
    /** the back of the current card has been seen (peek, or shown after "don't know") */
    val flipped: Boolean = false,
    /** "don't know" was given and the back is shown; the next move only advances (FR-SW-05) */
    val awaiting: Boolean = false,
    val missed: List<String> = emptyList(),
    val results: List<Judgment> = emptyList(),
    val weak: Set<String> = emptySet(),
    val bookmarks: Set<String> = emptySet(),
    val newIds: Set<String> = emptySet(),
    val roundTotal: Int = queue.size,
    val roundDone: Int = 0,
    /** card just answered "know" without peeking: the UI offers a short "show meaning" chip (HTML) */
    val knownChip: String? = null,
    internal val history: List<Any> = emptyList(),
) {
    val current: String? get() = if (phase == Phase.CARD) queue.firstOrNull() else null
    val next: String? get() = if (phase == Phase.CARD) queue.getOrNull(1) else null
    val canUndo: Boolean get() = history.isNotEmpty()
    val isRedo: Boolean get() = round > 1
}

data class Transition(val state: SessionState, val effects: List<Effect> = emptyList())

/** Pure state machine for one study session (SRS FR-SW-05~09, FR-SW-06 as changed by D-31, FR-BM-03). */
object SessionEngine {

    fun start(mode: ReviewMode, cardIds: List<String>, weak: Set<String>, bookmarks: Set<String>, newIds: Set<String>) =
        SessionState(mode = mode, queue = cardIds.distinct(), weak = weak, bookmarks = bookmarks, newIds = newIds)

    /** "Show meaning" before judging. Peeking turns a later "know" into Hard (FR-SW-07). */
    fun peek(s: SessionState): Transition =
        if (s.current == null || s.awaiting) Transition(s) else Transition(s.copy(flipped = true, knownChip = null))

    fun know(s: SessionState, reviewId: String): Transition = judge(s, reviewId, dont = false)
    fun dontKnow(s: SessionState, reviewId: String): Transition = judge(s, reviewId, dont = true)

    private fun judge(s: SessionState, reviewId: String, dont: Boolean): Transition {
        val id = s.current ?: return Transition(s)
        if (s.awaiting) return Transition(advance(s)) // any move while the back is shown just goes on
        val rating = when {
            dont -> Rating.AGAIN
            s.flipped -> Rating.HARD
            else -> Rating.GOOD
        }
        val weakChange = weakChangeFor(s, rating)
        val newWeak = when (weakChange) {
            WeakChange.ADD -> s.weak + id
            WeakChange.REMOVE -> s.weak - id
            WeakChange.NONE -> s.weak
        }
        val firstInSession = s.results.none { it.cardId == id }
        val judged = s.copy(
            results = s.results + Judgment(id, rating, s.flipped, firstInSession, s.round),
            missed = if (s.round == 1 && rating != Rating.GOOD && id !in s.missed) s.missed + id else s.missed,
            weak = newWeak,
            history = s.history + UndoEntry(s, reviewId, id, weakBefore = id in s.weak),
        )
        val effect = Effect.Record(reviewId, id, rating, s.flipped, s.mode, isSessionRepeat = s.round > 1, weak = weakChange)
        val after = if (dont && !s.flipped) {
            judged.copy(flipped = true, awaiting = true, knownChip = null)
        } else {
            advance(judged).copy(knownChip = if (rating == Rating.GOOD) id else null)
        }
        return Transition(after, listOf(effect))
    }

    private fun weakChangeFor(s: SessionState, rating: Rating): WeakChange = when {
        s.mode == ReviewMode.WEAK && s.round == 1 -> if (rating == Rating.GOOD) WeakChange.REMOVE else WeakChange.NONE
        rating == Rating.GOOD -> WeakChange.NONE
        else -> if (s.current in s.weak) WeakChange.NONE else WeakChange.ADD
    }

    /** "Next" while the back of a missed card is shown (FR-SW-05). Creates no judgment. */
    fun next(s: SessionState): Transition = if (s.awaiting) Transition(advance(s)) else Transition(s)

    private fun advance(s: SessionState): SessionState {
        val rest = s.queue.drop(1)
        val base = s.copy(queue = rest, flipped = false, awaiting = false, roundDone = s.roundDone + 1)
        if (rest.isNotEmpty()) return base
        return if (s.round == 1 && s.missed.isNotEmpty()) base.copy(phase = Phase.REDO_PROMPT) else base.copy(phase = Phase.DONE)
    }

    /** "See missed cards again": once, in the order they were first missed, without changing the schedule (D-31). */
    fun startRedo(s: SessionState): Transition {
        if (s.phase != Phase.REDO_PROMPT) return Transition(s)
        return Transition(
            s.copy(queue = s.missed, round = 2, phase = Phase.CARD, roundTotal = s.missed.size, roundDone = 0, history = emptyList(), knownChip = null),
        )
    }

    fun skipRedo(s: SessionState): Transition =
        if (s.phase == Phase.REDO_PROMPT) Transition(s.copy(phase = Phase.DONE)) else Transition(s)

    /** Undo the last judgment (FR-SW-09): restores the queue and asks storage to void the review. */
    fun undo(s: SessionState): Transition {
        val last = s.history.lastOrNull() as? UndoEntry ?: return Transition(s)
        val restored = last.before.copy(bookmarks = s.bookmarks, knownChip = null)
        return Transition(restored, listOf(Effect.Void(last.reviewId, last.cardId, last.weakBefore)))
    }

    /** Bookmark from either side with the button; only the swipe-up is limited to the front (FR-SW-08, QA Q09). Not a judgment. */
    fun toggleBookmark(s: SessionState): Transition {
        val id = s.current ?: return Transition(s)
        val on = id !in s.bookmarks
        return Transition(s.copy(bookmarks = if (on) s.bookmarks + id else s.bookmarks - id), listOf(Effect.Bookmark(id, on)))
    }

    fun dismissChip(s: SessionState) = s.copy(knownChip = null)
}
