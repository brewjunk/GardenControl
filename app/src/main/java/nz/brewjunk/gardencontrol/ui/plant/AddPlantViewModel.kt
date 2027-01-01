package nz.brewjunk.gardencontrol.ui.plant

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nz.brewjunk.gardencontrol.data.ai.AiConfig
import nz.brewjunk.gardencontrol.data.ai.PlantAiService
import nz.brewjunk.gardencontrol.data.ai.PlantAnalysisContext
import nz.brewjunk.gardencontrol.data.ai.PlantAnalysisResult
import nz.brewjunk.gardencontrol.data.ai.SuggestedCareTask
import nz.brewjunk.gardencontrol.data.ai.defaultColorsForArchetype
import nz.brewjunk.gardencontrol.data.local.CareTaskEntity
import nz.brewjunk.gardencontrol.data.local.GardenJsonCodec
import nz.brewjunk.gardencontrol.data.local.ImageBucket
import nz.brewjunk.gardencontrol.data.local.LocalImageStore
import nz.brewjunk.gardencontrol.data.local.PlantEntity
import nz.brewjunk.gardencontrol.data.local.PlantWithDueCount
import nz.brewjunk.gardencontrol.data.local.PropertyEntity
import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.CanopySize
import nz.brewjunk.gardencontrol.data.model.HandledBy
import nz.brewjunk.gardencontrol.data.model.PlantArchetype
import nz.brewjunk.gardencontrol.data.model.RecurrenceType
import nz.brewjunk.gardencontrol.data.model.TaskType
import nz.brewjunk.gardencontrol.data.repository.PlantRepository
import nz.brewjunk.gardencontrol.data.repository.PropertyRepository
import nz.brewjunk.gardencontrol.data.repository.ShedRepository
import nz.brewjunk.gardencontrol.di.AppContainer
import nz.brewjunk.gardencontrol.domain.NormalizedMapPoint
import nz.brewjunk.gardencontrol.domain.TaskScheduleCalculator
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

enum class AddPlantStep(val stepNumber: Int, val label: String) {
    PHOTO(1, "Photo"),
    PIN_ON_MAP(2, "Pin on Map"),
    ANALYZING(3, "AI Analysis"),
    REVIEW(4, "Review & Save"),
}

data class EditableCareTask(
    val localId: String = UUID.randomUUID().toString(),
    val isSelected: Boolean = true,
    val title: String = "",
    val taskType: TaskType = TaskType.OTHER,
    val instructions: String = "",
    val matchedShedItemId: Long? = null,
    val matchedShedItemName: String? = null,
    val requiresPurchase: Boolean = false,
    val suggestedProductNote: String? = null,
    val handledBy: HandledBy = HandledBy.OWNER,
    val recurrenceType: RecurrenceType = RecurrenceType.ONE_OFF,
    val intervalDays: Int? = null,
    val activeMonths: List<Int> = emptyList(),
) {
    fun toCareTaskEntity(
        propertyId: Long,
        referenceDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): CareTaskEntity {
        val safeInterval = if (recurrenceType == RecurrenceType.INTERVAL_DAYS) {
            (intervalDays ?: 14).coerceIn(
                TaskScheduleCalculator.MIN_INTERVAL_DAYS,
                TaskScheduleCalculator.MAX_INTERVAL_DAYS,
            )
        } else {
            null
        }
        val safeMonths = if (recurrenceType == RecurrenceType.SEASONAL_MONTHS) {
            activeMonths.filter { it in 1..12 }.distinct().sorted()
        } else {
            emptyList()
        }
        val effectiveRecurrence = if (recurrenceType == RecurrenceType.SEASONAL_MONTHS && safeMonths.isEmpty()) {
            RecurrenceType.ONE_OFF
        } else {
            recurrenceType
        }
        val nextDueAt = TaskScheduleCalculator.computeInitialDueAt(
            recurrenceType = effectiveRecurrence,
            intervalDays = safeInterval,
            activeMonths = safeMonths,
            referenceDate = referenceDate,
            zoneId = zoneId,
        )
        return CareTaskEntity(
            plantId = 0L,
            propertyId = propertyId,
            title = title.trim(),
            taskType = taskType,
            instructions = instructions.trim(),
            recommendedShedItemId = matchedShedItemId,
            requiresPurchase = if (matchedShedItemId != null) false else requiresPurchase,
            suggestedProductNote = if (matchedShedItemId != null) {
                null
            } else {
                suggestedProductNote?.trim()?.takeIf { it.isNotEmpty() }
            },
            handledBy = handledBy,
            recurrenceType = effectiveRecurrence,
            intervalDays = safeInterval,
            activeMonthsJson = if (effectiveRecurrence == RecurrenceType.SEASONAL_MONTHS) {
                GardenJsonCodec.encodeMonths(safeMonths)
            } else {
                null
            },
            nextDueAt = nextDueAt,
            isEnabled = true,
        )
    }

    companion object {
        fun fromSuggestion(task: SuggestedCareTask): EditableCareTask = EditableCareTask(
            isSelected = true,
            title = task.title,
            taskType = task.taskType,
            instructions = task.instructions,
            matchedShedItemId = task.matchedShedItemId,
            matchedShedItemName = task.matchedShedItemName,
            requiresPurchase = task.requiresPurchase,
            suggestedProductNote = task.suggestedProductNote,
            handledBy = task.handledBy,
            recurrenceType = task.recurrenceType,
            intervalDays = task.intervalDays,
            activeMonths = task.activeMonths,
        )
    }
}

data class AddPlantReviewForm(
    val commonName: String = "",
    val scientificName: String = "",
    val nickname: String = "",
    val archetype: PlantArchetype = PlantArchetype.SHRUB_BUSH,
    val primaryColorHex: String = "#2E7D32",
    val accentColorHex: String = "#81C784",
    val canopySize: CanopySize = CanopySize.MEDIUM,
    val sunNeeds: String = "",
    val waterNeeds: String = "",
    val soilNeeds: String = "",
    val pruningGuide: String = "",
    val feedingGuide: String = "",
    val healthStatus: String = "Healthy",
    val aiSummary: String = "",
    val confidence: Float? = null,
    val notes: String = "",
    val tasks: List<EditableCareTask> = emptyList(),
    val commonNameError: String? = null,
) {
    fun validateCommonName(): String? =
        if (commonName.trim().isEmpty()) "Enter a common plant name." else null

    companion object {
        fun fromAnalysis(result: PlantAnalysisResult): AddPlantReviewForm = AddPlantReviewForm(
            commonName = result.commonName,
            scientificName = result.scientificName,
            archetype = result.archetype,
            primaryColorHex = result.primaryColorHex,
            accentColorHex = result.accentColorHex,
            canopySize = result.canopySize,
            sunNeeds = result.sunNeeds,
            waterNeeds = result.waterNeeds,
            soilNeeds = result.soilNeeds,
            pruningGuide = result.pruningGuide,
            feedingGuide = result.feedingGuide,
            healthStatus = result.healthStatus,
            aiSummary = result.aiSummary,
            confidence = result.confidence,
            tasks = result.tasks.map { EditableCareTask.fromSuggestion(it) },
        )
    }
}

data class AddPlantUiState(
    val step: AddPlantStep = AddPlantStep.PHOTO,
    val isLoadingContext: Boolean = true,
    val property: PropertyEntity? = null,
    val existingPlants: List<PlantWithDueCount> = emptyList(),
    val availableShedItems: List<ShedItemEntity> = emptyList(),
    val photoPath: String? = null,
    val isSavingPhoto: Boolean = false,
    val draftPin: NormalizedMapPoint? = null,
    val peekSatellite: Boolean = false,
    val isAnalyzing: Boolean = false,
    val analysisError: String? = null,
    val reviewForm: AddPlantReviewForm = AddPlantReviewForm(),
    val isSavingPlant: Boolean = false,
    val errorMessage: String? = null,
    val savedPlantId: Long? = null,
)

class AddPlantViewModel(
    private val propertyId: Long,
    private val propertyRepository: PropertyRepository,
    private val plantRepository: PlantRepository,
    private val shedRepository: ShedRepository,
    private val imageStore: LocalImageStore,
    private val plantAiService: PlantAiService,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddPlantUiState())
    val uiState: StateFlow<AddPlantUiState> = _uiState.asStateFlow()

    private var analyzeJob: Job? = null
    private var savedSuccessfully = false

    init {
        loadInitialContext()
    }

    private fun loadInitialContext() {
        viewModelScope.launch {
            runCatching {
                val property = propertyRepository.getProperty(propertyId)
                    ?: error("Property could not be found.")
                val availableShed = shedRepository.getAvailableItems()
                val existingPlants = plantRepository.observePlantsForProperty(
                    propertyId = property.id,
                    dueBeforeEpochMillis = TaskScheduleCalculator.endOfDayEpochMillis(LocalDate.now()),
                ).first()
                Triple(property, availableShed, existingPlants)
            }.onSuccess { (property, availableShed, existingPlants) ->
                _uiState.update {
                    it.copy(
                        isLoadingContext = false,
                        property = property,
                        availableShedItems = availableShed,
                        existingPlants = existingPlants,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoadingContext = false,
                        errorMessage = error.message ?: "Unable to load property details.",
                    )
                }
            }
        }
    }

    fun onPhotoSelected(uri: Uri, tempCacheFilePath: String? = null) {
        if (_uiState.value.isSavingPhoto) return
        val previousPhotoPath = _uiState.value.photoPath
        _uiState.update { it.copy(isSavingPhoto = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val saved = imageStore.saveFromUri(
                    uri = uri,
                    bucket = ImageBucket.PLANTS,
                    prefix = "plant_${propertyId}",
                    maxDimensionPx = AiConfig.MAX_PHOTO_DIMENSION_PX,
                )
                if (!previousPhotoPath.isNullOrBlank() && previousPhotoPath != saved.absolutePath) {
                    imageStore.deleteFile(previousPhotoPath)
                }
                _uiState.update {
                    it.copy(
                        isSavingPhoto = false,
                        photoPath = saved.absolutePath,
                        analysisError = null,
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isSavingPhoto = false,
                        errorMessage = error.message ?: "Unable to load selected photo.",
                    )
                }
            } finally {
                imageStore.deleteTempCameraFile(tempCacheFilePath)
            }
        }
    }

    fun proceedToPinOnMap() {
        _uiState.update {
            it.copy(
                step = AddPlantStep.PIN_ON_MAP,
                errorMessage = null,
            )
        }
    }

    fun placePin(point: NormalizedMapPoint) {
        _uiState.update {
            it.copy(
                draftPin = NormalizedMapPoint(
                    mapX = point.mapX.coerceIn(0f, 1f),
                    mapY = point.mapY.coerceIn(0f, 1f),
                ),
                errorMessage = null,
            )
        }
    }

    fun togglePeekSatellite() {
        _uiState.update { it.copy(peekSatellite = !it.peekSatellite) }
    }

    fun proceedFromPinStep() {
        val state = _uiState.value
        if (state.draftPin == null) {
            _uiState.update { it.copy(errorMessage = "Tap the map to pin where this plant grows.") }
            return
        }
        if (state.photoPath.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    step = AddPlantStep.REVIEW,
                    errorMessage = null,
                )
            }
        } else {
            runPlantAnalysis()
        }
    }

    fun runPlantAnalysis() {
        val state = _uiState.value
        val property = state.property ?: return
        val photoPath = state.photoPath
        if (photoPath.isNullOrBlank()) {
            _uiState.update { it.copy(step = AddPlantStep.REVIEW) }
            return
        }

        analyzeJob?.cancel()
        _uiState.update {
            it.copy(
                step = AddPlantStep.ANALYZING,
                isAnalyzing = true,
                analysisError = null,
                errorMessage = null,
            )
        }

        analyzeJob = viewModelScope.launch {
            var bitmap = null as android.graphics.Bitmap?
            try {
                val freshShedItems = shedRepository.getAvailableItems()
                _uiState.update { it.copy(availableShedItems = freshShedItems) }

                bitmap = imageStore.loadBitmap(
                    absolutePath = photoPath,
                    maxDimensionPx = AiConfig.MAX_PHOTO_DIMENSION_PX,
                ) ?: throw IllegalStateException("Saved plant photo could not be opened.")

                val context = PlantAnalysisContext(
                    propertyName = property.name,
                    propertyType = property.propertyType,
                    hemisphere = property.hemisphere.ifBlank { AiConfig.DEFAULT_HEMISPHERE },
                    climateZone = property.climateZone.ifBlank { AiConfig.DEFAULT_CLIMATE_ZONE },
                    currentMonth = LocalDate.now().monthValue,
                    tenantHandledTasks = GardenJsonCodec.decodeTaskTypes(property.tenantHandledTasksJson),
                    availableShedItems = freshShedItems,
                )

                val result = plantAiService.analyzePlant(bitmap, context)
                result.onSuccess { analysis ->
                    _uiState.update { current ->
                        current.copy(
                            step = AddPlantStep.REVIEW,
                            isAnalyzing = false,
                            analysisError = null,
                            reviewForm = AddPlantReviewForm.fromAnalysis(analysis),
                        )
                    }
                }.onFailure { error ->
                    _uiState.update { current ->
                        current.copy(
                            isAnalyzing = false,
                            analysisError = friendlyAnalysisError(error),
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { current ->
                    current.copy(
                        isAnalyzing = false,
                        analysisError = friendlyAnalysisError(e),
                    )
                }
            } finally {
                if (bitmap != null && !bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    fun continueManuallyFromAnalysis() {
        analyzeJob?.cancel()
        _uiState.update {
            it.copy(
                step = AddPlantStep.REVIEW,
                isAnalyzing = false,
                analysisError = null,
            )
        }
    }

    /**
     * Steps backwards through the wizard. Returns `true` if handled internally, or `false` if the
     * caller should close the Add Plant flow.
     */
    fun navigateBack(): Boolean {
        val current = _uiState.value
        return when (current.step) {
            AddPlantStep.PHOTO -> false
            AddPlantStep.PIN_ON_MAP -> {
                _uiState.update { it.copy(step = AddPlantStep.PHOTO, errorMessage = null) }
                true
            }
            AddPlantStep.ANALYZING -> {
                analyzeJob?.cancel()
                _uiState.update {
                    it.copy(
                        step = AddPlantStep.PIN_ON_MAP,
                        isAnalyzing = false,
                        analysisError = null,
                    )
                }
                true
            }
            AddPlantStep.REVIEW -> {
                _uiState.update { it.copy(step = AddPlantStep.PIN_ON_MAP, errorMessage = null) }
                true
            }
        }
    }

    fun updateCommonName(value: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(commonName = value, commonNameError = null))
        }
    }

    fun updateScientificName(value: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(scientificName = value))
        }
    }

    fun updateNickname(value: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(nickname = value))
        }
    }

    fun selectArchetype(archetype: PlantArchetype) {
        val (defaultPrimary, defaultAccent) = defaultColorsForArchetype(archetype)
        _uiState.update { state ->
            val current = state.reviewForm
            val shouldApplyDefaults = current.confidence == null &&
                current.commonName.isBlank()
            state.copy(
                reviewForm = current.copy(
                    archetype = archetype,
                    primaryColorHex = if (shouldApplyDefaults) defaultPrimary else current.primaryColorHex,
                    accentColorHex = if (shouldApplyDefaults) defaultAccent else current.accentColorHex,
                ),
            )
        }
    }

    fun selectCanopySize(canopySize: CanopySize) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(canopySize = canopySize))
        }
    }

    fun selectPrimaryColor(hex: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(primaryColorHex = hex))
        }
    }

    fun selectAccentColor(hex: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(accentColorHex = hex))
        }
    }

    fun updateHealthStatus(value: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(healthStatus = value))
        }
    }

    fun updateAiSummary(value: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(aiSummary = value))
        }
    }

    fun updateSunNeeds(value: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(sunNeeds = value))
        }
    }

    fun updateWaterNeeds(value: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(waterNeeds = value))
        }
    }

    fun updateSoilNeeds(value: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(soilNeeds = value))
        }
    }

    fun updatePruningGuide(value: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(pruningGuide = value))
        }
    }

    fun updateFeedingGuide(value: String) {
        _uiState.update { state ->
            state.copy(reviewForm = state.reviewForm.copy(feedingGuide = value))
        }
    }

    fun toggleTaskSelected(localId: String) {
        updateTask(localId) { it.copy(isSelected = !it.isSelected) }
    }

    fun updateTaskTitle(localId: String, title: String) {
        updateTask(localId) { it.copy(title = title) }
    }

    fun updateTaskInstructions(localId: String, instructions: String) {
        updateTask(localId) { it.copy(instructions = instructions) }
    }

    fun toggleTaskHandledBy(localId: String) {
        updateTask(localId) { task ->
            val next = if (task.handledBy == HandledBy.OWNER) HandledBy.TENANT else HandledBy.OWNER
            task.copy(handledBy = next)
        }
    }

    fun assignTaskShedItem(localId: String, shedItem: ShedItemEntity?) {
        updateTask(localId) { task ->
            if (shedItem != null) {
                task.copy(
                    matchedShedItemId = shedItem.id,
                    matchedShedItemName = shedItem.name,
                    requiresPurchase = false,
                )
            } else {
                task.copy(
                    matchedShedItemId = null,
                    matchedShedItemName = null,
                )
            }
        }
    }

    fun removeTask(localId: String) {
        _uiState.update { state ->
            state.copy(
                reviewForm = state.reviewForm.copy(
                    tasks = state.reviewForm.tasks.filterNot { it.localId == localId },
                ),
            )
        }
    }

    fun addCustomTask() {
        _uiState.update { state ->
            val nextTasks = state.reviewForm.tasks + EditableCareTask(
                isSelected = true,
                title = "Routine Check & Water",
                taskType = TaskType.WATER,
                instructions = "Check soil moisture and water deeply if dry.",
                handledBy = HandledBy.OWNER,
                recurrenceType = RecurrenceType.INTERVAL_DAYS,
                intervalDays = 14,
            )
            state.copy(reviewForm = state.reviewForm.copy(tasks = nextTasks))
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun savePlant() {
        val state = _uiState.value
        if (state.isSavingPlant) return
        val property = state.property ?: return
        val pin = state.draftPin ?: NormalizedMapPoint(0.5f, 0.5f)
        val form = state.reviewForm

        val nameError = form.validateCommonName()
        if (nameError != null) {
            _uiState.update {
                it.copy(
                    reviewForm = form.copy(commonNameError = nameError),
                    errorMessage = nameError,
                )
            }
            return
        }

        _uiState.update { it.copy(isSavingPlant = true, errorMessage = null) }
        viewModelScope.launch {
            runCatching {
                val plantEntity = PlantEntity(
                    propertyId = property.id,
                    commonName = form.commonName.trim(),
                    scientificName = form.scientificName.trim(),
                    nickname = form.nickname.trim().takeIf { it.isNotEmpty() },
                    archetype = form.archetype,
                    primaryColorHex = form.primaryColorHex,
                    accentColorHex = form.accentColorHex,
                    canopySize = form.canopySize,
                    mapX = pin.mapX.coerceIn(0f, 1f),
                    mapY = pin.mapY.coerceIn(0f, 1f),
                    sunNeeds = form.sunNeeds.trim(),
                    waterNeeds = form.waterNeeds.trim(),
                    soilNeeds = form.soilNeeds.trim(),
                    pruningGuide = form.pruningGuide.trim(),
                    feedingGuide = form.feedingGuide.trim(),
                    healthStatus = form.healthStatus.trim().ifBlank { "Healthy" },
                    aiSummary = form.aiSummary.trim(),
                    notes = form.notes.trim(),
                )

                val taskEntities = form.tasks
                    .filter { it.isSelected && it.title.isNotBlank() }
                    .map { it.toCareTaskEntity(propertyId = property.id) }

                plantRepository.savePlantWithInitialData(
                    plant = plantEntity,
                    primaryPhotoPath = state.photoPath,
                    initialTasks = taskEntities,
                )
            }.onSuccess { newPlantId ->
                savedSuccessfully = true
                _uiState.update {
                    it.copy(
                        isSavingPlant = false,
                        savedPlantId = newPlantId,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSavingPlant = false,
                        errorMessage = error.message ?: "Unable to save plant.",
                    )
                }
            }
        }
    }

    private fun updateTask(localId: String, transform: (EditableCareTask) -> EditableCareTask) {
        _uiState.update { state ->
            state.copy(
                reviewForm = state.reviewForm.copy(
                    tasks = state.reviewForm.tasks.map { task ->
                        if (task.localId == localId) transform(task) else task
                    },
                ),
            )
        }
    }

    private fun friendlyAnalysisError(error: Throwable): String {
        val raw = error.message.orEmpty()
        return when {
            raw.contains("network", ignoreCase = true) ||
                raw.contains("unable to resolve host", ignoreCase = true) ->
                "You appear to be offline. Retry once connected, or continue manually."
            raw.isNotBlank() -> raw
            else -> "Could not analyze this photo right now. Retry or fill in details manually."
        }
    }

    override fun onCleared() {
        super.onCleared()
        analyzeJob?.cancel()
        if (!savedSuccessfully) {
            imageStore.deleteFile(_uiState.value.photoPath)
        }
    }

    companion object {
        fun factory(
            appContainer: AppContainer,
            propertyId: Long,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AddPlantViewModel(
                    propertyId = propertyId,
                    propertyRepository = appContainer.propertyRepository,
                    plantRepository = appContainer.plantRepository,
                    shedRepository = appContainer.shedRepository,
                    imageStore = appContainer.imageStore,
                    plantAiService = appContainer.plantAiService,
                ) as T
            }
        }
    }
}
