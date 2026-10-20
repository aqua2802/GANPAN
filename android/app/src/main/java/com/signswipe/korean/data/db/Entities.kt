package com.signswipe.korean.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "reviews", indices = [Index("cardId")])
data class ReviewEntity(
    @PrimaryKey val id: String,
    val cardId: String,
    val rating: Int,
    val flippedBefore: Boolean,
    val mode: String,
    val level: Int,
    val isSessionRepeat: Boolean,
    val voidsReviewId: String?,
    val sessionId: String,
    val reviewedAt: Long,
    val studyDay: Long,
    val retention: Double,
)

@Entity(tableName = "card_states")
data class CardStateEntity(
    @PrimaryKey val cardId: String,
    val stability: Double,
    val difficulty: Double,
    val dueDay: Long,
    val lastReviewDay: Long,
    val introducedDay: Long,
    val reps: Int,
    val lapses: Int,
    val lastRating: Int,
    val schedulerVersion: String,
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(@PrimaryKey val cardId: String, val createdAt: Long)

@Entity(tableName = "weak_cards")
data class WeakCardEntity(@PrimaryKey val cardId: String, val addedAt: Long)

@Entity(tableName = "streak_days")
data class StreakDayEntity(@PrimaryKey val studyDay: Long, val completedBy: String)
