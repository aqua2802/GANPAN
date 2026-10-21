package com.signswipe.korean.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** D-39: every UI string has a Japanese version, except the Korean labels that are part of the learning. */
class JapaneseStringsTest {
    private fun names(file: String) =
        Regex("""<(?:string|plurals) name="([^"]+)"""").findAll(File(file).readText()).map { it.groupValues[1] }.toSet()

    /** kept in Korean (or language-neutral) on purpose, so values/strings.xml serves every language */
    private val shared = setOf(
        "app_name", "app_short", "show_meaning", "review_tag", "progress_count", "progress_count_review",
        "chip_show_meaning", "redo_title", "essential_progress",
    )

    @Test fun japaneseCoversEveryString() {
        val en = names("src/main/res/values/strings.xml")
        val ja = names("src/main/res/values-ja/strings.xml")
        assertEquals("missing in values-ja", emptySet<String>(), en - shared - ja)
        assertEquals("unknown in values-ja", emptySet<String>(), ja - en)
    }

    @Test fun placeholdersMatch() {
        fun args(file: String) = Regex("""<string name="([^"]+)">(.*?)</string>""").findAll(File(file).readText())
            .associate { it.groupValues[1] to Regex("""%\d\$[ds]""").findAll(it.groupValues[2]).map { m -> m.value }.toSet() }
        val en = args("src/main/res/values/strings.xml")
        args("src/main/res/values-ja/strings.xml").forEach { (k, v) -> assertEquals(k, en[k], v) }
    }
}
