package nz.brewjunk.gardencontrol.ui.map

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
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
import nz.brewjunk.gardencontrol.ui.components.InlineErrorBanner
import nz.brewjunk.gardencontrol.ui.components.JournalCard
import nz.brewjunk.gardencontrol.ui.components.PhotoSourceDialog
import nz.brewjunk.gardencontrol.ui.components.rememberPhotoCaptureLaunchers
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors

private enum class PlantPhotoCaptureMode { PROGRESS_PHOTO, HEALTH_RECHECK }

@Composable
fun MapScreen(
  appContainer: AppContainer,
  modifier: Modifier = Modifier,
  onAddPlantClick: (Long) -> Unit = {},
) {
  val viewModel: MapViewModel = viewModel(factory = MapViewModel.factory(appContainer))
  val uiState by viewModel.uiState.collectAsState()
  val context = LocalContext.current

  var pendingPhotoChooserMode by remember { mutableStateOf<PlantPhotoCaptureMode?>(null) }
  var activePhotoCaptureMode by remember { mutableStateOf(PlantPhotoCaptureMode.PROGRESS_PHOTO) }

  val plantPhotoLaunchers = rememberPhotoCaptureLaunchers(filePrefix = "plant") { uri, tempPath ->
    when (activePhotoCaptureMode) {
      PlantPhotoCaptureMode.PROGRESS_PHOTO ->
        viewModel.addProgressPhoto(uri, tempCacheFilePath = tempPath)

      PlantPhotoCaptureMode.HEALTH_RECHECK ->
        viewModel.recheckPlantHealth(uri, tempCacheFilePath = tempPath)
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
    PhotoSourceDialog(
      title = if (mode == PlantPhotoCaptureMode.HEALTH_RECHECK) {
        "Re-check Health Photo"
      } else {
        "Add Progress Photo"
      },
      description = if (mode == PlantPhotoCaptureMode.HEALTH_RECHECK) {
        "Take a fresh close-up or pick a photo so Gemini can assess current health using your shed supplies."
      } else {
        "Capture a new photo or choose one from your gallery to add to this plant's journal."
      },
      cameraLabel = "Camera",
      galleryLabel = "Gallery",
      onDismiss = { pendingPhotoChooserMode = null },
      onTakePhoto = {
        pendingPhotoChooserMode = null
        activePhotoCaptureMode = mode
        plantPhotoLaunchers.launchCamera()
      },
      onPickGallery = {
        pendingPhotoChooserMode = null
        activePhotoCaptureMode = mode
        plantPhotoLaunchers.launchGallery()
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
  modifier: Modifier = Modifier,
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
          uiState.plants.map { it.toMapPlantMarker() }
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
        InlineErrorBanner(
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

  uiState.plantPendingDelete?.let { target ->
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

  uiState.propertyEditor?.let { editor ->
    val editingEntity = uiState.properties.firstOrNull { it.id == editor.id }
    PropertyEditorSheet(
      form = editor,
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

  uiState.propertyPendingDelete?.let { target ->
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
