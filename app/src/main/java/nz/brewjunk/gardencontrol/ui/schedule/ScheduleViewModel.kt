package nz.brewjunk.gardencontrol.ui.schedule

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import nz.brewjunk.gardencontrol.data.local.CareTaskEntity
import nz.brewjunk.gardencontrol.data.local.PropertyEntity
import nz.brewjunk.gardencontrol.data.local.ReminderPreferences
import nz.brewjunk.gardencontrol.data.local.ReminderSettings
import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.HandledBy
import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import nz.brewjunk.gardencontrol.data.model.StockStatus
import nz.brewjunk.gardencontrol.data.model.TaskType
import nz.brewjunk.gardencontrol.data.repository.PlantRepository
import nz.brewjunk.gardencontrol.data.repository.PropertyRepository
import nz.brewjunk.gardencontrol.data.repository.ScheduleRepository
import nz.brewjunk.gardencontrol.data.repository.ShedRepository
import nz.brewjunk.gardencontrol.di.AppContainer
import nz.brewjunk.gardencontrol.domain.GroupedSchedule
import nz.brewjunk.gardencontrol.domain.ScheduleOrganizer
import nz.brewjunk.gardencontrol.domain.TaskScheduleCalculator
import nz.brewjunk.gardencontrol.notifications.GardenReminderWorker
import java.time.LocalDate

data class PlantChoice(
    val id: Long,
    val propertyId: Long,
    val displayName: String,
    val propertyName: String,
)

data class ScheduleUiState(
    val properties: List<PropertyEntity> = emptyList(),
    val selectedPropertyId: Long? = null,
    val includeTenantTasks: Boolean = true,
    val groupedSchedule: GroupedSchedule = GroupedSchedule(),
    val availablePlants: List<PlantChoice> = emptyList(),
    val availableShedItems: List<ShedItemEntity> = emptyList(),
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val showSettingsSheet: Boolean = false,
    val showAddTaskDialog: Boolean = false,
    val snackbarMessage: String? = null,
    val isLoading: Boolean = true,
)

private data class ScheduleControlsState(
    val selectedPropertyId: Long? = null,
    val includeTenantTasks: Boolean = true,
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val showSettingsSheet: Boolean = false,
    val showAddTaskDialog: Boolean = false,
    val snackbarMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleViewModel(
    private val appContext: Context,
    private val propertyRepository: PropertyRepository,
    private val plantRepository: PlantRepository,
    private val shedRepository: ShedRepository,
    private val scheduleRepository: ScheduleRepository,
    private val reminderPreferences: ReminderPreferences,
) : ViewModel() {

    private val controls = MutableStateFlow(
        ScheduleControlsState(
            reminderSettings = reminderPreferences.load(),
        ),
    )

    private val propertiesFlow = propertyRepository.observeProperties()

    private val plantsFlow = propertiesFlow.flatMapLatest { properties ->
        if (properties.isEmpty()) {
            flowOf(emptyList())
        } else {
            val perPropertyFlows = properties.map { property ->
                plantRepository.observePlantsForProperty(
                    propertyId = property.id,
                    dueBeforeEpochMillis = Long.MAX_VALUE,
                ).map { rows ->
                    rows.map { row ->
                        val label = row.plant.nickname?.takeIf { it.isNotBlank() }?.let { nick ->
                            "${row.plant.commonName} ($nick)"
                        } ?: row.plant.commonName
                        PlantChoice(
                            id = row.plant.id,
                            propertyId = property.id,
                            displayName = label,
                            propertyName = property.name,
                        )
                    }
                }
            }
            combine(perPropertyFlows) { arrays ->
                arrays.flatMap { it }.sortedBy { it.displayName.lowercase() }
            }
        }
    }

    private val scheduleFlow = controls
        .map { it.selectedPropertyId to it.includeTenantTasks }
        .flatMapLatest { (propertyId, includeTenant) ->
            scheduleRepository.observeSchedule(
                propertyId = propertyId,
                includeTenant = includeTenant,
            )
        }

    private val shedItemsFlow = shedRepository.observeItems().map { items ->
        items.filter { it.stockStatus == StockStatus.IN_STOCK || it.stockStatus == StockStatus.LOW }
    }

    val uiState: StateFlow<ScheduleUiState> = combine(
        propertiesFlow,
        scheduleFlow,
        plantsFlow,
        shedItemsFlow,
        controls,
    ) { properties, scheduleItems, plants, shedItems, ctrl ->
        val validSelectedPropertyId = ctrl.selectedPropertyId?.takeIf { selectedId ->
            properties.any { it.id == selectedId }
        }
        val filteredPlants = if (validSelectedPropertyId != null) {
            plants.filter { it.propertyId == validSelectedPropertyId }
        } else {
            plants
        }
        ScheduleUiState(
            properties = properties,
            selectedPropertyId = validSelectedPropertyId,
            includeTenantTasks = ctrl.includeTenantTasks,
            groupedSchedule = ScheduleOrganizer.groupTasks(
                items = scheduleItems,
                referenceDate = LocalDate.now(),
            ),
            availablePlants = filteredPlants,
            availableShedItems = shedItems,
            reminderSettings = ctrl.reminderSettings,
            showSettingsSheet = ctrl.showSettingsSheet,
            showAddTaskDialog = ctrl.showAddTaskDialog,
            snackbarMessage = ctrl.snackbarMessage,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScheduleUiState(
            reminderSettings = reminderPreferences.load(),
            isLoading = true,
        ),
    )

    fun selectProperty(propertyId: Long?) {
        controls.update { it.copy(selectedPropertyId = propertyId) }
    }

    fun setIncludeTenantTasks(include: Boolean) {
        controls.update { it.copy(includeTenantTasks = include) }
    }

    fun openSettingsSheet() {
        controls.update { it.copy(showSettingsSheet = true) }
    }

    fun closeSettingsSheet() {
        controls.update { it.copy(showSettingsSheet = false) }
    }

    fun openAddTaskDialog() {
        controls.update { it.copy(showAddTaskDialog = true) }
    }

    fun closeAddTaskDialog() {
        controls.update { it.copy(showAddTaskDialog = false) }
    }

    fun clearSnackbar() {
        controls.update { it.copy(snackbarMessage = null) }
    }

    fun markTaskDone(taskId: Long) {
        viewModelScope.launch {
            runCatching {
                scheduleRepository.markTaskDone(taskId = taskId)
            }.onSuccess {
                controls.update { it.copy(snackbarMessage = "Marked done and logged") }
            }.onFailure {
                controls.update { it.copy(snackbarMessage = "Couldn't complete task") }
            }
        }
    }

    fun snoozeTask(taskId: Long, days: Int) {
        viewModelScope.launch {
            runCatching {
                scheduleRepository.snoozeTask(taskId = taskId, days = days)
            }.onSuccess {
                val label = if (days == 7) "1 week" else "$days days"
                controls.update { it.copy(snackbarMessage = "Snoozed by $label") }
            }.onFailure {
                controls.update { it.copy(snackbarMessage = "Couldn't snooze task") }
            }
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            runCatching {
                scheduleRepository.deleteTask(taskId)
            }.onSuccess {
                controls.update { it.copy(snackbarMessage = "Task removed") }
            }.onFailure {
                controls.update { it.copy(snackbarMessage = "Couldn't remove task") }
            }
        }
    }

    fun createCustomTask(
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
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return

        viewModelScope.launch {
            val normalizedInterval = if (recurrenceType == RecurrenceType.INTERVAL_DAYS) {
                (intervalDays ?: 14).coerceIn(1, 365)
            } else {
                null
            }
            val normalizedMonths = if (recurrenceType == RecurrenceType.SEASONAL_MONTHS) {
                activeMonths.filter { it in 1..12 }.distinct().sorted().ifEmpty {
                    listOf(LocalDate.now().monthValue)
                }
            } else {
                emptyList()
            }
            val nextDueAt = TaskScheduleCalculator.computeInitialDueAt(
                recurrenceType = recurrenceType,
                intervalDays = normalizedInterval,
                activeMonths = normalizedMonths,
                referenceDate = LocalDate.now(),
                dueImmediatelyForInterval = true,
            )
            val entity = CareTaskEntity(
                plantId = plantId,
                propertyId = propertyId,
                title = cleanTitle,
                taskType = taskType,
                instructions = instructions.trim(),
                recommendedShedItemId = recommendedShedItemId,
                requiresPurchase = false,
                handledBy = handledBy,
                recurrenceType = recurrenceType,
                intervalDays = normalizedInterval,
                activeMonthsJson = if (normalizedMonths.isNotEmpty()) {
                    Json.encodeToString(normalizedMonths)
                } else {
                    null
                },
                nextDueAt = nextDueAt,
                isEnabled = true,
            )
            runCatching {
                scheduleRepository.saveTask(entity)
            }.onSuccess {
                controls.update {
                    it.copy(
                        showAddTaskDialog = false,
                        snackbarMessage = "Added \"$cleanTitle\"",
                    )
                }
            }.onFailure {
                controls.update { it.copy(snackbarMessage = "Couldn't save task") }
            }
        }
    }

    fun updateReminderSettings(
        enabled: Boolean,
        hour: Int,
        minute: Int,
    ) {
        val updated = ReminderSettings(
            enabled = enabled,
            hour = hour.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59),
        )
        reminderPreferences.save(updated)
        if (updated.enabled) {
            GardenReminderWorker.scheduleDaily(
                context = appContext,
                hour = updated.hour,
                minute = updated.minute,
            )
        } else {
            GardenReminderWorker.cancel(appContext)
        }
        controls.update {
            it.copy(
                reminderSettings = updated,
                snackbarMessage = if (updated.enabled) {
                    "Daily reminder set for ${updated.formattedTime()}"
                } else {
                    "Daily reminders turned off"
                },
            )
        }
    }

    companion object {
        fun factory(appContainer: AppContainer): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ScheduleViewModel(
                        appContext = appContainer.appContext,
                        propertyRepository = appContainer.propertyRepository,
                        plantRepository = appContainer.plantRepository,
                        shedRepository = appContainer.shedRepository,
                        scheduleRepository = appContainer.scheduleRepository,
                        reminderPreferences = ReminderPreferences(appContainer.appContext),
                    ) as T
                }
            }
        }
    }
}
