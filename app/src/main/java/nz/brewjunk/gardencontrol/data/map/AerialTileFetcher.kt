package nz.brewjunk.gardencontrol.data.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import nz.brewjunk.gardencontrol.data.local.decodeSoftwareSrgbBounded
import nz.brewjunk.gardencontrol.domain.AerialTileProvider
import nz.brewjunk.gardencontrol.domain.PixelCropRect
import nz.brewjunk.gardencontrol.domain.SecurityUtils
import nz.brewjunk.gardencontrol.domain.TileGridCell
import nz.brewjunk.gardencontrol.domain.TileMath
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.nio.ByteBuffer
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException
import kotlin.math.abs

data class GeoLocationResult(
  val displayName: String,
  val latitude: Double,
  val longitude: Double,
  val source: String,
)

data class StitchedAerialImage(
  val bitmap: Bitmap,
  val latitude: Double,
  val longitude: Double,
  val zoomUsed: Int,
  val providerUsed: AerialTileProvider,
  val centerNormalizedX: Float,
  val centerNormalizedY: Float,
  val fallbackNote: String? = null,
)

class AerialFetchException(
  message: String,
  val httpCode: Int? = null,
  cause: Throwable? = null,
) : Exception(message, cause)

internal const val MAX_ADDRESS_QUERY_CHARS = 200
internal val LINZ_API_KEY_REGEX = Regex("^[A-Za-z0-9_-]{8,128}$")
private val AddressWhitespaceRegex = Regex("\\s+")

/** Strips control/BiDi characters, collapses whitespace, trims, and caps at [MAX_ADDRESS_QUERY_CHARS]. */
internal fun sanitizeAddressQuery(query: String): String {
  if (query.isEmpty()) return ""
  val cleaned = buildString(query.length) {
    for (ch in query) {
      val code = ch.code
      when {
        ch == '\r' || ch == '\n' || ch == '\t' -> append(' ')
        code in 0x00..0x1F || code in 0x7F..0x9F ||
          code in 0x200E..0x200F || code in 0x202A..0x202E || code in 0x2066..0x2069 -> Unit

        else -> append(ch)
      }
    }
  }
  return AddressWhitespaceRegex.replace(cleaned, " ")
    .trim()
    .take(MAX_ADDRESS_QUERY_CHARS)
}

internal fun isValidLinzApiKey(apiKey: String): Boolean =
  LINZ_API_KEY_REGEX.matches(apiKey.trim())

internal fun isValidLatLon(latitude: Double, longitude: Double): Boolean =
  latitude.isFinite() &&
    longitude.isFinite() &&
    latitude in -90.0..90.0 &&
    longitude in -180.0..180.0

class AerialTileFetcher(context: Context) {
  private val linzKeyStore = LinzKeyStore(context)
  private val geocodingHelper = GeocodingHelper(
    context = context,
    openHttpsConnection = ::openHttpsConnection,
    friendlyNetworkError = ::friendlyNetworkError,
  )
  private val tileSemaphore = Semaphore(MAX_CONCURRENT_TILE_DOWNLOADS)

  fun getLinzApiKey(): String = linzKeyStore.getApiKey()

  fun hasLinzApiKey(): Boolean = linzKeyStore.getApiKey().isNotBlank()

  fun saveLinzApiKey(apiKey: String): Boolean = linzKeyStore.saveApiKey(apiKey)

  suspend fun fetchAerialGrid(
    latitude: Double,
    longitude: Double,
    preferredProvider: AerialTileProvider = AerialTileProvider.ESRI_WORLD_IMAGERY,
    linzApiKey: String? = getLinzApiKey(),
    gridSize: Int = TileMath.DEFAULT_GRID_SIZE,
  ): Result<StitchedAerialImage> = withContext(Dispatchers.IO) {
    if (!isValidLatLon(latitude, longitude)) {
      return@withContext Result.failure(
        AerialFetchException("Invalid coordinates for satellite imagery."),
      )
    }
    try {
      val trimmedLinzKey = linzApiKey?.trim().orEmpty()
      val useLinz = preferredProvider == AerialTileProvider.LINZ_NZ_AERIAL &&
        isValidLinzApiKey(trimmedLinzKey)

      if (useLinz) {
        val linzAttempt = fetchSingleGrid(
          latitude = latitude,
          longitude = longitude,
          provider = AerialTileProvider.LINZ_NZ_AERIAL,
          zoom = AerialTileProvider.LINZ_NZ_AERIAL.defaultZoom,
          linzApiKey = trimmedLinzKey,
          gridSize = gridSize,
        )
        when (linzAttempt) {
          is GridAttempt.Success -> return@withContext Result.success(linzAttempt.image)
          is GridAttempt.AuthFailure -> return@withContext Result.failure(
            AerialFetchException(
              "LINZ API key was rejected (HTTP ${linzAttempt.httpCode}). Check your key or switch to Esri World Imagery.",
              httpCode = linzAttempt.httpCode,
            ),
          )

          is GridAttempt.IncompleteOrBlank -> {
            // Outside NZ coverage or temporary LINZ outage: fall back to Esri
            return@withContext fetchEsriWithZoomFallback(
              latitude = latitude,
              longitude = longitude,
              gridSize = gridSize,
              fallbackPrefix = "LINZ imagery unavailable here — showing Esri World Imagery instead.",
            )
          }
        }
      }

      fetchEsriWithZoomFallback(
        latitude = latitude,
        longitude = longitude,
        gridSize = gridSize,
        fallbackPrefix = null,
      )
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: IOException) {
      Result.failure(
        AerialFetchException(
          message = friendlyNetworkError(e, "downloading satellite imagery"),
          cause = e,
        ),
      )
    } catch (e: Exception) {
      Result.failure(
        AerialFetchException(
          message = "Unable to download satellite imagery. Check your internet connection.",
          cause = e,
        ),
      )
    }
  }

  fun cropStitchedBitmap(
    source: Bitmap,
    cropRect: PixelCropRect,
  ): Bitmap {
    val safeLeft = cropRect.left.coerceIn(0, (source.width - 1).coerceAtLeast(0))
    val safeTop = cropRect.top.coerceIn(0, (source.height - 1).coerceAtLeast(0))
    val safeWidth = cropRect.width.coerceIn(1, (source.width - safeLeft).coerceAtLeast(1))
    val safeHeight = cropRect.height.coerceIn(1, (source.height - safeTop).coerceAtLeast(1))

    val cropped = Bitmap.createBitmap(source, safeLeft, safeTop, safeWidth, safeHeight)
    return if (cropped.config == Bitmap.Config.ARGB_8888) {
      cropped
    } else {
      val copy = cropped.copy(Bitmap.Config.ARGB_8888, false)
      cropped.recycle()
      copy ?: error("Unable to convert cropped aerial bitmap to ARGB_8888.")
    }
  }

  suspend fun searchAddress(query: String): Result<List<GeoLocationResult>> =
    geocodingHelper.searchAddress(query)

  suspend fun getCurrentLocation(): Result<GeoLocationResult> =
    geocodingHelper.getCurrentLocation()

  private suspend fun fetchEsriWithZoomFallback(
    latitude: Double,
    longitude: Double,
    gridSize: Int,
    fallbackPrefix: String?,
  ): Result<StitchedAerialImage> {
    val z19 = fetchSingleGrid(
      latitude = latitude,
      longitude = longitude,
      provider = AerialTileProvider.ESRI_WORLD_IMAGERY,
      zoom = ESRI_PRIMARY_ZOOM,
      linzApiKey = null,
      gridSize = gridSize,
    )
    if (z19 is GridAttempt.Success) {
      val image = if (fallbackPrefix != null) {
        z19.image.copy(fallbackNote = fallbackPrefix)
      } else {
        z19.image
      }
      return Result.success(image)
    }

    val z18 = fetchSingleGrid(
      latitude = latitude,
      longitude = longitude,
      provider = AerialTileProvider.ESRI_WORLD_IMAGERY,
      zoom = ESRI_FALLBACK_ZOOM,
      linzApiKey = null,
      gridSize = gridSize,
    )
    return when (z18) {
      is GridAttempt.Success -> {
        val note = listOfNotNull(
          fallbackPrefix,
          "Zoomed slightly out (level 18) for clearer satellite coverage.",
        ).joinToString(" ")
        Result.success(z18.image.copy(fallbackNote = note))
      }

      is GridAttempt.AuthFailure -> Result.failure(
        AerialFetchException("Satellite imagery request was rejected (HTTP ${z18.httpCode})."),
      )

      is GridAttempt.IncompleteOrBlank -> Result.failure(
        AerialFetchException(
          z18.reason
            ?: "Unable to fetch satellite tiles for this location. Try importing from gallery.",
        ),
      )
    }
  }

  private sealed interface GridAttempt {
    data class Success(val image: StitchedAerialImage) : GridAttempt
    data class AuthFailure(val httpCode: Int) : GridAttempt
    data class IncompleteOrBlank(val reason: String?) : GridAttempt
  }

  private data class TileFetchResult(
    val cell: TileGridCell,
    val bitmap: Bitmap? = null,
    val isBlank: Boolean = false,
    val httpCode: Int? = null,
    val error: String? = null,
  )

  private suspend fun fetchSingleGrid(
    latitude: Double,
    longitude: Double,
    provider: AerialTileProvider,
    zoom: Int,
    linzApiKey: String?,
    gridSize: Int,
  ): GridAttempt = try {
    withTimeout(GRID_FETCH_TIMEOUT_MS) {
      coroutineScope {
        val plan = TileMath.buildTileGrid(
          latitude = latitude,
          longitude = longitude,
          zoom = zoom,
          gridSize = gridSize,
        )

        val fetchedTiles = plan.cells.map { cell ->
          async(Dispatchers.IO) {
            tileSemaphore.withPermit {
              currentCoroutineContext().ensureActive()
              downloadTile(
                cell = cell,
                provider = provider,
                linzApiKey = linzApiKey,
              )
            }
          }
        }.awaitAll()

        val authFailure = fetchedTiles.firstOrNull { it.httpCode == 401 || it.httpCode == 403 }
        if (authFailure != null) {
          fetchedTiles.forEach { it.bitmap?.recycle() }
          return@coroutineScope GridAttempt.AuthFailure(authFailure.httpCode ?: 401)
        }

        val failedCount = fetchedTiles.count { it.bitmap == null }
        val blankCount = fetchedTiles.count { it.isBlank }
        val centerIndices = setOf(gridSize / 2, (gridSize - 1) / 2)
        val centerBlankOrFailed = fetchedTiles.any {
          it.cell.row in centerIndices && it.cell.col in centerIndices && (it.bitmap == null || it.isBlank)
        }

        if (failedCount > 0 || centerBlankOrFailed || blankCount >= (plan.cells.size / 3).coerceAtLeast(
            2
          )
        ) {
          val firstError = fetchedTiles.firstOrNull { it.error != null }?.error
          fetchedTiles.forEach { it.bitmap?.recycle() }
          return@coroutineScope GridAttempt.IncompleteOrBlank(
            firstError ?: "Satellite tiles returned blank at zoom $zoom.",
          )
        }

        val stitched = createBitmap(plan.bitmapSizePx, plan.bitmapSizePx)
        val canvas = Canvas(stitched)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val destRect = Rect()
        try {
          fetchedTiles.forEach { result ->
            val tileBitmap = result.bitmap ?: return@forEach
            val left = result.cell.col * plan.tileSizePx
            val top = result.cell.row * plan.tileSizePx
            destRect.set(left, top, left + plan.tileSizePx, top + plan.tileSizePx)
            canvas.drawBitmap(tileBitmap, null, destRect, paint)
          }
        } finally {
          fetchedTiles.forEach { it.bitmap?.recycle() }
        }

        GridAttempt.Success(
          StitchedAerialImage(
            bitmap = stitched,
            latitude = TileMath.clampLatitude(latitude),
            longitude = TileMath.normalizeLongitude(longitude),
            zoomUsed = zoom,
            providerUsed = provider,
            centerNormalizedX = plan.centerNormalizedX,
            centerNormalizedY = plan.centerNormalizedY,
          ),
        )
      }
    }
  } catch (_: TimeoutCancellationException) {
    GridAttempt.IncompleteOrBlank("Satellite tile download timed out. Check your connection and try again.")
  }

  private suspend fun downloadTile(
    cell: TileGridCell,
    provider: AerialTileProvider,
    linzApiKey: String?,
  ): TileFetchResult {
    currentCoroutineContext().ensureActive()
    val urlString = TileMath.tileUrl(
      provider = provider,
      zoom = cell.zoom,
      tileX = cell.tileX,
      tileY = cell.tileY,
      linzApiKey = linzApiKey,
    )
    var connection: HttpsURLConnection? = null
    return try {
      connection = openHttpsConnection(
        urlString = urlString,
        connectTimeoutMs = TILE_CONNECT_TIMEOUT_MS,
        readTimeoutMs = TILE_READ_TIMEOUT_MS,
        acceptHeader = "image/webp,image/jpeg,image/png,*/*",
      )
      currentCoroutineContext().ensureActive()
      val code = connection.responseCode
      if (code != HttpsURLConnection.HTTP_OK) {
        return TileFetchResult(
          cell = cell,
          httpCode = code,
          error = "Tile server returned HTTP $code.",
        )
      }
      val bytes = connection.inputStream.use { input ->
        SecurityUtils.readBoundedBytes(
          input = input,
          maxBytes = SecurityUtils.MAX_TILE_BYTES,
          contentLength = connection.contentLengthLong,
        )
      }
      currentCoroutineContext().ensureActive()
      if (bytes.isEmpty()) {
        return TileFetchResult(cell = cell, isBlank = true, error = "Empty tile response.")
      }
      val bitmap = decodeTileBitmapBounded(bytes)
        ?: return TileFetchResult(cell = cell, error = "Could not decode tile image.")
      val blank = isLikelyBlankTile(bitmap, bytes.size)
      TileFetchResult(cell = cell, bitmap = bitmap, isBlank = blank, httpCode = code)
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: IOException) {
      TileFetchResult(cell = cell, error = friendlyNetworkError(e, "downloading satellite tiles"))
    } finally {
      connection?.disconnect()
    }
  }

  private fun decodeTileBitmapBounded(bytes: ByteArray): Bitmap? =
    runCatching {
      val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
      decodeSoftwareSrgbBounded(
        source = source,
        maxWidth = SecurityUtils.MAX_TILE_DIMENSION_PX,
        maxHeight = SecurityUtils.MAX_TILE_DIMENSION_PX,
        dimensionErrorMessage = "Tile image dimensions exceed safe limits.",
      )
    }.getOrNull()

  private fun openHttpsConnection(
    urlString: String,
    connectTimeoutMs: Int,
    readTimeoutMs: Int,
    acceptHeader: String,
  ): HttpsURLConnection {
    val url = URL(urlString)
    if (!url.protocol.equals("https", ignoreCase = true)) {
      throw IOException("Only HTTPS connections are permitted.")
    }
    val connection = url.openConnection() as? HttpsURLConnection
      ?: throw IOException("Expected HTTPS connection.")
    return connection.apply {
      requestMethod = "GET"
      instanceFollowRedirects = false
      connectTimeout = connectTimeoutMs
      readTimeout = readTimeoutMs
      setRequestProperty("User-Agent", USER_AGENT)
      setRequestProperty("Accept", acceptHeader)
    }
  }

  private fun friendlyNetworkError(error: IOException, action: String): String =
    when (error) {
      is SocketTimeoutException -> "Connection timed out while $action. Check your connection and try again."
      is UnknownHostException -> "No internet connection. Unable to reach the server."
      is SSLException -> "Secure connection failed while $action."
      else -> "Network error while $action. Check your connection and try again."
    }

  /** Samples an 8x8 grid to detect solid-color/transparent placeholder tiles. */
  private fun isLikelyBlankTile(bitmap: Bitmap, byteSize: Int): Boolean {
    if (bitmap.width <= 0 || bitmap.height <= 0) return true
    if (byteSize < MIN_VALID_TILE_BYTES) return true

    val grid = 8
    val stepX = (bitmap.width / grid).coerceAtLeast(1)
    val stepY = (bitmap.height / grid).coerceAtLeast(1)
    val referencePixel = bitmap[stepX / 2, stepY / 2]
    val refA = Color.alpha(referencePixel)
    val refR = Color.red(referencePixel)
    val refG = Color.green(referencePixel)
    val refB = Color.blue(referencePixel)

    var totalSamples = 0
    var matchingSamples = 0
    var transparentSamples = 0

    for (gy in 0 until grid) {
      val y = (gy * stepY + stepY / 2).coerceAtMost(bitmap.height - 1)
      for (gx in 0 until grid) {
        val x = (gx * stepX + stepX / 2).coerceAtMost(bitmap.width - 1)
        val pixel = bitmap[x, y]
        val a = Color.alpha(pixel)
        totalSamples++
        if (a < 16) {
          transparentSamples++
        }
        if (
          abs(a - refA) <= 6 &&
          abs(Color.red(pixel) - refR) <= 6 &&
          abs(Color.green(pixel) - refG) <= 6 &&
          abs(Color.blue(pixel) - refB) <= 6
        ) {
          matchingSamples++
        }
      }
    }

    if (totalSamples == 0) return true
    return transparentSamples >= (totalSamples * 0.85f) ||
      matchingSamples >= (totalSamples * 0.94f)
  }

  private companion object {
    const val USER_AGENT = "GardenControl/1.0 (Android; nz.brewjunk.gardencontrol)"
    const val ESRI_PRIMARY_ZOOM = 19
    const val ESRI_FALLBACK_ZOOM = 18
    const val MAX_CONCURRENT_TILE_DOWNLOADS = 4
    const val MIN_VALID_TILE_BYTES = 1_500
    const val TILE_CONNECT_TIMEOUT_MS = 10_000
    const val TILE_READ_TIMEOUT_MS = 15_000
    const val GRID_FETCH_TIMEOUT_MS = 30_000L
  }
}
