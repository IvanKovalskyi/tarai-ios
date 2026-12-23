package com.ivankovalskyi.tarai.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.service.ReminderService

@Composable
fun ToggleRow(text: String, checked: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 52.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), style = Theme.body, color = Theme.text)
        Switch(
            checked, null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Theme.night,
                checkedTrackColor = Theme.gold,
                uncheckedThumbColor = Theme.secondaryText,
                uncheckedTrackColor = Theme.surface,
                uncheckedBorderColor = Theme.secondaryText.copy(alpha = 0.5f),
            ),
        )
    }
}

/** The morning reminder switch. Asks for the notification permission, and turns itself off again if refused. */
@Composable
fun ReminderToggle(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appState = LocalContainer.current.appState

    fun finishEnabling() {
        appState.dailyReminderEnabled = ReminderService.canNotify(context)
        if (appState.dailyReminderEnabled) ReminderService.schedule(context)
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { finishEnabling() }
    ToggleRow(stringResource(R.string.morning_reminder), appState.dailyReminderEnabled, modifier) { enabled ->
        appState.dailyReminderEnabled = enabled
        when {
            !enabled -> ReminderService.cancel(context)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> finishEnabling()
        }
    }
}
