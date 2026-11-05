package com.signswipe.korean.domain.geometry

import com.signswipe.korean.domain.model.Point
import com.signswipe.korean.domain.model.Quad
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class Box(val x: Double, val y: Double, val w: Double, val h: Double) {
    val right get() = x + w
    val bottom get() = y + h
    fun contains(p: Point, eps: Double = 1e-6) = p.x >= x - eps && p.y >= y - eps && p.x <= right + eps && p.y <= bottom + eps
}

/**
 * Where to draw a photo inside a frame of [frameW] x [frameH] units so the highlighted word is never cut off.
 * Ported from the HTML prototype's photoLayout()/growQuad() (SRS FR-CB-04).
 */
data class Placement(
    val frameW: Double,
    val frameH: Double,
    val image: Box,
    /** a blurred, dimmed copy that fills the frame when the photo had to be shrunk or re-centred */
    val backdrop: Box?,
    /** highlight corners in frame units, already grown outward by the padding */
    val outlines: List<List<Point>>,
) {
    val outlineBounds: Box
        get() {
            val pts = outlines.flatten()
            val x0 = pts.minOf { it.x }; val x1 = pts.maxOf { it.x }
            val y0 = pts.minOf { it.y }; val y1 = pts.maxOf { it.y }
            return Box(x0, y0, x1 - x0, y1 - y0)
        }
}

/** A part of the frame to show (the back of the card shows a crop around the word), and how much to thin the lines. */
data class Viewport(val box: Box, val strokeScale: Double)

object PhotoLayout {
    const val FRAME_W = 810.0
    const val FRAME_H_3_4 = 1080.0
    const val MARK_PAD = 10.0
    const val MARK_INNER = 4.0
    const val MARK_WHITE = 8.0
    private const val EDGE = 24.0

    fun frameHeightFor(aspectWOverH: Double) = FRAME_W / aspectWOverH

    fun place(photoW: Int, photoH: Int, quads: List<Quad>, frameH: Double = FRAME_H_3_4): Placement {
        val fw = FRAME_W
        val sw = photoW.toDouble(); val sh = photoH.toDouble()
        val all = quads.flatMap { q -> q.corners.map { Point(it.x * sw, it.y * sh) } }
        val x0 = all.minOf { it.x }; val x1 = all.maxOf { it.x }
        val y0 = all.minOf { it.y }; val y1 = all.maxOf { it.y }
        val cover = max(fw / sw, frameH / sh)
        val m = EDGE + MARK_PAD
        val sc = minOf(cover, (fw - 2 * m) / max(1.0, x1 - x0), (frameH - 2 * m) / max(1.0, y1 - y0))
        val cx = (x0 + x1) / 2; val cy = (y0 + y1) / 2
        fun place(s: Double, len: Double, c: Double, box: Double) =
            if (len * s >= box) max(box - len * s, min(0.0, box / 2 - c * s)) else (box - len * s) / 2
        var ix = place(sc, sw, cx, fw)
        var iy = place(sc, sh, cy, frameH)
        var zoomed = sc < cover - 1e-6
        val bx0 = ix + x0 * sc - MARK_PAD; val bx1 = ix + x1 * sc + MARK_PAD
        val by0 = iy + y0 * sc - MARK_PAD; val by1 = iy + y1 * sc + MARK_PAD
        if (bx0 < 0 || bx1 > fw || by0 < 0 || by1 > frameH) {
            ix = fw / 2 - cx * sc; iy = frameH / 2 - cy * sc; zoomed = true
        }
        val outlines = quads.map { q -> grow(q.corners.map { Point(ix + it.x * sw * sc, iy + it.y * sh * sc) }, MARK_PAD) }
        val backdrop = if (zoomed) Box(place(cover, sw, cx, fw), place(cover, sh, cy, frameH), sw * cover, sh * cover) else null
        return Placement(fw, frameH, Box(ix, iy, sw * sc, sh * sc), backdrop, outlines)
    }

    /** moves every corner away from the centre by [pad] so the line never touches the letters */
    fun grow(q: List<Point>, pad: Double): List<Point> {
        val cx = q.sumOf { it.x } / q.size; val cy = q.sumOf { it.y } / q.size
        return q.map {
            val dx = it.x - cx; val dy = it.y - cy
            val d = hypot(dx, dy).takeIf { v -> v > 0 } ?: 1.0
            Point(it.x + dx / d * pad, it.y + dy / d * pad)
        }
    }

    /** the HTML cropSvg(): a [aspectWOverH] window around the word, kept inside the frame when it fits */
    fun crop(p: Placement, aspectWOverH: Double): Viewport {
        val b = p.outlineBounds
        val cx = b.x + b.w / 2; val cy = b.y + b.h / 2
        val ch = maxOf(b.h + 80, (b.w + 80) / aspectWOverH, min(p.frameH, (b.w + 120) / aspectWOverH))
        val cw = ch * aspectWOverH
        var x0 = cx - cw / 2; var y0 = cy - ch / 2
        if (cw <= p.frameW) x0 = x0.coerceIn(0.0, p.frameW - cw)
        if (ch <= p.frameH) y0 = y0.coerceIn(0.0, p.frameH - ch)
        return Viewport(Box(x0, y0, cw, ch), max(0.5, cw / p.frameW))
    }
}
