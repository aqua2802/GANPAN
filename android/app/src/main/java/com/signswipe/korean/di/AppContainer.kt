package com.signswipe.korean.di

import android.content.Context
import com.signswipe.korean.data.content.AssetContentRepository
import com.signswipe.korean.domain.repository.ContentRepository

/** Builds the app's object graph by hand (constructor injection, DESIGN 1). Tests build their own fakes instead. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val contentRepository: ContentRepository by lazy { AssetContentRepository(appContext.assets) }
}
