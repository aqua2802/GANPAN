package com.signswipe.korean.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.korean.R
import com.signswipe.korean.data.media.AudioKind
import com.signswipe.korean.data.media.ImageLoader
import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.domain.model.StudyMode
import androidx.compose.material3.TextButton
import com.signswipe.korean.ui.SessionRequest
import com.signswipe.korean.ui.components.CardRow
import com.signswipe.korean.ui.components.IconChip
import com.signswipe.korean.ui.components.PrimaryButton
import com.signswipe.korean.ui.components.ProgressBar
import com.signswipe.korean.ui.components.TripDatePickerDialog
import com.signswipe.korean.ui.study.MeaningBlock
import com.signswipe.korean.ui.theme.Palette
import com.signswipe.korean.ui.theme.Radius

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: HomeViewModel, images: ImageLoader, lang: String,
    onStart: () -> Unit, onStartCards: (SessionRequest) -> Unit, onSaved: () -> Unit, onSettings: () -> Unit,
    onPlay: (Card, AudioKind) -> Unit = { _, _ -> },
) {
    val ui by vm.ui.collectAsState()
    var searching by remember { mutableStateOf(false) }
    var pickTrip by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(Palette.bg).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
    ) {
        // the logo stays dead centre however long the streak gets: each side only has its half of the bar
        Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
            Row(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.5f).padding(end = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "🔥 ${ui?.streak ?: 0}", fontSize = 14.sp, color = Palette.ink2, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                IconChip("☆", stringResource(R.string.saved_title), onSaved)
            }
            // zoomed past the drawing's black margin, or the words get too small at this size
            Image(
                painterResource(R.drawable.logo_mark), contentDescription = null,
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).graphicsLayer { scaleX = 1.25f; scaleY = 1.25f },
            )
            Row(Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.5f).padding(start = 28.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                IconChip("⌕", stringResource(R.string.search)) { searching = true }
                Spacer(Modifier.width(6.dp))
                IconChip("⚙", stringResource(R.string.settings_title), onSettings)
            }
        }
        val u = ui ?: return@Column

        // learning mode (D-29)
        Row(Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(14.dp)).background(Palette.sunken).padding(4.dp)) {
            listOf(StudyMode.FREE to R.string.mode_free, StudyMode.ESSENTIAL to R.string.mode_essential, StudyMode.TRIP to R.string.mode_trip).forEach { (m, label) ->
                val on = u.mode == m
                Box(
                    Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(11.dp)).background(if (on) Palette.surface else Color.Transparent)
                        .clickable { vm.setMode(m) },
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(label), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Palette.ink else Palette.ink3) }
            }
        }

        // today
        Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(Radius.large)).background(Palette.surface).padding(20.dp)) {
            when (u.mode) {
                StudyMode.ESSENTIAL -> {
                    Text(stringResource(R.string.essential_title), color = Palette.ink3, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.essential_progress, u.essentialDone, u.essentialTotal), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
                    Text(stringResource(R.string.essential_groups), color = Palette.ink2, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    ProgressBar(listOf((u.essentialDone.toFloat() / u.essentialTotal.coerceAtLeast(1)) to Palette.accentText))
                    Spacer(Modifier.height(16.dp))
                    if (u.essentialDone >= u.essentialTotal) {
                        Text(stringResource(R.string.essential_done), color = Palette.accent2, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        PrimaryButton(stringResource(R.string.start_over)) { vm.restartEssentials() }
                    } else {
                        PrimaryButton(stringResource(if (u.essentialDone == 0) R.string.start_swiping else R.string.continue_where_left), onClick = onStart)
                        if (u.essentialDone > 0) TextButton(onClick = { vm.restartEssentials() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.start_over), color = Palette.ink3) }
                    }
                }
                else -> {
                    Text(stringResource(R.string.today), color = Palette.ink3, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (u.todayCount > 0) pluralStringResource(R.plurals.cards_count, u.todayCount, u.todayCount) else stringResource(R.string.nothing_due),
                        fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Palette.ink,
                    )
                    if (u.todayCount > 0) Text(stringResource(R.string.today_split, u.dueCount, u.newCount), color = Palette.ink2, fontSize = 14.sp)
                    if (u.mode == StudyMode.TRIP) {
                        val t = u.trip
                        Spacer(Modifier.height(6.dp))
                        if (t == null) {
                            Text(stringResource(R.string.trip_needs_date), color = Palette.ink2, fontSize = 14.sp)
                            // opens the date picker right here instead of the top of Settings (QA Q25)
                            TextButton(onClick = { pickTrip = true }) { Text(stringResource(R.string.set_trip_date)) }
                        } else if (t.daysLeft <= 0) {
                            Text(stringResource(R.string.in_korea_try_essentials), color = Palette.accent2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = { vm.setMode(StudyMode.ESSENTIAL) }) { Text(stringResource(R.string.mode_essential)) }
                        } else {
                            // "1 day left" as a plural, and the pace that is still needed so it never exceeds what is left (QA Q06, Q03)
                            val days = pluralStringResource(R.plurals.days_left, t.daysLeft.toInt(), t.daysLeft.toInt())
                            Text(stringResource(R.string.trip_pace, days, t.pace, t.remaining), color = Palette.accent2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            if (t.tooMany) {
                                Text(stringResource(R.string.trip_too_many), color = Palette.ink2, fontSize = 13.sp)
                                TextButton(onClick = { vm.setMode(StudyMode.ESSENTIAL) }) { Text(stringResource(R.string.mode_essential)) }
                            }
                        }
                    } else {
                        u.tripDays?.let { d ->
                            Spacer(Modifier.height(6.dp))
                            Text(if (d > 0) pluralStringResource(R.plurals.days_until_korea, d.toInt(), d.toInt()) else stringResource(R.string.in_korea), color = Palette.accent2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    when {
                        u.todayCount > 0 -> PrimaryButton(stringResource(R.string.start_swiping), onClick = onStart)
                        u.moreAvailable -> PrimaryButton(stringResource(R.string.ten_more)) { onStartCards(SessionRequest(extra = true)) }
                        else -> PrimaryButton(stringResource(R.string.free_practice), onClick = onStart)
                    }
                    // only once today's goal is done, next to the "10 more" button it talks about (QA Q18)
                    if (u.todayCount == 0 && u.moreAvailable) {
                        Text(stringResource(R.string.goal_hint), color = Palette.ink3, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }

        // weak signs (D-31)
        if (u.weakIds.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(Radius.medium)).background(Palette.surface)
                    .clickable { vm.weakRequest()?.let(onStartCards) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.weak_signs), fontWeight = FontWeight.SemiBold, color = Palette.ink)
                    Text(pluralStringResource(R.plurals.cards_count, u.weakIds.size, u.weakIds.size), fontSize = 13.sp, color = Palette.ink3)
                }
                Text(stringResource(R.string.practice), color = Palette.accentText, fontWeight = FontWeight.SemiBold)
            }
        }

        // the must-know signs come from every deck, so there is nothing to pick there (QA Q02)
        if (u.mode != StudyMode.ESSENTIAL) {
            Box(
                Modifier.fillMaxWidth().padding(top = 12.dp).height(52.dp).clip(RoundedCornerShape(Radius.medium)).background(Palette.surface)
                    .clickable { picking = true },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.choose_categories, u.decks.count { it.selected }, u.decks.size), color = Palette.ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    val sheet = ui
    if (picking && sheet != null) {
        ModalBottomSheet(onDismissRequest = { picking = false }, containerColor = Palette.bg, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                // the last picked deck stays on, and the hint says so (QA Q30)
                val hint = if (sheet.decks.count { it.selected } == 1) R.string.decks_hint_min else R.string.decks_hint
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.Bottom) {
                    Text(stringResource(R.string.decks), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.ink, modifier = Modifier.weight(1f))
                    Text(stringResource(hint), fontSize = 13.sp, color = Palette.ink3)
                }
                sheet.decks.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { row -> DeckTile(row, lang, Modifier.weight(1f)) { vm.toggleDeck(row.deck.id) } }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (searching) {
        var q by remember { mutableStateOf("") }
        var open by remember { mutableStateOf<Card?>(null) }
        ModalBottomSheet(onDismissRequest = { searching = false }, containerColor = Palette.bg, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp).height(520.dp)) {
                val o = open
                if (o != null) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        MeaningBlock(o, lang) { k -> onPlay(o, k) } // was empty: the play buttons did nothing (QA Q13)
                        Spacer(Modifier.height(12.dp))
                        Text("← " + stringResource(R.string.back), color = Palette.accentText, modifier = Modifier.clickable { open = null }.padding(8.dp))
                    }
                } else {
                    OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.search_hint)) }, singleLine = true)
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        val results = vm.search(q, lang)
                        if (q.isNotBlank() && results.isEmpty()) Text(stringResource(R.string.no_results), color = Palette.ink3, modifier = Modifier.padding(12.dp))
                        results.forEach { c -> CardRow(c, lang, images, onClick = { open = c }) }
                    }
                }
            }
        }
    }
    if (pickTrip) TripDatePickerDialog(vm.today, null, onPick = { vm.setTrip(it) }, onDismiss = { pickTrip = false })
}

@Composable
private fun DeckTile(row: DeckRow, lang: String, modifier: Modifier, onClick: () -> Unit) {
    val p = row.progress
    val total = p.total.coerceAtLeast(1).toFloat()
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Palette.surface)
            .border(if (row.selected) 2.dp else 0.dp, if (row.selected) Palette.accentText else Color.Transparent, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(row.deck.title.get(lang) ?: row.deck.id, fontWeight = FontWeight.SemiBold, color = Palette.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(if (row.selected) "✓" else "", color = Palette.accentText, fontWeight = FontWeight.Bold)
        }
        Text(row.deck.ko, fontSize = 12.sp, color = Palette.ink3)
        Spacer(Modifier.height(10.dp))
        ProgressBar(listOf(p.mastered / total to Palette.mastered, p.learned / total to Palette.learned, p.learning / total to Palette.learning))
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.deck_counts, p.mastered + p.learned, p.total), fontSize = 12.sp, color = Palette.ink3)
    }
}
