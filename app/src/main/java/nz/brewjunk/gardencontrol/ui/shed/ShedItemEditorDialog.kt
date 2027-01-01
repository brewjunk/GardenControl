package nz.brewjunk.gardencontrol.ui.shed

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus
import nz.brewjunk.gardencontrol.ui.components.InlineErrorBanner
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors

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
          InlineErrorBanner(
            message = state.scanError,
            onDismiss = onDismissScanError,
            onRetry = onRetryScan.takeIf { state.photoPath != null },
          )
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

@Preview(showBackground = true, name = "Shed Item Editor Dialog")
@Composable
private fun ShedItemEditorDialogPreview() {
  GardenControlTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      ShedItemEditorDialog(
        state = ShedItemEditorState(
          name = "Citrus Food",
          brand = "Yates",
          category = ShedCategory.FERTILIZER,
          activeIngredientsOrNpk = "NPK 9-2-6",
          usageNotes = "Apply in spring and summer around the drip line.",
          stockStatus = StockStatus.IN_STOCK,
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
        onDelete = {},
      )
    }
  }
}
