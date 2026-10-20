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

    @Test fun domainDoesNotDependOnDataOrUi() {
        val bad = File("src/main/java/com/signswipe/korean/domain").walkTopDown()
            .filter { it.extension == "kt" }
            .filter { f -> f.readLines().any { it.startsWith("import com.signswipe.korean.data") || it.startsWith("import com.signswipe.korean.ui") } }
            .map { it.name }.toList()
        assertTrue("domain depends on outer layers: $bad", bad.isEmpty())
    }
}
