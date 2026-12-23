package com.ivankovalskyi.tarai.app

import android.app.Application
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.data.PendingReading
import com.ivankovalskyi.tarai.domain.AppLanguage
import com.ivankovalskyi.tarai.domain.Spread
import com.ivankovalskyi.tarai.feature.legal.LegalDocument
import com.ivankovalskyi.tarai.feature.reading.ReadingController
import java.util.UUID

/** The app's screens. The id tells two visits to the same screen apart. */
sealed class Screen {
    val id: String = UUID.randomUUID().toString()

    class Home : Screen()
    class NewReading : Screen()
    class Reading(val controller: ReadingController) : Screen()
    class History : Screen()
    class Saved(val readingID: String) : Screen()
    class Settings : Screen()
    class Legal(val document: LegalDocument) : Screen()
}

/**
 * The back stack. A ViewModel, so it survives configuration changes but not the end of the process:
 * a new process starts at Home, or in the reading that was left unfinished.
 */
class Navigator(application: Application) : AndroidViewModel(application) {
    private val container = application.container
    private val stack = mutableStateListOf<Screen>(Screen.Home())

    val current: Screen get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    init {
        if (container.appState.hasCompletedOnboarding) {
            val pending = container.appState.resumableReading()
            val spread = pending?.let { container.deck.spread(it.spreadID) }
            if (spread != null) {
                // The app was closed in the middle of a reading: open it where it was.
                openReading(spread, pending.question, pending)
            } else {
                container.appState.pendingReading = null
            }
        }
    }

    fun depth(screen: Screen): Int = stack.indexOf(screen)

    fun open(screen: Screen) {
        stack.add(screen)
    }

    fun openReading(spread: Spread, question: String, resume: PendingReading? = null) {
        val language = AppLanguage.from(getApplication<Application>().getString(R.string.language_code))
        open(Screen.Reading(ReadingController(container, viewModelScope, spread, question, language, resume)))
    }

    fun back() {
        if (canGoBack) leave(stack.removeAt(stack.lastIndex))
    }

    fun backToHome() {
        while (canGoBack) back()
    }

    private fun leave(screen: Screen) {
        if (screen is Screen.Reading) screen.controller.leave()
    }
}
