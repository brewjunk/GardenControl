package nz.brewjunk.gardencontrol.ui.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.HandledBy
import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import nz.brewjunk.gardencontrol.data.model.TaskType
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddTaskDialog(
    plants: List<PlantChoice>,
    shedItems: List<ShedItemEntity>,
    onDismiss: () -> Unit,
    onCreate: (
        plantId: Long,
        propertyId: Long,
        title: String,
        taskType: TaskType,
        instructions: String,
        recurrenceType: RecurrenceType,
        intervalDays: Int?,
        activeMonths: List<Int>,
        handledBy: HandledBy,
        recommendedShedItemId: Long?,
    ) -> Unit,
) {
    var selectedPlant by remember(plants) { mutableStateOf(plants.firstOrNull()) }
    var plantMenuExpanded by remember { mutableStateOf(false) }

    var title by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var taskType by remember { mutableStateOf(TaskType.entries.first()) }
    var recurrenceType by remember { mutableStateOf(RecurrenceType.INTERVAL_DAYS) }
    var intervalDaysText by remember { mutableStateOf("14") }
    var selectedMonths by remember { mutableStateOf(setOf(LocalDate.now().monthValue)) }
    var handledBy by remember { mutableStateOf(HandledBy.OWNER) }

    var selectedShedItem by remember { mutableStateOf<ShedItemEntity?>(null) }
    var shedMenuExpanded by remember { mutableStateOf(false) }

    val canSave = selectedPlant != null && title.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add Care Task",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (plants.isEmpty()) {
                    Text(
                        text = "Add a plant on the Map tab first before creating a custom care task.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    ExposedDropdownMenuBox(
                        expanded = plantMenuExpanded,
                        onExpandedChange = { plantMenuExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = selectedPlant?.let { "${it.displayName} — ${it.propertyName}" }.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Plant") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = plantMenuExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = plantMenuExpanded,
                            onDismissRequest = { plantMenuExpanded = false },
                        ) {
                            plants.forEach { plant ->
                                DropdownMenuItem(
                                    text = { Text("${plant.displayName} — ${plant.propertyName}") },
                                    onClick = {
                                        selectedPlant = plant
                                        plantMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Task title") },
                        placeholder = { Text("e.g., Liquid citrus feed") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(
                        text = "Task type",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TaskType.entries.forEach { type ->
                            FilterChip(
                                selected = taskType == type,
                                onClick = { taskType = type },
                                label = { Text(formatEnumLabel(type.name)) },
                            )
                        }
                    }

                    Text(
                        text = "Recurrence",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        RecurrenceType.entries.forEach { recurrence ->
                            FilterChip(
                                selected = recurrenceType == recurrence,
                                onClick = { recurrenceType = recurrence },
                                label = {
                                    Text(
                                        when (recurrence) {
                                            RecurrenceType.ONE_OFF -> "One-off"
                                            RecurrenceType.INTERVAL_DAYS -> "Every N days"
                                            RecurrenceType.SEASONAL_MONTHS -> "Seasonal"
                                        },
                                    )
                                },
                            )
                        }
                    }

                    when (recurrenceType) {
                        RecurrenceType.INTERVAL_DAYS -> {
                            OutlinedTextField(
                                value = intervalDaysText,
                                onValueChange = { input ->
                                    intervalDaysText = input.filter { it.isDigit() }.take(3)
                                },
                                label = { Text("Repeat every (days)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        RecurrenceType.SEASONAL_MONTHS -> {
                            Text(
                                text = "Active months",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                (1..12).forEach { monthNum ->
                                    val label = Month.of(monthNum).getDisplayName(
                                        TextStyle.SHORT,
                                        LocalConfiguration.current.locales[0],
                                    )
                                    val selected = monthNum in selectedMonths
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            selectedMonths = if (selected && selectedMonths.size > 1) {
                                                selectedMonths - monthNum
                                            } else {
                                                selectedMonths + monthNum
                                            }
                                        },
                                        label = { Text(label) },
                                    )
                                }
                            }
                        }

                        RecurrenceType.ONE_OFF -> Unit
                    }

                    Text(
                        text = "Handled by",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HandledBy.entries.forEach { role ->
                            FilterChip(
                                selected = handledBy == role,
                                onClick = { handledBy = role },
                                label = { Text(formatEnumLabel(role.name)) },
                            )
                        }
                    }

                    if (shedItems.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = shedMenuExpanded,
                            onExpandedChange = { shedMenuExpanded = it },
                        ) {
                            OutlinedTextField(
                                value = selectedShedItem?.name ?: "None",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Use shed supply (optional)") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = shedMenuExpanded)
                                },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth(),
                            )
                            ExposedDropdownMenu(
                                expanded = shedMenuExpanded,
                                onDismissRequest = { shedMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("None") },
                                    onClick = {
                                        selectedShedItem = null
                                        shedMenuExpanded = false
                                    },
                                )
                                shedItems.forEach { item ->
                                    DropdownMenuItem(
                                        text = { Text(item.name) },
                                        onClick = {
                                            selectedShedItem = item
                                            shedMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = instructions,
                        onValueChange = { instructions = it },
                        label = { Text("Instructions (optional)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    val plant = selectedPlant ?: return@Button
                    onCreate(
                        plant.id,
                        plant.propertyId,
                        title,
                        taskType,
                        instructions,
                        recurrenceType,
                        intervalDaysText.toIntOrNull(),
                        selectedMonths.sorted(),
                        handledBy,
                        selectedShedItem?.id,
                    )
                },
            ) {
                Text("Save Task")
            }
        },
    )
}

internal fun formatEnumLabel(raw: String): String {
    return raw
        .lowercase()
        .split('_')
        .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
}

@Preview(showBackground = true)
@Composable
private fun AddTaskDialogPreview() {
    GardenControlTheme {
        AddTaskDialog(
            plants = listOf(
                PlantChoice(1L, 1L, "Meyer Lemon", "Christchurch Home"),
                PlantChoice(2L, 1L, "Feijoa", "Christchurch Home"),
            ),
            shedItems = emptyList(),
            onDismiss = {},
            onCreate = { _, _, _, _, _, _, _, _, _, _ -> },
        )
    }
}
