package com.cobweb.browser.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "spaces")
data class SpaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String,
    val iconKey: String,
    val sortOrder: Int
)

@Entity(
    tableName = "tabs",
    indices = [Index("spaceId"), Index("isPrivate"), Index("isPinned")]
)
data class TabEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val groupId: String? = null,
    val folder: String? = null,
    val url: String,
    val title: String,
    val faviconPath: String? = null,
    val thumbnailPath: String? = null,
    val isPinned: Boolean = false,
    val isPrivate: Boolean = false,
    val keepAwake: Boolean = false,
    val scrollY: Int = 0,
    val lastAccessedAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0,
    val webStatePath: String? = null
)

@Entity(tableName = "history", indices = [Index("visitedAt"), Index("url")])
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val visitedAt: Long
)

@Entity(tableName = "bookmarks", indices = [Index("url")])
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val folder: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "site_settings")
data class SiteSettingsEntity(
    @PrimaryKey val host: String,
    val shieldEnabled: Boolean = true,
    val desktopMode: Boolean = false,
    val jsEnabled: Boolean = true,
    val zoomPercent: Int = 100,
    val customCss: String? = null
)

@Entity(tableName = "hidden_elements", indices = [Index("host")])
data class HiddenElementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val host: String,
    val cssSelector: String,
    val createdAt: Long = System.currentTimeMillis(),
    val enabled: Boolean = true
)

/** Idle tabs archived instead of closed; retained for 30 days. */
@Entity(tableName = "archived_tabs", indices = [Index("archivedAt")])
data class ArchivedTabEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val url: String,
    val title: String,
    val thumbnailPath: String? = null,
    val archivedAt: Long = System.currentTimeMillis()
)

/** Saved-for-offline HTML snapshot stored under filesDir/offline/. */
@Entity(tableName = "offline_pages")
data class OfflinePageEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val savedAt: Long = System.currentTimeMillis()
)
