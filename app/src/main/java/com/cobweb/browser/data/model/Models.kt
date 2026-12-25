package com.cobweb.browser.data.model

import android.graphics.Bitmap
import com.cobweb.browser.data.db.ArchivedTabEntity
import com.cobweb.browser.data.db.BookmarkEntity
import com.cobweb.browser.data.db.HiddenElementEntity
import com.cobweb.browser.data.db.HistoryEntity
import com.cobweb.browser.data.db.OfflinePageEntity
import com.cobweb.browser.data.db.SiteSettingsEntity
import com.cobweb.browser.data.db.SpaceEntity
import com.cobweb.browser.data.db.TabEntity
import com.cobweb.browser.engine.Article

fun UiState.activeTab(): TabEntity? = tabs.firstOrNull { it.id == activeTabId }

data class DownloadItem(
    val id: Long,
    val fileName: String,
    val sizeBytes: Long,
    val bytesDownloaded: Long = 0,
    val status: Int,
    val reason: Int = 0,
    val uriString: String?,
    val localUri: String? = null,
    val originalUrl: String? = null,
    val mimeType: String?
)

data class CurtainCandidate(
    val tabId: String,
    val selector: String,
    val label: String
)

/** Local-first omnibox row. kind: tab | bookmark | history | command | remote */
data class OmniboxSuggestion(
    val value: String,
    val label: String,
    val kind: String
)

data class PeekLink(
    val url: String,
    val label: String
)

sealed interface SheetState {
    data object None : SheetState
    data object TabSwitcher : SheetState
    data object SiteCard : SheetState
    data object CurtainRules : SheetState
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
    val localSuggestions: List<OmniboxSuggestion> = emptyList(),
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
    val hiddenElements: List<HiddenElementEntity> = emptyList(),
    val siteCookies: List<String> = emptyList(),
    val shieldBlockedCount: Int = 0,
    val curtainActive: Boolean = false,
    val curtainCandidate: CurtainCandidate? = null,
    val curtainUndo: HiddenElementEntity? = null,
    val readerArticle: Article? = null,
    val readerTheme: String = "light",
    val readerFontScale: Float = 1f,
    val readerSerif: Boolean = true,
    val readerHighContrast: Boolean = false,
    val fullscreenVideo: Boolean = false,
    val fullscreenHint: Boolean = false,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val history: List<HistoryEntity> = emptyList(),
    val archivedTabs: List<ArchivedTabEntity> = emptyList(),
    val offlinePages: List<OfflinePageEntity> = emptyList(),
    val downloads: List<DownloadItem> = emptyList(),
    val undoCloseTab: TabEntity? = null,
    val peekLink: PeekLink? = null,
    val playingTabs: Set<String> = emptySet(),
    val awakeTabIds: Set<String> = emptySet(),
    val toast: String? = null,
    val splitView: Boolean = false,
    val secondaryTabId: String? = null,
    val favicons: Map<String, Bitmap> = emptyMap()
)
