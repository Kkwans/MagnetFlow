package com.magnetflow.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64

class HtmlObfuscationDecoderTest {

    @Test
    fun decodesBase64DecodeShell() {
        val inner = """<div class="search-item"><a href="magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567">Ubuntu</a></div>"""
        val b64 = Base64.getEncoder().encodeToString(inner.toByteArray(StandardCharsets.UTF_8))
        val wrapped = """<html><body><script>document.write(Base64.decode("$b64"));</script></body></html>"""

        val decoded = HtmlObfuscationDecoder.decode(wrapped)
        assertTrue(decoded.contains("search-item"))
        assertTrue(decoded.contains("0123456789abcdef0123456789abcdef01234567"))
    }

    @Test
    fun decodesAtobDecodeUriComponentShell() {
        val inner = """<div class="ssbox">测试电影 4K 100%</div>"""
        val encoded = URLEncoder.encode(inner, StandardCharsets.UTF_8.name()).replace("+", "%20")
        val b64 = Base64.getEncoder().encodeToString(encoded.toByteArray(StandardCharsets.UTF_8))
        val wrapped = """<script>document.write(decodeURIComponent(window.atob('$b64')))</script>"""

        val decoded = HtmlObfuscationDecoder.decode(wrapped)
        assertTrue(decoded.contains("测试电影 4K 100%"))
    }

    @Test
    fun leavesPlainHtmlUntouched() {
        val plain = "<html><body><div>Plain content</div></body></html>"
        assertEquals(plain, HtmlObfuscationDecoder.decode(plain))
    }
}
