package com.signswipe.korean.domain.repository

import com.signswipe.korean.domain.model.Content

interface ContentRepository {
    /** Loads all bundled content once. Throws if the content is broken (caught at start-up and by tests). */
    fun load(): Content
}
