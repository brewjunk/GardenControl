package nz.brewjunk.gardencontrol.ui.map

import android.content.res.Configuration
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nz.brewjunk.gardencontrol.data.model.PropertyType
import nz.brewjunk.gardencontrol.data.model.TaskType
import nz.brewjunk.gardencontrol.ui.components.JournalCard
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertyEditorSheet(
    form: PropertyFormState,
    onNameChange: (String) -> Unit,
    onTypeChange: (PropertyType) -> Unit,
    onHemisphereChange: (String) -> Unit,
    onClimateZoneChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onToggleTenantTask: (TaskType) -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        PropertyEditorFormContent(
            form = form,
            onNameChange = onNameChange,
            onTypeChange = onTypeChange,
            onHemisphereChange = onHemisphereChange,
            onClimateZoneChange = onClimateZoneChange,
            onNotesChange = onNotesChange,
            onToggleTenantTask = onToggleTenantTask,
            onSave = onSave,
            onDelete = onDelete,
            onDismiss = onDismiss,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PropertyEditorFormContent(
    form: PropertyFormState,
    onNameChange: (String) -> Unit,
    onTypeChange: (PropertyType) -> Unit,
    onHemisphereChange: (String) -> Unit,
    onClimateZoneChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onToggleTenantTask: (TaskType) -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = if (form.isEditing) "Edit Property" else "Add Property",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )

        OutlinedTextField(
            value = form.name,
            onValueChange = onNameChange,
            label = { Text("Property name") },
            placeholder = { Text("e.g., Home, Cashmere Rental") },
            singleLine = true,
            isError = form.nameError != null,
            supportingText = form.nameError?.let { error -> { Text(error) } },
            modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Property type",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PropertyType.entries.forEach { type ->
                    val selected = form.propertyType == type
                    FilterChip(
                        selected = selected,
                        onClick = { onTypeChange(type) },
                        label = { Text(type.displayLabel()) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (type == PropertyType.HOME) {
                                    Icons.Rounded.Home
                                } else {
                                    Icons.Rounded.Apartment
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Hemisphere",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                HemisphereOptions.forEach { option ->
                    FilterChip(
                        selected = form.hemisphere == option,
                        onClick = { onHemisphereChange(option) },
                        label = { Text(option) },
                    )
                }
            }
        }

        OutlinedTextField(
            value = form.climateZone,
            onValueChange = onClimateZoneChange,
            label = { Text("Climate zone") },
            placeholder = { Text("Temperate Oceanic — Christchurch, NZ") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (form.propertyType == PropertyType.RENTAL) {
            JournalCard(
                accentColor = LocalBotanicalColors.current.terracottaAccent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Tenant-handled tasks",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Checked jobs will be tagged as handled by the tenant instead of triggering owner reminders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    TenantAssignableTasks.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { taskType ->
                                val checked = taskType in form.tenantHandledTasks
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onToggleTenantTask(taskType) }
                                        .padding(vertical = 2.dp),
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { onToggleTenantTask(taskType) },
                                    )
                                    Text(
                                        text = taskType.displayLabel(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = form.notes,
            onValueChange = onNotesChange,
            label = { Text("Notes (optional)") },
            placeholder = { Text("Soil notes, irrigation access, tenant contact notes...") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )

        if (form.isEditing && onDelete != null) {
            HorizontalDivider(color = LocalBotanicalColors.current.inkBorder)
            TextButton(
                onClick = onDelete,
                modifier = Modifier.align(Alignment.Start),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Delete property",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !form.isSaving,
            ) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onSave,
                enabled = !form.isSaving,
            ) {
                if (form.isSaving) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (form.isEditing) "Save changes" else "Add property")
            }
        }
    }
}

@Preview(showBackground = true, name = "PropertyEditor Rental Light")
@Composable
private fun PropertyEditorRentalLightPreview() {
    GardenControlTheme(darkTheme = false) {
        Surface {
            PropertyEditorFormContent(
                form = PropertyFormState(
                    id = 2L,
                    name = "Cashmere Rental",
                    propertyType = PropertyType.RENTAL,
                    tenantHandledTasks = setOf(TaskType.MOW, TaskType.WATER),
                    notes = "Side gate unlocked on Mondays.",
                ),
                onNameChange = {},
                onTypeChange = {},
                onHemisphereChange = {},
                onClimateZoneChange = {},
                onNotesChange = {},
                onToggleTenantTask = {},
                onSave = {},
                onDelete = {},
                onDismiss = {},
            )
        }
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "PropertyEditor Home Dark",
)
@Composable
private fun PropertyEditorHomeDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        Surface {
            PropertyEditorFormContent(
                form = PropertyFormState(
                    name = "Home Garden",
                    propertyType = PropertyType.HOME,
                ),
                onNameChange = {},
                onTypeChange = {},
                onHemisphereChange = {},
                onClimateZoneChange = {},
                onNotesChange = {},
                onToggleTenantTask = {},
                onSave = {},
                onDelete = null,
                onDismiss = {},
            )
        }
    }
}
