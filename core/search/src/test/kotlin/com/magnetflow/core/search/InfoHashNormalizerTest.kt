package com.magnetflow.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InfoHashNormalizerTest {

    @Test
    fun extractsAndLowercasesHexHashFromMagnetAndUrl() {
        val hex = "0123456789ABCDEF0123456789ABCDEF01234567"
        assertEquals(hex.lowercase(), InfoHashNormalizer.extractInfoHash("magnet:?xt=urn:btih:$hex&dn=Test"))
        assertEquals(hex.lowercase(), InfoHashNormalizer.extractInfoHash("https://example.com/hash/$hex.html"))
        assertEquals(hex.lowercase(), InfoHashNormalizer.extractInfoHash(hex))
        assertNull(InfoHashNormalizer.extractInfoHash("not a valid hash"))
    }

    @Test
    fun decodesRfc4648Base32To40CharHex() {
        // 20 zero bytes in Base32 is 32 'A' characters
        assertEquals(
            "0000000000000000000000000000000000000000",
            InfoHashNormalizer.extractInfoHash("magnet:?xt=urn:btih:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"),
        )
        // Known vector: bytes 0x00..0x13
        val base32 = "AAAQEAYEAUDAOCAJBIFQYDIOB4IBCEQT"
        val extracted = InfoHashNormalizer.extractInfoHash(base32)
        assertNotNull(extracted)
        assertEquals(40, extracted?.length)
        assertEquals("000102030405060708090a0b0c0d0e0f10111213", extracted)
    }

    @Test
    fun buildsMagnetUriWithDisplayNameAndTrackers() {
        val hash = "abcdef0123456789abcdef0123456789abcdef01"
        val uri = InfoHashNormalizer.toMagnetUri(hash, displayName = "Interstellar 4K")
        assertTrue(uri.startsWith("magnet:?xt=urn:btih:$hash"))
        assertTrue(uri.contains("dn=Interstellar+4K"))
        assertTrue(uri.contains("tr=udp%3A%2F%2F"))
        assertEquals("Interstellar 4K", InfoHashNormalizer.extractDisplayName(uri))
    }

    @Test
    fun parsesCommonByteSizes() {
        assertEquals(1024L, InfoHashNormalizer.parseSizeBytes("1 KB"))
        assertEquals((2.5 * 1024 * 1024 * 1024).toLong(), InfoHashNormalizer.parseSizeBytes("2.5 GB"))
        assertEquals((750.0 * 1024 * 1024).toLong(), InfoHashNormalizer.parseSizeBytes("750MB"))
        assertEquals((1.0 * 1024 * 1024 * 1024 * 1024).toLong(), InfoHashNormalizer.parseSizeBytes("1 TiB"))
        assertEquals(0L, InfoHashNormalizer.parseSizeBytes("unknown"))
    }
}
