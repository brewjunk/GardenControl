package nz.brewjunk.gardencontrol.domain

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

class PayloadTooLargeException(message: String) : IOException(message)

/**
 * Pure-Kotlin security helpers (zero `android.*` imports) for secret redaction,
 * bounded HTTP stream reading, image dimension validation, and filename sanitization.
 */
object SecurityUtils {
    const val MAX_TILE_BYTES: Int = 2 * 1024 * 1024
    const val MAX_NOMINATIM_BYTES: Int = 256 * 1024
    const val MAX_INLINE_IMAGE_BYTES: Int = 10 * 1024 * 1024
    const val MAX_TILE_DIMENSION_PX: Int = 2048
    const val MAX_INLINE_IMAGE_DIMENSION_PX: Int = 4096
    const val MAX_SOURCE_IMAGE_DIMENSION_PX: Int = 16_384
    const val MAX_SOURCE_IMAGE_PIXELS: Long = 100_000_000L
    const val MAX_FILE_PREFIX_LENGTH: Int = 40

    private val SENSITIVE_QUERY_PARAM_REGEX = Regex(
        pattern = """([?&](?:api[_-]?key|access[_-]?token|auth|secret|sig|api|key|token)=)[^&\s#]+""",
        option = RegexOption.IGNORE_CASE,
    )
    private val UNSAFE_PREFIX_CHARS_REGEX = Regex("[^a-zA-Z0-9_-]")

    fun redactSensitiveUrlParams(input: String): String =
        SENSITIVE_QUERY_PARAM_REGEX.replace(input) { match ->
            "${match.groupValues[1]}[REDACTED]"
        }

    fun readBoundedBytes(
        input: InputStream,
        maxBytes: Int,
        contentLength: Long = -1L,
    ): ByteArray {
        require(maxBytes > 0) { "maxBytes must be positive." }
        if (contentLength > maxBytes.toLong()) {
            throw PayloadTooLargeException("Response exceeds maximum allowed size of $maxBytes bytes.")
        }
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var totalRead = 0
        while (true) {
            val remaining = maxBytes - totalRead
            val toRead = minOf(buffer.size, remaining + 1)
            val read = input.read(buffer, 0, toRead)
            if (read == -1) break
            totalRead += read
            if (totalRead > maxBytes) {
                throw PayloadTooLargeException("Response exceeds maximum allowed size of $maxBytes bytes.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    fun isValidImageDimensions(
        width: Int,
        height: Int,
        maxWidth: Int,
        maxHeight: Int,
        maxPixels: Long = MAX_SOURCE_IMAGE_PIXELS,
    ): Boolean {
        if (width <= 0 || height <= 0) return false
        if (maxWidth <= 0 || maxHeight <= 0 || maxPixels <= 0L) return false
        if (width > maxWidth || height > maxHeight) return false
        return width.toLong() * height.toLong() <= maxPixels
    }

    fun sanitizeFilePrefix(
        prefix: String,
        fallback: String,
        maxLength: Int = MAX_FILE_PREFIX_LENGTH,
    ): String {
        val safeMax = maxLength.coerceAtLeast(1)
        val cleaned = prefix
            .replace(UNSAFE_PREFIX_CHARS_REGEX, "_")
            .take(safeMax)
            .trim('_')
        return cleaned.ifEmpty { fallback }
    }
}
