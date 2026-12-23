package com.ivankovalskyi.tarai.feature.settings

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.feature.legal.LegalDocument
import com.ivankovalskyi.tarai.feature.paywall.PaywallSheet
import com.ivankovalskyi.tarai.ui.BackButton
import com.ivankovalskyi.tarai.ui.LocalContainer
import com.ivankovalskyi.tarai.ui.ReminderToggle
import com.ivankovalskyi.tarai.ui.StarryScreen
import com.ivankovalskyi.tarai.ui.Theme
import com.ivankovalskyi.tarai.ui.ToggleRow
import com.ivankovalskyi.tarai.ui.TopBar
import com.ivankovalskyi.tarai.ui.pressable
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit, onLegal: (LegalDocument) -> Unit) {
    val app = LocalContainer.current
    val appState = app.appState
    val purchases = app.purchases
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var showPaywall by rememberSaveable { mutableStateOf(false) }

    StarryScreen {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.settings), start = { BackButton(onBack) })
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Section(stringResource(R.string.subscription)) {
                    if (purchases.isSubscribed) {
                        Row(
                            Modifier.heightIn(min = 52.dp),
                            Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
                        ) {
                            Icon(painterResource(R.drawable.ic_check), null, Modifier.size(22.dp), Theme.gold)
                            Text(stringResource(R.string.subscription_active), style = Theme.body, color = Theme.gold)
                        }
                    } else {
                        ActionRow(stringResource(R.string.get_full_readings)) { showPaywall = true }
                    }
                    Divider()
                    ActionRow(stringResource(R.string.restore_purchases)) { scope.launch { purchases.restore() } }
                    if (purchases.isSimulated && purchases.isSubscribed) {
                        Divider()
                        ActionRow(stringResource(R.string.reset_test_subscription), Theme.danger) {
                            purchases.resetSimulatedSubscription()
                        }
                    }
                }

                Section(stringResource(R.string.atmosphere)) {
                    ToggleRow(stringResource(R.string.card_sounds), appState.soundEnabled) { appState.soundEnabled = it }
                    Divider()
                    ToggleRow(stringResource(R.string.background_music), appState.musicEnabled) {
                        appState.musicEnabled = it
                        app.sounds.setMusic(it)
                    }
                }

                Section(stringResource(R.string.card_of_the_day), stringResource(R.string.reminder_footer)) {
                    ReminderToggle()
                }

                if (purchases.isSimulated && app.config.hasBackend) {
                    // Until RevenueCat is set up, the server only knows a subscriber by this id
                    // being listed in DEV_PREMIUM_USER_IDS.
                    Section(stringResource(R.string.testing), stringResource(R.string.testing_footer)) {
                        SelectionContainer(Modifier.padding(vertical = 14.dp)) {
                            Text(purchases.appUserID, style = Theme.footnote, fontFamily = FontFamily.Monospace, color = Theme.text)
                        }
                        Divider()
                        val label = stringResource(R.string.app_user_id)
                        ActionRow(stringResource(R.string.copy_id)) {
                            scope.launch {
                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, purchases.appUserID)))
                            }
                        }
                        Divider()
                        ActionRow(stringResource(R.string.reset_card_of_day)) { appState.resetCardOfDayForTesting() }
                    }
                }

                Section(stringResource(R.string.about)) {
                    ActionRow(stringResource(R.string.privacy_policy), opensScreen = true) { onLegal(LegalDocument.PRIVACY) }
                    Divider()
                    ActionRow(stringResource(R.string.terms_of_use), opensScreen = true) { onLegal(LegalDocument.TERMS) }
                    Divider()
                    Note(stringResource(R.string.settings_disclaimer))
                    Divider()
                    Note(stringResource(R.string.card_images_credit))
                }
            }
        }
    }

    if (showPaywall) PaywallSheet(onDismiss = { showPaywall = false }, onSubscribed = { showPaywall = false })
}

@Composable
private fun Section(title: String, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title, Modifier.padding(horizontal = 16.dp).semantics { heading() },
            style = Theme.footnote, color = Theme.secondaryText,
        )
        Column(Modifier.fillMaxWidth().background(Theme.surface, Theme.panelShape).padding(horizontal = 16.dp), content = content)
        if (footer != null) {
            Text(footer, Modifier.padding(horizontal = 16.dp), style = Theme.footnote, color = Theme.secondaryText)
        }
    }
}

@Composable
private fun ActionRow(text: String, color: Color = Theme.gold, opensScreen: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(onClick = onClick).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { Text(text, style = Theme.body, color = color) }
        if (opensScreen) Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp), Theme.secondaryText)
    }
}

@Composable
private fun Note(text: String) =
    Text(text, Modifier.padding(vertical = 12.dp), style = Theme.footnote, color = Theme.secondaryText)

@Composable
private fun Divider() = HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
