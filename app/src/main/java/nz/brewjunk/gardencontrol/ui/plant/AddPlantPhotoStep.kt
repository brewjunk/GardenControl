package nz.brewjunk.gardencontrol.ui.plant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import nz.brewjunk.gardencontrol.ui.components.BotanicalEmptyState
import nz.brewjunk.gardencontrol.ui.components.BotanicalIllustration
import nz.brewjunk.gardencontrol.ui.components.JournalCard
import nz.brewjunk.gardencontrol.ui.theme.LocalBotanicalColors
import java.io.File

@Composable
internal fun PhotoCaptureStep(
  photoPath: String?,
  isSavingPhoto: Boolean,
  availableShedCount: Int,
  onTakePhotoClick: () -> Unit,
  onPickPhotoClick: () -> Unit,
  onContinueClick: () -> Unit,
  onSkipPhotoClick: () -> Unit,
) {
  val botanical = LocalBotanicalColors.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .navigationBarsPadding()
      .padding(horizontal = 20.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      JournalCard(
        accentColor = MaterialTheme.colorScheme.primary,
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Snap or pick a plant photo",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = if (availableShedCount > 0) {
              "Gemini 4 Neon will identify the plant, check visible health, and build a budget-first care plan prioritizing your $availableShedCount available shed supplies."
            } else {
              "Gemini 4 Neon will identify the plant, check visible health, and build a seasonal care plan tailored to your property."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      JournalCard(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
      ) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          when {
            isSavingPhoto -> {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                CircularProgressIndicator()
                Text(
                  text = "Preparing plant photo...",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            !photoPath.isNullOrBlank() -> {
              AsyncImage(
                model = File(photoPath),
                contentDescription = "Selected plant photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = botanical.floatingPillSurface,
                border = BorderStroke(1.dp, botanical.inkBorder),
                modifier = Modifier
                  .align(Alignment.BottomStart)
                  .padding(12.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = "Photo ready",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }

            else -> {
              BotanicalEmptyState(
                illustration = BotanicalIllustration.BOTANICAL_SPRIG,
                title = "No photo yet",
                subtitle = "Capture leaves, blooms, or fruit in natural light for the most accurate identification.",
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        FilledTonalButton(
          onClick = onTakePhotoClick,
          enabled = !isSavingPhoto,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.PhotoCamera,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (photoPath == null) "Take Photo" else "Retake")
        }

        OutlinedButton(
          onClick = onPickPhotoClick,
          enabled = !isSavingPhoto,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.PhotoLibrary,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (photoPath == null) "Photo Picker" else "Choose Other")
        }
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Button(
        onClick = onContinueClick,
        enabled = !photoPath.isNullOrBlank() && !isSavingPhoto,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("Next: Pin on Map")
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
      }

      if (photoPath.isNullOrBlank()) {
        TextButton(
          onClick = onSkipPhotoClick,
          enabled = !isSavingPhoto,
          modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
          Text("Skip photo & enter manually")
        }
      }
    }
  }
}

