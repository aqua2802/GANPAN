package com.signswipe.korean.domain.session

import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.domain.model.Content
import kotlin.random.Random

/** Question formats for levels 2 and 3 (SRS FR-LV-01~03, D-33). Level 1 is the plain swipe card. */
sealed interface Question {
    val cardId: String

    /** sign → pick its meaning out of four (level 2a) */
    data class MeaningChoice(override val cardId: String, val options: List<String>) : Question

    /** meaning → pick the matching sign photo out of four (level 2b) */
    data class SignChoice(override val cardId: String, val options: List<String>) : Question

    /** word hidden on the sign; tap syllable tiles in order (level 3, no keyboard needed) */
    data class Tiles(override val cardId: String, val answer: List<String>, val tiles: List<String>) : Question
}

object Questions {
    const val OPTIONS = 4
    const val TILES = 6

    /** syllables of a word, spaces dropped ("나가는 곳" → 나 가 는 곳) */
    fun syllables(word: String): List<String> = word.filter { !it.isWhitespace() }.map { it.toString() }

    /**
     * The question for [card]. Cards seen for the first time are always swiped (null), whatever the level (FR-LV-01).
     * [index] alternates the two level-2 formats; [random] is injected so tests are repeatable.
     */
    fun forCard(card: Card, content: Content, level: Int, firstTime: Boolean, index: Int, lang: String, random: Random): Question? {
        if (firstTime || level <= 1) return null
        return when (level) {
            2 -> if (index % 2 == 0) meaningChoice(card, content, lang, random) else signChoice(card, content, lang, random)
            else -> tiles(card, content, random)
        }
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
    const val UP_RATIO = 0.9
    const val DOWN_RATIO = 0.6

    /**
     * 9 or more of 10 first answers right → offer the next level, unless the user said "later" to it before.
     * Under 60% → ask once whether to go back a level. Never changes the level by itself.
     */
    fun after(s: SessionState, level: Int, declined: Set<Int>): LevelOffer? {
        val firsts = s.results.filter { it.firstInSession && it.round == 1 }
        if (firsts.isEmpty()) return null
        val ok = firsts.count { it.rating == com.signswipe.korean.domain.model.Rating.GOOD }
        val ratio = ok.toDouble() / firsts.size
        return when {
            level < 3 && firsts.size >= BATCH && ok >= Math.ceil(BATCH * UP_RATIO) && (level + 1) !in declined -> LevelOffer.Up(level + 1, ok, firsts.size)
            level > 1 && firsts.size >= 5 && ratio < DOWN_RATIO -> LevelOffer.Down(level - 1)
            else -> null
        }
    }
}
