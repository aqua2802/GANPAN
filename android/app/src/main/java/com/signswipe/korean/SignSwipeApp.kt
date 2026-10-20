package com.signswipe.korean

import android.app.Application
import com.signswipe.korean.di.AppContainer

class SignSwipeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
