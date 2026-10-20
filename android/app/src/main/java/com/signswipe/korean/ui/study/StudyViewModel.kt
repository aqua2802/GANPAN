package com.signswipe.korean.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signswipe.korean.core.Clock
import com.signswipe.korean.core.StudyDay
import com.signswipe.korean.data.media.AudioKind
import com.signswipe.korean.data.media.AudioPlayer
import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Review
import com.signswipe.korean.domain.model.ReviewMode
import com.signswipe.korean.domain.model.Settings
import com.signswipe.korean.domain.repository.LearningRepository
import com.signswipe.korean.domain.repository.SettingsRepository
import com.signswipe.korean.domain.repository.StreakSource
import com.signswipe.korean.domain.session.Effect
import com.signswipe.korean.domain.session.Phase
import com.signswipe.korean.domain.session.ProgressCalc
import com.signswipe.korean.domain.session.SessionEngine
import com.signswipe.korean.domain.session.ModePlanner
import com.signswipe.korean.domain.model.StudyMode
import com.signswipe.korean.domain.session.SessionState
import com.signswipe.korean.domain.session.Streaks
import com.signswipe.korean.domain.session.Summaries
import com.signswipe.korean.domain.session.Transition
import com.signswipe.korean.ui.SessionHub
import com.signswipe.korean.ui.SessionOutcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

data class StudyUi(
    val session: SessionState,
    val showBack: Boolean = false,
    val settings: Settings,
    val practice: Boolean,
) {
    val progress: Float get() = if (session.roundTotal == 0) 1f else session.roundDone.toFloat() / session.roundTotal
}

enum class StudyExit { NONE, SUMMARY, HOME }

class StudyViewModel(
    private val content: Content,
    private val learning: LearningRepository,
    private val settingsRepo: SettingsRepository,
    private val clock: Clock,
    private val audio: AudioPlayer,
    private val hub: SessionHub,
    private val planner: ModePlanner = ModePlanner(),
) : ViewModel() {
    private val _ui = MutableStateFlow<StudyUi?>(null)
    val ui: StateFlow<StudyUi?> = _ui.asStateFlow()
    private val _exit = MutableStateFlow(StudyExit.NONE)
    val exit: StateFlow<StudyExit> = _exit.asStateFlow()

    private val writeLock = Mutex()
    private var lastReviewAt: Long? = null
    private val startedAt = clock.nowMillis()
    private var nothingDue = false
    private var chipJob: Job? = null
    private var finished = false
    /** essential mode: position of the first card of this session, so progress can be saved as cards are done */
    private var essentialStart: Int? = null
    private val sessionId = UUID.randomUUID().toString()

    init {
        viewModelScope.launch {
            val settings = settingsRepo.observe().first()
            val states = learning.observeStates().first()
            val weak = learning.observeWeak().first()
            val bookmarks = learning.observeBookmarks().first()
            lastReviewAt = learning.lastReviewAt()
            val req = hub.request
            val today = StudyDay.today(clock)
            val (ids, mode) = if (req.cardIds != null) {
                nothingDue = req.nothingDue
                req.cardIds to req.mode
            } else {
                val plan = planner.batch(content, states, settings, today, extra = req.extra)
                nothingDue = plan.nothingDue
                val mode = when {
                    plan.practice -> ReviewMode.PRACTICE
                    settings.studyMode == StudyMode.ESSENTIAL -> ReviewMode.ESSENTIAL
                    else -> ReviewMode.SCHEDULED
                }
                if (mode == ReviewMode.ESSENTIAL) essentialStart = settings.essentialPosition
                plan.cardIds to mode
            }
            val known = ids.filter { it in content.cardsById }
            val session = SessionEngine.start(mode, known, weak, bookmarks, newIds = known.filter { it !in states }.toSet())
            _ui.value = StudyUi(session, settings = settings, practice = mode == ReviewMode.PRACTICE || mode == ReviewMode.WEAK)
            onCardShown()
            if (session.phase == Phase.DONE) _exit.value = StudyExit.HOME
        }
    }

    fun card(id: String?): Card? = id?.let { content.cardsById[it] }

    private fun apply(t: Transition) {
        val before = _ui.value ?: return
        val cardChanged = before.session.current != t.state.current || before.session.round != t.state.round
        _ui.update { it?.copy(session = t.state, showBack = if (cardChanged) false else t.state.flipped && (it.showBack || t.state.awaiting)) }
        if (t.effects.isNotEmpty()) viewModelScope.launch { writeLock.withLock { t.effects.forEach { run(it) } } }
        if (t.state.knownChip != null) {
            chipJob?.cancel()
            chipJob = viewModelScope.launch { delay(CHIP_MS); _ui.update { u -> u?.copy(session = SessionEngine.dismissChip(u.session)) } }
        }
        if (cardChanged) onCardShown()
        saveEssentialPosition(t.state)
        if (t.state.phase == Phase.DONE) finish(completed = true)
    }

    /** FR-MD-03: remember how far the one-day essentials got, so the next visit resumes there */
    private fun saveEssentialPosition(s: SessionState) {
        val start = essentialStart ?: return
        if (s.round != 1) return
        val pos = start + s.roundDone
        viewModelScope.launch { writeLock.withLock { settingsRepo.update { it.copy(essentialPosition = pos) } } }
    }

    private suspend fun run(e: Effect) {
        val settings = _ui.value?.settings ?: Settings()
        when (e) {
            is Effect.Record -> learning.record(newReview(e.cardId, e.reviewId, e.rating, e.flipped, e.mode, e.isSessionRepeat, null, settings), e.weak)
            is Effect.Void -> learning.undo(newReview(e.cardId, UUID.randomUUID().toString(), com.signswipe.korean.domain.model.Rating.AGAIN, false, ReviewMode.SCHEDULED, false, e.voidsReviewId, settings), e.weakBefore)
            is Effect.Bookmark -> learning.setBookmark(e.cardId, e.on, clock.nowMillis())
        }
    }

    private fun newReview(
        cardId: String, id: String, rating: com.signswipe.korean.domain.model.Rating, flipped: Boolean,
        mode: ReviewMode, repeat: Boolean, voids: String?, settings: Settings,
    ): Review {
        val at = StudyDay.monotonic(clock.nowMillis(), lastReviewAt)
        lastReviewAt = at
        return Review(id, cardId, rating, flipped, mode, 1, repeat, voids, sessionId, at, StudyDay.of(at, clock.zone()), settings.retention)
    }

    private fun onCardShown() {
        val u = _ui.value ?: return
        val c = card(u.session.current) ?: return
        if (u.settings.autoAudio && !audio.isSilent()) audio.play(c, AudioKind.WORD)
    }

    fun peek() = withSession { SessionEngine.peek(it) }.also { _ui.update { u -> u?.copy(showBack = u.session.flipped) } }
    fun toggleBack() {
        val u = _ui.value ?: return
        if (u.session.awaiting) return
        if (!u.session.flipped) peek() else _ui.update { it?.copy(showBack = !it.showBack) }
    }
    fun know() = withSession { SessionEngine.know(it, UUID.randomUUID().toString()) }
    fun dontKnow() {
        withSession { SessionEngine.dontKnow(it, UUID.randomUUID().toString()) }
        val u = _ui.value ?: return
        if (u.session.awaiting) {
            _ui.update { it?.copy(showBack = true) }
            card(u.session.current)?.let { if (u.settings.autoAudio && !audio.isSilent()) audio.play(it, AudioKind.WORD) }
        }
    }
    fun next() = withSession { SessionEngine.next(it) }
    fun undo() = withSession { SessionEngine.undo(it) }
    fun bookmark() = withSession { SessionEngine.toggleBookmark(it) }
    fun startRedo() = withSession { SessionEngine.startRedo(it) }
    fun skipRedo() = withSession { SessionEngine.skipRedo(it) }
    fun dismissChip() = _ui.update { it?.copy(session = SessionEngine.dismissChip(it.session)) }
    fun play(cardId: String, kind: AudioKind) { card(cardId)?.let { audio.play(it, kind) } }

    fun close() {
        val u = _ui.value
        if (u == null || u.session.results.isEmpty()) _exit.value = StudyExit.HOME else finish(completed = false)
    }

    private inline fun withSession(f: (SessionState) -> Transition) {
        val s = _ui.value?.session ?: return
        apply(f(s))
    }

    private fun finish(completed: Boolean) {
        if (finished) return
        finished = true
        val u = _ui.value ?: return
        viewModelScope.launch {
            writeLock.withLock { } // wait for pending writes
            val today = StudyDay.today(clock)
            val counts = Streaks.counts(completed, u.practice, nothingDue)
            if (counts) learning.markStreakDay(today, if (u.practice) StreakSource.PRACTICE else StreakSource.SESSION)
            val days = learning.observeStreakDays().first()
            val states = learning.observeStates().first()
            hub.outcome = SessionOutcome(
                summary = Summaries.of(u.session),
                completed = completed,
                practice = u.practice,
                durationMs = clock.nowMillis() - startedAt,
                streak = Streaks.current(days, today),
                streakCountedToday = today in days,
                dueTomorrow = ProgressCalc.dueTomorrow(states, today),
            )
            _exit.value = StudyExit.SUMMARY
        }
    }

    override fun onCleared() {
        audio.stop()
    }

    companion object {
        const val CHIP_MS = 4500L
    }
}
