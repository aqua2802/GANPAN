package com.signswipe.korean.domain

import com.signswipe.korean.DAY0
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Deck
import com.signswipe.korean.domain.model.EssentialGroup
import com.signswipe.korean.domain.model.LocalizedText
import com.signswipe.korean.domain.model.Priority
import com.signswipe.korean.domain.model.Settings
import com.signswipe.korean.domain.model.StudyMode
import com.signswipe.korean.domain.model.TripRange
import com.signswipe.korean.domain.session.ModePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ModePlannerTest {
    private val decks = listOf(Deck("a", 1, "a", LocalizedText.en("A")), Deck("b", 2, "b", LocalizedText.en("B")))
    private val content = Content(
        decks,
        (1..12).map { i -> card("a$i", "a", i) } + (1..12).map { i -> card("b$i", "b", i) }
            .let { it } ,
    ).let { c ->
        // essentials: a1 (transit #0), b1 (emergency #1), b2 (emergency #0); core: a2, b3
        Content(c.decks, c.cards.map {
            when (it.id) {
                "a1" -> it.copy(priority = Priority.ESSENTIAL, essentialGroup = EssentialGroup.TRANSIT, essentialOrder = 0)
                "b1" -> it.copy(priority = Priority.ESSENTIAL, essentialGroup = EssentialGroup.EMERGENCY, essentialOrder = 1)
                "b2" -> it.copy(priority = Priority.ESSENTIAL, essentialGroup = EssentialGroup.EMERGENCY, essentialOrder = 0)
                "a2", "b3" -> it.copy(priority = Priority.CORE)
                else -> it
            }
        })
    }
    private val p = ModePlanner(Random(2))

    @Test fun essentialsGoEmergencyThenTransitThenDailyAndCountFromData() {
        assertEquals(listOf("b2", "b1", "a1"), p.essentials(content).map { it.id })
    }

    @Test fun essentialModeResumesFromTheSavedPosition() { // FR-MD-03
        val plan = p.batch(content, emptyMap(), Settings(studyMode = StudyMode.ESSENTIAL, essentialPosition = 1), DAY0)
        assertEquals(listOf("b1", "a1"), plan.cardIds)
        assertFalse(plan.practice)
    }

    @Test fun essentialModeIncludesCardsAlreadyLearned() {
        val plan = p.batch(content, mapOf("b2" to state("b2", due = 10, last = -1)), Settings(studyMode = StudyMode.ESSENTIAL), DAY0)
        assertEquals(3, plan.cardIds.size)
    }

    @Test fun freeStudyKeepsTheDailyGoalButTenMoreHasNoLimit() { // FR-MD-02
        val learnedToday = (1..10).associate { "a$it" to state("a$it", due = 7, last = 0) }
        val s = Settings(studyMode = StudyMode.FREE, dailyNew = 10)
        assertTrue(p.batch(content, learnedToday, s, DAY0).practice)
        assertEquals(10, p.batch(content, learnedToday, s, DAY0, extra = true).newCount)
    }

    @Test fun dueReviewsTakeAtMostHalfOfABatch() {
        val due = (1..8).associate { "a$it" to state("a$it", due = -1, last = -5) }
        val plan = p.batch(content, due, Settings(), DAY0)
        assertEquals(5, plan.dueCount)
        assertEquals(10, plan.cardIds.size)
    }

    @Test fun tripModeSplitsTheRangeOverTheDaysLeft() { // FR-PG-03
        val s = Settings(studyMode = StudyMode.TRIP, tripDate = DAY0.plusDays(4), tripRange = TripRange.ALL)
        val tp = p.tripPlan(content, emptyMap(), s, DAY0)!!
        assertEquals(6, tp.perDay) // 24 cards / 4 days
        val plan = p.batch(content, emptyMap(), s, DAY0)
        assertEquals(6, plan.newCount)
        assertEquals(listOf("b2", "b1", "a1"), plan.cardIds.take(3).sorted().let { listOf("b2", "b1", "a1").filter { id -> id in plan.cardIds } })
        assertTrue(plan.cardIds.take(3).all { content.cardsById[it]!!.priority == Priority.ESSENTIAL })
    }

    @Test fun tripModeRangeLimitsTheCards() {
        val s = Settings(studyMode = StudyMode.TRIP, tripDate = DAY0.plusDays(1), tripRange = TripRange.CORE)
        val plan = p.batch(content, emptyMap(), s, DAY0)
        assertEquals(setOf("a1", "b1", "b2", "a2", "b3"), plan.cardIds.toSet())
    }

    @Test fun tripModeTodaysShareCanBeExtendedWithTenMore() { // FR-MD-04
        val s = Settings(studyMode = StudyMode.TRIP, tripDate = DAY0.plusDays(24), tripRange = TripRange.ALL)
        assertEquals(1, p.batch(content, emptyMap(), s, DAY0).newCount)
        assertEquals(10, p.batch(content, emptyMap(), s, DAY0, extra = true).newCount)
    }

    @Test fun tripModeWarnsAboveTwentyFiveADay() {
        val many = Content(decks, (1..60).map { card("c$it", "a", it) })
        val tp = p.tripPlan(many, emptyMap(), Settings(studyMode = StudyMode.TRIP, tripDate = DAY0.plusDays(2)), DAY0)!!
        assertTrue(tp.tooMany)
    }

    @Test fun tripModeUsesOnlyThePickedDecksAndLevels() { // QA Q02
        val s = Settings(studyMode = StudyMode.TRIP, tripDate = DAY0.plusDays(1), tripRange = TripRange.ALL, selectedDecks = setOf("a"))
        val plan = p.batch(content, emptyMap(), s, DAY0)
        assertTrue(plan.cardIds.isNotEmpty() && plan.cardIds.all { it.startsWith("a") })
        assertEquals(12, p.tripPlan(content, emptyMap(), s, DAY0)!!.remaining)
        val hard = Content(decks, listOf(card("e1", "a", 1, difficulty = 1), card("h1", "a", 2, difficulty = 3)))
        val easyOnly = s.copy(difficulties = setOf(1))
        assertEquals(listOf("e1"), p.batch(hard, emptyMap(), easyOnly, DAY0).cardIds)
        assertEquals(1, p.tripPlan(hard, emptyMap(), easyOnly, DAY0)!!.remaining)
    }

    @Test fun tripPaceNeverExceedsWhatIsLeft() { // QA Q03: was "22 a day, 17 to go"
        val s = Settings(studyMode = StudyMode.TRIP, tripDate = DAY0.plusDays(1), tripRange = TripRange.ALL)
        val done = (1..5).associate { "a$it" to state("a$it", due = 7, last = 0, introduced = 0) }
        val tp = p.tripPlan(content, done, s, DAY0)!!
        assertEquals(19, tp.remaining)
        assertEquals(19, tp.pace)
        assertEquals(24, tp.perDay) // today's share still counts what was done today
    }

    @Test fun tripModeWithoutADateKeepsToTheDailyGoal() { // QA Q31
        val s = Settings(studyMode = StudyMode.TRIP, dailyNew = 5)
        assertEquals(5, p.batch(content, emptyMap(), s, DAY0).newCount)
        assertEquals(10, p.batch(content, emptyMap(), s, DAY0, extra = true).newCount)
    }

    @Test fun noTripDateMeansNoTripPlan() = assertNull(p.tripPlan(content, emptyMap(), Settings(), DAY0))
}
