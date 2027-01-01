package nz.brewjunk.gardencontrol.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SplashTimingTest {

    @Test
    fun computeFallbackRevealMillis_nullOrNonPositive_returnsDefault() {
        assertEquals(8_000L, SplashTiming.computeFallbackRevealMillis(null))
        assertEquals(8_000L, SplashTiming.computeFallbackRevealMillis(0))
        assertEquals(8_000L, SplashTiming.computeFallbackRevealMillis(-500))
    }

    @Test
    fun computeFallbackRevealMillis_positiveDuration_addsOneSecondBuffer() {
        assertEquals(1_001L, SplashTiming.computeFallbackRevealMillis(1))
        assertEquals(5_500L, SplashTiming.computeFallbackRevealMillis(4_500))
        assertEquals(11_000L, SplashTiming.computeFallbackRevealMillis(10_000))
    }

    @Test
    fun computeFallbackRevealMillis_longDuration_clampsToThirtySeconds() {
        assertEquals(30_000L, SplashTiming.computeFallbackRevealMillis(29_000))
        assertEquals(30_000L, SplashTiming.computeFallbackRevealMillis(35_000))
        assertEquals(30_000L, SplashTiming.computeFallbackRevealMillis(Int.MAX_VALUE))
    }
}
