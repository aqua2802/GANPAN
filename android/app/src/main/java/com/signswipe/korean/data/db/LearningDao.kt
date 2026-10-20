package com.signswipe.korean.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LearningDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReview(review: ReviewEntity)

    @Query("SELECT * FROM reviews WHERE cardId = :cardId")
    suspend fun reviewsFor(cardId: String): List<ReviewEntity>

    @Query("SELECT * FROM reviews")
    suspend fun allReviews(): List<ReviewEntity>

    @Query("SELECT MAX(reviewedAt) FROM reviews")
    suspend fun lastReviewAt(): Long?

    @Upsert
    suspend fun upsertState(state: CardStateEntity)

    @Query("DELETE FROM card_states WHERE cardId = :cardId")
    suspend fun deleteState(cardId: String)

    @Query("SELECT * FROM card_states")
    fun observeStates(): Flow<List<CardStateEntity>>

    @Upsert
    suspend fun upsertWeak(row: WeakCardEntity)

    @Query("DELETE FROM weak_cards WHERE cardId = :cardId")
    suspend fun deleteWeak(cardId: String)

    @Query("SELECT cardId FROM weak_cards ORDER BY addedAt")
    fun observeWeak(): Flow<List<String>>

    @Upsert
    suspend fun upsertBookmark(row: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE cardId = :cardId")
    suspend fun deleteBookmark(cardId: String)

    @Query("SELECT cardId FROM bookmarks ORDER BY createdAt")
    fun observeBookmarks(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStreakDay(row: StreakDayEntity)

    @Query("SELECT studyDay FROM streak_days ORDER BY studyDay")
    fun observeStreakDays(): Flow<List<Long>>
}
