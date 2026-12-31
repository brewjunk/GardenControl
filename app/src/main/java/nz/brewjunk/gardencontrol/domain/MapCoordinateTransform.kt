package nz.brewjunk.gardencontrol.domain

import kotlin.math.max

/**
 * Pure JVM coordinate math for a [ContentScale.Fit] map image rendered centered inside a viewport
 * with zoom around viewport center and pan translation.
 */
data class MapRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height

    fun contains(x: Float, y: Float): Boolean =
        width > 0f && height > 0f && x in left..right && y in top..bottom
}

data class MapPoint(
    val x: Float,
    val y: Float,
)

data class NormalizedMapPoint(
    val mapX: Float,
    val mapY: Float,
)

data class MapViewportTransform(
    val scale: Float = MIN_SCALE,
    val panX: Float = 0f,
    val panY: Float = 0f,
) {
    companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 5f
    }
}

object MapCoordinateTransform {
    /**
     * Computes the exact rendered image bounds for `ContentScale.Fit` centered inside a container.
     */
    fun computeFitImageRect(
        containerWidth: Float,
        containerHeight: Float,
        imageAspectRatio: Float,
    ): MapRect {
        if (containerWidth <= 0f || containerHeight <= 0f) {
            return MapRect(0f, 0f, 0f, 0f)
        }
        val safeAspect = if (imageAspectRatio.isFinite() && imageAspectRatio > 0f) {
            imageAspectRatio
        } else {
            1f
        }
        val containerAspect = containerWidth / containerHeight
        return if (safeAspect > containerAspect) {
            val fitWidth = containerWidth
            val fitHeight = containerWidth / safeAspect
            MapRect(
                left = 0f,
                top = (containerHeight - fitHeight) / 2f,
                width = fitWidth,
                height = fitHeight,
            )
        } else {
            val fitHeight = containerHeight
            val fitWidth = containerHeight * safeAspect
            MapRect(
                left = (containerWidth - fitWidth) / 2f,
                top = 0f,
                width = fitWidth,
                height = fitHeight,
            )
        }
    }

    /**
     * Clamps scale to [MapViewportTransform.MIN_SCALE]..[MapViewportTransform.MAX_SCALE] and pan
     * offsets so the scaled image cannot be dragged past the viewport edges.
     */
    fun clampTransform(
        transform: MapViewportTransform,
        containerWidth: Float,
        containerHeight: Float,
        imageAspectRatio: Float,
    ): MapViewportTransform {
        val clampedScale = transform.scale
            .takeIf { it.isFinite() }
            ?.coerceIn(MapViewportTransform.MIN_SCALE, MapViewportTransform.MAX_SCALE)
            ?: MapViewportTransform.MIN_SCALE

        if (containerWidth <= 0f || containerHeight <= 0f) {
            return MapViewportTransform(scale = clampedScale, panX = 0f, panY = 0f)
        }

        val fitRect = computeFitImageRect(containerWidth, containerHeight, imageAspectRatio)
        val scaledWidth = fitRect.width * clampedScale
        val scaledHeight = fitRect.height * clampedScale

        val maxPanX = max(0f, (scaledWidth - containerWidth) / 2f)
        val maxPanY = max(0f, (scaledHeight - containerHeight) / 2f)

        val safePanX = transform.panX.takeIf { it.isFinite() } ?: 0f
        val safePanY = transform.panY.takeIf { it.isFinite() } ?: 0f

        return MapViewportTransform(
            scale = clampedScale,
            panX = safePanX.coerceIn(-maxPanX, maxPanX),
            panY = safePanY.coerceIn(-maxPanY, maxPanY),
        )
    }

    /**
     * Applies a pinch-zoom + pan gesture anchored at [centroid] in viewport coordinates and clamps
     * the resulting transform to valid bounds.
     */
    fun applyGesture(
        current: MapViewportTransform,
        zoomFactor: Float,
        panDeltaX: Float,
        panDeltaY: Float,
        centroid: MapPoint,
        containerWidth: Float,
        containerHeight: Float,
        imageAspectRatio: Float,
    ): MapViewportTransform {
        val safeZoom = zoomFactor.takeIf { it.isFinite() && it > 0f } ?: 1f
        val oldScale = current.scale.coerceIn(
            MapViewportTransform.MIN_SCALE,
            MapViewportTransform.MAX_SCALE,
        )
        val newScale = (oldScale * safeZoom).coerceIn(
            MapViewportTransform.MIN_SCALE,
            MapViewportTransform.MAX_SCALE,
        )
        val scaleRatio = newScale / oldScale
        val pivotX = containerWidth / 2f
        val pivotY = containerHeight / 2f

        val rawPanX = (centroid.x - pivotX) * (1f - scaleRatio) + current.panX * scaleRatio + panDeltaX
        val rawPanY = (centroid.y - pivotY) * (1f - scaleRatio) + current.panY * scaleRatio + panDeltaY

        return clampTransform(
            transform = MapViewportTransform(scale = newScale, panX = rawPanX, panY = rawPanY),
            containerWidth = containerWidth,
            containerHeight = containerHeight,
            imageAspectRatio = imageAspectRatio,
        )
    }

    /**
     * Maps normalized image coordinates `(0..1, 0..1)` to viewport pixel coordinates, matching
     * Compose `graphicsLayer` scaling around container center followed by `(panX, panY)` translation.
     */
    fun normalizedToViewport(
        normalized: NormalizedMapPoint,
        containerWidth: Float,
        containerHeight: Float,
        imageAspectRatio: Float,
        transform: MapViewportTransform,
    ): MapPoint {
        val fitRect = computeFitImageRect(containerWidth, containerHeight, imageAspectRatio)
        val clampedX = normalized.mapX.coerceIn(0f, 1f)
        val clampedY = normalized.mapY.coerceIn(0f, 1f)

        val localX = fitRect.left + clampedX * fitRect.width
        val localY = fitRect.top + clampedY * fitRect.height

        val pivotX = containerWidth / 2f
        val pivotY = containerHeight / 2f

        return MapPoint(
            x = pivotX + (localX - pivotX) * transform.scale + transform.panX,
            y = pivotY + (localY - pivotY) * transform.scale + transform.panY,
        )
    }

    /**
     * Converts a viewport tap coordinate back into normalized `(0..1, 0..1)` image coordinates.
     * Returns `null` when the tap falls in letterbox/pillarbox margins outside the rendered image.
     */
    fun viewportToNormalizedOrNull(
        viewportPoint: MapPoint,
        containerWidth: Float,
        containerHeight: Float,
        imageAspectRatio: Float,
        transform: MapViewportTransform,
    ): NormalizedMapPoint? {
        val fitRect = computeFitImageRect(containerWidth, containerHeight, imageAspectRatio)
        if (fitRect.width <= 0f || fitRect.height <= 0f || transform.scale <= 0f) return null

        val pivotX = containerWidth / 2f
        val pivotY = containerHeight / 2f

        val localX = pivotX + (viewportPoint.x - pivotX - transform.panX) / transform.scale
        val localY = pivotY + (viewportPoint.y - pivotY - transform.panY) / transform.scale

        if (!fitRect.contains(localX, localY)) return null

        val normX = ((localX - fitRect.left) / fitRect.width).coerceIn(0f, 1f)
        val normY = ((localY - fitRect.top) / fitRect.height).coerceIn(0f, 1f)
        return NormalizedMapPoint(mapX = normX, mapY = normY)
    }

    /**
     * Converts a viewport point into normalized image coordinates, clamping points outside the
     * image bounds to the nearest edge in `[0f, 1f]`.
     */
    fun viewportToNormalizedClamped(
        viewportPoint: MapPoint,
        containerWidth: Float,
        containerHeight: Float,
        imageAspectRatio: Float,
        transform: MapViewportTransform,
    ): NormalizedMapPoint {
        val fitRect = computeFitImageRect(containerWidth, containerHeight, imageAspectRatio)
        if (fitRect.width <= 0f || fitRect.height <= 0f || transform.scale <= 0f) {
            return NormalizedMapPoint(0.5f, 0.5f)
        }

        val pivotX = containerWidth / 2f
        val pivotY = containerHeight / 2f

        val localX = pivotX + (viewportPoint.x - pivotX - transform.panX) / transform.scale
        val localY = pivotY + (viewportPoint.y - pivotY - transform.panY) / transform.scale

        val normX = ((localX - fitRect.left) / fitRect.width).coerceIn(0f, 1f)
        val normY = ((localY - fitRect.top) / fitRect.height).coerceIn(0f, 1f)
        return NormalizedMapPoint(mapX = normX, mapY = normY)
    }
}
