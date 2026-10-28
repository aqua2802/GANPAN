package com.signswipe.korean.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signswipe.korean.core.Clock
import com.signswipe.korean.core.StudyDay
import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Deck
import com.signswipe.korean.domain.model.ReviewMode
import com.signswipe.korean.domain.repository.LearningRepository
import com.signswipe.korean.domain.repository.SettingsRepository
import com.signswipe.korean.domain.session.DeckProgress
import com.signswipe.korean.domain.session.ProgressCalc
import com.signswipe.korean.domain.session.ModePlanner
import com.signswipe.korean.domain.session.TripPlan
import com.signswipe.korean.domain.model.StudyMode
import com.signswipe.korean.domain.session.Streaks
import com.signswipe.korean.domain.session.TripGoal
import com.signswipe.korean.ui.SessionRequest
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DeckRow(val deck: Deck, val progress: DeckProgress, val selected: Boolean)

data class HomeUi(
    val todayCount: Int,
    val dueCount: Int,
    val newCount: Int,
    val weakIds: List<String>,
    val tripDays: Long?,
    val streak: Int,
    val decks: List<DeckRow>,
    val mode: StudyMode,
    val essentialDone: Int,
    val essentialTotal: Int,
    val trip: TripPlan?,
    /** new cards are left beyond today's goal: offer "10 more" */
    val moreAvailable: Boolean,
)

class HomeViewModel(
    private val content: Content,
    private val learning: LearningRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val planner: ModePlanner = ModePlanner(),
) : ViewModel() {

    val ui: StateFlow<HomeUi?> = combine(
        learning.observeStates(), settings.observe(), learning.observeWeak(), learning.observeStreakDays(),
    ) { states, s, weak, days ->
        val today = StudyDay.today(clock)
        val plan = planner.batch(content, states, s, today)
        val essentials = planner.essentials(content).size
        HomeUi(
            mode = s.studyMode,
            essentialDone = s.essentialPosition.coerceAtMost(essentials),
            essentialTotal = essentials,
            trip = planner.tripPlan(content, states, s, today),
            moreAvailable = !planner.batch(content, states, s, today, extra = true).practice,
            todayCount = if (plan.practice) 0 else plan.cardIds.size,
            dueCount = plan.dueCount,
            newCount = plan.newCount,
            weakIds = weak.filter { it in content.cardsById },
            tripDays = s.tripDate?.let { TripGoal.daysUntil(it, today) },
            streak = Streaks.current(days, today),
            decks = content.visibleDecks.map { d ->
                DeckRow(d, ProgressCalc.deck(content, states, d.id), s.selectedDecks?.contains(d.id) ?: true)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** keeps at least one deck selected (FR-DK-02) */
    fun toggleDeck(id: String) {
        viewModelScope.launch {
            settings.update { s ->
                val all = content.visibleDecks.map { it.id }.toSet()
                val cur = s.selectedDecks ?: all
                val next = if (id in cur) cur - id else cur + id
                if (next.isEmpty()) s else s.copy(selectedDecks = if (next == all) null else next)
            }
        }
    }

    val today: LocalDate get() = StudyDay.today(clock)

    /** the trip date from the home screen; like Settings, it only changes the daily goal outside the trip plan */
    fun setTrip(date: LocalDate) {
        viewModelScope.launch {
            val remaining = content.cards.count { it.id !in learning.observeStates().first() }
            settings.update { s ->
                val goal = TripGoal.suggest(date, today, remaining) ?: return@update s
                s.copy(tripDate = date, dailyNew = if (s.studyMode == StudyMode.TRIP) s.dailyNew else goal)
            }
        }
    }

    fun setMode(mode: StudyMode) {
        viewModelScope.launch { settings.update { it.copy(studyMode = mode) } }
    }

    /** start the one-day essentials again from the first card (FR-MD-03) */
    fun restartEssentials() {
        viewModelScope.launch { settings.update { it.copy(essentialPosition = 0) } }
    }

    fun weakRequest(): SessionRequest? {
        val ids = ui.value?.weakIds.orEmpty()
        return if (ids.isEmpty()) null else SessionRequest(ids.take(10), ReviewMode.WEAK)
    }

    /** Korean, romanization, reading (katakana, D-39) or meaning; case, spaces and hyphens ignored (FR-DK-04) */
    fun search(query: String, lang: String): List<Card> {
        val q = norm(query)
        if (q.isEmpty()) return emptyList()
        return content.cards.filter { c ->
            norm(c.ko).contains(q) || norm(c.romanization).contains(q) || norm(c.reading[lang] ?: "").contains(q) ||
                norm(c.meaning.get(lang) ?: "").contains(q)
        }.take(30)
    }

    private fun norm(s: String) = searchKey(s)
}

/** case, spaces and hyphens ignored; hiragana typed by a Japanese user matches the katakana readings (QA Q32) */
internal fun searchKey(s: String): String = buildString {
    for (ch in s.lowercase()) {
        if (ch == ' ' || ch == '-') continue
        append(if (ch in 'ぁ'..'ゖ') ch + 0x60 else ch)
    }
}
