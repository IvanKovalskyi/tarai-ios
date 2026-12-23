package com.ivankovalskyi.tarai.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.domain.Spread
import com.ivankovalskyi.tarai.feature.paywall.PaywallSheet
import com.ivankovalskyi.tarai.service.InterpretationRequest
import com.ivankovalskyi.tarai.ui.BackButton
import com.ivankovalskyi.tarai.ui.GoldButton
import com.ivankovalskyi.tarai.ui.LocalAppLanguage
import com.ivankovalskyi.tarai.ui.LocalContainer
import com.ivankovalskyi.tarai.ui.StarryScreen
import com.ivankovalskyi.tarai.ui.Theme
import com.ivankovalskyi.tarai.ui.TopBar
import com.ivankovalskyi.tarai.ui.pressable

/** Question (optional) and spread choice. Opens the paywall when the free reading is used up. */
@Composable
fun NewReadingScreen(onBack: () -> Unit, onStart: (Spread, String) -> Unit) {
    val app = LocalContainer.current
    val spreads = app.deck.readingSpreads
    val focus = LocalFocusManager.current
    val question = rememberTextFieldState()
    var selectedID by rememberSaveable { mutableStateOf(spreads.first().id) }
    var showPaywall by rememberSaveable { mutableStateOf(false) }

    fun start() {
        focus.clearFocus()
        if (app.appState.canStartReading(app.purchases.isSubscribed)) {
            onStart(spreads.first { it.id == selectedID }, question.text.trim().toString())
        } else {
            showPaywall = true
        }
    }

    StarryScreen {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.new_reading), start = { BackButton(onBack) })
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.your_question), style = Theme.headline, color = Theme.paleGold)
                QuestionField(question)
                Text(stringResource(R.string.question_hint), style = Theme.footnote, color = Theme.secondaryText)

                Text(
                    stringResource(R.string.spread), Modifier.padding(top = 14.dp),
                    style = Theme.headline, color = Theme.paleGold,
                )
                for (spread in spreads) {
                    SpreadRow(spread, isSelected = spread.id == selectedID) {
                        selectedID = spread.id
                        focus.clearFocus()
                    }
                }
            }
            Column(
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = 24.dp),
            ) {
                GoldButton(stringResource(R.string.make_a_reading), ::start, Modifier.padding(top = 12.dp))
                Box(Modifier.fillMaxWidth().height(Theme.spaceUnderMainButton), contentAlignment = Alignment.TopCenter) {
                    if (!app.purchases.isSubscribed && !app.appState.hasUsedFreeReading) {
                        Text(
                            stringResource(R.string.first_reading_free), Modifier.padding(top = 10.dp),
                            style = Theme.footnote, color = Theme.secondaryText, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    if (showPaywall) {
        PaywallSheet(
            onDismiss = { showPaywall = false },
            onSubscribed = {
                showPaywall = false
                start()
            },
        )
    }
}

@Composable
private fun QuestionField(state: TextFieldState) {
    val label = stringResource(R.string.your_question)
    BasicTextField(
        state,
        Modifier.fillMaxWidth().semantics { contentDescription = label },
        inputTransformation = {
            if (length > InterpretationRequest.MAX_QUESTION_LENGTH) delete(InterpretationRequest.MAX_QUESTION_LENGTH, length)
        },
        textStyle = Theme.body.copy(color = Theme.text),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 5),
        cursorBrush = SolidColor(Theme.gold),
        decorator = { field ->
            Box(
                Modifier
                    .background(Theme.surface, Theme.rowShape)
                    .border(1.dp, Theme.gold.copy(alpha = 0.25f), Theme.rowShape)
                    .padding(14.dp),
            ) {
                if (state.text.isEmpty()) {
                    Text(
                        stringResource(R.string.question_placeholder),
                        style = Theme.body, color = Theme.secondaryText.copy(alpha = 0.6f),
                    )
                }
                field()
            }
        },
    )
}

@Composable
private fun SpreadRow(spread: Spread, isSelected: Boolean, onClick: () -> Unit) {
    val language = LocalAppLanguage.current
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(role = Role.RadioButton, onClick = onClick)
            .semantics { selected = isSelected }
            .background(Theme.surface, Theme.rowShape)
            .border(1.dp, if (isSelected) Theme.gold else Color.Transparent, Theme.rowShape)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).background(if (isSelected) Theme.gold else Theme.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("${spread.cardCount}", style = Theme.title(24), color = if (isSelected) Theme.night else Theme.gold)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(spread.name.value(language), style = Theme.bodyStrong, color = Theme.text)
            Text(spread.summary.value(language), style = Theme.footnote, color = Theme.secondaryText)
        }
        if (isSelected) Icon(painterResource(R.drawable.ic_check), null, tint = Theme.gold)
    }
}
