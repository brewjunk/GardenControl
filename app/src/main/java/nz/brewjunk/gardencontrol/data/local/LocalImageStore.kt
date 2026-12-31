package nz.brewjunk.gardencontrol.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nz.brewjunk.gardencontrol.data.ai.AiConfig
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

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

/**
 * Persists downscaled JPEG images inside app-private [Context.getFilesDir] subdirectories
 * (`maps/`, `plants/`, `shed/`) so stored paths never rely on transient picker/cache URIs.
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
        val orientation = readExifOrientation(uri)
        val decoded = decodeSampledFromUri(uri, maxDimensionPx)
            ?: error("Unable to decode image from URI: $uri")
        val rotated = applyExifOrientation(decoded, orientation)
        try {
            writeBitmap(rotated, bucket, prefix, maxDimensionPx, jpegQuality)
        } finally {
            if (rotated !== decoded) decoded.recycle()
            rotated.recycle()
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
        if (!file.exists()) return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return@withContext null
        downscaleIfNeeded(decoded, maxDimensionPx)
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

    private fun writeBitmap(
        source: Bitmap,
        bucket: ImageBucket,
        prefix: String,
        maxDimensionPx: Int,
        jpegQuality: Int,
    ): SavedImage {
        val scaled = downscaleIfNeeded(source, maxDimensionPx)
        val dir = File(appFilesDir, bucket.folderName).apply { mkdirs() }
        val safePrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "${safePrefix}_${UUID.randomUUID()}.jpg")
        try {
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(50, 100), out)
            }
            return SavedImage(
                absolutePath = file.absolutePath,
                width = scaled.width,
                height = scaled.height,
            )
        } finally {
            if (scaled !== source) scaled.recycle()
        }
    }

    private fun decodeSampledFromUri(uri: Uri, maxDimensionPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        }
    }

    private fun readExifOrientation(uri: Uri): Int =
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun downscaleIfNeeded(source: Bitmap, maxDimensionPx: Int): Bitmap {
        val longestEdge = max(source.width, source.height)
        if (longestEdge <= maxDimensionPx || longestEdge <= 0) return source
        val scale = maxDimensionPx.toFloat() / longestEdge.toFloat()
        val targetWidth = (source.width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimensionPx: Int): Int {
        var sampleSize = 1
        var longest = max(width, height)
        while (longest / 2 >= maxDimensionPx) {
            sampleSize *= 2
            longest /= 2
        }
        return sampleSize
    }

    private fun isInsideAppFilesDir(file: File): Boolean =
        runCatching {
            file.canonicalPath.startsWith(appFilesDir.canonicalPath + File.separator)
        }.getOrDefault(false)
}
