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
    /** a short message after save / unsave / undo (string resource), cleared after [NOTICE_MS] (QA Q22) */
    private val _notice = MutableStateFlow<Int?>(null)
    val notice: StateFlow<Int?> = _notice.asStateFlow()
    private var noticeJob: Job? = null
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
    private val questionCache = HashMap<String, com.signswipe.korean.domain.session.Question?>()
    /** level of the question each review answered, saved with the review */
    private val reviewLevel = HashMap<String, Int>()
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

    /** the Expert question for the current card, or null for a swipe card (FR-LV-01) */
    fun question(): com.signswipe.korean.domain.session.Question? {
        val u = _ui.value ?: return null
        val s = u.session
        val id = s.current ?: return null
        val key = "$id#${s.round}#${s.roundDone}"
        return questionCache.getOrPut(key) {
            val c = card(id) ?: return@getOrPut null
            com.signswipe.korean.domain.session.Questions.forCard(
                c, content, u.settings.level, firstTime = id in s.newIds, index = s.roundDone, seed = sessionId.hashCode(),
                // the session id keeps one layout while this card is on screen but shuffles it again next session (QA Q11)
                lang = u.settings.contentLanguage, random = kotlin.random.Random("$sessionId#$key".hashCode()),
            )
        }
    }

    /** answer an Expert question: right counts as "know", wrong as "don't know" and shows the back (FR-SR-11) */
    fun answer(picked: String) {
        if (_ui.value?.session?.awaiting != false) return // ✕ was pressed while the answer feedback was showing
        val q = question() ?: return
        val id = UUID.randomUUID().toString()
        reviewLevel[id] = com.signswipe.korean.domain.session.Questions.reviewLevel(q)
        if (com.signswipe.korean.domain.session.Questions.isCorrect(q, picked)) {
            withSession { SessionEngine.know(it, id) }
        } else {
            withSession { SessionEngine.dontKnow(it, id) }
            _ui.update { it?.copy(showBack = true) }
        }
    }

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
            is Effect.Record -> learning.record(newReview(e.cardId, e.reviewId, e.rating, e.flipped, e.mode, e.isSessionRepeat, null, settings, reviewLevel[e.reviewId] ?: 1), e.weak)
            is Effect.Void -> learning.undo(newReview(e.cardId, UUID.randomUUID().toString(), com.signswipe.korean.domain.model.Rating.AGAIN, false, ReviewMode.SCHEDULED, false, e.voidsReviewId, settings), e.weakBefore)
            is Effect.Bookmark -> learning.setBookmark(e.cardId, e.on, clock.nowMillis())
        }
    }

    private fun newReview(
        cardId: String, id: String, rating: com.signswipe.korean.domain.model.Rating, flipped: Boolean,
        mode: ReviewMode, repeat: Boolean, voids: String?, settings: Settings, level: Int = 1,
    ): Review {
        val at = StudyDay.monotonic(clock.nowMillis(), lastReviewAt)
        lastReviewAt = at
        return Review(id, cardId, rating, flipped, mode, level, repeat, voids, sessionId, at, StudyDay.of(at, clock.zone()), settings.retention)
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
        val id = UUID.randomUUID().toString()
        // ✕ on a question is a wrong answer in that format (FR-SR-11), not a swipe
        question()?.let { reviewLevel[id] = com.signswipe.korean.domain.session.Questions.reviewLevel(it) }
        withSession { SessionEngine.dontKnow(it, id) }
        val u = _ui.value ?: return
        if (u.session.awaiting) {
            _ui.update { it?.copy(showBack = true) }
            card(u.session.current)?.let { if (u.settings.autoAudio && !audio.isSilent()) audio.play(it, AudioKind.WORD) }
        }
    }
    fun next() = withSession { SessionEngine.next(it) }
    fun undo() {
        val before = _ui.value?.session ?: return
        withSession { SessionEngine.undo(it) }
        if (_ui.value?.session !== before) showNotice(com.signswipe.korean.R.string.undone_toast)
    }
    fun bookmark() {
        withSession { SessionEngine.toggleBookmark(it) }
        val s = _ui.value?.session ?: return
        val on = s.current != null && s.current in s.bookmarks
        showNotice(if (on) com.signswipe.korean.R.string.saved_toast else com.signswipe.korean.R.string.removed_toast)
    }

    private fun showNotice(res: Int) {
        noticeJob?.cancel()
        _notice.value = res
        noticeJob = viewModelScope.launch { delay(NOTICE_MS); _notice.value = null }
    }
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
                levelOffer = if (completed && u.session.mode != ReviewMode.WEAK) com.signswipe.korean.domain.session.LevelOffers.after(u.session, u.settings.level, u.settings.declinedLevels) else null,
                sampleCardId = u.session.results.lastOrNull { it.rating == com.signswipe.korean.domain.model.Rating.GOOD && it.cardId !in u.session.newIds }?.cardId
                    ?: u.session.results.lastOrNull { it.rating == com.signswipe.korean.domain.model.Rating.GOOD }?.cardId,
            )
            _exit.value = StudyExit.SUMMARY
        }
    }

    override fun onCleared() {
        audio.stop()
    }

    companion object {
        const val CHIP_MS = 4500L
        const val NOTICE_MS = 1600L
    }
}
