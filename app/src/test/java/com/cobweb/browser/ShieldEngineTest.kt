package com.cobweb.browser

import com.cobweb.browser.shield.ShieldEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShieldEngineTest {
    private val engine = ShieldEngine(setOf("doubleclick.net", "tracker.com", "ads.example.com"))

    @Test fun matchesExactAndParentSuffixes() {
        assertTrue(engine.isBlocked("doubleclick.net"))
        assertTrue(engine.isBlocked("pagead2.doubleclick.net"))
        assertTrue(engine.isBlocked("a.b.tracker.com"))
        assertTrue(engine.isBlocked("WWW.DoubleClick.NET."))
        assertFalse(engine.isBlocked("notdoubleclick.net"))
        assertFalse(engine.isBlocked("example.com"))
        assertFalse(engine.isBlocked(""))
    }

    @Test fun neverBlocksMainFrameOrAllowlistedSites() {
        assertFalse(engine.shouldBlock("doubleclick.net", isMainFrame = true, siteShieldEnabled = true))
        assertFalse(engine.shouldBlock("doubleclick.net", isMainFrame = false, siteShieldEnabled = false))
        assertFalse(engine.shouldBlock(null, isMainFrame = false, siteShieldEnabled = true))
        assertTrue(engine.shouldBlock("doubleclick.net", isMainFrame = false, siteShieldEnabled = true))
    }

    @Test fun hotSwapsBlocklist() {
        assertEquals(3, engine.size)
        engine.updateDomains(setOf("ads.example.org"))
        assertFalse(engine.isBlocked("doubleclick.net"))
        assertTrue(engine.isBlocked("cdn.ads.example.org"))
        assertEquals(1, engine.size)
    }

    @Test fun parsesHostsAndAdblockStyleLines() {
        val parsed = ShieldEngine.parseBlocklist(
            """
            # comment
            ! adblock comment
            ||ads.example.com^
            https://ignored.example/path
            tracker.net
            tracker.net
            not a domain
            127.0.0.1
            """.trimIndent()
        )
        assertEquals(setOf("ads.example.com", "tracker.net"), parsed)
        assertTrue(ShieldEngine.matches("sub.ads.example.com", parsed))
        assertFalse(ShieldEngine.matches("example.com", parsed))
    }
}
