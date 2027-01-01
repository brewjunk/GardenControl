package nz.brewjunk.gardencontrol.ui.plant

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import nz.brewjunk.gardencontrol.data.local.PropertyEntity
import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.CanopySize
import nz.brewjunk.gardencontrol.data.model.HandledBy
import nz.brewjunk.gardencontrol.data.model.PlantArchetype
import nz.brewjunk.gardencontrol.data.model.PropertyType
import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus
import nz.brewjunk.gardencontrol.data.model.TaskType
import nz.brewjunk.gardencontrol.di.AppContainer
import nz.brewjunk.gardencontrol.domain.NormalizedMapPoint
import nz.brewjunk.gardencontrol.domain.TaskScheduleCalculator
import nz.brewjunk.gardencontrol.ui.components.BotanicalEmptyState
import nz.brewjunk.gardencontrol.ui.components.BotanicalIllustration
import nz.brewjunk.gardencontrol.ui.components.JournalCard
import nz.brewjunk.gardencontrol.ui.components.rememberPhotoCaptureLaunchers
import nz.brewjunk.gardencontrol.ui.map.MapPlantMarker
import nz.brewjunk.gardencontrol.ui.map.MockCartoonGardenCanvas
import nz.brewjunk.gardencontrol.ui.map.PlantMarkerCanvas
import nz.brewjunk.gardencontrol.ui.map.PropertyMapCanvas
import nz.brewjunk.gardencontrol.ui.map.displayLabel
import nz.brewjunk.gardencontrol.ui.map.parseHexColor
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt


private val CuratedPrimarySwatches = listOf(
    "#2C4A34", "#388E3C", "#558B2F", "#689F38",
    "#26A69A", "#D81B60", "#B85D3B", "#7B1FA2",
)

private val CuratedAccentSwatches = listOf(
    "#FDD835", "#FFB300", "#EF5350", "#F48FB1",
    "#81C784", "#D84315", "#FFCA28", "#EDE6D6",
)


@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReviewAndSaveStep(
    photoPath: String?,
    property: PropertyEntity?,
    form: AddPlantReviewForm,
    availableShedItems: List<ShedItemEntity>,
    isSaving: Boolean,
    callbacks: AddPlantReviewCallbacks,
) {
    val botanical = LocalBotanicalColors.current
    val primarySwatches = remember(form.primaryColorHex) {
        (listOf(form.primaryColorHex) + CuratedPrimarySwatches)
            .map { it.uppercase() }
            .distinct()
    }
    val accentSwatches = remember(form.accentColorHex) {
        (listOf(form.accentColorHex) + CuratedAccentSwatches)
            .map { it.uppercase() }
            .distinct()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Field-Journal Header Preview Card
            item(key = "header_preview") {
                JournalCard(
                    accentColor = MaterialTheme.colorScheme.primary,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!photoPath.isNullOrBlank()) {
                            AsyncImage(
                                model = File(photoPath),
                                contentDescription = "Captured plant photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, botanical.inkBorder, RoundedCornerShape(14.dp)),
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = form.commonName.ifBlank { "Unnamed Plant" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (form.scientificName.isNotBlank()) {
                                Text(
                                    text = form.scientificName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = form.healthStatus.ifBlank { "Healthy" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                                form.confidence?.let { conf ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                    ) {
                                        Text(
                                            text = "${(conf * 100).roundToInt()}% AI match",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }

                        PlantMarkerCanvas(
                            archetype = form.archetype,
                            primaryColorHex = form.primaryColorHex,
                            accentColorHex = form.accentColorHex,
                            canopySize = form.canopySize,
                            enableBreezeSway = false,
                        )
                    }
                }
            }

            // 2. Identity Fields
            item(key = "identity_fields") {
                JournalCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Plant Identity",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = form.commonName,
                            onValueChange = callbacks.onCommonNameChange,
                            label = { Text("Common Name *") },
                            placeholder = { Text("e.g., Meyer Lemon") },
                            isError = form.commonNameError != null,
                            supportingText = form.commonNameError?.let { err -> { Text(err) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = form.scientificName,
                            onValueChange = callbacks.onScientificNameChange,
                            label = { Text("Scientific Name") },
                            placeholder = { Text("e.g., Citrus Ã— meyeri") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = form.nickname,
                            onValueChange = callbacks.onNicknameChange,
                            label = { Text("Nickname (Optional)") },
                            placeholder = { Text("e.g., Deck Lemon Tree") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 3. Map Marker Appearance (Archetype, Canopy Size, Swatches)
            item(key = "marker_appearance") {
                JournalCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Map Marker Style",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(PlantArchetype.entries) { archetype ->
                                val selected = form.archetype == archetype
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            botanical.inkBorder
                                        },
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { callbacks.onSelectArchetype(archetype) },
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    ) {
                                        PlantMarkerCanvas(
                                            archetype = archetype,
                                            primaryColorHex = form.primaryColorHex,
                                            accentColorHex = form.accentColorHex,
                                            canopySize = CanopySize.SMALL,
                                            enableBreezeSway = false,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = archetype.displayLabel(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Canopy:",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            CanopySize.entries.forEach { size ->
                                FilterChip(
                                    selected = form.canopySize == size,
                                    onClick = { callbacks.onSelectCanopySize(size) },
                                    label = {
                                        Text(
                                            size.name.lowercase(Locale.US)
                                                .replaceFirstChar { it.uppercase() },
                                        )
                                    },
                                )
                            }
                        }

                        ColorSwatchRow(
                            title = "Foliage / Primary Color",
                            swatches = primarySwatches,
                            selectedHex = form.primaryColorHex,
                            onSelectHex = callbacks.onSelectPrimaryColor,
                        )
                        ColorSwatchRow(
                            title = "Fruit / Bloom Accent",
                            swatches = accentSwatches,
                            selectedHex = form.accentColorHex,
                            onSelectHex = callbacks.onSelectAccentColor,
                        )
                    }
                }
            }

            // 4. Care Guide Card
            item(key = "care_guide") {
                JournalCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Botanical Care Notes",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = form.healthStatus,
                            onValueChange = callbacks.onHealthStatusChange,
                            label = { Text("Visible Health") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = form.aiSummary,
                            onValueChange = callbacks.onAiSummaryChange,
                            label = { Text("Field Summary") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = form.sunNeeds,
                                onValueChange = callbacks.onSunNeedsChange,
                                label = { Text("Sun") },
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = form.waterNeeds,
                                onValueChange = callbacks.onWaterNeedsChange,
                                label = { Text("Water") },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = form.soilNeeds,
                            onValueChange = callbacks.onSoilNeedsChange,
                            label = { Text("Soil") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = form.pruningGuide,
                            onValueChange = callbacks.onPruningGuideChange,
                            label = { Text("Pruning Routine") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = form.feedingGuide,
                            onValueChange = callbacks.onFeedingGuideChange,
                            label = { Text("Budget-First Feeding Guide") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 5. Suggested Care Tasks Section Header
            item(key = "tasks_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Suggested Care Timetable",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Toggle tasks, swap shed items, or adjust owner/tenant tags before saving.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(
                        onClick = callbacks.onAddCustomTask,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Task")
                    }
                }
            }

            // 6. Editable Task Cards
            items(form.tasks, key = { it.localId }) { task ->
                EditableCareTaskCard(
                    task = task,
                    availableShedItems = availableShedItems,
                    showTenantToggle = property?.propertyType == PropertyType.RENTAL ||
                        task.handledBy == HandledBy.TENANT,
                    onToggleSelected = { callbacks.onToggleTaskSelected(task.localId) },
                    onTitleChange = { callbacks.onTaskTitleChange(task.localId, it) },
                    onInstructionsChange = { callbacks.onTaskInstructionsChange(task.localId, it) },
                    onToggleHandledBy = { callbacks.onToggleTaskHandledBy(task.localId) },
                    onAssignShedItem = { callbacks.onAssignTaskShedItem(task.localId, it) },
                    onRemove = { callbacks.onRemoveTask(task.localId) },
                )
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        // Persistent Save Bar
        Surface(
            color = botanical.paperCard,
            border = BorderStroke(1.dp, botanical.inkBorder),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val activeTaskCount = form.tasks.count { it.isSelected && it.title.isNotBlank() }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = form.commonName.ifBlank { "Ready to plant" },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$activeTaskCount scheduled ${if (activeTaskCount == 1) "task" else "tasks"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Button(
                    onClick = callbacks.onSavePlant,
                    enabled = !isSaving,
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Saving...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save to Map")
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchRow(
    title: String,
    swatches: List<String>,
    selectedHex: String,
    onSelectHex: (String) -> Unit,
) {
    val botanical = LocalBotanicalColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(swatches) { hex ->
                val isSelected = hex.equals(selectedHex, ignoreCase = true)
                val color = parseHexColor(hex, Color(0xFF4CAF50))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                botanical.inkBorder
                            },
                            shape = CircleShape,
                        )
                        .clickable { onSelectHex(hex) },
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected color",
                            tint = if (color.luminance() > 0.5f) {
                                Color(0xFF1E2920)
                            } else {
                                Color.White
                            },
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditableCareTaskCard(
    task: EditableCareTask,
    availableShedItems: List<ShedItemEntity>,
    showTenantToggle: Boolean,
    onToggleSelected: () -> Unit,
    onTitleChange: (String) -> Unit,
    onInstructionsChange: (String) -> Unit,
    onToggleHandledBy: () -> Unit,
    onAssignShedItem: (ShedItemEntity?) -> Unit,
    onRemove: () -> Unit,
) {
    val botanical = LocalBotanicalColors.current
    var showShedMenu by remember { mutableStateOf(false) }

    val matchedItem = remember(task.matchedShedItemId, availableShedItems) {
        task.matchedShedItemId?.let { id -> availableShedItems.firstOrNull { it.id == id } }
    }
    val accentColor = when {
        !task.isSelected -> botanical.inkBorder
        matchedItem != null -> MaterialTheme.colorScheme.primary
        task.requiresPurchase -> botanical.terracottaAccent
        else -> botanical.marigoldAccent
    }

    JournalCard(
        accentColor = accentColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = task.isSelected,
                    onCheckedChange = { onToggleSelected() },
                )
                OutlinedTextField(
                    value = task.title,
                    onValueChange = onTitleChange,
                    label = { Text("Task Title") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remove task",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedTextField(
                value = task.instructions,
                onValueChange = onInstructionsChange,
                label = { Text("Instructions") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp),
            )

            // Metadata chips: Type, Recurrence, Owner/Tenant
            FlowRow(
                modifier = Modifier.padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = task.taskType.displayLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = TaskScheduleCalculator.formatRecurrenceSummary(
                                recurrenceType = task.recurrenceType,
                                intervalDays = task.intervalDays,
                                activeMonths = task.activeMonths,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (showTenantToggle) {
                    val isTenant = task.handledBy == HandledBy.TENANT
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isTenant) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleHandledBy),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = if (isTenant) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Text(
                                text = if (isTenant) "Tenant" else "Owner",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isTenant) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            // Budget-First Shed Match / Purchase Flag Row
            Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                val badgeBg = when {
                    matchedItem != null -> MaterialTheme.colorScheme.primaryContainer
                    task.requiresPurchase -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                }
                val badgeFg = when {
                    matchedItem != null -> MaterialTheme.colorScheme.onPrimaryContainer
                    task.requiresPurchase -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val badgeIcon = when {
                    matchedItem != null -> Icons.Outlined.Inventory2
                    task.requiresPurchase -> Icons.Outlined.ShoppingBag
                    else -> Icons.Outlined.Inventory2
                }
                val badgeLabel = when {
                    matchedItem != null -> {
                        val stockPrefix = if (matchedItem.stockStatus == StockStatus.LOW) {
                            "Low in Shed"
                        } else {
                            "In Shed"
                        }
                        "$stockPrefix: ${matchedItem.name}"
                    }
                    task.requiresPurchase -> "Purchase Needed"
                    else -> "DIY / No product needed"
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, botanical.inkBorder.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = availableShedItems.isNotEmpty() || matchedItem != null) {
                            showShedMenu = true
                        },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg,
                        )
                        if (availableShedItems.isNotEmpty() || matchedItem != null) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Change shed item",
                                tint = badgeFg,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = showShedMenu,
                    onDismissRequest = { showShedMenu = false },
                    containerColor = botanical.paperCard,
                ) {
                    DropdownMenuItem(
                        text = { Text("No shed item (DIY / manual)") },
                        onClick = {
                            showShedMenu = false
                            onAssignShedItem(null)
                        },
                    )
                    if (availableShedItems.isNotEmpty()) {
                        HorizontalDivider(color = botanical.inkBorder)
                        availableShedItems.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        val detail = listOfNotNull(
                                            if (item.stockStatus == StockStatus.LOW) "Low stock" else "In stock",
                                            item.activeIngredientsOrNpk?.takeIf { it.isNotBlank() },
                                        ).joinToString(" Â· ")
                                        Text(
                                            text = detail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                onClick = {
                                    showShedMenu = false
                                    onAssignShedItem(item)
                                },
                            )
                        }
                    }
                }
            }

            if (matchedItem == null && task.requiresPurchase && !task.suggestedProductNote.isNullOrBlank()) {
                Text(
                    text = "Why buy: ${task.suggestedProductNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
            }
        }
    }
}
