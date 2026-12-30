package com.magnetflow.core.torrent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ByteRangeParserTest {
    @Test
    fun parsesClosedOpenAndSuffixRanges() {
        assertEquals(ByteRange(0, 99), ByteRangeParser.parse("bytes=0-99", 1000))
        assertEquals(ByteRange(500, 999), ByteRangeParser.parse("bytes=500-", 1000))
        assertEquals(ByteRange(900, 999), ByteRangeParser.parse("bytes=-100", 1000))
        assertEquals(ByteRange(0, 999), ByteRangeParser.parse("bytes=0-5000", 1000))
        assertEquals(100L, ByteRangeParser.parse("bytes=0-99", 1000)?.contentLength)
    }

    @Test
    fun rejectsInvalidRanges() {
        assertNull(ByteRangeParser.parse(null, 1000))
        assertNull(ByteRangeParser.parse("bytes=1000-", 1000))
        assertNull(ByteRangeParser.parse("bytes=200-100", 1000))
        assertNull(ByteRangeParser.parse("items=0-10", 1000))
        assertNull(ByteRangeParser.parse("bytes=0-10", 0))
    }
}
