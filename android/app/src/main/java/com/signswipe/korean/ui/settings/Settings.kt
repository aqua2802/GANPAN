package com.signswipe.korean.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signswipe.korean.R
import com.signswipe.korean.core.Clock
import com.signswipe.korean.core.StudyDay
import com.signswipe.korean.data.system.Reminders
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Settings
import com.signswipe.korean.domain.model.StudyMode
import com.signswipe.korean.domain.model.TripRange
import com.signswipe.korean.domain.repository.LearningRepository
import com.signswipe.korean.domain.repository.SettingsRepository
import com.signswipe.korean.domain.session.TripGoal
import com.signswipe.korean.ui.components.IconChip
import com.signswipe.korean.ui.onboarding.SUPPORTED_LANGUAGES
import com.signswipe.korean.ui.theme.Palette
import com.signswipe.korean.ui.theme.Radius
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

class SettingsViewModel(
    private val content: Content,
    private val learning: LearningRepository,
    private val repo: SettingsRepository,
    private val clock: Clock,
    private val reminders: Reminders,
) : ViewModel() {
    val settings: StateFlow<Settings?> = repo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val today: LocalDate get() = StudyDay.today(clock)

    fun update(f: (Settings) -> Settings) = viewModelScope.launch { repo.update(f) }

    fun setReminder(on: Boolean) = viewModelScope.launch {
        repo.update { it.copy(reminder = on) }
        if (on) reminders.schedule() else reminders.cancel()
    }

    /** changing the trip date suggests a new daily goal (HTML settings) */
    fun setTrip(date: LocalDate?) = viewModelScope.launch {
        val states = learning.observeStates().first()
        val remaining = content.cards.count { it.id !in states }
        repo.update { s ->
            val goal = date?.let { TripGoal.suggest(it, today, remaining) }
            if (date == null) s.copy(tripDate = null) else if (goal != null) s.copy(tripDate = date, dailyNew = goal) else s
        }
    }

    /** levels: at least one stays on (FR-DK-02) */
    fun toggleDifficulty(d: Int) = update { s ->
        val next = if (d in s.difficulties) s.difficulties - d else s.difficulties + d
        if (next.isEmpty()) s else s.copy(difficulties = next)
    }

    /** deletes every record on this device and returns to the first-run state (FR-AC-03) */
    fun deleteAll(done: () -> Unit) = viewModelScope.launch {
        learning.deleteAll()
        repo.clear()
        reminders.cancel()
        done()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: SettingsViewModel, onBack: () -> Unit, onDeleted: () -> Unit) {
    val s by vm.settings.collectAsState()
    var pickTrip by remember { mutableStateOf(false) }
    var sure by remember { mutableStateOf(false) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> vm.setReminder(granted) }
    Column(Modifier.fillMaxSize().background(Palette.bg).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconChip("←", stringResource(R.string.back), onBack)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.settings_title), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
        }
        val st = s ?: return@Column
        Group(stringResource(R.string.learning)) {
            SettingRow(stringResource(R.string.learning_mode), null) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(StudyMode.FREE to R.string.mode_free, StudyMode.ESSENTIAL to R.string.mode_essential, StudyMode.TRIP to R.string.mode_trip).forEach { (m, label) ->
                        Chip(stringResource(label), st.studyMode == m) { vm.update { it.copy(studyMode = m) } }
                    }
                }
            }
            SettingRow(stringResource(R.string.question_level), stringResource(R.string.question_level_hint)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(1 to R.string.level_1, 2 to R.string.level_2, 3 to R.string.level_3).forEach { (l, label) ->
                        Chip(stringResource(label), st.level == l) { vm.update { it.copy(level = l) } }
                    }
                }
            }
            SettingRow(stringResource(R.string.trip_range), null) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(TripRange.ESSENTIAL to R.string.range_essential, TripRange.CORE to R.string.range_core, TripRange.ALL to R.string.range_all).forEach { (r, label) ->
                        Chip(stringResource(label), st.tripRange == r) { vm.update { it.copy(tripRange = r) } }
                    }
                }
            }
            SettingRow(stringResource(R.string.daily_new), stringResource(R.string.daily_new_range)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StepButton("−") { vm.update { it.copy(dailyNew = (it.dailyNew - 1).coerceAtLeast(Settings.MIN_DAILY_NEW)) } }
                    Text("${st.dailyNew}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp))
                    StepButton("+") { vm.update { it.copy(dailyNew = (it.dailyNew + 1).coerceAtMost(Settings.MAX_DAILY_NEW)) } }
                }
            }
            SettingRow(stringResource(R.string.trip_date), st.tripDate?.toString() ?: stringResource(R.string.not_set)) {
                Row {
                    TextButton(onClick = { pickTrip = true }) { Text(stringResource(R.string.change)) }
                    if (st.tripDate != null) TextButton(onClick = { vm.setTrip(null) }) { Text(stringResource(R.string.clear)) }
                }
            }
            SettingRow(stringResource(R.string.target_memory), stringResource(R.string.target_memory_hint)) {
                Text("${(st.retention * 100).roundToInt()}%", fontWeight = FontWeight.Bold)
            }
            Slider(
                value = st.retention.toFloat(), onValueChange = { v -> vm.update { it.copy(retention = (v * 100).roundToInt() / 100.0) } },
                valueRange = 0.80f..0.95f, steps = 14, modifier = Modifier.padding(horizontal = 14.dp),
            )
            ToggleRow(stringResource(R.string.auto_audio), stringResource(R.string.auto_audio_hint), st.autoAudio) { on -> vm.update { it.copy(autoAudio = on) } }
            ToggleRow(stringResource(R.string.haptics), null, st.haptics) { on -> vm.update { it.copy(haptics = on) } }
            ToggleRow(stringResource(R.string.reminder), stringResource(R.string.reminder_hint), st.reminder) { on ->
                if (on && Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.setReminder(on)
            }
            SettingRow(stringResource(R.string.levels), stringResource(R.string.levels_hint)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(1 to R.string.level_basic, 2 to R.string.level_common, 3 to R.string.level_extra).forEach { (d, label) ->
                        val on = d in st.difficulties
                        Text(
                            stringResource(label), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            color = if (on) Color.White else Palette.ink2,
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(if (on) Palette.accent else Palette.sunken)
                                .clickable { vm.toggleDifficulty(d) }.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
        Group(stringResource(R.string.your_data)) {
            SettingRow(stringResource(R.string.on_device), stringResource(R.string.on_device_hint)) {}
            SettingRow(stringResource(R.string.meaning_language), null) {
                // tap to switch between the ready languages (D-39)
                val ready = SUPPORTED_LANGUAGES.filter { it.ready }
                val current = ready.firstOrNull { it.code == st.contentLanguage } ?: ready.first()
                TextButton(onClick = { vm.update { it.copy(contentLanguage = ready[(ready.indexOf(current) + 1) % ready.size].code) } }) {
                    Text(current.label, color = Palette.accent, fontWeight = FontWeight.SemiBold)
                }
            }
            SettingRow(stringResource(R.string.delete_data), if (sure) stringResource(R.string.delete_sure) else stringResource(R.string.delete_hint)) {
                TextButton(onClick = { if (!sure) sure = true else vm.deleteAll(onDeleted) }) {
                    Text(stringResource(if (sure) R.string.delete_confirm else R.string.delete), color = Palette.dont, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Text(stringResource(R.string.voice_credit), fontSize = 12.sp, color = Palette.ink3, modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp))
    }

    if (pickTrip) {
        val tomorrowMs = vm.today.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = s?.tripDate?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickTrip = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms -> if (ms >= tomorrowMs) vm.setTrip(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()) }
                    pickTrip = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickTrip = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(title, fontSize = 13.sp, color = Palette.ink3, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.medium)).background(Palette.surface).padding(vertical = 4.dp)) { content() }
}

@Composable
private fun SettingRow(title: String, sub: String?, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = Palette.ink, fontWeight = FontWeight.Medium)
            if (sub != null) Text(sub, fontSize = 12.sp, color = Palette.ink3)
        }
        trailing()
    }
}

@Composable
private fun ToggleRow(title: String, sub: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    SettingRow(title, sub) {
        Switch(checked = on, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = Palette.accent))
    }
}

@Composable
private fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    Text(
        text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else Palette.ink2,
        modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(if (on) Palette.accent else Palette.sunken).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

@Composable
private fun StepButton(symbol: String, onClick: () -> Unit) {
    Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Palette.sunken).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(symbol, fontWeight = FontWeight.Bold, color = Palette.ink)
    }
}
