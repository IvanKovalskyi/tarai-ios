package com.ivankovalskyi.tarai.domain

import kotlinx.serialization.Serializable

/** A tarot layout: a named list of positions, each with its own meaning. */
@Serializable
data class Spread(
    val id: String,
    val name: LocalizedText,
    val summary: LocalizedText,
    val positions: List<Position>,
) {
    @Serializable
    data class Position(val title: LocalizedText, val meaning: LocalizedText)

    val cardCount: Int get() = positions.size

    companion object {
        const val DAY_ID = "day"
    }
}

/** A card as it landed in a reading: which card, which way up, in which position. */
@Serializable
data class DrawnCard(val cardID: String, val isReversed: Boolean, val positionIndex: Int)
