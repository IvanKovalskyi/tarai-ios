package com.ivankovalskyi.tarai.feature.reading

import com.ivankovalskyi.tarai.app.AppContainer
import com.ivankovalskyi.tarai.data.PendingReading
import com.ivankovalskyi.tarai.data.SavedReading
import com.ivankovalskyi.tarai.domain.AppLanguage
import com.ivankovalskyi.tarai.domain.Spread
import com.ivankovalskyi.tarai.service.InterpretationError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * Runs one reading: deals the cards, counts the free reading, keeps the unfinished reading on the
 * phone and saves the finished one. Lives in the navigator, so it survives a configuration change.
 */
class ReadingController(
    private val app: AppContainer,
    private val scope: CoroutineScope,
    spread: Spread,
    question: String,
    private val language: AppLanguage,
    /** Set when an unfinished reading is put back after the app was closed. */
    private val resume: PendingReading? = null,
) {
    val session = if (resume == null) {
        ReadingSession(spread, question, app.deck, scope, onPhaseChange = ::handle)
    } else {
        ReadingSession(spread, question, app.deck, scope, resume.drawn, resume.revealed, ::handle)
    }

    private val appState = app.appState
    private var startJob: Job? = null

    fun start() {
        if (startJob != null) return
        startJob = scope.launch {
            if (resume != null) {
                // Back after the app was closed: same cards, no shuffle. The server recognises the
                // same request and doesn't count it again.
                begin()
                return@launch
            }
            app.sounds.playShuffle(appState.soundEnabled)
            delay(1600.milliseconds)
            // The cards are dealt and the request is sent: the free reading counts from here, as on
            // the server, and the reading is kept until it finishes.
            if (!app.purchases.isSubscribed) appState.hasUsedFreeReading = true
            appState.pendingReading = PendingReading(
                spreadID = session.spread.id,
                question = session.question,
                drawn = session.drawn,
                revealed = emptySet(),
                dealtAt = System.currentTimeMillis(),
            )
            begin()
        }
    }

    fun reveal(index: Int) {
        val drawn = session.drawn.firstOrNull { it.positionIndex == index } ?: return
        session.reveal(drawn)
        rememberRevealed()
    }

    fun revealAll() {
        session.revealAll()
        rememberRevealed()
    }

    /**
     * Leaving the screen ends the reading on purpose. A closed or killed app never gets here, so
     * that reading stays pending and is resumed on the next launch.
     */
    fun leave() {
        startJob?.cancel()
        session.cancel()
        appState.pendingReading = null
    }

    private fun begin() = session.begin(app.interpreter, app.purchases.appUserID, language)

    private fun rememberRevealed() {
        val pending = appState.pendingReading ?: return
        appState.pendingReading = pending.copy(revealed = session.revealed)
    }

    private fun handle(phase: ReadingSession.Phase) {
        when (phase) {
            ReadingSession.Phase.Finished -> {
                appState.pendingReading = null
                save()
            }
            ReadingSession.Phase.Failed(InterpretationError.SUBSCRIPTION_REQUIRED) -> {
                // The server is the source of truth: the free reading is gone.
                appState.hasUsedFreeReading = true
                appState.pendingReading = null
            }
            else -> {}
        }
    }

    private fun save() {
        val reading = SavedReading(
            question = session.question,
            spreadID = session.spread.id,
            cards = session.drawn,
            interpretation = session.bufferedText.trim(),
            languageCode = language.code,
        )
        app.scope.launch { app.history.insert(reading) }
    }
}
