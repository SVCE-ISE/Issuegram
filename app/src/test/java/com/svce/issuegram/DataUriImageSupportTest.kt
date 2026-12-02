package com.svce.issuegram

import com.svce.issuegram.util.DataUriCodec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataUriImageSupportTest {

    @Test
    fun encodeAndDecodeJpeg_roundTripsExactBytes() {
        val sampleJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4)

        val dataUri = DataUriCodec.encodeJpeg(sampleJpeg)
        assertNotNull(dataUri)
        assertTrue(DataUriCodec.isDataUri(dataUri))
        assertTrue(dataUri!!.startsWith("data:image/jpeg;base64,"))

        val decoded = DataUriCodec.decode(dataUri)
        assertNotNull(decoded)
        assertEquals("image/jpeg", decoded!!.mimeType)
        assertArrayEquals(sampleJpeg, decoded.bytes)
    }

    @Test
    fun encodeJpeg_rejectsEmptyOrOversizedPayload() {
        assertNull(DataUriCodec.encodeJpeg(ByteArray(0)))

        val oversized = ByteArray(DataUriCodec.MAX_FIRESTORE_INLINE_IMAGE_BYTES + 1) { 1 }
        assertNull(DataUriCodec.encodeJpeg(oversized))

        val exactLimit = ByteArray(DataUriCodec.MAX_FIRESTORE_INLINE_IMAGE_BYTES) { 2 }
        assertNotNull(DataUriCodec.encodeJpeg(exactLimit))
    }

    @Test
    fun decode_rejectsMalformedAndNonDataUris() {
        assertFalse(DataUriCodec.isDataUri(null))
        assertFalse(DataUriCodec.isDataUri("https://example.com/photo.jpg"))
        assertFalse(DataUriCodec.isDataUri("file:///data/user/0/app/photo.jpg"))

        assertNull(DataUriCodec.decode("https://example.com/photo.jpg"))
        assertNull(DataUriCodec.decode("data:image/jpeg,notbase64"))
        assertNull(DataUriCodec.decode("data:image/jpeg;base64,"))
        assertNull(DataUriCodec.decode("data:image/jpeg;base64,!!!not-valid-base64!!!"))
    }

    @Test
    fun cacheKey_isCompactDeterministicAndDistinct() {
        val uri1 = DataUriCodec.encodeJpeg(byteArrayOf(1, 2, 3))!!
        val uri2 = DataUriCodec.encodeJpeg(byteArrayOf(1, 2, 4))!!

        val key1a = DataUriCodec.cacheKey(uri1)
        val key1b = DataUriCodec.cacheKey(uri1)
        val key2 = DataUriCodec.cacheKey(uri2)

        assertEquals(key1a, key1b)
        assertNotEquals(key1a, key2)
        assertTrue(key1a.startsWith("data_uri_"))
        assertEquals("data_uri_".length + 64, key1a.length)
    }
}
