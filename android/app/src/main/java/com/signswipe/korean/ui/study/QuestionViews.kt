package com.signswipe.korean.ui.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.korean.R
import com.signswipe.korean.data.media.ImageLoader
import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.session.Question
import com.signswipe.korean.ui.components.PhotoFrame
import com.signswipe.korean.ui.components.PrimaryButton
import com.signswipe.korean.ui.components.SignPhoto
import com.signswipe.korean.ui.components.rememberSignBitmap
import com.signswipe.korean.ui.theme.Palette

/** Level 2 and 3 question faces (FR-LV-02, FR-LV-03). [onPick] gets a card id, or the built word for tiles. */
@Composable
fun QuestionFace(q: Question, content: Content, images: ImageLoader, lang: String, enabled: Boolean = true, onPick: (String) -> Unit) {
    val card = content.cardsById.getValue(q.cardId)
    when (q) {
        is Question.MeaningChoice -> MeaningChoice(card, q, content, images, lang, enabled, onPick)
        is Question.SignChoice -> SignChoice(card, q, content, images, lang, enabled, onPick)
        is Question.Tiles -> TilesView(card, q, images, lang, enabled, onPick)
    }
}

@Composable
private fun Prompt(text: String) {
    Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Palette.ink, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
}

@Composable
private fun MeaningChoice(card: Card, q: Question.MeaningChoice, content: Content, images: ImageLoader, lang: String, enabled: Boolean, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(Palette.surface)) {
        SignPhoto(card, rememberSignBitmap(images, card), PhotoFrame.Crop(4.0 / 3), Modifier.fillMaxWidth().aspectRatio(4f / 3))
        Prompt(stringResource(R.string.q_what_means))
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            q.options.forEach { id ->
                val c = content.cardsById.getValue(id)
                Text(
                    c.meaning.get(lang) ?: "", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Palette.ink,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Palette.accentSoft)
                        .clickable(enabled = enabled) { onPick(id) }.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun SignChoice(card: Card, q: Question.SignChoice, content: Content, images: ImageLoader, lang: String, enabled: Boolean, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(Palette.surface).verticalScroll(rememberScrollState())) {
        Prompt(stringResource(R.string.q_which_one, card.meaning.get(lang) ?: ""))
        q.options.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { id ->
                    val c = content.cardsById.getValue(id)
                    SignPhoto(
                        c, rememberSignBitmap(images, c), PhotoFrame.Crop(1.0),
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled) { onPick(id) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TilesView(card: Card, q: Question.Tiles, images: ImageLoader, lang: String, enabled: Boolean, onPick: (String) -> Unit) {
    val picked = remember(q) { mutableStateListOf<Int>() }
    Column(Modifier.fillMaxSize().background(Palette.surface)) {
        SignPhoto(card, rememberSignBitmap(images, card), PhotoFrame.Crop(4.0 / 3), Modifier.fillMaxWidth().aspectRatio(4f / 3), maskWord = true)
        Prompt(stringResource(R.string.q_build_word, card.meaning.get(lang) ?: ""))
        // answer slots: tap a filled slot to take the tile back
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(q.answer.size) { i ->
                val t = picked.getOrNull(i)
                Box(
                    Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).border(2.dp, if (t != null) Palette.accent else Palette.line2, RoundedCornerShape(10.dp))
                        .clickable(enabled = enabled && t != null) { picked.removeAt(i) },
                    contentAlignment = Alignment.Center,
                ) { Text(t?.let { q.tiles[it] } ?: "", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.ink) }
            }
        }
        Spacer(Modifier.height(14.dp))
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            q.tiles.forEachIndexed { i, t ->
                val used = i in picked
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(if (used) Palette.sunken else Palette.accentSoft)
                        .clickable(enabled = enabled && !used && picked.size < q.answer.size) { picked.add(i) },
                    contentAlignment = Alignment.Center,
                ) { Text(t, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (used) Color.Transparent else Palette.ink) }
            }
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton(
            stringResource(R.string.q_check), modifier = Modifier.padding(16.dp),
            enabled = enabled && picked.size == q.answer.size,
        ) { onPick(picked.joinToString("") { q.tiles[it] }) }
    }
}
