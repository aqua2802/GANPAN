package com.signswipe.korean

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SignSwipeApp).container
        setContent {
            SignSwipeTheme {
                var onboarded by remember { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(Unit) { onboarded = container.settingsRepository.observe().first().onboarded }
                val ob = onboarded
                if (ob == null) Box(Modifier.fillMaxSize().background(Palette.bg))
                else AppNav(container, startOnboarding = !ob)
            }
        }
    }
}
