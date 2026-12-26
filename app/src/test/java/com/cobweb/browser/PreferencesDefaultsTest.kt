package com.cobweb.browser

import com.cobweb.browser.data.prefs.BrowserPreferences
import com.cobweb.browser.data.prefs.PreferencesDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferencesDefaultsTest {
    @Test fun resetRestoresBrowsingPreferencesButKeepsConnections() {
        val current = BrowserPreferences(
            searchEngine = "bing",
            suggestionsEnabled = true,
            themeMode = "dark",
            darkenPages = false,
            shieldDefault = false,
            blockThirdPartyCookies = false,
            sleepingTimeoutMinutes = 60,
            autoCloseDays = 30,
            newTabBackdrop = "mural",
            autoPip = false,
            dynamicColor = true,
            reduceMotion = true,
            downloadLocation = "app",
            activeSpaceId = "work",
            syncFolderUri = "content://tree/sync",
            lastSyncAt = 42L,
            shieldLastUpdated = 99L
        )

        val reset = PreferencesDefaults.reset(current)
        val defaults = BrowserPreferences()

        assertEquals(defaults.searchEngine, reset.searchEngine)
        assertFalse(reset.suggestionsEnabled)
        assertEquals(defaults.themeMode, reset.themeMode)
        assertEquals(defaults.darkenPages, reset.darkenPages)
        assertEquals(defaults.shieldDefault, reset.shieldDefault)
        assertEquals(defaults.blockThirdPartyCookies, reset.blockThirdPartyCookies)
        assertEquals(defaults.sleepingTimeoutMinutes, reset.sleepingTimeoutMinutes)
        assertEquals(defaults.autoCloseDays, reset.autoCloseDays)
        assertEquals(defaults.newTabBackdrop, reset.newTabBackdrop)
        assertEquals(defaults.autoPip, reset.autoPip)
        assertFalse(reset.dynamicColor)
        assertFalse(reset.reduceMotion)
        assertEquals("downloads", reset.downloadLocation)

        assertEquals("work", reset.activeSpaceId)
        assertEquals("content://tree/sync", reset.syncFolderUri)
        assertEquals(42L, reset.lastSyncAt)
        assertEquals(99L, reset.shieldLastUpdated)
        assertTrue(reset != current)
    }

    @Test fun resetIsIdempotentForDefaults() {
        val defaults = BrowserPreferences()
        assertEquals(defaults, PreferencesDefaults.reset(defaults))
    }
}
