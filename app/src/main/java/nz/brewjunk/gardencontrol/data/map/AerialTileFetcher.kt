package nz.brewjunk.gardencontrol.data.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nz.brewjunk.gardencontrol.domain.AerialTileProvider
import nz.brewjunk.gardencontrol.domain.PixelCropRect
import nz.brewjunk.gardencontrol.domain.SecurityUtils
import nz.brewjunk.gardencontrol.domain.TileGridCell
import nz.brewjunk.gardencontrol.domain.TileMath
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException
import kotlin.coroutines.resume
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

@Serializable
private data class NominatimPlaceDto(
    @SerialName("display_name") val displayName: String = "",
    @SerialName("lat") val lat: String = "",
    @SerialName("lon") val lon: String = "",
)

internal const val MAX_ADDRESS_QUERY_CHARS = 200
internal val LINZ_API_KEY_REGEX = Regex("^[A-Za-z0-9_-]{8,128}$")
private val AddressWhitespaceRegex = Regex("\\s+")

/**
 * Pure Kotlin sanitizer for address search queries: strips control/BiDi characters, collapses
 * whitespace, trims, and caps at [MAX_ADDRESS_QUERY_CHARS].
 */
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

/**
 * Pure Kotlin format check for optional LINZ Basemaps API keys.
 */
internal fun isValidLinzApiKey(apiKey: String): Boolean =
    LINZ_API_KEY_REGEX.matches(apiKey.trim())

/**
 * Pure Kotlin coordinate validator rejecting NaN, Infinity, and out-of-range lat/lon values.
 */
internal fun isValidLatLon(latitude: Double, longitude: Double): Boolean =
    latitude.isFinite() &&
        longitude.isFinite() &&
        latitude in -90.0..90.0 &&
        longitude in -180.0..180.0

/**
 * Lightweight satellite tile fetcher, geocoder, and GPS helper built exclusively on
 * [HttpURLConnection], Android [Geocoder] + Nominatim fallback, and Android [LocationManager].
 */
class AerialTileFetcher(
    private val context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private val tileSemaphore = Semaphore(MAX_CONCURRENT_TILE_DOWNLOADS)
    private val nominatimMutex = Mutex()
    private var lastNominatimRequestAtMs: Long = 0L

    fun getLinzApiKey(): String {
        val stored = prefs.getString(KEY_LINZ_API, "").orEmpty()
        if (stored.isBlank()) return ""
        return if (stored.startsWith(ENCRYPTED_PREFIX)) {
            decryptLinzKey(stored).orEmpty()
        } else {
            val trimmed = stored.trim()
            if (isValidLinzApiKey(trimmed)) {
                encryptLinzKey(trimmed)?.let { encrypted ->
                    prefs.edit { putString(KEY_LINZ_API, encrypted) }
                }
                trimmed
            } else {
                prefs.edit { remove(KEY_LINZ_API) }
                ""
            }
        }
    }

    fun saveLinzApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            prefs.edit { remove(KEY_LINZ_API) }
            return
        }
        if (!isValidLinzApiKey(trimmed)) return
        val encrypted = encryptLinzKey(trimmed) ?: return
        prefs.edit { putString(KEY_LINZ_API, encrypted) }
    }

    private fun getOrCreateAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encryptLinzKey(plaintext: String): String? = runCatching {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        ENCRYPTED_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrNull()

    private fun decryptLinzKey(encoded: String): String? = runCatching {
        val payload = Base64.decode(encoded.removePrefix(ENCRYPTED_PREFIX), Base64.NO_WRAP)
        if (payload.size <= GCM_IV_LENGTH_BYTES) return null
        val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
        val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.getOrNull()

    /**
     * Fetches and stitches a crisp aerial imagery grid centered on `(latitude, longitude)`.
     *
     * - Default Esri provider tries zoom 19 first and automatically falls back to zoom 18 if any
     *   tile fails or center/multiple tiles appear blank.
     * - Optional LINZ NZ Aerial uses zoom 20 with the user's saved API key; if the area is outside
     *   LINZ coverage (HTTP 404 or blank), falls back to Esri World Imagery with an explanatory note.
     */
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
                        // Outside NZ coverage or temporary LINZ outage: seamlessly fall back to Esri
                        val esriFallback = fetchEsriWithZoomFallback(
                            latitude = latitude,
                            longitude = longitude,
                            gridSize = gridSize,
                            fallbackPrefix = "LINZ imagery unavailable here — showing Esri World Imagery instead.",
                        )
                        return@withContext esriFallback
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

    /**
     * Crops [source] to the exact user-framed [cropRect], returning a fresh software ARGB_8888
     * bitmap ready for local saving and Gemini cartoonization.
     */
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

    /**
     * Resolves an address string into candidate coordinates using Android [Geocoder] first, then
     * falls back to OpenStreetMap Nominatim with a custom User-Agent header.
     */
    suspend fun searchAddress(query: String): Result<List<GeoLocationResult>> = withContext(Dispatchers.IO) {
        val sanitized = sanitizeAddressQuery(query)
        if (sanitized.isEmpty()) {
            return@withContext Result.success(emptyList())
        }
        try {
            val androidResults = runCatching { queryAndroidGeocoder(sanitized) }.getOrDefault(emptyList())
            if (androidResults.isNotEmpty()) {
                return@withContext Result.success(androidResults)
            }
            val nominatimResults = queryNominatim(sanitized)
            Result.success(nominatimResults)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: AerialFetchException) {
            Result.failure(
                AerialFetchException(
                    message = SecurityUtils.redactSensitiveUrlParams(e.message.orEmpty())
                        .ifBlank { "Address search failed. Check your connection and try again." },
                    httpCode = e.httpCode,
                    cause = e,
                ),
            )
        } catch (e: IOException) {
            Result.failure(
                AerialFetchException(
                    message = friendlyNetworkError(e, "searching addresses"),
                    cause = e,
                ),
            )
        } catch (e: Exception) {
            Result.failure(
                AerialFetchException(
                    message = "Address search failed. Check your connection and try again.",
                    cause = e,
                ),
            )
        }
    }

    /**
     * Returns the device's current GPS/network coordinates via Android [LocationManager].
     * Caller must ensure `ACCESS_COARSE_LOCATION` or `ACCESS_FINE_LOCATION` has been granted.
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Result<GeoLocationResult> = withContext(Dispatchers.IO) {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            return@withContext Result.failure(
                AerialFetchException("Location permission is required to use your current location."),
            )
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@withContext Result.failure(
                AerialFetchException("Location service is unavailable on this device."),
            )

        val candidateProviders = buildList {
            if (locationManager.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
                add(LocationManager.FUSED_PROVIDER)
            }
            if (hasFine && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }

        if (candidateProviders.isEmpty()) {
            return@withContext Result.failure(
                AerialFetchException("Location services appear turned off. Enable GPS or search by address."),
            )
        }

        val freshLocation: Location? = withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
            requestFreshLocation(locationManager, candidateProviders.first())
        }

        val resolved = freshLocation ?: candidateProviders
            .mapNotNull { provider -> runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }

        if (resolved == null) {
            return@withContext Result.failure(
                AerialFetchException("Couldn't get a GPS fix yet. Try searching your street address instead."),
            )
        }

        val label = reverseGeocodeShortLabel(resolved.latitude, resolved.longitude)
            ?: "Current location (%.5f, %.5f)".format(resolved.latitude, resolved.longitude)

        Result.success(
            GeoLocationResult(
                displayName = label,
                latitude = resolved.latitude,
                longitude = resolved.longitude,
                source = "GPS",
            ),
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshLocation(
        locationManager: LocationManager,
        provider: String,
    ): Location? = suspendCancellableCoroutine { continuation ->
        val cancellationSignal = CancellationSignal()
        continuation.invokeOnCancellation { cancellationSignal.cancel() }
        try {
            locationManager.getCurrentLocation(
                provider,
                cancellationSignal,
                context.mainExecutor,
            ) { location ->
                if (continuation.isActive) {
                    continuation.resume(location)
                }
            }
        } catch (_: Exception) {
            if (continuation.isActive) {
                continuation.resume(null)
            }
        }
    }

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
                    z18.reason ?: "Unable to fetch satellite tiles for this location. Try importing from gallery.",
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

                if (failedCount > 0 || centerBlankOrFailed || blankCount >= (plan.cells.size / 3).coerceAtLeast(2)) {
                    val firstError = fetchedTiles.firstOrNull { it.error != null }?.error
                    fetchedTiles.forEach { it.bitmap?.recycle() }
                    return@coroutineScope GridAttempt.IncompleteOrBlank(
                        firstError ?: "Satellite tiles returned blank at zoom $zoom.",
                    )
                }

                val stitched = createBitmap(
                    plan.bitmapSizePx,
                    plan.bitmapSizePx,
                )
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
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
                if (!SecurityUtils.isValidImageDimensions(
                        width = info.size.width,
                        height = info.size.height,
                        maxWidth = SecurityUtils.MAX_TILE_DIMENSION_PX,
                        maxHeight = SecurityUtils.MAX_TILE_DIMENSION_PX,
                    )
                ) {
                    throw IllegalArgumentException("Tile image dimensions exceed safe limits.")
                }
            }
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

    /**
     * Detects solid-color or "Map data not yet available" placeholder tiles by checking byte size
     * and sampling an 8x8 pixel grid for near-uniform color/transparency.
     */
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

    private suspend fun queryAndroidGeocoder(query: String): List<GeoLocationResult> {
        if (!Geocoder.isPresent()) return emptyList()
        val geocoder = Geocoder(context)
        val addresses: List<Address> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(GEOCODER_TIMEOUT_MS) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocationName(
                        query,
                        MAX_SEARCH_RESULTS,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(results: MutableList<Address>) {
                                if (continuation.isActive) continuation.resume(results)
                            }

                            override fun onError(errorMessage: String?) {
                                if (continuation.isActive) continuation.resume(emptyList())
                            }
                        },
                    )
                }
            }.orEmpty()
        } else {
            @Suppress("DEPRECATION")
            geocoder.getFromLocationName(query, MAX_SEARCH_RESULTS).orEmpty()
        }

        return addresses.mapNotNull { address ->
            if (!address.hasLatitude() || !address.hasLongitude()) return@mapNotNull null
            if (!isValidLatLon(address.latitude, address.longitude)) return@mapNotNull null
            val formatted = (0..address.maxAddressLineIndex)
                .mapNotNull { idx -> address.getAddressLine(idx)?.takeIf { it.isNotBlank() } }
                .joinToString(", ")
                .ifBlank {
                    listOfNotNull(
                        address.featureName,
                        address.thoroughfare,
                        address.locality,
                        address.countryName,
                    ).distinct().joinToString(", ")
                }
                .ifBlank { query }
            GeoLocationResult(
                displayName = formatted,
                latitude = address.latitude,
                longitude = address.longitude,
                source = "Android Geocoder",
            )
        }
    }

    private suspend fun reverseGeocodeShortLabel(latitude: Double, longitude: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context)
        val addresses = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(3_000L) {
                    suspendCancellableCoroutine { continuation ->
                        geocoder.getFromLocation(
                            latitude,
                            longitude,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(results: MutableList<Address>) {
                                    if (continuation.isActive) continuation.resume(results)
                                }

                                override fun onError(errorMessage: String?) {
                                    if (continuation.isActive) continuation.resume(emptyList())
                                }
                            },
                        )
                    }
                }.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1).orEmpty()
            }
        }.getOrDefault(emptyList())

        val first = addresses.firstOrNull() ?: return null
        return first.getAddressLine(0)?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(first.thoroughfare, first.locality).joinToString(", ").takeIf { it.isNotBlank() }
    }

    private suspend fun queryNominatim(query: String): List<GeoLocationResult> {
        nominatimMutex.withLock {
            val now = System.currentTimeMillis()
            val waitMs = (lastNominatimRequestAtMs + NOMINATIM_MIN_INTERVAL_MS) - now
            if (waitMs > 0L) {
                delay(waitMs)
            }
            lastNominatimRequestAtMs = System.currentTimeMillis()
        }
        val encoded = URLEncoder.encode(query, Charsets.UTF_8.name())
        val urlString = "https://nominatim.openstreetmap.org/search?format=json&limit=$MAX_SEARCH_RESULTS&q=$encoded"
        var connection: HttpsURLConnection? = null
        return try {
            connection = openHttpsConnection(
                urlString = urlString,
                connectTimeoutMs = NOMINATIM_TIMEOUT_MS,
                readTimeoutMs = NOMINATIM_TIMEOUT_MS,
                acceptHeader = "application/json",
            )
            val code = connection.responseCode
            if (code != HttpsURLConnection.HTTP_OK) {
                throw AerialFetchException("Address lookup failed (HTTP $code).", httpCode = code)
            }
            val bodyBytes = connection.inputStream.use { input ->
                SecurityUtils.readBoundedBytes(
                    input = input,
                    maxBytes = SecurityUtils.MAX_NOMINATIM_BYTES,
                    contentLength = connection.contentLengthLong,
                )
            }
            val body = String(bodyBytes, Charsets.UTF_8)
            val places = json.decodeFromString<List<NominatimPlaceDto>>(body)
            places.mapNotNull { place ->
                val lat = place.lat.toDoubleOrNull() ?: return@mapNotNull null
                val lon = place.lon.toDoubleOrNull() ?: return@mapNotNull null
                if (!isValidLatLon(lat, lon)) return@mapNotNull null
                GeoLocationResult(
                    displayName = place.displayName.ifBlank { query },
                    latitude = lat,
                    longitude = lon,
                    source = "OpenStreetMap",
                )
            }
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        private const val PREFS_NAME = "garden_control_aerial_prefs"
        private const val KEY_LINZ_API = "linz_api_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "nz.brewjunk.gardencontrol.linz_api_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val ENCRYPTED_PREFIX = "enc:v1:"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val USER_AGENT = "GardenControl/1.0 (Android; nz.brewjunk.gardencontrol)"
        private const val ESRI_PRIMARY_ZOOM = 19
        private const val ESRI_FALLBACK_ZOOM = 18
        private const val MAX_SEARCH_RESULTS = 5
        private const val MAX_CONCURRENT_TILE_DOWNLOADS = 4
        private const val MIN_VALID_TILE_BYTES = 1_500
        private const val TILE_CONNECT_TIMEOUT_MS = 10_000
        private const val TILE_READ_TIMEOUT_MS = 15_000
        private const val GRID_FETCH_TIMEOUT_MS = 30_000L
        private const val NOMINATIM_TIMEOUT_MS = 10_000
        private const val NOMINATIM_MIN_INTERVAL_MS = 1_000L
        private const val GEOCODER_TIMEOUT_MS = 5_000L
        private const val LOCATION_TIMEOUT_MS = 10_000L
    }
}
