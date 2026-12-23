package com.ivankovalskyi.tarai

import com.ivankovalskyi.tarai.app.AppConfig
import com.ivankovalskyi.tarai.data.AppState
import com.ivankovalskyi.tarai.data.KeyValueStore
import com.ivankovalskyi.tarai.data.PendingReading
import com.ivankovalskyi.tarai.domain.DrawnCard
import com.ivankovalskyi.tarai.feature.legal.LegalBlock
import com.ivankovalskyi.tarai.feature.legal.legalBlocks
import com.ivankovalskyi.tarai.service.ReminderService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

private class MemoryStore : KeyValueStore {
    private val values = mutableMapOf<String, String>()
    override fun get(key: String) = values[key]
    override fun set(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
    }
}

class AppStateTest {
    private val store = MemoryStore()

    @Test
    fun firstReadingIsFreeThenNeedsSubscription() {
        val state = AppState(store)
        assertTrue(state.canStartReading(isSubscribed = false))
        state.hasUsedFreeReading = true
        assertFalse(state.canStartReading(isSubscribed = false))
        assertTrue(state.canStartReading(isSubscribed = true))
    }

    @Test
    fun valuesSurviveARestart() {
        val first = AppState(store)
        val today = LocalDate.of(2026, 12, 23)
        first.musicEnabled = false
        first.markCardOfDayRevealed(today)
        val second = AppState(store)
        assertEquals(first.installID, second.installID)
        assertFalse(second.musicEnabled)
        assertTrue(second.isCardOfDayRevealed(today))
        assertFalse(second.isCardOfDayRevealed(today.plusDays(1)))
    }

    @Test
    fun pendingReadingIsResumableForADay() {
        val pending = PendingReading("three", "q", listOf(DrawnCard("major-00", true, 0)), setOf(0), dealtAt = 1000)
        AppState(store).pendingReading = pending
        val state = AppState(store)
        assertEquals(pending, state.resumableReading(now = 2000))
        assertNull(state.resumableReading(now = 1000 + PendingReading.MAX_AGE_MILLIS))
        state.pendingReading = null
        assertNull(AppState(store).pendingReading)
    }

    @Test
    fun placeholdersInTheConfigCountAsMissing() {
        assertFalse(AppConfig("YOUR_SUPABASE_URL/functions/v1/reading", "key", "", null).hasBackend)
        val config = AppConfig("https://example.com", "key", " ", null)
        assertTrue(config.hasBackend)
        assertNull(config.revenueCatAPIKey)
        assertEquals("premium", config.entitlementID)
    }

    @Test
    fun reminderComesAtNineLocalTimeAcrossDaylightSaving() {
        val kyiv = ZoneId.of("Europe/Kyiv")
        val next = ReminderService.next(ZonedDateTime.of(2027, 3, 27, 12, 0, 0, 0, kyiv))
        assertEquals(ZonedDateTime.of(2027, 3, 28, 9, 0, 0, 0, kyiv), next)
        val early = ZonedDateTime.of(2027, 3, 27, 8, 0, 0, 0, kyiv)
        assertEquals(early.withHour(9), ReminderService.next(early))
    }

    @Test
    fun legalMarkdownIsSplitIntoBlocks() {
        assertEquals(
            listOf(LegalBlock.Paragraph("_Updated_"), LegalBlock.Heading("One"), LegalBlock.Paragraph("a b")),
            legalBlocks("# Title\n\n_Updated_\n\n## One\n\na\nb\n"),
        )
    }
}
