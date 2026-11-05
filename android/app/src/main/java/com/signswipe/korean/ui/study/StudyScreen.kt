package com.signswipe.korean.ui.study

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.signswipe.korean.BuildConfig
import com.signswipe.korean.R
import com.signswipe.korean.data.media.AudioKind
import com.signswipe.korean.data.media.ImageLoader
import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.domain.session.Phase
import com.signswipe.korean.ui.components.PhotoFrame
import com.signswipe.korean.ui.components.Preload
import com.signswipe.korean.ui.components.SignPhoto
import com.signswipe.korean.ui.components.rememberSignBitmap
import com.signswipe.korean.ui.theme.Palette
import com.signswipe.korean.ui.theme.Radius
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class Fly { RIGHT, LEFT }
/** a button press asking the top card to fly out; tied to that card so it can never act on the next one */
private data class FlyRequest(val dir: Fly, val cardId: String, val nonce: Long = System.nanoTime())

@Composable
fun StudyScreen(vm: StudyViewModel, images: ImageLoader, lang: String, content: com.signswipe.korean.domain.model.Content, onReport: (String) -> Unit) {
    val ui by vm.ui.collectAsState()
    val notice by vm.notice.collectAsState()
    val u = ui
    // system back ends the session like ✕, so its summary is shown instead of an older screen (QA Q01)
    BackHandler { vm.close() }
    Column(
        Modifier.fillMaxSize().background(Palette.bg).statusBarsPadding().navigationBarsPadding(),
    ) {
        if (u == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.loading), color = Palette.ink3) }
            return@Column
        }
        val s = u.session
        var fly by remember { mutableStateOf<FlyRequest?>(null) }
        val haptic = LocalHapticFeedback.current
        fun buzz() { if (u.settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

        var sheetCard by remember { mutableStateOf<Card?>(null) }
        // top bar: close, progress, count. The "meaning" chip and short notices float over the progress bar,
        // so they never cover the card's own buttons or a question (QA Q23, Q22)
        Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundButton("✕", stringResource(R.string.close)) { vm.close() }
            Spacer(Modifier.width(14.dp))
            LinearProgressIndicator(
                progress = { u.progress },
                modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(99.dp)),
                color = Palette.accentText,
                trackColor = Palette.sunken,
            )
            Spacer(Modifier.width(14.dp))
            Text(
                if (s.isRedo) stringResource(R.string.progress_count_review, s.roundDone, s.roundTotal)
                else stringResource(R.string.progress_count, s.roundDone, s.roundTotal),
                color = Palette.ink3, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            )
        }
            val chipCard = vm.card(s.knownChip)
            val n = notice
            if (n != null) {
                Surface(shape = RoundedCornerShape(99.dp), color = Palette.ink, contentColor = Palette.bg, modifier = Modifier.align(Alignment.Center)) {
                    Text(stringResource(n), Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontSize = 14.sp)
                }
            } else if (chipCard != null) {
                Surface(
                    shape = RoundedCornerShape(99.dp), color = Palette.ink, contentColor = Palette.bg,
                    modifier = Modifier.align(Alignment.Center).clickable { sheetCard = chipCard; vm.dismissChip() },
                ) { Text(stringResource(R.string.chip_show_meaning, chipCard.ko), Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontSize = 14.sp) }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
            when (s.phase) {
                Phase.REDO_PROMPT -> RedoPrompt(s.missed.size, onStart = vm::startRedo, onLater = vm::skipRedo)
                Phase.DONE -> Unit
                Phase.CARD -> {
                    val next = vm.card(s.next)
                    Preload(images, next)
                    vm.card(s.queue.getOrNull(2))?.let { Preload(images, it) }
                    if (next != null) {
                        // keyed like the top card so the card behind never shows a previous card's photo (QA Q33)
                        androidx.compose.runtime.key(next.id) {
                            val bmp = rememberSignBitmap(images, next)
                            Box(
                                Modifier.fillMaxSize().graphicsLayer { scaleX = 0.94f; scaleY = 0.94f; translationY = 26.dp.toPx() }
                                    .clip(RoundedCornerShape(Radius.large)),
                            ) { SignPhoto(next, bmp, PhotoFrame.Front, Modifier.fillMaxSize()) }
                        }
                    }
                    val top = vm.card(s.current)
                    if (top != null) {
                        androidx.compose.runtime.key(top.id, s.round) {
                            TopCard(
                                card = top, ui = u, images = images, lang = lang, fly = fly, onFlyConsumed = { fly = null },
                                question = vm.question(), content = content, onAnswer = { buzz(); vm.answer(it) },
                                onKnow = { buzz(); vm.know() },
                                onDont = { buzz(); vm.dontKnow() },
                                onBookmark = { buzz(); vm.bookmark() },
                                onTap = vm::toggleBack,
                                onPeek = vm::peek,
                                onNext = vm::next,
                                onPlay = { k -> vm.play(top.id, k) },
                                onReport = { onReport(top.id) },
                            )
                        }
                    }
                }
            }
        }

        // bottom buttons: undo / don't know / know / save (FR-SW-10)
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val active = s.phase == Phase.CARD
            RoundButton("↺", stringResource(R.string.undo), enabled = s.canUndo, size = 48) { vm.undo() }
            RoundButton("✕", stringResource(R.string.dont_know), enabled = active, size = 64, color = Palette.dont) {
                if (s.awaiting || s.flipped) fly = FlyRequest(Fly.LEFT, s.current ?: "") else { buzz(); vm.dontKnow() }
            }
            val asking = vm.question() != null && !s.awaiting
            RoundButton("✓", stringResource(R.string.know), enabled = active && !asking, size = 64, color = Palette.accentText) {
                if (s.awaiting) vm.next() else fly = FlyRequest(Fly.RIGHT, s.current ?: "")
            }
            val saved = s.current != null && s.current in s.bookmarks
            // the button works on either side; only the swipe-up is front-only (FR-SW-08, QA Q09)
            RoundButton(if (saved) "★" else "☆", stringResource(R.string.save), enabled = active, size = 48) { vm.bookmark() }
        }

        sheetCard?.let { c -> MeaningSheet(c, lang, onPlay = { k -> vm.play(c.id, k) }, onDismiss = { sheetCard = null }) }
    }
}

@Composable
private fun TopCard(
    card: Card, ui: StudyUi, images: ImageLoader, lang: String, fly: FlyRequest?, onFlyConsumed: () -> Unit,
    question: com.signswipe.korean.domain.session.Question?, content: com.signswipe.korean.domain.model.Content, onAnswer: (String) -> Unit,
    onKnow: () -> Unit, onDont: () -> Unit, onBookmark: () -> Unit, onTap: () -> Unit, onPeek: () -> Unit,
    onNext: () -> Unit, onPlay: (AudioKind) -> Unit, onReport: () -> Unit,
) {
    val s = ui.session
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val density = LocalDensity.current
    val bmp = rememberSignBitmap(images, card)
    val rotation by animateFloatAsState(if (ui.showBack) 180f else 0f, tween(450), label = "flip")
    val knowLabel = stringResource(R.string.know)
    val dontLabel = stringResource(R.string.dont_know)
    val peekLabel = stringResource(R.string.show_meaning_a11y)
    val saveLabel = stringResource(R.string.save)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = with(density) { maxWidth.toPx() }
        suspend fun flyOut(dir: Fly) {
            val tx = if (dir == Fly.RIGHT) w * 1.6f else -w * 1.6f
            offset.animateTo(Offset(tx, with(density) { 40.dp.toPx() }), tween(420))
        }
        suspend fun springBack() = offset.animateTo(Offset.Zero, spring(dampingRatio = 0.7f))

        fun judge(dir: Fly) {
            scope.launch {
                if (dir == Fly.RIGHT) {
                    if (s.awaiting) { flyOut(dir); onNext() } else { flyOut(dir); onKnow() }
                } else {
                    if (s.awaiting || s.flipped) { flyOut(dir); onDont() } else { springBack(); onDont() }
                }
            }
        }
        LaunchedEffect(fly) { fly?.takeIf { it.cardId == card.id }?.let { onFlyConsumed(); judge(it.dir) } }

        val dx = offset.value.x
        val dy = offset.value.y
        Box(
            Modifier.fillMaxSize()
                // outside the flip layer: inside it, rotationY = 180 mirrors x and the back swipes backwards
                .pointerInput(card.id, s.awaiting, s.flipped, question) {
                    if (question != null && !s.awaiting) return@pointerInput // questions are answered by tapping, not swiping
                    val tracker = VelocityTracker()
                    var acc = Offset.Zero // read synchronously: offset.value may lag behind a fast fling
                    detectDragGestures(
                        onDragStart = { tracker.resetTracking(); acc = offset.value },
                        onDrag = { change, drag ->
                            change.consume()
                            acc += drag
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val target = acc
                            scope.launch { offset.snapTo(target) }
                        },
                        onDragEnd = {
                            val v = tracker.calculateVelocity()
                            val o = acc
                            val thirty = 30.dp.toPx()
                            val fast = 800.dp.toPx()
                            when {
                                // FR-SW-03: past 30% of the width, or a quick flick
                                abs(o.x) > w * 0.3f || (abs(v.x) > fast && abs(o.x) > thirty) -> judge(if (o.x > 0) Fly.RIGHT else Fly.LEFT)
                                // FR-SW-08: up 140 or more, mostly vertical, front only
                                -o.y >= 140.dp.toPx() && abs(o.y) >= 1.3f * abs(o.x) && !s.flipped -> { onBookmark(); scope.launch { springBack() } }
                                else -> scope.launch { springBack() }
                            }
                        },
                        onDragCancel = { scope.launch { springBack() } },
                    )
                }
                .offset { IntOffset(dx.roundToInt(), dy.roundToInt()) }
                .graphicsLayer {
                    rotationZ = (dx / w) * 12f
                    rotationY = rotation
                    cameraDistance = 14f * density.density
                }
                .shadow(10.dp, RoundedCornerShape(Radius.large))
                .clip(RoundedCornerShape(Radius.large))
                .background(Palette.surface)
                .semantics {
                    contentDescription = card.ko
                    customActions = listOf(
                        CustomAccessibilityAction(knowLabel) { judge(Fly.RIGHT); true },
                        CustomAccessibilityAction(dontLabel) { judge(Fly.LEFT); true },
                        CustomAccessibilityAction(peekLabel) { onPeek(); true },
                        CustomAccessibilityAction(saveLabel) { onBookmark(); true },
                    )
                },
        ) {
            if (rotation <= 90f) {
                if (question != null) QuestionFace(question, content, images, lang, enabled = !s.awaiting, onPick = onAnswer)
                else CardFront(card, bmp, ui, onTap, onPeek)
            } else {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) {
                    CardBack(card, bmp, lang, awaiting = s.awaiting, onTap = onTap, onNext = { judge(Fly.LEFT) }, onPlay = onPlay, onReport = onReport)
                }
            }
            // drag stamps (text and symbol, never colour alone)
            val p = (abs(dx) / (w * 0.3f)).coerceIn(0f, 1f)
            // on the back the stamps counter-rotate like the back itself, or they read mirrored
            Box(Modifier.fillMaxSize().graphicsLayer { rotationY = if (rotation > 90f) 180f else 0f }) {
                if (dx > 8) Stamp("✓ ${knowLabel.uppercase()}", Palette.know, p, Alignment.TopStart)
                if (dx < -8) Stamp("✕ ${dontLabel.uppercase()}", Palette.dontFill, p, Alignment.TopEnd)
                if (dy < -8 && abs(dy) > abs(dx)) Stamp("☆ ${saveLabel.uppercase()}", Palette.accent, (-dy / with(density) { 140.dp.toPx() }).coerceIn(0f, 1f), Alignment.BottomCenter)
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.Stamp(text: String, color: Color, alpha: Float, align: Alignment) {
    Text(
        text, color = color, fontWeight = FontWeight.Bold, fontSize = 20.sp,
        modifier = Modifier.align(align).padding(24.dp).graphicsLayer { this.alpha = alpha }
            .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun CardFront(card: Card, bmp: androidx.compose.ui.graphics.ImageBitmap?, ui: StudyUi, onTap: () -> Unit, onPeek: () -> Unit) {
    Box(Modifier.fillMaxSize().clickable(onClick = onTap)) {
        SignPhoto(card, bmp, PhotoFrame.Front, Modifier.fillMaxSize())
        if (ui.session.isRedo) {
            Text(
                stringResource(R.string.review_tag), color = Palette.onPhotoTag, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.TopStart).padding(14.dp).background(Color.White.copy(alpha = .9f), RoundedCornerShape(99.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        val a11y = stringResource(R.string.show_meaning_a11y)
        Button(
            onClick = onPeek,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp).semantics { contentDescription = a11y },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Palette.accent),
            shape = RoundedCornerShape(99.dp),
        ) { Text(stringResource(R.string.show_meaning), fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun CardBack(
    card: Card, bmp: androidx.compose.ui.graphics.ImageBitmap?, lang: String, awaiting: Boolean,
    onTap: () -> Unit, onNext: () -> Unit, onPlay: (AudioKind) -> Unit, onReport: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        SignPhoto(card, bmp, PhotoFrame.Crop(2.0), Modifier.fillMaxWidth().aspectRatio(2f).clickable(onClick = onTap))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp)) {
            MeaningBlock(card, lang, onPlay)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val credit = if (card.credit.isPrivate) stringResource(R.string.photo_private)
                else stringResource(R.string.photo_credit, card.credit.author ?: "", card.credit.license ?: "")
                Text(credit, color = Palette.ink3, fontSize = 11.sp, modifier = Modifier.weight(1f))
                // hidden until a report address is decided (FR-RP-01, QA Q04)
                if (BuildConfig.REPORT_EMAIL.isNotBlank()) {
                    TextButton(onClick = onReport) { Text("⚑ " + stringResource(R.string.report), fontSize = 12.sp, color = Palette.ink3) }
                }
            }
        }
        if (awaiting) {
            Button(
                onClick = onNext, modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.accent, contentColor = Color.White), shape = RoundedCornerShape(Radius.medium),
            ) { Text(stringResource(R.string.next), fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** word, romanization, meaning, the whole sign (D-26), example and tip; shared by the card back and the meaning sheet */
@Composable
fun MeaningBlock(card: Card, lang: String, onPlay: (AudioKind) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(card.ko, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
            Text(card.pronunciation(lang), fontSize = 15.sp, color = Palette.ink3)
        }
        RoundButton("🔊", stringResource(R.string.play_word), size = 44, color = Palette.accentText) { onPlay(AudioKind.WORD) }
    }
    Spacer(Modifier.height(8.dp))
    Text(card.meaning.get(lang) ?: "", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Palette.ink)
    card.sign?.let { sign ->
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().background(Palette.accentSoft, RoundedCornerShape(14.dp)).padding(12.dp)) {
            Text(stringResource(R.string.on_this_sign), fontSize = 11.sp, color = Palette.ink3, fontWeight = FontWeight.SemiBold)
            Text(sign.ko, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Palette.ink)
            Text(sign.pronunciation(lang), fontSize = 12.sp, color = Palette.ink3)
            Text(sign.meaning.get(lang) ?: "", fontSize = 14.sp, color = Palette.ink2)
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.Top) {
        RoundButton("🔊", stringResource(R.string.play_example), size = 34, color = Palette.ink2) { onPlay(AudioKind.EXAMPLE) }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(card.exampleKo, fontSize = 15.sp, color = Palette.ink)
            Text(card.example.get(lang) ?: "", fontSize = 13.sp, color = Palette.ink2)
        }
    }
    card.tip?.get(lang)?.let {
        Spacer(Modifier.height(10.dp))
        Text(it, fontSize = 13.sp, color = Palette.ink2, lineHeight = 19.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MeaningSheet(card: Card, lang: String, onPlay: (AudioKind) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Palette.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
            MeaningBlock(card, lang, onPlay)
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.sheet_note), fontSize = 12.sp, color = Palette.ink3)
        }
    }
}

@Composable
private fun RedoPrompt(count: Int, onStart: () -> Unit, onLater: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.redo_badge), color = Palette.accentText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.redo_title, count), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Palette.ink)
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.redo_body), color = Palette.ink2, fontSize = 15.sp)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(Radius.medium),
            colors = ButtonDefaults.buttonColors(containerColor = Palette.accent, contentColor = Color.White)) { Text(stringResource(R.string.redo_start), fontWeight = FontWeight.SemiBold) }
        TextButton(onClick = onLater) { Text(stringResource(R.string.redo_later), color = Palette.ink3) }
    }
}

@Composable
fun RoundButton(symbol: String, label: String, enabled: Boolean = true, size: Int = 40, color: Color = Palette.ink, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).shadow(if (size >= 56) 6.dp else 2.dp, CircleShape).clip(CircleShape).background(Palette.control)
            .clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = if (enabled) color else Palette.ink3.copy(alpha = .5f), fontSize = (size * 0.42f).sp, fontWeight = FontWeight.Bold)
    }
}
