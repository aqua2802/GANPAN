package com.signswipe.korean.domain

import com.signswipe.korean.DAY0
import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.domain.model.CardState
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Credit
import com.signswipe.korean.domain.model.Deck
import com.signswipe.korean.domain.model.LocalizedText
import com.signswipe.korean.domain.model.Point
import com.signswipe.korean.domain.model.Priority
import com.signswipe.korean.domain.model.Quad
import com.signswipe.korean.domain.model.Rating
import com.signswipe.korean.domain.model.Settings
import com.signswipe.korean.domain.model.SignImage
import com.signswipe.korean.domain.session.ProgressCalc
import com.signswipe.korean.domain.session.SessionPlanner
import com.signswipe.korean.domain.session.Streaks
import com.signswipe.korean.domain.session.TripGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

fun card(id: String, deck: String, order: Int, difficulty: Int = 1) = Card(
    id, deck, order, difficulty, Priority.GENERAL, null, "단어$id", "rom", LocalizedText.en("m$id"), emptyList(),
    "예문", LocalizedText.en("ex"), null, null,
    SignImage("images/$id.jpg", 100, 100, listOf(Quad(listOf(Point(.1, .1), Point(.2, .1), Point(.2, .2), Point(.1, .2))))),
    Credit("a", "CC0", null, false), "a", "b", "content",
)

fun state(id: String, due: Int, last: Int = due - 3, rating: Rating = Rating.GOOD, introduced: Int = last) = CardState(
    id, 3.0, 5.0, DAY0.plusDays(due.toLong()), DAY0.plusDays(last.toLong()), DAY0.plusDays(introduced.toLong()), 1, 0, rating, "v",
)

class PlannerAndProgressTest {
    private val decks = listOf(Deck("eat", 1, "먹기", LocalizedText.en("Eat")), Deck("health", 2, "건강", LocalizedText.en("Health")), Deck("empty", 3, "x", LocalizedText.en("X")))
    private val content = Content(
        decks,
        listOf(
            card("e1", "eat", 1), card("e2", "eat", 2), card("e3", "eat", 3, difficulty = 2), card("e4", "eat", 4),
            card("h1", "health", 1), card("h2", "health", 2, difficulty = 3), card("h3", "health", 3),
        ),
    )
    private val planner = SessionPlanner(Random(1))
    private val settings = Settings()

    @Test fun newCardsGoByDifficultyThenAlternateDecks() { // FR-SW-01
        assertEquals(listOf("e1", "h1", "e2", "h3", "e4", "e3", "h2"), planner.pickNew(content, emptyMap(), settings, 10))
    }

    @Test fun dueCardsComeFirstOldestFirstAndIgnoreDeckFilter() { // FR-DK-02a
        val states = mapOf("h1" to state("h1", due = -1), "e1" to state("e1", due = -5), "e2" to state("e2", due = 3))
        val plan = planner.plan(content, states, settings.copy(selectedDecks = setOf("eat")), DAY0)
        assertEquals(listOf("e1", "h1"), plan.cardIds.take(2))
        assertTrue(plan.cardIds.drop(2).all { it.startsWith("e") })
        assertEquals(2, plan.dueCount)
    }

    @Test fun dailyLimitCountsCardsIntroducedToday() {
        val states = mapOf("e1" to state("e1", due = 7, last = 0), "h1" to state("h1", due = 7, last = 0))
        val plan = planner.plan(content, states, settings.copy(dailyNew = 5), DAY0)
        assertEquals(3, plan.newCount)
    }

    @Test fun newCardsComeEasiestFirstFromEveryLevel() { // D-44: no level filter, the easy-first order stays
        val picked = planner.pickNew(content, emptyMap(), settings, 10)
        assertEquals(listOf("e1", "h1", "e2", "h3", "e4", "e3", "h2"), picked)
    }

    @Test fun nothingToDoGivesPracticeThatCountsForTheStreak() {
        val all = content.cards.associate { it.id to state(it.id, due = 10, last = -1) }
        val plan = planner.plan(content, all, settings, DAY0)
        assertTrue(plan.practice && plan.nothingDue)
        assertEquals(7, plan.cardIds.size)
    }

    @Test fun emptyDecksAreHidden() = assertFalse(content.visibleDecks.any { it.id == "empty" })

    @Test fun streakRules() {
        assertEquals(3, Streaks.current(listOf(DAY0, DAY0.minusDays(1), DAY0.minusDays(2)), DAY0))
        assertEquals(2, Streaks.current(listOf(DAY0.minusDays(1), DAY0.minusDays(2)), DAY0)) // today not done yet
        assertEquals(0, Streaks.current(listOf(DAY0.minusDays(2)), DAY0))
        assertTrue(Streaks.counts(completed = true, practice = false, nothingDue = false))
        assertTrue(Streaks.counts(completed = true, practice = true, nothingDue = true))
        assertFalse(Streaks.counts(completed = true, practice = true, nothingDue = false))
        assertFalse(Streaks.counts(completed = false, practice = false, nothingDue = false))
    }

    @Test fun deckProgressBuckets() {
        val states = mapOf(
            "e1" to state("e1", due = 30, last = 0),
            "e2" to state("e2", due = 5, last = 0),
            "e3" to state("e3", due = 1, last = 0, rating = Rating.AGAIN),
        )
        val p = ProgressCalc.deck(content, states, "eat")
        assertEquals(listOf(1, 1, 1, 1), listOf(p.mastered, p.learned, p.learning, p.fresh))
    }

    @Test fun tripGoal() {
        assertEquals(10, TripGoal.suggest(DAY0.plusDays(10), DAY0, 100))
        assertEquals(5, TripGoal.suggest(DAY0.plusDays(100), DAY0, 100))
        assertEquals(30, TripGoal.suggest(DAY0.plusDays(1), DAY0, 100))
        assertNull(TripGoal.suggest(DAY0, DAY0, 100))
        assertNull(TripGoal.suggest(DAY0.minusDays(3), DAY0, 100))
    }
}
