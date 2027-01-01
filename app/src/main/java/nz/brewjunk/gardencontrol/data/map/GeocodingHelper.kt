package nz.brewjunk.gardencontrol.data.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nz.brewjunk.gardencontrol.domain.SecurityUtils
import java.io.IOException
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.resume

@Serializable
private data class NominatimPlaceDto(
  @SerialName("display_name") val displayName: String = "",
  @SerialName("lat") val lat: String = "",
  @SerialName("lon") val lon: String = "",
)

internal class GeocodingHelper(
  private val context: Context,
  private val openHttpsConnection: (urlString: String, connectTimeoutMs: Int, readTimeoutMs: Int, acceptHeader: String) -> HttpsURLConnection,
  private val friendlyNetworkError: (IOException, String) -> String,
) {
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }
  private val nominatimMutex = Mutex()
  private var lastNominatimRequestAtMs: Long = 0L

  suspend fun searchAddress(query: String): Result<List<GeoLocationResult>> =
    withContext(Dispatchers.IO) {
      val sanitized = sanitizeAddressQuery(query)
      if (sanitized.isEmpty()) {
        return@withContext Result.success(emptyList())
      }
      try {
        val androidResults =
          runCatching { queryAndroidGeocoder(sanitized) }.getOrDefault(emptyList())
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

  private suspend fun geocodeAsync(
    timeoutMs: Long,
    modernCall: (Geocoder, Geocoder.GeocodeListener) -> Unit,
    legacyCall: (Geocoder) -> List<Address>?,
  ): List<Address> {
    if (!Geocoder.isPresent()) return emptyList()
    val geocoder = Geocoder(context)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine { continuation ->
          modernCall(
            geocoder,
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
      legacyCall(geocoder).orEmpty()
    }
  }

  private suspend fun queryAndroidGeocoder(query: String): List<GeoLocationResult> {
    val addresses = geocodeAsync(
      timeoutMs = GEOCODER_TIMEOUT_MS,
      modernCall = { geocoder, listener ->
        geocoder.getFromLocationName(query, MAX_SEARCH_RESULTS, listener)
      },
      legacyCall = { geocoder ->
        @Suppress("DEPRECATION")
        geocoder.getFromLocationName(query, MAX_SEARCH_RESULTS)
      },
    )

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
    val addresses = runCatching {
      geocodeAsync(
        timeoutMs = 3_000L,
        modernCall = { geocoder, listener ->
          geocoder.getFromLocation(latitude, longitude, 1, listener)
        },
        legacyCall = { geocoder ->
          @Suppress("DEPRECATION")
          geocoder.getFromLocation(latitude, longitude, 1)
        },
      )
    }.getOrDefault(emptyList())

    val first = addresses.firstOrNull() ?: return null
    return first.getAddressLine(0)?.takeIf { it.isNotBlank() }
      ?: listOfNotNull(first.thoroughfare, first.locality).joinToString(", ")
        .takeIf { it.isNotBlank() }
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
    val urlString =
      "https://nominatim.openstreetmap.org/search?format=json&limit=$MAX_SEARCH_RESULTS&q=$encoded"
    var connection: HttpsURLConnection? = null
    return try {
      connection = openHttpsConnection(
        urlString,
        NOMINATIM_TIMEOUT_MS,
        NOMINATIM_TIMEOUT_MS,
        "application/json",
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

  private companion object {
    const val MAX_SEARCH_RESULTS = 5
    const val NOMINATIM_TIMEOUT_MS = 10_000
    const val NOMINATIM_MIN_INTERVAL_MS = 1_000L
    const val GEOCODER_TIMEOUT_MS = 5_000L
    const val LOCATION_TIMEOUT_MS = 10_000L
  }
}
