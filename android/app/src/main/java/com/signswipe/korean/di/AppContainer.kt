package com.signswipe.korean.di

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.signswipe.korean.core.Clock
import com.signswipe.korean.core.SystemClock
import com.signswipe.korean.data.content.AssetContentRepository
import com.signswipe.korean.data.db.AppDatabase
import com.signswipe.korean.data.db.RoomLearningRepository
import com.signswipe.korean.data.settings.DataStoreSettingsRepository
import com.signswipe.korean.domain.repository.ContentRepository
import com.signswipe.korean.domain.repository.LearningRepository
import com.signswipe.korean.domain.repository.SettingsRepository
import com.signswipe.korean.domain.scheduler.Fsrs45Scheduler
import com.signswipe.korean.domain.scheduler.ReplayEngine
import com.signswipe.korean.domain.scheduler.Scheduler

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
}
