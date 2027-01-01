package nz.brewjunk.gardencontrol.data.local

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nz.brewjunk.gardencontrol.data.ai.AiConfig
import nz.brewjunk.gardencontrol.domain.SecurityUtils
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

enum class ImageBucket(val folderName: String, val maxDimensionPx: Int) {
    MAPS("maps", AiConfig.MAX_MAP_DIMENSION_PX),
    PLANTS("plants", AiConfig.MAX_PHOTO_DIMENSION_PX),
    SHED("shed", AiConfig.MAX_PHOTO_DIMENSION_PX),
}

data class SavedImage(
    val absolutePath: String,
    val width: Int,
    val height: Int,
) {
    val aspectRatio: Float
        get() = if (height > 0) width.toFloat() / height.toFloat() else 1f
}

internal fun decodeSoftwareSrgbBounded(
    source: ImageDecoder.Source,
    maxWidth: Int,
    maxHeight: Int,
    maxPixels: Long = SecurityUtils.MAX_SOURCE_IMAGE_PIXELS,
    targetMaxDimensionPx: Int? = null,
    dimensionErrorMessage: String = "Image dimensions exceed safe decoding limits.",
): Bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    decoder.isMutableRequired = false
    decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
    val srcWidth = info.size.width
    val srcHeight = info.size.height
    if (!SecurityUtils.isValidImageDimensions(
            width = srcWidth,
            height = srcHeight,
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            maxPixels = maxPixels,
        )
    ) {
        throw IllegalArgumentException(dimensionErrorMessage)
    }
    if (targetMaxDimensionPx != null) {
        val safeMax = targetMaxDimensionPx.coerceAtLeast(1)
        val longestEdge = max(srcWidth, srcHeight)
        if (longestEdge > safeMax) {
            val scale = safeMax.toFloat() / longestEdge.toFloat()
            val targetWidth = (srcWidth * scale).roundToInt().coerceAtLeast(1)
            val targetHeight = (srcHeight * scale).roundToInt().coerceAtLeast(1)
            decoder.setTargetSize(targetWidth, targetHeight)
        }
    }
}

/**
 * Persists downscaled JPEG images inside app-private [Context.getFilesDir] subdirectories
 * (`maps/`, `plants/`, `shed/`) so stored paths never rely on transient picker/cache URIs.
 *
 * Uses Android's [ImageDecoder] (minSdk 31) with software allocation and sRGB target color space
 * so PNG, JPEG, WebP, HEIC, and wide-gamut screenshots decode reliably into software ARGB_8888
 * bitmaps with EXIF rotation applied automatically and zero stream reuse.
 */
class LocalImageStore(private val context: Context) {
    private val appFilesDir: File = context.filesDir

    suspend fun saveFromUri(
        uri: Uri,
        bucket: ImageBucket,
        prefix: String = bucket.folderName,
        maxDimensionPx: Int = bucket.maxDimensionPx,
        jpegQuality: Int = AiConfig.PHOTO_JPEG_QUALITY,
    ): SavedImage = withContext(Dispatchers.IO) {
        require(uri.scheme == ContentResolver.SCHEME_CONTENT) {
            "Unsupported image URI scheme."
        }
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val decoded = decodeSourceToSoftwareArgb8888(source, maxDimensionPx)
        try {
            writeBitmap(decoded, bucket, prefix, maxDimensionPx, jpegQuality)
        } finally {
            decoded.recycle()
        }
    }

    suspend fun saveBitmap(
        bitmap: Bitmap,
        bucket: ImageBucket,
        prefix: String = bucket.folderName,
        maxDimensionPx: Int = bucket.maxDimensionPx,
        jpegQuality: Int = AiConfig.PHOTO_JPEG_QUALITY,
    ): SavedImage = withContext(Dispatchers.IO) {
        writeBitmap(bitmap, bucket, prefix, maxDimensionPx, jpegQuality)
    }

    suspend fun loadBitmap(
        absolutePath: String,
        maxDimensionPx: Int = AiConfig.MAX_PHOTO_DIMENSION_PX,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(absolutePath)
        if (!isInsideAppFilesDir(file) || !file.exists()) return@withContext null
        val source = ImageDecoder.createSource(file)
        runCatching {
            decodeSourceToSoftwareArgb8888(source, maxDimensionPx)
        }.getOrNull()
    }

    fun deleteFile(absolutePath: String?): Boolean {
        if (absolutePath.isNullOrBlank()) return false
        val target = File(absolutePath)
        return if (isInsideAppFilesDir(target) && target.exists()) {
            target.delete()
        } else {
            false
        }
    }

    fun deleteFiles(paths: Iterable<String?>) {
        paths.forEach { deleteFile(it) }
    }

    /**
     * Deletes a single temporary camera capture file, strictly confined to `cacheDir/camera/`.
     */
    fun deleteTempCameraFile(absolutePath: String?): Boolean {
        if (absolutePath.isNullOrBlank()) return false
        val cameraDir = File(context.cacheDir, CAMERA_CACHE_DIR)
        val target = File(absolutePath)
        return runCatching {
            if (target.exists() && target.canonicalPath.startsWith(cameraDir.canonicalPath + File.separator)) {
                target.delete()
            } else {
                false
            }
        }.getOrDefault(false)
    }

    /**
     * Sweeps stale temporary camera capture files from `cacheDir/camera/` (older than [maxAgeMillis]).
     */
    fun sweepStaleCameraCache(maxAgeMillis: Long = DEFAULT_TEMP_CAMERA_MAX_AGE_MS): Int {
        val cameraDir = File(context.cacheDir, CAMERA_CACHE_DIR)
        if (!cameraDir.exists() || !cameraDir.isDirectory) return 0
        val cutoff = System.currentTimeMillis() - maxAgeMillis.coerceAtLeast(0L)
        var deleted = 0
        runCatching {
            cameraDir.listFiles()?.forEach { file ->
                if (file.isFile && file.lastModified() <= cutoff && file.delete()) {
                    deleted++
                }
            }
        }
        return deleted
    }

    private fun decodeSourceToSoftwareArgb8888(
        source: ImageDecoder.Source,
        maxDimensionPx: Int,
    ): Bitmap {
        val decoded = decodeSoftwareSrgbBounded(
            source = source,
            maxWidth = SecurityUtils.MAX_SOURCE_IMAGE_DIMENSION_PX,
            maxHeight = SecurityUtils.MAX_SOURCE_IMAGE_DIMENSION_PX,
            maxPixels = SecurityUtils.MAX_SOURCE_IMAGE_PIXELS,
            targetMaxDimensionPx = maxDimensionPx,
            dimensionErrorMessage = "Image dimensions exceed safe decoding limits.",
        )
        return ensureSoftwareArgb8888(decoded, recycleOriginalIfCopied = true)
    }

    private fun writeBitmap(
        source: Bitmap,
        bucket: ImageBucket,
        prefix: String,
        maxDimensionPx: Int,
        jpegQuality: Int,
    ): SavedImage {
        val softwareSource = ensureSoftwareArgb8888(source, recycleOriginalIfCopied = false)
        val scaled = downscaleIfNeeded(softwareSource, maxDimensionPx)
        val dir = File(appFilesDir, bucket.folderName).apply { mkdirs() }
        val safePrefix = SecurityUtils.sanitizeFilePrefix(prefix, bucket.folderName)
        val file = File(dir, "${safePrefix}_${UUID.randomUUID()}.jpg")
        try {
            FileOutputStream(file).use { out ->
                val compressed = scaled.compress(
                    Bitmap.CompressFormat.JPEG,
                    jpegQuality.coerceIn(50, 100),
                    out,
                )
                if (!compressed) {
                    error("Failed to compress bitmap to JPEG at ${file.absolutePath}")
                }
            }
            return SavedImage(
                absolutePath = file.absolutePath,
                width = scaled.width,
                height = scaled.height,
            )
        } finally {
            if (scaled !== softwareSource) scaled.recycle()
            if (softwareSource !== source) softwareSource.recycle()
        }
    }

    private fun ensureSoftwareArgb8888(
        bitmap: Bitmap,
        recycleOriginalIfCopied: Boolean,
    ): Bitmap {
        if (bitmap.config == Bitmap.Config.ARGB_8888) return bitmap
        val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
            ?: error("Unable to convert decoded bitmap (${bitmap.config}) to software ARGB_8888")
        if (recycleOriginalIfCopied) {
            bitmap.recycle()
        }
        return copy
    }

    private fun downscaleIfNeeded(source: Bitmap, maxDimensionPx: Int): Bitmap {
        val safeMax = maxDimensionPx.coerceAtLeast(1)
        val longestEdge = max(source.width, source.height)
        if (longestEdge <= safeMax || longestEdge <= 0) return source
        val scale = safeMax.toFloat() / longestEdge.toFloat()
        val targetWidth = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (source.height * scale).roundToInt().coerceAtLeast(1)
        return source.scale(targetWidth, targetHeight)
    }

    private fun isInsideAppFilesDir(file: File): Boolean =
        runCatching {
            file.canonicalPath.startsWith(appFilesDir.canonicalPath + File.separator)
        }.getOrDefault(false)

    companion object {
        const val CAMERA_CACHE_DIR = "camera"
        private const val DEFAULT_TEMP_CAMERA_MAX_AGE_MS = 60L * 60L * 1000L // 1 hour
    }
}
