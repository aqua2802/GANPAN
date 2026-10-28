package com.signswipe.korean.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.signswipe.korean.data.media.ImageLoader
import com.signswipe.korean.domain.geometry.Box as GBox
import com.signswipe.korean.domain.geometry.PhotoLayout
import com.signswipe.korean.domain.geometry.Placement
import com.signswipe.korean.domain.model.Card
import com.signswipe.korean.ui.theme.Palette
import kotlin.math.roundToInt

sealed interface PhotoFrame {
    /** the whole card front, laid out for the frame's real aspect ratio */
    data object Front : PhotoFrame
    /** a window of the given width/height ratio around the word (card back, thumbnails) */
    data class Crop(val aspect: Double) : PhotoFrame
}

@Composable
fun rememberSignBitmap(loader: ImageLoader, card: Card): ImageBitmap? {
    // keyed by card: a slot that is reused for another card (the card behind the top one) must not keep the old photo (QA Q33)
    val state = remember(card.id) { mutableStateOf(loader.cached(card)?.asImageBitmap()) }
    LaunchedEffect(card.id) { if (state.value == null) state.value = loader.load(card)?.asImageBitmap() }
    return state.value
}

@Composable
fun Preload(loader: ImageLoader, card: Card?) {
    LaunchedEffect(card?.id) { card?.let { loader.load(it) } }
}

/** Draws the sign photo with the target word's outline: thin blue line, thin white outer line, nothing inside (FR-CB-04). */
@Composable
fun SignPhoto(card: Card, bitmap: ImageBitmap?, frame: PhotoFrame, modifier: Modifier = Modifier, maskWord: Boolean = false) {
    BoxWithConstraints(modifier.clipToBounds().background(Palette.signBackdrop)) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        if (wPx <= 0f || hPx <= 0f) return@BoxWithConstraints
        val (placement, view, strokeScale) = remember(card.id, wPx, hPx, frame) {
            when (frame) {
                PhotoFrame.Front -> {
                    val fh = PhotoLayout.FRAME_W * hPx / wPx
                    val p = PhotoLayout.place(card.image.width, card.image.height, card.image.quads, fh)
                    Triple(p, GBox(0.0, 0.0, p.frameW, p.frameH), 1.0)
                }
                is PhotoFrame.Crop -> {
                    val p = PhotoLayout.place(card.image.width, card.image.height, card.image.quads)
                    val v = PhotoLayout.crop(p, frame.aspect)
                    Triple(p, v.box, v.strokeScale)
                }
            }
        }
        val scale = (wPx / view.w).toFloat()
        if (bitmap != null && placement.backdrop != null) {
            Canvas(Modifier.fillMaxSize().blur(14.dp)) { drawPhoto(bitmap, placement.backdrop, view, scale) }
            Box(Modifier.fillMaxSize().background(Color(0x7308142F)))
        }
        Canvas(Modifier.fillMaxSize()) {
            if (bitmap != null) drawPhoto(bitmap, placement.image, view, scale)
            if (maskWord) drawMask(placement, view, scale)
            drawOutlines(placement, view, scale, strokeScale)
        }
    }
}

private fun DrawScope.drawPhoto(bitmap: ImageBitmap, box: GBox, view: GBox, scale: Float) {
    val x = ((box.x - view.x) * scale).toFloat()
    val y = ((box.y - view.y) * scale).toFloat()
    drawImage(
        image = bitmap,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(bitmap.width, bitmap.height),
        dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
        dstSize = IntSize((box.w * scale).roundToInt().coerceAtLeast(1), (box.h * scale).roundToInt().coerceAtLeast(1)),
    )
}

/** level 3 hides the target word (FR-LV-03): fill its outline so only the place of the word shows */
private fun DrawScope.drawMask(p: Placement, view: GBox, scale: Float) {
    for (q in p.outlines) {
        val path = Path().apply {
            q.forEachIndexed { i, pt ->
                val x = ((pt.x - view.x) * scale).toFloat(); val y = ((pt.y - view.y) * scale).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(path, Palette.sunken)
    }
}

private fun DrawScope.drawOutlines(p: Placement, view: GBox, scale: Float, strokeScale: Double) {
    for (q in p.outlines) {
        val path = Path().apply {
            q.forEachIndexed { i, pt ->
                val o = Offset(((pt.x - view.x) * scale).toFloat(), ((pt.y - view.y) * scale).toFloat())
                if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
            }
            close()
        }
        val k = (scale * strokeScale).toFloat()
        drawPath(path, Color.White, style = Stroke(width = (PhotoLayout.MARK_WHITE * k).toFloat(), join = StrokeJoin.Round))
        drawPath(path, Palette.highlightBlue, style = Stroke(width = (PhotoLayout.MARK_BLUE * k).toFloat(), join = StrokeJoin.Round))
    }
}

@Suppress("unused")
private fun Bitmap.ratio() = width.toFloat() / height
