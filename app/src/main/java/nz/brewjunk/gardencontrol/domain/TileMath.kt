package nz.brewjunk.gardencontrol.domain

import java.net.URLEncoder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.tan

enum class AerialTileProvider(val displayName: String, val defaultZoom: Int) {
    ESRI_WORLD_IMAGERY("Esri World Imagery", 19),
    LINZ_NZ_AERIAL("LINZ NZ Aerial", 20),
}

data class FractionalTileCoord(
    val x: Double,
    val y: Double,
    val zoom: Int,
) {
    val tileX: Int get() = floor(x).toInt()
    val tileY: Int get() = floor(y).toInt()
}

data class TileGridCell(
    val col: Int,
    val row: Int,
    val tileX: Int,
    val tileY: Int,
    val zoom: Int,
)

data class TileGridPlan(
    val zoom: Int,
    val gridSize: Int,
    val tileSizePx: Int,
    val cells: List<TileGridCell>,
    val centerNormalizedX: Float,
    val centerNormalizedY: Float,
) {
    val bitmapSizePx: Int get() = gridSize * tileSizePx
}

data class PixelCropRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

/**
 * Pure JVM Web Mercator (EPSG:3857) XYZ slippy-map tile math, provider URL builders, and
 * framing-crop geometry for aerial imagery stitching.
 */
object TileMath {
    const val MAX_MERCATOR_LATITUDE: Double = 85.05112878
    const val MIN_ZOOM: Int = 0
    const val MAX_ZOOM: Int = 22
    const val STANDARD_TILE_SIZE_PX: Int = 256
    const val DEFAULT_GRID_SIZE: Int = 4

    fun clampLatitude(latitude: Double): Double {
        if (!latitude.isFinite()) return 0.0
        return latitude.coerceIn(-MAX_MERCATOR_LATITUDE, MAX_MERCATOR_LATITUDE)
    }

    /**
     * Normalizes any finite longitude into `[-180.0, 180.0)` with clean wrap-around across the
     * antimeridian.
     */
    fun normalizeLongitude(longitude: Double): Double {
        if (!longitude.isFinite()) return 0.0
        val wrapped = ((longitude + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
        return if (wrapped == 180.0) -180.0 else wrapped
    }

    fun clampZoom(zoom: Int): Int = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)

    fun tileCountAtZoom(zoom: Int): Int = 1 shl clampZoom(zoom)

    /**
     * Wraps a tile X index horizontally across `[0, 2^z)`.
     */
    fun wrapTileX(tileX: Int, zoom: Int): Int {
        val count = tileCountAtZoom(zoom)
        return ((tileX % count) + count) % count
    }

    /**
     * Clamps a tile Y index vertically to `[0, 2^z - 1]`.
     */
    fun clampTileY(tileY: Int, zoom: Int): Int {
        val maxIndex = tileCountAtZoom(zoom) - 1
        return tileY.coerceIn(0, maxIndex)
    }

    /**
     * Converts WGS84 `(latitude, longitude)` into fractional XYZ tile coordinates at [zoom].
     */
    fun latLonToTile(
        latitude: Double,
        longitude: Double,
        zoom: Int,
    ): FractionalTileCoord {
        val safeZoom = clampZoom(zoom)
        val clampedLat = clampLatitude(latitude)
        val normalizedLon = normalizeLongitude(longitude)
        val n = (1 shl safeZoom).toDouble()

        val latRad = clampedLat * PI / 180.0
        val rawX = (normalizedLon + 180.0) / 360.0 * n
        val rawY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n

        val maxCoord = n - 1e-9
        return FractionalTileCoord(
            x = rawX.coerceIn(0.0, maxCoord),
            y = rawY.coerceIn(0.0, maxCoord),
            zoom = safeZoom,
        )
    }

    /**
     * Builds a `gridSize x gridSize` tile fetch plan centered as closely as possible on
     * `(latitude, longitude)`. Works cleanly for both odd (3x3) and even (4x4) grids.
     */
    fun buildTileGrid(
        latitude: Double,
        longitude: Double,
        zoom: Int,
        gridSize: Int = DEFAULT_GRID_SIZE,
        tileSizePx: Int = STANDARD_TILE_SIZE_PX,
    ): TileGridPlan {
        val safeZoom = clampZoom(zoom)
        val safeGrid = gridSize.coerceIn(1, 8)
        val safeTilePx = tileSizePx.coerceAtLeast(64)
        val center = latLonToTile(latitude, longitude, safeZoom)

        val count = tileCountAtZoom(safeZoom)
        val halfSpan = (safeGrid - 1) / 2.0
        val startX = floor(center.x - halfSpan).toInt()
        val rawStartY = floor(center.y - halfSpan).toInt()
        val maxStartY = (count - safeGrid).coerceAtLeast(0)
        val startY = rawStartY.coerceIn(0, maxStartY)

        val cells = ArrayList<TileGridCell>(safeGrid * safeGrid)
        for (row in 0 until safeGrid) {
            for (col in 0 until safeGrid) {
                cells += TileGridCell(
                    col = col,
                    row = row,
                    tileX = wrapTileX(startX + col, safeZoom),
                    tileY = clampTileY(startY + row, safeZoom),
                    zoom = safeZoom,
                )
            }
        }

        val normX = ((center.x - startX) / safeGrid.toDouble()).toFloat().coerceIn(0f, 1f)
        val normY = ((center.y - startY) / safeGrid.toDouble()).toFloat().coerceIn(0f, 1f)

        return TileGridPlan(
            zoom = safeZoom,
            gridSize = safeGrid,
            tileSizePx = safeTilePx,
            cells = cells,
            centerNormalizedX = normX,
            centerNormalizedY = normY,
        )
    }

    /**
     * Esri World Imagery REST tile URL — NOTE: Esri uses `{z}/{y}/{x}` order!
     */
    fun esriTileUrl(zoom: Int, tileX: Int, tileY: Int): String {
        val safeZoom = clampZoom(zoom)
        val safeX = wrapTileX(tileX, safeZoom)
        val safeY = clampTileY(tileY, safeZoom)
        return "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$safeZoom/$safeY/$safeX"
    }

    /**
     * LINZ Aerial Basemap tile URL — NOTE: LINZ uses `{z}/{x}/{y}` order with `.webp?api={key}`.
     */
    fun linzTileUrl(zoom: Int, tileX: Int, tileY: Int, apiKey: String): String {
        val safeZoom = clampZoom(zoom)
        val safeX = wrapTileX(tileX, safeZoom)
        val safeY = clampTileY(tileY, safeZoom)
        val encodedKey = URLEncoder.encode(apiKey.trim(), Charsets.UTF_8.name())
        return "https://basemaps.linz.govt.nz/v1/tiles/aerial/3857/$safeZoom/$safeX/$safeY.webp?api=$encodedKey"
    }

    fun tileUrl(
        provider: AerialTileProvider,
        zoom: Int,
        tileX: Int,
        tileY: Int,
        linzApiKey: String? = null,
    ): String = when (provider) {
        AerialTileProvider.ESRI_WORLD_IMAGERY -> esriTileUrl(zoom, tileX, tileY)
        AerialTileProvider.LINZ_NZ_AERIAL -> {
            val trimmed = linzApiKey?.trim().orEmpty()
            require(trimmed.isNotEmpty()) { "LINZ API key is required for LINZ_NZ_AERIAL." }
            linzTileUrl(zoom, tileX, tileY, trimmed)
        }
    }

    /**
     * Computes the exact pixel crop rectangle in a source bitmap of `[bitmapWidth] x [bitmapHeight]`
     * corresponding to the visible framing viewport under [transform] (`ContentScale.Fit` base +
     * scale around viewport center + pan translation).
     */
    fun computeFramedCropRect(
        bitmapWidth: Int,
        bitmapHeight: Int,
        viewportWidth: Float,
        viewportHeight: Float,
        transform: MapViewportTransform,
        frameInsetFraction: Float = 0f,
    ): PixelCropRect {
        if (bitmapWidth <= 0 || bitmapHeight <= 0) {
            return PixelCropRect(0, 0, 0, 0)
        }
        if (viewportWidth <= 0f || viewportHeight <= 0f) {
            return PixelCropRect(0, 0, bitmapWidth, bitmapHeight)
        }

        val inset = frameInsetFraction.coerceIn(0f, 0.35f)
        val frameLeft = viewportWidth * inset
        val frameRight = viewportWidth * (1f - inset)
        val frameTop = viewportHeight * inset
        val frameBottom = viewportHeight * (1f - inset)

        val aspect = bitmapWidth.toFloat() / bitmapHeight.toFloat()
        val topLeftNorm = MapCoordinateTransform.viewportToNormalizedClamped(
            viewportPoint = MapPoint(frameLeft, frameTop),
            containerWidth = viewportWidth,
            containerHeight = viewportHeight,
            imageAspectRatio = aspect,
            transform = transform,
        )
        val bottomRightNorm = MapCoordinateTransform.viewportToNormalizedClamped(
            viewportPoint = MapPoint(frameRight, frameBottom),
            containerWidth = viewportWidth,
            containerHeight = viewportHeight,
            imageAspectRatio = aspect,
            transform = transform,
        )

        val leftPx = (topLeftNorm.mapX * bitmapWidth).roundToInt().coerceIn(0, bitmapWidth - 1)
        val topPx = (topLeftNorm.mapY * bitmapHeight).roundToInt().coerceIn(0, bitmapHeight - 1)
        val rightPx = (bottomRightNorm.mapX * bitmapWidth).roundToInt().coerceIn(leftPx + 1, bitmapWidth)
        val bottomPx = (bottomRightNorm.mapY * bitmapHeight).roundToInt().coerceIn(topPx + 1, bitmapHeight)

        return PixelCropRect(
            left = leftPx,
            top = topPx,
            width = (rightPx - leftPx).coerceAtLeast(1),
            height = (bottomPx - topPx).coerceAtLeast(1),
        )
    }
}
