package com.ivankovalskyi.tarai.service

import com.ivankovalskyi.tarai.domain.AppLanguage
import com.ivankovalskyi.tarai.domain.Deck
import com.ivankovalskyi.tarai.domain.DrawnCard
import com.ivankovalskyi.tarai.domain.Spread
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Everything the AI needs to interpret one reading. The JSON shape is the server's contract. */
@Serializable
data class InterpretationRequest(
    val appUserID: String,
    /** Language of the UI; the AI answers in the question's language when there is one. */
    val language: String,
    val question: String,
    val spread: String,
    val cards: List<CardInfo>,
) {
    @Serializable
    data class CardInfo(
        val position: String,
        val positionMeaning: String,
        val card: String,
        val reversed: Boolean,
        val meaning: String,
        /**
         * The same position, card and meaning in the UI language. Used by demo mode only; not sent
         * to the server, which gets English and answers in the question's language.
         */
        @Transient val local: Local? = null,
    )

    data class Local(val position: String, val card: String, val meaning: String)

    companion object {
        /** The server refuses longer questions. */
        const val MAX_QUESTION_LENGTH = 500

        fun create(
            appUserID: String,
            question: String,
            spread: Spread,
            drawn: List<DrawnCard>,
            deck: Deck,
            language: AppLanguage,
        ) = InterpretationRequest(
            appUserID = appUserID,
            language = language.code,
            question = question.trim(),
            spread = spread.name.en,
            cards = drawn.mapNotNull { drawnCard ->
                val card = deck.card(drawnCard.cardID) ?: return@mapNotNull null
                val position = spread.positions.getOrNull(drawnCard.positionIndex) ?: return@mapNotNull null
                CardInfo(
                    position = position.title.en,
                    positionMeaning = position.meaning.en,
                    card = card.name.en,
                    reversed = drawnCard.isReversed,
                    meaning = card.meaning(drawnCard.isReversed, AppLanguage.EN),
                    local = Local(
                        position = position.title.value(language),
                        card = card.name.value(language),
                        meaning = card.meaning(drawnCard.isReversed, language),
                    ),
                )
            },
        )
    }
}

enum class InterpretationError {
    /** No active subscription and the free reading is used up. */
    SUBSCRIPTION_REQUIRED,

    /** The subscriber hit the daily fair-use limit. */
    DAILY_LIMIT_REACHED,

    /** The AI declined to answer this question. */
    DECLINED,
    SERVER,
    NETWORK,
}

class InterpretationException(val error: InterpretationError) : Exception(error.name)

interface InterpretationService {
    /** Streams the interpretation text in chunks as the AI writes it. Fails with [InterpretationException]. */
    fun interpret(request: InterpretationRequest): Flow<String>
}

/**
 * Talks to the Supabase edge function, which checks the subscription and calls Claude. The function
 * streams server-sent events: `data: {"type":"text","text":"..."}` then `data: {"type":"done"}`.
 */
class RemoteInterpretationService(
    private val endpoint: String,
    private val anonKey: String,
    private val client: OkHttpClient = OkHttpClient.Builder().readTimeout(90, TimeUnit.SECONDS).build(),
) : InterpretationService {

    @Serializable
    private data class Event(val type: String, val text: String? = null, val code: String? = null)

    override fun interpret(request: InterpretationRequest): Flow<String> = callbackFlow {
        val call = client.newCall(
            Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer $anonKey")
                .header("apikey", anonKey)
                .post(json.encodeToString(request).toRequestBody("application/json".toMediaType()))
                .build(),
        )
        // Reading blocks its thread, so leaving the screen has to cancel the call itself.
        launch(Dispatchers.IO) {
            try {
                call.execute().use { response ->
                    when (response.code) {
                        200 -> {}
                        402 -> throw InterpretationException(InterpretationError.SUBSCRIPTION_REQUIRED)
                        429 -> throw InterpretationException(InterpretationError.DAILY_LIMIT_REACHED)
                        else -> throw InterpretationException(InterpretationError.SERVER)
                    }
                    val source = response.body.source()
                    while (true) {
                        val line = source.readUtf8Line() ?: break
                        val event = parse(line) ?: continue
                        when (event.type) {
                            "text" -> event.text?.let { send(it) }
                            "done" -> break
                            "error" -> throw InterpretationException(
                                if (event.code == "declined") InterpretationError.DECLINED else InterpretationError.SERVER,
                            )
                        }
                    }
                }
                close()
            } catch (e: CancellationException) {
                throw e
            } catch (e: InterpretationException) {
                close(e)
            } catch (_: IOException) {
                close(InterpretationException(InterpretationError.NETWORK))
            }
        }
        awaitClose { call.cancel() }
    }.buffer(Channel.UNLIMITED)

    private fun parse(line: String): Event? {
        if (!line.startsWith("data:")) return null
        return runCatching { json.decodeFromString<Event>(line.removePrefix("data:").trim()) }.getOrNull()
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}

/**
 * Used when no backend is configured (fresh clone, tests): writes a reading from the bundled
 * meanings, streamed word by word so the UI behaves like the real thing.
 */
class DemoInterpretationService(private val wordDelayMillis: Long = 25) : InterpretationService {
    override fun interpret(request: InterpretationRequest): Flow<String> = flow {
        for (word in compose(request).split(" ")) {
            emit("$word ")
            delay(wordDelayMillis)
        }
    }

    companion object {
        fun compose(request: InterpretationRequest): String {
            val isUkrainian = request.language == AppLanguage.UK.code
            val intro = if (isUkrainian) {
                "Демо-режим: сервер ще не підключений, тому це тлумачення складене з базових значень карт."
            } else {
                "Demo mode: the server isn't connected yet, so this reading is put together from the basic card meanings."
            }
            val cards = request.cards.map { card ->
                val reversedNote = when {
                    !card.reversed -> ""
                    isUkrainian -> " (перевернута)"
                    else -> " (reversed)"
                }
                val position = card.local?.position ?: card.position
                val name = card.local?.card ?: card.card
                "$position: $name$reversedNote. ${card.local?.meaning ?: card.meaning}"
            }
            return (listOf(intro) + cards).joinToString("\n\n")
        }
    }
}
