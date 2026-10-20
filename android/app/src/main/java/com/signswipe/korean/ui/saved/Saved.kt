package com.signswipe.korean.ui.saved

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signswipe.korean.R
import com.signswipe.korean.data.media.ImageLoader
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.ReviewMode
import com.signswipe.korean.domain.repository.LearningRepository
import com.signswipe.korean.ui.SessionRequest
import com.signswipe.korean.ui.components.CardRow
import com.signswipe.korean.ui.components.IconChip
import com.signswipe.korean.ui.components.PrimaryButton
import com.signswipe.korean.ui.theme.Palette
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class SavedViewModel(val content: Content, learning: LearningRepository) : ViewModel() {
    /** bookmarks and weak signs, both in the order they were added (FR-BM-01) */
    val lists: StateFlow<Pair<List<String>, List<String>>> =
        combine(learning.observeBookmarks(), learning.observeWeak()) { b, w ->
            b.filter { it in content.cardsById } to w.filter { it in content.cardsById }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<String>() to emptyList())
}

@Composable
fun SavedScreen(vm: SavedViewModel, images: ImageLoader, lang: String, onBack: () -> Unit, onPractice: (SessionRequest) -> Unit) {
    val lists by vm.lists.collectAsState()
    var weakTab by remember { mutableStateOf(false) }
    val ids = if (weakTab) lists.second else lists.first
    Column(Modifier.fillMaxSize().background(Palette.bg).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconChip("←", stringResource(R.string.back), onBack)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.saved_title), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Palette.sunken).padding(4.dp)) {
            Tab(stringResource(R.string.bookmarks), !weakTab, Modifier.weight(1f)) { weakTab = false }
            Tab(stringResource(R.string.weak_signs), weakTab, Modifier.weight(1f)) { weakTab = true }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 10.dp)) {
            if (ids.isEmpty()) Text(stringResource(if (weakTab) R.string.weak_empty else R.string.bookmarks_empty), color = Palette.ink3, modifier = Modifier.padding(12.dp))
            ids.mapNotNull { vm.content.cardsById[it] }.forEach { CardRow(it, lang, images) }
        }
        if (ids.isNotEmpty()) {
            PrimaryButton(stringResource(R.string.practice_these)) {
                onPractice(SessionRequest(ids.take(10), if (weakTab) ReviewMode.WEAK else ReviewMode.PRACTICE))
            }
            Text(stringResource(R.string.practice_note), fontSize = 12.sp, color = Palette.ink3, modifier = Modifier.padding(vertical = 8.dp))
        }
    }
}

@Composable
private fun Tab(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(40.dp).clip(RoundedCornerShape(11.dp)).background(if (on) Palette.surface else Color.Transparent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontWeight = FontWeight.SemiBold, color = if (on) Palette.ink else Palette.ink3, fontSize = 14.sp) }
}
