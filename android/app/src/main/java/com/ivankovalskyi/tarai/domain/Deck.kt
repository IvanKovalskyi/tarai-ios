package com.ivankovalskyi.tarai.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** The bundled deck and spreads. */
class Deck(val cards: List<Card>, val spreads: List<Spread>) {
    private val cardsByID = cards.associateBy { it.id }

    fun card(id: String): Card? = cardsByID[id]

    fun spread(id: String): Spread? = spreads.firstOrNull { it.id == id }

    /** Spreads the user can pick for a new reading (the card of the day has its own screen). */
    val readingSpreads: List<Spread> = spreads.filter { it.id != Spread.DAY_ID }

    /** Draws [count] different cards. Each card lands reversed with [REVERSED_PROBABILITY]. */
    fun draw(count: Int, random: Random = Random.Default): List<DrawnCard> {
        require(count <= cards.size) { "Cannot draw more cards than the deck has" }
        return cards.shuffled(random).take(count).mapIndexed { index, card ->
            DrawnCard(card.id, isReversed = random.nextDouble() < REVERSED_PROBABILITY, positionIndex = index)
        }
    }

    companion object {
        /** Chance that a drawn card lands reversed (Ivan's decision, 19.12: 15%). */
        const val REVERSED_PROBABILITY = 0.15

        @Serializable
        private class CardsFile(val cards: List<Card>)

        @Serializable
        private class SpreadsFile(val spreads: List<Spread>)

        private val json = Json { ignoreUnknownKeys = true }

        fun parse(deckJson: String, spreadsJson: String) = Deck(
            cards = json.decodeFromString<CardsFile>(deckJson).cards,
            spreads = json.decodeFromString<SpreadsFile>(spreadsJson).spreads,
        )
    }
}
