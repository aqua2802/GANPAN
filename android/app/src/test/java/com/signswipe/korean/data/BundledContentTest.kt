package com.signswipe.korean.data

import com.signswipe.korean.data.content.ContentParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks the real bundled content (both builds): fields, files and highlight coordinates. */
class BundledContentTest {
    private val assetDirs = listOf(
        "content" to File("src/main/assets/content"),
        "content-private" to File("src/coursework/assets/content-private"),
    ).filter { File(it.second, "cards.json").exists() }

    private val content = ContentParser.parse(assetDirs.map { (root, dir) -> root to File(dir, "cards.json").readText() })

    @Test fun sharedContentHasTheLicenseClearCards() {
        assertTrue(content.cards.count { !it.credit.isPrivate } >= 22)
    }

    @Test fun everyCardHasItsImageAndAudioFiles() {
        val dirs = assetDirs.toMap()
        for (c in content.cards) {
            val dir = dirs.getValue(c.assetRoot)
            assertTrue("image ${c.id}", File(dir, c.image.path).exists())
            assertTrue("word audio ${c.id}", File(dir, c.audioWord).exists())
            assertTrue("example audio ${c.id}", File(dir, c.audioExample).exists())
        }
    }

    @Test fun highlightCornersAreInsideThePhoto() {
        for (c in content.cards) for (q in c.image.quads) for (p in q.corners) {
            assertTrue("${c.id} $p", p.x in -0.001..1.001 && p.y in -0.001..1.001)
        }
    }

    @Test fun publicCardsCarryAuthorAndLicense() {
        content.cards.filter { !it.credit.isPrivate }.forEach {
            assertTrue(it.id, !it.credit.author.isNullOrBlank() && !it.credit.license.isNullOrBlank())
        }
    }

    @Test fun everyCardHasEnglishMeaningAndExample() {
        content.cards.forEach {
            assertTrue(it.id, !it.meaning.english.isNullOrBlank() && !it.example.english.isNullOrBlank())
        }
    }

    @Test fun languageFallsBackToEnglish() {
        val c = content.cards.first()
        assertEquals(c.meaning.english, c.meaning.get("ja"))
    }
}
