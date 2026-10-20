package com.signswipe.korean.di

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.signswipe.korean.core.Clock
import com.signswipe.korean.core.StudyDay
import com.signswipe.korean.core.SystemClock
import com.signswipe.korean.data.content.AssetContentRepository
import com.signswipe.korean.data.db.AppDatabase
import com.signswipe.korean.data.db.RoomLearningRepository
import com.signswipe.korean.data.media.AudioPlayer
import com.signswipe.korean.data.media.ImageLoader
import com.signswipe.korean.data.settings.DataStoreSettingsRepository
import com.signswipe.korean.data.system.Reminders
import com.signswipe.korean.domain.repository.ContentRepository
import com.signswipe.korean.domain.repository.LearningRepository
import com.signswipe.korean.domain.repository.SettingsRepository
import com.signswipe.korean.domain.scheduler.Fsrs45Scheduler
import com.signswipe.korean.domain.scheduler.ReplayEngine
import com.signswipe.korean.domain.scheduler.Scheduler
import com.signswipe.korean.domain.session.ModePlanner
import com.signswipe.korean.ui.SessionHub
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore(name = "settings")

/** Builds the app's object graph by hand (constructor injection, DESIGN 1). Tests build their own fakes instead. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val clock: Clock = SystemClock
    val scheduler: Scheduler = Fsrs45Scheduler()
    val contentRepository: ContentRepository by lazy { AssetContentRepository(appContext.assets) }
    private val database by lazy { AppDatabase.create(appContext) }
    val learningRepository: LearningRepository by lazy { RoomLearningRepository(database, ReplayEngine(scheduler)) }
    val settingsRepository: SettingsRepository by lazy { DataStoreSettingsRepository(appContext.settingsStore) }
    val imageLoader by lazy { ImageLoader(appContext) }
    val audioPlayer by lazy { AudioPlayer(appContext) }
    val sessionHub = SessionHub()
    val reminders by lazy { Reminders(appContext) }

    /** meaning language; falls back to English inside the content model (D-37) */
    val languageFlow: Flow<String> get() = settingsRepository.observe().map { it.contentLanguage }.distinctUntilChanged()

    /** whether "one more session" makes sense after a summary */
    suspend fun hasMoreToStudy(): Boolean {
        val s = settingsRepository.observe().first()
        val plan = ModePlanner().batch(contentRepository.load(), learningRepository.observeStates().first(), s, StudyDay.today(clock), extra = true)
        return !plan.practice && plan.cardIds.isNotEmpty()
    }
}
