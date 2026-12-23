package com.ivankovalskyi.tarai.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.TransformOrigin
import com.ivankovalskyi.tarai.feature.history.HistoryScreen
import com.ivankovalskyi.tarai.feature.history.SavedReadingScreen
import com.ivankovalskyi.tarai.feature.home.HomeScreen
import com.ivankovalskyi.tarai.feature.home.NewReadingScreen
import com.ivankovalskyi.tarai.feature.legal.LegalScreen
import com.ivankovalskyi.tarai.feature.onboarding.OnboardingScreen
import com.ivankovalskyi.tarai.feature.reading.ReadingScreen
import com.ivankovalskyi.tarai.feature.settings.SettingsScreen
import com.ivankovalskyi.tarai.ui.LocalContainer
import com.ivankovalskyi.tarai.ui.MagicEntrance
import com.ivankovalskyi.tarai.ui.TaroshiTheme

class MainActivity : ComponentActivity() {
    private val navigator: Navigator by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark, so the system bar icons are always light.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent { TaroshiTheme { Root(navigator) } }
    }
}

/** Shows onboarding on first launch, then the main app. */
@Composable
private fun Root(navigator: Navigator) {
    val appState = LocalContainer.current.appState
    Crossfade(appState.hasCompletedOnboarding, label = "onboarding") { completed ->
        if (completed) {
            Screens(navigator)
        } else {
            OnboardingScreen {
                // Straight into the first (free) reading.
                navigator.open(Screen.NewReading())
                appState.hasCompletedOnboarding = true
            }
        }
    }
}

@Composable
private fun Screens(navigator: Navigator) {
    // Keeps what was typed and scrolled on the screens below the current one.
    val savedStates = rememberSaveableStateHolder()
    val depths = remember { mutableMapOf<String, Int>() }
    BackHandler(enabled = navigator.canGoBack) { navigator.back() }
    AnimatedContent(
        targetState = navigator.current,
        contentKey = { it.id },
        transitionSpec = {
            // A screen that was closed is no longer in the stack, so its depth is remembered.
            val from = depths[initialState.id] ?: 0
            val to = navigator.depth(targetState)
            transition(initialState, targetState, forward = to > from).apply {
                // The deeper screen stays on top, both when it opens and when it closes.
                targetContentZIndex = to.toFloat()
            }
        },
        label = "screens",
    ) { screen ->
        remember(screen) { navigator.depth(screen).also { if (it >= 0) depths[screen.id] = it } }
        savedStates.SaveableStateProvider(screen.id) { ScreenContent(screen, navigator) }
    }
}

/** "New reading" grows out of the button on Home; everything else slides in from the side. */
private fun transition(from: Screen, to: Screen, forward: Boolean): ContentTransform {
    val button = TransformOrigin(0.5f, 0.88f)
    return when {
        forward && to is Screen.NewReading ->
            (scaleIn(tween(380), 0.3f, button) + fadeIn(tween(220))) togetherWith fadeOut(tween(380))
        !forward && from is Screen.NewReading ->
            fadeIn(tween(250)) togetherWith scaleOut(tween(320), 0.3f, button) + fadeOut(tween(260))
        forward ->
            (slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(260))) togetherWith fadeOut(tween(260))
        else ->
            fadeIn(tween(260)) togetherWith slideOutHorizontally(tween(300)) { it / 3 } + fadeOut(tween(240))
    }
}

@Composable
private fun ScreenContent(screen: Screen, navigator: Navigator) {
    // A tap during the closing animation must not close the screen below as well.
    val back = { if (navigator.current === screen) navigator.back() }
    val open = { next: Screen -> if (navigator.current === screen) navigator.open(next) }
    when (screen) {
        is Screen.Home -> HomeScreen(
            onNewReading = { open(Screen.NewReading()) },
            onHistory = { open(Screen.History()) },
            onSettings = { open(Screen.Settings()) },
        )
        is Screen.NewReading -> MagicEntrance {
            NewReadingScreen(back) { spread, question ->
                if (navigator.current === screen) navigator.openReading(spread, question)
            }
        }
        is Screen.Reading -> MagicEntrance {
            ReadingScreen(screen.controller, back, onDone = navigator::backToHome)
        }
        is Screen.History -> HistoryScreen(back) { open(Screen.Saved(it)) }
        is Screen.Saved -> MagicEntrance { SavedReadingScreen(screen.readingID, back) }
        is Screen.Settings -> SettingsScreen(back) { open(Screen.Legal(it)) }
        is Screen.Legal -> LegalScreen(screen.document, back)
    }
}
