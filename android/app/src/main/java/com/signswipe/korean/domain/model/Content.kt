package com.signswipe.korean.domain.model

/** Text in several languages. A missing language falls back to English (SRS NFR-10, DESIGN 9.1). */
data class LocalizedText(private val values: Map<String, String>) {
    fun get(language: String): String? = values[language] ?: values[FALLBACK]
    val english: String? get() = values[FALLBACK]
    /** whether this language is written, not just covered by the fallback */
    fun has(language: String) = values.containsKey(language)

    companion object {
        const val FALLBACK = "en"
        fun en(text: String) = LocalizedText(mapOf(FALLBACK to text))
    }
}

/** A point as a fraction of the photo's width and height (0..1). */
data class Point(val x: Double, val y: Double)

/** Four corners of the target word, clockwise from the word's top left (SRS FR-CB-04, D-28). */
data class Quad(val corners: List<Point>) {
    init {
        require(corners.size == 4) { "a quad needs 4 corners" }
    }
}

data class SignImage(val path: String, val width: Int, val height: Int, val quads: List<Quad>)

data class Credit(val author: String?, val license: String?, val url: String?, val isPrivate: Boolean)

/** romanization, plus the reading in the learner's script when there is one (D-39: katakana for Japanese). No English fallback. */
fun pronunciation(romanization: String, reading: Map<String, String>, language: String): String =
    reading[language]?.let { "$romanization · $it" } ?: romanization

data class WholeSign(val ko: String, val romanization: String, val meaning: LocalizedText, val reading: Map<String, String> = emptyMap()) {
    fun pronunciation(language: String) = pronunciation(romanization, reading, language)
}

enum class Priority { ESSENTIAL, CORE, GENERAL }

enum class EssentialGroup { EMERGENCY, TRANSIT, DAILY }

data class Card(
    val id: String,
    val deckId: String,
    val order: Int,
    val difficulty: Int,
    val priority: Priority,
    val essentialGroup: EssentialGroup?,
    val ko: String,
    val romanization: String,
    val meaning: LocalizedText,
    val tags: List<String>,
    val exampleKo: String,
    val example: LocalizedText,
    val tip: LocalizedText?,
    val sign: WholeSign?,
    val image: SignImage,
    val credit: Credit,
    val audioWord: String,
    val audioExample: String,
    /** folder inside assets that holds this card's image and audio */
    val assetRoot: String,
    /** position inside its essential group (D-30), null for non-essential cards */
    val essentialOrder: Int? = null,
    /** Korean read in another script, by language (D-39) */
    val reading: Map<String, String> = emptyMap(),
) {
    fun pronunciation(language: String) = pronunciation(romanization, reading, language)
}

data class Deck(val id: String, val order: Int, val ko: String, val title: LocalizedText)

data class Content(val decks: List<Deck>, val cards: List<Card>) {
    val cardsById: Map<String, Card> = cards.associateBy { it.id }
    /** only decks that have at least one card are shown (HTML prototype) */
    val visibleDecks: List<Deck> = decks.filter { d -> cards.any { it.deckId == d.id } }.sortedBy { it.order }
    fun cardsIn(deckId: String) = cards.filter { it.deckId == deckId }
}
