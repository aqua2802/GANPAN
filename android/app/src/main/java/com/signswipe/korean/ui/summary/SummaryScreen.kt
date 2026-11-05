package com.signswipe.korean.ui.summary

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.korean.R
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.ui.SessionOutcome
import com.signswipe.korean.ui.components.GhostButton
import com.signswipe.korean.ui.components.PrimaryButton
import com.signswipe.korean.ui.theme.Palette
import com.signswipe.korean.ui.theme.Radius

/** Session summary (FR-PG-01, HTML summary screen). */
@Composable
fun SummaryScreen(
    outcome: SessionOutcome?, content: Content, lang: String,
    hasMore: suspend () -> Boolean, onDone: () -> Unit, onMore: () -> Unit,
    images: com.signswipe.korean.data.media.ImageLoader? = null,
    onLevel: (to: Int) -> Unit = {}, onDeclineLevel: (to: Int) -> Unit = {},
) {
    var offerHandled by remember { mutableStateOf(false) }
    var laterNote by remember { mutableStateOf(false) }
    var tryNote by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { more = hasMore() }
    Column(
        Modifier.fillMaxSize().background(Palette.bg).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (outcome == null) { PrimaryButton(stringResource(R.string.done), onClick = onDone); return@Column }
        val s = outcome.summary
        Text(stringResource(if (outcome.completed) R.string.session_complete else R.string.session_ended), color = Palette.accentText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Spacer(Modifier.height(16.dp))
        val target = s.accuracyPercent / 100f
        val anim by animateFloatAsState(target, tween(900), label = "ring")
        Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(Palette.sunken, -90f, 360f, false, style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))
                drawArc(Palette.accentText, -90f, 360f * anim, false, style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${s.accuracyPercent}%", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
                Text(stringResource(R.string.knew_it), fontSize = 11.sp, color = Palette.ink3, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("${s.judged}", stringResource(R.string.swipes))
            Stat(if (outcome.practice) "–" else "${s.newlyLearned}", stringResource(R.string.newly_learned))
            val sec = outcome.durationMs / 1000
            Stat("%d:%02d".format(sec / 60, sec % 60), stringResource(R.string.time))
        }
        val offer = outcome.levelOffer
        // going back is asked once ever, even if the user leaves this screen without answering (D-45)
        LaunchedEffect(offer) { if (offer is com.signswipe.korean.domain.session.LevelOffer.Down) onDeclineLevel(offer.to) }
        if (offer != null && !offerHandled && images != null) {
            Spacer(Modifier.height(16.dp))
            LevelOfferCard(offer, outcome.sampleCardId, content, images, lang,
                onYes = { to -> offerHandled = true; tryNote = offer is com.signswipe.korean.domain.session.LevelOffer.Up; onLevel(to) },
                onNo = { to -> offerHandled = true; if (offer is com.signswipe.korean.domain.session.LevelOffer.Up) { laterNote = true; onDeclineLevel(to) } })
        }
        if (laterNote) Text(stringResource(R.string.level_later_note), color = Palette.ink3, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        // "Try it" used to make the card vanish without a word (QA Q28)
        if (tryNote) Text(stringResource(R.string.level_try_note), color = Palette.ink3, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.medium)).background(Palette.surface).padding(16.dp)) {
            Text("🔥 " + pluralStringResource(R.plurals.streak_days, outcome.streak, outcome.streak), fontWeight = FontWeight.SemiBold, color = Palette.ink)
            Text(
                stringResource(if (outcome.streakCountedToday) R.string.streak_counted else R.string.streak_not_counted),
                fontSize = 13.sp, color = Palette.ink3,
            )
        }
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.medium)).background(Palette.surface).padding(16.dp)) {
            Text(stringResource(R.string.look_again), fontWeight = FontWeight.SemiBold, color = Palette.ink)
            Spacer(Modifier.height(6.dp))
            if (s.missedCards.isEmpty()) Text(stringResource(R.string.nothing_to_review), color = Palette.ink2, fontSize = 14.sp)
            s.missedCards.mapNotNull { content.cardsById[it] }.forEach { c ->
                Text("${c.ko}  ·  ${c.meaning.get(lang) ?: ""}", color = Palette.ink2, fontSize = 14.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
            if (s.recovered > 0) Text(pluralStringResource(R.plurals.recovered, s.recovered, s.recovered), color = Palette.ink3, fontSize = 13.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (outcome.practice) stringResource(R.string.next_review_practice)
            else pluralStringResource(R.plurals.due_tomorrow, outcome.dueTomorrow, outcome.dueTomorrow),
            color = Palette.ink2, fontSize = 14.sp,
        )
        Spacer(Modifier.height(22.dp))
        PrimaryButton(stringResource(R.string.done), onClick = onDone)
        if (more) {
            Spacer(Modifier.height(10.dp))
            GhostButton(stringResource(R.string.one_more_session), onClick = onMore)
        }
    }
}

/** D-34: an example question in the next format, then "Try it" / "Later" (later = never asked again) */
@Composable
private fun LevelOfferCard(
    offer: com.signswipe.korean.domain.session.LevelOffer, sampleId: String?, content: Content,
    images: com.signswipe.korean.data.media.ImageLoader, lang: String, onYes: (Int) -> Unit, onNo: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.medium)).background(Palette.accentSoft).padding(16.dp)) {
        when (offer) {
            is com.signswipe.korean.domain.session.LevelOffer.Up -> {
                Text(stringResource(R.string.level_offer_title), fontWeight = FontWeight.Bold, color = Palette.ink, fontSize = 17.sp)
                // the real score of this session, not a fixed "9 of 10" (QA Q07)
                Text(stringResource(R.string.level_offer_body, offer.right, offer.total), color = Palette.ink2, fontSize = 14.sp)
                val sample = sampleId?.let { content.cardsById[it] } ?: content.cards.first()
                // one 4-choice question as the example of what Expert adds
                val q = remember(sample.id) { com.signswipe.korean.domain.session.Questions.meaningChoice(sample, content, lang, kotlin.random.Random(7)) }
                Spacer(Modifier.height(10.dp))
                // tall enough for the photo, a two-line prompt and all four choices; 0.6 still cut the 4th choice (QA Q28)
                Box(Modifier.fillMaxWidth().aspectRatio(0.5f).clip(RoundedCornerShape(16.dp))) {
                    com.signswipe.korean.ui.study.QuestionFace(q, content, images, lang, enabled = false) {}
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(stringResource(R.string.try_it)) { onYes(offer.to) }
                androidx.compose.material3.TextButton(onClick = { onNo(offer.to) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.later), color = Palette.ink3) }
            }
            is com.signswipe.korean.domain.session.LevelOffer.Down -> {
                Text(stringResource(R.string.level_down_title), fontWeight = FontWeight.Bold, color = Palette.ink, fontSize = 17.sp)
                Text(stringResource(R.string.level_down_body), color = Palette.ink2, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                PrimaryButton(stringResource(R.string.go_back_level)) { onYes(offer.to) }
                androidx.compose.material3.TextButton(onClick = { onNo(offer.to) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.keep_level), color = Palette.ink3) }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
        Text(label, fontSize = 12.sp, color = Palette.ink3)
    }
}
