package com.signswipe.korean.ui

import com.signswipe.korean.ui.home.searchKey
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchKeyTest {
    @Test fun hiraganaMatchesKatakana() { // QA Q32
        assertEquals(searchKey("トイレ"), searchKey("といれ"))
        assertEquals("ヤックク", searchKey("やっくく"))
    }

    @Test fun ignoresCaseSpacesAndHyphens() {
        assertEquals("hwajangsil", searchKey("Hwa-jang sil"))
        assertEquals("화장실", searchKey("화장 실"))
    }
}
