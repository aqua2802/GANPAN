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
    val difficulties: Set<Int> = setOf(1, 2, 3),
    /** learning mode (D-29) */
    val studyMode: StudyMode = StudyMode.FREE,
    /** range for the trip-date mode (FR-MD-04) */
    val tripRange: TripRange = TripRange.ALL,
    /** how many essential cards are done in the one-day mode; resumes from here (FR-MD-03) */
    val essentialPosition: Int = 0,
    /** question level 1~3 (FR-LV-01) */
    val level: Int = 1,
    /** a level offer the user answered "later" to is never shown again (D-34) */
    val declinedLevels: Set<Int> = emptySet(),
) {
    companion object {
        const val DEFAULT_DAILY_NEW = 10
        const val MIN_DAILY_NEW = 5
        const val MAX_DAILY_NEW = 30
        val RETENTION_RANGE = 0.80..0.95
    }
}
