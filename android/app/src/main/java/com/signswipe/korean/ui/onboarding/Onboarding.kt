package com.signswipe.korean.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signswipe.korean.R
import com.signswipe.korean.core.Clock
import com.signswipe.korean.core.StudyDay
import com.signswipe.korean.data.media.ImageLoader
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.Settings
import com.signswipe.korean.domain.model.StudyMode
import com.signswipe.korean.domain.model.TripRange
import com.signswipe.korean.domain.repository.LearningRepository
import com.signswipe.korean.domain.repository.SettingsRepository
import com.signswipe.korean.domain.session.ModePlanner
import com.signswipe.korean.domain.session.TripGoal
import com.signswipe.korean.ui.components.PhotoFrame
import com.signswipe.korean.ui.components.PrimaryButton
import com.signswipe.korean.ui.components.SignPhoto
import com.signswipe.korean.ui.components.TripDatePickerDialog
import com.signswipe.korean.ui.components.formatDate
import com.signswipe.korean.ui.components.rememberSignBitmap
import com.signswipe.korean.ui.theme.Palette
import com.signswipe.korean.ui.theme.Radius
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

/** Languages offered for meanings; only "ready" ones can be picked (D-39: English and Japanese). */
data class UiLanguage(val code: String, val label: String, val ready: Boolean)

val SUPPORTED_LANGUAGES = listOf(
    UiLanguage("en", "English", true),
    UiLanguage("ja", "日本語", true),
    UiLanguage("zh", "简体中文", false),
)

/** the app's current language when meanings exist in it, otherwise English (D-39) */
fun defaultContentLanguage(): String =
    Locale.getDefault().language.takeIf { code -> SUPPORTED_LANGUAGES.any { it.code == code && it.ready } } ?: "en"

class OnboardingViewModel(
    val content: Content,
    private val learning: LearningRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
) : ViewModel() {
    val today: LocalDate get() = StudyDay.today(clock)

    fun suggestion(trip: LocalDate): Int? = TripGoal.suggest(trip, today, content.cards.size)

    /**
     * The daily number this step shows. Trip plan: the same pace the home screen shows, for the chosen range
     * (QA Q03). Other modes: the daily goal the trip date suggests (HTML onboarding).
     */
    fun goal(trip: LocalDate, mode: StudyMode, range: TripRange): Int? =
        if (mode == StudyMode.TRIP) {
            ModePlanner().tripPlan(content, emptyMap(), Settings(studyMode = mode, tripDate = trip, tripRange = range), today)
                ?.takeIf { it.daysLeft > 0 }?.pace
        } else suggestion(trip)

    fun finish(language: String, trip: LocalDate?, done: () -> Unit, mode: StudyMode = StudyMode.FREE, range: TripRange = TripRange.ALL) {
        viewModelScope.launch {
            val goal = trip?.let { suggestion(it) }
            settings.update {
                it.copy(
                    // the trip plan paces itself; the daily goal stays the free-study goal (QA Q03)
                    onboarded = true, contentLanguage = language, tripDate = if (goal != null) trip else null,
                    dailyNew = if (mode == StudyMode.TRIP) it.dailyNew else goal ?: it.dailyNew,
                    studyMode = if (mode == StudyMode.TRIP && goal == null) StudyMode.FREE else mode, tripRange = range,
                )
            }
            learning.observeStates().first()
            done()
        }
    }
}

@Composable
fun OnboardingScreen(vm: OnboardingViewModel, images: ImageLoader, onDone: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var lang by rememberSaveable { mutableStateOf(defaultContentLanguage()) }
    var tripDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val trip = tripDay?.let { LocalDate.ofEpochDay(it) }
    var notYet by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(StudyMode.FREE) }
    var range by rememberSaveable { mutableStateOf(TripRange.ALL) }
    val finish = { vm.finish(lang, trip, onDone, mode, range) }
    // system back goes to the previous step instead of leaving the app (QA Q08)
    BackHandler(enabled = step > 0) { step-- }

    Column(Modifier.fillMaxSize().background(Palette.bg).statusBarsPadding().navigationBarsPadding().padding(22.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(4) { i -> Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(9.dp)).background(if (i < step) Palette.accent else Palette.line2)) }
                }
            } else Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.finish(defaultContentLanguage(), null, onDone) }) { Text(stringResource(R.string.skip), color = Palette.ink3) }
        }
        Spacer(Modifier.height(18.dp))
        Column(Modifier.weight(1f)) {
            when (step) {
                0 -> {
                    Spacer(Modifier.height(40.dp))
                    Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Palette.accent), contentAlignment = Alignment.Center) {
                        Text("간", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(stringResource(R.string.ob_title), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Palette.ink, lineHeight = 36.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.ob_body), fontSize = 16.sp, color = Palette.ink2, lineHeight = 24.sp)
                }
                1 -> {
                    Text(stringResource(R.string.ob_lang_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
                    Text(stringResource(R.string.ob_lang_body), fontSize = 15.sp, color = Palette.ink2)
                    Spacer(Modifier.height(18.dp))
                    SUPPORTED_LANGUAGES.forEach { l ->
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(Radius.medium)).background(Palette.surface)
                                .border(if (lang == l.code) 2.dp else 0.dp, if (lang == l.code) Palette.accent else Color.Transparent, RoundedCornerShape(Radius.medium))
                                .clickable(enabled = l.ready) { lang = l.code }.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(l.label, fontWeight = FontWeight.SemiBold, color = if (l.ready) Palette.ink else Palette.ink3, modifier = Modifier.weight(1f))
                            if (!l.ready) Text(stringResource(R.string.coming_soon), fontSize = 12.sp, color = Palette.ink3)
                        }
                    }
                }
                2 -> {
                    Text(stringResource(R.string.ob_read_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
                    Text(stringResource(R.string.ob_read_body), fontSize = 15.sp, color = Palette.ink2)
                    Spacer(Modifier.height(18.dp))
                    val samples = listOf("c22", "c09", "c12").mapNotNull { vm.content.cardsById[it] }.ifEmpty { vm.content.cards.take(3) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        samples.forEach { c ->
                            SignPhoto(c, rememberSignBitmap(images, c), PhotoFrame.Crop(0.75), Modifier.weight(1f).aspectRatio(0.75f).clip(RoundedCornerShape(14.dp)))
                        }
                    }
                    if (notYet) {
                        Spacer(Modifier.height(14.dp))
                        Text(stringResource(R.string.ob_read_not_yet), fontSize = 14.sp, color = Palette.ink2)
                    }
                }
                3 -> {
                    Text(stringResource(R.string.mode_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
                    Text(stringResource(R.string.mode_body), fontSize = 15.sp, color = Palette.ink2)
                    Spacer(Modifier.height(18.dp))
                    listOf(
                        Triple(StudyMode.FREE, R.string.mode_free, R.string.mode_free_desc),
                        Triple(StudyMode.ESSENTIAL, R.string.mode_essential, R.string.mode_essential_desc),
                        Triple(StudyMode.TRIP, R.string.mode_trip, R.string.mode_trip_desc),
                    ).forEach { (m, t, d) ->
                        Column(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(Radius.medium)).background(Palette.surface)
                                .border(if (mode == m) 2.dp else 0.dp, if (mode == m) Palette.accent else Color.Transparent, RoundedCornerShape(Radius.medium))
                                .clickable { mode = m }.padding(16.dp),
                        ) {
                            Text(stringResource(t), fontWeight = FontWeight.SemiBold, color = Palette.ink)
                            Text(stringResource(d), fontSize = 13.sp, color = Palette.ink2)
                        }
                    }
                }
                4 -> {
                    Text(stringResource(R.string.ob_trip_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
                    Text(stringResource(R.string.ob_trip_body), fontSize = 15.sp, color = Palette.ink2)
                    Spacer(Modifier.height(18.dp))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.medium)).background(Palette.surface).clickable { picking = true }.padding(18.dp),
                    ) { Text(trip?.let { formatDate(it) } ?: stringResource(R.string.pick_date), color = if (trip == null) Palette.ink3 else Palette.ink, fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.height(14.dp))
                    if (mode == StudyMode.TRIP) {
                        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(TripRange.ESSENTIAL to R.string.range_essential, TripRange.CORE to R.string.range_core, TripRange.ALL to R.string.range_all).forEach { (r, l) ->
                                Text(
                                    stringResource(l), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (range == r) Color.White else Palette.ink2,
                                    modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(if (range == r) Palette.accent else Palette.sunken).clickable { range = r }.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                    val goal = trip?.let { vm.goal(it, mode, range) } ?: Settings.DEFAULT_DAILY_NEW
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.medium)).background(Palette.accentSoft).padding(16.dp)) {
                        Text(stringResource(R.string.daily_goal), fontSize = 12.sp, color = Palette.ink3, fontWeight = FontWeight.SemiBold)
                        Text(pluralStringResource(R.plurals.new_signs_a_day, goal, goal), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
                        Text(stringResource(if (trip == null) R.string.goal_default else R.string.goal_trip), fontSize = 13.sp, color = Palette.ink2)
                    }
                }
            }
        }
        when (step) {
            2 -> {
                // after "Not yet" the main button just continues, so it never claims they can read (QA Q26)
                PrimaryButton(stringResource(if (notYet) R.string.continue_ else R.string.ob_read_yes)) { step = 3 }
                if (!notYet) TextButton(onClick = { notYet = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ob_read_no), color = Palette.ink3) }
                else TextButton(onClick = { step = 3 }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.continue_anyway), color = Palette.ink3) }
            }
            3 -> PrimaryButton(stringResource(R.string.continue_)) { if (mode == StudyMode.ESSENTIAL) finish() else step = 4 }
            4 -> {
                PrimaryButton(stringResource(R.string.start_learning), onClick = finish)
                TextButton(onClick = { tripDay = null; vm.finish(lang, null, onDone, if (mode == StudyMode.TRIP) StudyMode.FREE else mode) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.ob_no_date), color = Palette.ink3)
                }
            }
            else -> PrimaryButton(stringResource(if (step == 0) R.string.get_started else R.string.continue_)) { step++ }
        }
    }

    if (picking) TripDatePickerDialog(vm.today, trip, onPick = { tripDay = it.toEpochDay() }, onDismiss = { picking = false })
}
