package com.taha.aegis

import com.taha.aegis.guard.LinkGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkGuardTest {

    @Test
    fun plainHttpsLinkIsNotFlagged() {
        val verdict = LinkGuard.check("https://www.example.com/articles/security")
        assertFalse(verdict.suspicious)
        assertEquals(0, verdict.score)
    }

    @Test
    fun httpIpAddressIsSuspicious() {
        val verdict = LinkGuard.check("http://192.168.10.4/login")
        assertTrue(verdict.suspicious)
        assertTrue(verdict.reasons.any { it.contains("IP address") })
        assertTrue(verdict.reasons.any { it.contains("Not encrypted") })
    }

    @Test
    fun punycodeAndBaitWordsScoreHigh() {
        val verdict = LinkGuard.check("https://xn--paypal-3ve.com/verify/account")
        assertTrue(verdict.suspicious)
        assertTrue(verdict.reasons.any { it.contains("Punycode") })
        assertTrue(verdict.reasons.any { it.contains("bait") })
    }

    @Test
    fun shortenedLinkIsNoted() {
        val verdict = LinkGuard.check("https://bit.ly/3xyzabc")
        assertTrue(verdict.reasons.any { it.contains("Shortened") })
    }

    @Test
    fun executableLinkIsSuspicious() {
        val verdict = LinkGuard.check("https://cdn.example.org/download/app.apk")
        assertTrue(verdict.suspicious)
        assertTrue(verdict.reasons.any { it.contains("executable") })
    }

    @Test
    fun findLinksDeduplicatesAndIgnoresPlainText() {
        val links = LinkGuard.findLinks(
            "Check https://example.com and https://example.com again, or http://bad.example/x"
        )
        assertEquals(listOf("https://example.com", "http://bad.example/x"), links)
    }
}
