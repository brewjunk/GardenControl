package nz.brewjunk.gardencontrol.ui.shed

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nz.brewjunk.gardencontrol.data.ai.ShedAiService
import nz.brewjunk.gardencontrol.data.local.ImageBucket
import nz.brewjunk.gardencontrol.data.local.LocalImageStore
import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus
import nz.brewjunk.gardencontrol.data.repository.ShedRepository
import nz.brewjunk.gardencontrol.di.AppContainer

fun StockStatus.next(): StockStatus = when (this) {
    StockStatus.IN_STOCK -> StockStatus.LOW
    StockStatus.LOW -> StockStatus.EMPTY
    StockStatus.EMPTY -> StockStatus.IN_STOCK
}

fun ShedCategory.displayLabel(): String = when (this) {
    ShedCategory.FERTILIZER -> "Fertilizer"
    ShedCategory.SPRAY_PEST -> "Spray & Pest"
    ShedCategory.SOIL_MULCH -> "Soil & Mulch"
    ShedCategory.TOOL -> "Tool"
    ShedCategory.OTHER -> "Other"
}

fun StockStatus.displayLabel(): String = when (this) {
    StockStatus.IN_STOCK -> "In Stock"
    StockStatus.LOW -> "Low"
    StockStatus.EMPTY -> "Empty"
}

fun groupShedItems(
    items: List<ShedItemEntity>,
    selectedCategory: ShedCategory?,
): Map<ShedCategory, List<ShedItemEntity>> {
    val filtered = if (selectedCategory == null) items else items.filter { it.category == selectedCategory }
    val grouped = filtered.groupBy { it.category }
    return buildMap {
        ShedCategory.entries.forEach { category ->
            val list = grouped[category]
            if (!list.isNullOrEmpty()) {
                put(category, list)
            }
        }
    }
}

data class ShedItemEditorState(
    val id: Long = 0L,
    val name: String = "",
    val brand: String = "",
    val category: ShedCategory = ShedCategory.FERTILIZER,
    val activeIngredientsOrNpk: String = "",
    val usageNotes: String = "",
    val stockStatus: StockStatus = StockStatus.IN_STOCK,
    val photoPath: String? = null,
    val originalPhotoPath: String? = null,
    val originalRemoteId: String? = null,
    val nameError: String? = null,
    val isScanning: Boolean = false,
    val scanError: String? = null,
    val isSaving: Boolean = false,
) {
    val isEditing: Boolean get() = id != 0L

    fun validateName(): String? =
        if (name.trim().isEmpty()) "Enter a product or tool name." else null

    fun toEntity(): ShedItemEntity = ShedItemEntity(
        id = id,
        name = name.trim(),
        brand = brand.trim().ifEmpty { null },
        category = category,
        activeIngredientsOrNpk = activeIngredientsOrNpk.trim().ifEmpty { null },
        usageNotes = usageNotes.trim(),
        stockStatus = stockStatus,
        photoPath = photoPath,
        remoteId = originalRemoteId,
    )

    companion object {
        fun fromEntity(item: ShedItemEntity): ShedItemEditorState = ShedItemEditorState(
            id = item.id,
            name = item.name,
            brand = item.brand.orEmpty(),
            category = item.category,
            activeIngredientsOrNpk = item.activeIngredientsOrNpk.orEmpty(),
            usageNotes = item.usageNotes,
            stockStatus = item.stockStatus,
            photoPath = item.photoPath,
            originalPhotoPath = item.photoPath,
            originalRemoteId = item.remoteId,
        )
    }
}

data class ShedUiState(
    val allItemCount: Int = 0,
    val groupedItems: Map<ShedCategory, List<ShedItemEntity>> = emptyMap(),
    val selectedCategory: ShedCategory? = null,
    val editor: ShedItemEditorState? = null,
    val itemPendingDelete: ShedItemEntity? = null,
    val errorMessage: String? = null,
)

class ShedViewModel(
    private val shedRepository: ShedRepository,
    private val imageStore: LocalImageStore,
    private val shedAiService: ShedAiService,
) : ViewModel() {
    private val selectedCategory = MutableStateFlow<ShedCategory?>(null)
    private val editorState = MutableStateFlow<ShedItemEditorState?>(null)
    private val itemPendingDelete = MutableStateFlow<ShedItemEntity?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private var scanJob: Job? = null

    val uiState: StateFlow<ShedUiState> = combine(
        shedRepository.observeItems()
            .catch { error ->
                errorMessage.value = error.message ?: "Unable to load shed inventory."
                emit(emptyList())
            },
        selectedCategory,
        editorState,
        itemPendingDelete,
        errorMessage,
    ) { items, category, editor, pendingDelete, error ->
        ShedUiState(
            allItemCount = items.size,
            groupedItems = groupShedItems(items, category),
            selectedCategory = category,
            editor = editor,
            itemPendingDelete = pendingDelete,
            errorMessage = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShedUiState(),
    )

    fun selectCategory(category: ShedCategory?) {
        selectedCategory.value = category
    }

    fun cycleStockStatus(item: ShedItemEntity) {
        viewModelScope.launch {
            runCatching {
                shedRepository.setStockStatus(item.id, item.stockStatus.next())
            }.onFailure { error ->
                errorMessage.value = error.message ?: "Could not update stock status."
            }
        }
    }

    fun openAddDialog() {
        scanJob?.cancel()
        val initialCategory = selectedCategory.value ?: ShedCategory.FERTILIZER
        editorState.value = ShedItemEditorState(category = initialCategory)
    }

    fun openEditDialog(item: ShedItemEntity) {
        scanJob?.cancel()
        editorState.value = ShedItemEditorState.fromEntity(item)
    }

    fun dismissEditor() {
        scanJob?.cancel()
        scanJob = null
        val current = editorState.value
        editorState.value = null
        if (current != null && current.photoPath != null && current.photoPath != current.originalPhotoPath) {
            imageStore.deleteFile(current.photoPath)
        }
    }

    fun updateName(value: String) {
        editorState.update { it?.copy(name = value, nameError = null) }
    }

    fun updateBrand(value: String) {
        editorState.update { it?.copy(brand = value) }
    }

    fun updateCategory(category: ShedCategory) {
        editorState.update { it?.copy(category = category) }
    }

    fun updateActiveIngredients(value: String) {
        editorState.update { it?.copy(activeIngredientsOrNpk = value) }
    }

    fun updateUsageNotes(value: String) {
        editorState.update { it?.copy(usageNotes = value) }
    }

    fun updateStockStatus(status: StockStatus) {
        editorState.update { it?.copy(stockStatus = status) }
    }

    fun dismissScanError() {
        editorState.update { it?.copy(scanError = null) }
    }

    fun dismissError() {
        errorMessage.value = null
    }

    fun scanLabelFromUri(uri: Uri, tempCacheFilePath: String? = null) {
        scanJob?.cancel()
        val previous = editorState.value
        val baseEditor = previous ?: ShedItemEditorState(
            category = selectedCategory.value ?: ShedCategory.FERTILIZER,
        )
        editorState.value = baseEditor.copy(
            isScanning = true,
            scanError = null,
            nameError = null,
        )

        scanJob = viewModelScope.launch {
            var newPhotoPath: String? = null
            try {
                val saved = try {
                    imageStore.saveFromUri(uri, ImageBucket.SHED, prefix = "shed_label")
                } finally {
                    imageStore.deleteTempCameraFile(tempCacheFilePath)
                }
                newPhotoPath = saved.absolutePath

                val replacedUnsaved = baseEditor.photoPath
                    ?.takeIf { it != baseEditor.originalPhotoPath && it != newPhotoPath }
                if (replacedUnsaved != null) {
                    imageStore.deleteFile(replacedUnsaved)
                }

                editorState.update { current ->
                    current?.copy(photoPath = newPhotoPath, isScanning = true, scanError = null)
                }

                runLabelScan(newPhotoPath)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (newPhotoPath == null) {
                    editorState.update { current ->
                        current?.copy(
                            isScanning = false,
                            scanError = e.message ?: "Unable to read the selected image.",
                        )
                    }
                } else {
                    editorState.update { current ->
                        current?.copy(
                            photoPath = newPhotoPath,
                            isScanning = false,
                            scanError = e.message ?: "Label scan failed. You can fill in the details manually.",
                        )
                    }
                }
            }
        }
    }

    fun retryScan() {
        val photoPath = editorState.value?.photoPath ?: return
        scanJob?.cancel()
        editorState.update { it?.copy(isScanning = true, scanError = null) }
        scanJob = viewModelScope.launch {
            runLabelScan(photoPath)
        }
    }

    private suspend fun runLabelScan(photoPath: String) {
        val bitmap = imageStore.loadBitmap(photoPath)
        if (bitmap == null) {
            editorState.update { current ->
                current?.copy(
                    isScanning = false,
                    scanError = "Could not load saved photo for scanning.",
                )
            }
            return
        }

        val scanResult = try {
            shedAiService.scanLabel(bitmap)
        } finally {
            bitmap.recycle()
        }

        scanResult
            .onSuccess { parsed ->
                editorState.update { current ->
                    current?.copy(
                        name = parsed.name,
                        brand = parsed.brand.orEmpty(),
                        category = parsed.category,
                        activeIngredientsOrNpk = parsed.activeIngredientsOrNpk.orEmpty(),
                        usageNotes = parsed.usageNotes,
                        nameError = null,
                        isScanning = false,
                        scanError = null,
                    )
                }
            }
            .onFailure { error ->
                editorState.update { current ->
                    current?.copy(
                        isScanning = false,
                        scanError = error.message
                            ?: "Couldn't read that label. You can retry or enter details manually.",
                    )
                }
            }
    }

    fun saveEditorItem() {
        val current = editorState.value ?: return
        if (current.isSaving || current.isScanning) return

        val validationError = current.validateName()
        if (validationError != null) {
            editorState.value = current.copy(nameError = validationError)
            return
        }

        editorState.value = current.copy(isSaving = true)
        viewModelScope.launch {
            runCatching {
                shedRepository.saveItem(current.toEntity())
            }.onSuccess {
                editorState.value = null
            }.onFailure { error ->
                editorState.update { it?.copy(isSaving = false) }
                errorMessage.value = error.message ?: "Failed to save shed item."
            }
        }
    }

    fun requestDelete(item: ShedItemEntity) {
        itemPendingDelete.value = item
    }

    fun cancelDelete() {
        itemPendingDelete.value = null
    }

    fun confirmDelete() {
        val target = itemPendingDelete.value ?: return
        itemPendingDelete.value = null
        viewModelScope.launch {
            runCatching {
                shedRepository.deleteItem(target.id)
            }.onFailure { error ->
                errorMessage.value = error.message ?: "Could not delete shed item."
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(ShedViewModel::class.java)) {
                        "Unknown ViewModel class: ${modelClass.name}"
                    }
                    return ShedViewModel(
                        shedRepository = container.shedRepository,
                        imageStore = container.imageStore,
                        shedAiService = container.shedAiService,
                    ) as T
                }
            }
    }
}
