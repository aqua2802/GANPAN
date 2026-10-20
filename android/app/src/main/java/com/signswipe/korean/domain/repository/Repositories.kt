package com.signswipe.korean.domain.repository

import com.signswipe.korean.domain.model.CardState
import com.signswipe.korean.domain.model.Review
import com.signswipe.korean.domain.model.Settings
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** What a judgment does to the weak-card list (FR-BM-03). */
enum class WeakChange { ADD, REMOVE, NONE }

enum class StreakSource { SESSION, PRACTICE }

/** Learning records kept on the device (FR-OF-03). Every write is one transaction. */
interface LearningRepository {
    fun observeStates(): Flow<Map<String, CardState>>
    fun observeWeak(): Flow<Set<String>>
    fun observeBookmarks(): Flow<Set<String>>
    fun observeStreakDays(): Flow<List<LocalDate>>

    /** appends the review, rebuilds that card's state from its reviews and applies the weak-list change */
    suspend fun record(review: Review, weak: WeakChange)

    /** appends a void row for [voidRow].voidsReviewId, rebuilds the state and puts the weak flag back to [weakBefore] */
    suspend fun undo(voidRow: Review, weakBefore: Boolean)

    suspend fun setBookmark(cardId: String, on: Boolean, at: Long)
    suspend fun markStreakDay(day: LocalDate, source: StreakSource)
    suspend fun lastReviewAt(): Long?
    suspend fun allReviews(): List<Review>
    suspend fun deleteAll()
}

interface SettingsRepository {
    fun observe(): Flow<Settings>
    suspend fun update(transform: (Settings) -> Settings)
    suspend fun clear()
}
