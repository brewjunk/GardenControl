package nz.brewjunk.gardencontrol.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class SecurityUtilsTest {

    @Test
    fun redactSensitiveUrlParams_stripsApiKeyAndTokenValues() {
        val url = "https://basemaps.linz.govt.nz/v1/tiles/aerial/20/1/2.webp?api=secret123&key=abc_456&token=tok-789&zoom=20"
        val redacted = SecurityUtils.redactSensitiveUrlParams(url)

        assertEquals(
            "https://basemaps.linz.govt.nz/v1/tiles/aerial/20/1/2.webp?api=[REDACTED]&key=[REDACTED]&token=[REDACTED]&zoom=20",
            redacted,
        )
    }

    @Test
    fun redactSensitiveUrlParams_isCaseInsensitiveAndLeavesUnrelatedParams() {
        val message = "Failed GET https://example.com/path?API=MyKey&api_key=k1&apikey=k2&access_token=t1&auth=a1&secret=s1&sig=sg1&q=12+Main+St#frag"
        val redacted = SecurityUtils.redactSensitiveUrlParams(message)

        assertEquals(
            "Failed GET https://example.com/path?API=[REDACTED]&api_key=[REDACTED]&apikey=[REDACTED]&access_token=[REDACTED]&auth=[REDACTED]&secret=[REDACTED]&sig=[REDACTED]&q=12+Main+St#frag",
            redacted,
        )
    }

    @Test
    fun readBoundedBytes_returnsPayloadWithinLimit() {
        val payload = "hello garden".toByteArray(Charsets.UTF_8)
        val result = SecurityUtils.readBoundedBytes(ByteArrayInputStream(payload), maxBytes = payload.size)

        assertArrayEquals(payload, result)
    }

    @Test(expected = PayloadTooLargeException::class)
    fun readBoundedBytes_rejectsOversizedContentLengthBeforeReading() {
        val payload = ByteArray(4)
        SecurityUtils.readBoundedBytes(
            input = ByteArrayInputStream(payload),
            maxBytes = 10,
            contentLength = 11L,
        )
    }

    @Test(expected = PayloadTooLargeException::class)
    fun readBoundedBytes_rejectsStreamExceedingLimit() {
        val payload = ByteArray(1024) { 1 }
        SecurityUtils.readBoundedBytes(
            input = ByteArrayInputStream(payload),
            maxBytes = 512,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun readBoundedBytes_rejectsNonPositiveLimit() {
        SecurityUtils.readBoundedBytes(ByteArrayInputStream(ByteArray(0)), maxBytes = 0)
    }

    @Test
    fun isValidImageDimensions_enforcesBoundsAndPixelCap() {
        assertTrue(SecurityUtils.isValidImageDimensions(512, 512, 2048, 2048))
        assertFalse(SecurityUtils.isValidImageDimensions(0, 512, 2048, 2048))
        assertFalse(SecurityUtils.isValidImageDimensions(512, -1, 2048, 2048))
        assertFalse(SecurityUtils.isValidImageDimensions(2049, 512, 2048, 2048))
        assertFalse(SecurityUtils.isValidImageDimensions(10_001, 10_001, 20_000, 20_000, maxPixels = 100_000_000L))
        assertFalse(
            SecurityUtils.isValidImageDimensions(
                width = SecurityUtils.MAX_SOURCE_IMAGE_DIMENSION_PX + 1,
                height = 1,
                maxWidth = SecurityUtils.MAX_SOURCE_IMAGE_DIMENSION_PX,
                maxHeight = SecurityUtils.MAX_SOURCE_IMAGE_DIMENSION_PX,
            ),
        )
    }

    @Test
    fun sanitizeFilePrefix_stripsUnsafeCharsAndCapsLength() {
        assertEquals("my_plant_1", SecurityUtils.sanitizeFilePrefix("my/plant:1", "plants"))
        assertEquals("plants", SecurityUtils.sanitizeFilePrefix("///", "plants"))
        val longPrefix = "a".repeat(80)
        assertEquals(40, SecurityUtils.sanitizeFilePrefix(longPrefix, "plants").length)
    }
}
