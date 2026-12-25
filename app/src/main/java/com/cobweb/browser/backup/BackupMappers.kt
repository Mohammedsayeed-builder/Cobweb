package com.cobweb.browser.backup

import com.cobweb.browser.data.db.BookmarkEntity
import com.cobweb.browser.data.db.HiddenElementEntity
import com.cobweb.browser.data.db.SiteSettingsEntity
import com.cobweb.browser.data.db.SpaceEntity
import com.cobweb.browser.data.db.TabEntity
import org.json.JSONObject
import java.util.UUID

/** Explicit JSON mappers for Room entities (never relies on data-class toString). */
object BackupMappers {
    fun spaceToJson(s: SpaceEntity) = JSONObject().apply {
        put("id", s.id); put("name", s.name); put("colorHex", s.colorHex)
        put("iconKey", s.iconKey); put("sortOrder", s.sortOrder)
    }
    fun spaceFromJson(j: JSONObject) = SpaceEntity(
        id = j.optString("id").ifBlank { UUID.randomUUID().toString() },
        name = j.optString("name", "Space").ifBlank { "Space" },
        colorHex = j.optString("colorHex", "#52525B"),
        iconKey = j.optString("iconKey", "S"),
        sortOrder = j.optInt("sortOrder", 0)
    )

    fun tabToJson(t: TabEntity) = JSONObject().apply {
        put("id", t.id); put("spaceId", t.spaceId); put("groupId", t.groupId)
        put("folder", t.folder); put("url", t.url); put("title", t.title)
        put("faviconPath", t.faviconPath); put("thumbnailPath", t.thumbnailPath)
        put("isPinned", t.isPinned); put("isPrivate", false); put("keepAwake", t.keepAwake)
        put("scrollY", t.scrollY); put("lastAccessedAt", t.lastAccessedAt)
        put("sortOrder", t.sortOrder); put("webStatePath", t.webStatePath)
    }
    fun tabFromJson(j: JSONObject) = TabEntity(
        id = j.optString("id").ifBlank { UUID.randomUUID().toString() },
        spaceId = j.optString("spaceId", "personal"),
        groupId = j.optString("groupId").ifBlank { null },
        folder = j.optString("folder").ifBlank { null },
        url = j.optString("url"),
        title = j.optString("title"),
        faviconPath = j.optString("faviconPath").ifBlank { null },
        thumbnailPath = j.optString("thumbnailPath").ifBlank { null },
        isPinned = j.optBoolean("isPinned", false),
        isPrivate = false,
        keepAwake = j.optBoolean("keepAwake", false),
        scrollY = j.optInt("scrollY", 0),
        lastAccessedAt = j.optLong("lastAccessedAt", System.currentTimeMillis()),
        sortOrder = j.optInt("sortOrder", 0),
        webStatePath = j.optString("webStatePath").ifBlank { null }
    )

    fun bookmarkToJson(b: BookmarkEntity) = JSONObject().apply {
        put("id", b.id); put("url", b.url); put("title", b.title)
        put("folder", b.folder); put("createdAt", b.createdAt)
    }
    fun bookmarkFromJson(j: JSONObject) = BookmarkEntity(
        id = j.optString("id").ifBlank { UUID.randomUUID().toString() },
        url = j.optString("url"),
        title = j.optString("title"),
        folder = j.optString("folder").ifBlank { null },
        createdAt = j.optLong("createdAt", System.currentTimeMillis())
    )

    fun hiddenToJson(h: HiddenElementEntity) = JSONObject().apply {
        put("host", h.host); put("cssSelector", h.cssSelector); put("createdAt", h.createdAt); put("enabled", h.enabled)
    }
    fun hiddenFromJson(j: JSONObject) = HiddenElementEntity(
        host = j.optString("host"),
        cssSelector = j.optString("cssSelector"),
        createdAt = j.optLong("createdAt", System.currentTimeMillis()),
        enabled = j.optBoolean("enabled", true)
    )

    fun siteToJson(s: SiteSettingsEntity) = JSONObject().apply {
        put("host", s.host); put("shieldEnabled", s.shieldEnabled); put("desktopMode", s.desktopMode)
        put("jsEnabled", s.jsEnabled); put("zoomPercent", s.zoomPercent); put("customCss", s.customCss)
    }
    fun siteFromJson(j: JSONObject) = SiteSettingsEntity(
        host = j.optString("host"),
        shieldEnabled = j.optBoolean("shieldEnabled", true),
        desktopMode = j.optBoolean("desktopMode", false),
        jsEnabled = j.optBoolean("jsEnabled", true),
        zoomPercent = j.optInt("zoomPercent", 100).coerceIn(50, 200),
        customCss = j.optString("customCss").ifBlank { null }
    )
}
