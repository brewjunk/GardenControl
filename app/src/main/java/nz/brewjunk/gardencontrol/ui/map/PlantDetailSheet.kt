package nz.brewjunk.gardencontrol.ui.map

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import nz.brewjunk.gardencontrol.data.local.CareLogEntity
import nz.brewjunk.gardencontrol.data.local.CareTaskEntity
import nz.brewjunk.gardencontrol.data.local.GardenJsonCodec
import nz.brewjunk.gardencontrol.data.local.PlantDetailRecord
import nz.brewjunk.gardencontrol.data.local.PlantEntity
import nz.brewjunk.gardencontrol.data.local.PlantPhotoEntity
import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.CanopySize
import nz.brewjunk.gardencontrol.data.model.CareLogType
import nz.brewjunk.gardencontrol.data.model.HandledBy
import nz.brewjunk.gardencontrol.data.model.PlantArchetype
import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus
import nz.brewjunk.gardencontrol.data.model.TaskType
import nz.brewjunk.gardencontrol.domain.TaskScheduleCalculator
import nz.brewjunk.gardencontrol.ui.components.JournalCard
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val SHORT_DATE_PATTERN = "d MMM"
private const val LOG_DATE_PATTERN = "d MMM yyyy"
private val MonthShortLabels = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)

private enum class QuickLogDialogMode { NOTE, HARVEST }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlantDetailSheet(
    detail: PlantDetailRecord,
    shedItems: List<ShedItemEntity>,
    isAddingPhoto: Boolean,
    isRecheckingHealth: Boolean,
    healthRecheckError: String?,
    onDismiss: () -> Unit,
    onAddPhotoClick: () -> Unit,
    onRecheckHealthClick: () -> Unit,
    onDismissHealthRecheckError: () -> Unit,
    onMarkTaskDone: (Long) -> Unit,
    onAddQuickLog: (CareLogType, String, String?, Long?) -> Unit,
    onMoveOnMapClick: () -> Unit,
    onDeletePlantClick: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val botanical = LocalBotanicalColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        PlantDetailSheetBody(
            detail = detail,
            shedItems = shedItems,
            isAddingPhoto = isAddingPhoto,
            isRecheckingHealth = isRecheckingHealth,
            healthRecheckError = healthRecheckError,
            onAddPhotoClick = onAddPhotoClick,
            onRecheckHealthClick = onRecheckHealthClick,
            onDismissHealthRecheckError = onDismissHealthRecheckError,
            onMarkTaskDone = onMarkTaskDone,
            onAddQuickLog = onAddQuickLog,
            onMoveOnMapClick = onMoveOnMapClick,
            onDeletePlantClick = onDeletePlantClick,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlantDetailSheetBody(
    detail: PlantDetailRecord,
    shedItems: List<ShedItemEntity>,
    isAddingPhoto: Boolean,
    isRecheckingHealth: Boolean,
    healthRecheckError: String?,
    onAddPhotoClick: () -> Unit,
    onRecheckHealthClick: () -> Unit,
    onDismissHealthRecheckError: () -> Unit,
    onMarkTaskDone: (Long) -> Unit,
    onAddQuickLog: (CareLogType, String, String?, Long?) -> Unit,
    onMoveOnMapClick: () -> Unit,
    onDeletePlantClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val botanical = LocalBotanicalColors.current
    val plant = detail.plant
    val shedItemsById = remember(shedItems) { shedItems.associateBy { it.id } }
    val sortedPhotos = remember(detail.photos) {
        detail.photos.sortedWith(
            compareByDescending<PlantPhotoEntity> { it.isPrimary }
                .thenByDescending { it.takenAt },
        )
    }
    val upcomingTasks = remember(detail.tasks) {
        detail.tasks
            .filter { it.isEnabled }
            .sortedBy { it.nextDueAt }
    }
    val sortedLogs = remember(detail.logs) {
        detail.logs.sortedByDescending { it.loggedAt }
    }
    val linkedShedItems = remember(upcomingTasks, shedItemsById) {
        upcomingTasks
            .mapNotNull { it.recommendedShedItemId?.let(shedItemsById::get) }
            .distinctBy { it.id }
    }

    var quickLogMode by remember { mutableStateOf<QuickLogDialogMode?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Photo gallery header
        PlantPhotoGalleryHeader(
            plant = plant,
            photos = sortedPhotos,
        )

        // Photo & Health Re-check action row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onAddPhotoClick,
                enabled = !isAddingPhoto && !isRecheckingHealth,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddAPhoto,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isAddingPhoto) "Saving..." else "Add Photo",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledTonalButton(
                onClick = onRecheckHealthClick,
                enabled = !isAddingPhoto && !isRecheckingHealth,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            ) {
                if (isRecheckingHealth) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.HealthAndSafety,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isRecheckingHealth) "Checking..." else "Re-check Health",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        AnimatedVisibility(visible = isRecheckingHealth || isAddingPhoto) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp)),
            )
        }

        AnimatedVisibility(visible = healthRecheckError != null) {
            JournalCard(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                cornerRadius = 16.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = healthRecheckError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismissHealthRecheckError,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss error",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // 2. Species & Health header
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plant.nickname?.takeIf { it.isNotBlank() } ?: plant.commonName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (!plant.nickname.isNullOrBlank()) {
                        Text(
                            text = plant.commonName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (plant.scientificName.isNotBlank()) {
                        Text(
                            text = plant.scientificName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                HealthStatusPill(status = plant.healthStatus)
            }

            Text(
                text = plant.archetype.displayLabel(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (plant.aiSummary.isNotBlank()) {
            JournalCard(accentColor = MaterialTheme.colorScheme.primary) {
                Text(
                    text = plant.aiSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        // 3. Care Conditions Grid (Sun, Water, Soil)
        if (plant.sunNeeds.isNotBlank() || plant.waterNeeds.isNotBlank() || plant.soilNeeds.isNotBlank()) {
            SectionHeading("Care Conditions")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CareConditionTile(
                    icon = Icons.Rounded.WbSunny,
                    label = "Sun",
                    value = plant.sunNeeds.ifBlank { "—" },
                    iconTint = botanical.marigoldAccent,
                    modifier = Modifier.weight(1f),
                )
                CareConditionTile(
                    icon = Icons.Rounded.WaterDrop,
                    label = "Water",
                    value = plant.waterNeeds.ifBlank { "—" },
                    iconTint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
            if (plant.soilNeeds.isNotBlank()) {
                CareConditionTile(
                    icon = Icons.Rounded.Terrain,
                    label = "Soil",
                    value = plant.soilNeeds,
                    iconTint = botanical.terracottaAccent,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 4. Pruning, Feeding & Shed-Smart Tips
        if (plant.pruningGuide.isNotBlank() || plant.feedingGuide.isNotBlank() || linkedShedItems.isNotEmpty()) {
            SectionHeading("Seasonal Routines")
            JournalCard {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (plant.pruningGuide.isNotBlank()) {
                        RoutineRow(
                            icon = Icons.Rounded.ContentCut,
                            title = "Pruning",
                            body = plant.pruningGuide,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (plant.pruningGuide.isNotBlank() && plant.feedingGuide.isNotBlank()) {
                        HorizontalDivider(color = botanical.inkBorder.copy(alpha = 0.6f))
                    }
                    if (plant.feedingGuide.isNotBlank()) {
                        RoutineRow(
                            icon = Icons.Rounded.Restaurant,
                            title = "Feeding",
                            body = plant.feedingGuide,
                            tint = botanical.marigoldAccent,
                        )
                    }
                    if (linkedShedItems.isNotEmpty()) {
                        HorizontalDivider(color = botanical.inkBorder.copy(alpha = 0.6f))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Shed-Smart Matches",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                linkedShedItems.forEach { item ->
                                    val stockColor = if (item.stockStatus == StockStatus.LOW) {
                                        botanical.marigoldAccent
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = stockColor.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, stockColor.copy(alpha = 0.35f)),
                                    ) {
                                        Text(
                                            text = buildString {
                                                append(item.name)
                                                if (item.stockStatus == StockStatus.LOW) append(" · Low")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Upcoming Tasks
        SectionHeading(
            title = "Upcoming Tasks",
            trailing = if (upcomingTasks.isNotEmpty()) "${upcomingTasks.size} active" else null,
        )
        if (upcomingTasks.isEmpty()) {
            JournalCard {
                Text(
                    text = "All scheduled care tasks are up to date.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                upcomingTasks.forEach { task ->
                    PlantTaskRowCard(
                        task = task,
                        shedItemName = task.recommendedShedItemId?.let { shedItemsById[it]?.name },
                        onMarkDone = { onMarkTaskDone(task.id) },
                    )
                }
            }
        }

        // 6. Care & Harvest Log
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeading(title = "Care & Harvest Log")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { quickLogMode = QuickLogDialogMode.NOTE },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Note")
                }
                FilledTonalButton(
                    onClick = { quickLogMode = QuickLogDialogMode.HARVEST },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Agriculture,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Harvest")
                }
            }
        }

        if (sortedLogs.isEmpty()) {
            JournalCard {
                Text(
                    text = "No care entries yet. Tap Mark Done on a task or log a note or harvest.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sortedLogs.forEach { log ->
                    CareLogRowCard(
                        log = log,
                        shedItemName = log.shedItemUsedId?.let { shedItemsById[it]?.name },
                    )
                }
            }
        }

        // 7. Plant Management Actions
        HorizontalDivider(
            color = botanical.inkBorder.copy(alpha = 0.7f),
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onMoveOnMapClick,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenWith,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Move on Map")
            }
            OutlinedButton(
                onClick = onDeletePlantClick,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete Plant")
            }
        }
    }

    if (quickLogMode != null) {
        QuickCareLogDialog(
            mode = quickLogMode!!,
            shedItems = shedItems,
            onDismiss = { quickLogMode = null },
            onSave = { notes, harvestYield, shedItemId ->
                val type = if (quickLogMode == QuickLogDialogMode.HARVEST) {
                    CareLogType.HARVEST
                } else {
                    CareLogType.NOTE
                }
                onAddQuickLog(type, notes, harvestYield, shedItemId)
                quickLogMode = null
            },
        )
    }
}

@Composable
private fun PlantPhotoGalleryHeader(
    plant: PlantEntity,
    photos: List<PlantPhotoEntity>,
) {
    val botanical = LocalBotanicalColors.current

    if (photos.isEmpty()) {
        JournalCard(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            cornerRadius = 22.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlantMarkerCanvas(
                        archetype = plant.archetype,
                        primaryColorHex = plant.primaryColorHex,
                        accentColorHex = plant.accentColorHex,
                        canopySize = CanopySize.LARGE,
                        dueTaskCount = 0,
                        enableBreezeSway = false,
                    )
                    Text(
                        text = "No photos yet",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { photos.size })
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(212.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(botanical.paperCard),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val photo = photos[page]
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = File(photo.filePath),
                    contentDescription = photo.caption ?: plant.commonName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                val captionText = photo.caption?.takeIf { it.isNotBlank() }
                    ?: formatEpochDate(photo.takenAt, SHORT_DATE_PATTERN)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, botanical.inkBorder.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = captionText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        if (photos.size > 1) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${photos.size}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionHeading(
    title: String,
    trailing: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HealthStatusPill(status: String) {
    val botanical = LocalBotanicalColors.current
    val lower = status.lowercase(LocalConfiguration.current.locales[0])
    val pillColor = when {
        "healthy" in lower || "thriving" in lower || "vigorous" in lower ->
            MaterialTheme.colorScheme.primary
        "critical" in lower || "severe" in lower || "pest" in lower || "rot" in lower ->
            MaterialTheme.colorScheme.error
        else -> botanical.marigoldAccent
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = pillColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, pillColor.copy(alpha = 0.45f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(pillColor, CircleShape),
            )
            Text(
                text = status.ifBlank { "Healthy" },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CareConditionTile(
    icon: ImageVector,
    label: String,
    value: String,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    JournalCard(
        cornerRadius = 16.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun RoutineRow(
    icon: ImageVector,
    title: String,
    body: String,
    tint: Color,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlantTaskRowCard(
    task: CareTaskEntity,
    shedItemName: String?,
    onMarkDone: () -> Unit,
) {
    val botanical = LocalBotanicalColors.current
    val today = remember { LocalDate.now() }
    val dueDate = remember(task.nextDueAt) {
        TaskScheduleCalculator.toLocalDate(task.nextDueAt)
    }
    val isOverdue = dueDate.isBefore(today)
    val isDueToday = dueDate.isEqual(today)
    val accent = when {
        isOverdue -> botanical.terracottaAccent
        isDueToday -> botanical.marigoldAccent
        else -> MaterialTheme.colorScheme.primary
    }

    JournalCard(
        accentColor = accent,
        cornerRadius = 18.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val locale = LocalConfiguration.current.locales[0]
                    val shortDateFormatter = remember(locale) {
                        DateTimeFormatter.ofPattern(SHORT_DATE_PATTERN, locale)
                    }
                    Text(
                        text = buildString {
                            append(
                                when {
                                    isOverdue -> "Overdue · ${dueDate.format(shortDateFormatter)}"
                                    isDueToday -> "Due today"
                                    else -> "Due ${dueDate.format(shortDateFormatter)}"
                                },
                            )
                            append(" · ")
                            append(formatRecurrenceLabel(task))
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverdue) {
                            botanical.terracottaAccent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onMarkDone,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Mark Done", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (task.instructions.isNotBlank()) {
                Text(
                    text = task.instructions,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (task.handledBy == HandledBy.TENANT) {
                    TaskBadgeChip(
                        label = "Tenant task",
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                if (!shedItemName.isNullOrBlank()) {
                    TaskBadgeChip(
                        label = "Shed: $shedItemName",
                        icon = Icons.Rounded.Inventory2,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else if (task.requiresPurchase) {
                    TaskBadgeChip(
                        label = task.suggestedProductNote?.takeIf { it.isNotBlank() }
                            ?: "Purchase needed",
                        icon = Icons.Outlined.ShoppingBag,
                        color = botanical.terracottaAccent,
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskBadgeChip(
    label: String,
    color: Color,
    icon: ImageVector? = null,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.13f),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CareLogRowCard(
    log: CareLogEntity,
    shedItemName: String?,
) {
    val botanical = LocalBotanicalColors.current
    val (icon, tint, typeLabel) = when (log.logType) {
        CareLogType.TASK_DONE -> Triple(
            Icons.Rounded.CheckCircle,
            MaterialTheme.colorScheme.primary,
            "Completed",
        )
        CareLogType.HARVEST -> Triple(
            Icons.Rounded.Agriculture,
            botanical.marigoldAccent,
            "Harvest",
        )
        CareLogType.HEALTH_CHECK -> Triple(
            Icons.Rounded.MedicalServices,
            botanical.terracottaAccent,
            "Health Check",
        )
        CareLogType.NOTE -> Triple(
            Icons.Outlined.EditNote,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "Note",
        )
    }

    JournalCard(cornerRadius = 16.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(tint.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = formatEpochDate(log.loggedAt, LOG_DATE_PATTERN),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (log.notes.isNotBlank()) {
                    Text(
                        text = log.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!log.harvestYield.isNullOrBlank() || !shedItemName.isNullOrBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!log.harvestYield.isNullOrBlank()) {
                            TaskBadgeChip(
                                label = "Yield: ${log.harvestYield}",
                                color = botanical.marigoldAccent,
                            )
                        }
                        if (!shedItemName.isNullOrBlank()) {
                            TaskBadgeChip(
                                label = shedItemName,
                                icon = Icons.Rounded.Inventory2,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCareLogDialog(
    mode: QuickLogDialogMode,
    shedItems: List<ShedItemEntity>,
    onDismiss: () -> Unit,
    onSave: (notes: String, harvestYield: String?, shedItemId: Long?) -> Unit,
) {
    var notes by remember { mutableStateOf("") }
    var harvestYield by remember { mutableStateOf("") }
    var selectedShedItemId by remember { mutableStateOf<Long?>(null) }
    val availableShedItems = remember(shedItems) {
        shedItems.filter { it.stockStatus != StockStatus.EMPTY }
    }
    val canSave = if (mode == QuickLogDialogMode.HARVEST) {
        harvestYield.trim().isNotEmpty() || notes.trim().isNotEmpty()
    } else {
        notes.trim().isNotEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (mode == QuickLogDialogMode.HARVEST) "Log Harvest" else "Add Care Note")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (mode == QuickLogDialogMode.HARVEST) {
                    OutlinedTextField(
                        value = harvestYield,
                        onValueChange = { harvestYield = it },
                        label = { Text("Yield (optional)") },
                        placeholder = { Text("e.g., 12 ripe lemons, 450g") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = {
                        Text(if (mode == QuickLogDialogMode.HARVEST) "Notes" else "Observation or action")
                    },
                    placeholder = {
                        Text(
                            if (mode == QuickLogDialogMode.HARVEST) {
                                "Sweet flavour, plenty of flowers left..."
                            } else {
                                "Pinched back shoots, soil felt damp..."
                            },
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (mode == QuickLogDialogMode.NOTE && availableShedItems.isNotEmpty()) {
                    Text(
                        text = "Shed item used (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableShedItems, key = { it.id }) { item ->
                            FilterChip(
                                selected = selectedShedItemId == item.id,
                                onClick = {
                                    selectedShedItemId = if (selectedShedItemId == item.id) null else item.id
                                },
                                label = { Text(item.name, maxLines = 1) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        notes,
                        harvestYield.takeIf { mode == QuickLogDialogMode.HARVEST && it.isNotBlank() },
                        if (mode == QuickLogDialogMode.NOTE) selectedShedItemId else null,
                    )
                },
                enabled = canSave,
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

private fun formatRecurrenceLabel(task: CareTaskEntity): String =
    when (task.recurrenceType) {
        RecurrenceType.ONE_OFF -> "One-off"
        RecurrenceType.INTERVAL_DAYS -> {
            val days = task.intervalDays ?: 14
            "Every $days ${if (days == 1) "day" else "days"}"
        }
        RecurrenceType.SEASONAL_MONTHS -> {
            val months = GardenJsonCodec.decodeMonths(task.activeMonthsJson)
            if (months.isEmpty()) {
                "Seasonal"
            } else {
                months.joinToString(", ") { MonthShortLabels[(it - 1).coerceIn(0, 11)] }
            }
        }
    }

private fun formatEpochDate(epochMillis: Long, pattern: String): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))

private val PreviewShedItems = listOf(
    ShedItemEntity(
        id = 10L,
        name = "Nitrophoska Extra",
        brand = "Yates",
        category = ShedCategory.FERTILIZER,
        activeIngredientsOrNpk = "NPK 12-5-14",
        stockStatus = StockStatus.IN_STOCK,
    ),
    ShedItemEntity(
        id = 11L,
        name = "Neem Oil",
        brand = "Kiwicare",
        category = ShedCategory.SPRAY_PEST,
        stockStatus = StockStatus.LOW,
    ),
)

private val PreviewPlantDetail = PlantDetailRecord(
    plant = PlantEntity(
        id = 1L,
        propertyId = 1L,
        commonName = "Meyer Lemon",
        scientificName = "Citrus × meyeri",
        nickname = "Backyard Lemon",
        archetype = PlantArchetype.FRUIT_TREE,
        primaryColorHex = "#388E3C",
        accentColorHex = "#FDD835",
        canopySize = CanopySize.LARGE,
        mapX = 0.25f,
        mapY = 0.18f,
        sunNeeds = "Full sun, 6+ hrs daily",
        waterNeeds = "Deep soak twice weekly in summer",
        soilNeeds = "Free-draining, slightly acidic with compost mulch",
        pruningGuide = "Thin crossing interior shoots after fruiting in late spring.",
        feedingGuide = "Feed lightly in spring and late summer with Nitrophoska Extra.",
        healthStatus = "Healthy",
        aiSummary = "Compact citrus tree thriving against the sunny north fence. Keep clear of couch grass around the dripline.",
    ),
    photos = emptyList(),
    tasks = listOf(
        CareTaskEntity(
            id = 1L,
            plantId = 1L,
            propertyId = 1L,
            title = "Summer Citrus Feed",
            taskType = TaskType.FEED,
            instructions = "Scatter 35g of Nitrophoska Extra around the dripline and water in deeply.",
            recommendedShedItemId = 10L,
            recurrenceType = RecurrenceType.SEASONAL_MONTHS,
            activeMonthsJson = "[2,9,11]",
            nextDueAt = TaskScheduleCalculator.startOfDayEpochMillis(LocalDate.now().minusDays(2)),
        ),
        CareTaskEntity(
            id = 2L,
            plantId = 1L,
            propertyId = 1L,
            title = "Deep Summer Water",
            taskType = TaskType.WATER,
            instructions = "Give a slow deep soak around the root zone.",
            handledBy = HandledBy.TENANT,
            recurrenceType = RecurrenceType.INTERVAL_DAYS,
            intervalDays = 4,
            nextDueAt = TaskScheduleCalculator.startOfDayEpochMillis(LocalDate.now().plusDays(2)),
        ),
    ),
    logs = listOf(
        CareLogEntity(
            id = 1L,
            plantId = 1L,
            logType = CareLogType.HARVEST,
            notes = "Sweet, thin-skinned fruit after the warm spell.",
            harvestYield = "14 lemons",
            loggedAt = System.currentTimeMillis() - 86_400_000L * 5,
        ),
        CareLogEntity(
            id = 2L,
            plantId = 1L,
            logType = CareLogType.TASK_DONE,
            notes = "Applied Nitrophoska Extra and watered in.",
            shedItemUsedId = 10L,
            loggedAt = System.currentTimeMillis() - 86_400_000L * 18,
        ),
    ),
)

@Preview(showBackground = true, name = "PlantDetailSheet Light")
@Composable
private fun PlantDetailSheetLightPreview() {
    GardenControlTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PlantDetailSheetBody(
                detail = PreviewPlantDetail,
                shedItems = PreviewShedItems,
                isAddingPhoto = false,
                isRecheckingHealth = false,
                healthRecheckError = null,
                onAddPhotoClick = {},
                onRecheckHealthClick = {},
                onDismissHealthRecheckError = {},
                onMarkTaskDone = {},
                onAddQuickLog = { _, _, _, _ -> },
                onMoveOnMapClick = {},
                onDeletePlantClick = {},
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "PlantDetailSheet Dark",
)
@Composable
private fun PlantDetailSheetDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            PlantDetailSheetBody(
                detail = PreviewPlantDetail.copy(
                    plant = PreviewPlantDetail.plant.copy(healthStatus = "Mild Chlorosis"),
                ),
                shedItems = PreviewShedItems,
                isAddingPhoto = false,
                isRecheckingHealth = false,
                healthRecheckError = "Offline right now — photo was saved locally.",
                onAddPhotoClick = {},
                onRecheckHealthClick = {},
                onDismissHealthRecheckError = {},
                onMarkTaskDone = {},
                onAddQuickLog = { _, _, _, _ -> },
                onMoveOnMapClick = {},
                onDeletePlantClick = {},
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}
