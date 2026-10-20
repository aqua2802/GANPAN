package com.signswipe.korean.domain.scheduler

import com.signswipe.korean.domain.model.CardState
import com.signswipe.korean.domain.model.Rating
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

interface Scheduler {
    val version: String
    fun next(cardId: String, state: CardState?, rating: Rating, day: LocalDate, retention: Double): CardState
}

/**
 * FSRS-4.5 with its published default parameters, fixed in code so replays are deterministic (FR-SR-01, FR-SR-07).
 * Extra rule D-32: a new card judged "know" (Good) first comes back after at least 7 days (FR-SR-10).
 */
class Fsrs45Scheduler : Scheduler {
    override val version = VERSION

    override fun next(cardId: String, state: CardState?, rating: Rating, day: LocalDate, retention: Double): CardState {
        val g = rating.value
        if (state == null) {
            val s = W[g - 1]
            val d = clampD(W[4] - (g - 3) * W[5])
            val interval = when (rating) {
                Rating.AGAIN -> 1L
                Rating.HARD -> intervalFor(s, retention)
                Rating.GOOD -> max(FIRST_KNOW_MIN_DAYS, intervalFor(s, retention))
            }
            return CardState(
                cardId = cardId, stability = s, difficulty = d,
                dueDay = day.plusDays(interval), lastReviewDay = day, introducedDay = day,
                reps = 1, lapses = if (rating == Rating.AGAIN) 1 else 0, lastRating = rating, schedulerVersion = version,
            )
        }
        val elapsed = max(0L, ChronoUnit.DAYS.between(state.lastReviewDay, day)).toDouble()
        val r = retrievability(elapsed, state.stability)
        val oldD = state.difficulty
        val newD = clampD(W[7] * W[4] + (1 - W[7]) * (oldD - W[6] * (g - 3)))
        val newS = if (rating == Rating.AGAIN) {
            min(state.stability, W[11] * oldD.pow(-W[12]) * ((state.stability + 1).pow(W[13]) - 1) * exp(W[14] * (1 - r)))
        } else {
            val hardPenalty = if (rating == Rating.HARD) W[15] else 1.0
            state.stability * (exp(W[8]) * (11 - oldD) * state.stability.pow(-W[9]) * (exp(W[10] * (1 - r)) - 1) * hardPenalty + 1)
        }
        val interval = if (rating == Rating.AGAIN) 1L else intervalFor(newS, retention)
        return state.copy(
            stability = newS, difficulty = newD,
            dueDay = day.plusDays(interval), lastReviewDay = day,
            reps = state.reps + 1, lapses = state.lapses + if (rating == Rating.AGAIN) 1 else 0,
            lastRating = rating, schedulerVersion = version,
        )
    }

    companion object {
        const val VERSION = "fsrs-4.5-default+d32"
        const val FIRST_KNOW_MIN_DAYS = 7L
        private const val DECAY = -0.5
        private const val FACTOR = 19.0 / 81.0
        val W = doubleArrayOf(
            0.4872, 1.4003, 3.7145, 13.8206, 5.1618, 1.2298, 0.8975, 0.031, 1.6474,
            0.1367, 1.0461, 2.1072, 0.0793, 0.3246, 1.587, 0.2272, 2.8755,
        )

        fun retrievability(elapsedDays: Double, stability: Double) = (1 + FACTOR * elapsedDays / stability).pow(DECAY)

        fun intervalFor(stability: Double, retention: Double): Long {
            val raw = stability / FACTOR * (retention.pow(1 / DECAY) - 1)
            return raw.roundToLong().coerceIn(1L, 36500L)
        }

        private fun clampD(d: Double) = d.coerceIn(1.0, 10.0)
    }
}
