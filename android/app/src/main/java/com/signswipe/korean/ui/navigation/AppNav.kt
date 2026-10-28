package com.signswipe.korean.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.signswipe.korean.di.AppContainer
import com.signswipe.korean.ui.SessionRequest
import com.signswipe.korean.ui.home.HomeScreen
import com.signswipe.korean.ui.home.HomeViewModel
import com.signswipe.korean.ui.onboarding.OnboardingScreen
import com.signswipe.korean.ui.onboarding.OnboardingViewModel
import com.signswipe.korean.ui.saved.SavedScreen
import com.signswipe.korean.ui.saved.SavedViewModel
import com.signswipe.korean.ui.settings.SettingsScreen
import com.signswipe.korean.ui.settings.SettingsViewModel
import com.signswipe.korean.ui.sheets.ReportSheetHost
import com.signswipe.korean.ui.study.StudyExit
import com.signswipe.korean.ui.study.StudyScreen
import com.signswipe.korean.ui.study.StudyViewModel
import com.signswipe.korean.ui.summary.SummaryScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val STUDY = "study"
    const val SUMMARY = "summary"
    const val SAVED = "saved"
    const val SETTINGS = "settings"
}

@Composable
fun AppNav(c: AppContainer, startOnboarding: Boolean) {
    val nav = rememberNavController()
    val content = c.contentRepository.load()
    val lang by c.languageFlow.collectAsState(initial = "en")
    val scope = rememberCoroutineScope()
    /** [fromSummary]: drop the finished summary so Back can never show it again (QA Q01) */
    fun startStudy(req: SessionRequest, fromSummary: Boolean = false) {
        c.sessionHub.request = req
        nav.navigate(Routes.STUDY) {
            launchSingleTop = true
            if (fromSummary) popUpTo(Routes.HOME)
        }
    }
    ReportSheetHost(c) { openReport ->
        NavHost(nav, startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.HOME) {
            composable(Routes.ONBOARDING) {
                val vm: OnboardingViewModel = viewModel(factory = viewModelFactory { initializer { OnboardingViewModel(content, c.learningRepository, c.settingsRepository, c.clock) } })
                OnboardingScreen(vm, c.imageLoader) {
                    nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                }
            }
            composable(Routes.HOME) {
                val vm: HomeViewModel = viewModel(factory = viewModelFactory { initializer { HomeViewModel(content, c.learningRepository, c.settingsRepository, c.clock) } })
                HomeScreen(
                    vm, c.imageLoader, lang,
                    onStart = { startStudy(SessionRequest()) },
                    onStartCards = { req -> startStudy(req) },
                    onSaved = { nav.navigate(Routes.SAVED) },
                    onSettings = { nav.navigate(Routes.SETTINGS) },
                    onPlay = { card, kind -> c.audioPlayer.play(card, kind) },
                )
            }
            composable(Routes.STUDY) {
                val vm: StudyViewModel = viewModel(factory = viewModelFactory {
                    initializer { StudyViewModel(content, c.learningRepository, c.settingsRepository, c.clock, c.audioPlayer, c.sessionHub) }
                })
                val exit by vm.exit.collectAsState()
                LaunchedEffect(exit) {
                    when (exit) {
                        StudyExit.SUMMARY -> nav.navigate(Routes.SUMMARY) { popUpTo(Routes.HOME) }
                        StudyExit.HOME -> nav.popBackStack(Routes.HOME, inclusive = false)
                        StudyExit.NONE -> Unit
                    }
                }
                StudyScreen(vm, c.imageLoader, lang, content, onReport = openReport)
            }
            composable(Routes.SUMMARY) {
                SummaryScreen(
                    outcome = c.sessionHub.outcome, content = content, lang = lang,
                    hasMore = { c.hasMoreToStudy() },
                    onDone = { nav.popBackStack(Routes.HOME, inclusive = false) },
                    onMore = { startStudy(SessionRequest(extra = true), fromSummary = true) },
                    images = c.imageLoader,
                    onLevel = { to -> scope.launch { c.settingsRepository.update { it.copy(level = to) } } },
                    onDeclineLevel = { to -> scope.launch { c.settingsRepository.update { it.copy(declinedLevels = it.declinedLevels + to) } } },
                )
            }
            composable(Routes.SAVED) {
                val vm: SavedViewModel = viewModel(factory = viewModelFactory { initializer { SavedViewModel(content, c.learningRepository, c.clock) } })
                SavedScreen(vm, c.imageLoader, lang, onBack = { nav.popBackStack() }, onPractice = { req -> startStudy(req) }, onPlay = { card, kind -> c.audioPlayer.play(card, kind) })
            }
            composable(Routes.SETTINGS) {
                val vm: SettingsViewModel = viewModel(factory = viewModelFactory {
                    initializer { SettingsViewModel(content, c.learningRepository, c.settingsRepository, c.clock, c.reminders) }
                })
                SettingsScreen(vm, onBack = { nav.popBackStack() }, onDeleted = {
                    nav.navigate(Routes.ONBOARDING) { popUpTo(0) { inclusive = true } }
                })
            }
        }
    }
}
