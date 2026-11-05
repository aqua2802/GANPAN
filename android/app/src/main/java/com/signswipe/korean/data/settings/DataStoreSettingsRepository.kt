package com.signswipe.korean.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.signswipe.korean.domain.model.Settings
import com.signswipe.korean.domain.model.StudyMode
import com.signswipe.korean.domain.model.TripRange
import com.signswipe.korean.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {
    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        val language = stringPreferencesKey("contentLanguage")
        val dailyNew = intPreferencesKey("dailyNew")
        val trip = longPreferencesKey("tripDate")
        val retention = doublePreferencesKey("retention")
        val autoAudio = booleanPreferencesKey("autoAudio")
        val haptics = booleanPreferencesKey("haptics")
        val reminder = booleanPreferencesKey("reminder")
        val decks = stringSetPreferencesKey("selectedDecks")
        /** the removed level filter (D-44): a value saved by an older version is dropped on the next write */
        val oldDifficulties = stringSetPreferencesKey("difficulties")
        val mode = stringPreferencesKey("studyMode")
        val range = stringPreferencesKey("tripRange")
        val essentialPos = intPreferencesKey("essentialPosition")
        val level = intPreferencesKey("level")
        val declined = stringSetPreferencesKey("declinedLevels")
        val darkTheme = booleanPreferencesKey("darkTheme")
    }

    override fun observe(): Flow<Settings> = store.data.map { it.toSettings() }

    override suspend fun update(transform: (Settings) -> Settings) {
        store.edit { prefs ->
            val s = transform(prefs.toSettings())
            prefs[K.onboarded] = s.onboarded
            prefs[K.language] = s.contentLanguage
            prefs[K.dailyNew] = s.dailyNew.coerceIn(Settings.MIN_DAILY_NEW, Settings.MAX_DAILY_NEW)
            val trip = s.tripDate
            if (trip != null) prefs[K.trip] = trip.toEpochDay() else prefs.remove(K.trip)
            prefs[K.retention] = s.retention.coerceIn(Settings.RETENTION_RANGE)
            prefs[K.autoAudio] = s.autoAudio
            prefs[K.haptics] = s.haptics
            prefs[K.reminder] = s.reminder
            val decks = s.selectedDecks
            if (decks != null) prefs[K.decks] = decks else prefs.remove(K.decks)
            prefs.remove(K.oldDifficulties)
            prefs[K.mode] = s.studyMode.name
            prefs[K.range] = s.tripRange.name
            prefs[K.essentialPos] = s.essentialPosition.coerceAtLeast(0)
            prefs[K.level] = Settings.levelFromSaved(s.level)
            prefs[K.declined] = s.declinedLevels.map { it.toString() }.toSet()
            prefs[K.darkTheme] = s.darkTheme
        }
    }

    override suspend fun clear() {
        store.edit { it.clear() }
    }

    private fun Preferences.toSettings(): Settings {
        val d = Settings()
        return Settings(
            onboarded = this[K.onboarded] ?: d.onboarded,
            contentLanguage = this[K.language] ?: d.contentLanguage,
            dailyNew = this[K.dailyNew] ?: d.dailyNew,
            tripDate = this[K.trip]?.let(LocalDate::ofEpochDay),
            retention = this[K.retention] ?: d.retention,
            autoAudio = this[K.autoAudio] ?: d.autoAudio,
            haptics = this[K.haptics] ?: d.haptics,
            reminder = this[K.reminder] ?: d.reminder,
            selectedDecks = this[K.decks],
            studyMode = this[K.mode]?.let { runCatching { StudyMode.valueOf(it) }.getOrNull() } ?: d.studyMode,
            tripRange = this[K.range]?.let { runCatching { TripRange.valueOf(it) }.getOrNull() } ?: d.tripRange,
            essentialPosition = this[K.essentialPos] ?: d.essentialPosition,
            level = this[K.level]?.let(Settings::levelFromSaved) ?: d.level,
            declinedLevels = this[K.declined]?.mapNotNull { it.toIntOrNull() }?.toSet() ?: d.declinedLevels,
            darkTheme = this[K.darkTheme] ?: d.darkTheme,
        )
    }
}
