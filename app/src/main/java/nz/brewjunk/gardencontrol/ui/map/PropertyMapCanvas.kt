package nz.brewjunk.gardencontrol.ui.map

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import nz.brewjunk.gardencontrol.data.local.PlantWithDueCount
import nz.brewjunk.gardencontrol.data.model.CanopySize
import nz.brewjunk.gardencontrol.data.model.PlantArchetype
import nz.brewjunk.gardencontrol.domain.MapCoordinateTransform
import nz.brewjunk.gardencontrol.domain.MapPoint
import nz.brewjunk.gardencontrol.domain.MapViewportTransform
import nz.brewjunk.gardencontrol.domain.NormalizedMapPoint
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

data class MapPlantMarker(
    val id: Long,
    val label: String,
    val archetype: PlantArchetype,
    val primaryColorHex: String,
    val accentColorHex: String,
    val canopySize: CanopySize,
    val mapX: Float,
    val mapY: Float,
    val dueTaskCount: Int = 0,
)

internal fun PlantWithDueCount.toMapPlantMarker(): MapPlantMarker = MapPlantMarker(
    id = plant.id,
    label = plant.nickname?.takeIf { it.isNotBlank() } ?: plant.commonName,
    archetype = plant.archetype,
    primaryColorHex = plant.primaryColorHex,
    accentColorHex = plant.accentColorHex,
    canopySize = plant.canopySize,
    mapX = plant.mapX,
    mapY = plant.mapY,
    dueTaskCount = ownerDueTaskCount,
)

@Composable
fun PropertyMapCanvas(
    cartoonMapImagePath: String?,
    satelliteImagePath: String?,
    mapAspectRatio: Float,
    markers: List<MapPlantMarker>,
    peekSatellite: Boolean,
    onTogglePeekSatellite: () -> Unit,
    modifier: Modifier = Modifier,
    selectedPlantId: Long? = null,
    draftPin: NormalizedMapPoint? = null,
    fullBleed: Boolean = false,
    overlayTopPadding: Dp = 12.dp,
    overlayBottomPadding: Dp = 12.dp,
    onMarkerClick: ((MapPlantMarker) -> Unit)? = null,
    onMapTap: ((NormalizedMapPoint) -> Unit)? = null,
    onClearSelection: (() -> Unit)? = null,
    previewBackground: (@Composable () -> Unit)? = null,
) {
    val hasCartoon = !cartoonMapImagePath.isNullOrBlank()
    val hasSatellite = !satelliteImagePath.isNullOrBlank()
    val showSatelliteLayer = peekSatellite || !hasCartoon

    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var cartoonAspectRatio by remember(cartoonMapImagePath) { mutableFloatStateOf(0f) }
    var satelliteAspectRatio by remember(satelliteImagePath) { mutableFloatStateOf(0f) }

    val effectiveAspectRatio = remember(
        showSatelliteLayer,
        cartoonAspectRatio,
        satelliteAspectRatio,
        mapAspectRatio,
    ) {
        val candidate = if (showSatelliteLayer) {
            satelliteAspectRatio.takeIf { it > 0f } ?: cartoonAspectRatio
        } else {
            cartoonAspectRatio.takeIf { it > 0f } ?: satelliteAspectRatio
        }
        when {
            candidate > 0f && candidate.isFinite() -> candidate
            mapAspectRatio > 0f && mapAspectRatio.isFinite() -> mapAspectRatio
            else -> 1f
        }
    }

    var transform by remember(cartoonMapImagePath, satelliteImagePath) {
        mutableStateOf(MapViewportTransform())
    }

    LaunchedEffect(containerSize, effectiveAspectRatio) {
        if (containerSize.width > 0 && containerSize.height > 0) {
            transform = MapCoordinateTransform.clampTransform(
                transform = transform,
                containerWidth = containerSize.width.toFloat(),
                containerHeight = containerSize.height.toFloat(),
                imageAspectRatio = effectiveAspectRatio,
            )
        }
    }

    val satelliteOverlayAlpha by animateFloatAsState(
        targetValue = if (showSatelliteLayer) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "satellitePeekAlpha",
    )

    val density = LocalDensity.current
    val botanicalColors = LocalBotanicalColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (fullBleed) Modifier else Modifier.clip(RoundedCornerShape(20.dp)))
            .clipToBounds()
            .background(MaterialTheme.colorScheme.background)
            .onSizeChanged { containerSize = it }
            .pointerInput(containerSize, effectiveAspectRatio) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    if (containerSize.width == 0 || containerSize.height == 0) return@detectTransformGestures
                    transform = MapCoordinateTransform.applyGesture(
                        current = transform,
                        zoomFactor = zoom,
                        panDeltaX = pan.x,
                        panDeltaY = pan.y,
                        centroid = MapPoint(centroid.x, centroid.y),
                        containerWidth = containerSize.width.toFloat(),
                        containerHeight = containerSize.height.toFloat(),
                        imageAspectRatio = effectiveAspectRatio,
                    )
                }
            }
            .pointerInput(containerSize, effectiveAspectRatio, onMapTap, onClearSelection) {
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        if (containerSize.width == 0 || containerSize.height == 0) return@detectTapGestures
                        transform = if (transform.scale > 1.05f) {
                            MapViewportTransform()
                        } else {
                            MapCoordinateTransform.applyGesture(
                                current = transform,
                                zoomFactor = 2.2f,
                                panDeltaX = 0f,
                                panDeltaY = 0f,
                                centroid = MapPoint(tapOffset.x, tapOffset.y),
                                containerWidth = containerSize.width.toFloat(),
                                containerHeight = containerSize.height.toFloat(),
                                imageAspectRatio = effectiveAspectRatio,
                            )
                        }
                    },
                    onTap = { tapOffset ->
                        if (containerSize.width == 0 || containerSize.height == 0) return@detectTapGestures
                        val normalized = MapCoordinateTransform.viewportToNormalizedOrNull(
                            viewportPoint = MapPoint(tapOffset.x, tapOffset.y),
                            containerWidth = containerSize.width.toFloat(),
                            containerHeight = containerSize.height.toFloat(),
                            imageAspectRatio = effectiveAspectRatio,
                            transform = transform,
                        )
                        if (normalized != null && onMapTap != null) {
                            onMapTap(normalized)
                        } else {
                            onClearSelection?.invoke()
                        }
                    },
                )
            },
    ) {
        // Transformed map image layer (ContentScale.Fit centered inside the container)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = transform.scale
                    scaleY = transform.scale
                    translationX = transform.panX
                    translationY = transform.panY
                },
            contentAlignment = Alignment.Center,
        ) {
            if (previewBackground != null && !hasCartoon && !hasSatellite) {
                previewBackground()
            } else {
                if (hasCartoon) {
                    AsyncImage(
                        model = File(cartoonMapImagePath!!),
                        contentDescription = "Illustrated cartoon garden map",
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.Center,
                        onSuccess = { state ->
                            val intrinsic = state.painter.intrinsicSize
                            if (intrinsic.width > 0f && intrinsic.height > 0f) {
                                cartoonAspectRatio = intrinsic.width / intrinsic.height
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (hasSatellite && satelliteOverlayAlpha > 0.01f) {
                    AsyncImage(
                        model = File(satelliteImagePath!!),
                        contentDescription = "Satellite property photo",
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.Center,
                        onSuccess = { state ->
                            val intrinsic = state.painter.intrinsicSize
                            if (intrinsic.width > 0f && intrinsic.height > 0f) {
                                satelliteAspectRatio = intrinsic.width / intrinsic.height
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = satelliteOverlayAlpha },
                    )
                }
            }
        }

        // Plant markers anchored strictly to the rendered ContentScale.Fit image bounds
        if (containerSize.width > 0 && containerSize.height > 0) {
            Box(modifier = Modifier.fillMaxSize()) {
                markers.forEach { marker ->
                    val screenPos = MapCoordinateTransform.normalizedToViewport(
                        normalized = NormalizedMapPoint(marker.mapX, marker.mapY),
                        containerWidth = containerSize.width.toFloat(),
                        containerHeight = containerSize.height.toFloat(),
                        imageAspectRatio = effectiveAspectRatio,
                        transform = transform,
                    )
                    val iconCenterOffsetPx = with(density) {
                        (marker.canopySize.markerDiameter() / 2f).roundToPx()
                    }

                    PlantMarkerCanvas(
                        archetype = marker.archetype,
                        primaryColorHex = marker.primaryColorHex,
                        accentColorHex = marker.accentColorHex,
                        canopySize = marker.canopySize,
                        dueTaskCount = marker.dueTaskCount,
                        label = marker.label,
                        isSelected = selectedPlantId == marker.id,
                        swaySeed = marker.id,
                        onClick = onMarkerClick?.let { handler -> { handler(marker) } },
                        modifier = Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(
                                constraints.copy(minWidth = 0, minHeight = 0),
                            )
                            layout(placeable.width, placeable.height) {
                                val x = screenPos.x.roundToInt() - placeable.width / 2
                                val y = screenPos.y.roundToInt() - iconCenterOffsetPx
                                placeable.placeRelative(x, y)
                            }
                        },
                    )
                }

                // Optional draft placement pin (reused by Add Plant / Move Plant flows)
                if (draftPin != null) {
                    val draftScreenPos = MapCoordinateTransform.normalizedToViewport(
                        normalized = draftPin,
                        containerWidth = containerSize.width.toFloat(),
                        containerHeight = containerSize.height.toFloat(),
                        imageAspectRatio = effectiveAspectRatio,
                        transform = transform,
                    )
                    DraftPlacementPin(
                        modifier = Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(
                                constraints.copy(minWidth = 0, minHeight = 0),
                            )
                            layout(placeable.width, placeable.height) {
                                placeable.placeRelative(
                                    x = draftScreenPos.x.roundToInt() - placeable.width / 2,
                                    y = draftScreenPos.y.roundToInt() - placeable.height / 2,
                                )
                            }
                        },
                    )
                }
            }
        }

        // Top-right overlay controls: Peek Satellite toggle + Zoom reset
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = overlayTopPadding, end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = transform.scale > 1.05f,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = botanicalColors.floatingPillSurface,
                    border = BorderStroke(1.dp, botanicalColors.inkBorder),
                    shadowElevation = 3.dp,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1fx", transform.scale),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        FilledTonalIconButton(
                            onClick = { transform = MapViewportTransform() },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = "Reset zoom",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            if (hasCartoon && hasSatellite) {
                AssistChip(
                    onClick = onTogglePeekSatellite,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, botanicalColors.inkBorder),
                    label = {
                        Text(
                            text = if (peekSatellite) "Cartoon" else "Peek Satellite",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (peekSatellite) Icons.Rounded.AutoAwesome else Icons.Rounded.SatelliteAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (peekSatellite) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.95f)
                        } else {
                            botanicalColors.floatingPillSurface
                        },
                        labelColor = if (peekSatellite) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        leadingIconContentColor = if (peekSatellite) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    ),
                )
            }
        }

        // Subtle bottom-left mode pill when viewing satellite
        if (hasSatellite && (peekSatellite || !hasCartoon)) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = botanicalColors.floatingPillSurface,
                border = BorderStroke(1.dp, botanicalColors.inkBorder),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = overlayBottomPadding),
            ) {
                Text(
                    text = if (hasCartoon) "Satellite preview" else "Satellite view",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun DraftPlacementPin(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(32.dp)
            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f), CircleShape),
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .background(MaterialTheme.colorScheme.tertiary, CircleShape),
        )
    }
}

@Composable
internal fun MockCartoonGardenCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val fitRect = MapCoordinateTransform.computeFitImageRect(
            containerWidth = size.width,
            containerHeight = size.height,
            imageAspectRatio = 4f / 3f,
        )
        val l = fitRect.left
        val t = fitRect.top
        val w = fitRect.width
        val h = fitRect.height

        // Lawn base
        drawRoundRect(
            color = Color(0xFFAED581),
            topLeft = Offset(l, t),
            size = Size(w, h),
            cornerRadius = CornerRadius(16f, 16f),
        )

        // Mulched garden beds along perimeter
        drawRoundRect(
            color = Color(0xFF8D6E63),
            topLeft = Offset(l + w * 0.04f, t + h * 0.05f),
            size = Size(w * 0.92f, h * 0.14f),
            cornerRadius = CornerRadius(18f, 18f),
        )
        drawRoundRect(
            color = Color(0xFF8D6E63),
            topLeft = Offset(l + w * 0.04f, t + h * 0.78f),
            size = Size(w * 0.44f, h * 0.16f),
            cornerRadius = CornerRadius(18f, 18f),
        )

        // Driveway
        drawRect(
            color = Color(0xFFD7CCC8),
            topLeft = Offset(l + w * 0.68f, t + h * 0.56f),
            size = Size(w * 0.28f, h * 0.44f),
        )

        // House roof footprint
        drawRoundRect(
            color = Color(0xFFC86D4E),
            topLeft = Offset(l + w * 0.30f, t + h * 0.34f),
            size = Size(w * 0.38f, h * 0.32f),
            cornerRadius = CornerRadius(12f, 12f),
        )
        // Timber deck
        drawRoundRect(
            color = Color(0xFFBC8F5A),
            topLeft = Offset(l + w * 0.32f, t + h * 0.23f),
            size = Size(w * 0.26f, h * 0.11f),
            cornerRadius = CornerRadius(8f, 8f),
        )
    }
}

private val PreviewMarkers = listOf(
    MapPlantMarker(
        id = 1L,
        label = "Meyer Lemon",
        archetype = PlantArchetype.FRUIT_TREE,
        primaryColorHex = "#388E3C",
        accentColorHex = "#FDD835",
        canopySize = CanopySize.LARGE,
        mapX = 0.20f,
        mapY = 0.14f,
        dueTaskCount = 2,
    ),
    MapPlantMarker(
        id = 2L,
        label = "Raspberry Patch",
        archetype = PlantArchetype.BERRY_CANE,
        primaryColorHex = "#43A047",
        accentColorHex = "#D81B60",
        canopySize = CanopySize.MEDIUM,
        mapX = 0.78f,
        mapY = 0.14f,
        dueTaskCount = 0,
    ),
    MapPlantMarker(
        id = 3L,
        label = "Iceberg Rose",
        archetype = PlantArchetype.ROSE_FLOWER,
        primaryColorHex = "#EC407A",
        accentColorHex = "#F8BBD0",
        canopySize = CanopySize.SMALL,
        mapX = 0.22f,
        mapY = 0.84f,
        dueTaskCount = 1,
    ),
    MapPlantMarker(
        id = 4L,
        label = "Harakeke Flax",
        archetype = PlantArchetype.NATIVE_ORNAMENTAL,
        primaryColorHex = "#558B2F",
        accentColorHex = "#E64A19",
        canopySize = CanopySize.MEDIUM,
        mapX = 0.84f,
        mapY = 0.42f,
        dueTaskCount = 0,
    ),
)

@Preview(showBackground = true, name = "PropertyMapCanvas Light")
@Composable
private fun PropertyMapCanvasLightPreview() {
    GardenControlTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .height(420.dp)
                .padding(16.dp),
        ) {
            PropertyMapCanvas(
                cartoonMapImagePath = null,
                satelliteImagePath = null,
                mapAspectRatio = 4f / 3f,
                markers = PreviewMarkers,
                peekSatellite = false,
                selectedPlantId = 1L,
                onTogglePeekSatellite = {},
                onMarkerClick = {},
                previewBackground = { MockCartoonGardenCanvas() },
            )
        }
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "PropertyMapCanvas Dark",
)
@Composable
private fun PropertyMapCanvasDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .height(420.dp)
                .padding(16.dp),
        ) {
            PropertyMapCanvas(
                cartoonMapImagePath = null,
                satelliteImagePath = null,
                mapAspectRatio = 4f / 3f,
                markers = PreviewMarkers,
                peekSatellite = false,
                selectedPlantId = 3L,
                onTogglePeekSatellite = {},
                onMarkerClick = {},
                previewBackground = { MockCartoonGardenCanvas() },
            )
        }
    }
}
