package com.signswipe.korean.domain.session

import com.signswipe.korean.domain.model.CardState
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Settings
import java.time.LocalDate
import kotlin.random.Random

data class SessionPlan(
    val cardIds: List<String>,
    val practice: Boolean,
    /** practice offered because nothing was due and no new cards were left (counts for the streak, FR-PG-02) */
    val nothingDue: Boolean,
    val dueCount: Int,
    val newCount: Int,
)

/** Builds the regular session queue exactly like the HTML prototype's plan()/pickNew() (SRS FR-SW-01, 5.5). */
class SessionPlanner(private val random: Random = Random.Default) {

    fun dueCards(content: Content, states: Map<String, CardState>, today: LocalDate): List<String> =
        states.values.filter { it.isDue(today) && it.cardId in content.cardsById }
            .sortedWith(compareBy<CardState>({ it.dueDay }, { it.cardId }))
            .map { it.cardId }

    fun introducedToday(states: Map<String, CardState>, today: LocalDate) = states.values.count { it.introducedDay == today }

    fun newLeftToday(settings: Settings, states: Map<String, CardState>, today: LocalDate) =
        (settings.dailyNew - introducedToday(states, today)).coerceAtLeast(0)

    /** the decks picked on the home screen, in content order (FR-DK-02) */
    fun selectedDecks(content: Content, settings: Settings): List<String> {
        val all = content.visibleDecks.map { it.id }
        return settings.selectedDecks?.let { sel -> all.filter { it in sel } } ?: all
    }

    /** new cards only: deck and difficulty filters apply here, never to due reviews (FR-DK-02a) */
    fun newPool(content: Content, states: Map<String, CardState>, settings: Settings): List<String> {
        val decks = selectedDecks(content, settings).toSet()
        return content.cards.filter { it.deckId in decks && it.difficulty in settings.difficulties && it.id !in states }.map { it.id }
    }

    /** difficulty ascending; inside one difficulty, take one card from each selected deck in turn */
    fun pickNew(content: Content, states: Map<String, CardState>, settings: Settings, n: Int): List<String> {
        if (n <= 0) return emptyList()
        val pool = newPool(content, states, settings).toSet()
        val decks = selectedDecks(content, settings)
        val out = mutableListOf<String>()
        for (d in listOf(1, 2, 3)) {
            val byDeck = decks.map { deck ->
                ArrayDeque(content.cardsIn(deck).filter { it.id in pool && it.difficulty == d }.sortedBy { it.order }.map { it.id })
            }
            while (out.size < n && byDeck.any { it.isNotEmpty() }) {
                for (q in byDeck) if (q.isNotEmpty() && out.size < n) out += q.removeFirst()
            }
        }
        return out
    }

    fun plan(content: Content, states: Map<String, CardState>, settings: Settings, today: LocalDate): SessionPlan {
        val due = dueCards(content, states, today).take(MAX_DUE)
        val fresh = pickNew(content, states, settings, minOf(MAX_NEW, newLeftToday(settings, states, today)))
        if (due.isNotEmpty() || fresh.isNotEmpty()) {
            return SessionPlan(due + fresh, practice = false, nothingDue = false, dueCount = due.size, newCount = fresh.size)
        }
        val decks = selectedDecks(content, settings).toSet()
        val practice = content.cards.filter { it.deckId in decks }.map { it.id }.shuffled(random).take(PRACTICE_SIZE)
        return SessionPlan(practice, practice = true, nothingDue = true, dueCount = 0, newCount = 0)
    }

    companion object {
        const val MAX_DUE = 30
        const val MAX_NEW = 10
        const val PRACTICE_SIZE = 10
    }
}
