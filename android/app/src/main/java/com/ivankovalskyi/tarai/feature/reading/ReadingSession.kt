package com.ivankovalskyi.tarai.feature.reading

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ivankovalskyi.tarai.domain.AppLanguage
import com.ivankovalskyi.tarai.domain.Deck
import com.ivankovalskyi.tarai.domain.DrawnCard
import com.ivankovalskyi.tarai.domain.Spread
import com.ivankovalskyi.tarai.service.InterpretationError
import com.ivankovalskyi.tarai.service.InterpretationException
import com.ivankovalskyi.tarai.service.InterpretationRequest
import com.ivankovalskyi.tarai.service.InterpretationService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * One reading from shuffle to finished interpretation.
 *
 * The AI request starts as soon as the cards are dealt, while the user is still turning them over,
 * and the text is held back until the last card is revealed. That hides most of the wait.
 */
class ReadingSession(
    val spread: Spread,
    val question: String,
    private val deck: Deck,
    private val scope: CoroutineScope,
    val drawn: List<DrawnCard> = deck.draw(spread.cardCount),
    revealed: Set<Int> = emptySet(),
    private val onPhaseChange: (Phase) -> Unit = {},
) {
    sealed interface Phase {
        data object Shuffling : Phase
        data object Revealing : Phase
        data object Interpreting : Phase
        data object Finished : Phase
        data class Failed(val error: InterpretationError) : Phase
    }

    var phase by mutableStateOf<Phase>(Phase.Shuffling)
        private set
    var revealed by mutableStateOf(revealed.filter { index -> drawn.any { it.positionIndex == index } }.toSet())
        private set

    /** Text received from the AI so far, shown only once every card is face up. */
    var bufferedText by mutableStateOf("")
        private set

    private var streamFinished = false
    private var error: InterpretationError? = null
    private var streamJob: Job? = null

    /**
     * Chunks that arrived since the screen was last updated. The server sends many tiny chunks;
     * publishing each one would redraw the screen dozens of times a second.
     */
    private val unpublishedText = StringBuilder()
    private var publishJob: Job? = null

    val allRevealed: Boolean get() = revealed.size == drawn.size

    /** What the reading screen shows under the cards. */
    val visibleInterpretation: String get() = if (allRevealed) bufferedText else ""

    fun card(drawnCard: DrawnCard) = deck.card(drawnCard.cardID)

    fun position(drawnCard: DrawnCard) = spread.positions.getOrNull(drawnCard.positionIndex)

    fun isRevealed(drawnCard: DrawnCard) = drawnCard.positionIndex in revealed

    /** Starts the AI request and ends the shuffle. */
    fun begin(service: InterpretationService, appUserID: String, language: AppLanguage) {
        if (streamJob != null) return
        moveTo(Phase.Revealing)
        updatePhaseAfterReveal()
        val request = InterpretationRequest.create(appUserID, question, spread, drawn, deck, language)
        streamJob = scope.launch {
            try {
                service.interpret(request).collect(::receive)
                finishStream()
            } catch (e: InterpretationException) {
                fail(e.error)
            }
        }
    }

    fun reveal(drawnCard: DrawnCard) {
        if (phase != Phase.Revealing && phase != Phase.Interpreting) return
        revealed = revealed + drawnCard.positionIndex
        updatePhaseAfterReveal()
    }

    fun revealAll() {
        revealed = drawn.map { it.positionIndex }.toSet()
        updatePhaseAfterReveal()
    }

    fun cancel() {
        streamJob?.cancel()
        publishJob?.cancel()
    }

    private fun receive(chunk: String) {
        unpublishedText.append(chunk)
        if (publishJob != null) return
        publishJob = scope.launch {
            delay(PUBLISH_INTERVAL)
            publishText()
        }
    }

    /** Moves the collected chunks into [bufferedText] in one update. */
    private fun publishText() {
        publishJob = null
        if (unpublishedText.isEmpty()) return
        bufferedText += unpublishedText
        unpublishedText.clear()
    }

    private fun finishStream() {
        publishJob?.cancel()
        publishText()
        streamFinished = true
        if (allRevealed) moveTo(Phase.Finished)
    }

    private fun fail(error: InterpretationError) {
        publishJob?.cancel()
        publishText()
        this.error = error
        if (allRevealed) moveTo(Phase.Failed(error))
    }

    private fun updatePhaseAfterReveal() {
        if (!allRevealed) return
        val error = error
        moveTo(
            when {
                error != null -> Phase.Failed(error)
                streamFinished -> Phase.Finished
                else -> Phase.Interpreting
            },
        )
    }

    private fun moveTo(newPhase: Phase) {
        if (phase == newPhase) return
        phase = newPhase
        onPhaseChange(newPhase)
    }

    companion object {
        val PUBLISH_INTERVAL = 120.milliseconds
    }
}
