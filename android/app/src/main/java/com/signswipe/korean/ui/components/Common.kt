package com.signswipe.korean.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.korean.data.media.ImageLoader
import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.ui.theme.Palette
import com.signswipe.korean.ui.theme.Radius

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(Radius.medium), colors = ButtonDefaults.buttonColors(containerColor = Palette.accent),
    ) { Text(text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(Radius.medium)).background(Palette.surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Palette.ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
}

@Composable
fun IconChip(symbol: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Palette.surface).clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(symbol, fontSize = 18.sp, color = Palette.ink) }
}

@Composable
fun SectionTitle(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Palette.ink, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, fontSize = 13.sp, color = Palette.ink3)
    }
}

/** A card row with a cropped photo thumbnail (search results, saved lists). */
@Composable
fun CardRow(card: Card, lang: String, images: ImageLoader, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(16.dp)).background(Palette.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val bmp = rememberSignBitmap(images, card)
        SignPhoto(card, bmp, PhotoFrame.Crop(1.0), Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).aspectRatio(1f))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(card.ko, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Palette.ink)
            // a long meaning ends with "…" instead of being cut after a comma (QA U1)
            Text("${card.romanization} · ${card.meaning.get(lang) ?: ""}", fontSize = 13.sp, color = Palette.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

@Composable
fun Pill(text: String, color: Color = Palette.sunken, textColor: Color = Palette.ink2) {
    Text(
        text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textColor,
        modifier = Modifier.background(color, RoundedCornerShape(99.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun ProgressBar(segments: List<Pair<Float, Color>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)).background(Palette.sunken), horizontalArrangement = Arrangement.Start) {
        segments.filter { it.first > 0f }.forEach { (w, c) -> Box(Modifier.weight(w).height(6.dp).background(c)) }
        val rest = 1f - segments.sumOf { it.first.toDouble() }.toFloat()
        if (rest > 0.001f) Spacer(Modifier.weight(rest))
    }
}
