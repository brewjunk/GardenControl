package nz.brewjunk.gardencontrol.ui.plant

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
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
import nz.brewjunk.gardencontrol.ui.components.BotanicalEmptyState
import nz.brewjunk.gardencontrol.ui.components.BotanicalIllustration
import nz.brewjunk.gardencontrol.ui.components.JournalCard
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
import java.util.UUID
import kotlin.math.roundToInt

private val CuratedPrimarySwatches = listOf(
    "#2C4A34", "#388E3C", "#558B2F", "#689F38",
    "#26A69A", "#D81B60", "#B85D3B", "#7B1FA2",
)

private val CuratedAccentSwatches = listOf(
    "#FDD835", "#FFB300", "#EF5350", "#F48FB1",
    "#81C784", "#D84315", "#FFCA28", "#EDE6D6",
)

private val ShortMonthNames = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)

@Composable
fun AddPlantFlowScreen(
    propertyId: Long,
    appContainer: AppContainer,
    onClose: () -> Unit,
    onPlantSaved: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: AddPlantViewModel = viewModel(
        key = "add_plant_$propertyId",
        factory = AddPlantViewModel.factory(appContainer, propertyId),
    )
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.onPhotoSelected(uri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { captured ->
        val uri = pendingCameraUriString?.toUri()
        val tempPath = pendingCameraFilePath
        pendingCameraUriString = null
        pendingCameraFilePath = null
        if (captured && uri != null) {
            viewModel.onPhotoSelected(uri, tempCacheFilePath = tempPath)
        } else if (tempPath != null) {
            File(tempPath).delete()
        }
    }

    LaunchedEffect(uiState.savedPlantId) {
        val savedId = uiState.savedPlantId ?: return@LaunchedEffect
        onPlantSaved(savedId)
    }

    BackHandler {
        if (!viewModel.navigateBack()) {
            onClose()
        }
    }

    AddPlantFlowContent(
        uiState = uiState,
        onBackClick = {
            if (!viewModel.navigateBack()) {
                onClose()
            }
        },
        onCloseClick = onClose,
        onTakePhotoClick = {
            val (uri, file) = createTempPlantCameraUri(context)
            pendingCameraUriString = uri.toString()
            pendingCameraFilePath = file.absolutePath
            cameraLauncher.launch(uri)
        },
        onPickPhotoClick = {
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onProceedToPin = viewModel::proceedToPinOnMap,
        onPlacePin = viewModel::placePin,
        onTogglePeekSatellite = viewModel::togglePeekSatellite,
        onProceedFromPin = viewModel::proceedFromPinStep,
        onRetryAnalysis = viewModel::runPlantAnalysis,
        onContinueManually = viewModel::continueManuallyFromAnalysis,
        onCommonNameChange = viewModel::updateCommonName,
        onScientificNameChange = viewModel::updateScientificName,
        onNicknameChange = viewModel::updateNickname,
        onSelectArchetype = viewModel::selectArchetype,
        onSelectCanopySize = viewModel::selectCanopySize,
        onSelectPrimaryColor = viewModel::selectPrimaryColor,
        onSelectAccentColor = viewModel::selectAccentColor,
        onHealthStatusChange = viewModel::updateHealthStatus,
        onAiSummaryChange = viewModel::updateAiSummary,
        onSunNeedsChange = viewModel::updateSunNeeds,
        onWaterNeedsChange = viewModel::updateWaterNeeds,
        onSoilNeedsChange = viewModel::updateSoilNeeds,
        onPruningGuideChange = viewModel::updatePruningGuide,
        onFeedingGuideChange = viewModel::updateFeedingGuide,
        onToggleTaskSelected = viewModel::toggleTaskSelected,
        onTaskTitleChange = viewModel::updateTaskTitle,
        onTaskInstructionsChange = viewModel::updateTaskInstructions,
        onToggleTaskHandledBy = viewModel::toggleTaskHandledBy,
        onAssignTaskShedItem = viewModel::assignTaskShedItem,
        onRemoveTask = viewModel::removeTask,
        onAddCustomTask = viewModel::addCustomTask,
        onSavePlant = viewModel::savePlant,
        onDismissError = viewModel::dismissError,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddPlantFlowContent(
    uiState: AddPlantUiState,
    onBackClick: () -> Unit,
    onCloseClick: () -> Unit,
    onTakePhotoClick: () -> Unit,
    onPickPhotoClick: () -> Unit,
    onProceedToPin: () -> Unit,
    onPlacePin: (NormalizedMapPoint) -> Unit,
    onTogglePeekSatellite: () -> Unit,
    onProceedFromPin: () -> Unit,
    onRetryAnalysis: () -> Unit,
    onContinueManually: () -> Unit,
    onCommonNameChange: (String) -> Unit,
    onScientificNameChange: (String) -> Unit,
    onNicknameChange: (String) -> Unit,
    onSelectArchetype: (PlantArchetype) -> Unit,
    onSelectCanopySize: (CanopySize) -> Unit,
    onSelectPrimaryColor: (String) -> Unit,
    onSelectAccentColor: (String) -> Unit,
    onHealthStatusChange: (String) -> Unit,
    onAiSummaryChange: (String) -> Unit,
    onSunNeedsChange: (String) -> Unit,
    onWaterNeedsChange: (String) -> Unit,
    onSoilNeedsChange: (String) -> Unit,
    onPruningGuideChange: (String) -> Unit,
    onFeedingGuideChange: (String) -> Unit,
    onToggleTaskSelected: (String) -> Unit,
    onTaskTitleChange: (String, String) -> Unit,
    onTaskInstructionsChange: (String, String) -> Unit,
    onToggleTaskHandledBy: (String) -> Unit,
    onAssignTaskShedItem: (String, ShedItemEntity?) -> Unit,
    onRemoveTask: (String) -> Unit,
    onAddCustomTask: () -> Unit,
    onSavePlant: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    previewMapBackground: (@Composable () -> Unit)? = null,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val botanical = LocalBotanicalColors.current

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onDismissError()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Add Plant · ${uiState.step.label}",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append("Step ${uiState.step.stepNumber} of ${AddPlantStep.entries.size}")
                                    uiState.property?.name?.let { append(" · $it") }
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = if (uiState.step == AddPlantStep.PHOTO) {
                                    Icons.Rounded.Close
                                } else {
                                    Icons.AutoMirrored.Rounded.ArrowBack
                                },
                                contentDescription = if (uiState.step == AddPlantStep.PHOTO) "Close" else "Back",
                            )
                        }
                    },
                    actions = {
                        if (uiState.step != AddPlantStep.PHOTO) {
                            IconButton(onClick = onCloseClick) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel adding plant",
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
                LinearProgressIndicator(
                    progress = { uiState.step.stepNumber / AddPlantStep.entries.size.toFloat() },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = botanical.inkBorder.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                )
            }
        },
    ) { innerPadding ->
        if (uiState.isLoadingContext) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            AnimatedContent(
                targetState = uiState.step,
                label = "addPlantStep",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) { step ->
                when (step) {
                    AddPlantStep.PHOTO -> PhotoCaptureStep(
                        photoPath = uiState.photoPath,
                        isSavingPhoto = uiState.isSavingPhoto,
                        availableShedCount = uiState.availableShedItems.size,
                        onTakePhotoClick = onTakePhotoClick,
                        onPickPhotoClick = onPickPhotoClick,
                        onContinueClick = onProceedToPin,
                        onSkipPhotoClick = onProceedToPin,
                    )

                    AddPlantStep.PIN_ON_MAP -> PinOnMapStep(
                        property = uiState.property,
                        existingPlants = uiState.existingPlants,
                        draftPin = uiState.draftPin,
                        peekSatellite = uiState.peekSatellite,
                        hasPhoto = !uiState.photoPath.isNullOrBlank(),
                        onPlacePin = onPlacePin,
                        onTogglePeekSatellite = onTogglePeekSatellite,
                        onContinueClick = onProceedFromPin,
                        previewMapBackground = previewMapBackground,
                    )

                    AddPlantStep.ANALYZING -> AnalyzingStep(
                        photoPath = uiState.photoPath,
                        property = uiState.property,
                        availableShedCount = uiState.availableShedItems.size,
                        isAnalyzing = uiState.isAnalyzing,
                        errorMessage = uiState.analysisError,
                        onRetryClick = onRetryAnalysis,
                        onContinueManuallyClick = onContinueManually,
                    )

                    AddPlantStep.REVIEW -> ReviewAndSaveStep(
                        photoPath = uiState.photoPath,
                        property = uiState.property,
                        form = uiState.reviewForm,
                        availableShedItems = uiState.availableShedItems,
                        isSaving = uiState.isSavingPlant,
                        onCommonNameChange = onCommonNameChange,
                        onScientificNameChange = onScientificNameChange,
                        onNicknameChange = onNicknameChange,
                        onSelectArchetype = onSelectArchetype,
                        onSelectCanopySize = onSelectCanopySize,
                        onSelectPrimaryColor = onSelectPrimaryColor,
                        onSelectAccentColor = onSelectAccentColor,
                        onHealthStatusChange = onHealthStatusChange,
                        onAiSummaryChange = onAiSummaryChange,
                        onSunNeedsChange = onSunNeedsChange,
                        onWaterNeedsChange = onWaterNeedsChange,
                        onSoilNeedsChange = onSoilNeedsChange,
                        onPruningGuideChange = onPruningGuideChange,
                        onFeedingGuideChange = onFeedingGuideChange,
                        onToggleTaskSelected = onToggleTaskSelected,
                        onTaskTitleChange = onTaskTitleChange,
                        onTaskInstructionsChange = onTaskInstructionsChange,
                        onToggleTaskHandledBy = onToggleTaskHandledBy,
                        onAssignTaskShedItem = onAssignTaskShedItem,
                        onRemoveTask = onRemoveTask,
                        onAddCustomTask = onAddCustomTask,
                        onSavePlant = onSavePlant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoCaptureStep(
    photoPath: String?,
    isSavingPhoto: Boolean,
    availableShedCount: Int,
    onTakePhotoClick: () -> Unit,
    onPickPhotoClick: () -> Unit,
    onContinueClick: () -> Unit,
    onSkipPhotoClick: () -> Unit,
) {
    val botanical = LocalBotanicalColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            JournalCard(
                accentColor = MaterialTheme.colorScheme.primary,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Snap or pick a plant photo",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (availableShedCount > 0) {
                            "Gemini 4 Neon will identify the plant, check visible health, and build a budget-first care plan prioritizing your $availableShedCount available shed supplies."
                        } else {
                            "Gemini 4 Neon will identify the plant, check visible health, and build a seasonal care plan tailored to your property."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            JournalCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        isSavingPhoto -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Preparing plant photo...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        !photoPath.isNullOrBlank() -> {
                            AsyncImage(
                                model = File(photoPath),
                                contentDescription = "Selected plant photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = botanical.floatingPillSurface,
                                border = BorderStroke(1.dp, botanical.inkBorder),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Photo ready",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        else -> {
                            BotanicalEmptyState(
                                illustration = BotanicalIllustration.BOTANICAL_SPRIG,
                                title = "No photo yet",
                                subtitle = "Capture leaves, blooms, or fruit in natural light for the most accurate identification.",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalButton(
                    onClick = onTakePhotoClick,
                    enabled = !isSavingPhoto,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (photoPath == null) "Take Photo" else "Retake")
                }

                OutlinedButton(
                    onClick = onPickPhotoClick,
                    enabled = !isSavingPhoto,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (photoPath == null) "Photo Picker" else "Choose Other")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onContinueClick,
                enabled = !photoPath.isNullOrBlank() && !isSavingPhoto,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Next: Pin on Map")
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (photoPath.isNullOrBlank()) {
                TextButton(
                    onClick = onSkipPhotoClick,
                    enabled = !isSavingPhoto,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text("Skip photo & enter manually")
                }
            }
        }
    }
}

@Composable
private fun PinOnMapStep(
    property: PropertyEntity?,
    existingPlants: List<nz.brewjunk.gardencontrol.data.local.PlantWithDueCount>,
    draftPin: NormalizedMapPoint?,
    peekSatellite: Boolean,
    hasPhoto: Boolean,
    onPlacePin: (NormalizedMapPoint) -> Unit,
    onTogglePeekSatellite: () -> Unit,
    onContinueClick: () -> Unit,
    previewMapBackground: (@Composable () -> Unit)? = null,
) {
    val botanical = LocalBotanicalColors.current
    val existingMarkers = remember(existingPlants) {
        existingPlants.map { item ->
            MapPlantMarker(
                id = item.plant.id,
                label = item.plant.nickname?.takeIf { it.isNotBlank() } ?: item.plant.commonName,
                archetype = item.plant.archetype,
                primaryColorHex = item.plant.primaryColorHex,
                accentColorHex = item.plant.accentColorHex,
                canopySize = item.plant.canopySize,
                mapX = item.plant.mapX,
                mapY = item.plant.mapY,
                dueTaskCount = item.ownerDueTaskCount,
            )
        }
    }

    val mapProperty = property?.takeIf {
        !it.cartoonMapImagePath.isNullOrBlank() ||
            !it.satelliteImagePath.isNullOrBlank() ||
            previewMapBackground != null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (mapProperty != null) {
            // PropertyMapCanvas preserves its zoom/pan transform across draftPin taps & peekSatellite toggles
            PropertyMapCanvas(
                cartoonMapImagePath = mapProperty.cartoonMapImagePath,
                satelliteImagePath = mapProperty.satelliteImagePath,
                mapAspectRatio = mapProperty.mapAspectRatio,
                markers = existingMarkers,
                peekSatellite = peekSatellite,
                draftPin = draftPin,
                fullBleed = true,
                overlayTopPadding = 84.dp,
                overlayBottomPadding = 136.dp,
                onTogglePeekSatellite = onTogglePeekSatellite,
                onMapTap = onPlacePin,
                previewBackground = previewMapBackground,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            BotanicalEmptyState(
                illustration = BotanicalIllustration.TERRACOTTA_POT,
                title = "No map image yet",
                subtitle = "You can still place this plant at the center of your garden and generate a map later.",
                primaryAction = {
                    FilledTonalButton(onClick = { onPlacePin(NormalizedMapPoint(0.5f, 0.5f)) }) {
                        Text("Use Center Spot")
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 120.dp),
            )
        }

        // Top floating instruction pill
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = botanical.floatingPillSurface,
            border = BorderStroke(1.dp, botanical.inkBorder),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (draftPin == null) {
                        "Pinch to zoom or peek satellite, then tap to drop a pin"
                    } else {
                        "Spot pinned (${(draftPin.mapX * 100).roundToInt()}%, ${(draftPin.mapY * 100).roundToInt()}%) · Tap again to adjust"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // Bottom floating confirmation bar
        JournalCard(
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (draftPin != null) "Location pinned" else "Tap anywhere on map",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (hasPhoto) {
                            "Next: Gemini 4 Neon plant & shed analysis"
                        } else {
                            "Next: Enter plant care details"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Button(
                    onClick = onContinueClick,
                    enabled = draftPin != null,
                ) {
                    Icon(
                        imageVector = if (hasPhoto) Icons.Rounded.AutoAwesome else Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (hasPhoto) "Analyze" else "Continue")
                }
            }
        }
    }
}

@Composable
private fun AnalyzingStep(
    photoPath: String?,
    property: PropertyEntity?,
    availableShedCount: Int,
    isAnalyzing: Boolean,
    errorMessage: String?,
    onRetryClick: () -> Unit,
    onContinueManuallyClick: () -> Unit,
) {
    val botanical = LocalBotanicalColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        JournalCard(
            accentColor = if (errorMessage != null) {
                MaterialTheme.colorScheme.error
            } else {
                botanical.marigoldAccent
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (!photoPath.isNullOrBlank()) {
                    AsyncImage(
                        model = File(photoPath),
                        contentDescription = "Plant being analyzed",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(132.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, botanical.inkBorder, RoundedCornerShape(18.dp)),
                    )
                }

                if (isAnalyzing) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp,
                    )
                    Text(
                        text = "Studying your plant...",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = buildString {
                            append("Consulting Gemini 4 Neon with ")
                            append(property?.hemisphere ?: "Southern Hemisphere")
                            append(" seasonal timing")
                            if (availableShedCount > 0) {
                                append(" and checking $availableShedCount shed ")
                                append(if (availableShedCount == 1) "supply" else "supplies")
                                append(" first.")
                            } else {
                                append(".")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = "Analysis unavailable",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = errorMessage ?: "Unable to complete AI plant analysis right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onContinueManuallyClick,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Fill Manually")
                        }
                        Button(
                            onClick = onRetryClick,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry AI")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewAndSaveStep(
    photoPath: String?,
    property: PropertyEntity?,
    form: AddPlantReviewForm,
    availableShedItems: List<ShedItemEntity>,
    isSaving: Boolean,
    onCommonNameChange: (String) -> Unit,
    onScientificNameChange: (String) -> Unit,
    onNicknameChange: (String) -> Unit,
    onSelectArchetype: (PlantArchetype) -> Unit,
    onSelectCanopySize: (CanopySize) -> Unit,
    onSelectPrimaryColor: (String) -> Unit,
    onSelectAccentColor: (String) -> Unit,
    onHealthStatusChange: (String) -> Unit,
    onAiSummaryChange: (String) -> Unit,
    onSunNeedsChange: (String) -> Unit,
    onWaterNeedsChange: (String) -> Unit,
    onSoilNeedsChange: (String) -> Unit,
    onPruningGuideChange: (String) -> Unit,
    onFeedingGuideChange: (String) -> Unit,
    onToggleTaskSelected: (String) -> Unit,
    onTaskTitleChange: (String, String) -> Unit,
    onTaskInstructionsChange: (String, String) -> Unit,
    onToggleTaskHandledBy: (String) -> Unit,
    onAssignTaskShedItem: (String, ShedItemEntity?) -> Unit,
    onRemoveTask: (String) -> Unit,
    onAddCustomTask: () -> Unit,
    onSavePlant: () -> Unit,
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
                            onValueChange = onCommonNameChange,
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
                            onValueChange = onScientificNameChange,
                            label = { Text("Scientific Name") },
                            placeholder = { Text("e.g., Citrus × meyeri") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = form.nickname,
                            onValueChange = onNicknameChange,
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
                                        .clickable { onSelectArchetype(archetype) },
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
                                    onClick = { onSelectCanopySize(size) },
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
                            onSelectHex = onSelectPrimaryColor,
                        )
                        ColorSwatchRow(
                            title = "Fruit / Bloom Accent",
                            swatches = accentSwatches,
                            selectedHex = form.accentColorHex,
                            onSelectHex = onSelectAccentColor,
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
                            onValueChange = onHealthStatusChange,
                            label = { Text("Visible Health") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = form.aiSummary,
                            onValueChange = onAiSummaryChange,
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
                                onValueChange = onSunNeedsChange,
                                label = { Text("Sun") },
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = form.waterNeeds,
                                onValueChange = onWaterNeedsChange,
                                label = { Text("Water") },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = form.soilNeeds,
                            onValueChange = onSoilNeedsChange,
                            label = { Text("Soil") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = form.pruningGuide,
                            onValueChange = onPruningGuideChange,
                            label = { Text("Pruning Routine") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = form.feedingGuide,
                            onValueChange = onFeedingGuideChange,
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
                        onClick = onAddCustomTask,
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
                    onToggleSelected = { onToggleTaskSelected(task.localId) },
                    onTitleChange = { onTaskTitleChange(task.localId, it) },
                    onInstructionsChange = { onTaskInstructionsChange(task.localId, it) },
                    onToggleHandledBy = { onToggleTaskHandledBy(task.localId) },
                    onAssignShedItem = { onAssignTaskShedItem(task.localId, it) },
                    onRemove = { onRemoveTask(task.localId) },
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
                    onClick = onSavePlant,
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
                            text = formatRecurrenceSummary(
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
                                        ).joinToString(" · ")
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

internal fun formatRecurrenceSummary(
    recurrenceType: RecurrenceType,
    intervalDays: Int?,
    activeMonths: List<Int>,
): String = when (recurrenceType) {
    RecurrenceType.INTERVAL_DAYS -> "Every ${intervalDays ?: 14} days"
    RecurrenceType.SEASONAL_MONTHS -> {
        val monthLabels = activeMonths
            .filter { it in 1..12 }
            .distinct()
            .sorted()
            .map { ShortMonthNames[it - 1] }
        if (monthLabels.isEmpty()) "Seasonal" else "Months: ${monthLabels.joinToString(", ")}"
    }
    RecurrenceType.ONE_OFF -> "One-off"
}

private fun createTempPlantCameraUri(context: Context): Pair<Uri, File> {
    val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
    val photoFile = File(cameraDir, "plant_capture_${UUID.randomUUID()}.jpg")
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        photoFile,
    )
    return uri to photoFile
}

private val PreviewProperty = PropertyEntity(
    id = 1L,
    name = "Cashmere Rental",
    propertyType = PropertyType.RENTAL,
    tenantHandledTasksJson = "[\"MOW\",\"WATER\"]",
    mapAspectRatio = 4f / 3f,
)

private val PreviewShedItems = listOf(
    ShedItemEntity(
        id = 10L,
        name = "Nitrophoska Extra",
        brand = "Yates",
        category = ShedCategory.FERTILIZER,
        activeIngredientsOrNpk = "NPK 12-5-14 + Trace",
        stockStatus = StockStatus.IN_STOCK,
    ),
    ShedItemEntity(
        id = 11L,
        name = "Copper Oxychloride",
        brand = "Kiwicare",
        category = ShedCategory.SPRAY_PEST,
        activeIngredientsOrNpk = "500g/kg copper oxychloride",
        stockStatus = StockStatus.LOW,
    ),
)

private val PreviewReviewForm = AddPlantReviewForm(
    commonName = "Meyer Lemon",
    scientificName = "Citrus × meyeri",
    archetype = PlantArchetype.FRUIT_TREE,
    primaryColorHex = "#388E3C",
    accentColorHex = "#FDD835",
    canopySize = CanopySize.LARGE,
    sunNeeds = "Full sun (6+ hrs), sheltered from frost",
    waterNeeds = "Deep water twice weekly in summer",
    soilNeeds = "Free-draining slightly acidic loam",
    pruningGuide = "Lightly shape after harvest in late spring (Oct–Nov).",
    feedingGuide = "Feed with your in-stock Nitrophoska Extra in spring and late summer.",
    healthStatus = "Healthy · Slight yellowing on lower leaves",
    aiSummary = "Established Meyer lemon tree showing good canopy vigor for a Christchurch garden.",
    confidence = 0.94f,
    tasks = listOf(
        EditableCareTask(
            localId = "t1",
            title = "Spring Citrus Feed",
            taskType = TaskType.FEED,
            instructions = "Scatter 35g of Nitrophoska Extra around the dripline and water in well.",
            matchedShedItemId = 10L,
            matchedShedItemName = "Nitrophoska Extra",
            requiresPurchase = false,
            handledBy = HandledBy.OWNER,
            recurrenceType = RecurrenceType.SEASONAL_MONTHS,
            activeMonths = listOf(9, 11, 2),
        ),
        EditableCareTask(
            localId = "t2",
            title = "Summer Deep Watering",
            taskType = TaskType.WATER,
            instructions = "Soak the root zone deeply twice a week during dry Canterbury winds.",
            requiresPurchase = false,
            handledBy = HandledBy.TENANT,
            recurrenceType = RecurrenceType.INTERVAL_DAYS,
            intervalDays = 4,
        ),
        EditableCareTask(
            localId = "t3",
            title = "Winter Frost Cloth Wrap",
            taskType = TaskType.OTHER,
            instructions = "Drape breathable frost cloth over canopy before hard frosts.",
            requiresPurchase = true,
            suggestedProductNote = "No frost cloth currently in your shed inventory.",
            handledBy = HandledBy.OWNER,
            recurrenceType = RecurrenceType.SEASONAL_MONTHS,
            activeMonths = listOf(6, 7),
        ),
    ),
)

@Preview(showBackground = true, name = "AddPlant Step 1 Photo Light")
@Composable
private fun AddPlantPhotoStepLightPreview() {
    GardenControlTheme(darkTheme = false) {
        AddPlantFlowContent(
            uiState = AddPlantUiState(
                step = AddPlantStep.PHOTO,
                isLoadingContext = false,
                property = PreviewProperty,
                availableShedItems = PreviewShedItems,
            ),
            onBackClick = {},
            onCloseClick = {},
            onTakePhotoClick = {},
            onPickPhotoClick = {},
            onProceedToPin = {},
            onPlacePin = {},
            onTogglePeekSatellite = {},
            onProceedFromPin = {},
            onRetryAnalysis = {},
            onContinueManually = {},
            onCommonNameChange = {},
            onScientificNameChange = {},
            onNicknameChange = {},
            onSelectArchetype = {},
            onSelectCanopySize = {},
            onSelectPrimaryColor = {},
            onSelectAccentColor = {},
            onHealthStatusChange = {},
            onAiSummaryChange = {},
            onSunNeedsChange = {},
            onWaterNeedsChange = {},
            onSoilNeedsChange = {},
            onPruningGuideChange = {},
            onFeedingGuideChange = {},
            onToggleTaskSelected = {},
            onTaskTitleChange = { _, _ -> },
            onTaskInstructionsChange = { _, _ -> },
            onToggleTaskHandledBy = {},
            onAssignTaskShedItem = { _, _ -> },
            onRemoveTask = {},
            onAddCustomTask = {},
            onSavePlant = {},
            onDismissError = {},
        )
    }
}

@Preview(showBackground = true, name = "AddPlant Step 2 Pin on Map Light")
@Composable
private fun AddPlantPinStepLightPreview() {
    GardenControlTheme(darkTheme = false) {
        AddPlantFlowContent(
            uiState = AddPlantUiState(
                step = AddPlantStep.PIN_ON_MAP,
                isLoadingContext = false,
                property = PreviewProperty,
                draftPin = NormalizedMapPoint(0.28f, 0.22f),
                photoPath = "/mock/plant.jpg",
            ),
            onBackClick = {},
            onCloseClick = {},
            onTakePhotoClick = {},
            onPickPhotoClick = {},
            onProceedToPin = {},
            onPlacePin = {},
            onTogglePeekSatellite = {},
            onProceedFromPin = {},
            onRetryAnalysis = {},
            onContinueManually = {},
            onCommonNameChange = {},
            onScientificNameChange = {},
            onNicknameChange = {},
            onSelectArchetype = {},
            onSelectCanopySize = {},
            onSelectPrimaryColor = {},
            onSelectAccentColor = {},
            onHealthStatusChange = {},
            onAiSummaryChange = {},
            onSunNeedsChange = {},
            onWaterNeedsChange = {},
            onSoilNeedsChange = {},
            onPruningGuideChange = {},
            onFeedingGuideChange = {},
            onToggleTaskSelected = {},
            onTaskTitleChange = { _, _ -> },
            onTaskInstructionsChange = { _, _ -> },
            onToggleTaskHandledBy = {},
            onAssignTaskShedItem = { _, _ -> },
            onRemoveTask = {},
            onAddCustomTask = {},
            onSavePlant = {},
            onDismissError = {},
            previewMapBackground = { MockCartoonGardenCanvas() },
        )
    }
}

@Preview(showBackground = true, name = "AddPlant Step 4 Review Light")
@Composable
private fun AddPlantReviewLightPreview() {
    GardenControlTheme(darkTheme = false) {
        AddPlantFlowContent(
            uiState = AddPlantUiState(
                step = AddPlantStep.REVIEW,
                isLoadingContext = false,
                property = PreviewProperty,
                availableShedItems = PreviewShedItems,
                draftPin = NormalizedMapPoint(0.28f, 0.22f),
                reviewForm = PreviewReviewForm,
            ),
            onBackClick = {},
            onCloseClick = {},
            onTakePhotoClick = {},
            onPickPhotoClick = {},
            onProceedToPin = {},
            onPlacePin = {},
            onTogglePeekSatellite = {},
            onProceedFromPin = {},
            onRetryAnalysis = {},
            onContinueManually = {},
            onCommonNameChange = {},
            onScientificNameChange = {},
            onNicknameChange = {},
            onSelectArchetype = {},
            onSelectCanopySize = {},
            onSelectPrimaryColor = {},
            onSelectAccentColor = {},
            onHealthStatusChange = {},
            onAiSummaryChange = {},
            onSunNeedsChange = {},
            onWaterNeedsChange = {},
            onSoilNeedsChange = {},
            onPruningGuideChange = {},
            onFeedingGuideChange = {},
            onToggleTaskSelected = {},
            onTaskTitleChange = { _, _ -> },
            onTaskInstructionsChange = { _, _ -> },
            onToggleTaskHandledBy = {},
            onAssignTaskShedItem = { _, _ -> },
            onRemoveTask = {},
            onAddCustomTask = {},
            onSavePlant = {},
            onDismissError = {},
        )
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "AddPlant Step 4 Review Dark",
)
@Composable
private fun AddPlantReviewDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        AddPlantFlowContent(
            uiState = AddPlantUiState(
                step = AddPlantStep.REVIEW,
                isLoadingContext = false,
                property = PreviewProperty,
                availableShedItems = PreviewShedItems,
                draftPin = NormalizedMapPoint(0.28f, 0.22f),
                reviewForm = PreviewReviewForm,
            ),
            onBackClick = {},
            onCloseClick = {},
            onTakePhotoClick = {},
            onPickPhotoClick = {},
            onProceedToPin = {},
            onPlacePin = {},
            onTogglePeekSatellite = {},
            onProceedFromPin = {},
            onRetryAnalysis = {},
            onContinueManually = {},
            onCommonNameChange = {},
            onScientificNameChange = {},
            onNicknameChange = {},
            onSelectArchetype = {},
            onSelectCanopySize = {},
            onSelectPrimaryColor = {},
            onSelectAccentColor = {},
            onHealthStatusChange = {},
            onAiSummaryChange = {},
            onSunNeedsChange = {},
            onWaterNeedsChange = {},
            onSoilNeedsChange = {},
            onPruningGuideChange = {},
            onFeedingGuideChange = {},
            onToggleTaskSelected = {},
            onTaskTitleChange = { _, _ -> },
            onTaskInstructionsChange = { _, _ -> },
            onToggleTaskHandledBy = {},
            onAssignTaskShedItem = { _, _ -> },
            onRemoveTask = {},
            onAddCustomTask = {},
            onSavePlant = {},
            onDismissError = {},
        )
    }
}
