package com.ivankovalskyi.tarai.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Languages the app ships content for. */
enum class AppLanguage(val code: String) {
    EN("en"),
    UK("uk");

    companion object {
        fun from(code: String): AppLanguage = entries.firstOrNull { it.code == code } ?: EN
    }
}

/** A piece of text bundled in both languages. */
@Serializable
data class LocalizedText(val en: String, val uk: String) {
    fun value(language: AppLanguage): String = when (language) {
        AppLanguage.EN -> en
        AppLanguage.UK -> uk
    }
}

@Serializable
enum class Arcana {
    @SerialName("major") MAJOR,
    @SerialName("minor") MINOR,
}

@Serializable
enum class Suit {
    @SerialName("wands") WANDS,
    @SerialName("cups") CUPS,
    @SerialName("swords") SWORDS,
    @SerialName("pentacles") PENTACLES,
}

/** One of the 78 cards of the Rider-Waite-Smith deck. The id is also the file name of its scan. */
@Serializable
data class Card(
    val id: String,
    val arcana: Arcana,
    val suit: Suit?,
    val rank: Int,
    val name: LocalizedText,
    val upright: LocalizedText,
    val reversed: LocalizedText,
) {
    fun meaning(isReversed: Boolean, language: AppLanguage): String =
        (if (isReversed) reversed else upright).value(language)
}
