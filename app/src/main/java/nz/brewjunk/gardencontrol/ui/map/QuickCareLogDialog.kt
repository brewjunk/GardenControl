package nz.brewjunk.gardencontrol.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nz.brewjunk.gardencontrol.data.local.ShedItemEntity
import nz.brewjunk.gardencontrol.data.model.ShedCategory
import nz.brewjunk.gardencontrol.data.model.StockStatus
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme

internal enum class QuickLogDialogMode { NOTE, HARVEST }

@Composable
internal fun QuickCareLogDialog(
  mode: QuickLogDialogMode,
  shedItems: List<ShedItemEntity>,
  onDismiss: () -> Unit,
  onSave: (notes: String, harvestYield: String?, shedItemId: Long?) -> Unit,
) {
  var notes by remember { mutableStateOf("") }
  var harvestYield by remember { mutableStateOf("") }
  var selectedShedItemId by remember { mutableStateOf<Long?>(null) }
  val availableShedItems = remember(shedItems) {
    shedItems.filter { it.stockStatus != StockStatus.EMPTY }
  }
  val canSave = if (mode == QuickLogDialogMode.HARVEST) {
    harvestYield.trim().isNotEmpty() || notes.trim().isNotEmpty()
  } else {
    notes.trim().isNotEmpty()
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(if (mode == QuickLogDialogMode.HARVEST) "Log Harvest" else "Add Care Note")
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (mode == QuickLogDialogMode.HARVEST) {
          OutlinedTextField(
            value = harvestYield,
            onValueChange = { harvestYield = it },
            label = { Text("Yield (optional)") },
            placeholder = { Text("e.g., 12 ripe lemons, 450g") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = {
            Text(if (mode == QuickLogDialogMode.HARVEST) "Notes" else "Observation or action")
          },
          placeholder = {
            Text(
              if (mode == QuickLogDialogMode.HARVEST) {
                "Sweet flavour, plenty of flowers left..."
              } else {
                "Pinched back shoots, soil felt damp..."
              },
            )
          },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth(),
        )
        if (mode == QuickLogDialogMode.NOTE && availableShedItems.isNotEmpty()) {
          Text(
            text = "Shed item used (optional)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(availableShedItems, key = { it.id }) { item ->
              FilterChip(
                selected = selectedShedItemId == item.id,
                onClick = {
                  selectedShedItemId = if (selectedShedItemId == item.id) null else item.id
                },
                label = { Text(item.name, maxLines = 1) },
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            notes,
            harvestYield.takeIf { mode == QuickLogDialogMode.HARVEST && it.isNotBlank() },
            if (mode == QuickLogDialogMode.NOTE) selectedShedItemId else null,
          )
        },
        enabled = canSave,
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Preview(showBackground = true, name = "Quick Care Log Dialog")
@Composable
private fun QuickCareLogDialogPreview() {
  GardenControlTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      QuickCareLogDialog(
        mode = QuickLogDialogMode.NOTE,
        shedItems = listOf(
          ShedItemEntity(
            id = 1L,
            name = "Seaweed Tonic",
            brand = "Yates",
            category = ShedCategory.FERTILIZER,
            stockStatus = StockStatus.IN_STOCK,
          ),
        ),
        onDismiss = {},
        onSave = { _, _, _ -> },
      )
    }
  }
}
