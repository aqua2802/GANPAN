package com.signswipe.korean.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.signswipe.korean.ui.theme.AppColors
import com.signswipe.korean.ui.theme.DarkColors
import com.signswipe.korean.ui.theme.LightColors
import com.signswipe.korean.ui.theme.Palette
import org.junit.Assert.assertTrue
import org.junit.Test

/** D-43: text stays at 4.5:1 or better on every ground, in both screen modes. */
class ThemeContrastTest {
    private fun contrast(a: Color, b: Color): Double {
        val x = a.luminance().toDouble()
        val y = b.luminance().toDouble()
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    private fun check(mode: String, c: AppColors) {
        val text = mapOf("ink" to c.ink, "ink2" to c.ink2, "ink3" to c.ink3, "accentText" to c.accentText, "accent2" to c.accent2, "dont" to c.dont)
        val grounds = mapOf("bg" to c.bg, "surface" to c.surface, "sunken" to c.sunken, "accentSoft" to c.accentSoft, "control" to c.control)
        text.forEach { (t, tc) ->
            grounds.forEach { (g, gc) ->
                val r = contrast(tc, gc)
                assertTrue("$mode $t on $g is $r", r >= 4.5)
            }
        }
    }

    @Test fun darkTextReads() = check("dark", DarkColors)

    @Test fun lightTextReads() = check("light", LightColors)

    @Test fun fillsCarryWhiteText() {
        assertTrue(contrast(Color.White, Palette.accent) >= 4.5)
        assertTrue(contrast(Color.White, Palette.know) >= 4.5)
        assertTrue(contrast(Color.White, Palette.dontFill) >= 4.5)
    }

    @Test fun photoTagsRead() {
        val tag = Color.White.copy(alpha = 0.9f).compositeOverBlack()
        assertTrue(contrast(Palette.onPhotoTag, tag) >= 4.5)
        // the swipe stamps are 20sp bold: large text, where 3:1 is the bar
        assertTrue(contrast(Palette.know, tag) >= 3.0)
        assertTrue(contrast(Palette.dontFill, tag) >= 3.0)
    }

    /** the worst case for a 90% white tag: the photo under it is black */
    private fun Color.compositeOverBlack() = Color(red * alpha, green * alpha, blue * alpha)
}
