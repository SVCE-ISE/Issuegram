package com.svce.issuegram.util

import android.net.Uri
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.request.Options
import java.security.MessageDigest
import java.util.Base64
import okio.Buffer

/**
 * Codec for compact inline `data:image/...;base64,...` photo URIs used as a cross-device fallback
 * when Firebase Cloud Storage is unavailable or unprovisioned.
 */
object DataUriCodec {
    /**
     * Keep raw JPEG bytes <= 220 KB (~293 KB Base64) so the full Firestore document stays well
     * below Firestore's 1 MiB limit and syncs quickly across all users' feeds.
     */
    const val MAX_FIRESTORE_INLINE_IMAGE_BYTES = 220 * 1024

    private const val DATA_PREFIX = "data:"
    private const val BASE64_MARKER = ";base64,"

    data class DecodedDataUri(
        val mimeType: String?,
        val bytes: ByteArray
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is DecodedDataUri) return false
            return mimeType == other.mimeType && bytes.contentEquals(other.bytes)
        }

        override fun hashCode(): Int {
            var result = mimeType?.hashCode() ?: 0
            result = 31 * result + bytes.contentHashCode()
            return result
        }
    }

    fun isDataUri(uri: String?): Boolean = uri != null && uri.startsWith(DATA_PREFIX, ignoreCase = true)

    fun encodeJpeg(bytes: ByteArray): String? {
        if (bytes.isEmpty() || bytes.size > MAX_FIRESTORE_INLINE_IMAGE_BYTES) return null
        val encoded = Base64.getEncoder().encodeToString(bytes)
        return "data:image/jpeg;base64,$encoded"
    }

    fun decode(dataUri: String): DecodedDataUri? {
        if (!isDataUri(dataUri)) return null
        val markerIdx = dataUri.indexOf(BASE64_MARKER, startIndex = DATA_PREFIX.length, ignoreCase = true)
        if (markerIdx < 0) return null

        val mimeType = dataUri.substring(DATA_PREFIX.length, markerIdx).trim().ifEmpty { null }
        val payload = dataUri.substring(markerIdx + BASE64_MARKER.length).filterNot { it.isWhitespace() }
        if (payload.isEmpty()) return null

        val bytes = try {
            Base64.getDecoder().decode(payload)
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (bytes.isEmpty()) return null
        return DecodedDataUri(mimeType = mimeType, bytes = bytes)
    }

    fun cacheKey(dataUri: String): String {
        // Sample fixed O(1) windows (length + head/mid/tail) so Coil's main-thread Keyer
        // never allocates or hashes a 200-300 KB byte array while scrolling.
        val len = dataUri.length
        val sample = if (len <= 256) {
            dataUri
        } else {
            val midStart = (len / 2 - 32).coerceAtLeast(0)
            buildString(220) {
                append(len)
                append(':')
                append(dataUri, 0, 64)
                append(':')
                append(dataUri, midStart, midStart + 64)
                append(':')
                append(dataUri, len - 64, len)
            }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(sample.toByteArray(Charsets.UTF_8))
        val hex = buildString(digest.size * 2) {
            for (b in digest) {
                val v = b.toInt() and 0xFF
                append(HEX_CHARS[v ushr 4])
                append(HEX_CHARS[v and 0x0F])
            }
        }
        return "data_uri_$hex"
    }

    private const val HEX_CHARS = "0123456789abcdef"
}

/**
 * Generates a compact SHA-256 memory cache key for `data:` URIs so Coil does not retain
 * multi-hundred-kilobyte Base64 strings as HashMap keys.
 */
class DataUriKeyer : Keyer<Uri> {
    override fun key(data: Uri, options: Options): String? {
        if (!"data".equals(data.scheme, ignoreCase = true)) return null
        return DataUriCodec.cacheKey(data.toString())
    }
}

/**
 * Coil 2.x [Fetcher] that decodes `data:image/...;base64,...` URIs off the main thread so
 * Coil's standard decoders can subsample and memory-cache them cleanly.
 */
class DataUriFetcher(
    private val data: Uri,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val decoded = DataUriCodec.decode(data.toString())
            ?: throw IllegalArgumentException("Invalid base64 image data URI")
        val buffer = Buffer().write(decoded.bytes)
        return SourceResult(
            source = ImageSource(source = buffer, context = options.context),
            mimeType = decoded.mimeType,
            dataSource = DataSource.MEMORY
        )
    }

    class Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (!"data".equals(data.scheme, ignoreCase = true)) return null
            return DataUriFetcher(data, options)
        }
    }
}
