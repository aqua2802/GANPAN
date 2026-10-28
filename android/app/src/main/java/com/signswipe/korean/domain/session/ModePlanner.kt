package com.signswipe.korean.domain.session

import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.domain.model.CardState
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.EssentialGroup
import com.signswipe.korean.domain.model.Priority
import com.signswipe.korean.domain.model.Settings
import com.signswipe.korean.domain.model.StudyMode
import com.signswipe.korean.domain.model.TripRange
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.random.Random

/** Today's numbers for the trip-date mode (FR-PG-03 as changed by D-29). */
data class TripPlan(val daysLeft: Long, val remaining: Int, val perDay: Int, val doneToday: Int) {
    val leftToday get() = (perDay - doneToday).coerceAtLeast(0)
    /** what is still needed each day from now on; the number every screen shows, so it never exceeds what is left */
    val pace get() = if (daysLeft <= 0) 0 else ceil(remaining.toDouble() / daysLeft).toInt()
    /** more than 25 a day: also point to the one-day essentials (FR-PG-03) */
    val tooMany get() = perDay > TOO_MANY

    companion object { const val TOO_MANY = 25 }
}

/** Builds sessions for the three learning modes (SRS 5.8, FR-MD-01~04). Counts always come from the card data. */
class ModePlanner(private val random: Random = Random.Default) {
    private val base = SessionPlanner(random)

    /** the one-day essentials in their fixed order: emergency, transit, daily (FR-MD-03) */
    fun essentials(content: Content): List<Card> = content.cards
        .filter { it.priority == Priority.ESSENTIAL }
        .sortedWith(compareBy<Card>({ (it.essentialGroup ?: EssentialGroup.DAILY).ordinal }, { it.essentialOrder ?: Int.MAX_VALUE }, { it.order }))

    fun essentialQueue(content: Content, position: Int): List<String> = essentials(content).drop(position.coerceAtLeast(0)).map { it.id }

    fun inRange(card: Card, range: TripRange) = when (range) {
        TripRange.ESSENTIAL -> card.priority == Priority.ESSENTIAL
        TripRange.CORE -> card.priority != Priority.GENERAL
        TripRange.ALL -> true
    }

    /** a new card the trip plan may use: in the range, in a picked deck and at a picked level (QA Q02) */
    private fun tripCard(card: Card, settings: Settings, decks: Set<String>) =
        inRange(card, settings.tripRange) && card.deckId in decks && card.difficulty in settings.difficulties

    fun tripPlan(content: Content, states: Map<String, CardState>, settings: Settings, today: LocalDate): TripPlan? {
        val trip = settings.tripDate ?: return null
        val days = ChronoUnit.DAYS.between(today, trip)
        val decks = base.selectedDecks(content, settings).toSet()
        val range = content.cards.filter { tripCard(it, settings, decks) }
        val remaining = range.count { it.id !in states }
        val doneToday = range.count { states[it.id]?.introducedDay == today }
        if (days <= 0) return TripPlan(days, remaining, 0, doneToday)
        val perDay = ceil((remaining + doneToday).toDouble() / days).toInt()
        return TripPlan(days, remaining, perDay, doneToday)
    }

    /** new cards for the trip mode: essential first, then core, then general; picked decks alternate inside a tier */
    private fun pickByPriority(content: Content, states: Map<String, CardState>, settings: Settings, n: Int): List<String> {
        if (n <= 0) return emptyList()
        val decks = base.selectedDecks(content, settings)
        val out = mutableListOf<String>()
        for (tier in listOf(Priority.ESSENTIAL, Priority.CORE, Priority.GENERAL)) {
            if (tier == Priority.CORE && settings.tripRange == TripRange.ESSENTIAL) break
            if (tier == Priority.GENERAL && settings.tripRange != TripRange.ALL) break
            val byDeck = decks.map { d ->
                ArrayDeque(content.cardsIn(d).filter { it.priority == tier && it.id !in states && it.difficulty in settings.difficulties }.sortedWith(compareBy({ it.difficulty }, { it.order })).map { it.id })
            }
            while (out.size < n && byDeck.any { it.isNotEmpty() }) for (q in byDeck) if (q.isNotEmpty() && out.size < n) out += q.removeFirst()
        }
        return out
    }

    /**
     * A batch of [BATCH] cards for free study and the trip mode: due reviews first (at most half), then new cards.
     * Both modes first fill today's share (daily goal / trip share); [extra] ("10 more") goes past it with no limit.
     */
    fun batch(content: Content, states: Map<String, CardState>, settings: Settings, today: LocalDate, extra: Boolean = false): SessionPlan {
        if (settings.studyMode == StudyMode.ESSENTIAL) {
            val q = essentialQueue(content, settings.essentialPosition)
            return SessionPlan(q, practice = false, nothingDue = false, dueCount = 0, newCount = q.count { it !in states })
        }
        val due = base.dueCards(content, states, today).take(BATCH / 2)
        val room = BATCH - due.size
        val fresh = when (settings.studyMode) {
            StudyMode.TRIP -> {
                val plan = tripPlan(content, states, settings, today)
                // no trip date yet: keep to the daily goal like free study (QA Q31)
                val allowed = when {
                    extra -> room
                    plan == null -> minOf(room, base.newLeftToday(settings, states, today))
                    else -> minOf(room, plan.leftToday)
                }
                pickByPriority(content, states, settings, allowed)
            }
            // free study: today's goal first (HTML daily goal), then "10 more" as often as wanted (FR-MD-02)
            else -> base.pickNew(content, states, settings, if (extra) room else minOf(room, base.newLeftToday(settings, states, today)))
        }
        if (due.isNotEmpty() || fresh.isNotEmpty()) return SessionPlan(due + fresh, false, false, due.size, fresh.size)
        val decks = base.selectedDecks(content, settings).toSet()
        val practice = content.cards.filter { it.deckId in decks }.map { it.id }.shuffled(random).take(BATCH)
        return SessionPlan(practice, practice = true, nothingDue = true, dueCount = 0, newCount = 0)
    }

    companion object { const val BATCH = 10 }
}
