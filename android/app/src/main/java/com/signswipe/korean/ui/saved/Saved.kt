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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signswipe.korean.R
import com.signswipe.korean.core.Clock
import com.signswipe.korean.data.media.AudioKind
import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.data.media.ImageLoader
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.model.ReviewMode
import com.signswipe.korean.domain.repository.LearningRepository
import com.signswipe.korean.ui.SessionRequest
import com.signswipe.korean.ui.components.CardRow
import com.signswipe.korean.ui.components.IconChip
import com.signswipe.korean.ui.components.PrimaryButton
import com.signswipe.korean.ui.study.MeaningBlock
import com.signswipe.korean.ui.theme.Palette
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SavedViewModel(val content: Content, private val learning: LearningRepository, private val clock: Clock) : ViewModel() {
    /** bookmarks and weak signs, both in the order they were added (FR-BM-01) */
    val lists: StateFlow<Pair<List<String>, List<String>>> =
        combine(learning.observeBookmarks(), learning.observeWeak()) { b, w ->
            b.filter { it in content.cardsById } to w.filter { it in content.cardsById }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<String>() to emptyList())

    /** remove a bookmark straight from the list (QA Q24) */
    fun unbookmark(id: String) = viewModelScope.launch { learning.setBookmark(id, false, clock.nowMillis()) }
}

private const val PRACTICE_SIZE = 10

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedScreen(
    vm: SavedViewModel, images: ImageLoader, lang: String, onBack: () -> Unit, onPractice: (SessionRequest) -> Unit,
    onPlay: (Card, AudioKind) -> Unit = { _, _ -> },
) {
    val lists by vm.lists.collectAsState()
    var weakTab by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<Card?>(null) }
    val ids = if (weakTab) lists.second else lists.first
    val removeLabel = stringResource(R.string.remove_bookmark)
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
            // a row opens the meaning; a bookmark can be removed right here (QA Q24)
            ids.mapNotNull { vm.content.cardsById[it] }.forEach { c ->
                CardRow(c, lang, images, onClick = { open = c }) {
                    if (!weakTab) {
                        Text(
                            "★", fontSize = 20.sp, color = Palette.accentText,
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable { vm.unbookmark(c.id) }.padding(10.dp)
                                .semantics { contentDescription = removeLabel },
                        )
                    }
                }
            }
        }
        if (ids.isNotEmpty()) {
            // 10 at a time (FR-BM-03); picked at random so a long list is not always the same first ten (QA Q24)
            PrimaryButton(stringResource(R.string.practice_these)) {
                onPractice(SessionRequest(ids.shuffled().take(PRACTICE_SIZE), if (weakTab) ReviewMode.WEAK else ReviewMode.PRACTICE))
            }
            if (ids.size > PRACTICE_SIZE) Text(stringResource(R.string.practice_ten_note), fontSize = 12.sp, color = Palette.ink3, modifier = Modifier.padding(top = 8.dp))
            Text(stringResource(R.string.practice_note), fontSize = 12.sp, color = Palette.ink3, modifier = Modifier.padding(vertical = 8.dp))
        }
    }
    open?.let { c ->
        ModalBottomSheet(onDismissRequest = { open = null }, containerColor = Palette.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
                MeaningBlock(c, lang) { k -> onPlay(c, k) }
            }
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
