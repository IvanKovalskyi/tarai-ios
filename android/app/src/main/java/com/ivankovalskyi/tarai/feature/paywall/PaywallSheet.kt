package com.ivankovalskyi.tarai.feature.paywall

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.feature.legal.LegalDocument
import com.ivankovalskyi.tarai.feature.legal.LegalText
import com.ivankovalskyi.tarai.service.SubscriptionOption
import com.ivankovalskyi.tarai.service.SubscriptionOption.Period
import com.ivankovalskyi.tarai.ui.CardFace
import com.ivankovalskyi.tarai.ui.CardImages
import com.ivankovalskyi.tarai.ui.GoldButton
import com.ivankovalskyi.tarai.ui.LinkButton
import com.ivankovalskyi.tarai.ui.LocalContainer
import com.ivankovalskyi.tarai.ui.RoundIconButton
import com.ivankovalskyi.tarai.ui.StarfieldBackground
import com.ivankovalskyi.tarai.ui.Theme
import com.ivankovalskyi.tarai.ui.panel
import com.ivankovalskyi.tarai.ui.pressable
import kotlinx.coroutines.launch

/** Subscription offer: monthly or annual, restore, and the required legal links. */
@Composable
fun PaywallSheet(onDismiss: () -> Unit, onSubscribed: () -> Unit) {
    val purchases = LocalContainer.current.purchases
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var selectedID by rememberSaveable { mutableStateOf<String?>(null) }
    var legalDocument by remember { mutableStateOf<LegalDocument?>(null) }

    // Annual is pre-selected: it is the better deal and the usual default.
    val selected = purchases.options.firstOrNull { it.id == selectedID }
        ?: purchases.options.firstOrNull { it.period == Period.ANNUAL }
        ?: purchases.options.firstOrNull()

    LaunchedEffect(Unit) { if (purchases.options.isEmpty()) purchases.refresh() }

    StarrySheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth()) {
                CardFace(CardImages.BACK, Modifier.align(Alignment.Center).height(160.dp))
                Box(Modifier.align(Alignment.TopEnd)) {
                    RoundIconButton(R.drawable.ic_close, stringResource(R.string.close), onDismiss, Theme.secondaryText)
                }
            }
            Text(
                stringResource(R.string.paywall_title),
                style = Theme.title(28), color = Theme.paleGold, textAlign = TextAlign.Center,
            )
            Column(Modifier.panel(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Benefit(stringResource(R.string.benefit_ai))
                Benefit(stringResource(R.string.benefit_spreads))
                Benefit(stringResource(R.string.benefit_limit))
                Benefit(stringResource(R.string.benefit_private))
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (option in purchases.options) {
                    OptionRow(option, isSelected = option == selected) { selectedID = option.id }
                }
            }
            val subscribe = stringResource(R.string.subscribe)
            GoldButton(
                subscribe,
                onClick = {
                    if (activity != null && selected != null) {
                        scope.launch { if (purchases.purchase(activity, selected)) onSubscribed() }
                    }
                },
                enabled = selected != null && !purchases.isLoading,
            ) {
                if (purchases.isLoading) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = Theme.night, strokeWidth = 2.dp)
                } else {
                    Text(subscribe, style = Theme.headline, color = Theme.night)
                }
            }
            purchases.lastError?.let { Text(it, style = Theme.footnote, color = Theme.danger) }
            if (purchases.isSimulated) {
                Text(stringResource(R.string.test_mode_note), style = Theme.footnote, color = Theme.gold)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                LinkButton(stringResource(R.string.restore_purchases), {
                    scope.launch {
                        purchases.restore()
                        if (purchases.isSubscribed) onSubscribed()
                    }
                }, color = Theme.secondaryText)
                LinkButton(stringResource(R.string.terms), { legalDocument = LegalDocument.TERMS }, color = Theme.secondaryText)
                LinkButton(stringResource(R.string.privacy), { legalDocument = LegalDocument.PRIVACY }, color = Theme.secondaryText)
            }
            Text(
                stringResource(R.string.renewal_note),
                style = Theme.caption2, color = Theme.secondaryText, textAlign = TextAlign.Center,
            )
        }
    }

    legalDocument?.let { document ->
        val close = { legalDocument = null }
        StarrySheet(close) {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 12.dp),
                    Arrangement.SpaceBetween, Alignment.CenterVertically,
                ) {
                    Text(stringResource(document.title), Modifier.weight(1f), style = Theme.headline, color = Theme.text)
                    LinkButton(stringResource(R.string.done), close)
                }
                LegalText(document)
            }
        }
    }
}

/** A nearly full-height sheet with the starry background. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StarrySheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    // Read here: the sheet's own window doesn't get the status bar inset.
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = Theme.night,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        StarfieldBackground { Column(Modifier.padding(top = statusBar), content = content) }
    }
}

@Composable
private fun Benefit(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(painterResource(R.drawable.ic_star), null, Modifier.size(22.dp), Theme.gold)
        Text(text, style = Theme.body, color = Theme.text)
    }
}

@Composable
private fun OptionRow(option: SubscriptionOption, isSelected: Boolean, onClick: () -> Unit) {
    val title = when (option.period) {
        Period.MONTHLY -> R.string.monthly
        Period.ANNUAL -> R.string.yearly
        Period.OTHER -> R.string.subscription
    }
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(role = Role.RadioButton, onClick = onClick)
            .semantics { selected = isSelected }
            .background(Theme.surface, Theme.rowShape)
            .border(
                if (isSelected) 2.dp else 1.dp,
                if (isSelected) Theme.gold else Theme.gold.copy(alpha = 0.2f),
                Theme.rowShape,
            )
            .padding(16.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = Theme.bodyStrong, color = Theme.text)
            if (option.period == Period.ANNUAL) {
                Text(stringResource(R.string.best_value), style = Theme.caption, color = Theme.gold)
            }
        }
        Text(option.price, style = Theme.bodyStrong, color = Theme.paleGold)
    }
}
