package com.signswipe.korean.domain.session

import com.signswipe.korean.domain.model.CardState
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Rating
import com.signswipe.korean.domain.model.Settings
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

data class SessionSummary(
    val judged: Int,
    val accuracyPercent: Int,
    val newlyLearned: Int,
    val missedCards: List<String>,
    val recovered: Int,
)

object Summaries {
    /** accuracy = first judgments in the session that were "know" without peeking (FR-PG-01) */
    fun of(s: SessionState): SessionSummary {
        val firsts = s.results.filter { it.firstInSession }
        val pct = if (firsts.isEmpty()) 0 else Math.round(firsts.count { it.rating == Rating.GOOD } * 100.0 / firsts.size).toInt()
        val learned = firsts.count { it.cardId in s.newIds && it.rating != Rating.AGAIN }
        val last = LinkedHashMap<String, Rating>()
        s.results.forEach { last[it.cardId] = it.rating }
        // "look again" = the cards offered for redo that are still not a clean know (peeked knows included, QA Q17)
        val missed = last.filterValues { it != Rating.GOOD }.keys.toList()
        val recovered = firsts.count { it.rating != Rating.GOOD && last[it.cardId] == Rating.GOOD }
        return SessionSummary(s.results.size, pct, learned, missed, recovered)
    }
}

object Streaks {
    /** consecutive study days ending today, or yesterday if today is not done yet (FR-PG-02) */
    fun current(days: Collection<LocalDate>, today: LocalDate): Int {
        val set = days.toSet()
        var d = if (today in set) today else today.minusDays(1)
        var n = 0
        while (d in set) { n++; d = d.minusDays(1) }
        return n
    }

    /** a session counts if it was completed and was regular, or was the practice offered because nothing was due */
    fun counts(completed: Boolean, practice: Boolean, nothingDue: Boolean) = completed && (!practice || nothingDue)
}

data class DeckProgress(val mastered: Int, val learned: Int, val learning: Int, val fresh: Int) {
    val total get() = mastered + learned + learning + fresh
}

object ProgressCalc {
    fun deck(content: Content, states: Map<String, CardState>, deckId: String): DeckProgress {
        var m = 0; var l = 0; var g = 0; var f = 0
        for (c in content.cardsIn(deckId)) {
            val st = states[c.id]
            when {
                st == null -> f++
                st.isMastered -> m++
                st.isLearned -> l++
                else -> g++
            }
        }
        return DeckProgress(m, l, g, f)
    }

    fun dueTomorrow(states: Map<String, CardState>, today: LocalDate) = states.values.count { !it.dueDay.isAfter(today.plusDays(1)) }
}

object TripGoal {
    /** HTML onboarding/settings: new cards a day to finish the remaining new cards by the trip date, 5~30 */
    fun suggest(tripDate: LocalDate, today: LocalDate, remainingNew: Int): Int? {
        val days = ChronoUnit.DAYS.between(today, tripDate)
        if (days <= 0) return null
        return ceil(remainingNew.toDouble() / days).toInt().coerceIn(Settings.MIN_DAILY_NEW, Settings.MAX_DAILY_NEW)
    }

    fun daysUntil(tripDate: LocalDate, today: LocalDate) = ChronoUnit.DAYS.between(today, tripDate)
}
