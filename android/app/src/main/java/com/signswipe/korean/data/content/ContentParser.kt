package com.signswipe.korean.data.content

import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Credit
import com.signswipe.korean.domain.model.Deck
import com.signswipe.korean.domain.model.EssentialGroup
import com.signswipe.korean.domain.model.LocalizedText
import com.signswipe.korean.domain.model.Point
import com.signswipe.korean.domain.model.Priority
import com.signswipe.korean.domain.model.Quad
import com.signswipe.korean.domain.model.SignImage
import com.signswipe.korean.domain.model.WholeSign
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** JSON shape written by tools/export_content.mjs. */
@Serializable
internal data class ContentFile(val contentVersion: Int, val decks: List<DeckDto> = emptyList(), val cards: List<CardDto>)

@Serializable
internal data class DeckDto(val id: String, val order: Int, val ko: String, val title: Map<String, String?>)

@Serializable
internal data class SignDto(val ko: String, val romanization: String, val meaning: Map<String, String?>, val reading: Map<String, String> = emptyMap())

@Serializable
internal data class ImageDto(val path: String, val w: Int, val h: Int, val quads: List<List<List<Double>>>)

@Serializable
internal data class CreditDto(val author: String? = null, val license: String? = null, val url: String? = null, val private: Boolean = false)

@Serializable
internal data class AudioDto(val word: String, val example: String)

@Serializable
internal data class CardDto(
    val id: String,
    val deck: String,
    val order: Int,
    val difficulty: Int,
    val priority: String = "general",
    val essentialGroup: String? = null,
    val essentialOrder: Int? = null,
    val ko: String,
    val romanization: String,
    val reading: Map<String, String> = emptyMap(),
    val meaning: Map<String, String?>,
    val tags: List<String> = emptyList(),
    val exampleKo: String,
    val example: Map<String, String?>,
    val tip: Map<String, String?>? = null,
    val sign: SignDto? = null,
    val image: ImageDto,
    val credit: CreditDto,
    val audio: AudioDto,
)

/** Turns content JSON files into domain objects and checks them. */
object ContentParser {
    private val json = Json { ignoreUnknownKeys = true }

    /** @param files pairs of (asset folder, JSON text); decks come from whichever files define them */
    fun parse(files: List<Pair<String, String>>): Content {
        val decks = mutableListOf<Deck>()
        val cards = mutableListOf<Card>()
        for ((root, text) in files) {
            val file = json.decodeFromString(ContentFile.serializer(), text)
            decks += file.decks.map { Deck(it.id, it.order, it.ko, it.title.toText()) }
            cards += file.cards.map { it.toCard(root) }
        }
        val dup = cards.groupBy { it.id }.filterValues { it.size > 1 }.keys
        require(dup.isEmpty()) { "duplicate card ids: $dup" }
        val deckIds = decks.map { it.id }.toSet()
        cards.forEach { require(it.deckId in deckIds) { "card ${it.id} has unknown deck ${it.deckId}" } }
        return Content(decks.distinctBy { it.id }, cards)
    }

    private fun Map<String, String?>.toText() = LocalizedText(filterValues { !it.isNullOrBlank() }.mapValues { it.value!! })

    private fun CardDto.toCard(root: String): Card {
        require(meaning["en"] != null) { "card $id has no English meaning" }
        require(image.quads.isNotEmpty()) { "card $id has no highlight" }
        return Card(
            id = id,
            deckId = deck,
            order = order,
            difficulty = difficulty,
            priority = when (priority) {
                "essential" -> Priority.ESSENTIAL
                "core" -> Priority.CORE
                else -> Priority.GENERAL
            },
            essentialGroup = when (essentialGroup) {
                "emergency" -> EssentialGroup.EMERGENCY
                "transit" -> EssentialGroup.TRANSIT
                "daily" -> EssentialGroup.DAILY
                else -> null
            },
            ko = ko,
            romanization = romanization,
            meaning = meaning.toText(),
            tags = tags,
            exampleKo = exampleKo,
            example = example.toText(),
            tip = tip?.toText(),
            sign = sign?.let { WholeSign(it.ko, it.romanization, it.meaning.toText(), it.reading) },
            image = SignImage(
                path = image.path,
                width = image.w,
                height = image.h,
                quads = image.quads.map { q -> Quad(q.map { Point(it[0], it[1]) }) },
            ),
            credit = Credit(credit.author, credit.license, credit.url, credit.private),
            audioWord = audio.word,
            audioExample = audio.example,
            assetRoot = root,
            essentialOrder = essentialOrder,
            reading = reading,
        )
    }
}
