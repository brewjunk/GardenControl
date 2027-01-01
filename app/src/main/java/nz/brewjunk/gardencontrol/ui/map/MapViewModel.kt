package nz.brewjunk.gardencontrol.ui.map

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nz.brewjunk.gardencontrol.data.ai.AiConfig
import nz.brewjunk.gardencontrol.data.ai.MapCartoonizerService
import nz.brewjunk.gardencontrol.data.ai.PlantAiService
import nz.brewjunk.gardencontrol.data.ai.PlantHealthRecheckContext
import nz.brewjunk.gardencontrol.data.local.GardenJsonCodec
import nz.brewjunk.gardencontrol.data.local.ImageBucket
import nz.brewjunk.gardencontrol.data.local.LocalImageStore
import nz.brewjunk.gardencontrol.data.local.PlantDetailRecord
import nz.brewjunk.gardencontrol.data.local.PlantEntity
import nz.brewjunk.gardencontrol.data.local.PlantWithDueCount
import nz.brewjunk.gardencontrol.data.local.PropertyEntity
import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.map.AerialTileFetcher
import nz.brewjunk.gardencontrol.data.map.GeoLocationResult
import nz.brewjunk.gardencontrol.data.model.CareLogType
import nz.brewjunk.gardencontrol.data.model.PropertyType
import nz.brewjunk.gardencontrol.data.model.TaskType
import nz.brewjunk.gardencontrol.data.repository.PlantRepository
import nz.brewjunk.gardencontrol.data.repository.PropertyRepository
import nz.brewjunk.gardencontrol.data.repository.ScheduleRepository
import nz.brewjunk.gardencontrol.data.repository.ShedRepository
import nz.brewjunk.gardencontrol.di.AppContainer
import nz.brewjunk.gardencontrol.domain.AerialTileProvider
import nz.brewjunk.gardencontrol.domain.NormalizedMapPoint
import nz.brewjunk.gardencontrol.domain.PixelCropRect
import nz.brewjunk.gardencontrol.domain.TaskScheduleCalculator
import java.time.LocalDate
import java.time.ZoneId

val HemisphereOptions = listOf(
    "Southern Hemisphere",
    "Northern Hemisphere",
)

val TenantAssignableTasks = listOf(
    TaskType.MOW,
    TaskType.WATER,
    TaskType.PRUNE,
    TaskType.FEED,
    TaskType.SPRAY,
    TaskType.MULCH,
    TaskType.HARVEST,
    TaskType.OTHER,
)

fun PropertyType.displayLabel(): String = when (this) {
    PropertyType.HOME -> "Home"
    PropertyType.RENTAL -> "Rental"
}

fun TaskType.displayLabel(): String = when (this) {
    TaskType.FEED -> "Feeding"
    TaskType.PRUNE -> "Pruning"
    TaskType.WATER -> "Watering"
    TaskType.SPRAY -> "Spraying"
    TaskType.MULCH -> "Mulching"
    TaskType.HARVEST -> "Harvesting"
    TaskType.MOW -> "Lawn Mowing"
    TaskType.OTHER -> "Other"
}

/**
 * Pure Kotlin state object for creating or editing a property, including validation and
 * tenant-handled task serialization helpers.
 */
data class PropertyFormState(
    val id: Long = 0L,
    val name: String = "",
    val propertyType: PropertyType = PropertyType.HOME,
    val climateZone: String = AiConfig.DEFAULT_CLIMATE_ZONE,
    val hemisphere: String = AiConfig.DEFAULT_HEMISPHERE,
    val notes: String = "",
    val tenantHandledTasks: Set<TaskType> = emptySet(),
    val nameError: String? = null,
    val isSaving: Boolean = false,
) {
    val isEditing: Boolean get() = id != 0L

    fun validateName(): String? =
        if (name.trim().isEmpty()) "Enter a property name." else null

    fun withPropertyType(type: PropertyType): PropertyFormState {
        val updatedTasks = if (type == PropertyType.RENTAL && tenantHandledTasks.isEmpty() && !isEditing) {
            setOf(TaskType.MOW, TaskType.WATER)
        } else {
            tenantHandledTasks
        }
        return copy(propertyType = type, tenantHandledTasks = updatedTasks)
    }

    fun toggleTenantTask(taskType: TaskType): PropertyFormState {
        val next = if (taskType in tenantHandledTasks) {
            tenantHandledTasks - taskType
        } else {
            tenantHandledTasks + taskType
        }
        return copy(tenantHandledTasks = next)
    }

    /**
     * Tenant-handled tasks only apply to [PropertyType.RENTAL] properties.
     */
    fun effectiveTenantTasks(): Set<TaskType> =
        if (propertyType == PropertyType.RENTAL) tenantHandledTasks else emptySet()

    fun encodedTenantTasksJson(): String =
        GardenJsonCodec.encodeTaskTypes(effectiveTenantTasks())

    companion object {
        fun fromEntity(entity: PropertyEntity): PropertyFormState = PropertyFormState(
            id = entity.id,
            name = entity.name,
            propertyType = entity.propertyType,
            climateZone = entity.climateZone.ifBlank { AiConfig.DEFAULT_CLIMATE_ZONE },
            hemisphere = entity.hemisphere.ifBlank { AiConfig.DEFAULT_HEMISPHERE },
            notes = entity.notes,
            tenantHandledTasks = GardenJsonCodec.decodeTaskTypes(entity.tenantHandledTasksJson),
        )
    }
}

data class MapUiState(
    val properties: List<PropertyEntity> = emptyList(),
    val activeProperty: PropertyEntity? = null,
    val plants: List<PlantWithDueCount> = emptyList(),
    val selectedPlantId: Long? = null,
    val selectedPlantDetail: PlantDetailRecord? = null,
    val shedItems: List<ShedItemEntity> = emptyList(),
    val movingPlant: PlantEntity? = null,
    val moveDraftPin: NormalizedMapPoint? = null,
    val plantPendingDelete: PlantEntity? = null,
    val isAddingPlantPhoto: Boolean = false,
    val isRecheckingHealth: Boolean = false,
    val healthRecheckError: String? = null,
    val peekSatellite: Boolean = false,
    val isImportingSatellite: Boolean = false,
    val isGeneratingCartoonMap: Boolean = false,
    val mapGenerationError: String? = null,
    val statusMessage: String? = null,
    val propertyEditor: PropertyFormState? = null,
    val propertyPendingDelete: PropertyEntity? = null,
    val aerialFinder: AerialFinderUiState = AerialFinderUiState(),
    val errorMessage: String? = null,
) {
    val activePropertyTenantTasks: Set<TaskType>
        get() = GardenJsonCodec.decodeTaskTypes(activeProperty?.tenantHandledTasksJson)
}

private data class MapOverlayTransientState(
    val movingPlant: PlantEntity? = null,
    val moveDraftPin: NormalizedMapPoint? = null,
    val plantPendingDelete: PlantEntity? = null,
    val isAddingPlantPhoto: Boolean = false,
    val isRecheckingHealth: Boolean = false,
    val healthRecheckError: String? = null,
    val peekSatellite: Boolean = false,
    val isImportingSatellite: Boolean = false,
    val isGeneratingCartoonMap: Boolean = false,
    val mapGenerationError: String? = null,
    val statusMessage: String? = null,
    val propertyEditor: PropertyFormState? = null,
    val propertyPendingDelete: PropertyEntity? = null,
    val aerialFinder: AerialFinderUiState = AerialFinderUiState(),
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModel(
    private val propertyRepository: PropertyRepository,
    private val plantRepository: PlantRepository,
    private val scheduleRepository: ScheduleRepository,
    private val shedRepository: ShedRepository,
    private val imageStore: LocalImageStore,
    private val mapCartoonizerService: MapCartoonizerService,
    private val plantAiService: PlantAiService,
    private val aerialTileFetcher: AerialTileFetcher,
) : ViewModel() {
    private val selectedPropertyId = MutableStateFlow<Long?>(null)
    private val selectedPlantIdFlow = MutableStateFlow<Long?>(null)
    private val transientState = MutableStateFlow(MapOverlayTransientState())
    private var cartoonizeJob: Job? = null
    private var aerialFetchJob: Job? = null
    private var healthRecheckJob: Job? = null

    private val propertiesFlow = propertyRepository.observeProperties()
        .catch { error ->
            transientState.update {
                it.copy(errorMessage = error.message ?: "Unable to load properties.")
            }
            emit(emptyList())
        }

    private val activePropertyFlow = combine(propertiesFlow, selectedPropertyId) { properties, selectedId ->
        properties.firstOrNull { it.id == selectedId } ?: properties.firstOrNull()
    }

    private val plantsFlow = activePropertyFlow
        .map { it?.id }
        .flatMapLatest { propertyId ->
            if (propertyId == null) {
                flowOf(emptyList())
            } else {
                plantRepository.observePlantsForProperty(
                    propertyId = propertyId,
                    dueBeforeEpochMillis = TaskScheduleCalculator.endOfDayEpochMillis(LocalDate.now()),
                ).catch { error ->
                    transientState.update {
                        it.copy(errorMessage = error.message ?: "Unable to load plants for this property.")
                    }
                    emit(emptyList())
                }
            }
        }

    private val selectedPlantDetailFlow = selectedPlantIdFlow
        .flatMapLatest { plantId ->
            if (plantId == null) {
                flowOf(null)
            } else {
                plantRepository.observePlantDetail(plantId)
                    .catch { error ->
                        transientState.update {
                            it.copy(errorMessage = error.message ?: "Unable to load plant details.")
                        }
                        emit(null)
                    }
            }
        }

    private val shedItemsFlow = shedRepository.observeItems()
        .catch { emit(emptyList()) }

    private val plantDetailBundleFlow = combine(
        selectedPlantIdFlow,
        selectedPlantDetailFlow,
        shedItemsFlow,
    ) { selectedId, detail, shedItems ->
        Triple(selectedId, detail, shedItems)
    }

    val uiState: StateFlow<MapUiState> = combine(
        propertiesFlow,
        activePropertyFlow,
        plantsFlow,
        plantDetailBundleFlow,
        transientState,
    ) { properties, activeProperty, plants, detailBundle, transient ->
        val (selectedId, detail, shedItems) = detailBundle
        val validSelectedPlantId = selectedId
            ?.takeIf { id -> plants.any { it.plant.id == id } }
        val validDetail = detail?.takeIf { it.plant.id == validSelectedPlantId }
        val canPeek = activeProperty?.cartoonMapImagePath != null &&
            activeProperty.satelliteImagePath != null
        MapUiState(
            properties = properties,
            activeProperty = activeProperty,
            plants = plants,
            selectedPlantId = validSelectedPlantId,
            selectedPlantDetail = validDetail,
            shedItems = shedItems,
            movingPlant = transient.movingPlant,
            moveDraftPin = transient.moveDraftPin,
            plantPendingDelete = transient.plantPendingDelete,
            isAddingPlantPhoto = transient.isAddingPlantPhoto,
            isRecheckingHealth = transient.isRecheckingHealth,
            healthRecheckError = transient.healthRecheckError,
            peekSatellite = transient.peekSatellite && canPeek,
            isImportingSatellite = transient.isImportingSatellite,
            isGeneratingCartoonMap = transient.isGeneratingCartoonMap,
            mapGenerationError = transient.mapGenerationError,
            statusMessage = transient.statusMessage,
            propertyEditor = transient.propertyEditor,
            propertyPendingDelete = transient.propertyPendingDelete,
            aerialFinder = transient.aerialFinder,
            errorMessage = transient.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MapUiState(),
    )

    fun selectProperty(propertyId: Long) {
        if (selectedPropertyId.value == propertyId) return
        cartoonizeJob?.cancel()
        healthRecheckJob?.cancel()
        selectedPropertyId.value = propertyId
        selectedPlantIdFlow.value = null
        transientState.update {
            it.copy(
                movingPlant = null,
                moveDraftPin = null,
                plantPendingDelete = null,
                isAddingPlantPhoto = false,
                isRecheckingHealth = false,
                healthRecheckError = null,
                peekSatellite = false,
                isGeneratingCartoonMap = false,
                mapGenerationError = null,
            )
        }
    }

    fun selectPlant(plantId: Long?) {
        if (selectedPlantIdFlow.value == plantId) return
        healthRecheckJob?.cancel()
        selectedPlantIdFlow.value = plantId
        transientState.update {
            it.copy(
                isRecheckingHealth = false,
                healthRecheckError = null,
            )
        }
    }

    fun markTaskDone(taskId: Long, notes: String = "") {
        viewModelScope.launch {
            runCatching {
                scheduleRepository.markTaskDone(
                    taskId = taskId,
                    notes = notes,
                )
            }.onSuccess {
                transientState.update {
                    it.copy(statusMessage = "Task marked done and next date updated.")
                }
            }.onFailure { error ->
                transientState.update {
                    it.copy(errorMessage = error.message ?: "Could not complete task.")
                }
            }
        }
    }

    fun addQuickCareLog(
        logType: CareLogType,
        notes: String,
        harvestYield: String? = null,
        shedItemUsedId: Long? = null,
    ) {
        val plant = uiState.value.selectedPlantDetail?.plant ?: return
        val trimmedNotes = notes.trim()
        val trimmedYield = harvestYield?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmedNotes.isEmpty() && trimmedYield == null) return

        viewModelScope.launch {
            runCatching {
                plantRepository.addCareLog(
                    plantId = plant.id,
                    logType = logType,
                    notes = trimmedNotes.ifEmpty { "Logged harvest: $trimmedYield" },
                    shedItemUsedId = shedItemUsedId,
                    harvestYield = trimmedYield,
                )
            }.onSuccess {
                val label = when (logType) {
                    CareLogType.HARVEST -> "Harvest logged."
                    CareLogType.HEALTH_CHECK -> "Health note logged."
                    else -> "Note added."
                }
                transientState.update { it.copy(statusMessage = label) }
            }.onFailure { error ->
                transientState.update {
                    it.copy(errorMessage = error.message ?: "Unable to save care log.")
                }
            }
        }
    }

    fun addProgressPhoto(uri: Uri, caption: String? = null, tempCacheFilePath: String? = null) {
        val plant = uiState.value.selectedPlantDetail?.plant ?: run {
            imageStore.deleteTempCameraFile(tempCacheFilePath)
            return
        }
        val isFirstPhoto = uiState.value.selectedPlantDetail?.photos.isNullOrEmpty()
        transientState.update { it.copy(isAddingPlantPhoto = true) }
        viewModelScope.launch {
            try {
                val saved = try {
                    imageStore.saveFromUri(
                        uri = uri,
                        bucket = ImageBucket.PLANTS,
                        prefix = "plant_${plant.id}",
                        maxDimensionPx = AiConfig.MAX_PHOTO_DIMENSION_PX,
                    )
                } finally {
                    imageStore.deleteTempCameraFile(tempCacheFilePath)
                }
                plantRepository.addPlantPhoto(
                    plantId = plant.id,
                    filePath = saved.absolutePath,
                    isPrimary = isFirstPhoto,
                    caption = caption?.trim()?.takeIf { it.isNotEmpty() },
                )
                transientState.update {
                    it.copy(
                        isAddingPlantPhoto = false,
                        statusMessage = "Progress photo added.",
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (error: Exception) {
                transientState.update {
                    it.copy(
                        isAddingPlantPhoto = false,
                        errorMessage = error.message ?: "Could not save photo.",
                    )
                }
            }
        }
    }

    fun deletePlantPhoto(photoId: Long) {
        viewModelScope.launch {
            runCatching {
                plantRepository.deletePlantPhoto(photoId)
            }.onFailure { error ->
                transientState.update {
                    it.copy(errorMessage = error.message ?: "Could not remove photo.")
                }
            }
        }
    }

    fun recheckPlantHealth(uri: Uri, tempCacheFilePath: String? = null) {
        val detail = uiState.value.selectedPlantDetail ?: run {
            imageStore.deleteTempCameraFile(tempCacheFilePath)
            return
        }
        val property = uiState.value.activeProperty ?: run {
            imageStore.deleteTempCameraFile(tempCacheFilePath)
            return
        }
        val plant = detail.plant
        val isFirstPhoto = detail.photos.isEmpty()

        healthRecheckJob?.cancel()
        transientState.update {
            it.copy(
                isRecheckingHealth = true,
                healthRecheckError = null,
            )
        }

        healthRecheckJob = viewModelScope.launch {
            try {
                val saved = try {
                    imageStore.saveFromUri(
                        uri = uri,
                        bucket = ImageBucket.PLANTS,
                        prefix = "health_${plant.id}",
                        maxDimensionPx = AiConfig.MAX_PHOTO_DIMENSION_PX,
                    )
                } finally {
                    imageStore.deleteTempCameraFile(tempCacheFilePath)
                }
                val bitmap = imageStore.loadBitmap(
                    absolutePath = saved.absolutePath,
                    maxDimensionPx = AiConfig.MAX_PHOTO_DIMENSION_PX,
                )
                if (bitmap == null) {
                    plantRepository.addPlantPhoto(
                        plantId = plant.id,
                        filePath = saved.absolutePath,
                        isPrimary = isFirstPhoto,
                        caption = "Health check photo",
                    )
                    transientState.update {
                        it.copy(
                            isRecheckingHealth = false,
                            healthRecheckError = "Photo saved, but it could not be decoded for AI analysis.",
                        )
                    }
                    return@launch
                }

                val availableShedItems = shedRepository.getAvailableItems()
                val recheckResult = try {
                    plantAiService.recheckPlantHealth(
                        bitmap = bitmap,
                        context = PlantHealthRecheckContext(
                            plantCommonName = plant.commonName,
                            scientificName = plant.scientificName,
                            previousHealthStatus = plant.healthStatus,
                            previousSummary = plant.aiSummary,
                            sunNeeds = plant.sunNeeds,
                            waterNeeds = plant.waterNeeds,
                            soilNeeds = plant.soilNeeds,
                            pruningGuide = plant.pruningGuide,
                            feedingGuide = plant.feedingGuide,
                            propertyName = property.name,
                            propertyType = property.propertyType,
                            hemisphere = property.hemisphere,
                            climateZone = property.climateZone,
                            currentMonth = LocalDate.now().monthValue,
                            availableShedItems = availableShedItems,
                        ),
                    )
                } finally {
                    bitmap.recycle()
                }

                recheckResult
                    .onSuccess { result ->
                        val noteText = buildString {
                            append(result.healthNote)
                            if (result.careAdjustments.isNotBlank()) {
                                append(" ")
                                append(result.careAdjustments)
                            }
                            if (result.requiresPurchase && !result.suggestedProductNote.isNullOrBlank()) {
                                append(" (Suggested: ")
                                append(result.suggestedProductNote)
                                append(")")
                            }
                        }

                        plantRepository.addPlantPhoto(
                            plantId = plant.id,
                            filePath = saved.absolutePath,
                            isPrimary = isFirstPhoto,
                            caption = "Health check · ${result.healthStatus}",
                            aiHealthNote = noteText,
                        )
                        plantRepository.addCareLog(
                            plantId = plant.id,
                            logType = CareLogType.HEALTH_CHECK,
                            notes = noteText,
                            shedItemUsedId = result.matchedShedItemId,
                            photoPath = saved.absolutePath,
                        )
                        plantRepository.updatePlant(
                            plant.copy(
                                healthStatus = result.healthStatus,
                                aiSummary = result.updatedSummary.ifBlank { plant.aiSummary },
                            ),
                        )
                        transientState.update {
                            it.copy(
                                isRecheckingHealth = false,
                                healthRecheckError = null,
                                statusMessage = "Health updated: ${result.healthStatus}",
                            )
                        }
                    }
                    .onFailure { error ->
                        // Keep the saved photo even when offline / AI fails so the user doesn't lose it.
                        plantRepository.addPlantPhoto(
                            plantId = plant.id,
                            filePath = saved.absolutePath,
                            isPrimary = isFirstPhoto,
                            caption = "Health check photo (offline)",
                        )
                        transientState.update {
                            it.copy(
                                isRecheckingHealth = false,
                                healthRecheckError = error.message
                                    ?: "AI health re-check unavailable right now. Your photo was saved.",
                            )
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                transientState.update {
                    it.copy(
                        isRecheckingHealth = false,
                        healthRecheckError = e.message
                            ?: "Unable to re-check plant health right now.",
                    )
                }
            }
        }
    }

    fun dismissHealthRecheckError() {
        transientState.update { it.copy(healthRecheckError = null) }
    }

    fun startMovingSelectedPlant() {
        val plant = uiState.value.selectedPlantDetail?.plant ?: return
        selectedPlantIdFlow.value = null
        transientState.update {
            it.copy(
                movingPlant = plant,
                moveDraftPin = NormalizedMapPoint(plant.mapX, plant.mapY),
                healthRecheckError = null,
            )
        }
    }

    fun updateMoveDraftPin(point: NormalizedMapPoint) {
        transientState.update {
            if (it.movingPlant == null) it else it.copy(moveDraftPin = point)
        }
    }

    fun cancelMovingPlant() {
        transientState.update {
            it.copy(
                movingPlant = null,
                moveDraftPin = null,
            )
        }
    }

    fun confirmMovePlant() {
        val plant = transientState.value.movingPlant ?: return
        val draft = transientState.value.moveDraftPin ?: return
        transientState.update {
            it.copy(
                movingPlant = null,
                moveDraftPin = null,
            )
        }
        viewModelScope.launch {
            runCatching {
                plantRepository.movePlant(
                    plantId = plant.id,
                    mapX = draft.mapX,
                    mapY = draft.mapY,
                )
            }.onSuccess {
                transientState.update {
                    it.copy(statusMessage = "Moved ${plant.nickname?.takeIf(String::isNotBlank) ?: plant.commonName}.")
                }
            }.onFailure { error ->
                transientState.update {
                    it.copy(errorMessage = error.message ?: "Unable to move plant.")
                }
            }
        }
    }

    fun requestDeletePlant(plant: PlantEntity) {
        transientState.update { it.copy(plantPendingDelete = plant) }
    }

    fun cancelDeletePlant() {
        transientState.update { it.copy(plantPendingDelete = null) }
    }

    fun confirmDeletePlant() {
        val target = transientState.value.plantPendingDelete ?: return
        healthRecheckJob?.cancel()
        transientState.update {
            it.copy(
                plantPendingDelete = null,
                movingPlant = it.movingPlant?.takeUnless { moving -> moving.id == target.id },
                moveDraftPin = if (it.movingPlant?.id == target.id) null else it.moveDraftPin,
                isRecheckingHealth = false,
                healthRecheckError = null,
            )
        }
        if (selectedPlantIdFlow.value == target.id) {
            selectedPlantIdFlow.value = null
        }
        viewModelScope.launch {
            runCatching {
                plantRepository.deletePlant(target.id)
            }.onSuccess {
                transientState.update {
                    it.copy(
                        statusMessage = "Removed ${target.nickname?.takeIf(String::isNotBlank) ?: target.commonName}.",
                    )
                }
            }.onFailure { error ->
                transientState.update {
                    it.copy(errorMessage = error.message ?: "Could not delete plant.")
                }
            }
        }
    }

    fun togglePeekSatellite() {
        transientState.update { it.copy(peekSatellite = !it.peekSatellite) }
    }

    fun openAddPropertySheet() {
        transientState.update { it.copy(propertyEditor = PropertyFormState()) }
    }

    fun openEditPropertySheet(property: PropertyEntity) {
        transientState.update {
            it.copy(propertyEditor = PropertyFormState.fromEntity(property))
        }
    }

    fun dismissPropertyEditor() {
        transientState.update { it.copy(propertyEditor = null) }
    }

    fun updatePropertyName(value: String) {
        transientState.update { state ->
            state.copy(propertyEditor = state.propertyEditor?.copy(name = value, nameError = null))
        }
    }

    fun updatePropertyType(type: PropertyType) {
        transientState.update { state ->
            state.copy(propertyEditor = state.propertyEditor?.withPropertyType(type))
        }
    }

    fun updatePropertyHemisphere(hemisphere: String) {
        transientState.update { state ->
            state.copy(propertyEditor = state.propertyEditor?.copy(hemisphere = hemisphere))
        }
    }

    fun updatePropertyClimateZone(climateZone: String) {
        transientState.update { state ->
            state.copy(propertyEditor = state.propertyEditor?.copy(climateZone = climateZone))
        }
    }

    fun updatePropertyNotes(notes: String) {
        transientState.update { state ->
            state.copy(propertyEditor = state.propertyEditor?.copy(notes = notes))
        }
    }

    fun toggleTenantTask(taskType: TaskType) {
        transientState.update { state ->
            state.copy(propertyEditor = state.propertyEditor?.toggleTenantTask(taskType))
        }
    }

    fun saveProperty() {
        val form = transientState.value.propertyEditor ?: return
        if (form.isSaving) return

        val validationError = form.validateName()
        if (validationError != null) {
            transientState.update {
                it.copy(propertyEditor = form.copy(nameError = validationError))
            }
            return
        }

        transientState.update { it.copy(propertyEditor = form.copy(isSaving = true)) }
        viewModelScope.launch {
            runCatching {
                propertyRepository.saveProperty(
                    id = form.id,
                    name = form.name,
                    propertyType = form.propertyType,
                    climateZone = form.climateZone.ifBlank { AiConfig.DEFAULT_CLIMATE_ZONE },
                    hemisphere = form.hemisphere.ifBlank { AiConfig.DEFAULT_HEMISPHERE },
                    notes = form.notes,
                    tenantHandledTasks = form.effectiveTenantTasks(),
                )
            }.onSuccess { savedId ->
                selectedPropertyId.value = savedId
                transientState.update {
                    it.copy(
                        propertyEditor = null,
                        statusMessage = if (form.isEditing) {
                            "Updated ${form.name.trim()}."
                        } else {
                            "Added ${form.name.trim()}."
                        },
                    )
                }
            }.onFailure { error ->
                transientState.update {
                    it.copy(
                        propertyEditor = form.copy(isSaving = false),
                        errorMessage = error.message ?: "Failed to save property.",
                    )
                }
            }
        }
    }

    fun requestDeleteProperty(property: PropertyEntity) {
        transientState.update {
            it.copy(
                propertyEditor = null,
                propertyPendingDelete = property,
            )
        }
    }

    fun cancelDeleteProperty() {
        transientState.update { it.copy(propertyPendingDelete = null) }
    }

    fun confirmDeleteProperty() {
        val target = transientState.value.propertyPendingDelete ?: return
        cartoonizeJob?.cancel()
        transientState.update { it.copy(propertyPendingDelete = null) }
        viewModelScope.launch {
            runCatching {
                propertyRepository.deleteProperty(target.id)
            }.onSuccess {
                if (selectedPropertyId.value == target.id) {
                    selectedPropertyId.value = null
                }
                selectedPlantIdFlow.value = null
                transientState.update {
                    it.copy(
                        movingPlant = null,
                        moveDraftPin = null,
                        peekSatellite = false,
                        mapGenerationError = null,
                        statusMessage = "Deleted ${target.name}.",
                    )
                }
            }.onFailure { error ->
                transientState.update {
                    it.copy(errorMessage = error.message ?: "Could not delete property.")
                }
            }
        }
    }

    fun importSatelliteMap(uri: Uri) {
        val property = uiState.value.activeProperty ?: return
        cartoonizeJob?.cancel()
        transientState.update {
            it.copy(
                isImportingSatellite = true,
                isGeneratingCartoonMap = false,
                mapGenerationError = null,
                peekSatellite = false,
            )
        }
        viewModelScope.launch {
            runCatching {
                val saved = imageStore.saveFromUri(
                    uri = uri,
                    bucket = ImageBucket.MAPS,
                    prefix = "sat_${property.id}",
                    maxDimensionPx = AiConfig.MAX_MAP_DIMENSION_PX,
                )
                propertyRepository.updateMaps(
                    propertyId = property.id,
                    satelliteImagePath = saved.absolutePath,
                    mapAspectRatio = saved.aspectRatio,
                    clearCartoonMap = true,
                )
            }.onSuccess {
                transientState.update {
                    it.copy(
                        isImportingSatellite = false,
                        statusMessage = "Satellite image imported. Tap Generate Cartoon Map to illustrate it.",
                    )
                }
            }.onFailure { error ->
                transientState.update {
                    it.copy(
                        isImportingSatellite = false,
                        errorMessage = error.message ?: "Unable to import satellite image.",
                    )
                }
            }
        }
    }

    fun openAerialFinder() {
        val savedKey = aerialTileFetcher.getLinzApiKey()
        transientState.update { state ->
            state.copy(
                aerialFinder = AerialFinderUiState(
                    isOpen = true,
                    linzApiKey = savedKey,
                    selectedProvider = if (savedKey.isNotBlank()) {
                        AerialTileProvider.LINZ_NZ_AERIAL
                    } else {
                        AerialTileProvider.ESRI_WORLD_IMAGERY
                    },
                ),
            )
        }
    }

    fun dismissAerialFinder() {
        aerialFetchJob?.cancel()
        val previousBitmap = transientState.value.aerialFinder.stitchedImage?.bitmap
        transientState.update { state ->
            state.copy(aerialFinder = AerialFinderUiState(isOpen = false))
        }
        if (previousBitmap != null && !previousBitmap.isRecycled) {
            previousBitmap.recycle()
        }
    }

    fun updateAerialQuery(query: String) {
        transientState.update { state ->
            state.copy(
                aerialFinder = state.aerialFinder.copy(
                    query = query,
                    errorMessage = null,
                ),
            )
        }
    }

    fun searchAerialAddress() {
        val query = transientState.value.aerialFinder.query.trim()
        if (query.isEmpty()) return
        aerialFetchJob?.cancel()
        val previousBitmap = transientState.value.aerialFinder.stitchedImage?.bitmap
        transientState.update { state ->
            state.copy(
                aerialFinder = state.aerialFinder.copy(
                    isSearchingAddress = true,
                    errorMessage = null,
                    stitchedImage = null,
                    searchResults = emptyList(),
                ),
            )
        }
        if (previousBitmap != null && !previousBitmap.isRecycled) {
            previousBitmap.recycle()
        }

        aerialFetchJob = viewModelScope.launch {
            aerialTileFetcher.searchAddress(query)
                .onSuccess { results ->
                    if (results.isEmpty()) {
                        transientState.update { state ->
                            state.copy(
                                aerialFinder = state.aerialFinder.copy(
                                    isSearchingAddress = false,
                                    errorMessage = "No matching addresses found. Try adding your city or postcode.",
                                ),
                            )
                        }
                    } else if (results.size == 1) {
                        transientState.update { state ->
                            state.copy(
                                aerialFinder = state.aerialFinder.copy(
                                    isSearchingAddress = false,
                                    searchResults = results,
                                ),
                            )
                        }
                        selectAerialSearchResult(results.first())
                    } else {
                        transientState.update { state ->
                            state.copy(
                                aerialFinder = state.aerialFinder.copy(
                                    isSearchingAddress = false,
                                    searchResults = results,
                                ),
                            )
                        }
                    }
                }
                .onFailure { error ->
                    transientState.update { state ->
                        state.copy(
                            aerialFinder = state.aerialFinder.copy(
                                isSearchingAddress = false,
                                errorMessage = error.message ?: "Unable to search address.",
                            ),
                        )
                    }
                }
        }
    }

    fun useCurrentLocationForAerial() {
        aerialFetchJob?.cancel()
        transientState.update { state ->
            state.copy(
                aerialFinder = state.aerialFinder.copy(
                    isLocatingGps = true,
                    errorMessage = null,
                ),
            )
        }
        aerialFetchJob = viewModelScope.launch {
            aerialTileFetcher.getCurrentLocation()
                .onSuccess { location ->
                    transientState.update { state ->
                        state.copy(
                            aerialFinder = state.aerialFinder.copy(
                                isLocatingGps = false,
                                query = location.displayName,
                                searchResults = listOf(location),
                            ),
                        )
                    }
                    selectAerialSearchResult(location)
                }
                .onFailure { error ->
                    transientState.update { state ->
                        state.copy(
                            aerialFinder = state.aerialFinder.copy(
                                isLocatingGps = false,
                                errorMessage = error.message ?: "Unable to determine your location.",
                            ),
                        )
                    }
                }
        }
    }

    fun reportLocationPermissionDenied() {
        transientState.update { state ->
            state.copy(
                aerialFinder = state.aerialFinder.copy(
                    isLocatingGps = false,
                    errorMessage = "Location permission denied. Search your street address above or import a screenshot from your gallery.",
                ),
            )
        }
    }

    fun selectAerialSearchResult(result: GeoLocationResult) {
        val finder = transientState.value.aerialFinder
        val provider = if (finder.selectedProvider == AerialTileProvider.LINZ_NZ_AERIAL && finder.linzApiKey.isBlank()) {
            AerialTileProvider.ESRI_WORLD_IMAGERY
        } else {
            finder.selectedProvider
        }
        fetchAerialTilesFor(result, provider, finder.linzApiKey)
    }

    fun selectAerialProvider(provider: AerialTileProvider) {
        val finder = transientState.value.aerialFinder
        if (provider == AerialTileProvider.LINZ_NZ_AERIAL && finder.linzApiKey.isBlank()) {
            transientState.update { state ->
                state.copy(
                    aerialFinder = state.aerialFinder.copy(
                        selectedProvider = provider,
                        showLinzKeyEditor = true,
                        errorMessage = null,
                    ),
                )
            }
            return
        }
        transientState.update { state ->
            state.copy(
                aerialFinder = state.aerialFinder.copy(
                    selectedProvider = provider,
                    errorMessage = null,
                ),
            )
        }
        val selected = finder.selectedLocation
        if (selected != null) {
            fetchAerialTilesFor(selected, provider, finder.linzApiKey)
        }
    }

    fun toggleLinzKeyEditor() {
        transientState.update { state ->
            state.copy(
                aerialFinder = state.aerialFinder.copy(
                    showLinzKeyEditor = !state.aerialFinder.showLinzKeyEditor,
                ),
            )
        }
    }

    fun saveLinzApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        aerialTileFetcher.saveLinzApiKey(trimmed)
        val nextProvider = if (trimmed.isNotEmpty()) {
            AerialTileProvider.LINZ_NZ_AERIAL
        } else {
            AerialTileProvider.ESRI_WORLD_IMAGERY
        }
        val selected = transientState.value.aerialFinder.selectedLocation
        transientState.update { state ->
            state.copy(
                aerialFinder = state.aerialFinder.copy(
                    linzApiKey = trimmed,
                    selectedProvider = nextProvider,
                    showLinzKeyEditor = false,
                    errorMessage = null,
                ),
            )
        }
        if (selected != null) {
            fetchAerialTilesFor(selected, nextProvider, trimmed)
        }
    }

    private fun fetchAerialTilesFor(
        location: GeoLocationResult,
        provider: AerialTileProvider,
        linzKey: String,
    ) {
        aerialFetchJob?.cancel()
        val previousBitmap = transientState.value.aerialFinder.stitchedImage?.bitmap
        transientState.update { state ->
            state.copy(
                aerialFinder = state.aerialFinder.copy(
                    selectedLocation = location,
                    isFetchingTiles = true,
                    stitchedImage = null,
                    errorMessage = null,
                ),
            )
        }
        if (previousBitmap != null && !previousBitmap.isRecycled) {
            previousBitmap.recycle()
        }

        aerialFetchJob = viewModelScope.launch {
            aerialTileFetcher.fetchAerialGrid(
                latitude = location.latitude,
                longitude = location.longitude,
                preferredProvider = provider,
                linzApiKey = linzKey,
            ).onSuccess { stitched ->
                transientState.update { state ->
                    state.copy(
                        aerialFinder = state.aerialFinder.copy(
                            isFetchingTiles = false,
                            stitchedImage = stitched,
                            errorMessage = null,
                        ),
                    )
                }
            }.onFailure { error ->
                transientState.update { state ->
                    state.copy(
                        aerialFinder = state.aerialFinder.copy(
                            isFetchingTiles = false,
                            errorMessage = error.message ?: "Unable to fetch satellite imagery.",
                        ),
                    )
                }
            }
        }
    }

    /**
     * Crops the stitched aerial bitmap strictly to the user's framed box, saves it locally as the
     * property's satellite image, dismisses the finder, and launches Gemini cartoonization.
     */
    fun confirmFramedAerialCrop(cropRect: PixelCropRect) {
        val property = uiState.value.activeProperty ?: return
        val stitched = transientState.value.aerialFinder.stitchedImage ?: return
        if (transientState.value.aerialFinder.isCommittingCrop) return

        cartoonizeJob?.cancel()
        transientState.update { state ->
            state.copy(
                aerialFinder = state.aerialFinder.copy(
                    isCommittingCrop = true,
                    errorMessage = null,
                ),
            )
        }

        viewModelScope.launch {
            runCatching {
                val croppedBitmap = aerialTileFetcher.cropStitchedBitmap(stitched.bitmap, cropRect)
                try {
                    imageStore.saveBitmap(
                        bitmap = croppedBitmap,
                        bucket = ImageBucket.MAPS,
                        prefix = "sat_${property.id}",
                        maxDimensionPx = AiConfig.MAX_MAP_DIMENSION_PX,
                    )
                } finally {
                    if (!croppedBitmap.isRecycled) croppedBitmap.recycle()
                }
            }.onSuccess { saved ->
                propertyRepository.updateMaps(
                    propertyId = property.id,
                    satelliteImagePath = saved.absolutePath,
                    mapAspectRatio = saved.aspectRatio,
                    clearCartoonMap = true,
                )
                dismissAerialFinder()
                generateCartoonMapFor(
                    propertyId = property.id,
                    propertyName = property.name,
                    satellitePath = saved.absolutePath,
                )
            }.onFailure { error ->
                transientState.update { state ->
                    state.copy(
                        aerialFinder = state.aerialFinder.copy(
                            isCommittingCrop = false,
                            errorMessage = error.message ?: "Unable to crop and save satellite view.",
                        ),
                    )
                }
            }
        }
    }

    fun generateCartoonMap() {
        val property = uiState.value.activeProperty ?: return
        val satellitePath = property.satelliteImagePath
        if (satellitePath.isNullOrBlank()) {
            transientState.update {
                it.copy(mapGenerationError = "Find or import a top-down satellite image first.")
            }
            return
        }
        generateCartoonMapFor(
            propertyId = property.id,
            propertyName = property.name,
            satellitePath = satellitePath,
        )
    }

    private fun generateCartoonMapFor(
        propertyId: Long,
        propertyName: String,
        satellitePath: String,
    ) {
        cartoonizeJob?.cancel()
        transientState.update {
            it.copy(
                isGeneratingCartoonMap = true,
                mapGenerationError = null,
                peekSatellite = false,
            )
        }

        cartoonizeJob = viewModelScope.launch {
            try {
                val satelliteBitmap = imageStore.loadBitmap(
                    absolutePath = satellitePath,
                    maxDimensionPx = AiConfig.MAX_MAP_DIMENSION_PX,
                )
                if (satelliteBitmap == null) {
                    transientState.update {
                        it.copy(
                            isGeneratingCartoonMap = false,
                            mapGenerationError = "Could not open the saved satellite photo. Try fetching or importing it again.",
                        )
                    }
                    return@launch
                }

                val generationResult = try {
                    mapCartoonizerService.cartoonizeSatelliteMap(
                        satelliteBitmap = satelliteBitmap,
                        propertyName = propertyName,
                    )
                } finally {
                    satelliteBitmap.recycle()
                }

                generationResult
                    .onSuccess { cartoonBitmap ->
                        val savedCartoon = try {
                            imageStore.saveBitmap(
                                bitmap = cartoonBitmap,
                                bucket = ImageBucket.MAPS,
                                prefix = "cartoon_$propertyId",
                                maxDimensionPx = AiConfig.MAX_MAP_DIMENSION_PX,
                            )
                        } finally {
                            cartoonBitmap.recycle()
                        }

                        propertyRepository.updateMaps(
                            propertyId = propertyId,
                            cartoonMapImagePath = savedCartoon.absolutePath,
                            mapAspectRatio = savedCartoon.aspectRatio,
                        )
                        transientState.update {
                            it.copy(
                                isGeneratingCartoonMap = false,
                                mapGenerationError = null,
                                peekSatellite = false,
                                statusMessage = "Cartoon map ready! Use Peek Satellite to verify alignment.",
                            )
                        }
                    }
                    .onFailure { error ->
                        transientState.update {
                            it.copy(
                                isGeneratingCartoonMap = false,
                                mapGenerationError = error.message
                                    ?: "Couldn't generate a cartoon map. Try again.",
                            )
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                transientState.update {
                    it.copy(
                        isGeneratingCartoonMap = false,
                        mapGenerationError = e.message ?: "Unexpected error while generating cartoon map.",
                    )
                }
            }
        }
    }

    override fun onCleared() {
        val bitmap = transientState.value.aerialFinder.stitchedImage?.bitmap
        if (bitmap != null && !bitmap.isRecycled) {
            bitmap.recycle()
        }
        super.onCleared()
    }

    fun dismissMapGenerationError() {
        transientState.update { it.copy(mapGenerationError = null) }
    }

    fun dismissStatusMessage() {
        transientState.update { it.copy(statusMessage = null) }
    }

    fun dismissErrorMessage() {
        transientState.update { it.copy(errorMessage = null) }
    }

    private fun endOfTodayEpochMillis(): Long =
        LocalDate.now()
            .plusDays(1)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli() - 1L

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(MapViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return MapViewModel(
                        propertyRepository = container.propertyRepository,
                        plantRepository = container.plantRepository,
                        scheduleRepository = container.scheduleRepository,
                        shedRepository = container.shedRepository,
                        imageStore = container.imageStore,
                        mapCartoonizerService = container.mapCartoonizerService,
                        plantAiService = container.plantAiService,
                        aerialTileFetcher = container.aerialTileFetcher,
                    ) as T
                }
            }
    }
}
