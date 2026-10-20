package com.signswipe.korean.ui.home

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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.korean.R
import com.signswipe.korean.data.media.ImageLoader
import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.ui.SessionRequest
import com.signswipe.korean.ui.components.CardRow
import com.signswipe.korean.ui.components.IconChip
import com.signswipe.korean.ui.components.PrimaryButton
import com.signswipe.korean.ui.components.ProgressBar
import com.signswipe.korean.ui.components.SectionTitle
import com.signswipe.korean.ui.study.MeaningBlock
import com.signswipe.korean.ui.theme.Palette
import com.signswipe.korean.ui.theme.Radius

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: HomeViewModel, images: ImageLoader, lang: String,
    onStart: () -> Unit, onStartCards: (SessionRequest) -> Unit, onSaved: () -> Unit, onSettings: () -> Unit,
) {
    val ui by vm.ui.collectAsState()
    var searching by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(Palette.bg).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(Palette.accent), contentAlignment = Alignment.Center) {
                Text("간", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.app_short), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Palette.ink, modifier = Modifier.weight(1f))
            Text("🔥 ${ui?.streak ?: 0}", fontSize = 14.sp, color = Palette.ink2, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(10.dp))
            IconChip("⌕", stringResource(R.string.search)) { searching = true }
            Spacer(Modifier.width(6.dp))
            IconChip("☆", stringResource(R.string.saved_title), onSaved)
            Spacer(Modifier.width(6.dp))
            IconChip("⚙", stringResource(R.string.settings_title), onSettings)
        }
        val u = ui ?: return@Column

        // today
        Column(Modifier.fillMaxWidth().padding(top = 18.dp).clip(RoundedCornerShape(Radius.large)).background(Palette.surface).padding(20.dp)) {
            Text(stringResource(R.string.today), color = Palette.ink3, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (u.todayCount > 0) pluralStringResource(R.plurals.cards_count, u.todayCount, u.todayCount) else stringResource(R.string.nothing_due),
                fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Palette.ink,
            )
            if (u.todayCount > 0) Text(stringResource(R.string.today_split, u.dueCount, u.newCount), color = Palette.ink2, fontSize = 14.sp)
            u.tripDays?.let { d ->
                Spacer(Modifier.height(6.dp))
                Text(if (d > 0) pluralStringResource(R.plurals.days_until_korea, d.toInt(), d.toInt()) else stringResource(R.string.in_korea), color = Palette.accent2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(stringResource(if (u.todayCount > 0) R.string.start_swiping else R.string.free_practice), onClick = onStart)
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
                Text(stringResource(R.string.practice), color = Palette.accent, fontWeight = FontWeight.SemiBold)
            }
        }

        SectionTitle(stringResource(R.string.decks), stringResource(R.string.decks_hint))
        u.decks.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { row -> DeckTile(row, lang, Modifier.weight(1f)) { vm.toggleDeck(row.deck.id) } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (searching) {
        var q by remember { mutableStateOf("") }
        var open by remember { mutableStateOf<Card?>(null) }
        ModalBottomSheet(onDismissRequest = { searching = false }, containerColor = Palette.bg) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).height(520.dp)) {
                val o = open
                if (o != null) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        MeaningBlock(o, lang) { }
                        Spacer(Modifier.height(12.dp))
                        Text("← " + stringResource(R.string.back), color = Palette.accent, modifier = Modifier.clickable { open = null }.padding(8.dp))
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
}

@Composable
private fun DeckTile(row: DeckRow, lang: String, modifier: Modifier, onClick: () -> Unit) {
    val p = row.progress
    val total = p.total.coerceAtLeast(1).toFloat()
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Palette.surface)
            .border(if (row.selected) 2.dp else 0.dp, if (row.selected) Palette.accent else Color.Transparent, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(row.deck.title.get(lang) ?: row.deck.id, fontWeight = FontWeight.SemiBold, color = Palette.ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(if (row.selected) "✓" else "", color = Palette.accent, fontWeight = FontWeight.Bold)
        }
        Text(row.deck.ko, fontSize = 12.sp, color = Palette.ink3)
        Spacer(Modifier.height(10.dp))
        ProgressBar(listOf(p.mastered / total to Palette.know, p.learned / total to Palette.learned, p.learning / total to Palette.learning))
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.deck_counts, p.mastered + p.learned, p.total), fontSize = 12.sp, color = Palette.ink3)
    }
}
