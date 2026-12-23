package com.ivankovalskyi.tarai.feature.reading

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.domain.Card
import com.ivankovalskyi.tarai.domain.DrawnCard
import com.ivankovalskyi.tarai.domain.Spread
import com.ivankovalskyi.tarai.feature.paywall.PaywallSheet
import com.ivankovalskyi.tarai.service.InterpretationError
import com.ivankovalskyi.tarai.ui.BackButton
import com.ivankovalskyi.tarai.ui.CardFace
import com.ivankovalskyi.tarai.ui.CardImages
import com.ivankovalskyi.tarai.ui.CardView
import com.ivankovalskyi.tarai.ui.GoldButton
import com.ivankovalskyi.tarai.ui.IconHeadline
import com.ivankovalskyi.tarai.ui.LinkButton
import com.ivankovalskyi.tarai.ui.LocalAppLanguage
import com.ivankovalskyi.tarai.ui.LocalContainer
import com.ivankovalskyi.tarai.ui.OutlineButton
import com.ivankovalskyi.tarai.ui.StarryScreen
import com.ivankovalskyi.tarai.ui.Theme
import com.ivankovalskyi.tarai.ui.TopBar
import com.ivankovalskyi.tarai.ui.cardDescription
import com.ivankovalskyi.tarai.ui.cardTitle
import com.ivankovalskyi.tarai.ui.flipHaptic
import com.ivankovalskyi.tarai.ui.panel
import com.ivankovalskyi.tarai.ui.pressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * The ritual and the result on one screen: shuffle, deal face down, tap each card to turn it, then
 * the meaning of every card and the AI reading of the whole spread, streamed in.
 */
@Composable
fun ReadingScreen(controller: ReadingController, onBack: () -> Unit, onDone: () -> Unit) {
    val app = LocalContainer.current
    val view = LocalView.current
    val session = controller.session
    val scroll = rememberScrollState()
    var resultTop by remember { mutableIntStateOf(0) }
    var scrolledToResult by rememberSaveable { mutableStateOf(session.allRevealed) }
    var showPaywall by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(controller) {
        controller.start()
        // Decode the dealt cards during the shuffle, so the first flip doesn't stutter.
        withContext(Dispatchers.IO) { session.drawn.forEach { app.images.load(it.cardID) } }
    }
    LaunchedEffect(session.allRevealed) {
        if (!session.allRevealed || scrolledToResult) return@LaunchedEffect
        delay(600) // let the last card finish turning
        scrolledToResult = true
        scroll.animateScrollTo(resultTop, tween(500, easing = EaseInOut))
    }

    StarryScreen {
        Column(Modifier.fillMaxSize()) {
            TopBar(session.spread.name.value(LocalAppLanguage.current), start = { BackButton(onBack) })
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).navigationBarsPadding().padding(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (session.question.isNotEmpty()) QuestionQuote(session.question, Modifier.padding(horizontal = 24.dp))

                if (session.phase == ReadingSession.Phase.Shuffling) {
                    ShuffleAnimation()
                } else {
                    SpreadLayout(session) { drawn ->
                        if (session.isRevealed(drawn)) return@SpreadLayout
                        view.flipHaptic()
                        app.sounds.playFlip(app.appState.soundEnabled)
                        controller.reveal(drawn.positionIndex)
                    }
                    if (!session.allRevealed) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                stringResource(R.string.tap_each_card), Modifier.padding(horizontal = 24.dp),
                                style = Theme.footnote, color = Theme.secondaryText, textAlign = TextAlign.Center,
                            )
                            if (session.drawn.size > 3) {
                                LinkButton(stringResource(R.string.reveal_all), {
                                    view.flipHaptic()
                                    controller.revealAll()
                                })
                            }
                        }
                    }
                    // Each card's bundled meaning shows as soon as that card is turned over
                    // (Ivan, 19.12). The AI reading still waits for the last card.
                    if (session.revealed.isNotEmpty()) MeaningRows(session)
                    if (session.allRevealed) {
                        Result(
                            session,
                            Modifier.onGloballyPositioned { resultTop = it.positionInParent().y.toInt() },
                            onSubscribe = { showPaywall = true },
                            onDone = onDone,
                        )
                    }
                }
            }
        }
    }

    if (showPaywall) PaywallSheet(onDismiss = { showPaywall = false }, onSubscribed = { showPaywall = false })
}

@Composable
fun QuestionQuote(question: String, modifier: Modifier = Modifier, textAlign: TextAlign = TextAlign.Center) {
    Text(
        "“$question”", modifier,
        style = Theme.title(20), fontStyle = FontStyle.Italic, color = Theme.paleGold, textAlign = textAlign,
    )
}

/** Rows of the cards turned over so far, in the spread's position order. */
@Composable
private fun MeaningRows(session: ReadingSession) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        for (drawn in session.drawn) {
            val card = session.card(drawn) ?: continue
            val position = session.position(drawn) ?: continue
            AnimatedVisibility(session.isRevealed(drawn), enter = fadeIn(tween(350)) + expandVertically(tween(350))) {
                CardMeaningRow(card, drawn, position, Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

/** A card's thumbnail, position and short bundled meaning, shown under the spread. */
@Composable
fun CardMeaningRow(card: Card, drawn: DrawnCard, position: Spread.Position, modifier: Modifier = Modifier) {
    val language = LocalAppLanguage.current
    Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(14.dp)) {
        CardFace(card.id, Modifier.width(56.dp), drawn.isReversed)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(position.title.value(language).uppercase(), style = Theme.captionStrong, color = Theme.gold)
            Text(cardTitle(card, drawn), style = Theme.bodyStrong, color = Theme.text)
            Text(card.meaning(drawn.isReversed, language), style = Theme.subheadline, color = Theme.secondaryText)
        }
    }
}

@Composable
private fun Result(session: ReadingSession, modifier: Modifier, onSubscribe: () -> Unit, onDone: () -> Unit) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, tween(350)) }
    Column(
        modifier.fillMaxWidth().graphicsLayer { this.alpha = alpha.value }.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.panel(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconHeadline(R.drawable.ic_sparkles, stringResource(R.string.reading))
            }
            Interpretation(session, onSubscribe)
        }
        if (session.phase == ReadingSession.Phase.Finished) OutlineButton(stringResource(R.string.done), onDone)
        Text(
            stringResource(R.string.reading_disclaimer), Modifier.fillMaxWidth(),
            style = Theme.caption2, color = Theme.secondaryText, textAlign = TextAlign.Center,
        )
    }
}

/** The AI text and its states. Separate, so streaming text redraws only this and not the cards. */
@Composable
private fun Interpretation(session: ReadingSession, onSubscribe: () -> Unit) {
    val phase = session.phase
    val text = session.visibleInterpretation
    when {
        phase is ReadingSession.Phase.Failed -> ErrorMessage(phase.error, onSubscribe)
        text.isBlank() -> Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(Modifier.size(20.dp), color = Theme.gold, strokeWidth = 2.dp)
            Text(stringResource(R.string.cards_speaking), style = Theme.body, color = Theme.secondaryText)
        }
        // Selectable once the text stops growing.
        phase == ReadingSession.Phase.Finished -> SelectionContainer { Paragraphs(text) }
        else -> Paragraphs(text)
    }
}

/** One Text per paragraph, so a new chunk only lays out the last one again. */
@Composable
fun Paragraphs(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (paragraph in paragraphs(text)) Text(paragraph, style = Theme.reading, color = Theme.text)
    }
}

internal fun paragraphs(text: String): List<String> = text.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }

/** Explains why the AI reading didn't arrive and what to do next. */
@Composable
private fun ErrorMessage(error: InterpretationError, onSubscribe: () -> Unit) {
    val message = when (error) {
        InterpretationError.SUBSCRIPTION_REQUIRED -> R.string.error_subscription
        InterpretationError.DAILY_LIMIT_REACHED -> R.string.error_limit
        InterpretationError.DECLINED -> R.string.error_declined
        InterpretationError.SERVER, InterpretationError.NETWORK -> R.string.error_network
    }
    Text(stringResource(message), style = Theme.body, color = Theme.text)
    if (error == InterpretationError.SUBSCRIPTION_REQUIRED) {
        GoldButton(stringResource(R.string.see_subscription), onSubscribe)
    }
}

/**
 * Lays the cards out by spread size: rows of three, or two rows of five for the Celtic Cross. A
 * short last row (the 5-card spread's 2 cards) is centred under the row above (Ivan, 19.12).
 */
@Composable
private fun SpreadLayout(session: ReadingSession, onTap: (DrawnCard) -> Unit) {
    val perRow = if (session.drawn.size == 10) 5 else 3
    val spacing = 10.dp
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        val cellWidth = (maxWidth - spacing * (perRow - 1)) / perRow
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            for (row in session.drawn.chunked(perRow)) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(spacing, Alignment.CenterHorizontally)) {
                    for (drawn in row) SpreadCell(session, drawn, cellWidth) { onTap(drawn) }
                }
            }
        }
    }
}

@Composable
private fun SpreadCell(session: ReadingSession, drawn: DrawnCard, width: Dp, onTap: () -> Unit) {
    val card = session.card(drawn) ?: return
    val title = session.position(drawn)?.title?.value(LocalAppLanguage.current).orEmpty()
    val isFaceUp = session.isRevealed(drawn)
    val description = cardDescription(card, drawn, isFaceUp, title)
    // Dealt cards grow into place.
    val dealt = remember { Animatable(0f) }
    LaunchedEffect(Unit) { dealt.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 110f)) }
    Column(
        Modifier.width(width).graphicsLayer {
            alpha = dealt.value.coerceIn(0f, 1f)
            scaleX = 0.6f + 0.4f * dealt.value
            scaleY = scaleX
        },
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CardView(
            card, drawn.isReversed, isFaceUp,
            Modifier
                .fillMaxWidth()
                .pressable(
                    enabled = !isFaceUp, haptic = false,
                    onClickLabel = stringResource(R.string.turn_card_action), onClick = onTap,
                )
                .semantics { contentDescription = description },
        )
        Text(
            title,
            Modifier.clearAndSetSemantics {}, // already part of the card's description
            style = Theme.caption2, color = Theme.secondaryText, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A small stack of card backs that riffles while the deck is shuffled. */
@Composable
private fun ShuffleAnimation() {
    val transition = rememberInfiniteTransition(label = "shuffle")
    val description = stringResource(R.string.shuffling)
    Box(
        Modifier.fillMaxWidth().height(280.dp).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        for (index in 0 until 5) {
            val spread by transition.animateFloat(
                0f, 1f,
                infiniteRepeatable(tween(350, easing = EaseInOut), RepeatMode.Reverse, StartOffset(index * 50)),
                label = "card $index",
            )
            val place = index - 2
            CardFace(
                CardImages.BACK,
                Modifier
                    .graphicsLayer {
                        translationX = spread * place * 22.dp.toPx()
                        translationY = spread * abs(place) * 6.dp.toPx()
                        rotationZ = spread * place * 8f
                    }
                    .height(200.dp),
            )
        }
    }
}
