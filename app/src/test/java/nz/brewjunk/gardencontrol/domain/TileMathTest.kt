package nz.brewjunk.gardencontrol.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TileMathTest {

    @Test
    fun `latLonToTile maps null island to center of slippy grid`() {
        val coord = TileMath.latLonToTile(latitude = 0.0, longitude = 0.0, zoom = 2)
        // At zoom 2 (4x4 tiles), (0, 0) lies exactly at fractional (2.0, 2.0)
        assertEquals(2.0, coord.x, 1e-6)
        assertEquals(2.0, coord.y, 1e-6)
        assertEquals(2, coord.tileX)
        assertEquals(2, coord.tileY)
    }

    @Test
    fun `latLonToTile computes Christchurch NZ coordinates accurately at zoom 19`() {
        // Christchurch Botanic Gardens (-43.5304, 172.6203)
        val coord = TileMath.latLonToTile(latitude = -43.5304, longitude = 172.6203, zoom = 19)
        assertEquals(19, coord.zoom)
        // Expected X: (172.6203 + 180) / 360 * 2^19 = 513540.53...
        assertEquals(513540, coord.tileX)
        // Expected Y in Southern Hemisphere (> half of 524288 = 262144): 332699.53...
        assertEquals(332699, coord.tileY)
    }

    @Test
    fun `coordinate clamping handles poles, antimeridian wrap, and non-finite inputs`() {
        assertEquals(TileMath.MAX_MERCATOR_LATITUDE, TileMath.clampLatitude(90.0), 1e-8)
        assertEquals(-TileMath.MAX_MERCATOR_LATITUDE, TileMath.clampLatitude(-95.0), 1e-8)
        assertEquals(0.0, TileMath.clampLatitude(Double.NaN), 1e-8)

        assertEquals(-179.0, TileMath.normalizeLongitude(181.0), 1e-8)
        assertEquals(179.0, TileMath.normalizeLongitude(-181.0), 1e-8)
        assertEquals(-180.0, TileMath.normalizeLongitude(180.0), 1e-8)
        assertEquals(0.0, TileMath.normalizeLongitude(Double.POSITIVE_INFINITY), 1e-8)

        // Tile index wrapping & clamping
        assertEquals(0, TileMath.wrapTileX(4, zoom = 2))
        assertEquals(3, TileMath.wrapTileX(-1, zoom = 2))
        assertEquals(0, TileMath.clampTileY(-5, zoom = 2))
        assertEquals(3, TileMath.clampTileY(99, zoom = 2))

        // Zoom clamping
        assertEquals(TileMath.MIN_ZOOM, TileMath.clampZoom(-3))
        assertEquals(TileMath.MAX_ZOOM, TileMath.clampZoom(30))
    }

    @Test
    fun `esriTileUrl places y before x`() {
        val url = TileMath.esriTileUrl(zoom = 19, tileX = 513542, tileY = 332908)
        assertEquals(
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/19/332908/513542",
            url,
        )
    }

    @Test
    fun `linzTileUrl places x before y and encodes api key`() {
        val url = TileMath.linzTileUrl(
            zoom = 20,
            tileX = 1027085,
            tileY = 665816,
            apiKey = "  my_linz+key123  ",
        )
        assertEquals(
            "https://basemaps.linz.govt.nz/v1/tiles/aerial/3857/20/1027085/665816.webp?api=my_linz%2Bkey123",
            url,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `tileUrl for LINZ requires non-blank api key`() {
        TileMath.tileUrl(
            provider = AerialTileProvider.LINZ_NZ_AERIAL,
            zoom = 20,
            tileX = 10,
            tileY = 20,
            linzApiKey = "   ",
        )
    }

    @Test
    fun `buildTileGrid centers target coordinate inside both 3x3 and 4x4 grids`() {
        val grid3 = TileMath.buildTileGrid(
            latitude = -43.5304,
            longitude = 172.6203,
            zoom = 19,
            gridSize = 3,
        )
        assertEquals(9, grid3.cells.size)
        assertEquals(768, grid3.bitmapSizePx)
        assertTrue(grid3.centerNormalizedX in 0.25f..0.75f)
        assertTrue(grid3.centerNormalizedY in 0.25f..0.75f)

        val grid4 = TileMath.buildTileGrid(
            latitude = -43.5304,
            longitude = 172.6203,
            zoom = 19,
            gridSize = 4,
        )
        assertEquals(16, grid4.cells.size)
        assertEquals(1024, grid4.bitmapSizePx)
        assertTrue(grid4.centerNormalizedX in 0.35f..0.65f)
        assertTrue(grid4.centerNormalizedY in 0.35f..0.65f)
    }

    @Test
    fun `buildTileGrid wraps horizontally across antimeridian`() {
        val grid = TileMath.buildTileGrid(
            latitude = -16.5,
            longitude = 179.9999,
            zoom = 10,
            gridSize = 3,
        )
        val xValues = grid.cells.map { it.tileX }.distinct().sorted()
        // At zoom 10 (1024 tiles), tiles near +180 wrap from 1023 back to 0
        assertTrue(xValues.contains(0))
        assertTrue(xValues.contains(1023))
    }

    @Test
    fun `computeFramedCropRect shrinks proportionally with zoom and inset and stays clamped`() {
        val unzoomedNoInset = TileMath.computeFramedCropRect(
            bitmapWidth = 1024,
            bitmapHeight = 1024,
            viewportWidth = 800f,
            viewportHeight = 800f,
            transform = MapViewportTransform(scale = 1f, panX = 0f, panY = 0f),
            frameInsetFraction = 0f,
        )
        assertEquals(PixelCropRect(0, 0, 1024, 1024), unzoomedNoInset)

        val zoomed2x = TileMath.computeFramedCropRect(
            bitmapWidth = 1024,
            bitmapHeight = 1024,
            viewportWidth = 800f,
            viewportHeight = 800f,
            transform = MapViewportTransform(scale = 2f, panX = 0f, panY = 0f),
            frameInsetFraction = 0.1f,
        )
        // Frame covers 80% of viewport at 2x zoom => 40% of 1024px = ~410px centered
        assertTrue(zoomed2x.width in 405..415)
        assertTrue(zoomed2x.height in 405..415)
        assertTrue(zoomed2x.left >= 0 && zoomed2x.left + zoomed2x.width <= 1024)
        assertTrue(zoomed2x.top >= 0 && zoomed2x.top + zoomed2x.height <= 1024)
    }
}
