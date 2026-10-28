package com.signswipe.korean.domain

import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Deck
import com.signswipe.korean.domain.model.LocalizedText
import com.signswipe.korean.domain.model.ReviewMode
import com.signswipe.korean.domain.session.LevelOffer
import com.signswipe.korean.domain.session.LevelOffers
import com.signswipe.korean.domain.session.Question
import com.signswipe.korean.domain.session.Questions
import com.signswipe.korean.domain.session.SessionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertNull(Questions.forCard(pharmacy, content, 3, firstTime = true, index = 0, lang = "en", random = Random(1)))
        assertNull(Questions.forCard(pharmacy, content, 1, firstTime = false, index = 0, lang = "en", random = Random(1)))
    }

    @Test fun levelTwoAlternatesTheTwoFormats() {
        assertTrue(Questions.forCard(pharmacy, content, 2, false, 0, "en", Random(1)) is Question.MeaningChoice)
        assertTrue(Questions.forCard(pharmacy, content, 2, false, 1, "en", Random(1)) is Question.SignChoice)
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

    @Test fun nineOfTenOffersTheNextLevel() { // D-34
        assertEquals(LevelOffer.Up(2, right = 9, total = 10), LevelOffers.after(session(9, 1), level = 1, declined = emptySet()))
        assertNull(LevelOffers.after(session(8, 2), level = 1, declined = emptySet()))
        assertNull(LevelOffers.after(session(9, 0), level = 1, declined = emptySet())) // fewer than 10 cards
    }

    @Test fun laterMeansNeverAskAgain() {
        assertNull(LevelOffers.after(session(10, 0), level = 1, declined = setOf(2)))
        assertEquals(LevelOffer.Up(3, right = 10, total = 10), LevelOffers.after(session(10, 0), level = 2, declined = setOf(2)))
    }

    @Test fun underSixtyPercentOffersToGoBack() {
        assertEquals(LevelOffer.Down(1), LevelOffers.after(session(2, 8), level = 2, declined = emptySet()))
        assertNull(LevelOffers.after(session(2, 8), level = 1, declined = emptySet()))
    }
}
