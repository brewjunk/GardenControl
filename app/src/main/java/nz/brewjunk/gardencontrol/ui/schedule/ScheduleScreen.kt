package nz.brewjunk.gardencontrol.ui.schedule

import android.content.res.Configuration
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Yard
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.serialization.json.Json
import nz.brewjunk.gardencontrol.data.local.CareTaskEntity
import nz.brewjunk.gardencontrol.data.local.PropertyEntity
import nz.brewjunk.gardencontrol.data.local.ReminderSettings
import nz.brewjunk.gardencontrol.data.local.ScheduleTaskItem
import nz.brewjunk.gardencontrol.data.model.HandledBy
import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import nz.brewjunk.gardencontrol.data.model.TaskType
import nz.brewjunk.gardencontrol.di.AppContainer
import nz.brewjunk.gardencontrol.domain.GroupedSchedule
import nz.brewjunk.gardencontrol.domain.TaskScheduleCalculator
import nz.brewjunk.gardencontrol.ui.components.BotanicalEmptyState
import nz.brewjunk.gardencontrol.ui.components.BotanicalIllustration
import nz.brewjunk.gardencontrol.ui.components.JournalCard
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun ScheduleScreen(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
) {
    val viewModel: ScheduleViewModel = viewModel(
        factory = ScheduleViewModel.factory(appContainer),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ScheduleScreenContent(
        state = state,
        onSelectProperty = viewModel::selectProperty,
        onToggleTenantTasks = viewModel::setIncludeTenantTasks,
        onMarkDone = viewModel::markTaskDone,
        onSnooze = viewModel::snoozeTask,
        onDeleteTask = viewModel::deleteTask,
        onOpenSettings = viewModel::openSettingsSheet,
        onCloseSettings = viewModel::closeSettingsSheet,
        onSaveReminderSettings = viewModel::updateReminderSettings,
        onOpenAddTask = viewModel::openAddTaskDialog,
        onCloseAddTask = viewModel::closeAddTaskDialog,
        onCreateTask = viewModel::createCustomTask,
        onClearSnackbar = viewModel::clearSnackbar,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreenContent(
    state: ScheduleUiState,
    onSelectProperty: (Long?) -> Unit,
    onToggleTenantTasks: (Boolean) -> Unit,
    onMarkDone: (Long) -> Unit,
    onSnooze: (Long, Int) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onSaveReminderSettings: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onOpenAddTask: () -> Unit,
    onCloseAddTask: () -> Unit,
    onCreateTask: (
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
    onClearSnackbar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val botanical = LocalBotanicalColors.current

    LaunchedEffect(state.snackbarMessage) {
        val message = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onClearSnackbar()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "Seasonal Schedule",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = if (state.reminderSettings.enabled) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Outlined.Notifications
                            },
                            contentDescription = "Reminder settings",
                            tint = if (state.reminderSettings.enabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 88.dp),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenAddTask,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("New Task") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 80.dp),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Property filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                item(key = "all_properties") {
                    FilterChip(
                        selected = state.selectedPropertyId == null,
                        onClick = { onSelectProperty(null) },
                        label = { Text("All Properties") },
                    )
                }
                items(state.properties, key = { it.id }) { property ->
                    FilterChip(
                        selected = state.selectedPropertyId == property.id,
                        onClick = { onSelectProperty(property.id) },
                        label = { Text(property.name) },
                    )
                }
            }

            // Tenant toggle & summary row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${state.groupedSchedule.totalCount} scheduled",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Show tenant tasks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Switch(
                        checked = state.includeTenantTasks,
                        onCheckedChange = onToggleTenantTasks,
                    )
                }
            }

            if (state.groupedSchedule.isEmpty && !state.isLoading) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 88.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BotanicalEmptyState(
                        illustration = BotanicalIllustration.BOTANICAL_SPRIG,
                        title = "All caught up",
                        subtitle = if (state.availablePlants.isEmpty()) {
                            "Add a plant on the Map tab to generate seasonal care tasks, or check back after switching filters."
                        } else {
                            "No care tasks match this view. Create a custom reminder to keep your garden on track."
                        },
                        primaryAction = if (state.availablePlants.isNotEmpty()) {
                            {
                                Button(onClick = onOpenAddTask) {
                                    Text("Add Custom Task")
                                }
                            }
                        } else {
                            null
                        },
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 164.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.groupedSchedule.overdue.isNotEmpty()) {
                        item(key = "header_overdue") {
                            SectionHeader(
                                title = "Overdue",
                                count = state.groupedSchedule.overdue.size,
                                accentColor = botanical.terracottaAccent,
                            )
                        }
                        items(
                            items = state.groupedSchedule.overdue,
                            key = { "overdue_${it.task.id}" },
                        ) { item ->
                            ScheduleTaskCard(
                                item = item,
                                accentColor = botanical.terracottaAccent,
                                onMarkDone = { onMarkDone(item.task.id) },
                                onSnooze = { days -> onSnooze(item.task.id, days) },
                                onDelete = { onDeleteTask(item.task.id) },
                            )
                        }
                    }

                    if (state.groupedSchedule.dueSoon.isNotEmpty()) {
                        item(key = "header_due_soon") {
                            SectionHeader(
                                title = "Due Soon (7 days)",
                                count = state.groupedSchedule.dueSoon.size,
                                accentColor = botanical.marigoldAccent,
                            )
                        }
                        items(
                            items = state.groupedSchedule.dueSoon,
                            key = { "due_soon_${it.task.id}" },
                        ) { item ->
                            ScheduleTaskCard(
                                item = item,
                                accentColor = botanical.marigoldAccent,
                                onMarkDone = { onMarkDone(item.task.id) },
                                onSnooze = { days -> onSnooze(item.task.id, days) },
                                onDelete = { onDeleteTask(item.task.id) },
                            )
                        }
                    }

                    if (state.groupedSchedule.upcoming.isNotEmpty()) {
                        item(key = "header_upcoming") {
                            SectionHeader(
                                title = "Upcoming",
                                count = state.groupedSchedule.upcoming.size,
                                accentColor = MaterialTheme.colorScheme.primary,
                            )
                        }
                        items(
                            items = state.groupedSchedule.upcoming,
                            key = { "upcoming_${it.task.id}" },
                        ) { item ->
                            ScheduleTaskCard(
                                item = item,
                                accentColor = MaterialTheme.colorScheme.primary,
                                onMarkDone = { onMarkDone(item.task.id) },
                                onSnooze = { days -> onSnooze(item.task.id, days) },
                                onDelete = { onDeleteTask(item.task.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.showSettingsSheet) {
        ReminderSettingsSheet(
            settings = state.reminderSettings,
            onDismiss = onCloseSettings,
            onSave = onSaveReminderSettings,
        )
    }

    if (state.showAddTaskDialog) {
        AddTaskDialog(
            plants = state.availablePlants,
            shedItems = state.availableShedItems,
            onDismiss = onCloseAddTask,
            onCreate = onCreateTask,
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    accentColor: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Surface(
            color = accentColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(50),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleTaskCard(
    item: ScheduleTaskItem,
    accentColor: Color,
    onMarkDone: () -> Unit,
    onSnooze: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val botanical = LocalBotanicalColors.current
    val today = LocalDate.now()
    val dueDate = TaskScheduleCalculator.toLocalDate(item.task.nextDueAt)
    val daysDelta = ChronoUnit.DAYS.between(today, dueDate)
    val dueLabel = when {
        daysDelta < -1 -> "${-daysDelta}d overdue"
        daysDelta == -1L -> "1d overdue"
        daysDelta == 0L -> "Due today"
        daysDelta == 1L -> "Tomorrow"
        daysDelta in 2..7 -> "In ${daysDelta}d"
        else -> dueDate.format(DateTimeFormatter.ofPattern("d MMM", LocalConfiguration.current.locales[0]))
    }
    val plantLabel = item.plantNickname?.takeIf { it.isNotBlank() }?.let { nick ->
        "${item.plantCommonName} ($nick)"
    } ?: item.plantCommonName

    JournalCard(accentColor = accentColor) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.task.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$plantLabel • ${item.propertyName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = accentColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = dueLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            if (item.task.instructions.isNotBlank()) {
                Text(
                    text = item.task.instructions,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MetaPill(
                    label = formatRecurrence(item.task),
                    icon = Icons.Rounded.Schedule,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    container = MaterialTheme.colorScheme.surfaceVariant,
                )
                if (item.task.handledBy == HandledBy.TENANT) {
                    MetaPill(
                        label = "Tenant",
                        tint = botanical.terracottaAccent,
                        container = botanical.terracottaAccent.copy(alpha = 0.14f),
                    )
                }
                item.recommendedShedItemName?.let { shedName ->
                    MetaPill(
                        label = "Shed: $shedName",
                        icon = Icons.Rounded.Yard,
                        tint = MaterialTheme.colorScheme.primary,
                        container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    )
                }
                if (item.task.requiresPurchase) {
                    MetaPill(
                        label = "Needs purchase",
                        icon = Icons.Rounded.ShoppingBag,
                        tint = botanical.marigoldAccent,
                        container = botanical.marigoldAccent.copy(alpha = 0.16f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = onMarkDone,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Done", style = MaterialTheme.typography.labelLarge)
                }
                AssistChip(
                    onClick = { onSnooze(3) },
                    label = { Text("+3d") },
                )
                AssistChip(
                    onClick = { onSnooze(7) },
                    label = { Text("+1w") },
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete task",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaPill(
    label: String,
    tint: Color,
    container: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatRecurrence(task: CareTaskEntity): String {
    return when (task.recurrenceType) {
        RecurrenceType.ONE_OFF -> "One-off"
        RecurrenceType.INTERVAL_DAYS -> "Every ${task.intervalDays ?: 14}d"
        RecurrenceType.SEASONAL_MONTHS -> {
            val months = runCatching {
                Json.decodeFromString<List<Int>>(task.activeMonthsJson ?: "[]")
            }.getOrDefault(emptyList())
                .filter { it in 1..12 }
                .sorted()
            if (months.isEmpty()) {
                "Seasonal"
            } else {
                months.joinToString(", ") {
                    Month.of(it).getDisplayName(TextStyle.SHORT, Locale.getDefault())
                }
            }
        }
    }
}

private fun previewScheduleState(empty: Boolean = false): ScheduleUiState {
    val today = LocalDate.now()
    val properties = listOf(
        PropertyEntity(
            id = 1L,
            name = "Christchurch Home",
            climateZone = "Temperate Oceanic",
            hemisphere = "Southern Hemisphere",
            createdAt = 0L,
            updatedAt = 0L,
        ),
        PropertyEntity(
            id = 2L,
            name = "Sumner Rental",
            climateZone = "Coastal Temperate",
            hemisphere = "Southern Hemisphere",
            createdAt = 0L,
            updatedAt = 0L,
        ),
    )
    if (empty) {
        return ScheduleUiState(
            properties = properties,
            availablePlants = listOf(PlantChoice(1L, 1L, "Meyer Lemon", "Christchurch Home")),
            reminderSettings = ReminderSettings(enabled = false),
            isLoading = false,
        )
    }

    val overdueTask = ScheduleTaskItem(
        task = CareTaskEntity(
            id = 1L,
            plantId = 1L,
            propertyId = 1L,
            title = "Liquid citrus feed",
            taskType = TaskType.entries.first(),
            instructions = "Dilute 2 capfuls per 9L watering can around the drip line.",
            recommendedShedItemId = 1L,
            recurrenceType = RecurrenceType.INTERVAL_DAYS,
            intervalDays = 14,
            nextDueAt = TaskScheduleCalculator.startOfDayEpochMillis(today.minusDays(2)),
        ),
        plantCommonName = "Meyer Lemon",
        plantNickname = "Courtyard Pot",
        propertyName = "Christchurch Home",
        recommendedShedItemName = "Yates Thrive Citrus",
    )
    val dueSoonTask = ScheduleTaskItem(
        task = CareTaskEntity(
            id = 2L,
            plantId = 2L,
            propertyId = 2L,
            title = "Edge front lawn",
            taskType = TaskType.entries.first(),
            instructions = "Tenant usually trims the berm and front path.",
            handledBy = HandledBy.TENANT,
            recurrenceType = RecurrenceType.INTERVAL_DAYS,
            intervalDays = 14,
            nextDueAt = TaskScheduleCalculator.startOfDayEpochMillis(today.plusDays(1)),
        ),
        plantCommonName = "Front Lawn",
        plantNickname = null,
        propertyName = "Sumner Rental",
        recommendedShedItemName = null,
    )
    val upcomingTask = ScheduleTaskItem(
        task = CareTaskEntity(
            id = 3L,
            plantId = 3L,
            propertyId = 1L,
            title = "Winter rose prune",
            taskType = TaskType.entries.first(),
            instructions = "Cut back deadwood to outward-facing buds.",
            requiresPurchase = true,
            recurrenceType = RecurrenceType.SEASONAL_MONTHS,
            activeMonthsJson = "[6,7]",
            nextDueAt = TaskScheduleCalculator.startOfDayEpochMillis(today.plusDays(18)),
        ),
        plantCommonName = "David Austin Rose",
        plantNickname = null,
        propertyName = "Christchurch Home",
        recommendedShedItemName = null,
    )

    return ScheduleUiState(
        properties = properties,
        groupedSchedule = GroupedSchedule(
            overdue = listOf(overdueTask),
            dueSoon = listOf(dueSoonTask),
            upcoming = listOf(upcomingTask),
        ),
        availablePlants = listOf(PlantChoice(1L, 1L, "Meyer Lemon", "Christchurch Home")),
        reminderSettings = ReminderSettings(enabled = true, hour = 8, minute = 0),
        isLoading = false,
    )
}

@Preview(showBackground = true, name = "Schedule Light")
@Composable
private fun ScheduleLightPreview() {
    GardenControlTheme(darkTheme = false) {
        ScheduleScreenContent(
            state = previewScheduleState(),
            onSelectProperty = {},
            onToggleTenantTasks = {},
            onMarkDone = {},
            onSnooze = { _, _ -> },
            onDeleteTask = {},
            onOpenSettings = {},
            onCloseSettings = {},
            onSaveReminderSettings = { _, _, _ -> },
            onOpenAddTask = {},
            onCloseAddTask = {},
            onCreateTask = { _, _, _, _, _, _, _, _, _, _ -> },
            onClearSnackbar = {},
        )
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "Schedule Dark",
)
@Composable
private fun ScheduleDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        ScheduleScreenContent(
            state = previewScheduleState(),
            onSelectProperty = {},
            onToggleTenantTasks = {},
            onMarkDone = {},
            onSnooze = { _, _ -> },
            onDeleteTask = {},
            onOpenSettings = {},
            onCloseSettings = {},
            onSaveReminderSettings = { _, _, _ -> },
            onOpenAddTask = {},
            onCloseAddTask = {},
            onCreateTask = { _, _, _, _, _, _, _, _, _, _ -> },
            onClearSnackbar = {},
        )
    }
}

@Preview(showBackground = true, name = "Schedule Empty")
@Composable
private fun ScheduleEmptyPreview() {
    GardenControlTheme(darkTheme = false) {
        ScheduleScreenContent(
            state = previewScheduleState(empty = true),
            onSelectProperty = {},
            onToggleTenantTasks = {},
            onMarkDone = {},
            onSnooze = { _, _ -> },
            onDeleteTask = {},
            onOpenSettings = {},
            onCloseSettings = {},
            onSaveReminderSettings = { _, _, _ -> },
            onOpenAddTask = {},
            onCloseAddTask = {},
            onCreateTask = { _, _, _, _, _, _, _, _, _, _ -> },
            onClearSnackbar = {},
        )
    }
}
