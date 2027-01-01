package nz.brewjunk.gardencontrol.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import nz.brewjunk.gardencontrol.data.local.LocalImageStore
import nz.brewjunk.gardencontrol.domain.SecurityUtils
import java.io.File
import java.util.UUID

/**
 * Holds callbacks to trigger camera capture or gallery image picking for a Compose screen.
 */
class PhotoCaptureLaunchers internal constructor(
    private val onLaunchCamera: () -> Unit,
    private val onLaunchGallery: () -> Unit,
) {
    fun launchCamera() = onLaunchCamera()
    fun launchGallery() = onLaunchGallery()
}

/**
 * Remembers camera (`TakePicture`) and gallery (`PickVisualMedia`) launchers with
 * `rememberSaveable` pending camera URI/path state and automatic temp-file cleanup on cancellation.
 *
 * For gallery picks, [onImageSelected] receives `tempCacheFilePath = null`.
 */
@Composable
fun rememberPhotoCaptureLaunchers(
    filePrefix: String,
    onImageSelected: (uri: Uri, tempCacheFilePath: String?) -> Unit,
): PhotoCaptureLaunchers {
    val context = LocalContext.current
    val currentOnImageSelected by rememberUpdatedState(onImageSelected)
    val currentFilePrefix by rememberUpdatedState(filePrefix)

    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            currentOnImageSelected(uri, null)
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
            currentOnImageSelected(uri, tempPath)
        } else if (tempPath != null) {
            deleteTempCameraFileIfConfined(context, tempPath)
        }
    }

    return remember(context, galleryLauncher, cameraLauncher) {
        PhotoCaptureLaunchers(
            onLaunchCamera = {
                val (uri, file) = createTempCameraUri(context, currentFilePrefix)
                pendingCameraUriString = uri.toString()
                pendingCameraFilePath = file.absolutePath
                cameraLauncher.launch(uri)
            },
            onLaunchGallery = {
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
        )
    }
}

private fun deleteTempCameraFileIfConfined(context: Context, absolutePath: String) {
    val cameraDir = File(context.cacheDir, LocalImageStore.CAMERA_CACHE_DIR)
    val target = File(absolutePath)
    runCatching {
        if (target.exists() && target.canonicalPath.startsWith(cameraDir.canonicalPath + File.separator)) {
            target.delete()
        }
    }
}

private fun createTempCameraUri(context: Context, filePrefix: String): Pair<Uri, File> {
    val safePrefix = SecurityUtils.sanitizeFilePrefix(filePrefix, "photo")
    val cameraDir = File(context.cacheDir, LocalImageStore.CAMERA_CACHE_DIR).apply { mkdirs() }
    val photoFile = File(cameraDir, "${safePrefix}_${UUID.randomUUID()}.jpg")
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        photoFile,
    )
    return uri to photoFile
}
