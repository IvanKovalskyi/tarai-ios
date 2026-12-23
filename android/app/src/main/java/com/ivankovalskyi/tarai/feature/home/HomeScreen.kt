package com.ivankovalskyi.tarai.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.domain.Card
import com.ivankovalskyi.tarai.domain.CardOfTheDay
import com.ivankovalskyi.tarai.domain.DrawnCard
import com.ivankovalskyi.tarai.ui.CardView
import com.ivankovalskyi.tarai.ui.GoldButton
import com.ivankovalskyi.tarai.ui.LocalAppLanguage
import com.ivankovalskyi.tarai.ui.LocalContainer
import com.ivankovalskyi.tarai.ui.RoundIconButton
import com.ivankovalskyi.tarai.ui.StarryScreen
import com.ivankovalskyi.tarai.ui.Theme
import com.ivankovalskyi.tarai.ui.TopBar
import com.ivankovalskyi.tarai.ui.cardDescription
import com.ivankovalskyi.tarai.ui.flipHaptic
import com.ivankovalskyi.tarai.ui.panel
import com.ivankovalskyi.tarai.ui.pressable
import java.time.LocalDate
import kotlin.math.max

/** Home: the free card of the day and the button for a new reading. */
@Composable
fun HomeScreen(onNewReading: () -> Unit, onHistory: () -> Unit, onSettings: () -> Unit) {
    val app = LocalContainer.current
    val view = LocalView.current
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now() // the app may have been in the background overnight
        onPauseOrDispose {}
    }
    val reroll = app.appState.cardOfDayTestReroll
    val drawn = remember(today, reroll) { CardOfTheDay(app.deck, app.appState.installID, reroll).draw(today) }
    val card = app.deck.card(drawn.cardID) ?: return
    val isFaceUp = app.appState.isCardOfDayRevealed(today)

    StarryScreen {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                start = { RoundIconButton(R.drawable.ic_history, stringResource(R.string.history), onHistory) },
                end = { RoundIconButton(R.drawable.ic_settings, stringResource(R.string.settings), onSettings) },
            )
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()) {
                HomeLayout(
                    viewport = maxHeight,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    header = { Header() },
                    label = {
                        Text(
                            stringResource(R.string.card_of_the_day).uppercase(),
                            style = Theme.captionStrong,
                            letterSpacing = 2.sp,
                            color = Theme.gold,
                        )
                    },
                    card = {
                        val description = cardDescription(card, drawn, isFaceUp)
                        CardView(
                            card, drawn.isReversed, isFaceUp,
                            Modifier
                                .pressable(
                                    enabled = !isFaceUp,
                                    haptic = false,
                                    onClickLabel = stringResource(R.string.turn_card_action),
                                ) {
                                    view.flipHaptic()
                                    app.sounds.playFlip(app.appState.soundEnabled)
                                    app.appState.markCardOfDayRevealed(today)
                                }
                                .semantics { contentDescription = description },
                        )
                    },
                    below = { if (isFaceUp) Meaning(card, drawn) else TapHint() },
                    button = {
                        GoldButton(stringResource(R.string.new_reading), onNewReading, Modifier.padding(horizontal = 24.dp))
                    },
                )
            }
        }
    }
}

@Composable
private fun Header() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.app_name), style = Theme.title(40), color = Theme.paleGold)
        Text(stringResource(R.string.home_subtitle), style = Theme.subheadline, color = Theme.secondaryText)
    }
}

@Composable
private fun TapHint() {
    Text(
        stringResource(R.string.tap_the_card),
        Modifier.padding(horizontal = 24.dp),
        style = Theme.footnote,
        color = Theme.secondaryText,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Meaning(card: Card, drawn: DrawnCard) {
    val language = LocalAppLanguage.current
    var shown by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(400), label = "meaning")
    LaunchedEffect(Unit) { shown = true }
    Column(Modifier.padding(horizontal = 24.dp).alpha(alpha).panel(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(card.name.value(language), style = Theme.title(22), color = Theme.paleGold)
        if (drawn.isReversed) {
            Text(stringResource(R.string.reversed), style = Theme.captionStrong, color = Theme.gold)
        }
        Text(card.meaning(drawn.isReversed, language), style = Theme.body, color = Theme.text)
    }
}

/**
 * Fits Home on one screen without scrolling (Ivan, 19.12): the button stays at the bottom and the
 * card shrinks to make room for its meaning. If the card would get too small (small phones, large
 * text), it keeps its full size and the screen scrolls instead.
 */
@Composable
private fun HomeLayout(
    viewport: Dp,
    modifier: Modifier,
    header: @Composable () -> Unit,
    label: @Composable () -> Unit,
    card: @Composable () -> Unit,
    below: @Composable () -> Unit,
    button: @Composable () -> Unit,
) {
    val slots = listOf(header, label, card, below, button)
    Layout(
        content = { for (slot in slots) Box(contentAlignment = Alignment.Center) { slot() } },
        modifier = modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val loose = Constraints(maxWidth = constraints.maxWidth)
        val headerPlaceable = measurables[0].measure(loose)
        val labelPlaceable = measurables[1].measure(loose)
        val belowPlaceable = measurables[3].measure(loose)
        val buttonPlaceable = measurables[4].measure(loose)

        val gap = 16.dp.roundToPx()
        val section = 20.dp.roundToPx()
        val bottom = Theme.spaceUnderMainButton.roundToPx()
        val withoutCard = headerPlaceable.height + section + labelPlaceable.height + gap + gap +
            belowPlaceable.height + section + buttonPlaceable.height + bottom
        val fullCard = 300.dp.roundToPx()
        val room = viewport.roundToPx() - withoutCard
        val cardHeight = if (room >= 120.dp.roundToPx()) room.coerceAtMost(fullCard) else fullCard
        val cardPlaceable = measurables[2].measure(
            Constraints(maxWidth = constraints.maxWidth, minHeight = cardHeight, maxHeight = cardHeight),
        )

        val height = max(viewport.roundToPx(), withoutCard + cardHeight)
        layout(constraints.maxWidth, height) {
            fun centered(width: Int) = (constraints.maxWidth - width) / 2
            headerPlaceable.place(centered(headerPlaceable.width), 0)
            // The card and its texts sit in the middle of what is left between header and button.
            var y = headerPlaceable.height + section + (height - withoutCard - cardHeight) / 2
            for (placeable in listOf(labelPlaceable, cardPlaceable, belowPlaceable)) {
                placeable.place(centered(placeable.width), y)
                y += placeable.height + gap
            }
            buttonPlaceable.place(centered(buttonPlaceable.width), height - bottom - buttonPlaceable.height)
        }
    }
}
