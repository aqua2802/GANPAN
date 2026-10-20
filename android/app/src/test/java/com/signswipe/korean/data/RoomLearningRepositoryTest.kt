package com.signswipe.korean.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.signswipe.korean.DAY0
import com.signswipe.korean.data.db.AppDatabase
import com.signswipe.korean.data.db.RoomLearningRepository
import com.signswipe.korean.domain.model.Rating
import com.signswipe.korean.domain.repository.StreakSource
import com.signswipe.korean.domain.repository.WeakChange
import com.signswipe.korean.domain.scheduler.Fsrs45Scheduler
import com.signswipe.korean.domain.scheduler.ReplayEngine
import com.signswipe.korean.review
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomLearningRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: RoomLearningRepository
    private val replay = ReplayEngine(Fsrs45Scheduler())

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = RoomLearningRepository(db, replay)
    }

    @After fun tearDown() = db.close()

    @Test fun recordStoresReviewStateAndWeakFlagTogether() = runBlocking {
        repo.record(review("a", Rating.AGAIN, DAY0), WeakChange.ADD)
        assertEquals(Rating.AGAIN, repo.observeStates().first()["a"]!!.lastRating)
        assertEquals(setOf("a"), repo.observeWeak().first())
        assertEquals(1, repo.allReviews().size)
    }

    @Test fun cachedStatesEqualAFullReplay() = runBlocking {
        val log = listOf(
            review("a", Rating.GOOD, DAY0), review("b", Rating.AGAIN, DAY0), review("a", Rating.AGAIN, DAY0),
            review("b", Rating.GOOD, DAY0.plusDays(1)), review("a", Rating.HARD, DAY0.plusDays(8)),
        )
        log.forEach { repo.record(it, WeakChange.NONE) }
        assertEquals(replay.replay(repo.allReviews()), repo.observeStates().first())
    }

    @Test fun undoRestoresStateAndWeakFlagAndKeepsTheLog() = runBlocking {
        repo.record(review("a", Rating.AGAIN, DAY0, id = "u1"), WeakChange.ADD)
        repo.undo(review("a", Rating.AGAIN, DAY0, voids = "u1"), weakBefore = false)
        assertNull(repo.observeStates().first()["a"])
        assertTrue(repo.observeWeak().first().isEmpty())
        assertEquals(2, repo.allReviews().size) // append-only
    }

    @Test fun duplicateReviewIdRollsBackTheWholeTransaction() = runBlocking {
        repo.record(review("a", Rating.GOOD, DAY0, id = "dup"), WeakChange.NONE)
        val failed = runCatching { repo.record(review("b", Rating.AGAIN, DAY0, id = "dup"), WeakChange.ADD) }
        assertTrue(failed.isFailure)
        assertNull(repo.observeStates().first()["b"])
        assertTrue(repo.observeWeak().first().isEmpty())
    }

    /** "Delete all my data" runs from a ViewModel on the main thread; Room forbids blocking calls there */
    @Test fun deleteAllWorksWhenCalledFromTheMainThread() = runBlocking {
        val strict = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        val r = RoomLearningRepository(strict, replay)
        r.record(review("a", Rating.GOOD, DAY0), WeakChange.NONE)
        r.deleteAll()
        assertTrue(r.allReviews().isEmpty())
        strict.close()
    }

    @Test fun bookmarksStreakAndDeleteAll() = runBlocking {
        repo.setBookmark("a", true, 1)
        repo.markStreakDay(DAY0, StreakSource.SESSION)
        repo.markStreakDay(DAY0, StreakSource.PRACTICE) // same day twice counts once
        assertEquals(setOf("a"), repo.observeBookmarks().first())
        assertEquals(listOf(DAY0), repo.observeStreakDays().first())
        repo.deleteAll()
        assertTrue(repo.observeBookmarks().first().isEmpty())
        assertTrue(repo.allReviews().isEmpty())
    }
}
