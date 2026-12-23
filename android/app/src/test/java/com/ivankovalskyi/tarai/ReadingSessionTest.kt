package com.ivankovalskyi.tarai

import com.ivankovalskyi.tarai.domain.AppLanguage
import com.ivankovalskyi.tarai.feature.reading.ReadingSession
import com.ivankovalskyi.tarai.feature.reading.ReadingSession.Phase
import com.ivankovalskyi.tarai.service.DemoInterpretationService
import com.ivankovalskyi.tarai.service.InterpretationError
import com.ivankovalskyi.tarai.service.InterpretationException
import com.ivankovalskyi.tarai.service.InterpretationRequest
import com.ivankovalskyi.tarai.service.InterpretationService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class StubInterpreter(
    private val chunks: List<String> = listOf("The cards ", "say hello."),
    private val error: InterpretationError? = null,
) : InterpretationService {
    override fun interpret(request: InterpretationRequest): Flow<String> = flow {
        chunks.forEach { emit(it) }
        error?.let { throw InterpretationException(it) }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingSessionTest {
    private val three = testDeck.spread("three")!!

    private fun TestScope.session(phases: MutableList<Phase> = mutableListOf()) =
        ReadingSession(three, "", testDeck, this, onPhaseChange = { phases.add(it) })

    @Test
    fun textIsHeldBackUntilTheLastCard() = runTest {
        val phases = mutableListOf<Phase>()
        val session = session(phases)
        session.begin(StubInterpreter(), "user", AppLanguage.EN)
        advanceUntilIdle()
        assertEquals(Phase.Revealing, session.phase)

        session.reveal(session.drawn[0])
        session.reveal(session.drawn[1])
        assertEquals("", session.visibleInterpretation)

        session.reveal(session.drawn[2])
        assertEquals("The cards say hello.", session.visibleInterpretation)
        assertEquals(listOf(Phase.Revealing, Phase.Finished), phases)
    }

    @Test
    fun errorShowsAfterReveal() = runTest {
        val session = session()
        session.begin(StubInterpreter(emptyList(), InterpretationError.SUBSCRIPTION_REQUIRED), "user", AppLanguage.EN)
        advanceUntilIdle()
        assertEquals(Phase.Revealing, session.phase)
        session.revealAll()
        assertEquals(Phase.Failed(InterpretationError.SUBSCRIPTION_REQUIRED), session.phase)
    }

    @Test
    fun cardsCannotBeTurnedDuringTheShuffle() = runTest {
        val session = session()
        session.reveal(session.drawn[0])
        assertTrue(session.revealed.isEmpty())
    }

    @Test
    fun serverPayloadStaysEnglishAndHasNoLocalFields() {
        val drawn = testDeck.draw(3)
        val request = InterpretationRequest.create("u", "  Love?  ", three, drawn, testDeck, AppLanguage.UK)
        assertEquals("Love?", request.question)
        assertEquals(three.positions.map { it.title.en }, request.cards.map { it.position })
        val json = Json.encodeToString(request)
        assertFalse(json.contains("local"))
        assertTrue(json.contains(testDeck.card(drawn[0].cardID)!!.name.en))
        assertTrue(json.contains("\"appUserID\":\"u\""))
    }

    @Test
    fun demoReadingIsInTheUILanguage() {
        val drawn = testDeck.draw(3)
        val text = DemoInterpretationService.compose(
            InterpretationRequest.create("u", "", three, drawn, testDeck, AppLanguage.UK),
        )
        for (card in drawn.map { testDeck.card(it.cardID)!! }) assertTrue(text.contains(card.name.uk))
        assertTrue(text.contains(three.positions[0].title.uk))
    }
}
