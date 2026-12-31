package nz.brewjunk.gardencontrol.ui.schedule

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nz.brewjunk.gardencontrol.data.local.ReminderSettings
import nz.brewjunk.gardencontrol.notifications.NotificationHelper
import nz.brewjunk.gardencontrol.ui.components.JournalCard
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors

private val PresetTimes = listOf(
    7 to 0,
    8 to 0,
    9 to 0,
    12 to 0,
    17 to 0,
    18 to 30,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSettingsSheet(
    settings: ReminderSettings,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var permissionDeniedNote by remember { mutableStateOf(false) }
    var pendingHour by remember(settings) { mutableIntStateOf(settings.hour) }
    var pendingMinute by remember(settings) { mutableIntStateOf(settings.minute) }
    var enabled by remember(settings) { mutableStateOf(settings.enabled) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            enabled = true
            permissionDeniedNote = false
        } else {
            enabled = false
            permissionDeniedNote = true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        ReminderSettingsContent(
            enabled = enabled,
            hour = pendingHour,
            minute = pendingMinute,
            permissionDeniedNote = permissionDeniedNote,
            onToggleEnabled = { wantEnabled ->
                if (!wantEnabled) {
                    enabled = false
                    permissionDeniedNote = false
                } else if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !NotificationHelper.hasNotificationPermission(context)
                ) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    enabled = true
                    permissionDeniedNote = false
                }
            },
            onSelectTime = { h, m ->
                pendingHour = h
                pendingMinute = m
            },
            onCancel = onDismiss,
            onSave = {
                onSave(enabled, pendingHour, pendingMinute)
                onDismiss()
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderSettingsContent(
    enabled: Boolean,
    hour: Int,
    minute: Int,
    permissionDeniedNote: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectTime: (Int, Int) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val botanical = LocalBotanicalColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (enabled) {
                    Icons.Rounded.NotificationsActive
                } else {
                    Icons.Outlined.NotificationsOff
                },
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Daily Garden Reminders",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "One grouped summary for due and overdue owner tasks across your properties.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        JournalCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enable daily notifications",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = if (enabled) {
                            "Scheduled around %02d:%02d daily".format(hour, minute)
                        } else {
                            "No background reminders scheduled"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                )
            }
        }

        if (permissionDeniedNote) {
            Text(
                text = "Notification permission is turned off. You can still use the full schedule offline and enable notifications later in Android Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = botanical.terracottaAccent,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Preferred time",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PresetTimes.forEach { (presetHour, presetMinute) ->
                    val selected = hour == presetHour && minute == presetMinute
                    FilterChip(
                        selected = selected,
                        enabled = enabled,
                        onClick = { onSelectTime(presetHour, presetMinute) },
                        label = { Text("%02d:%02d".format(presetHour, presetMinute)) },
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    enabled = enabled,
                    onClick = {
                        val total = ((hour * 60 + minute) - 30 + 1440) % 1440
                        onSelectTime(total / 60, total % 60)
                    },
                ) { Text("-30 min") }
                Text(
                    text = "%02d:%02d".format(hour, minute),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                OutlinedButton(
                    enabled = enabled,
                    onClick = {
                        val total = (hour * 60 + minute + 30) % 1440
                        onSelectTime(total / 60, total % 60)
                    },
                ) { Text("+30 min") }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
            Button(onClick = onSave) {
                Text("Save")
            }
        }
    }
}

@Preview(showBackground = true, name = "Reminder Settings Light")
@Composable
private fun ReminderSettingsLightPreview() {
    GardenControlTheme(darkTheme = false) {
        Surface {
            ReminderSettingsContent(
                enabled = true,
                hour = 8,
                minute = 0,
                permissionDeniedNote = false,
                onToggleEnabled = {},
                onSelectTime = { _, _ -> },
                onCancel = {},
                onSave = {},
            )
        }
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "Reminder Settings Dark",
)
@Composable
private fun ReminderSettingsDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        Surface {
            ReminderSettingsContent(
                enabled = false,
                hour = 7,
                minute = 0,
                permissionDeniedNote = true,
                onToggleEnabled = {},
                onSelectTime = { _, _ -> },
                onCancel = {},
                onSave = {},
            )
        }
    }
}
