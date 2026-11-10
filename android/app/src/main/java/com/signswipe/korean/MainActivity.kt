package com.signswipe.korean

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.signswipe.korean.core.UiLocale
import com.signswipe.korean.ui.navigation.AppNav
import com.signswipe.korean.ui.theme.Palette
import com.signswipe.korean.ui.theme.SignSwipeTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    /** the screens use the language picked in the app, see [UiLocale] (QA Q05, D-47) */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(UiLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SignSwipeApp).container
        setContent {
            val dark by remember { container.settingsRepository.observe().map { it.darkTheme } }.collectAsState(initial = true)
            // status and navigation bar icons follow the app's mode, not the phone's
            LaunchedEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            // menus and settings switch with the language picked in the app, right away (D-47)
            val lang by remember { container.settingsRepository.observe().map { if (it.onboarded) it.contentLanguage else null } }.collectAsState(initial = null)
            LaunchedEffect(lang) { lang?.let { UiLocale.apply(this@MainActivity, it) } }
            SignSwipeTheme(dark) {
                var onboarded by remember { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(Unit) { onboarded = container.settingsRepository.observe().first().onboarded }
                val ob = onboarded
                if (ob == null) Box(Modifier.fillMaxSize().background(Palette.bg))
                else AppNav(container, startOnboarding = !ob)
            }
        }
    }
}
