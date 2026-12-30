package com.magnetflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ClipboardMonitorTest {

    @Before
    fun setup() {
        ClipboardMonitor.reset()
    }

    @Test
    fun ignoresInternalCopy() {
        val hash = "0123456789abcdef0123456789abcdef01234567"
        val magnet = "magnet:?xt=urn:btih:$hash&dn=Ubuntu"

        ClipboardMonitor.recordInternalCopy(hash)
        assertNull(ClipboardMonitor.detectExternalMagnet(magnet))
    }

    @Test
    fun detectsExternalMagnetOnce() {
        val hash = "abcdefabcdefabcdefabcdefabcdefabcdefabcd"
        val magnet = "magnet:?xt=urn:btih:$hash&dn=Test"

        val detected = ClipboardMonitor.detectExternalMagnet(magnet)
        assertNotNull(detected)
        assertEquals(hash, detected?.infoHash)

        ClipboardMonitor.dismissHash(hash)
        assertNull(ClipboardMonitor.detectExternalMagnet(magnet))
    }
}
