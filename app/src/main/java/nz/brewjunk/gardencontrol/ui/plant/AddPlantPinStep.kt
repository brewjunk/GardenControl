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
import nz.brewjunk.gardencontrol.ui.map.toMapPlantMarker
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun PinOnMapStep(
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
        existingPlants.map { it.toMapPlantMarker() }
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
                        "Spot pinned (${(draftPin.mapX * 100).roundToInt()}%, ${(draftPin.mapY * 100).roundToInt()}%) Â· Tap again to adjust"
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

