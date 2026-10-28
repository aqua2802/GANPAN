package com.signswipe.korean.ui.components

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.signswipe.korean.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The trip date picker used by onboarding, settings and home. Only tomorrow or later can be picked,
 * so a past date is never silently ignored (QA Q19).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDatePickerDialog(today: LocalDate, initial: LocalDate?, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val tomorrowMs = today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    val selectable = remember(tomorrowMs) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= tomorrowMs
            override fun isSelectableYear(year: Int) = year >= today.year
        }
    }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli(),
        selectableDates = selectable,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(enabled = state.selectedDateMillis != null, onClick = {
                state.selectedDateMillis?.let { ms -> onPick(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) { DatePicker(state) }
}

/** a date in the screen's language, e.g. "Nov 5, 2026" / "2026/11/05", never ISO (QA Q20) */
@Composable
fun formatDate(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    return date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
}
