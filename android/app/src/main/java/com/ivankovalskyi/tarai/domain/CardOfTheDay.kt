package com.ivankovalskyi.tarai.domain

import java.time.LocalDate
import kotlin.random.Random

/**
 * Picks one card per calendar day per install. The same day always gives the same card,
 * so reopening the app doesn't let people re-roll their free card.
 */
class CardOfTheDay(
    private val deck: Deck,
    private val installID: String,
    /** Test builds only: changed by "Reset card of the day" to deal a different card. */
    private val testReroll: Int = 0,
) {
    fun draw(date: LocalDate): DrawnCard {
        val dayKey = "$installID|${date.year}-${date.monthValue}-${date.dayOfMonth}"
        val key = if (testReroll == 0) dayKey else "$dayKey|reroll-$testReroll"
        return deck.draw(1, SeededRandom(stableHash(key))).first()
    }
}

/** SplitMix64: a tiny deterministic generator, used where the same input must give the same result. */
class SeededRandom(seed: Long) : Random() {
    private var state = seed

    override fun nextBits(bitCount: Int): Int =
        if (bitCount == 0) 0 else (next() ushr (64 - bitCount)).toInt()

    private fun next(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }
}

/** Stable 64-bit FNV-1a hash. */
fun stableHash(string: String): Long {
    var hash = -0x340d631b7bdddcdbL
    for (byte in string.encodeToByteArray()) {
        hash = hash xor (byte.toLong() and 0xff)
        hash *= 0x100000001b3L
    }
    return hash
}
