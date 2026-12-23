package com.ivankovalskyi.tarai.data

import android.content.SharedPreferences
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.UUID
import kotlin.reflect.KProperty

/** The few string values the app keeps, so state can be tested without Android. */
interface KeyValueStore {
    fun get(key: String): String?
    fun set(key: String, value: String?)
}

class PreferencesStore(private val preferences: SharedPreferences) : KeyValueStore {
    override fun get(key: String): String? = preferences.getString(key, null)
    override fun set(key: String, value: String?) = preferences.edit { putString(key, value) }
}

/**
 * Small pieces of app state kept on the device: install id, onboarding, the free reading, the card
 * of the day and the user's sound and reminder settings. Compose observes every property.
 */
class AppState(private val store: KeyValueStore) {
    val installID: String = store.get("installID")
        ?: UUID.randomUUID().toString().also { store.set("installID", it) }

    var hasCompletedOnboarding by flag("hasCompletedOnboarding", default = false)

    /** The first AI reading after install is free. The server enforces this too. */
    var hasUsedFreeReading by flag("hasUsedFreeReading", default = false)

    var soundEnabled by flag("soundEnabled", default = true)
    var musicEnabled by flag("musicEnabled", default = true) // on by default (Ivan, 19.12)
    var dailyReminderEnabled by flag("dailyReminderEnabled", default = false)

    /** Used only while purchases are simulated. */
    var simulatedSubscription by flag("simulatedSubscription", default = false)

    /** The day whose card of the day has been turned over. */
    private var revealedCardOfDayDate by stored(
        "revealedCardOfDayDate", null, { LocalDate.parse(it) }, { it?.toString() },
    )

    /** Test builds only: bumped by "Reset card of the day" to deal a different card of the day. */
    var cardOfDayTestReroll by stored("cardOfDayTestReroll", 0, { it.toInt() }, { it.toString() })
        private set

    /**
     * A reading whose cards are dealt but which isn't finished yet, so it survives the app being
     * closed. Cleared when it finishes or the user leaves it.
     */
    var pendingReading: PendingReading? by stored(
        "pendingReading", null, { Json.decodeFromString<PendingReading>(it) }, { it?.let { p -> Json.encodeToString(p) } },
    )

    /** The pending reading if it is recent enough to resume (the server remembers it for 24 hours). */
    fun resumableReading(now: Long = System.currentTimeMillis()): PendingReading? =
        pendingReading?.takeIf { now - it.dealtAt < PendingReading.MAX_AGE_MILLIS }

    fun isCardOfDayRevealed(date: LocalDate): Boolean = revealedCardOfDayDate == date

    fun markCardOfDayRevealed(date: LocalDate) {
        revealedCardOfDayDate = date
    }

    /** Test builds only: turns today's card face down again and deals a different one. */
    fun resetCardOfDayForTesting() {
        revealedCardOfDayDate = null
        cardOfDayTestReroll += 1
    }

    /** Whether the user may start an AI reading right now. */
    fun canStartReading(isSubscribed: Boolean): Boolean = isSubscribed || !hasUsedFreeReading

    private fun flag(key: String, default: Boolean) =
        stored(key, default, { it.toBooleanStrict() }, { it.toString() })

    /** A value that is observable by Compose and written through to the store. Unreadable values fall back to the default. */
    private fun <T> stored(key: String, default: T, decode: (String) -> T, encode: (T) -> String?): Stored<T> {
        val saved = store.get(key)?.let { runCatching { decode(it) } }
        return Stored(mutableStateOf(if (saved != null) saved.getOrDefault(default) else default)) {
            store.set(key, encode(it))
        }
    }

    private class Stored<T>(state: MutableState<T>, private val write: (T) -> Unit) {
        private var value by state
        operator fun getValue(owner: Any?, property: KProperty<*>): T = value
        operator fun setValue(owner: Any?, property: KProperty<*>, newValue: T) {
            value = newValue
            write(newValue)
        }
    }
}
