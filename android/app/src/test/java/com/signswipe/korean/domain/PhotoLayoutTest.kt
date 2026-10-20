package com.signswipe.korean.domain

import com.signswipe.korean.data.content.ContentParser
import com.signswipe.korean.domain.geometry.Box
import com.signswipe.korean.domain.geometry.PhotoLayout
import com.signswipe.korean.domain.model.Point
import com.signswipe.korean.domain.model.Quad
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PhotoLayoutTest {
    private val content = ContentParser.parse(
        listOf("content" to File("src/main/assets/content"), "content-private" to File("src/coursework/assets/content-private"))
            .filter { File(it.second, "cards.json").exists() }
            .map { it.first to File(it.second, "cards.json").readText() },
    )

    /** 3:4, a tall phone card (about 354 x 617 dp, the HTML stage) and a very tall phone */
    private val frames = listOf(PhotoLayout.FRAME_H_3_4, PhotoLayout.FRAME_W * 617 / 354, PhotoLayout.FRAME_W * 2.2)

    @Test fun everyHighlightStaysInsideTheFrontOfTheCard() { // the word is never cut off (FR-CB-04)
        for (c in content.cards) for (h in frames) {
            val p = PhotoLayout.place(c.image.width, c.image.height, c.image.quads, h)
            val frame = Box(0.0, 0.0, p.frameW, p.frameH)
            p.outlines.flatten().forEach { pt -> assertTrue("${c.id} frameH=$h $pt", frame.contains(pt, 0.5)) }
        }
    }

    @Test fun everyHighlightStaysInsideTheBackCrop() {
        for (c in content.cards) {
            val p = PhotoLayout.place(c.image.width, c.image.height, c.image.quads)
            val v = PhotoLayout.crop(p, 2.0)
            p.outlines.flatten().forEach { pt -> assertTrue("${c.id} $pt", v.box.contains(pt, 0.5)) }
        }
    }

    @Test fun aWordHuggingTheEdgeGetsABlurredBackdrop() {
        val edge = Quad(listOf(Point(0.0, 0.40), Point(0.08, 0.40), Point(0.08, 0.45), Point(0.0, 0.45)))
        assertNotNull(PhotoLayout.place(1080, 810, listOf(edge)).backdrop)
        val middle = Quad(listOf(Point(0.45, 0.45), Point(0.55, 0.45), Point(0.55, 0.5), Point(0.45, 0.5)))
        assertNull(PhotoLayout.place(1080, 810, listOf(middle)).backdrop)
    }

    @Test fun growMovesCornersOutward() {
        val g = PhotoLayout.grow(listOf(Point(0.0, 0.0), Point(10.0, 0.0), Point(10.0, 10.0), Point(0.0, 10.0)), 2.0)
        assertTrue(g[0].x < 0 && g[0].y < 0 && g[2].x > 10 && g[2].y > 10)
    }
}
