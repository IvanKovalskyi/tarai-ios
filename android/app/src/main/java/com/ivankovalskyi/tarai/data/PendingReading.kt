package com.ivankovalskyi.tarai.data

import com.ivankovalskyi.tarai.domain.DrawnCard
import kotlinx.serialization.Serializable

/** What is needed to put an unfinished reading back on screen: the same cards, which ones are face up. */
@Serializable
data class PendingReading(
    val spreadID: String,
    val question: String,
    val drawn: List<DrawnCard>,
    val revealed: Set<Int>,
    val dealtAt: Long,
) {
    companion object {
        /** Matches how long the server lets the same reading through again without counting it. */
        const val MAX_AGE_MILLIS = 23L * 60 * 60 * 1000
    }
}
