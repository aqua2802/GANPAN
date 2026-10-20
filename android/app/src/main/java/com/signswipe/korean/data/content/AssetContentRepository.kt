package com.signswipe.korean.data.content

import android.content.res.AssetManager
import com.signswipe.korean.domain.model.Content
import com.signswipe.korean.domain.repository.ContentRepository

/** Reads content/cards.json and, in the coursework build, content-private/cards.json from the app's assets. */
class AssetContentRepository(private val assets: AssetManager) : ContentRepository {
    private val cached: Content by lazy {
        val files = ROOTS.mapNotNull { root ->
            val text = runCatching { assets.open("$root/cards.json").bufferedReader().use { it.readText() } }.getOrNull()
            text?.let { root to it }
        }
        ContentParser.parse(files)
    }

    override fun load(): Content = cached

    companion object {
        val ROOTS = listOf("content", "content-private")
    }
}
