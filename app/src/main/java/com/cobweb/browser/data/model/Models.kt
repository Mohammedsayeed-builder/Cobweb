package com.cobweb.browser.data.model

import android.graphics.Bitmap
import com.cobweb.browser.data.db.HistoryEntity
import com.cobweb.browser.data.db.SiteSettingsEntity
import com.cobweb.browser.data.db.SpaceEntity
import com.cobweb.browser.data.db.TabEntity
import com.cobweb.browser.engine.Article

fun UiState.activeTab(): TabEntity? = tabs.firstOrNull { it.id == activeTabId }

data class DownloadItem(
    val id: Long,
    val fileName: String,
    val sizeBytes: Long,
    val status: Int,
    val uriString: String?,
    val mimeType: String?
)

data class CurtainCandidate(
    val tabId: String,
    val selector: String,
    val label: String
)

sealed interface SheetState {
    data object None : SheetState
    data object TabSwitcher : SheetState
    data object SiteCard : SheetState
    data object Bookmarks : SheetState
    data object History : SheetState
    data object Downloads : SheetState
    data object Settings : SheetState
    data object Spaces : SheetState
}

data class UiState(
    val initialized: Boolean = false,
    val spaces: List<SpaceEntity> = emptyList(),
    val activeSpaceId: String = "personal",
    val tabs: List<TabEntity> = emptyList(),
    val activeTabId: String? = null,
    val prefs: com.cobweb.browser.data.prefs.BrowserPreferences =
        com.cobweb.browser.data.prefs.BrowserPreferences(),
    val addressText: String = "",
    val omniboxExpanded: Boolean = false,
    val suggestions: List<String> = emptyList(),
    val historyMatches: List<HistoryEntity> = emptyList(),
    val progress: Int = 0,
    val isLoadingPage: Boolean = false,
    val secure: Boolean = true,
    val sslErrorHost: String? = null,
    val httpFallbackPromptHost: String? = null,
    val allowHttpHosts: Set<String> = emptySet(),
    val pillCollapsed: Boolean = false,
    val sheet: SheetState = SheetState.None,
    val tabViewMode: String = "grid",
    val findOpen: Boolean = false,
    val findQuery: String = "",
    val findActive: Int = 0,
    val findTotal: Int = 0,
    val findCaseSensitive: Boolean = false,
    val siteSettings: SiteSettingsEntity = SiteSettingsEntity(""),
    val hiddenElements: List<com.cobweb.browser.data.db.HiddenElementEntity> = emptyList(),
    val shieldBlockedCount: Int = 0,
    val curtainActive: Boolean = false,
    val curtainCandidate: CurtainCandidate? = null,
    val readerArticle: Article? = null,
    val readerTheme: String = "light",
    val readerFontScale: Float = 1f,
    val readerSerif: Boolean = true,
    val fullscreenVideo: Boolean = false,
    val bookmarks: List<com.cobweb.browser.data.db.BookmarkEntity> = emptyList(),
    val history: List<HistoryEntity> = emptyList(),
    val downloads: List<DownloadItem> = emptyList(),
    val undoCloseTab: TabEntity? = null,
    val toast: String? = null,
    val splitView: Boolean = false,
    val secondaryTabId: String? = null,
    val favicons: Map<String, Bitmap> = emptyMap()
)
