package com.cobweb.browser

import com.cobweb.browser.backup.BackupData
import com.cobweb.browser.backup.LocalBackupManager
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupManagerTest {
    @Test fun roundTripsLocalBackup() {
        val data = BackupData(
            spaces = listOf(JSONObject().put("id", "personal").put("name", "Personal")),
            bookmarks = listOf(JSONObject().put("url", "https://example.com").put("title", "Example")),
            hiddenElements = listOf(JSONObject().put("host", "example.com").put("cssSelector", "#ad"))
        )
        val parsed = LocalBackupManager.parse(LocalBackupManager.serialize(data))
        assertEquals("Cobweb", JSONObject(LocalBackupManager.serialize(data)).getString("app"))
        assertEquals(1, parsed.spaces.size)
        assertEquals("https://example.com", parsed.bookmarks[0].getString("url"))
        assertEquals("#ad", parsed.hiddenElements[0].getString("cssSelector"))
    }
}
