package com.cobweb.browser

import com.cobweb.browser.backup.BackupData
import com.cobweb.browser.backup.BackupMappers
import com.cobweb.browser.backup.LocalBackupManager
import com.cobweb.browser.data.db.ArchivedTabEntity
import com.cobweb.browser.data.db.BookmarkEntity
import com.cobweb.browser.data.db.HiddenElementEntity
import com.cobweb.browser.data.db.SiteSettingsEntity
import com.cobweb.browser.data.db.SpaceEntity
import com.cobweb.browser.data.db.TabEntity
import com.cobweb.browser.data.prefs.BrowserPreferences
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {
    @Test fun roundTripsV2LocalBackup() {
        val prefs = BrowserPreferences(
            searchEngine = "brave",
            suggestionsEnabled = false,
            httpsFirst = true,
            shieldDefault = false,
            themeMode = "dark",
            darkenPages = true,
            sleepingTimeoutMinutes = 45,
            autoCloseDays = 14,
            newTabBackdrop = "mural",
            privateScreenshotProtection = true,
            autoPip = false,
            dynamicColor = true,
            reduceMotion = true,
            downloadLocation = "app"
        )
        val data = BackupData(
            spaces = listOf(BackupMappers.spaceToJson(SpaceEntity("personal", "Personal", "#52525B", "P", 0))),
            tabs = listOf(
                BackupMappers.tabToJson(
                    TabEntity(
                        id = "tab-1",
                        spaceId = "personal",
                        folder = "Reading/News",
                        url = "https://example.com/a",
                        title = "Example",
                        isPinned = true,
                        keepAwake = true,
                        sortOrder = 3
                    )
                )
            ),
            bookmarks = listOf(
                BackupMappers.bookmarkToJson(
                    BookmarkEntity(id = "b1", url = "https://example.com", title = "Example", folder = "Work/Refs")
                )
            ),
            hiddenElements = listOf(
                BackupMappers.hiddenToJson(HiddenElementEntity(host = "example.com", cssSelector = "#ad", enabled = false))
            ),
            siteSettings = listOf(
                BackupMappers.siteToJson(
                    SiteSettingsEntity(
                        host = "example.com",
                        shieldEnabled = false,
                        desktopMode = true,
                        jsEnabled = false,
                        zoomPercent = 130,
                        customCss = "body { color: red; }"
                    )
                )
            ),
            preferences = LocalBackupManager.preferencesToJson(prefs)
        )
        val json = LocalBackupManager.serialize(data)
        val root = JSONObject(json)
        assertEquals("Cobweb", root.getString("app"))
        assertEquals(2, root.getInt("version"))

        val parsed = LocalBackupManager.parse(json)
        assertEquals(1, parsed.spaces.size)
        assertEquals("Personal", parsed.spaces[0].getString("name"))
        assertEquals(1, parsed.tabs.size)
        assertFalse(parsed.tabs[0].getBoolean("isPrivate"))
        assertEquals("Reading/News", parsed.tabs[0].getString("folder"))
        assertEquals(1, parsed.bookmarks.size)
        assertEquals("Work/Refs", parsed.bookmarks[0].getString("folder"))
        assertFalse(parsed.hiddenElements[0].getBoolean("enabled"))
        assertEquals(130, parsed.siteSettings[0].getInt("zoomPercent"))

        val restored = LocalBackupManager.preferencesFromJson(parsed.preferences, BrowserPreferences())
        assertEquals("brave", restored.searchEngine)
        assertFalse(restored.shieldDefault)
        assertEquals("dark", restored.themeMode)
        assertTrue(restored.darkenPages)
        assertEquals(45, restored.sleepingTimeoutMinutes)
        assertEquals(14, restored.autoCloseDays)
        assertEquals("mural", restored.newTabBackdrop)
        assertFalse(restored.autoPip)
        assertFalse(restored.suggestionsEnabled)
        assertTrue(restored.dynamicColor)
        assertTrue(restored.reduceMotion)
        assertEquals("app", restored.downloadLocation)
    }

    @Test fun entityMappersNeverRevivePrivateState() {
        val json = JSONObject()
            .put("id", "x")
            .put("spaceId", "work")
            .put("url", "https://example.org/secret")
            .put("title", "Secret")
            .put("isPrivate", true)
            .put("folder", "A/B/C/D")
        // BackupMappers.tabFromJson always forces non-private rows; folder normalization is separate.
        val tab = BackupMappers.tabFromJson(json)
        assertFalse(tab.isPrivate)
        assertEquals("work", tab.spaceId)
        assertEquals("A/B/C/D", tab.folder)

        val site = BackupMappers.siteFromJson(JSONObject().put("host", "example.org").put("zoomPercent", 999))
        assertEquals(200, site.zoomPercent)
        assertNull(BackupMappers.siteFromJson(JSONObject().put("host", "example.org").put("customCss", "")).customCss)
    }

    @Test fun preferencesFallBackToBaseWhenMissing() {
        val base = BrowserPreferences(searchEngine = "duckduckgo", themeMode = "light")
        val restored = LocalBackupManager.preferencesFromJson(JSONObject(), base)
        assertEquals(base, restored)
        assertNull(LocalBackupManager.preferencesFromJson(null, base).takeIf { it != base })
        val badLocation = LocalBackupManager.preferencesFromJson(
            JSONObject().put("downloadLocation", "/sdcard/elsewhere"),
            base
        )
        assertEquals(base.downloadLocation, badLocation.downloadLocation)
    }
}
