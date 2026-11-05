package com.signswipe.korean.domain

import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Deck
import com.signswipe.korean.domain.model.LocalizedText
import com.signswipe.korean.domain.model.ReviewMode
import com.signswipe.korean.domain.model.Settings
import com.signswipe.korean.domain.session.LevelOffer
import com.signswipe.korean.domain.session.LevelOffers
import com.signswipe.korean.domain.session.Question
import com.signswipe.korean.domain.session.Questions
import com.signswipe.korean.domain.session.SessionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuestionsTest {
    private val content = Content(
        listOf(Deck("h", 1, "h", LocalizedText.en("H")), Deck("t", 2, "t", LocalizedText.en("T"))),
        listOf(
            card("1", "h", 1).copy(ko = "약국", meaning = LocalizedText.en("pharmacy")),
            card("2", "h", 2).copy(ko = "병원", meaning = LocalizedText.en("hospital")),
            card("3", "h", 3).copy(ko = "치과", meaning = LocalizedText.en("dentist")),
            card("4", "h", 4).copy(ko = "한의원", meaning = LocalizedText.en("Korean medicine clinic")),
            card("5", "h", 5).copy(ko = "약방", meaning = LocalizedText.en("pharmacy")), // same meaning as 1
            card("6", "t", 1).copy(ko = "나가는 곳", meaning = LocalizedText.en("way out")),
            card("7", "t", 2).copy(ko = "택시", meaning = LocalizedText.en("taxi")),
        ),
    )
    private val pharmacy = content.cardsById.getValue("1")

    @Test fun firstTimeCardsAreAlwaysSwiped() { // FR-LV-01
        (0..8).forEach { i ->
            assertNull(Questions.forCard(pharmacy, content, Settings.LEVEL_EXPERT, firstTime = true, index = i, lang = "en", seed = 5, random = Random(1)))
        }
    }

    @Test fun beginnerIsOnlySwipes() { // D-45
        (0..8).forEach { i ->
            assertNull(Questions.forCard(pharmacy, content, Settings.LEVEL_BEGINNER, firstTime = false, index = i, lang = "en", seed = 5, random = Random(1)))
        }
    }

    @Test fun expertMixesTheFormatsAboutEvenly() { // D-45
        val qs = (0 until 30).map { i -> Questions.forCard(pharmacy, content, Settings.LEVEL_EXPERT, false, i, "en", seed = 5, random = Random(i)) }
        assertEquals(10, qs.count { it == null })
        assertEquals(10, qs.count { it is Question.Tiles })
        assertEquals(10, qs.count { it is Question.MeaningChoice || it is Question.SignChoice })
        assertTrue(qs.any { it is Question.MeaningChoice } && qs.any { it is Question.SignChoice })
    }

    @Test fun theMixChangesBetweenSessions() {
        val mix = { seed: Int -> (0 until 30).map { Questions.expertFormat(it, seed) } }
        assertEquals(mix(5), mix(5))
        assertNotEquals(mix(5), mix(6))
    }

    @Test fun savedLevelsMoveToTheTwoDifficulties() { // D-45
        assertEquals(Settings.LEVEL_BEGINNER, Settings.levelFromSaved(1))
        assertEquals(Settings.LEVEL_EXPERT, Settings.levelFromSaved(2))
        assertEquals(Settings.LEVEL_EXPERT, Settings.levelFromSaved(3))
    }

    @Test fun reviewsKeepTheFormatAnswered() {
        assertEquals(1, Questions.reviewLevel(null))
        assertEquals(2, Questions.reviewLevel(Questions.signChoice(pharmacy, content, "en", Random(1))))
        assertEquals(3, Questions.reviewLevel(Questions.tiles(pharmacy, content, Random(1))))
    }

    @Test fun choicesHaveFourDistinctMeaningsIncludingTheAnswerAndPreferTheSameDeck() { // FR-LV-02
        repeat(20) { seed ->
            val q = Questions.meaningChoice(pharmacy, content, "en", Random(seed))
            assertEquals(4, q.options.size)
            assertTrue("1" in q.options)
            assertFalse("same meaning must not be a distractor", "5" in q.options)
            assertEquals(4, q.options.map { content.cardsById.getValue(it).meaning.english }.distinct().size)
            assertTrue(q.options.filter { it != "1" }.all { content.cardsById.getValue(it).deckId == "h" })
        }
    }

    @Test fun tilesContainTheWordPlusDistractorsAndIgnoreSpaces() { // FR-LV-03
        val way = content.cardsById.getValue("6")
        val q = Questions.tiles(way, content, Random(3))
        assertEquals(listOf("나", "가", "는", "곳"), q.answer)
        assertTrue(q.tiles.containsAll(q.answer))
        assertTrue(q.tiles.size >= 6)
        assertTrue(Questions.isCorrect(q, "나가는곳"))
        assertFalse(Questions.isCorrect(q, "가나는곳"))
    }

    @Test fun choiceIsCorrectOnlyForTheCard() {
        val q = Questions.signChoice(pharmacy, content, "en", Random(4))
        assertTrue(Questions.isCorrect(q, "1"))
        assertFalse(Questions.isCorrect(q, q.options.first { it != "1" }))
    }

    private fun session(right: Int, wrong: Int) = (0 until right + wrong).fold(
        SessionEngine.start(ReviewMode.SCHEDULED, (0 until right + wrong).map { "c$it" }, emptySet(), emptySet(), emptySet()),
    ) { s, i -> if (i < right) SessionEngine.know(s, "r$i").state else SessionEngine.next(SessionEngine.dontKnow(s, "r$i").state).state }

    @Test fun nineOfTenOffersExpert() { // D-45
        assertEquals(LevelOffer.Up(2, right = 9, total = 10), LevelOffers.after(session(9, 1), level = 1, declined = emptySet()))
        assertNull(LevelOffers.after(session(8, 2), level = 1, declined = emptySet()))
        assertNull(LevelOffers.after(session(9, 0), level = 1, declined = emptySet())) // fewer than 10 cards
    }

    @Test fun aLongSessionNeedsTheSameShareRightNotJustNineRight() { // QA-09: 9 of 30 (a 30% must-know session) offered a harder way
        assertNull(LevelOffers.after(session(9, 21), level = 1, declined = emptySet()))
        assertEquals(LevelOffer.Up(2, right = 27, total = 30), LevelOffers.after(session(27, 3), level = 1, declined = emptySet()))
        assertNull(LevelOffers.after(session(26, 4), level = 1, declined = emptySet()))
    }

    @Test fun laterMeansNeverAskAgain() {
        assertNull(LevelOffers.after(session(10, 0), level = 1, declined = setOf(2)))
        assertNull(LevelOffers.after(session(10, 0), level = Settings.LEVEL_EXPERT, declined = emptySet())) // nothing above Expert
    }

    @Test fun goingBackIsAskedOnlyOnce() { // D-45
        assertNull(LevelOffers.after(session(2, 8), level = Settings.LEVEL_EXPERT, declined = setOf(Settings.LEVEL_BEGINNER)))
    }

    @Test fun underSixtyPercentOffersToGoBack() {
        assertEquals(LevelOffer.Down(1), LevelOffers.after(session(2, 8), level = 2, declined = emptySet()))
        assertNull(LevelOffers.after(session(2, 8), level = 1, declined = emptySet()))
    }
}
