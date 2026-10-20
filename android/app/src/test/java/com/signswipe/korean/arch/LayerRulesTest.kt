package com.signswipe.korean.arch

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** domain must stay pure Kotlin so every learning rule can be tested on the JVM (DESIGN 4). */
class LayerRulesTest {
    @Test fun domainDoesNotImportAndroid() {
        val bad = File("src/main/java/com/signswipe/korean/domain").walkTopDown()
            .filter { it.extension == "kt" }
            .filter { f -> f.readLines().any { it.startsWith("import android") || it.startsWith("import androidx") } }
            .map { it.name }.toList()
        assertTrue("android imports in domain: $bad", bad.isEmpty())
    }

    /** every visible text comes from string resources so languages can be added without code changes (NFR-10, D-37) */
    @Test fun uiHasNoHardcodedText() {
        val literal = Regex("""\bText\(\s*"[^"]*[A-Za-z]{2,}""")
        val bad = File("src/main/java/com/signswipe/korean/ui").walkTopDown()
            .filter { it.extension == "kt" }
            .flatMap { f -> f.readLines().mapIndexedNotNull { i, line -> if (literal.containsMatchIn(line)) "${f.name}:${i + 1}" else null } }
            .toList()
        assertTrue("hardcoded UI text: $bad", bad.isEmpty())
    }

    @Test fun domainDoesNotDependOnDataOrUi() {
        val bad = File("src/main/java/com/signswipe/korean/domain").walkTopDown()
            .filter { it.extension == "kt" }
            .filter { f -> f.readLines().any { it.startsWith("import com.signswipe.korean.data") || it.startsWith("import com.signswipe.korean.ui") } }
            .map { it.name }.toList()
        assertTrue("domain depends on outer layers: $bad", bad.isEmpty())
    }
}
