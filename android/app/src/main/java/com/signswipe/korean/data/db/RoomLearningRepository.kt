package com.signswipe.korean.data.db

import androidx.room.withTransaction
import com.signswipe.korean.domain.model.CardState
import com.signswipe.korean.domain.model.Rating
import com.signswipe.korean.domain.model.Review
import com.signswipe.korean.domain.model.ReviewMode
import com.signswipe.korean.domain.repository.LearningRepository
import com.signswipe.korean.domain.repository.StreakSource
import com.signswipe.korean.domain.repository.WeakChange
import com.signswipe.korean.domain.scheduler.ReplayEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Room implementation. After every write the card's state is rebuilt from that card's reviews,
 * so the cached state always equals a full replay (DESIGN 7.3).
 */
class RoomLearningRepository(
    private val db: AppDatabase,
    private val replay: ReplayEngine,
) : LearningRepository {
    private val dao = db.learningDao()

    override fun observeStates(): Flow<Map<String, CardState>> =
        dao.observeStates().map { list -> list.associate { it.cardId to it.toDomain() } }

    override fun observeWeak(): Flow<Set<String>> = dao.observeWeak().map { it.toSet() }
    override fun observeBookmarks(): Flow<Set<String>> = dao.observeBookmarks().map { it.toSet() }
    override fun observeStreakDays(): Flow<List<LocalDate>> = dao.observeStreakDays().map { l -> l.map(LocalDate::ofEpochDay) }

    override suspend fun record(review: Review, weak: WeakChange) {
        db.withTransaction {
            dao.insertReview(review.toEntity())
            rebuild(review.cardId)
            when (weak) {
                WeakChange.ADD -> dao.upsertWeak(WeakCardEntity(review.cardId, review.reviewedAt))
                WeakChange.REMOVE -> dao.deleteWeak(review.cardId)
                WeakChange.NONE -> Unit
            }
        }
    }

    override suspend fun undo(voidRow: Review, weakBefore: Boolean) {
        requireNotNull(voidRow.voidsReviewId) { "undo needs the id of the review to void" }
        db.withTransaction {
            dao.insertReview(voidRow.toEntity())
            rebuild(voidRow.cardId)
            if (weakBefore) dao.upsertWeak(WeakCardEntity(voidRow.cardId, voidRow.reviewedAt)) else dao.deleteWeak(voidRow.cardId)
        }
    }

    private suspend fun rebuild(cardId: String) {
        val state = replay.replayCard(cardId, dao.reviewsFor(cardId).map { it.toDomain() })
        if (state == null) dao.deleteState(cardId) else dao.upsertState(state.toEntity())
    }

    override suspend fun setBookmark(cardId: String, on: Boolean, at: Long) {
        if (on) dao.upsertBookmark(BookmarkEntity(cardId, at)) else dao.deleteBookmark(cardId)
    }

    override suspend fun markStreakDay(day: LocalDate, source: StreakSource) {
        dao.insertStreakDay(StreakDayEntity(day.toEpochDay(), source.name))
    }

    override suspend fun lastReviewAt(): Long? = dao.lastReviewAt()
    override suspend fun allReviews(): List<Review> = dao.allReviews().map { it.toDomain() }
    // clearAllTables blocks and Room refuses it on the main thread, where ViewModels call this (FR-AC-03)
    override suspend fun deleteAll() = withContext(Dispatchers.IO) { db.clearAllTables() }
}

internal fun Review.toEntity() = ReviewEntity(
    id, cardId, rating.value, flippedBefore, mode.name, level, isSessionRepeat, voidsReviewId,
    sessionId, reviewedAt, studyDay.toEpochDay(), retention,
)

internal fun ReviewEntity.toDomain() = Review(
    id, cardId, Rating.of(rating), flippedBefore, ReviewMode.valueOf(mode), level, isSessionRepeat, voidsReviewId,
    sessionId, reviewedAt, LocalDate.ofEpochDay(studyDay), retention,
)

internal fun CardState.toEntity() = CardStateEntity(
    cardId, stability, difficulty, dueDay.toEpochDay(), lastReviewDay.toEpochDay(), introducedDay.toEpochDay(),
    reps, lapses, lastRating.value, schedulerVersion,
)

internal fun CardStateEntity.toDomain() = CardState(
    cardId, stability, difficulty, LocalDate.ofEpochDay(dueDay), LocalDate.ofEpochDay(lastReviewDay),
    LocalDate.ofEpochDay(introducedDay), reps, lapses, Rating.of(lastRating), schedulerVersion,
)
