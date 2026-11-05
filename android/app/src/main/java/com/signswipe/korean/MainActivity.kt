package com.signswipe.korean

import android.content.Context
import android.content.res.Configuration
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
import com.signswipe.korean.ui.navigation.AppNav
import com.signswipe.korean.ui.theme.Palette
import com.signswipe.korean.ui.theme.SignSwipeTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale

class MainActivity : ComponentActivity() {
    /**
     * The screens exist in English and Japanese. When the phone's language is another one (Korean, say), Android
     * falls back to the English strings but keeps that language's plural rules and calendar, which gave
     * "1 cards" and a Korean date picker on an English screen (QA Q05). Use the first supported language
     * from the phone's list, or English, for the whole activity.
     */
    override fun attachBaseContext(newBase: Context) {
        val locales = newBase.resources.configuration.locales
        val first = locales[0]
        val supported = (0 until locales.size()).map { locales[it] }.firstOrNull { it.language in UI_LANGUAGES } ?: Locale.ENGLISH
        if (first.language == supported.language) return super.attachBaseContext(newBase)
        val config = Configuration(newBase.resources.configuration).apply { setLocale(supported) }
        super.attachBaseContext(newBase.createConfigurationContext(config))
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

/** languages with their own values-* strings; keep in step with res/xml/locales_config.xml */
private val UI_LANGUAGES = setOf("en", "ja")
