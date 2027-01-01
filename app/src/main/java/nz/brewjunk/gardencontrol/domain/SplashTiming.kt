package nz.brewjunk.gardencontrol.domain

/**
 * Pure Kotlin timing helpers for the animated botanical splash screen.
 */
object SplashTiming {
    const val DEFAULT_FALLBACK_REVEAL_MILLIS: Long = 8_000L
    const val POST_VIDEO_BUFFER_MILLIS: Long = 1_000L
    const val MAX_FALLBACK_REVEAL_MILLIS: Long = 30_000L

    /**
     * Computes the safety deadline before revealing the Continue button:
     * returns `durationMs + 1_000L` for positive durations, clamped to `30_000L`,
     * or `8_000L` when [durationMs] is null or non-positive.
     */
    fun computeFallbackRevealMillis(durationMs: Int?): Long {
        if (durationMs == null || durationMs <= 0) {
            return DEFAULT_FALLBACK_REVEAL_MILLIS
        }
        return (durationMs.toLong() + POST_VIDEO_BUFFER_MILLIS)
            .coerceAtMost(MAX_FALLBACK_REVEAL_MILLIS)
    }
}
