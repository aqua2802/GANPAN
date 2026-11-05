package com.signswipe.korean.domain.model

import java.time.LocalDate

enum class StudyMode { FREE, ESSENTIAL, TRIP }

enum class TripRange { ESSENTIAL, CORE, ALL }

/** User settings (SRS FR-PG-05, HTML settings screen). */
data class Settings(
    val onboarded: Boolean = false,
    val contentLanguage: String = "en",
    val dailyNew: Int = DEFAULT_DAILY_NEW,
    val tripDate: LocalDate? = null,
    val retention: Double = 0.90,
    val autoAudio: Boolean = false,
    val haptics: Boolean = true,
    val reminder: Boolean = false,
    /** null = every deck (first launch, FR-DK-02) */
    val selectedDecks: Set<String>? = null,
    /** learning mode (D-29) */
    val studyMode: StudyMode = StudyMode.FREE,
    /** range for the trip-date mode (FR-MD-04) */
    val tripRange: TripRange = TripRange.ALL,
    /** how many essential cards are done in the one-day mode; resumes from here (FR-MD-03) */
    val essentialPosition: Int = 0,
    /** difficulty: Beginner swipes only, Expert mixes the formats (FR-LV-01, D-45) */
    val level: Int = LEVEL_BEGINNER,
    /** offers never shown again: Expert after "later", Beginner once it has been asked (D-45) */
    val declinedLevels: Set<Int> = emptySet(),
    /** dark is the default, light is a choice in settings (D-43) */
    val darkTheme: Boolean = true,
) {
    companion object {
        const val LEVEL_BEGINNER = 1
        const val LEVEL_EXPERT = 2

        /** older versions saved 1~3: 1 stays Beginner, 2 and 3 become Expert (D-45) */
        fun levelFromSaved(saved: Int) = saved.coerceIn(LEVEL_BEGINNER, LEVEL_EXPERT)

        const val DEFAULT_DAILY_NEW = 10
        const val MIN_DAILY_NEW = 5
        const val MAX_DAILY_NEW = 30
        val RETENTION_RANGE = 0.80..0.95
    }
}
