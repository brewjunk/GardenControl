package nz.brewjunk.gardencontrol.ui.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nz.brewjunk.gardencontrol.data.local.PlantEntity
import nz.brewjunk.gardencontrol.data.local.PlantWithDueCount
import nz.brewjunk.gardencontrol.data.local.PropertyEntity
import nz.brewjunk.gardencontrol.data.model.CanopySize
import nz.brewjunk.gardencontrol.data.model.PlantArchetype
import nz.brewjunk.gardencontrol.data.model.PropertyType
import nz.brewjunk.gardencontrol.domain.TaskScheduleCalculator
import nz.brewjunk.gardencontrol.ui.components.JournalCard
import nz.brewjunk.gardencontrol.ui.theme.GardenControlTheme
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors
import java.time.LocalDate

@Composable
internal fun FloatingPropertySwitcherPill(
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
internal fun SeasonCompassBadge(
  hemisphere: String?,
  modifier: Modifier = Modifier,
) {
  val botanical = LocalBotanicalColors.current
  val seasonLabel = remember(hemisphere) {
    TaskScheduleCalculator.seasonForMonth(
      hemisphere = hemisphere,
      month = LocalDate.now().monthValue
    )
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

@Composable
internal fun FloatingMapActionPill(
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
internal fun SelectedPlantPreviewBar(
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

@Preview(showBackground = true, name = "Map Overlays")
@Composable
private fun MapOverlaysPreview() {
  val sampleProperty = PropertyEntity(
    id = 1L,
    name = "Home Garden",
    propertyType = PropertyType.HOME,
    climateZone = "Temperate",
    hemisphere = "SOUTHERN",
  )
  val samplePlant = PlantWithDueCount(
    plant = PlantEntity(
      id = 1L,
      propertyId = 1L,
      commonName = "Meyer Lemon",
      nickname = "Back Deck Lemon",
      archetype = PlantArchetype.FRUIT_TREE,
      primaryColorHex = "#388E3C",
      accentColorHex = "#FFB300",
      canopySize = CanopySize.MEDIUM,
      mapX = 0.42f,
      mapY = 0.56f,
    ),
    ownerDueTaskCount = 2,
    primaryPhotoPath = null,
  )
  GardenControlTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FloatingPropertySwitcherPill(
            properties = listOf(sampleProperty),
            activeProperty = sampleProperty,
            onSelectProperty = {},
            onEditProperty = {},
            onAddProperty = {},
          )
          SeasonCompassBadge(hemisphere = "SOUTHERN")
        }
        FloatingMapActionPill(
          hasCartoon = true,
          hasSatellite = true,
          isBusy = false,
          onFindSatelliteClick = {},
          onGenerateCartoonMapClick = {},
        )
        SelectedPlantPreviewBar(
          plant = samplePlant,
          onDismiss = {},
        )
      }
    }
  }
}
