package nz.brewjunk.gardencontrol.ui.map

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import nz.brewjunk.gardencontrol.data.local.PlantEntity
import nz.brewjunk.gardencontrol.data.local.PlantWithDueCount
import nz.brewjunk.gardencontrol.data.local.PropertyEntity
import nz.brewjunk.gardencontrol.data.map.GeoLocationResult
import nz.brewjunk.gardencontrol.data.model.CanopySize
import nz.brewjunk.gardencontrol.data.model.CareLogType
import nz.brewjunk.gardencontrol.data.model.PlantArchetype
import nz.brewjunk.gardencontrol.data.model.PropertyType
import nz.brewjunk.gardencontrol.data.model.TaskType
import nz.brewjunk.gardencontrol.di.AppContainer
import nz.brewjunk.gardencontrol.domain.AerialTileProvider
import nz.brewjunk.gardencontrol.domain.NormalizedMapPoint
import nz.brewjunk.gardencontrol.domain.PixelCropRect
import nz.brewjunk.gardencontrol.ui.components.BotanicalEmptyState
import nz.brewjunk.gardencontrol.ui.components.BotanicalIllustration
import nz.brewjunk.gardencontrol.ui.components.JournalCard
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors
import java.time.LocalDate
import java.util.UUID

private enum class PlantPhotoCaptureMode { PROGRESS_PHOTO, HEALTH_RECHECK }

private fun createPlantTempPhotoUri(context: Context): Pair<Uri, File> {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "plant_${UUID.randomUUID()}.jpg")
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    return uri to file
}

@Composable
fun MapScreen(
    appContainer: AppContainer,
    onAddPlantClick: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: MapViewModel = viewModel(factory = MapViewModel.factory(appContainer))
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var pendingPhotoChooserMode by remember { mutableStateOf<PlantPhotoCaptureMode?>(null) }
    var activePhotoCaptureMode by remember { mutableStateOf(PlantPhotoCaptureMode.PROGRESS_PHOTO) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    val plantGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            when (activePhotoCaptureMode) {
                PlantPhotoCaptureMode.PROGRESS_PHOTO -> viewModel.addProgressPhoto(uri)
                PlantPhotoCaptureMode.HEALTH_RECHECK -> viewModel.recheckPlantHealth(uri)
            }
        }
    }

    val plantCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val capturedUri = pendingCameraUriString?.toUri()
        val tempPath = pendingCameraFilePath
        pendingCameraUriString = null
        pendingCameraFilePath = null
        if (success && capturedUri != null) {
            when (activePhotoCaptureMode) {
                PlantPhotoCaptureMode.PROGRESS_PHOTO ->
                    viewModel.addProgressPhoto(capturedUri, tempCacheFilePath = tempPath)
                PlantPhotoCaptureMode.HEALTH_RECHECK ->
                    viewModel.recheckPlantHealth(capturedUri, tempCacheFilePath = tempPath)
            }
        } else if (tempPath != null) {
            File(tempPath).delete()
        }
    }

    val satellitePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.dismissAerialFinder()
            viewModel.importSatelliteMap(uri)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.useCurrentLocationForAerial()
        } else {
            viewModel.reportLocationPermissionDenied()
        }
    }

    MapScreenContent(
        uiState = uiState,
        onSelectProperty = viewModel::selectProperty,
        onAddPropertyClick = viewModel::openAddPropertySheet,
        onEditPropertyClick = viewModel::openEditPropertySheet,
        onOpenAerialFinderClick = viewModel::openAerialFinder,
        onDismissAerialFinder = viewModel::dismissAerialFinder,
        onAerialQueryChange = viewModel::updateAerialQuery,
        onSearchAerialAddress = viewModel::searchAerialAddress,
        onUseMyLocationClick = {
            val hasFine = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasFine || hasCoarse) {
                viewModel.useCurrentLocationForAerial()
            } else {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            }
        },
        onSelectAerialSearchResult = viewModel::selectAerialSearchResult,
        onSelectAerialProvider = viewModel::selectAerialProvider,
        onToggleLinzKeyEditor = viewModel::toggleLinzKeyEditor,
        onSaveLinzApiKey = viewModel::saveLinzApiKey,
        onConfirmFramedCrop = viewModel::confirmFramedAerialCrop,
        onImportSatelliteClick = {
            satellitePickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onGenerateCartoonMapClick = viewModel::generateCartoonMap,
        onTogglePeekSatellite = viewModel::togglePeekSatellite,
        onSelectPlant = viewModel::selectPlant,
        onAddPlantClick = {
            uiState.activeProperty?.id?.let(onAddPlantClick)
        },
        onAddProgressPhotoClick = { pendingPhotoChooserMode = PlantPhotoCaptureMode.PROGRESS_PHOTO },
        onRecheckHealthClick = { pendingPhotoChooserMode = PlantPhotoCaptureMode.HEALTH_RECHECK },
        onDismissHealthRecheckError = viewModel::dismissHealthRecheckError,
        onMarkTaskDone = viewModel::markTaskDone,
        onAddQuickCareLog = viewModel::addQuickCareLog,
        onStartMovingSelectedPlant = viewModel::startMovingSelectedPlant,
        onUpdateMoveDraftPin = viewModel::updateMoveDraftPin,
        onCancelMovingPlant = viewModel::cancelMovingPlant,
        onConfirmMovePlant = viewModel::confirmMovePlant,
        onRequestDeletePlant = viewModel::requestDeletePlant,
        onCancelDeletePlant = viewModel::cancelDeletePlant,
        onConfirmDeletePlant = viewModel::confirmDeletePlant,
        onDismissMapGenerationError = viewModel::dismissMapGenerationError,
        onDismissStatusMessage = viewModel::dismissStatusMessage,
        onDismissErrorMessage = viewModel::dismissErrorMessage,
        onUpdatePropertyName = viewModel::updatePropertyName,
        onUpdatePropertyType = viewModel::updatePropertyType,
        onUpdatePropertyHemisphere = viewModel::updatePropertyHemisphere,
        onUpdatePropertyClimateZone = viewModel::updatePropertyClimateZone,
        onUpdatePropertyNotes = viewModel::updatePropertyNotes,
        onToggleTenantTask = viewModel::toggleTenantTask,
        onSaveProperty = viewModel::saveProperty,
        onRequestDeleteProperty = viewModel::requestDeleteProperty,
        onDismissPropertyEditor = viewModel::dismissPropertyEditor,
        onCancelDeleteProperty = viewModel::cancelDeleteProperty,
        onConfirmDeleteProperty = viewModel::confirmDeleteProperty,
        modifier = modifier,
    )

    if (pendingPhotoChooserMode != null) {
        val mode = pendingPhotoChooserMode!!
        AlertDialog(
            onDismissRequest = { pendingPhotoChooserMode = null },
            title = {
                Text(
                    if (mode == PlantPhotoCaptureMode.HEALTH_RECHECK) {
                        "Re-check Health Photo"
                    } else {
                        "Add Progress Photo"
                    },
                )
            },
            text = {
                Text(
                    if (mode == PlantPhotoCaptureMode.HEALTH_RECHECK) {
                        "Take a fresh close-up or pick a photo so Gemini can assess current health using your shed supplies."
                    } else {
                        "Capture a new photo or choose one from your gallery to add to this plant's journal."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingPhotoChooserMode = null
                        activePhotoCaptureMode = mode
                        val (uri, file) = createPlantTempPhotoUri(context)
                        pendingCameraUriString = uri.toString()
                        pendingCameraFilePath = file.absolutePath
                        plantCameraLauncher.launch(uri)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Camera")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingPhotoChooserMode = null
                        activePhotoCaptureMode = mode
                        plantGalleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gallery")
                }
            },
        )
    }
}

@Composable
internal fun MapScreenContent(
    uiState: MapUiState,
    onSelectProperty: (Long) -> Unit,
    onAddPropertyClick: () -> Unit,
    onEditPropertyClick: (PropertyEntity) -> Unit,
    onOpenAerialFinderClick: () -> Unit,
    onDismissAerialFinder: () -> Unit,
    onAerialQueryChange: (String) -> Unit,
    onSearchAerialAddress: () -> Unit,
    onUseMyLocationClick: () -> Unit,
    onSelectAerialSearchResult: (GeoLocationResult) -> Unit,
    onSelectAerialProvider: (AerialTileProvider) -> Unit,
    onToggleLinzKeyEditor: () -> Unit,
    onSaveLinzApiKey: (String) -> Unit,
    onConfirmFramedCrop: (PixelCropRect) -> Unit,
    onImportSatelliteClick: () -> Unit,
    onGenerateCartoonMapClick: () -> Unit,
    onTogglePeekSatellite: () -> Unit,
    onSelectPlant: (Long?) -> Unit,
    onAddPlantClick: () -> Unit,
    onAddProgressPhotoClick: () -> Unit = {},
    onRecheckHealthClick: () -> Unit = {},
    onDismissHealthRecheckError: () -> Unit = {},
    onMarkTaskDone: (Long) -> Unit = {},
    onAddQuickCareLog: (CareLogType, String, String?, Long?) -> Unit = { _, _, _, _ -> },
    onStartMovingSelectedPlant: () -> Unit = {},
    onUpdateMoveDraftPin: (NormalizedMapPoint) -> Unit = {},
    onCancelMovingPlant: () -> Unit = {},
    onConfirmMovePlant: () -> Unit = {},
    onRequestDeletePlant: (PlantEntity) -> Unit = {},
    onCancelDeletePlant: () -> Unit = {},
    onConfirmDeletePlant: () -> Unit = {},
    onDismissMapGenerationError: () -> Unit,
    onDismissStatusMessage: () -> Unit,
    onDismissErrorMessage: () -> Unit,
    onUpdatePropertyName: (String) -> Unit,
    onUpdatePropertyType: (PropertyType) -> Unit,
    onUpdatePropertyHemisphere: (String) -> Unit,
    onUpdatePropertyClimateZone: (String) -> Unit,
    onUpdatePropertyNotes: (String) -> Unit,
    onToggleTenantTask: (TaskType) -> Unit,
    onSaveProperty: () -> Unit,
    onRequestDeleteProperty: (PropertyEntity) -> Unit,
    onDismissPropertyEditor: () -> Unit,
    onCancelDeleteProperty: () -> Unit,
    onConfirmDeleteProperty: () -> Unit,
    modifier: Modifier = Modifier,
    previewMapBackground: (@Composable () -> Unit)? = null,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val botanical = LocalBotanicalColors.current

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onDismissStatusMessage()
    }

    LaunchedEffect(uiState.errorMessage) {
        val error = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(error)
        onDismissErrorMessage()
    }

    val activeProperty = uiState.activeProperty
    val isMovingPlant = uiState.movingPlant != null
    val selectedPlant = remember(uiState.plants, uiState.selectedPlantId) {
        uiState.plants.firstOrNull { it.plant.id == uiState.selectedPlantId }
    }
    val hasAnyMap = activeProperty != null && (
        !activeProperty.satelliteImagePath.isNullOrBlank() ||
            !activeProperty.cartoonMapImagePath.isNullOrBlank() ||
            previewMapBackground != null
        )

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 1: Full-bleed living map canvas or warm botanical empty state
        when {
            activeProperty == null -> {
                BotanicalEmptyState(
                    illustration = BotanicalIllustration.BOTANICAL_SPRIG,
                    title = "Begin your garden journal",
                    subtitle = "Create a home or rental property, fetch a satellite view by address or GPS, and turn it into an illustrated map.",
                    primaryAction = {
                        Button(onClick = onAddPropertyClick) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Add First Property")
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = 64.dp, bottom = 92.dp),
                )
            }

            !hasAnyMap -> {
                BotanicalEmptyState(
                    illustration = BotanicalIllustration.TERRACOTTA_POT,
                    title = "Map out ${activeProperty.name}",
                    subtitle = "Search your address or use GPS to frame a crisp aerial view and illustrate it 1:1 with Gemini.",
                    primaryAction = {
                        Button(
                            onClick = onOpenAerialFinderClick,
                            enabled = !uiState.isImportingSatellite,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TravelExplore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Find Satellite View")
                        }
                    },
                    secondaryAction = {
                        OutlinedButton(
                            onClick = onImportSatelliteClick,
                            enabled = !uiState.isImportingSatellite,
                        ) {
                            if (uiState.isImportingSatellite) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (uiState.isImportingSatellite) "Importing..." else "Import from Gallery")
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = 72.dp, bottom = 92.dp),
                )
            }

            else -> {
                val mapMarkers = remember(uiState.plants) {
                    uiState.plants.map { item ->
                        MapPlantMarker(
                            id = item.plant.id,
                            label = item.plant.nickname?.takeIf { it.isNotBlank() }
                                ?: item.plant.commonName,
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

                PropertyMapCanvas(
                    cartoonMapImagePath = activeProperty.cartoonMapImagePath,
                    satelliteImagePath = activeProperty.satelliteImagePath,
                    mapAspectRatio = activeProperty.mapAspectRatio,
                    markers = mapMarkers,
                    peekSatellite = uiState.peekSatellite,
                    selectedPlantId = uiState.movingPlant?.id ?: uiState.selectedPlantId,
                    draftPin = uiState.moveDraftPin,
                    fullBleed = true,
                    overlayTopPadding = statusBarTop + 74.dp,
                    overlayBottomPadding = navBarBottom + 152.dp,
                    onTogglePeekSatellite = onTogglePeekSatellite,
                    onMarkerClick = { marker ->
                        if (!isMovingPlant) {
                            onSelectPlant(marker.id)
                        }
                    },
                    onMapTap = if (isMovingPlant) onUpdateMoveDraftPin else null,
                    onClearSelection = {
                        if (!isMovingPlant) {
                            onSelectPlant(null)
                        }
                    },
                    previewBackground = previewMapBackground,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Layer 2: Floating top Property Switcher Pill + Season & Compass badge
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FloatingPropertySwitcherPill(
                    properties = uiState.properties,
                    activeProperty = activeProperty,
                    onSelectProperty = onSelectProperty,
                    onEditProperty = { activeProperty?.let(onEditPropertyClick) },
                    onAddProperty = onAddPropertyClick,
                    modifier = Modifier.weight(1f, fill = false),
                )

                Spacer(modifier = Modifier.width(8.dp))

                SeasonCompassBadge(
                    hemisphere = activeProperty?.hemisphere,
                )
            }

            AnimatedVisibility(visible = uiState.movingPlant != null) {
                val movingTarget = uiState.movingPlant
                if (movingTarget != null) {
                    JournalCard(
                        accentColor = botanical.terracottaAccent,
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenWith,
                                contentDescription = null,
                                tint = botanical.terracottaAccent,
                            )
                            Text(
                                text = "Tap anywhere on the map to move ${movingTarget.nickname?.takeIf { it.isNotBlank() } ?: movingTarget.commonName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = uiState.isImportingSatellite || uiState.isGeneratingCartoonMap) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp)),
                )
            }

            AnimatedVisibility(visible = uiState.mapGenerationError != null) {
                MapErrorBanner(
                    message = uiState.mapGenerationError.orEmpty(),
                    onRetry = onGenerateCartoonMapClick,
                    onDismiss = onDismissMapGenerationError,
                )
            }
        }

        // Layer 3: Bottom floating overlays (above FloatingBottomDock)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SnackbarHost(hostState = snackbarHostState)

            if (uiState.isGeneratingCartoonMap) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = botanical.floatingPillSurface,
                    border = BorderStroke(1.dp, botanical.inkBorder),
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Illustrating cartoon garden map...",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (isMovingPlant) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = botanical.floatingPillSurface,
                    border = BorderStroke(1.dp, botanical.inkBorder),
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(onClick = onCancelMovingPlant) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = onConfirmMovePlant,
                            enabled = uiState.moveDraftPin != null,
                        ) {
                            Text("Save Position")
                        }
                    }
                }
            } else {
                AnimatedVisibility(visible = selectedPlant != null && uiState.selectedPlantDetail == null) {
                    if (selectedPlant != null) {
                        SelectedPlantPreviewBar(
                            plant = selectedPlant,
                            onDismiss = { onSelectPlant(null) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (hasAnyMap && selectedPlant == null) {
                    val property = activeProperty!!
                    val hasCartoon = !property.cartoonMapImagePath.isNullOrBlank()
                    val hasSatellite = !property.satelliteImagePath.isNullOrBlank()

                    Box(modifier = Modifier.fillMaxWidth()) {
                        ExtendedFloatingActionButton(
                            onClick = onAddPlantClick,
                            shape = RoundedCornerShape(22.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                )
                            },
                            text = { Text("Add Plant") },
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )
                    }

                    FloatingMapActionPill(
                        hasCartoon = hasCartoon,
                        hasSatellite = hasSatellite,
                        isBusy = uiState.isImportingSatellite || uiState.isGeneratingCartoonMap,
                        onFindSatelliteClick = onOpenAerialFinderClick,
                        onGenerateCartoonMapClick = onGenerateCartoonMapClick,
                    )
                }
            }
        }
    }

    if (uiState.selectedPlantDetail != null && !isMovingPlant) {
        PlantDetailSheet(
            detail = uiState.selectedPlantDetail,
            shedItems = uiState.shedItems,
            isAddingPhoto = uiState.isAddingPlantPhoto,
            isRecheckingHealth = uiState.isRecheckingHealth,
            healthRecheckError = uiState.healthRecheckError,
            onDismiss = { onSelectPlant(null) },
            onAddPhotoClick = onAddProgressPhotoClick,
            onRecheckHealthClick = onRecheckHealthClick,
            onDismissHealthRecheckError = onDismissHealthRecheckError,
            onMarkTaskDone = onMarkTaskDone,
            onAddQuickLog = onAddQuickCareLog,
            onMoveOnMapClick = onStartMovingSelectedPlant,
            onDeletePlantClick = { onRequestDeletePlant(uiState.selectedPlantDetail.plant) },
        )
    }

    if (uiState.plantPendingDelete != null) {
        val target = uiState.plantPendingDelete
        val displayName = target.nickname?.takeIf { it.isNotBlank() } ?: target.commonName
        AlertDialog(
            onDismissRequest = onCancelDeletePlant,
            title = { Text("Remove $displayName?") },
            text = {
                Text(
                    "This removes $displayName, its care tasks, logs, and all saved local photos from your garden. This cannot be undone.",
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmDeletePlant) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDeletePlant) {
                    Text("Cancel")
                }
            },
        )
    }

    if (uiState.aerialFinder.isOpen && activeProperty != null) {
        AerialFinderSheet(
            state = uiState.aerialFinder,
            propertyName = activeProperty.name,
            onQueryChange = onAerialQueryChange,
            onSearchAddress = onSearchAerialAddress,
            onUseMyLocationClick = onUseMyLocationClick,
            onSelectSearchResult = onSelectAerialSearchResult,
            onSelectProvider = onSelectAerialProvider,
            onToggleLinzKeyEditor = onToggleLinzKeyEditor,
            onSaveLinzApiKey = onSaveLinzApiKey,
            onConfirmFramedCrop = onConfirmFramedCrop,
            onImportFromGalleryClick = onImportSatelliteClick,
            onDismiss = onDismissAerialFinder,
        )
    }

    if (uiState.propertyEditor != null) {
        val editingEntity = uiState.properties.firstOrNull { it.id == uiState.propertyEditor.id }
        PropertyEditorSheet(
            form = uiState.propertyEditor,
            onNameChange = onUpdatePropertyName,
            onTypeChange = onUpdatePropertyType,
            onHemisphereChange = onUpdatePropertyHemisphere,
            onClimateZoneChange = onUpdatePropertyClimateZone,
            onNotesChange = onUpdatePropertyNotes,
            onToggleTenantTask = onToggleTenantTask,
            onSave = onSaveProperty,
            onDelete = editingEntity?.let { entity -> { onRequestDeleteProperty(entity) } },
            onDismiss = onDismissPropertyEditor,
        )
    }

    if (uiState.propertyPendingDelete != null) {
        val target = uiState.propertyPendingDelete
        AlertDialog(
            onDismissRequest = onCancelDeleteProperty,
            title = { Text("Delete ${target.name}?") },
            text = {
                Text(
                    "This removes the property, its saved maps, and all plants and care tasks linked to it. This cannot be undone.",
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmDeleteProperty) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDeleteProperty) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun FloatingPropertySwitcherPill(
    properties: List<PropertyEntity>,
    activeProperty: PropertyEntity?,
    onSelectProperty: (Long) -> Unit,
    onEditProperty: () -> Unit,
    onAddProperty: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val botanical = LocalBotanicalColors.current
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = botanical.floatingPillSurface,
            border = BorderStroke(1.dp, botanical.inkBorder),
            shadowElevation = 6.dp,
            tonalElevation = 1.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            if (properties.isEmpty()) {
                                onAddProperty()
                            } else {
                                expanded = true
                            }
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = when (activeProperty?.propertyType) {
                            PropertyType.RENTAL -> Icons.Rounded.Apartment
                            else -> Icons.Rounded.Home
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = activeProperty?.name ?: "Add Property",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Switch property",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }

                if (activeProperty != null) {
                    IconButton(
                        onClick = onEditProperty,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit property",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = botanical.paperCard,
        ) {
            properties.forEach { property ->
                val isActive = property.id == activeProperty?.id
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                text = property.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Text(
                                text = property.propertyType.displayLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (property.propertyType == PropertyType.HOME) {
                                Icons.Rounded.Home
                            } else {
                                Icons.Rounded.Apartment
                            },
                            contentDescription = null,
                            tint = if (isActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelectProperty(property.id)
                    },
                )
            }
            HorizontalDivider(color = botanical.inkBorder)
            DropdownMenuItem(
                text = { Text("Add Property") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                },
                onClick = {
                    expanded = false
                    onAddProperty()
                },
            )
        }
    }
}

@Composable
private fun SeasonCompassBadge(
    hemisphere: String?,
    modifier: Modifier = Modifier,
) {
    val botanical = LocalBotanicalColors.current
    val seasonLabel = remember(hemisphere) {
        currentSeasonName(hemisphere = hemisphere, monthValue = LocalDate.now().monthValue)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = botanical.floatingPillSurface,
        border = BorderStroke(1.dp, botanical.inkBorder),
        shadowElevation = 5.dp,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Text(
                text = "$seasonLabel · N↑",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

internal fun currentSeasonName(hemisphere: String?, monthValue: Int): String {
    val isNorthern = hemisphere?.contains("North", ignoreCase = true) == true
    return if (isNorthern) {
        when (monthValue) {
            12, 1, 2 -> "Winter"
            3, 4, 5 -> "Spring"
            6, 7, 8 -> "Summer"
            else -> "Autumn"
        }
    } else {
        when (monthValue) {
            12, 1, 2 -> "Summer"
            3, 4, 5 -> "Autumn"
            6, 7, 8 -> "Winter"
            else -> "Spring"
        }
    }
}

@Composable
private fun FloatingMapActionPill(
    hasCartoon: Boolean,
    hasSatellite: Boolean,
    isBusy: Boolean,
    onFindSatelliteClick: () -> Unit,
    onGenerateCartoonMapClick: () -> Unit,
) {
    val botanical = LocalBotanicalColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = botanical.floatingPillSurface,
        border = BorderStroke(1.dp, botanical.inkBorder),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasSatellite) {
                if (hasCartoon) {
                    FilledTonalButton(
                        onClick = onGenerateCartoonMapClick,
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Regenerate")
                    }
                } else {
                    Button(
                        onClick = onGenerateCartoonMapClick,
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generate Cartoon")
                    }
                }
            }

            OutlinedButton(
                onClick = onFindSatelliteClick,
                enabled = !isBusy,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.TravelExplore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (hasSatellite) "Change Map" else "Find Map")
            }
        }
    }
}

@Composable
private fun MapErrorBanner(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    JournalCard(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
        cornerRadius = 16.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRetry) {
                Text("Retry", color = MaterialTheme.colorScheme.onErrorContainer)
            }
            IconButton(
                onClick = onDismiss,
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

@Composable
private fun SelectedPlantPreviewBar(
    plant: PlantWithDueCount,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val botanical = LocalBotanicalColors.current
    JournalCard(
        accentColor = if (plant.ownerDueTaskCount > 0) {
            botanical.terracottaAccent
        } else {
            MaterialTheme.colorScheme.primary
        },
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PlantMarkerCanvas(
                archetype = plant.plant.archetype,
                primaryColorHex = plant.plant.primaryColorHex,
                accentColorHex = plant.plant.accentColorHex,
                canopySize = CanopySize.SMALL,
                dueTaskCount = plant.ownerDueTaskCount,
                enableBreezeSway = false,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plant.plant.nickname?.takeIf { it.isNotBlank() } ?: plant.plant.commonName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = buildString {
                    append(plant.plant.archetype.displayLabel())
                    if (plant.ownerDueTaskCount > 0) {
                        append(" · ")
                        append("${plant.ownerDueTaskCount} due ${if (plant.ownerDueTaskCount == 1) "task" else "tasks"}")
                    } else {
                        append(" · Up to date")
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear selection",
                )
            }
        }
    }
}

private val PreviewHomeProperty = PropertyEntity(
    id = 1L,
    name = "Home",
    propertyType = PropertyType.HOME,
    mapAspectRatio = 4f / 3f,
)

private val PreviewRentalProperty = PropertyEntity(
    id = 2L,
    name = "Cashmere Rental",
    propertyType = PropertyType.RENTAL,
    tenantHandledTasksJson = "[\"MOW\",\"WATER\"]",
    mapAspectRatio = 4f / 3f,
)

private val PreviewPlants = listOf(
    PlantWithDueCount(
        plant = PlantEntity(
            id = 1L,
            propertyId = 1L,
            commonName = "Meyer Lemon",
            archetype = PlantArchetype.FRUIT_TREE,
            primaryColorHex = "#388E3C",
            accentColorHex = "#FDD835",
            canopySize = CanopySize.LARGE,
            mapX = 0.20f,
            mapY = 0.14f,
        ),
        ownerDueTaskCount = 2,
        primaryPhotoPath = null,
    ),
    PlantWithDueCount(
        plant = PlantEntity(
            id = 2L,
            propertyId = 1L,
            commonName = "Iceberg Rose",
            archetype = PlantArchetype.ROSE_FLOWER,
            primaryColorHex = "#EC407A",
            accentColorHex = "#F8BBD0",
            canopySize = CanopySize.SMALL,
            mapX = 0.22f,
            mapY = 0.84f,
        ),
        ownerDueTaskCount = 1,
        primaryPhotoPath = null,
    ),
)

@Preview(showBackground = true, name = "MapScreen Living Full-Bleed Light")
@Composable
private fun MapScreenActiveLightPreview() {
    GardenControlTheme(darkTheme = false) {
        MapScreenContent(
            uiState = MapUiState(
                properties = listOf(PreviewHomeProperty, PreviewRentalProperty),
                activeProperty = PreviewHomeProperty,
                plants = PreviewPlants,
                selectedPlantId = 1L,
            ),
            onSelectProperty = {},
            onAddPropertyClick = {},
            onEditPropertyClick = {},
            onOpenAerialFinderClick = {},
            onDismissAerialFinder = {},
            onAerialQueryChange = {},
            onSearchAerialAddress = {},
            onUseMyLocationClick = {},
            onSelectAerialSearchResult = {},
            onSelectAerialProvider = {},
            onToggleLinzKeyEditor = {},
            onSaveLinzApiKey = {},
            onConfirmFramedCrop = {},
            onImportSatelliteClick = {},
            onGenerateCartoonMapClick = {},
            onTogglePeekSatellite = {},
            onSelectPlant = {},
            onAddPlantClick = {},
            onDismissMapGenerationError = {},
            onDismissStatusMessage = {},
            onDismissErrorMessage = {},
            onUpdatePropertyName = {},
            onUpdatePropertyType = {},
            onUpdatePropertyHemisphere = {},
            onUpdatePropertyClimateZone = {},
            onUpdatePropertyNotes = {},
            onToggleTenantTask = {},
            onSaveProperty = {},
            onRequestDeleteProperty = {},
            onDismissPropertyEditor = {},
            onCancelDeleteProperty = {},
            onConfirmDeleteProperty = {},
            previewMapBackground = { MockCartoonGardenCanvas() },
        )
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "MapScreen Empty Dark",
)
@Composable
private fun MapScreenEmptyDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        MapScreenContent(
            uiState = MapUiState(),
            onSelectProperty = {},
            onAddPropertyClick = {},
            onEditPropertyClick = {},
            onOpenAerialFinderClick = {},
            onDismissAerialFinder = {},
            onAerialQueryChange = {},
            onSearchAerialAddress = {},
            onUseMyLocationClick = {},
            onSelectAerialSearchResult = {},
            onSelectAerialProvider = {},
            onToggleLinzKeyEditor = {},
            onSaveLinzApiKey = {},
            onConfirmFramedCrop = {},
            onImportSatelliteClick = {},
            onGenerateCartoonMapClick = {},
            onTogglePeekSatellite = {},
            onSelectPlant = {},
            onAddPlantClick = {},
            onDismissMapGenerationError = {},
            onDismissStatusMessage = {},
            onDismissErrorMessage = {},
            onUpdatePropertyName = {},
            onUpdatePropertyType = {},
            onUpdatePropertyHemisphere = {},
            onUpdatePropertyClimateZone = {},
            onUpdatePropertyNotes = {},
            onToggleTenantTask = {},
            onSaveProperty = {},
            onRequestDeleteProperty = {},
            onDismissPropertyEditor = {},
            onCancelDeleteProperty = {},
            onConfirmDeleteProperty = {},
        )
    }
}
