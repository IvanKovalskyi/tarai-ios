package com.ivankovalskyi.tarai

import com.ivankovalskyi.tarai.domain.CardOfTheDay
import com.ivankovalskyi.tarai.domain.Deck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

private val resources = File("../../ios/Tarai/Resources")

/** The real deck, read from where the build takes it. Tests run in the `app` folder. */
val testDeck: Deck by lazy {
    Deck.parse(resources.resolve("deck.json").readText(), resources.resolve("spreads.json").readText())
}

class DeckTest {
    @Test
    fun deckIsComplete() {
        assertEquals(78, testDeck.cards.size)
        assertEquals(78, testDeck.cards.map { it.id }.toSet().size)
        assertEquals(listOf(3, 5, 10), testDeck.readingSpreads.map { it.cardCount })
    }

    @Test
    fun everyCardHasAScan() {
        val catalog = File("../../ios/Tarai/Assets.xcassets/Cards")
        for (card in testDeck.cards) assertTrue(card.id, catalog.resolve("${card.id}.imageset/${card.id}.jpg").exists())
    }

    @Test
    fun drawnCardsAreDifferentAndInOrder() {
        val drawn = testDeck.draw(10)
        assertEquals(10, drawn.map { it.cardID }.toSet().size)
        assertEquals((0 until 10).toList(), drawn.map { it.positionIndex })
    }

    @Test
    fun aboutFifteenPercentLandReversed() {
        val random = Random(1)
        val reversed = (1..2000).flatMap { testDeck.draw(10, random) }.count { it.isReversed }
        assertEquals(0.15, reversed / 20_000.0, 0.01)
    }

    @Test
    fun cardOfTheDayIsFixedForTheDay() {
        val cards = CardOfTheDay(testDeck, "install")
        val day = LocalDate.of(2026, 12, 23)
        assertEquals(cards.draw(day), cards.draw(day))
        assertTrue((0L until 30).map { cards.draw(day.plusDays(it)).cardID }.toSet().size > 15)
    }

    @Test
    fun cardOfTheDayDiffersBetweenInstalls() {
        val day = LocalDate.of(2026, 12, 23)
        assertTrue((1..30).map { CardOfTheDay(testDeck, "install-$it").draw(day).cardID }.toSet().size > 15)
    }
}
