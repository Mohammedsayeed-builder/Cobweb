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
        assertFalse(engine.isBlocked("notdoubleclick.net"))
        assertFalse(engine.isBlocked("example.com"))
        assertFalse(engine.isBlocked(""))
    }

    @Test fun neverBlocksMainFrameOrAllowlistedSites() {
        assertFalse(engine.shouldBlock("doubleclick.net", isMainFrame = true, siteShieldEnabled = true))
        assertFalse(engine.shouldBlock("doubleclick.net", isMainFrame = false, siteShieldEnabled = false))
        assertTrue(engine.shouldBlock("doubleclick.net", isMainFrame = false, siteShieldEnabled = true))
        assertEquals(1, engine.totalBlocked)
    }
}
