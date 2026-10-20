package com.signswipe.korean.domain.model

import java.time.LocalDate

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
) {
    companion object {
        const val DEFAULT_DAILY_NEW = 10
        const val MIN_DAILY_NEW = 5
        const val MAX_DAILY_NEW = 30
        val RETENTION_RANGE = 0.80..0.95
    }
}
