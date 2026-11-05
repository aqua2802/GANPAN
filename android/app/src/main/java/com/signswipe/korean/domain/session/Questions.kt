package com.signswipe.korean.domain.session

import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Settings
import kotlin.random.Random

/** The question formats of the Expert difficulty, besides the plain swipe card (SRS FR-LV-01~03, D-45). */
sealed interface Question {
    val cardId: String

    /** sign → pick its meaning out of four */
    data class MeaningChoice(override val cardId: String, val options: List<String>) : Question

    /** meaning → pick the matching sign photo out of four */
    data class SignChoice(override val cardId: String, val options: List<String>) : Question

    /** word hidden on the sign; tap syllable tiles in order (no keyboard needed) */
    data class Tiles(override val cardId: String, val answer: List<String>, val tiles: List<String>) : Question
}

object Questions {
    const val OPTIONS = 4
    const val TILES = 6

    /** syllables of a word, spaces dropped ("나가는 곳" → 나 가 는 곳) */
    fun syllables(word: String): List<String> = word.filter { !it.isWhitespace() }.map { it.toString() }

    enum class Format { SWIPE, CHOICE, TILES }

    /**
     * Every run of three cards holds one of each format in its own random order, so the three stay about even
     * within a session while no two sessions look the same. [seed] changes per session.
     */
    fun expertFormat(index: Int, seed: Int): Format = Format.entries.shuffled(Random(seed + index / 3))[index % 3]

    /**
     * The question for [card], or null for a swipe. Beginner is always a swipe, and so is a card seen for the first
     * time, whatever the difficulty (FR-LV-01). [seed] mixes the formats; [random] builds the question.
     */
    fun forCard(card: Card, content: Content, level: Int, firstTime: Boolean, index: Int, lang: String, seed: Int, random: Random): Question? {
        if (firstTime || level < Settings.LEVEL_EXPERT) return null
        return when (expertFormat(index, seed)) {
            Format.SWIPE -> null
            Format.CHOICE -> if ((index / 3) % 2 == 0) meaningChoice(card, content, lang, random) else signChoice(card, content, lang, random)
            Format.TILES -> tiles(card, content, random)
        }
    }

    /** the number saved with a review for the format answered (1 swipe, 2 choice, 3 tiles), the same as in older records */
    fun reviewLevel(q: Question?): Int = when (q) {
        null -> 1
        is Question.MeaningChoice, is Question.SignChoice -> 2
        is Question.Tiles -> 3
    }

    /** distractors: same deck first, never a card with the same word or meaning (FR-LV-02) */
    private fun distractors(card: Card, content: Content, lang: String, random: Random, n: Int): List<Card> {
        val meaning = card.meaning.get(lang)
        fun ok(c: Card) = c.id != card.id && c.ko != card.ko && c.meaning.get(lang) != meaning
        val same = content.cards.filter { it.deckId == card.deckId && ok(it) }.shuffled(random)
        val other = content.cards.filter { it.deckId != card.deckId && ok(it) }.shuffled(random)
        return (same + other).distinctBy { it.meaning.get(lang) }.take(n)
    }

    fun meaningChoice(card: Card, content: Content, lang: String, random: Random): Question.MeaningChoice =
        Question.MeaningChoice(card.id, (distractors(card, content, lang, random, OPTIONS - 1).map { it.id } + card.id).shuffled(random))

    fun signChoice(card: Card, content: Content, lang: String, random: Random): Question.SignChoice =
        Question.SignChoice(card.id, (distractors(card, content, lang, random, OPTIONS - 1).map { it.id } + card.id).shuffled(random))

    fun tiles(card: Card, content: Content, random: Random): Question.Tiles {
        val answer = syllables(card.ko)
        val pool = (content.cards.filter { it.deckId == card.deckId } + content.cards.shuffled(random))
            .flatMap { syllables(it.ko) }.filter { it !in answer }.distinct().shuffled(random)
        val extra = pool.take((TILES - answer.size).coerceAtLeast(2))
        return Question.Tiles(card.id, answer, (answer + extra).shuffled(random))
    }

    fun isCorrect(q: Question, picked: String): Boolean = when (q) {
        is Question.MeaningChoice, is Question.SignChoice -> picked == q.cardId
        is Question.Tiles -> picked == q.answer.joinToString("")
    }
}

/** What to offer at the end of a batch (D-34). */
sealed interface LevelOffer {
    /** [right] of [total] first answers were right; shown in the offer instead of a fixed "9 of 10" (QA Q07) */
    data class Up(val to: Int, val right: Int = 0, val total: Int = 0) : LevelOffer
    data class Down(val to: Int) : LevelOffer
}

object LevelOffers {
    const val BATCH = 10
    const val UP_PERCENT = 90
    const val DOWN_RATIO = 0.6

    /**
     * A batch of 10 or more with 90% of the first answers right, in any study mode → offer Expert, unless the user
     * said "later" to it before. Under 60% on Expert → ask once ever whether to go back. Never changes the difficulty by itself.
     */
    fun after(s: SessionState, level: Int, declined: Set<Int>): LevelOffer? {
        val firsts = s.results.filter { it.firstInSession && it.round == 1 }
        if (firsts.isEmpty()) return null
        val ok = firsts.count { it.rating == com.signswipe.korean.domain.model.Rating.GOOD }
        val ratio = ok.toDouble() / firsts.size
        return when {
            level < Settings.LEVEL_EXPERT && firsts.size >= BATCH && ok * 100 >= firsts.size * UP_PERCENT && Settings.LEVEL_EXPERT !in declined -> LevelOffer.Up(Settings.LEVEL_EXPERT, ok, firsts.size)
            level >= Settings.LEVEL_EXPERT && firsts.size >= 5 && ratio < DOWN_RATIO && Settings.LEVEL_BEGINNER !in declined -> LevelOffer.Down(Settings.LEVEL_BEGINNER)
            else -> null
        }
    }
}
