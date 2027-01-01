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

internal data class AddPlantReviewCallbacks(
    val onCommonNameChange: (String) -> Unit = {},
    val onScientificNameChange: (String) -> Unit = {},
    val onNicknameChange: (String) -> Unit = {},
    val onSelectArchetype: (PlantArchetype) -> Unit = {},
    val onSelectCanopySize: (CanopySize) -> Unit = {},
    val onSelectPrimaryColor: (String) -> Unit = {},
    val onSelectAccentColor: (String) -> Unit = {},
    val onHealthStatusChange: (String) -> Unit = {},
    val onAiSummaryChange: (String) -> Unit = {},
    val onSunNeedsChange: (String) -> Unit = {},
    val onWaterNeedsChange: (String) -> Unit = {},
    val onSoilNeedsChange: (String) -> Unit = {},
    val onPruningGuideChange: (String) -> Unit = {},
    val onFeedingGuideChange: (String) -> Unit = {},
    val onToggleTaskSelected: (String) -> Unit = {},
    val onTaskTitleChange: (String, String) -> Unit = { _, _ -> },
    val onTaskInstructionsChange: (String, String) -> Unit = { _, _ -> },
    val onToggleTaskHandledBy: (String) -> Unit = {},
    val onAssignTaskShedItem: (String, ShedItemEntity?) -> Unit = { _, _ -> },
    val onRemoveTask: (String) -> Unit = {},
    val onAddCustomTask: () -> Unit = {},
    val onSavePlant: () -> Unit = {},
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
    val photoLaunchers = rememberPhotoCaptureLaunchers(filePrefix = "plant_capture") { uri, tempPath ->
        viewModel.onPhotoSelected(uri, tempCacheFilePath = tempPath)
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
        onTakePhotoClick = photoLaunchers::launchCamera,
        onPickPhotoClick = photoLaunchers::launchGallery,
        onProceedToPin = viewModel::proceedToPinOnMap,
        onPlacePin = viewModel::placePin,
        onTogglePeekSatellite = viewModel::togglePeekSatellite,
        onProceedFromPin = viewModel::proceedFromPinStep,
        onRetryAnalysis = viewModel::runPlantAnalysis,
        onContinueManually = viewModel::continueManuallyFromAnalysis,
        reviewCallbacks = AddPlantReviewCallbacks(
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
        ),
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
    reviewCallbacks: AddPlantReviewCallbacks,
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
                                text = "Add Plant Â· ${uiState.step.label}",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append("Step ${uiState.step.stepNumber} of ${AddPlantStep.entries.size}")
                                    uiState.property?.name?.let { append(" Â· $it") }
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
                        callbacks = reviewCallbacks,
                    )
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
    scientificName = "Citrus Ã— meyeri",
    archetype = PlantArchetype.FRUIT_TREE,
    primaryColorHex = "#388E3C",
    accentColorHex = "#FDD835",
    canopySize = CanopySize.LARGE,
    sunNeeds = "Full sun (6+ hrs), sheltered from frost",
    waterNeeds = "Deep water twice weekly in summer",
    soilNeeds = "Free-draining slightly acidic loam",
    pruningGuide = "Lightly shape after harvest in late spring (Octâ€“Nov).",
    feedingGuide = "Feed with your in-stock Nitrophoska Extra in spring and late summer.",
    healthStatus = "Healthy Â· Slight yellowing on lower leaves",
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
            reviewCallbacks = AddPlantReviewCallbacks(),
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
            reviewCallbacks = AddPlantReviewCallbacks(),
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
            reviewCallbacks = AddPlantReviewCallbacks(),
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
            reviewCallbacks = AddPlantReviewCallbacks(),
            onDismissError = {},
        )
    }
}
