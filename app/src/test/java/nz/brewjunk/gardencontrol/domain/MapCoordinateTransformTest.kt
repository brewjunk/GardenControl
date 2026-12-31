package nz.brewjunk.gardencontrol.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MapCoordinateTransformTest {
    @Test
    fun computeFitImageRect_letterboxesWideImageInPortraitContainer() {
        val rect = MapCoordinateTransform.computeFitImageRect(
            containerWidth = 400f,
            containerHeight = 800f,
            imageAspectRatio = 2f,
        )

        assertEquals(0f, rect.left, 0.01f)
        assertEquals(300f, rect.top, 0.01f)
        assertEquals(400f, rect.width, 0.01f)
        assertEquals(200f, rect.height, 0.01f)
    }

    @Test
    fun computeFitImageRect_pillarboxesTallImageInLandscapeContainer() {
        val rect = MapCoordinateTransform.computeFitImageRect(
            containerWidth = 1000f,
            containerHeight = 500f,
            imageAspectRatio = 0.5f,
        )

        assertEquals(375f, rect.left, 0.01f)
        assertEquals(0f, rect.top, 0.01f)
        assertEquals(250f, rect.width, 0.01f)
        assertEquals(500f, rect.height, 0.01f)
    }

    @Test
    fun roundTripNormalizedCoordinates_staysLockedAcrossZoomPanAndAspectRatios() {
        val testCases = listOf(
            Triple(400f, 800f, 16f / 9f),
            Triple(1080f, 720f, 3f / 4f),
            Triple(900f, 900f, 1f),
        )
        val transforms = listOf(
            MapViewportTransform(scale = 1f, panX = 0f, panY = 0f),
            MapViewportTransform(scale = 2.5f, panX = 85f, panY = -60f),
            MapViewportTransform(scale = 5f, panX = -180f, panY = 120f),
        )
        val samplePoints = listOf(
            NormalizedMapPoint(0f, 0f),
            NormalizedMapPoint(0.25f, 0.75f),
            NormalizedMapPoint(0.5f, 0.5f),
            NormalizedMapPoint(0.92f, 0.13f),
            NormalizedMapPoint(1f, 1f),
        )

        for ((width, height, aspect) in testCases) {
            for (rawTransform in transforms) {
                val transform = MapCoordinateTransform.clampTransform(rawTransform, width, height, aspect)
                for (expected in samplePoints) {
                    val viewport = MapCoordinateTransform.normalizedToViewport(
                        normalized = expected,
                        containerWidth = width,
                        containerHeight = height,
                        imageAspectRatio = aspect,
                        transform = transform,
                    )
                    val actual = MapCoordinateTransform.viewportToNormalizedOrNull(
                        viewportPoint = viewport,
                        containerWidth = width,
                        containerHeight = height,
                        imageAspectRatio = aspect,
                        transform = transform,
                    )
                    assertNotNull("Expected point $expected to remain inside fit rect", actual)
                    assertEquals(expected.mapX, actual!!.mapX, 0.0005f)
                    assertEquals(expected.mapY, actual.mapY, 0.0005f)
                }
            }
        }
    }

    @Test
    fun viewportToNormalized_rejectsLetterboxMarginAndClampsInClampedMode() {
        // Container 400x800, 2:1 image => fit rect is top=300..500, left=0..400
        val identity = MapViewportTransform()

        val outsideTopTap = MapPoint(x = 200f, y = 100f)
        assertNull(
            MapCoordinateTransform.viewportToNormalizedOrNull(
                viewportPoint = outsideTopTap,
                containerWidth = 400f,
                containerHeight = 800f,
                imageAspectRatio = 2f,
                transform = identity,
            ),
        )

        val clamped = MapCoordinateTransform.viewportToNormalizedClamped(
            viewportPoint = outsideTopTap,
            containerWidth = 400f,
            containerHeight = 800f,
            imageAspectRatio = 2f,
            transform = identity,
        )
        assertEquals(0.5f, clamped.mapX, 0.001f)
        assertEquals(0f, clamped.mapY, 0.001f)
    }

    @Test
    fun clampTransform_restrictsScaleAndPreventsPanningPastImageBounds() {
        // Container 400x800, 2:1 image => fit rect 400x200
        val at1x = MapCoordinateTransform.clampTransform(
            transform = MapViewportTransform(scale = 0.5f, panX = 120f, panY = -90f),
            containerWidth = 400f,
            containerHeight = 800f,
            imageAspectRatio = 2f,
        )
        assertEquals(1f, at1x.scale, 0.001f)
        assertEquals(0f, at1x.panX, 0.001f)
        assertEquals(0f, at1x.panY, 0.001f)

        // At 5x zoom, scaled image is 2000x1000 inside 400x800 => maxPanX = 800, maxPanY = 100
        val atMaxZoom = MapCoordinateTransform.clampTransform(
            transform = MapViewportTransform(scale = 9f, panX = 1500f, panY = -500f),
            containerWidth = 400f,
            containerHeight = 800f,
            imageAspectRatio = 2f,
        )
        assertEquals(5f, atMaxZoom.scale, 0.001f)
        assertEquals(800f, atMaxZoom.panX, 0.001f)
        assertEquals(-100f, atMaxZoom.panY, 0.001f)
    }

    @Test
    fun applyGesture_keepsPinchCentroidAnchoredOnSameNormalizedPoint() {
        val width = 800f
        val height = 600f
        val aspect = 4f / 3f
        val start = MapViewportTransform(scale = 1.5f, panX = 20f, panY = -10f)
        val centroid = MapPoint(x = 520f, y = 260f)

        val beforeNorm = MapCoordinateTransform.viewportToNormalizedOrNull(
            viewportPoint = centroid,
            containerWidth = width,
            containerHeight = height,
            imageAspectRatio = aspect,
            transform = start,
        )!!

        val updated = MapCoordinateTransform.applyGesture(
            current = start,
            zoomFactor = 1.6f,
            panDeltaX = 0f,
            panDeltaY = 0f,
            centroid = centroid,
            containerWidth = width,
            containerHeight = height,
            imageAspectRatio = aspect,
        )

        val afterNorm = MapCoordinateTransform.viewportToNormalizedOrNull(
            viewportPoint = centroid,
            containerWidth = width,
            containerHeight = height,
            imageAspectRatio = aspect,
            transform = updated,
        )!!

        assertEquals(beforeNorm.mapX, afterNorm.mapX, 0.001f)
        assertEquals(beforeNorm.mapY, afterNorm.mapY, 0.001f)
    }
}
