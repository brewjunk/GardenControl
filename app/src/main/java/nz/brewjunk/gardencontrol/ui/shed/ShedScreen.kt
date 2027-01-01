package nz.brewjunk.gardencontrol.ui.shed

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Grass
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus
import nz.brewjunk.gardencontrol.di.AppContainer
import nz.brewjunk.gardencontrol.ui.components.BotanicalEmptyState
import nz.brewjunk.gardencontrol.ui.components.BotanicalIllustration
import nz.brewjunk.gardencontrol.ui.components.JournalCard
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors
import java.io.File
import java.util.UUID

@Composable
fun ShedScreen(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
) {
    val viewModel: ShedViewModel = viewModel(factory = ShedViewModel.factory(appContainer))
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var showPhotoSourceDialog by rememberSaveable { mutableStateOf(false) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.scanLabelFromUri(uri)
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
            viewModel.scanLabelFromUri(uri, tempCacheFilePath = tempPath)
        } else if (tempPath != null) {
            File(tempPath).delete()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.dismissError()
        }
    }

    ShedScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onSelectCategory = viewModel::selectCategory,
        onCycleStockStatus = viewModel::cycleStockStatus,
        onAddClick = viewModel::openAddDialog,
        onEditClick = viewModel::openEditDialog,
        onDeleteClick = viewModel::requestDelete,
        onScanLabelClick = { showPhotoSourceDialog = true },
        modifier = modifier,
    )

    if (showPhotoSourceDialog) {
        PhotoSourceDialog(
            onDismiss = { showPhotoSourceDialog = false },
            onTakePhoto = {
                showPhotoSourceDialog = false
                val (uri, file) = createTempCameraUri(context)
                pendingCameraUriString = uri.toString()
                pendingCameraFilePath = file.absolutePath
                cameraLauncher.launch(uri)
            },
            onPickGallery = {
                showPhotoSourceDialog = false
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
        )
    }

    val editor = uiState.editor
    if (editor != null) {
        ShedItemEditorDialog(
            state = editor,
            onDismiss = viewModel::dismissEditor,
            onNameChange = viewModel::updateName,
            onBrandChange = viewModel::updateBrand,
            onCategoryChange = viewModel::updateCategory,
            onActiveIngredientsChange = viewModel::updateActiveIngredients,
            onUsageNotesChange = viewModel::updateUsageNotes,
            onStockStatusChange = viewModel::updateStockStatus,
            onScanLabelClick = { showPhotoSourceDialog = true },
            onRetryScan = viewModel::retryScan,
            onDismissScanError = viewModel::dismissScanError,
            onSave = viewModel::saveEditorItem,
            onDelete = if (editor.isEditing) {
                {
                    val entity = editor.toEntity()
                    viewModel.dismissEditor()
                    viewModel.requestDelete(entity)
                }
            } else {
                null
            },
        )
    }

    val pendingDelete = uiState.itemPendingDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text("Delete shed item?") },
            text = {
                Text("Remove \"${pendingDelete.name}\" from your global shed inventory?")
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) {
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDelete) {
                    Text("Cancel")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShedScreenContent(
    uiState: ShedUiState,
    snackbarHostState: SnackbarHostState,
    onSelectCategory: (ShedCategory?) -> Unit,
    onCycleStockStatus: (ShedItemEntity) -> Unit,
    onAddClick: () -> Unit,
    onEditClick: (ShedItemEntity) -> Unit,
    onDeleteClick: (ShedItemEntity) -> Unit,
    onScanLabelClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Shed Inventory",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
                actions = {
                    FilledTonalButton(
                        onClick = onScanLabelClick,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scan Label")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add shed item",
                )
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 84.dp),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            CategoryFilterRow(
                selectedCategory = uiState.selectedCategory,
                onSelectCategory = onSelectCategory,
            )

            if (uiState.groupedItems.isEmpty()) {
                ShedEmptyState(
                    hasAnyItems = uiState.allItemCount > 0,
                    selectedCategory = uiState.selectedCategory,
                    onScanLabelClick = onScanLabelClick,
                    onAddClick = onAddClick,
                    onClearFilter = { onSelectCategory(null) },
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 180.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    uiState.groupedItems.forEach { (category, items) ->
                        item(key = "header_${category.name}") {
                            CategorySectionHeader(
                                category = category,
                                count = items.size,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                            )
                        }
                        items(
                            items = items,
                            key = { "item_${it.id}" },
                        ) { item ->
                            ShedItemCard(
                                item = item,
                                onToggleStock = { onCycleStockStatus(item) },
                                onEdit = { onEditClick(item) },
                                onDelete = { onDeleteClick(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    selectedCategory: ShedCategory?,
    onSelectCategory: (ShedCategory?) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all") {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("All") },
            )
        }
        items(
            items = ShedCategory.entries,
            key = { it.name },
        ) { category ->
            FilterChip(
                selected = selectedCategory == category,
                onClick = {
                    onSelectCategory(if (selectedCategory == category) null else category)
                },
                label = { Text(category.displayLabel()) },
            )
        }
    }
}

@Composable
private fun CategorySectionHeader(
    category: ShedCategory,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = category.icon(),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = category.displayLabel(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun ShedItemCard(
    item: ShedItemEntity,
    onToggleStock: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val botanical = LocalBotanicalColors.current
    val accent = when (item.category) {
        ShedCategory.FERTILIZER -> MaterialTheme.colorScheme.primary
        ShedCategory.SPRAY_PEST -> botanical.terracottaAccent
        ShedCategory.SOIL_MULCH -> botanical.marigoldAccent
        ShedCategory.TOOL -> MaterialTheme.colorScheme.secondary
        ShedCategory.OTHER -> botanical.inkBorder
    }

    JournalCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onEdit,
        accentColor = accent,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            ShedItemThumbnail(
                photoPath = item.photoPath,
                category = item.category,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val brand = item.brand
                        if (!brand.isNullOrBlank()) {
                            Text(
                                text = brand,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete ${item.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                val active = item.activeIngredientsOrNpk
                if (!active.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = active,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                if (item.usageNotes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.usageNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                StockStatusChip(
                    status = item.stockStatus,
                    onClick = onToggleStock,
                )
            }
        }
    }
}

@Composable
private fun ShedItemThumbnail(
    photoPath: String?,
    category: ShedCategory,
    sizeDp: Int = 56,
) {
    val shape = RoundedCornerShape(12.dp)
    if (!photoPath.isNullOrBlank()) {
        AsyncImage(
            model = File(photoPath),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(shape),
        )
    } else {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(sizeDp.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = category.icon(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size((sizeDp / 2).dp),
                )
            }
        }
    }
}

@Composable
private fun StockStatusChip(
    status: StockStatus,
    onClick: () -> Unit,
) {
    val targetContainer = when (status) {
        StockStatus.IN_STOCK -> MaterialTheme.colorScheme.primaryContainer
        StockStatus.LOW -> MaterialTheme.colorScheme.tertiaryContainer
        StockStatus.EMPTY -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val targetContent = when (status) {
        StockStatus.IN_STOCK -> MaterialTheme.colorScheme.onPrimaryContainer
        StockStatus.LOW -> MaterialTheme.colorScheme.onTertiaryContainer
        StockStatus.EMPTY -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val containerColor by animateColorAsState(targetContainer, label = "stockChipContainer")
    val contentColor by animateColorAsState(targetContent, label = "stockChipContent")

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
    ) {
        Text(
            text = status.displayLabel(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun ShedEmptyState(
    hasAnyItems: Boolean,
    selectedCategory: ShedCategory?,
    onScanLabelClick: () -> Unit,
    onAddClick: () -> Unit,
    onClearFilter: () -> Unit,
) {
    val isFilteredEmpty = hasAnyItems && selectedCategory != null
    BotanicalEmptyState(
        illustration = BotanicalIllustration.GARDEN_TOOLS,
        title = if (isFilteredEmpty) {
            "No ${selectedCategory!!.displayLabel()} items yet"
        } else {
            "Your garden shed is empty"
        },
        subtitle = if (isFilteredEmpty) {
            "Add supplies to this category or view everything in your shed."
        } else {
            "Scan or add fertilizers, sprays, mulch, and tools you already own so AI care plans prioritize what's on hand."
        },
        primaryAction = {
            if (isFilteredEmpty) {
                Button(onClick = onClearFilter) {
                    Text("Show All Items")
                }
            } else {
                Button(onClick = onScanLabelClick) {
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan Label with AI")
                }
            }
        },
        secondaryAction = {
            if (isFilteredEmpty) {
                OutlinedButton(onClick = onAddClick) {
                    Text("Add ${selectedCategory!!.displayLabel()}")
                }
            } else {
                OutlinedButton(onClick = onAddClick) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add Manually")
                }
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(bottom = 88.dp),
    )
}

@Composable
private fun PhotoSourceDialog(
    onDismiss: () -> Unit,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scan product label") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Snap or pick a clear photo of the bag, bottle, or tool to pre-fill item details.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = onTakePhoto,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Take Photo")
                }
                OutlinedButton(
                    onClick = onPickGallery,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Choose from Gallery")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShedItemEditorDialog(
    state: ShedItemEditorState,
    onDismiss: () -> Unit,
    onNameChange: (String) -> Unit,
    onBrandChange: (String) -> Unit,
    onCategoryChange: (ShedCategory) -> Unit,
    onActiveIngredientsChange: (String) -> Unit,
    onUsageNotesChange: (String) -> Unit,
    onStockStatusChange: (StockStatus) -> Unit,
    onScanLabelClick: () -> Unit,
    onRetryScan: () -> Unit,
    onDismissScanError: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .imePadding(),
            shape = RoundedCornerShape(24.dp),
            color = LocalBotanicalColors.current.paperCard,
            border = BorderStroke(1.dp, LocalBotanicalColors.current.inkBorder),
            tonalElevation = 4.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (state.isEditing) "Edit Shed Item" else "Add Shed Item",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    FilledTonalButton(
                        onClick = onScanLabelClick,
                        enabled = !state.isScanning && !state.isSaving,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (state.photoPath != null) "Rescan" else "Scan")
                    }
                }

                if (state.photoPath != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ShedItemThumbnail(
                            photoPath = state.photoPath,
                            category = state.category,
                            sizeDp = 64,
                        )
                        Text(
                            text = if (state.isScanning) {
                                "Reading product label with AI..."
                            } else {
                                "Photo attached to this shed item."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (state.isScanning) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Extracting name, brand, category, and usage notes...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                if (state.scanError != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = state.scanError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (state.photoPath != null) {
                                    TextButton(
                                        onClick = onRetryScan,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Retry")
                                    }
                                }
                                TextButton(
                                    onClick = onDismissScanError,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = { Text("Product or tool name *") },
                    isError = state.nameError != null,
                    supportingText = state.nameError?.let { error -> { Text(error) } },
                    singleLine = true,
                    enabled = !state.isScanning,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.brand,
                    onValueChange = onBrandChange,
                    label = { Text("Brand (optional)") },
                    singleLine = true,
                    enabled = !state.isScanning,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ShedCategory.entries.forEach { category ->
                            FilterChip(
                                selected = state.category == category,
                                onClick = { onCategoryChange(category) },
                                enabled = !state.isScanning,
                                label = { Text(category.displayLabel()) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.activeIngredientsOrNpk,
                    onValueChange = onActiveIngredientsChange,
                    label = { Text("Active ingredients / NPK (optional)") },
                    singleLine = true,
                    enabled = !state.isScanning,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.usageNotes,
                    onValueChange = onUsageNotesChange,
                    label = { Text("Usage notes") },
                    enabled = !state.isScanning,
                    minLines = 2,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Stock status",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StockStatus.entries.forEach { status ->
                            FilterChip(
                                selected = state.stockStatus == status,
                                onClick = { onStockStatusChange(status) },
                                enabled = !state.isScanning,
                                label = { Text(status.displayLabel()) },
                            )
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onDelete != null) {
                        TextButton(
                            onClick = onDelete,
                            enabled = !state.isSaving && !state.isScanning,
                        ) {
                            Text(
                                text = "Delete",
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = onDismiss,
                            enabled = !state.isSaving,
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = onSave,
                            enabled = !state.isSaving && !state.isScanning,
                        ) {
                            if (state.isSaving) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Text(if (state.isEditing) "Save" else "Add")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun ShedCategory.icon(): ImageVector = when (this) {
    ShedCategory.FERTILIZER -> Icons.Outlined.Science
    ShedCategory.SPRAY_PEST -> Icons.Outlined.BugReport
    ShedCategory.SOIL_MULCH -> Icons.Outlined.Grass
    ShedCategory.TOOL -> Icons.Outlined.Handyman
    ShedCategory.OTHER -> Icons.Outlined.Category
}

private fun createTempCameraUri(context: Context): Pair<Uri, File> {
    val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
    val photoFile = File(cameraDir, "shed_scan_${UUID.randomUUID()}.jpg")
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        photoFile,
    )
    return uri to photoFile
}

private val previewItems = listOf(
    ShedItemEntity(
        id = 1,
        name = "Nitrophoska Extra",
        brand = "Yates",
        category = ShedCategory.FERTILIZER,
        activeIngredientsOrNpk = "NPK 12-5-14 + Trace",
        usageNotes = "Scatter 35g/m2 around fruit trees in spring and water in well.",
        stockStatus = StockStatus.IN_STOCK,
    ),
    ShedItemEntity(
        id = 2,
        name = "Copper Oxychloride",
        brand = "Kiwicare",
        category = ShedCategory.SPRAY_PEST,
        activeIngredientsOrNpk = "500g/kg copper oxychloride",
        usageNotes = "Spray stone fruit before bud burst to prevent leaf curl.",
        stockStatus = StockStatus.LOW,
    ),
    ShedItemEntity(
        id = 3,
        name = "Bypass Secateurs",
        brand = "Fiskars",
        category = ShedCategory.TOOL,
        usageNotes = "Wipe blades with methylated spirits between rose bushes.",
        stockStatus = StockStatus.IN_STOCK,
    ),
    ShedItemEntity(
        id = 4,
        name = "Pea Straw Mulch",
        category = ShedCategory.SOIL_MULCH,
        usageNotes = "Apply 5-7cm deep around veggies, keeping clear of stems.",
        stockStatus = StockStatus.EMPTY,
    ),
)

@Preview(showBackground = true, name = "Shed Populated Light")
@Composable
private fun ShedScreenPopulatedLightPreview() {
    GardenControlTheme(darkTheme = false) {
        ShedScreenContent(
            uiState = ShedUiState(
                allItemCount = previewItems.size,
                groupedItems = groupShedItems(previewItems, selectedCategory = null),
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onSelectCategory = {},
            onCycleStockStatus = {},
            onAddClick = {},
            onEditClick = {},
            onDeleteClick = {},
            onScanLabelClick = {},
        )
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "Shed Populated Dark",
)
@Composable
private fun ShedScreenPopulatedDarkPreview() {
    GardenControlTheme(darkTheme = true) {
        ShedScreenContent(
            uiState = ShedUiState(
                allItemCount = previewItems.size,
                groupedItems = groupShedItems(previewItems, selectedCategory = null),
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onSelectCategory = {},
            onCycleStockStatus = {},
            onAddClick = {},
            onEditClick = {},
            onDeleteClick = {},
            onScanLabelClick = {},
        )
    }
}

@Preview(showBackground = true, name = "Shed Empty")
@Composable
private fun ShedScreenEmptyPreview() {
    GardenControlTheme(darkTheme = false) {
        ShedScreenContent(
            uiState = ShedUiState(allItemCount = 0, groupedItems = emptyMap()),
            snackbarHostState = remember { SnackbarHostState() },
            onSelectCategory = {},
            onCycleStockStatus = {},
            onAddClick = {},
            onEditClick = {},
            onDeleteClick = {},
            onScanLabelClick = {},
        )
    }
}

@Preview(showBackground = true, name = "Shed Editor Scan Error")
@Composable
private fun ShedEditorErrorPreview() {
    GardenControlTheme(darkTheme = false) {
        ShedItemEditorDialog(
            state = ShedItemEditorState(
                name = "Seaweed Tonic",
                category = ShedCategory.FERTILIZER,
                scanError = "Couldn't read that label. You can retry or enter details manually.",
            ),
            onDismiss = {},
            onNameChange = {},
            onBrandChange = {},
            onCategoryChange = {},
            onActiveIngredientsChange = {},
            onUsageNotesChange = {},
            onStockStatusChange = {},
            onScanLabelClick = {},
            onRetryScan = {},
            onDismissScanError = {},
            onSave = {},
            onDelete = null,
        )
    }
}
