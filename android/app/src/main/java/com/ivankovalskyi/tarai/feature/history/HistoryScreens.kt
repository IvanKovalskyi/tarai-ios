package com.ivankovalskyi.tarai.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.data.SavedReading
import com.ivankovalskyi.tarai.feature.reading.CardMeaningRow
import com.ivankovalskyi.tarai.feature.reading.Paragraphs
import com.ivankovalskyi.tarai.feature.reading.QuestionQuote
import com.ivankovalskyi.tarai.ui.BackButton
import com.ivankovalskyi.tarai.ui.CardFace
import com.ivankovalskyi.tarai.ui.EmptyMessage
import com.ivankovalskyi.tarai.ui.IconHeadline
import com.ivankovalskyi.tarai.ui.LocalAppLanguage
import com.ivankovalskyi.tarai.ui.LocalContainer
import com.ivankovalskyi.tarai.ui.RoundIconButton
import com.ivankovalskyi.tarai.ui.StarryScreen
import com.ivankovalskyi.tarai.ui.Theme
import com.ivankovalskyi.tarai.ui.TopBar
import com.ivankovalskyi.tarai.ui.panel
import com.ivankovalskyi.tarai.ui.pressable
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Tells "still loading" from "nothing there", so an empty message doesn't flash. */
private class Loaded<T>(val value: T)

/** Past readings, newest first. Swipe to delete. Stored only on this device. */
@Composable
fun HistoryScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val app = LocalContainer.current
    val loaded by produceState<Loaded<List<SavedReading>>?>(null) { app.history.all().collect { value = Loaded(it) } }
    StarryScreen {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.history), start = { BackButton(onBack) })
            val readings = loaded?.value ?: return@Column
            if (readings.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(), Alignment.Center) {
                    EmptyMessage(R.drawable.ic_moon, stringResource(R.string.no_readings_yet), stringResource(R.string.no_readings_text))
                }
            } else {
                val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottom + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(readings, key = { it.id }) { reading ->
                        HistoryRow(
                            reading, Modifier.animateItem(),
                            onOpen = { onOpen(reading.id) },
                            onDelete = { app.scope.launch { app.history.delete(reading.id) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(reading: SavedReading, modifier: Modifier, onOpen: () -> Unit, onDelete: () -> Unit) {
    val spread = LocalContainer.current.deck.spread(reading.spreadID)
    val deleteLabel = stringResource(R.string.delete_reading)
    val swipe = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        swipe,
        backgroundContent = {
            // Not at rest, or red would show through the rounded corners.
            if (swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart) Box(
                Modifier.fillMaxSize().background(Theme.danger.copy(alpha = 0.8f), Theme.rowShape).padding(horizontal = 20.dp),
                Alignment.CenterEnd,
            ) { Icon(painterResource(R.drawable.ic_delete), null, tint = Theme.night) }
        },
        modifier = modifier.clip(Theme.rowShape),
        enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onDelete() },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .pressable(onClick = onOpen)
                .semantics {
                    // TalkBack can't swipe the row away.
                    customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
                }
                .background(Theme.surface.compositeOver(Theme.midnight), Theme.rowShape) // opaque, hides the red below
                .padding(12.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-18).dp)) {
                for (drawn in reading.cards.take(3)) CardFace(drawn.cardID, Modifier.width(34.dp), drawn.isReversed)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    reading.question.ifEmpty { stringResource(R.string.no_question) },
                    style = Theme.body, fontWeight = FontWeight.Medium, color = Theme.text,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                val name = spread?.name?.value(LocalAppLanguage.current) ?: reading.spreadID
                Text("$name · ${formatDate(reading.createdAt, withTime = false)}", style = Theme.caption, color = Theme.secondaryText)
            }
        }
    }
}

/** A saved reading, opened from history. */
@Composable
fun SavedReadingScreen(id: String, onBack: () -> Unit) {
    val app = LocalContainer.current
    val loaded by produceState<Loaded<SavedReading?>?>(null, id) { app.history.byID(id).collect { value = Loaded(it) } }
    val reading = loaded?.value
    val spread = reading?.let { app.deck.spread(it.spreadID) }
    StarryScreen {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                spread?.name?.value(LocalAppLanguage.current).orEmpty(),
                start = { BackButton(onBack) },
                end = {
                    if (reading != null) {
                        RoundIconButton(R.drawable.ic_delete, stringResource(R.string.delete_reading), {
                            app.scope.launch { app.history.delete(id) }
                            onBack()
                        }, Theme.danger)
                    }
                },
            )
            when {
                loaded == null -> {}
                reading == null || spread == null -> Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                    EmptyMessage(R.drawable.ic_moon, stringResource(R.string.reading_not_found), null)
                }
                else -> Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(formatDate(reading.createdAt, withTime = true), style = Theme.caption, color = Theme.secondaryText)
                    if (reading.question.isNotEmpty()) QuestionQuote(reading.question, textAlign = TextAlign.Start)
                    for (drawn in reading.cards) {
                        val card = app.deck.card(drawn.cardID) ?: continue
                        val position = spread.positions.getOrNull(drawn.positionIndex) ?: continue
                        CardMeaningRow(card, drawn, position)
                    }
                    if (reading.interpretation.isNotEmpty()) {
                        Column(Modifier.panel(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) { IconHeadline(R.drawable.ic_sparkles, stringResource(R.string.reading)) }
                            SelectionContainer { Paragraphs(reading.interpretation) }
                        }
                    }
                }
            }
        }
    }
}

/** In the language of the UI, which may differ from the phone's when that isn't English or Ukrainian. */
@Composable
private fun formatDate(millis: Long, withTime: Boolean): String {
    val language = LocalAppLanguage.current
    return remember(millis, withTime, language) {
        val formatter = if (withTime) {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        } else {
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        }
        formatter.withLocale(Locale(language.code).platformLocale).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
    }
}
