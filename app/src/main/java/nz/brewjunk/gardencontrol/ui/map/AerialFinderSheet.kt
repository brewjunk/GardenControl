package nz.brewjunk.gardencontrol.ui.map

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import nz.brewjunk.gardencontrol.data.map.GeoLocationResult
import nz.brewjunk.gardencontrol.data.map.StitchedAerialImage
import nz.brewjunk.gardencontrol.domain.AerialTileProvider
import nz.brewjunk.gardencontrol.domain.MapCoordinateTransform
import nz.brewjunk.gardencontrol.domain.MapPoint
import nz.brewjunk.gardencontrol.domain.MapViewportTransform
import nz.brewjunk.gardencontrol.domain.PixelCropRect
import nz.brewjunk.gardencontrol.domain.TileMath
import nz.brewjunk.gardencontrol.ui.components.JournalCard
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors
import java.util.Locale

data class AerialFinderUiState(
    val isOpen: Boolean = false,
    val query: String = "",
    val isSearchingAddress: Boolean = false,
    val isLocatingGps: Boolean = false,
    val isFetchingTiles: Boolean = false,
    val isCommittingCrop: Boolean = false,
    val searchResults: List<GeoLocationResult> = emptyList(),
    val selectedLocation: GeoLocationResult? = null,
    val selectedProvider: AerialTileProvider = AerialTileProvider.ESRI_WORLD_IMAGERY,
    val linzApiKey: String = "",
    val showLinzKeyEditor: Boolean = false,
    val stitchedImage: StitchedAerialImage? = null,
    val errorMessage: String? = null,
)

private const val FRAME_INSET_FRACTION = 0.08f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AerialFinderSheet(
    state: AerialFinderUiState,
    propertyName: String,
    onQueryChange: (String) -> Unit,
    onSearchAddress: () -> Unit,
    onUseMyLocationClick: () -> Unit,
    onSelectSearchResult: (GeoLocationResult) -> Unit,
    onSelectProvider: (AerialTileProvider) -> Unit,
    onToggleLinzKeyEditor: () -> Unit,
    onSaveLinzApiKey: (String) -> Unit,
    onConfirmFramedCrop: (PixelCropRect) -> Unit,
    onImportFromGalleryClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        AerialFinderSheetContent(
            state = state,
            propertyName = propertyName,
            onQueryChange = onQueryChange,
            onSearchAddress = onSearchAddress,
            onUseMyLocationClick = onUseMyLocationClick,
            onSelectSearchResult = onSelectSearchResult,
            onSelectProvider = onSelectProvider,
            onToggleLinzKeyEditor = onToggleLinzKeyEditor,
            onSaveLinzApiKey = onSaveLinzApiKey,
            onConfirmFramedCrop = onConfirmFramedCrop,
            onImportFromGalleryClick = onImportFromGalleryClick,
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun AerialFinderSheetContent(
    state: AerialFinderUiState,
    propertyName: String,
    onQueryChange: (String) -> Unit,
    onSearchAddress: () -> Unit,
    onUseMyLocationClick: () -> Unit,
    onSelectSearchResult: (GeoLocationResult) -> Unit,
    onSelectProvider: (AerialTileProvider) -> Unit,
    onToggleLinzKeyEditor: () -> Unit,
    onSaveLinzApiKey: (String) -> Unit,
    onConfirmFramedCrop: (PixelCropRect) -> Unit,
    onImportFromGalleryClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val botanical = LocalBotanicalColors.current
    var linzDraftKey by remember(state.linzApiKey) { mutableStateOf(state.linzApiKey) }
    var showLinzKeyText by remember(state.showLinzKeyEditor) { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var framingTransform by remember(state.stitchedImage) {
        mutableStateOf(MapViewportTransform(scale = 1.6f, panX = 0f, panY = 0f))
    }

    val stitched = state.stitchedImage
    val bitmapAspect = remember(stitched) {
        if (stitched != null && stitched.bitmap.height > 0) {
            stitched.bitmap.width.toFloat() / stitched.bitmap.height.toFloat()
        } else {
            1f
        }
    }

    LaunchedEffect(stitched, viewportSize) {
        if (stitched != null && viewportSize.width > 0 && viewportSize.height > 0) {
            // Re-center viewport gently on the exact geocoded lat/lon inside the stitched grid
            val vw = viewportSize.width.toFloat()
            val vh = viewportSize.height.toFloat()
            val fitRect = MapCoordinateTransform.computeFitImageRect(vw, vh, bitmapAspect)
            val targetLocalX = fitRect.left + stitched.centerNormalizedX * fitRect.width
            val targetLocalY = fitRect.top + stitched.centerNormalizedY * fitRect.height
            val initialScale = 1.6f
            val panX = (vw / 2f - targetLocalX) * initialScale
            val panY = (vh / 2f - targetLocalY) * initialScale
            framingTransform = MapCoordinateTransform.clampTransform(
                transform = MapViewportTransform(scale = initialScale, panX = panX, panY = panY),
                containerWidth = vw,
                containerHeight = vh,
                imageAspectRatio = bitmapAspect,
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Find Satellite View",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Search an address or use GPS for $propertyName, frame your garden boundaries, then generate a 1:1 cartoon map.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Address searches use Android Geocoder or OpenStreetMap Nominatim. For offline privacy, import a screenshot from Gallery.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Address search bar + Use My Location button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Street address, suburb, city...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchAddress() }),
                trailingIcon = {
                    IconButton(
                        onClick = onSearchAddress,
                        enabled = state.query.isNotBlank() && !state.isSearchingAddress,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search address",
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onUseMyLocationClick,
                enabled = !state.isLocatingGps && !state.isFetchingTiles,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (state.isLocatingGps) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (state.isLocatingGps) "Locating..." else "Use My Location")
            }

            OutlinedButton(
                onClick = onImportFromGalleryClick,
                enabled = !state.isCommittingCrop,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Gallery")
            }
        }

        // Provider chips + optional LINZ API key disclosure
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = state.selectedProvider == AerialTileProvider.ESRI_WORLD_IMAGERY,
                onClick = { onSelectProvider(AerialTileProvider.ESRI_WORLD_IMAGERY) },
                label = { Text("Esri Imagery") },
            )
            FilterChip(
                selected = state.selectedProvider == AerialTileProvider.LINZ_NZ_AERIAL,
                onClick = { onSelectProvider(AerialTileProvider.LINZ_NZ_AERIAL) },
                label = { Text("LINZ NZ (HD)") },
            )
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = onToggleLinzKeyEditor,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (state.linzApiKey.isBlank()) "LINZ Key" else "Key Saved")
            }
        }

        AnimatedVisibility(visible = state.showLinzKeyEditor) {
            JournalCard(accentColor = botanical.marigoldAccent) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "LINZ Aerial Basemap API Key (Optional)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Free for New Zealand properties at basemaps.linz.govt.nz (zoom 20 ultra-crisp aerials).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = linzDraftKey,
                        onValueChange = { linzDraftKey = it },
                        placeholder = { Text("Paste your LINZ API key") },
                        singleLine = true,
                        visualTransformation = if (showLinzKeyText) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Password,
                        ),
                        trailingIcon = {
                            IconButton(onClick = { showLinzKeyText = !showLinzKeyText }) {
                                Icon(
                                    imageVector = if (showLinzKeyText) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = if (showLinzKeyText) {
                                        "Hide LINZ API key"
                                    } else {
                                        "Show LINZ API key"
                                    },
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onToggleLinzKeyEditor) {
                            Text("Close")
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(onClick = { onSaveLinzApiKey(linzDraftKey) }) {
                            Text("Save Key")
                        }
                    }
                }
            }
        }

        if (state.isSearchingAddress || state.isFetchingTiles || state.isCommittingCrop) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (!state.errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        // Address candidates
        if (state.searchResults.isNotEmpty() && stitched == null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select a match",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.searchResults.forEach { result ->
                    JournalCard(
                        onClick = { onSelectSearchResult(result) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Place,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = result.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${result.source} · ${String.format(Locale.US, "%.5f, %.5f", result.latitude, result.longitude)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pan & Zoom Framing Preview Box
        if (stitched != null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Pinch & drag to frame your property",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "${stitched.providerUsed.displayName.substringBefore(' ')} · z${stitched.zoomUsed}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                if (!stitched.fallbackNote.isNullOrBlank()) {
                    Text(
                        text = stitched.fallbackNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val imageBitmap = remember(stitched.bitmap) { stitched.bitmap.asImageBitmap() }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .clipToBounds()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .onSizeChanged { viewportSize = it }
                        .pointerInput(stitched, viewportSize) {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                if (viewportSize.width == 0 || viewportSize.height == 0) return@detectTransformGestures
                                framingTransform = MapCoordinateTransform.applyGesture(
                                    current = framingTransform,
                                    zoomFactor = zoom,
                                    panDeltaX = pan.x,
                                    panDeltaY = pan.y,
                                    centroid = MapPoint(centroid.x, centroid.y),
                                    containerWidth = viewportSize.width.toFloat(),
                                    containerHeight = viewportSize.height.toFloat(),
                                    imageAspectRatio = bitmapAspect,
                                )
                            }
                        },
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "Fetched satellite aerial view",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = framingTransform.scale
                                scaleY = framingTransform.scale
                                translationX = framingTransform.panX
                                translationY = framingTransform.panY
                            },
                    )

                    // Framing crop guide overlay (dimmed margins + crisp corner reticles)
                    FramingCropOverlay(
                        insetFraction = FRAME_INSET_FRACTION,
                        accentColor = botanical.marigoldAccent,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Compact zoom controls in bottom-right of preview
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                if (viewportSize.width > 0 && viewportSize.height > 0) {
                                    framingTransform = MapCoordinateTransform.applyGesture(
                                        current = framingTransform,
                                        zoomFactor = 0.8f,
                                        panDeltaX = 0f,
                                        panDeltaY = 0f,
                                        centroid = MapPoint(viewportSize.width / 2f, viewportSize.height / 2f),
                                        containerWidth = viewportSize.width.toFloat(),
                                        containerHeight = viewportSize.height.toFloat(),
                                        imageAspectRatio = bitmapAspect,
                                    )
                                }
                            },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                        }
                        FilledTonalIconButton(
                            onClick = {
                                if (viewportSize.width > 0 && viewportSize.height > 0) {
                                    framingTransform = MapCoordinateTransform.applyGesture(
                                        current = framingTransform,
                                        zoomFactor = 1.25f,
                                        panDeltaX = 0f,
                                        panDeltaY = 0f,
                                        centroid = MapPoint(viewportSize.width / 2f, viewportSize.height / 2f),
                                        containerWidth = viewportSize.width.toFloat(),
                                        containerHeight = viewportSize.height.toFloat(),
                                        imageAspectRatio = bitmapAspect,
                                    )
                                }
                            },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                        }
                        FilledTonalIconButton(
                            onClick = { framingTransform = MapViewportTransform(scale = 1.6f) },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Reset framing", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Button(
                    onClick = {
                        val cropRect = TileMath.computeFramedCropRect(
                            bitmapWidth = stitched.bitmap.width,
                            bitmapHeight = stitched.bitmap.height,
                            viewportWidth = viewportSize.width.toFloat(),
                            viewportHeight = viewportSize.height.toFloat(),
                            transform = framingTransform,
                            frameInsetFraction = FRAME_INSET_FRACTION,
                        )
                        onConfirmFramedCrop(cropRect)
                    },
                    enabled = !state.isCommittingCrop && !state.isFetchingTiles,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 14.dp),
                ) {
                    if (state.isCommittingCrop) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.isCommittingCrop) {
                            "Saving & Cartoonizing..."
                        } else {
                            "Use This View & Generate Cartoon Map"
                        },
                    )
                }
            }
        }

        HorizontalDivider(color = botanical.inkBorder)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Prefer your own screenshot?",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onImportFromGalleryClick) {
                Text("Import from Gallery")
            }
        }
    }
}

@Composable
private fun FramingCropOverlay(
    insetFraction: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val left = size.width * insetFraction
        val top = size.height * insetFraction
        val boxW = size.width * (1f - 2f * insetFraction)
        val boxH = size.height * (1f - 2f * insetFraction)
        val right = left + boxW
        val bottom = top + boxH

        val scrim = Color.Black.copy(alpha = 0.42f)
        // Four darkened outer margin bands
        drawRect(scrim, topLeft = Offset.Zero, size = Size(size.width, top))
        drawRect(scrim, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
        drawRect(scrim, topLeft = Offset(0f, top), size = Size(left, boxH))
        drawRect(scrim, topLeft = Offset(right, top), size = Size(size.width - right, boxH))

        // Crisp dashed crop border
        drawRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            style = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
            ),
        )

        // Corner L-brackets
        val bracketLen = 22.dp.toPx()
        val bracketStroke = 3.5.dp.toPx()
        // Top-left
        drawLine(accentColor, Offset(left, top), Offset(left + bracketLen, top), bracketStroke)
        drawLine(accentColor, Offset(left, top), Offset(left, top + bracketLen), bracketStroke)
        // Top-right
        drawLine(accentColor, Offset(right, top), Offset(right - bracketLen, top), bracketStroke)
        drawLine(accentColor, Offset(right, top), Offset(right, top + bracketLen), bracketStroke)
        // Bottom-left
        drawLine(accentColor, Offset(left, bottom), Offset(left + bracketLen, bottom), bracketStroke)
        drawLine(accentColor, Offset(left, bottom), Offset(left, bottom - bracketLen), bracketStroke)
        // Bottom-right
        drawLine(accentColor, Offset(right, bottom), Offset(right - bracketLen, bottom), bracketStroke)
        drawLine(accentColor, Offset(right, bottom), Offset(right, bottom - bracketLen), bracketStroke)

        // Subtle center target dot
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawCircle(color = accentColor.copy(alpha = 0.9f), radius = 4.dp.toPx(), center = Offset(cx, cy))
        drawCircle(
            color = Color.White,
            radius = 7.dp.toPx(),
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx()),
        )
    }
}

@Preview(showBackground = true, name = "AerialFinder Search Light")
@Composable
private fun AerialFinderSearchLightPreview() {
    GardenControlTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AerialFinderSheetContent(
                state = AerialFinderUiState(
                    isOpen = true,
                    query = "Christchurch Botanic Gardens",
                    searchResults = listOf(
                        GeoLocationResult(
                            displayName = "Christchurch Botanic Gardens, Rolleston Avenue, Christchurch",
                            latitude = -43.5304,
                            longitude = 172.6203,
                            source = "OpenStreetMap",
                        ),
                    ),
                ),
                propertyName = "Home",
                onQueryChange = {},
                onSearchAddress = {},
                onUseMyLocationClick = {},
                onSelectSearchResult = {},
                onSelectProvider = {},
                onToggleLinzKeyEditor = {},
                onSaveLinzApiKey = {},
                onConfirmFramedCrop = {},
                onImportFromGalleryClick = {},
                onDismiss = {},
            )
        }
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "AerialFinder Dark",
)
@Composable
private fun AerialFinderDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AerialFinderSheetContent(
                state = AerialFinderUiState(
                    isOpen = true,
                    query = "12 Cashmere Rd, Christchurch",
                    showLinzKeyEditor = true,
                ),
                propertyName = "Cashmere Rental",
                onQueryChange = {},
                onSearchAddress = {},
                onUseMyLocationClick = {},
                onSelectSearchResult = {},
                onSelectProvider = {},
                onToggleLinzKeyEditor = {},
                onSaveLinzApiKey = {},
                onConfirmFramedCrop = {},
                onImportFromGalleryClick = {},
                onDismiss = {},
            )
        }
    }
}
