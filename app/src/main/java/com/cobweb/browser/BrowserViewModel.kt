package com.cobweb.browser

import android.app.DownloadManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.view.View
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cobweb.browser.backup.BackupData
import com.cobweb.browser.backup.BackupMappers
import com.cobweb.browser.backup.LocalBackupManager
import com.cobweb.browser.curtain.CurtainManager
import com.cobweb.browser.data.db.ArchivedTabEntity
import com.cobweb.browser.data.db.BookmarkEntity
import com.cobweb.browser.data.db.HiddenElementEntity
import com.cobweb.browser.data.db.HistoryEntity
import com.cobweb.browser.data.db.OfflinePageEntity
import com.cobweb.browser.data.db.SiteSettingsEntity
import com.cobweb.browser.data.db.SpaceEntity
import com.cobweb.browser.data.db.TabEntity
import com.cobweb.browser.data.model.CurtainCandidate
import com.cobweb.browser.data.model.DownloadItem
import com.cobweb.browser.data.model.FolderPath
import com.cobweb.browser.data.model.OmniboxSuggestion
import com.cobweb.browser.data.model.PeekLink
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.data.model.WebPermissionPrompt
import com.cobweb.browser.data.model.activeTab
import com.cobweb.browser.data.prefs.BrowserPreferences
import com.cobweb.browser.data.prefs.PreferencesDefaults
import com.cobweb.browser.download.DownloadNotifier
import com.cobweb.browser.engine.Article
import com.cobweb.browser.engine.BrowserEvents
import com.cobweb.browser.engine.ReaderModeController
import com.cobweb.browser.engine.TabRuntime
import com.cobweb.browser.search.InputTarget
import com.cobweb.browser.search.OmniboxAction
import com.cobweb.browser.search.OmniboxCommands
import com.cobweb.browser.search.SearchEngines
import com.cobweb.browser.search.SearchSuggestClient
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.search.UrlSanitizer
import com.cobweb.browser.shield.ShieldBlocklistUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.URLEncoder
import java.util.UUID

private data class DiskState(
    val spaces: List<SpaceEntity>,
    val tabs: List<TabEntity>,
    val bookmarks: List<BookmarkEntity>,
    val history: List<HistoryEntity>,
    val prefs: BrowserPreferences
)

class BrowserViewModel(private val container: AppContainer) : ViewModel(), BrowserEvents {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var diskTabs: List<TabEntity> = emptyList()
    /** Private tabs live only in memory and are never written to Room. */
    private val privateTabs = LinkedHashMap<String, TabEntity>()
    private val loadedUrls = mutableMapOf<String, String>()
    private val curtainCssCache = mutableMapOf<String, String>()
    private val siteShieldCache = mutableMapOf<String, Boolean>()
    private val pendingHttpFallback = mutableMapOf<String, Pair<String, String>>()
    private val lastFailedUrl = mutableMapOf<String, String>()
    private val shieldCounts = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val closedStack = ArrayDeque<TabEntity>()
    private val trackedDownloads = mutableSetOf<Long>()
    private val completedNotified = mutableSetOf<Long>()
    private val failedNotified = mutableSetOf<Long>()

    private var suggestJob: Job? = null
    private var toastJob: Job? = null
    private var hintJob: Job? = null
    private var curtainUndoJob: Job? = null
    private var downloadWatchJob: Job? = null
    private var undoCloseJob: Job? = null
    private var peekTabId: String? = null
    private val pausedDownloads = LinkedHashMap<Long, DownloadItem>()
    private var lastWeeklyShieldCheck = 0L
    private var lastSiteHost: String? = null
    private val privateFaviconHosts = mutableSetOf<String>()

    var pendingFileChooser: ValueCallback<Array<Uri>>? = null
        private set
    private val _fileChooserRequested = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val fileChooserRequested: SharedFlow<Unit> = _fileChooserRequested
    private val _permissionRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val permissionRequests: SharedFlow<Unit> = _permissionRequests
    private val _webPermissionRequests = MutableSharedFlow<WebPermissionPrompt>(extraBufferCapacity = 2)
    val webPermissionRequests: SharedFlow<WebPermissionPrompt> = _webPermissionRequests
    var fullscreenView: View? = null
        private set

    private val db get() = container.database
    private val prefsRepo get() = container.preferences
    private val pool get() = container.webViewPool
    private val appContext get() = container.appContext()

    init {
        viewModelScope.launch { observeState() }
        viewModelScope.launch {
            container.initialize(this@BrowserViewModel)
            recoverPrivateTabsFromDisk()
            ensureDefaults()
            refreshDownloads()
        }
    }

    // ---------- State observation ----------

    private suspend fun observeState() {
        val core = combine(
            db.spaceDao().observeAll(),
            db.tabDao().observeAll(),
            db.bookmarkDao().observeAll(),
            db.historyDao().observeRecent(400),
            prefsRepo.flow
        ) { spaces, tabs, bookmarks, history, preferences ->
            DiskState(spaces, tabs, bookmarks, history, preferences)
        }
        combine(core, db.archivedTabDao().observeAll(), db.offlinePageDao().observeAll()) { c, archived, offline ->
            Triple(c, archived, offline)
        }.collect { (c, archived, offline) ->
            diskTabs = c.tabs
            val merged = mergedTabs()
            val prev = _state.value
            val activeId = prev.activeTabId?.takeIf { id -> merged.any { it.id == id } }
                ?: merged.firstOrNull { !it.isPrivate }?.id
                ?: merged.firstOrNull()?.id
            val active = merged.firstOrNull { it.id == activeId }
            val activeHost = UrlClassifier.displayDomain(active?.url.orEmpty())
            val hostChanged = activeHost != lastSiteHost
            val activePrivate = active?.isPrivate == true
            // Load persisted site state before initial composition so a cold-start
            // WebView gets the saved JS / desktop / Curtain configuration immediately.
            val settings = when {
                !hostChanged -> prev.siteSettings
                activeHost.isBlank() -> SiteSettingsEntity("")
                activePrivate -> SiteSettingsEntity(activeHost, shieldEnabled = c.prefs.shieldDefault)
                else -> db.siteSettingsDao().get(activeHost)
                    ?: SiteSettingsEntity(activeHost, shieldEnabled = c.prefs.shieldDefault)
            }
            val hidden = when {
                !hostChanged -> prev.hiddenElements
                activeHost.isBlank() || activePrivate -> emptyList()
                else -> db.hiddenElementDao().getByHost(activeHost)
            }
            if (hostChanged && activeHost.isNotBlank() && !activePrivate) {
                curtainCssCache[activeHost] = CurtainManager.buildCss(
                    hidden.filter { it.enabled }.map { it.cssSelector }, settings.customCss
                )
                siteShieldCache[activeHost] = settings.shieldEnabled
            }
            val cookies = when {
                !hostChanged -> prev.siteCookies
                activeHost.isBlank() || activePrivate -> emptyList()
                else -> cookieNamesFor(activeHost)
            }
            if (hostChanged) lastSiteHost = activeHost
            _state.update { current ->
                current.copy(
                    initialized = true,
                    spaces = c.spaces,
                    tabs = merged,
                    bookmarks = c.bookmarks,
                    history = c.history,
                    prefs = c.prefs,
                    archivedTabs = archived,
                    offlinePages = offline,
                    activeSpaceId = if (c.spaces.any { it.id == c.prefs.activeSpaceId }) c.prefs.activeSpaceId
                    else (c.spaces.firstOrNull()?.id ?: "personal"),
                    activeTabId = activeId,
                    addressText = if (current.omniboxExpanded) current.addressText else active?.displayAddress().orEmpty(),
                    tabViewMode = c.prefs.tabViewMode,
                    shieldBlockedCount = activeId?.let { shieldCounts[it] } ?: 0,
                    siteSettings = if (hostChanged) settings else current.siteSettings,
                    hiddenElements = if (hostChanged) hidden else current.hiddenElements,
                    siteCookies = if (hostChanged) cookies else current.siteCookies
                )
            }
            pool?.pullToRefreshEnabled = c.prefs.pullToRefresh
            _state.value.activeTabId?.let { id ->
                pool?.get(id)?.let { runtime ->
                    pool?.applyDarken(runtime.webView, c.prefs.darkenPages && isDarkTheme(c.prefs))
                    pool?.applyThirdPartyCookies(runtime.webView, c.prefs.blockThirdPartyCookies, runtime.isPrivate)
                }
            }
        }
    }

    private fun mergedTabs(): List<TabEntity> =
        (diskTabs + privateTabs.values).sortedWith(compareBy<TabEntity>({ it.sortOrder }, { -it.lastAccessedAt }))

    private fun pushTabs() {
        val merged = mergedTabs()
        _state.update { it.copy(tabs = merged) }
    }

    private suspend fun getTab(id: String): TabEntity? = privateTabs[id] ?: db.tabDao().get(id)

    private suspend fun persistTab(tab: TabEntity) {
        if (tab.isPrivate) {
            privateTabs[tab.id] = tab
            pushTabs()
        } else {
            db.tabDao().upsert(tab)
        }
    }

    private suspend fun persistTabUpdate(tab: TabEntity) = persistTab(tab)

    private suspend fun removeTab(tab: TabEntity) {
        if (tab.isPrivate) {
            privateTabs.remove(tab.id)
            pushTabs()
        } else {
            db.tabDao().delete(tab)
        }
    }

    private suspend fun recoverPrivateTabsFromDisk() {
        // v1.0.0 could persist isPrivate rows; purge any legacy entries + thumbnails on start.
        val legacy = runCatching { db.tabDao().getPrivate() }.getOrDefault(emptyList())
        legacy.forEach { tab -> tab.thumbnailPath?.let { runCatching { File(it).delete() } } }
        if (legacy.isNotEmpty()) runCatching { db.tabDao().deletePrivate() }
        privateTabs.clear()
        pushTabs()
    }

    private suspend fun ensureDefaults() {
        if (db.spaceDao().getAll().isEmpty()) {
            db.spaceDao().upsert(SpaceEntity("personal", "Personal", SpaceAccentHex.GRAPHITE, "P", 0))
            db.spaceDao().upsert(SpaceEntity("work", "Work", SpaceAccentHex.COBALT, "W", 1))
        }
        if (db.tabDao().getAll().isEmpty() && privateTabs.isEmpty()) {
            val tab = TabEntity(
                id = UUID.randomUUID().toString(),
                spaceId = "personal",
                url = NEW_TAB_URL,
                title = "New tab",
                sortOrder = 0
            )
            db.tabDao().upsert(tab)
            _state.update { it.copy(activeTabId = tab.id, addressText = "") }
        }
    }

    private fun isDarkTheme(pref: BrowserPreferences): Boolean {
        if (pref.themeMode == "dark") return true
        if (pref.themeMode == "light") return false
        val mode = appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mode == Configuration.UI_MODE_NIGHT_YES
    }

    private fun shieldEnabledForHost(host: String): Boolean {
        val current = _state.value
        if (host.isNotBlank() && current.siteSettings.host == host) return current.siteSettings.shieldEnabled
        return siteShieldCache[host] ?: current.prefs.shieldDefault
    }

    private fun isHttpAllowedForHost(host: String): Boolean {
        val prefs = _state.value.prefs
        return !prefs.httpsFirst || _state.value.allowHttpHosts.contains(host)
    }

    private fun keepAwakeIds(): Set<String> = _state.value.tabs.filter { it.keepAwake }.map { it.id }.toSet()

    // ---------- Tabs & navigation ----------

    fun submitInput(raw: String, private: Boolean = false) {
        val text = raw.trim()
        if (text.isEmpty()) return
        when (val action = OmniboxCommands.parse(text)) {
            is OmniboxAction.Execute -> {
                collapseOmnibox()
                executeCommand(action.command)
                return
            }
            is OmniboxAction.Unknown -> {
                showToast("Unknown command ${action.token}")
                return
            }
            is OmniboxAction.Navigate -> {
                collapseOmnibox()
                openUrl(action.url, private = private || _state.value.activeTab()?.isPrivate == true)
                return
            }
            null -> Unit
        }
        val prefs = _state.value.prefs
        val isPrivate = private || _state.value.activeTab()?.isPrivate == true
        val target = UrlClassifier.classify(text, prefs.searchEngine, prefs.customSearchTemplate, prefs.httpsFirst)
        collapseOmnibox()
        when (target) {
            is InputTarget.Web -> {
                val sanitized = UrlSanitizer.sanitize(target.url)
                val originalHttp = if (prefs.httpsFirst && text.startsWith("http://", ignoreCase = true)) {
                    UrlSanitizer.sanitize(text)
                } else null
                openUrl(sanitized, private = isPrivate, originalHttpUrl = originalHttp)
            }
            is InputTarget.Search -> openUrl(UrlClassifier.searchUrl(target.query, target.engineTemplate), private = isPrivate)
        }
    }

    private fun collapseOmnibox() {
        _state.update {
            it.copy(omniboxExpanded = false, suggestions = emptyList(), localSuggestions = emptyList(), historyMatches = emptyList())
        }
    }

    private fun executeCommand(command: String) {
        when (command) {
            "private" -> newTab(private = true)
            "reader" -> {
                setSheet(SheetState.None)
                enterReaderMode()
            }
            "hide" -> startCurtainPicker()
            "history" -> setSheet(SheetState.History)
            "bookmarks" -> setSheet(SheetState.Bookmarks)
            "downloads" -> {
                refreshDownloads()
                setSheet(SheetState.Downloads)
            }
            "settings" -> setSheet(SheetState.Settings)
            "clear" -> {
                clearHistory()
                clearPrivateData()
                showToast("History and private data cleared")
            }
        }
    }

    fun openUrl(
        url: String,
        private: Boolean = false,
        spaceId: String? = null,
        originalHttpUrl: String? = null,
        titleOverride: String? = null
    ) {
        viewModelScope.launch {
            val current = _state.value
            val targetSpace = spaceId ?: current.activeSpaceId
            val clean = UrlSanitizer.sanitize(url)
            val existing = current.activeTab()
            val baseTitle = titleOverride?.takeIf { it.isNotBlank() } ?: UrlClassifier.displayDomain(clean)
            val tab = if (existing != null && existing.url == NEW_TAB_URL && existing.isPrivate == private && existing.spaceId == targetSpace) {
                existing.copy(url = clean, title = baseTitle, lastAccessedAt = System.currentTimeMillis())
            } else {
                TabEntity(
                    id = UUID.randomUUID().toString(),
                    spaceId = targetSpace,
                    url = clean,
                    title = baseTitle,
                    isPrivate = private,
                    sortOrder = (current.tabs.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                    lastAccessedAt = System.currentTimeMillis()
                )
            }
            persistTab(tab)
            val pendingHttp = originalHttpUrl ?: clean.takeIf { it.startsWith("http://", ignoreCase = true) }
            if (pendingHttp != null && clean.startsWith("http://", ignoreCase = true)) {
                val upgraded = UrlClassifier.upgradeToHttps(clean)
                pendingHttpFallback[tab.id] = upgraded to pendingHttp
                persistTab(tab.copy(url = upgraded))
            }
            shieldCounts[tab.id] = 0
            _state.update {
                it.copy(
                    activeTabId = tab.id,
                    addressText = tab.displayAddress(),
                    omniboxExpanded = false,
                    suggestions = emptyList(),
                    localSuggestions = emptyList(),
                    historyMatches = emptyList(),
                    sheet = SheetState.None,
                    progress = 0,
                    isLoadingPage = true,
                    secure = clean.startsWith("https://"),
                    shieldBlockedCount = 0,
                    canGoForward = false
                )
            }
            refreshSiteState(UrlClassifier.displayDomain(clean))
            pool?.evictExcept(tab.id, keepAwakeIds())
            _state.update { it.copy(awakeTabIds = pool?.liveTabIds() ?: emptySet()) }
        }
    }

    fun newTab(private: Boolean = false) {
        viewModelScope.launch {
            val current = _state.value
            lastSiteHost = ""
            val tab = TabEntity(
                id = UUID.randomUUID().toString(),
                spaceId = current.activeSpaceId,
                url = NEW_TAB_URL,
                title = "New tab",
                isPrivate = private,
                sortOrder = (current.tabs.maxOfOrNull { it.sortOrder } ?: -1) + 1
            )
            persistTab(tab)
            shieldCounts[tab.id] = 0
            _state.update {
                it.copy(
                    activeTabId = tab.id,
                    addressText = "",
                    omniboxExpanded = false,
                    suggestions = emptyList(),
                    localSuggestions = emptyList(),
                    sheet = SheetState.None,
                    siteSettings = SiteSettingsEntity(""),
                    hiddenElements = emptyList(),
                    siteCookies = emptyList(),
                    shieldBlockedCount = 0,
                    progress = 0,
                    isLoadingPage = false,
                    secure = true,
                    canGoForward = false
                )
            }
        }
    }

    fun activateTab(id: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            if (_state.value.fullscreenVideo) exitFullscreen()
            persistTab(tab.copy(lastAccessedAt = System.currentTimeMillis()))
            val current = _state.value
            val swapSecondary = current.splitView && current.secondaryTabId == id
            val nextSecondary = if (swapSecondary) current.activeTabId else current.secondaryTabId
            _state.update {
                it.copy(
                    activeTabId = id,
                    secondaryTabId = nextSecondary,
                    addressText = tab.displayAddress(),
                    omniboxExpanded = false,
                    suggestions = emptyList(),
                    localSuggestions = emptyList(),
                    sheet = SheetState.None,
                    progress = 0,
                    isLoadingPage = tab.url != NEW_TAB_URL,
                    secure = !tab.url.startsWith("http://"),
                    shieldBlockedCount = shieldCounts[id] ?: 0,
                    hiddenElements = emptyList(),
                    siteCookies = emptyList(),
                    canGoForward = false
                )
            }
            refreshSiteState(UrlClassifier.displayDomain(tab.url))
            pool?.evictExcept(id, keepAwakeIds())
            _state.update { it.copy(awakeTabIds = pool?.liveTabIds() ?: emptySet()) }
            delay(40)
            refreshNavigationState(id)
        }
    }

    fun closeTab(id: String) {
        if (_state.value.tabs.none { it.id == id }) return
        viewModelScope.launch { closeTabInternal(id, announce = true) }
    }

    /** Closes a batch of tabs (multi-select) with a single summary toast. */
    fun closeTabs(ids: Set<String>) {
        val actual = _state.value.tabs.filter { it.id in ids }.map { it.id }
        if (actual.isEmpty()) return
        _state.update { it.copy(selectedTabIds = it.selectedTabIds - actual.toSet()) }
        viewModelScope.launch {
            actual.forEach { closeTabInternal(it, announce = false) }
            showToast(if (actual.size == 1) "Closed 1 tab" else "Closed ${actual.size} tabs")
        }
    }

    private suspend fun closeTabInternal(id: String, announce: Boolean) {
        val tab = _state.value.tabs.firstOrNull { it.id == id } ?: return
        val remaining = _state.value.tabs.filter { it.id != id }
        val privateClosing = tab.isPrivate && remaining.none { it.isPrivate }
        if (tab.isPrivate) pool?.destroyTab(id) else pool?.sleepTab(id)
        removeTab(tab)
        if (!tab.isPrivate) {
            closedStack.removeAll { it.id == tab.id }
            if (closedStack.size >= 10) closedStack.removeFirst()
            closedStack.addLast(tab)
        }
        val current = _state.value
        val stillRemaining = current.tabs.filter { it.id != id }
        val next = stillRemaining.filter { !it.isPrivate && it.spaceId == current.activeSpaceId }
            .maxByOrNull { it.lastAccessedAt } ?: stillRemaining.firstOrNull()
        val activeChanged = current.activeTabId == id
        shieldCounts.remove(id)
        pendingHttpFallback.remove(id)
        lastFailedUrl.remove(id)
        _state.update {
            it.copy(
                // Drop the row immediately so batch close sees a consistent tab list
                // even before Room's flow re-emits.
                tabs = it.tabs.filterNot { tab -> tab.id == id },
                activeTabId = if (activeChanged) next?.id else it.activeTabId,
                addressText = if (activeChanged) next?.displayAddress().orEmpty() else it.addressText,
                undoCloseTab = if (tab.isPrivate) it.undoCloseTab else closedStack.lastOrNull(),
                playingTabs = it.playingTabs - id,
                awakeTabIds = it.awakeTabIds - id,
                selectedTabIds = it.selectedTabIds - id,
                canGoForward = if (activeChanged) false else it.canGoForward,
                secondaryTabId = if (it.secondaryTabId == id) null else it.secondaryTabId,
                splitView = if (it.secondaryTabId == id) false else it.splitView,
                sheet = if (it.sheet == SheetState.TabSwitcher && stillRemaining.isEmpty()) SheetState.None else it.sheet
            )
        }
        if (activeChanged) next?.let { refreshSiteState(UrlClassifier.displayDomain(it.url)) }
        if (privateClosing) {
            container.privateSessionManager.clearPrivateData()
            if (privateFaviconHosts.isNotEmpty()) {
                val hosts = privateFaviconHosts.toSet()
                privateFaviconHosts.clear()
                _state.update { s -> s.copy(favicons = s.favicons - hosts) }
            }
        }
        if (stillRemaining.isEmpty()) newTab()
        if (announce) showToast("Closed ${tab.title.ifBlank { UrlClassifier.displayDomain(tab.url) }}")
        undoCloseJob?.cancel()
        undoCloseJob = viewModelScope.launch {
            delay(4000)
            _state.update { s -> s.copy(undoCloseTab = null) }
        }
    }

    // ---------- Tab multi-select ----------

    fun setTabSelection(ids: Set<String>) {
        _state.update { it.copy(selectedTabIds = ids) }
    }

    fun toggleTabSelection(id: String) {
        _state.update {
            val selected = it.selectedTabIds
            it.copy(selectedTabIds = if (id in selected) selected - id else selected + id)
        }
    }

    fun clearTabSelection() = _state.update { it.copy(selectedTabIds = emptySet()) }

    fun undoCloseTab() {
        val tab = closedStack.removeLastOrNull() ?: return
        viewModelScope.launch {
            persistTab(tab.copy(lastAccessedAt = System.currentTimeMillis()))
            val nextUndo = closedStack.lastOrNull()
            _state.update {
                it.copy(
                    activeTabId = tab.id,
                    addressText = tab.displayAddress(),
                    undoCloseTab = nextUndo,
                    progress = 0,
                    isLoadingPage = tab.url != NEW_TAB_URL
                )
            }
            refreshSiteState(UrlClassifier.displayDomain(tab.url))
        }
    }

    fun duplicateTab(id: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val copy = tab.copy(
                id = UUID.randomUUID().toString(),
                lastAccessedAt = System.currentTimeMillis(),
                sortOrder = (_state.value.tabs.maxOfOrNull { it.sortOrder } ?: -1) + 1
            )
            persistTab(copy)
            _state.update { it.copy(activeTabId = copy.id, addressText = copy.displayAddress()) }
        }
    }

    fun togglePin(id: String) {
        viewModelScope.launch {
            getTab(id)?.let { persistTabUpdate(it.copy(isPinned = !it.isPinned)) }
        }
    }

    /** Multi-select bulk pin/unpin across normal and private tabs in memory. */
    fun setTabsPinned(ids: Set<String>, pinned: Boolean) {
        val targets = _state.value.tabs.filter { it.id in ids }.map { it.id }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            targets.forEach { id ->
                getTab(id)?.let { persistTab(it.copy(isPinned = pinned)) }
            }
            showToast(if (pinned) "Pinned ${targets.size} tab${if (targets.size == 1) "" else "s"}" else "Unpinned ${targets.size} tab${if (targets.size == 1) "" else "s"}")
        }
    }

    fun setPinFolder(tabId: String, rawFolder: String) {
        val folder = FolderPath.normalize(rawFolder)
        viewModelScope.launch {
            getTab(tabId)?.let { persistTabUpdate(it.copy(folder = folder)) }
            showToast(if (folder == null) "Removed from folder" else "Moved to $folder")
        }
    }

    fun toggleKeepAwake() {
        val tab = _state.value.activeTab() ?: return
        viewModelScope.launch {
            persistTabUpdate(tab.copy(keepAwake = !tab.keepAwake))
            showToast(if (!tab.keepAwake) "Keeping this site awake" else "Tab may sleep when idle")
        }
    }

    fun updateTabScroll(scrollY: Int) {
        val tab = _state.value.activeTab() ?: return
        if (tab.isPrivate) return
        viewModelScope.launch(Dispatchers.IO) {
            db.tabDao().get(tab.id)?.let { db.tabDao().update(it.copy(scrollY = scrollY)) }
        }
    }

    fun reload() {
        val tab = _state.value.activeTab() ?: return
        loadedUrls.remove(tab.id)
        pool?.get(tab.id)?.webView?.reload()
    }

    fun goBack() {
        val id = _state.value.activeTabId ?: return
        val web = pool?.get(id)?.webView ?: return
        if (web.canGoBack()) {
            web.goBack()
            viewModelScope.launch {
                delay(200)
                refreshNavigationState(id)
            }
        }
    }

    fun goForward() {
        val id = _state.value.activeTabId ?: return
        val web = pool?.get(id)?.webView ?: return
        if (web.canGoForward()) {
            web.goForward()
            viewModelScope.launch {
                delay(200)
                refreshNavigationState(id)
            }
        }
    }

    private fun refreshNavigationState(tabId: String?) {
        if (tabId == null || _state.value.activeTabId != tabId) return
        val web = pool?.get(tabId)?.webView ?: return
        val canForward = runCatching { web.canGoForward() }.getOrDefault(false)
        if (_state.value.canGoForward != canForward) {
            _state.update { it.copy(canGoForward = canForward) }
        }
    }

    fun stopLoading() {
        pool?.get(_state.value.activeTabId ?: "")?.webView?.stopLoading()
        _state.update { it.copy(isLoadingPage = false, progress = 100) }
    }

    fun onPillSwipe(direction: Int) = switchAdjacentTab(direction)

    fun switchAdjacentTab(direction: Int) {
        val current = _state.value
        val active = current.activeTab() ?: return
        val list = current.tabs.filter { it.spaceId == active.spaceId && it.isPrivate == active.isPrivate }
            .sortedWith(compareBy<TabEntity>({ it.sortOrder }, { -it.lastAccessedAt }))
        if (list.size < 2) return
        val index = list.indexOfFirst { it.id == active.id }
        if (index < 0) return
        val next = list[(index + direction + list.size) % list.size]
        activateTab(next.id)
    }

    // ---------- Spaces ----------

    fun switchSpace(id: String) {
        viewModelScope.launch {
            prefsRepo.update { it.copy(activeSpaceId = id) }
            val first = _state.value.tabs.filter { it.spaceId == id && !it.isPrivate }
                .maxByOrNull { it.lastAccessedAt }
            if (first != null) {
                activateTab(first.id)
            } else {
                val tab = TabEntity(
                    id = UUID.randomUUID().toString(),
                    spaceId = id,
                    url = NEW_TAB_URL,
                    title = "New tab",
                    sortOrder = (_state.value.tabs.maxOfOrNull { it.sortOrder } ?: -1) + 1
                )
                db.tabDao().upsert(tab)
                _state.update {
                    it.copy(
                        activeTabId = tab.id,
                        addressText = "",
                        sheet = SheetState.None,
                        siteSettings = SiteSettingsEntity(""),
                        hiddenElements = emptyList(),
                        siteCookies = emptyList()
                    )
                }
                lastSiteHost = ""
            }
        }
    }

    fun createSpace(name: String, colorHex: String) {
        viewModelScope.launch {
            val space = SpaceEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim().ifEmpty { "Space" },
                colorHex = colorHex,
                iconKey = name.trim().take(1).uppercase().ifEmpty { "S" },
                sortOrder = _state.value.spaces.size
            )
            db.spaceDao().upsert(space)
            switchSpace(space.id)
        }
    }

    fun deleteSpace(id: String) {
        if (_state.value.spaces.size <= 1) return
        viewModelScope.launch {
            val space = _state.value.spaces.firstOrNull { it.id == id } ?: return@launch
            _state.value.tabs.filter { it.spaceId == id }.forEach { tab ->
                if (tab.isPrivate) {
                    pool?.destroyTab(tab.id)
                    privateTabs.remove(tab.id)
                } else {
                    pool?.sleepTab(tab.id)
                }
            }
            db.tabDao().deleteBySpace(id)
            db.spaceDao().delete(space)
            pushTabs()
            if (_state.value.activeSpaceId == id) switchSpace(_state.value.spaces.first { it.id != id }.id)
        }
    }

    // ---------- Omnibox ----------

    fun setOmniboxExpanded(expanded: Boolean) {
        val current = _state.value
        if (expanded) {
            val tab = current.activeTab()
            val text = if (tab != null && tab.url != NEW_TAB_URL) tab.url else ""
            val local = buildLocalSuggestions(text, current)
            _state.update {
                it.copy(
                    omniboxExpanded = true,
                    addressText = text,
                    suggestions = emptyList(),
                    localSuggestions = local
                )
            }
            if (text.isNotBlank()) onAddressChanged(text)
        } else {
            suggestJob?.cancel()
            _state.update {
                it.copy(
                    omniboxExpanded = false,
                    addressText = it.activeTab()?.displayAddress().orEmpty(),
                    suggestions = emptyList(),
                    localSuggestions = emptyList(),
                    historyMatches = emptyList()
                )
            }
        }
    }

    fun onAddressChanged(text: String) {
        _state.update { it.copy(addressText = text) }
        suggestJob?.cancel()
        val snapshot = _state.value
        val isPrivate = snapshot.activeTab()?.isPrivate == true
        _state.update { it.copy(localSuggestions = buildLocalSuggestions(text, snapshot)) }
        suggestJob = viewModelScope.launch {
            delay(120)
            if (isPrivate) {
                _state.update { it.copy(suggestions = emptyList(), historyMatches = emptyList()) }
                return@launch
            }
            val localHistory = if (text.isNotBlank()) db.historyDao().search(text, 6) else emptyList()
            _state.update { it.copy(historyMatches = localHistory) }
            val prefs = snapshot.prefs
            val endpoint = SearchEngines.suggestEndpoint(prefs.searchEngine, prefs.customSearchTemplate)
            val canRemote = prefs.suggestionsEnabled && endpoint != null && text.isNotBlank() &&
                !UrlClassifier.looksLikeUrl(text) && OmniboxCommands.parse(text) !is OmniboxAction.Execute
            val remote = if (canRemote) SearchSuggestClient.suggest(text, endpoint!!) else emptyList()
            _state.update { it.copy(suggestions = remote) }
        }
    }

    private fun buildLocalSuggestions(query: String, state: UiState): List<OmniboxSuggestion> {
        val q = query.trim().lowercase()
        fun matches(value: String, title: String): Boolean =
            q.isBlank() || value.lowercase().contains(q) || title.lowercase().contains(q)
        val activePrivate = state.activeTab()?.isPrivate == true
        val out = mutableListOf<OmniboxSuggestion>()
        state.tabs.asSequence()
            .filter { it.isPrivate == activePrivate && it.url != NEW_TAB_URL && matches(it.url, it.title) }
            .take(3)
            .forEach { out += OmniboxSuggestion(it.url, it.title.ifBlank { UrlClassifier.displayDomain(it.url) }, "tab") }
        if (!activePrivate) {
            state.bookmarks.asSequence()
                .filter { matches(it.url, it.title) }
                .take(3)
                .forEach { out += OmniboxSuggestion(it.url, it.title.ifBlank { UrlClassifier.displayDomain(it.url) }, "bookmark") }
            state.history.asSequence()
                .filter { matches(it.url, it.title) }
                .take(3)
                .forEach { out += OmniboxSuggestion(it.url, it.title.ifBlank { UrlClassifier.displayDomain(it.url) }, "history") }
        }
        val commands = if (q.startsWith("/")) {
            OmniboxCommands.suggestions(query)
        } else if (q.isEmpty()) {
            OmniboxCommands.commands.take(5).map { OmniboxSuggestion(it.token, it.hint, "command") }
        } else emptyList()
        out += commands
        return out.distinctBy { it.kind + it.value }.take(10)
    }

    // ---------- Site settings, cookies & Curtain ----------

    private suspend fun refreshSiteState(host: String) {
        val activeId = _state.value.activeTabId
        val isPrivateTab = _state.value.tabs.firstOrNull { it.id == activeId }?.isPrivate == true
        // Private tabs never read or write persisted per-site configuration.
        val settings = when {
            host.isBlank() -> SiteSettingsEntity("")
            isPrivateTab -> SiteSettingsEntity(host, shieldEnabled = _state.value.prefs.shieldDefault)
            else -> db.siteSettingsDao().get(host)
                ?: SiteSettingsEntity(host, shieldEnabled = _state.value.prefs.shieldDefault)
        }
        val hidden = if (host.isBlank() || isPrivateTab) emptyList() else db.hiddenElementDao().getByHost(host)
        if (host.isNotBlank() && !isPrivateTab) {
            curtainCssCache[host] = CurtainManager.buildCss(hidden.filter { it.enabled }.map { it.cssSelector }, settings.customCss)
            siteShieldCache[host] = settings.shieldEnabled
        }
        val cookies = if (host.isBlank() || isPrivateTab) emptyList() else cookieNamesFor(host)
        lastSiteHost = host
        _state.update {
            it.copy(
                siteSettings = settings,
                hiddenElements = hidden,
                siteCookies = cookies,
                shieldBlockedCount = activeId?.let { id -> shieldCounts[id] } ?: it.shieldBlockedCount
            )
        }
    }

    fun refreshSiteCookies() {
        if (_state.value.activeTab()?.isPrivate == true) {
            _state.update { it.copy(siteCookies = emptyList()) }
            return
        }
        val host = _state.value.siteSettings.host.ifBlank { UrlClassifier.displayDomain(_state.value.activeTab()?.url.orEmpty()) }
        _state.update { it.copy(siteCookies = if (host.isBlank()) emptyList() else cookieNamesFor(host)) }
    }

    fun clearSiteData() {
        if (_state.value.activeTab()?.isPrivate == true) {
            showToast("Site data can't be changed in Private")
            return
        }
        val host = _state.value.siteSettings.host
        if (host.isBlank()) return
        viewModelScope.launch {
            val names = cookieNamesFor(host)
            val manager = CookieManager.getInstance()
            val bases = listOf("https://$host", "http://$host")
            for (name in names) {
                for (base in bases) {
                    runCatching { manager.setCookie(base, "$name=; Max-Age=0; path=/") }
                }
            }
            runCatching { manager.flush() }
            runCatching {
                WebStorage.getInstance().deleteOrigin("https://$host")
                WebStorage.getInstance().deleteOrigin("http://$host")
            }
            pool?.get(_state.value.activeTabId.orEmpty())?.webView?.let { web ->
                runCatching {
                    web.evaluateJavascript(
                        "(function(){try{localStorage.clear();sessionStorage.clear();}catch(e){}})();", null
                    )
                }
            }
            refreshSiteCookies()
            showToast("Cleared cookies & site data for $host")
        }
    }

    private fun cookieNamesFor(host: String): List<String> {
        val manager = CookieManager.getInstance()
        return listOf("https://$host", "http://$host").flatMap { base ->
            runCatching { manager.getCookie(base) }.getOrNull().orEmpty().split(';')
        }.map { it.trim().substringBefore('=').trim() }
            .filter { it.isNotEmpty() && it.length <= 80 }
            .distinct()
            .take(40)
    }

    fun setSiteSettings(transform: (SiteSettingsEntity) -> SiteSettingsEntity) {
        val current = _state.value
        val host = current.siteSettings.host
        if (host.isBlank()) return
        val previous = current.siteSettings
        val next = transform(previous)
        val isPrivateTab = current.activeTab()?.isPrivate == true
        viewModelScope.launch {
            if (!isPrivateTab) {
                db.siteSettingsDao().upsert(next)
                siteShieldCache[host] = next.shieldEnabled
                curtainCssCache[host] = CurtainManager.buildCss(
                    current.hiddenElements.filter { it.enabled }.map { it.cssSelector }, next.customCss
                )
            }
            _state.update { it.copy(siteSettings = next) }
            val runtime = pool?.get(_state.value.activeTabId.orEmpty()) ?: return@launch
            val web = runtime.webView
            web.settings.javaScriptEnabled = next.jsEnabled
            web.settings.textZoom = next.zoomPercent.coerceIn(50, 200)
            web.settings.useWideViewPort = next.desktopMode
            web.settings.loadWithOverviewMode = next.desktopMode
            web.settings.userAgentString = if (next.desktopMode) DESKTOP_USER_AGENT
            else WebSettings.getDefaultUserAgent(appContext)
            if (isPrivateTab) {
                // Apply transient CSS to this private WebView only; never touch shared caches.
                val css = CurtainManager.buildCss(emptyList(), next.customCss)
                runCatching { web.evaluateJavascript(CurtainManager.documentStartScript(css), null) }
            } else {
                runtime.client.applyCurtain(web)
            }
            if (next.desktopMode != previous.desktopMode) web.reload()
        }
    }

    fun updateCustomCss(css: String) {
        val sanitized = CurtainManager.sanitizeCustomCss(css).ifBlank { null }
        val isPrivate = _state.value.activeTab()?.isPrivate == true
        setSiteSettings { it.copy(customCss = sanitized) }
        showToast(
            when {
                isPrivate && sanitized == null -> "Custom CSS cleared for this Private tab"
                isPrivate -> "Custom CSS applied to this Private tab"
                sanitized == null -> "Custom CSS cleared"
                else -> "Custom CSS saved"
            }
        )
    }

    private fun applyCurtainToActive() {
        val id = _state.value.activeTabId ?: return
        pool?.get(id)?.let { runtime ->
            runtime.client.applyCurtain(runtime.webView)
        }
    }

    fun startCurtainPicker() {
        val tab = _state.value.activeTab() ?: return
        if (tab.isPrivate) {
            showToast("Curtain is unavailable in Private tabs")
            return
        }
        val tabId = tab.id
        val web = pool?.get(tabId)?.webView ?: run {
            showToast("Open a page to hide elements")
            return
        }
        _state.update { it.copy(sheet = SheetState.None, curtainActive = true, curtainCandidate = null) }
        runCatching {
            appContext.assets.open("js/curtain_picker.js").bufferedReader().use { it.readText() }
                .let { script -> web.evaluateJavascript(script, null) }
        }
        showToast("Tap an element to hide it")
    }

    fun cancelCurtainPicker() {
        val web = pool?.get(_state.value.activeTabId.orEmpty())?.webView
        runCatching { web?.evaluateJavascript("window.__cobwebCurtainCancel && window.__cobwebCurtainCancel();", null) }
        _state.update { it.copy(curtainActive = false, curtainCandidate = null) }
    }

    fun confirmCurtainHide() {
        if (_state.value.activeTab()?.isPrivate == true) {
            cancelCurtainPicker()
            return
        }
        val candidate = _state.value.curtainCandidate ?: return
        val selector = CurtainManager.sanitizeSelector(candidate.selector) ?: run {
            cancelCurtainPicker()
            return
        }
        val host = _state.value.siteSettings.host
        if (host.isBlank()) return
        viewModelScope.launch {
            val entity = HiddenElementEntity(host = host, cssSelector = selector)
            val id = db.hiddenElementDao().insert(entity)
            val saved = entity.copy(id = id)
            val updated = db.hiddenElementDao().getByHost(host)
            val settings = db.siteSettingsDao().get(host) ?: _state.value.siteSettings
            curtainCssCache[host] = CurtainManager.buildCss(updated.filter { it.enabled }.map { it.cssSelector }, settings.customCss)
            _state.update {
                it.copy(curtainActive = false, curtainCandidate = null, hiddenElements = updated, curtainUndo = saved)
            }
            applyCurtainToActive()
            curtainUndoJob?.cancel()
            curtainUndoJob = viewModelScope.launch {
                delay(5000)
                _state.update { s -> if (s.curtainUndo?.id == saved.id) s.copy(curtainUndo = null) else s }
            }
        }
    }

    fun undoCurtainHide() {
        if (_state.value.activeTab()?.isPrivate == true) {
            _state.update { it.copy(curtainUndo = null) }
            return
        }
        val entity = _state.value.curtainUndo ?: return
        curtainUndoJob?.cancel()
        viewModelScope.launch {
            db.hiddenElementDao().delete(entity)
            val host = entity.host
            val updated = db.hiddenElementDao().getByHost(host)
            val settings = db.siteSettingsDao().get(host) ?: _state.value.siteSettings.takeIf { it.host == host }
                ?: SiteSettingsEntity(host)
            curtainCssCache[host] = CurtainManager.buildCss(updated.filter { it.enabled }.map { it.cssSelector }, settings.customCss)
            _state.update { it.copy(hiddenElements = updated, curtainUndo = null) }
            applyCurtainToActive()
            showToast("Element restored")
        }
    }

    fun toggleHiddenElement(element: HiddenElementEntity, enabled: Boolean) {
        if (_state.value.activeTab()?.isPrivate == true) return
        viewModelScope.launch {
            db.hiddenElementDao().insert(element.copy(enabled = enabled))
            val host = element.host
            val updated = db.hiddenElementDao().getByHost(host)
            val settings = db.siteSettingsDao().get(host) ?: _state.value.siteSettings.takeIf { it.host == host }
                ?: SiteSettingsEntity(host)
            curtainCssCache[host] = CurtainManager.buildCss(updated.filter { it.enabled }.map { it.cssSelector }, settings.customCss)
            _state.update { it.copy(hiddenElements = updated) }
            applyCurtainToActive()
        }
    }

    fun removeHiddenElement(element: HiddenElementEntity) {
        if (_state.value.activeTab()?.isPrivate == true) return
        viewModelScope.launch {
            db.hiddenElementDao().delete(element)
            val host = element.host
            val updated = db.hiddenElementDao().getByHost(host)
            val settings = db.siteSettingsDao().get(host) ?: _state.value.siteSettings.takeIf { it.host == host }
                ?: SiteSettingsEntity(host)
            curtainCssCache[host] = CurtainManager.buildCss(updated.filter { it.enabled }.map { it.cssSelector }, settings.customCss)
            _state.update { it.copy(hiddenElements = updated) }
            applyCurtainToActive()
            showToast("Element restored")
        }
    }

    fun clearHiddenElements() {
        if (_state.value.activeTab()?.isPrivate == true) return
        val host = _state.value.siteSettings.host
        if (host.isBlank()) return
        viewModelScope.launch {
            db.hiddenElementDao().clearHost(host)
            val settings = db.siteSettingsDao().get(host) ?: _state.value.siteSettings
            curtainCssCache[host] = CurtainManager.buildCss(emptyList(), settings.customCss)
            _state.update { it.copy(hiddenElements = emptyList()) }
            applyCurtainToActive()
            showToast("Restored hidden elements on $host")
        }
    }

    // ---------- Reader, Find, fullscreen, PiP ----------

    fun enterReaderMode() {
        val web = pool?.get(_state.value.activeTabId.orEmpty())?.webView ?: run {
            showToast("Open a page to use Reading Mode")
            return
        }
        ReaderModeController.loadScript(web) {
            ReaderModeController.extract(web) { article ->
                _state.update { it.copy(readerArticle = article) }
                if (article == null) showToast("Reading mode unavailable on this page")
            }
        }
    }

    fun exitReaderMode() = _state.update { it.copy(readerArticle = null) }

    fun setReaderAppearance(
        theme: String? = null,
        serif: Boolean? = null,
        scale: Float? = null,
        highContrast: Boolean? = null
    ) {
        _state.update {
            it.copy(
                readerTheme = theme ?: it.readerTheme,
                readerSerif = serif ?: it.readerSerif,
                readerFontScale = (scale ?: it.readerFontScale).coerceIn(0.85f, 1.5f),
                readerHighContrast = highContrast ?: it.readerHighContrast
            )
        }
    }

    fun setFindOpen(open: Boolean) {
        _state.update { it.copy(findOpen = open, findQuery = if (open) it.findQuery else "", findTotal = 0, findActive = 0) }
        if (!open) pool?.get(_state.value.activeTabId.orEmpty())?.webView?.clearMatches()
    }

    fun findNext(reverse: Boolean = false) {
        pool?.get(_state.value.activeTabId.orEmpty())?.webView?.findNext(reverse)
    }

    fun onFindQuery(query: String) {
        _state.update { it.copy(findQuery = query) }
        pool?.get(_state.value.activeTabId.orEmpty())?.webView?.findAllAsync(query)
    }

    fun clearFileChooser() {
        pendingFileChooser?.onReceiveValue(null)
        pendingFileChooser = null
    }

    fun setFullscreenView(view: View?) {
        fullscreenView = view
        hintJob?.cancel()
        _state.update { it.copy(fullscreenVideo = view != null, fullscreenHint = view != null) }
        if (view != null) {
            hintJob = viewModelScope.launch {
                delay(3200)
                _state.update { it.copy(fullscreenHint = false) }
            }
        }
    }

    fun exitFullscreen() {
        val active = _state.value.activeTabId
        val runtime = active?.let { pool?.get(it) }
        if (runtime != null) {
            runtime.chrome.exitFullscreen()
        } else {
            setFullscreenView(null)
        }
        _state.update { it.copy(fullscreenVideo = false, fullscreenHint = false) }
    }

    // ---------- Library, settings, backup, sync ----------

    fun setSheet(sheet: SheetState) {
        if (sheet == SheetState.SiteCard) {
            val host = UrlClassifier.displayDomain(_state.value.activeTab()?.url.orEmpty())
            viewModelScope.launch {
                refreshSiteState(host)
                refreshSiteCookies()
            }
        }
        _state.update {
            it.copy(
                sheet = sheet,
                omniboxExpanded = false,
                localSuggestions = emptyList(),
                suggestions = emptyList(),
                selectedTabIds = if (sheet == SheetState.TabSwitcher) it.selectedTabIds else emptySet()
            )
        }
    }

    fun updatePrefs(transform: (BrowserPreferences) -> BrowserPreferences) {
        viewModelScope.launch {
            prefsRepo.update(transform)
            val p = prefsRepo.flow.first()
            pool?.pullToRefreshEnabled = p.pullToRefresh
            _state.update { it.copy(prefs = p) }
            val id = _state.value.activeTabId ?: return@launch
            pool?.get(id)?.let { runtime ->
                pool?.applyDarken(runtime.webView, p.darkenPages && isDarkTheme(p))
                pool?.applyThirdPartyCookies(runtime.webView, p.blockThirdPartyCookies, runtime.isPrivate)
            }
        }
    }

    fun resetPreferences() {
        updatePrefs { PreferencesDefaults.reset(it) }
        showToast("Settings reset to defaults")
    }

    fun toggleBookmark() {
        val tab = _state.value.activeTab() ?: return
        if (tab.url == NEW_TAB_URL) return
        viewModelScope.launch {
            val existing = _state.value.bookmarks.firstOrNull { it.url == tab.url }
            if (existing != null) {
                db.bookmarkDao().delete(existing)
                showToast("Bookmark removed")
            } else {
                db.bookmarkDao().upsert(
                    BookmarkEntity(
                        id = UUID.randomUUID().toString(),
                        url = tab.url,
                        title = tab.title.ifBlank { UrlClassifier.displayDomain(tab.url) }
                    )
                )
                showToast("Bookmarked")
            }
        }
    }

    fun addBookmark() = toggleBookmark()

    fun setBookmarkFolder(bookmark: BookmarkEntity, rawFolder: String) {
        val folder = FolderPath.normalize(rawFolder)
        viewModelScope.launch {
            db.bookmarkDao().upsert(bookmark.copy(folder = folder))
            showToast(if (folder == null) "Removed from folder" else "Moved to $folder")
        }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { db.bookmarkDao().delete(bookmark) }
    }

    fun deleteHistory(entry: HistoryEntity) {
        viewModelScope.launch { db.historyDao().delete(entry) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            db.historyDao().clearAll()
            val archived = db.archivedTabDao().getAll()
            archived.forEach { a -> a.thumbnailPath?.let { runCatching { File(it).delete() } } }
            db.archivedTabDao().clearAll()
            showToast("History cleared")
        }
    }

    fun clearArchivedTabs() {
        viewModelScope.launch {
            val archived = db.archivedTabDao().getAll()
            archived.forEach { a -> a.thumbnailPath?.let { runCatching { File(it).delete() } } }
            db.archivedTabDao().clearAll()
        }
    }

    fun goBackIfPossible(): Boolean {
        val web = pool?.get(_state.value.activeTabId.orEmpty())?.webView ?: return false
        if (!web.canGoBack()) return false
        web.goBack()
        return true
    }

    fun showMessage(text: String) = showToast(text)

    // ---------- Archived tabs, offline pages & maintenance ----------

    private suspend fun archiveTabInternal(tab: TabEntity) {
        val thumb = if (tab.isPrivate) {
            pool?.destroyTab(tab.id)
            null
        } else {
            pool?.sleepTab(tab.id)
        }
        removeTab(tab)
        if (!tab.isPrivate) {
            db.archivedTabDao().insert(
                ArchivedTabEntity(
                    id = tab.id,
                    spaceId = tab.spaceId,
                    url = tab.url,
                    title = tab.title.ifBlank { UrlClassifier.displayDomain(tab.url) },
                    thumbnailPath = thumb,
                    archivedAt = System.currentTimeMillis()
                )
            )
        }
        shieldCounts.remove(tab.id)
        pendingHttpFallback.remove(tab.id)
        _state.update { it.copy(playingTabs = it.playingTabs - tab.id, awakeTabIds = it.awakeTabIds - tab.id) }
    }

    fun maintenanceTick() {
        val snapshot = _state.value
        val activeId = snapshot.activeTabId.orEmpty()
        pool?.evictExcept(activeId, keepAwakeIds())
        val timeout = snapshot.prefs.sleepingTimeoutMinutes
        if (timeout > 0) {
            val cutoff = System.currentTimeMillis() - timeout * 60_000L
            snapshot.tabs.filter { it.id != activeId && !it.keepAwake && it.lastAccessedAt < cutoff }
                .forEach { sleepTab(it.id) }
        }
        val days = snapshot.prefs.autoCloseDays
        if (days > 0) {
            val cutoff = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
            val idle = snapshot.tabs.filter {
                !it.isPrivate && it.id != activeId && !it.keepAwake && !it.isPinned &&
                    it.url != NEW_TAB_URL && it.lastAccessedAt < cutoff
            }
            if (idle.isNotEmpty()) {
                viewModelScope.launch {
                    idle.forEach { tab ->
                        if (_state.value.tabs.any { it.id == tab.id }) archiveTabInternal(tab)
                    }
                }
            }
        }
        val retentionCutoff = System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
        viewModelScope.launch(Dispatchers.IO) {
            val stale = db.archivedTabDao().getAll().filter { it.archivedAt < retentionCutoff }
            stale.forEach { a -> a.thumbnailPath?.let { runCatching { File(it).delete() } } }
            if (stale.isNotEmpty()) db.archivedTabDao().clearBefore(retentionCutoff)
        }
        _state.update { it.copy(awakeTabIds = pool?.liveTabIds() ?: emptySet()) }
        maybeWeeklyShieldRefresh()
    }

    fun restoreArchivedTab(archived: ArchivedTabEntity) {
        viewModelScope.launch {
            db.archivedTabDao().delete(archived)
            archived.thumbnailPath?.let { runCatching { File(it).delete() } }
            openUrl(archived.url, spaceId = archived.spaceId)
        }
    }

    fun deleteArchivedTab(archived: ArchivedTabEntity) {
        viewModelScope.launch {
            db.archivedTabDao().delete(archived)
            archived.thumbnailPath?.let { runCatching { File(it).delete() } }
        }
    }

    fun savePageOffline() {
        val tab = _state.value.activeTab() ?: return
        val web = pool?.get(tab.id)?.webView ?: run {
            showToast("Open a page to save offline")
            return
        }
        if (tab.url == NEW_TAB_URL) return
        val js = """(function(){try{return JSON.stringify({title:document.title||'',html:'<!doctype html>\n'+document.documentElement.outerHTML});}catch(e){return null;}})()"""
        web.evaluateJavascript(js) { raw ->
            if (raw.isNullOrBlank() || raw == "null") {
                showToast("Could not save page")
                return@evaluateJavascript
            }
            val jsonStr = runCatching { JSONTokener(raw).nextValue() as? String ?: raw }.getOrDefault(raw)
            val obj = runCatching { JSONObject(jsonStr) }.getOrNull()
            val html = obj?.optString("html").orEmpty()
            if (html.isBlank() || html.length > 4_000_000) {
                showToast(if (html.length > 4_000_000) "Page too large to save offline" else "Could not save page")
                return@evaluateJavascript
            }
            val title = obj?.optString("title").orEmpty().ifBlank { tab.title }.ifBlank { UrlClassifier.displayDomain(tab.url) }.ifBlank { "Saved page" }
            val id = UUID.randomUUID().toString()
            val base = "<base href=\"${tab.url.replace("\"", "&quot;")}\">"
            val headMatch = Regex("<head[^>]*>", RegexOption.IGNORE_CASE).find(html)
            val withBase = if (headMatch != null) {
                val end = headMatch.range.last + 1
                html.substring(0, end) + base + html.substring(end)
            } else html
            viewModelScope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val dir = File(appContext.filesDir, "offline").apply { mkdirs() }
                        File(dir, "$id.html").writeText(withBase, Charsets.UTF_8)
                        db.offlinePageDao().insert(OfflinePageEntity(id = id, url = tab.url, title = title))
                    }
                    showToast("Saved for offline")
                }.onFailure { showToast("Could not save page") }
            }
        }
    }

    fun openOfflinePage(page: OfflinePageEntity) {
        setSheet(SheetState.None)
        openUrl("https://appassets.androidplatform.net/offline/${page.id}.html", titleOverride = page.title)
    }

    fun deleteOfflinePage(page: OfflinePageEntity) {
        viewModelScope.launch {
            runCatching { File(File(appContext.filesDir, "offline"), "${page.id}.html").delete() }
            db.offlinePageDao().delete(page)
        }
    }

    // ---------- Downloads ----------

    private fun queryDownloads(): List<DownloadItem> {
        val manager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val items = mutableListOf<DownloadItem>()
        val cursor = runCatching { manager.query(DownloadManager.Query()) }.getOrNull() ?: return emptyList()
        cursor.use { c ->
            val idIdx = c.getColumnIndex(DownloadManager.COLUMN_ID)
            val titleIdx = c.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val sizeIdx = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val doneIdx = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val statusIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val reasonIdx = c.getColumnIndex(DownloadManager.COLUMN_REASON)
            val uriIdx = c.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
            val originalIdx = c.getColumnIndex(DownloadManager.COLUMN_URI)
            val mimeIdx = c.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
            while (c.moveToNext()) {
                items.add(
                    DownloadItem(
                        id = if (idIdx >= 0) c.getLong(idIdx) else 0L,
                        fileName = if (titleIdx >= 0) c.getString(titleIdx).orEmpty() else "Download",
                        sizeBytes = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L,
                        bytesDownloaded = if (doneIdx >= 0) c.getLong(doneIdx) else 0L,
                        status = if (statusIdx >= 0) c.getInt(statusIdx) else 0,
                        reason = if (reasonIdx >= 0) c.getInt(reasonIdx) else 0,
                        uriString = if (uriIdx >= 0) c.getString(uriIdx) else null,
                        localUri = if (uriIdx >= 0) c.getString(uriIdx) else null,
                        originalUrl = if (originalIdx >= 0) c.getString(originalIdx) else null,
                        mimeType = if (mimeIdx >= 0) c.getString(mimeIdx) else null
                    )
                )
            }
        }
        val merged = items + pausedDownloads.values
        return merged.sortedByDescending { it.id }
    }

    fun refreshDownloads() {
        viewModelScope.launch(Dispatchers.IO) {
            val items = queryDownloads()
            _state.update { it.copy(downloads = items) }
        }
    }

    fun deleteDownload(item: DownloadItem) {
        DownloadNotifier.cancel(appContext, item)
        runCatching {
            item.localUri?.let { Uri.parse(it) }?.let { uri ->
                if (uri.scheme == "content") appContext.contentResolver.delete(uri, null, null)
                else uri.path?.let { File(it).delete() }
            }
        }
        val manager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        runCatching { manager.remove(item.id) }
        pausedDownloads.remove(item.id)
        trackedDownloads.remove(item.id)
        refreshDownloads()
    }

    fun pauseDownload(item: DownloadItem) {
        val manager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        runCatching { manager.remove(item.id) }
        DownloadNotifier.cancel(appContext, item)
        trackedDownloads.remove(item.id)
        pausedDownloads[item.id] = item.copy(status = -1)
        _state.update { it.copy(downloads = queryDownloads()) }
    }

    fun resumeDownload(item: DownloadItem) {
        pausedDownloads.remove(item.id)
        val url = item.originalUrl ?: item.uriString ?: return
        enqueueDownload(url, item.fileName, item.mimeType)
    }

    fun retryDownload(item: DownloadItem) {
        val url = item.originalUrl ?: return
        val manager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        runCatching { manager.remove(item.id) }
        DownloadNotifier.cancel(appContext, item)
        pausedDownloads.remove(item.id)
        trackedDownloads.remove(item.id)
        completedNotified.remove(item.id)
        failedNotified.remove(item.id)
        enqueueDownload(url, item.fileName, item.mimeType)
    }

    private fun enqueueDownload(url: String, fileName: String, mimeType: String?) {
        val manager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val canNotify = DownloadNotifier.canPost(appContext)
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setNotificationVisibility(
                if (canNotify) DownloadManager.Request.VISIBILITY_HIDDEN
                else DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )
            if (_state.value.prefs.downloadLocation == "app") {
                setDestinationInExternalFilesDir(appContext, Environment.DIRECTORY_DOWNLOADS, "Cobweb/$fileName")
            } else {
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Cobweb/$fileName")
            }
            if (!mimeType.isNullOrBlank()) setMimeType(mimeType)
            setTitle(fileName)
        }
        _permissionRequests.tryEmit(Unit)
        val id = runCatching { manager.enqueue(request) }.getOrNull() ?: run {
            showToast("Could not start download")
            return
        }
        trackedDownloads.add(id)
        startDownloadWatcher()
        refreshDownloads()
    }

    private fun startDownloadWatcher() {
        if (downloadWatchJob?.isActive == true) return
        downloadWatchJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive && trackedDownloads.isNotEmpty()) {
                val items = queryDownloads()
                _state.update { it.copy(downloads = items) }
                for (item in items) {
                    if (item.id !in trackedDownloads) continue
                    when (item.status) {
                        DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING -> {
                            if (item.id !in completedNotified && item.id !in failedNotified) {
                                DownloadNotifier.notifyProgress(appContext, item)
                            }
                        }
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            if (completedNotified.add(item.id)) {
                                DownloadNotifier.notifyComplete(appContext, item)
                            }
                            trackedDownloads.remove(item.id)
                        }
                        DownloadManager.STATUS_FAILED -> {
                            if (failedNotified.add(item.id)) {
                                DownloadNotifier.notifyFailed(appContext, item)
                            }
                            trackedDownloads.remove(item.id)
                        }
                    }
                }
                if (trackedDownloads.isNotEmpty()) delay(1000)
            }
        }
    }

    // ---------- Backup & folder sync ----------

    private suspend fun buildBackupData(): BackupData {
        val p = prefsRepo.flow.first()
        return BackupData(
            spaces = db.spaceDao().getAll().map(BackupMappers::spaceToJson),
            tabs = db.tabDao().getAll().filter { !it.isPrivate }.map(BackupMappers::tabToJson),
            bookmarks = db.bookmarkDao().getAll().map(BackupMappers::bookmarkToJson),
            hiddenElements = db.hiddenElementDao().getAll().map(BackupMappers::hiddenToJson),
            siteSettings = db.siteSettingsDao().getAll().map(BackupMappers::siteToJson),
            preferences = LocalBackupManager.preferencesToJson(p)
        )
    }

    private suspend fun applyBackupData(data: BackupData) {
        data.spaces.forEach { db.spaceDao().upsert(BackupMappers.spaceFromJson(it)) }
        data.tabs.forEach { j ->
            val tab = BackupMappers.tabFromJson(j).copy(isPrivate = false)
            if (tab.url.isNotBlank()) db.tabDao().upsert(tab)
        }
        data.bookmarks.forEach { db.bookmarkDao().upsert(BackupMappers.bookmarkFromJson(it)) }
        data.hiddenElements.forEach { db.hiddenElementDao().insert(BackupMappers.hiddenFromJson(it)) }
        data.siteSettings.forEach { db.siteSettingsDao().upsert(BackupMappers.siteFromJson(it)) }
        data.preferences?.let { pj ->
            prefsRepo.update { base -> LocalBackupManager.preferencesFromJson(pj, base) }
        }
        // Reapply hidden-element CSS for the active host after import.
        refreshSiteState(UrlClassifier.displayDomain(_state.value.activeTab()?.url.orEmpty()))
        applyCurtainToActive()
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val data = buildBackupData()
                LocalBackupManager.write(appContext, uri, data)
                showToast("Backup exported")
            }.onFailure { showToast("Export failed") }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val data = LocalBackupManager.read(appContext, uri)
                applyBackupData(data)
                showToast("Backup imported")
            }.onFailure { showToast("Import failed") }
        }
    }

    fun setSyncFolder(uri: Uri) {
        viewModelScope.launch {
            prefsRepo.update { it.copy(syncFolderUri = uri.toString()) }
            showToast("Folder sync enabled")
            syncToFolder(showToast = true)
        }
    }

    fun syncToFolder(showToast: Boolean = false) {
        viewModelScope.launch {
            val p = prefsRepo.flow.first()
            val treeUri = p.syncFolderUri
            if (treeUri.isBlank()) {
                if (showToast) showToast("Choose a sync folder first")
                return@launch
            }
            val data = buildBackupData()
            LocalBackupManager.writeToTree(appContext, Uri.parse(treeUri), data)
                .onSuccess {
                    prefsRepo.update { it.copy(lastSyncAt = System.currentTimeMillis()) }
                    if (showToast) showToast("Synced to folder")
                }
                .onFailure { if (showToast) showToast("Folder sync failed") }
        }
    }

    fun restoreFromSyncFolder() {
        viewModelScope.launch {
            val p = prefsRepo.flow.first()
            val treeUri = p.syncFolderUri
            if (treeUri.isBlank()) {
                showToast("Choose a sync folder first")
                return@launch
            }
            LocalBackupManager.readFromTree(appContext, Uri.parse(treeUri))
                .onSuccess {
                    applyBackupData(it)
                    showToast("Restored from sync folder")
                }
                .onFailure { showToast("No backup found in sync folder") }
        }
    }

    // ---------- Shield, private session, HTTP fallback ----------

    fun updateShieldFilters() = refreshShieldFilters(silent = false)

    private fun refreshShieldFilters(silent: Boolean) {
        viewModelScope.launch {
            if (!silent) showToast("Updating Shield filter list…")
            val url = _state.value.prefs.shieldFilterUrl
            ShieldBlocklistUpdater.fetchAndCache(appContext, url)
                .onSuccess { domains ->
                    container.shieldEngine.updateDomains(domains)
                    prefsRepo.update { it.copy(shieldLastUpdated = System.currentTimeMillis()) }
                    if (!silent) showToast("Shield list updated (${domains.size} domains)")
                }
                .onFailure { if (!silent) showToast("Shield update failed: ${it.message ?: "network error"}") }
        }
    }

    /** Weekly Wi-Fi-only shield refresh; never runs on metered networks and never without HTTPS. */
    private fun maybeWeeklyShieldRefresh() {
        val now = System.currentTimeMillis()
        if (now - lastWeeklyShieldCheck < 6L * 60L * 60L * 1000L) return
        lastWeeklyShieldCheck = now
        val prefs = _state.value.prefs
        if (!prefs.shieldFilterUrl.startsWith("https://", ignoreCase = true)) return
        if (now - prefs.shieldLastUpdated < 7L * 24L * 60L * 60L * 1000L) return
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return
        val onWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (onWifi) refreshShieldFilters(silent = true)
    }

    fun supportsMultiProfile(): Boolean = container.privateSessionManager.supportsMultiProfile

    fun clearPrivateData() {
        viewModelScope.launch {
            val privateIds = privateTabs.keys.toList()
            privateIds.forEach { id -> pool?.destroyTab(id) }
            privateTabs.clear()
            shieldCounts.keys.removeAll(privateIds.toSet())
            privateIds.forEach { pendingHttpFallback.remove(it); lastFailedUrl.remove(it) }
            val merged = mergedTabs()
            _state.update { current ->
                val activeId = current.activeTabId?.takeIf { id -> id !in privateIds && merged.any { it.id == id } }
                    ?: merged.firstOrNull { !it.isPrivate }?.id
                val next = merged.firstOrNull { it.id == activeId }
                current.copy(
                    tabs = merged,
                    activeTabId = activeId,
                    addressText = next?.displayAddress().orEmpty(),
                    omniboxExpanded = false,
                    playingTabs = current.playingTabs - privateIds.toSet(),
                    awakeTabIds = (pool?.liveTabIds() ?: emptySet()),
                    shieldBlockedCount = activeId?.let { shieldCounts[it] } ?: 0,
                    peekLink = null
                )
            }
            val newActive = _state.value.activeTab()
            if (newActive != null && !newActive.isPrivate) {
                refreshSiteState(UrlClassifier.displayDomain(newActive.url))
            } else {
                lastSiteHost = null
                _state.update { it.copy(siteSettings = SiteSettingsEntity(""), hiddenElements = emptyList(), siteCookies = emptyList()) }
            }
            if (privateFaviconHosts.isNotEmpty()) {
                val hosts = privateFaviconHosts.toSet()
                privateFaviconHosts.clear()
                _state.update { s -> s.copy(favicons = s.favicons - hosts) }
            }
            container.privateSessionManager.clearPrivateData()
            showToast("Private session data cleared")
        }
    }

    fun onAppClosing() {
        runCatching { pool?.destroyPrivateTabs() }
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { container.privateSessionManager.clearPrivateData() }
        }
    }

    override fun onCleared() {
        super.onCleared()
        onAppClosing()
    }

    /** Called from Activity.onTrimMemory; releases RAM caches without touching saved state. */
    fun onTrimMemory(level: Int) {
        pool?.trimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
            val keep = _state.value.tabs.map { UrlClassifier.displayDomain(it.url) }
                .filter { it.isNotBlank() }.toSet()
            _state.update { s ->
                val trimmed = s.favicons.filterKeys { it in keep }
                if (trimmed.size == s.favicons.size) s else s.copy(favicons = trimmed)
            }
        }
    }

    fun onSslErrorDismiss() = _state.update { it.copy(sslErrorHost = null) }
    fun dismissHttpFallback() {
        val tab = _state.value.activeTab()
        _state.update { it.copy(httpFallbackPromptHost = null) }
        if (tab != null) {
            val failed = lastFailedUrl[tab.id]
            if (failed != null) {
                val encoded = URLEncoder.encode(failed, "UTF-8")
                pool?.get(tab.id)?.webView?.loadUrl("https://appassets.androidplatform.net/assets/error.html?url=$encoded")
            }
        }
    }

    /**
     * Explicit consent for a plain-HTTP fallback. Cobweb's network security
     * config blocks cleartext at the platform layer, so after this explicit
     * confirmation the URL is handed to the user's browser — never loaded
     * silently and never downgraded inside Cobweb.
     */
    fun allowHttpForHost(host: String) {
        val tab = _state.value.activeTab() ?: return
        val pending = pendingHttpFallback[tab.id]
        val httpUrl = pending?.second ?: tab.url.replaceFirst("https://", "http://")
        pendingHttpFallback.remove(tab.id)
        lastFailedUrl.remove(tab.id)
        _state.update { it.copy(httpFallbackPromptHost = null) }
        runCatching {
            appContext.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(httpUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            showToast("Opened over HTTP in your browser")
        }.onFailure { showToast("No browser available for HTTP") }
    }

    fun setSplitView(enabled: Boolean) {
        val current = _state.value
        if (!enabled) {
            _state.update { it.copy(splitView = false, secondaryTabId = null) }
            return
        }
        val secondary = current.tabs.lastOrNull { it.id != current.activeTabId }?.id
        if (secondary == null) {
            showToast("Open another tab for Split View")
            return
        }
        _state.update { it.copy(splitView = true, secondaryTabId = secondary) }
    }

    fun togglePillCollapse(collapsed: Boolean) = _state.update { it.copy(pillCollapsed = collapsed) }

    fun dismissToast() = _state.update { it.copy(toast = null) }

    private fun showToast(text: String) {
        _state.update { it.copy(toast = text) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2600)
            _state.update { it.copy(toast = null) }
        }
    }

    // ---------- WebView attachment ----------

    /** Called from Compose on the main thread to obtain and load the active WebView. */
    fun obtainWebView(tab: TabEntity): WebView? {
        val engine = pool ?: return null
        val host = UrlClassifier.displayDomain(tab.url)
        val isPrivate = tab.isPrivate
        val settings = if (isPrivate) {
            SiteSettingsEntity(host, shieldEnabled = _state.value.prefs.shieldDefault)
        } else {
            _state.value.siteSettings.takeIf { it.host == host }
                ?: SiteSettingsEntity(host, shieldEnabled = shieldEnabledForHost(host))
        }
        val prefs = _state.value.prefs
        val runtime: TabRuntime = engine.acquire(
            tab = tab,
            site = settings,
            curtainCss = { h -> if (isPrivate) "" else curtainCssCache[h] ?: "" },
            isShieldEnabled = { h ->
                if (isPrivate) {
                    val cur = _state.value
                    if (cur.activeTabId == tab.id && cur.siteSettings.host == h) cur.siteSettings.shieldEnabled
                    else cur.prefs.shieldDefault
                } else {
                    shieldEnabledForHost(h)
                }
            },
            allowHttp = { h -> isHttpAllowedForHost(h) },
            darkenPages = prefs.darkenPages && isDarkTheme(prefs),
            blockThirdPartyCookies = prefs.blockThirdPartyCookies
        )
        val cleanUrl = UrlSanitizer.sanitize(tab.url)
        if (tab.url != NEW_TAB_URL && loadedUrls[tab.id] != cleanUrl) {
            var targetUrl = cleanUrl
            if (targetUrl.startsWith("http://", ignoreCase = true) && !isHttpAllowedForHost(host)) {
                val upgraded = UrlClassifier.upgradeToHttps(targetUrl)
                pendingHttpFallback[tab.id] = upgraded to targetUrl
                targetUrl = upgraded
            }
            loadedUrls[tab.id] = targetUrl
            runtime.webView.loadUrl(targetUrl)
        }
        if (tab.id !in _state.value.awakeTabIds) {
            viewModelScope.launch { _state.update { it.copy(awakeTabIds = it.awakeTabIds + tab.id) } }
        }
        viewModelScope.launch {
            delay(40)
            refreshNavigationState(tab.id)
        }
        return runtime.webView
    }

    // ---------- BrowserEvents ----------

    override fun onPageStarted(tabId: String, url: String) {
        if (url.contains("appassets.androidplatform.net/assets/error.html")) {
            if (_state.value.activeTabId == tabId) {
                _state.update { it.copy(isLoadingPage = false, progress = 100) }
            }
            return
        }
        if (_state.value.activeTabId == tabId) {
            shieldCounts[tabId] = 0
            _state.update {
                it.copy(
                    isLoadingPage = true,
                    progress = 5,
                    secure = url.startsWith("https://"),
                    shieldBlockedCount = 0,
                    canGoForward = false
                )
            }
        }
        viewModelScope.launch {
            val tab = getTab(tabId) ?: return@launch
            val updated = tab.copy(url = url, lastAccessedAt = System.currentTimeMillis())
            persistTab(updated)
            val host = UrlClassifier.displayDomain(url)
            if (_state.value.activeTabId == tabId) {
                refreshSiteState(host)
                if (!_state.value.omniboxExpanded) {
                    _state.update { it.copy(addressText = updated.displayAddress()) }
                }
            }
        }
    }

    override fun onPageFinished(tabId: String, url: String, title: String?) {
        if (url.contains("appassets.androidplatform.net/assets/error.html")) {
            if (_state.value.activeTabId == tabId) {
                _state.update { it.copy(isLoadingPage = false, progress = 100) }
            }
            return
        }
        loadedUrls[tabId] = url
        pendingHttpFallback.remove(tabId)
        val host = UrlClassifier.displayDomain(url)
        val isActive = _state.value.activeTabId == tabId
        if (isActive) {
            _state.update { it.copy(isLoadingPage = false, progress = 100, secure = url.startsWith("https://")) }
            viewModelScope.launch {
                delay(50)
                refreshNavigationState(tabId)
            }
        }
        viewModelScope.launch {
            val existing = getTab(tabId) ?: return@launch
            val updated = existing.copy(
                url = url,
                title = title?.takeIf { it.isNotBlank() } ?: existing.title,
                lastAccessedAt = System.currentTimeMillis()
            )
            persistTab(updated)
            if (_state.value.activeTabId == tabId) refreshSiteState(host)
            if (!existing.isPrivate && url.startsWith("http") && !url.contains("appassets.androidplatform.net")) {
                db.historyDao().insert(HistoryEntity(url = url, title = updated.title.ifBlank { host }, visitedAt = System.currentTimeMillis()))
            }
            if (_state.value.activeTabId == tabId && !_state.value.omniboxExpanded) {
                _state.update { it.copy(addressText = updated.displayAddress()) }
            }
        }
    }

    override fun onProgress(tabId: String, progress: Int) {
        if (_state.value.activeTabId == tabId) {
            _state.update { it.copy(progress = progress, isLoadingPage = progress < 100) }
        }
    }

    override fun onTitle(tabId: String, title: String) {
        viewModelScope.launch {
            getTab(tabId)?.let { persistTabUpdate(it.copy(title = title)) }
        }
    }

    override fun onFavicon(tabId: String, bitmap: Bitmap) {
        val tab = _state.value.tabs.firstOrNull { it.id == tabId } ?: return
        val host = UrlClassifier.displayDomain(tab.url)
        if (host.isBlank()) return
        val isPrivate = tab.isPrivate
        viewModelScope.launch {
            runCatching {
                val small = withContext(Dispatchers.Default) { Bitmap.createScaledBitmap(bitmap, 48, 48, true) }
                if (!isPrivate) {
                    privateFaviconHosts.remove(host)
                    withContext(Dispatchers.IO) {
                        val dir = File(appContext.filesDir, "favicons").apply { mkdirs() }
                        val file = File(dir, "${host.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.png")
                        FileOutputStream(file).use { small.compress(Bitmap.CompressFormat.PNG, 85, it) }
                    }
                } else {
                    privateFaviconHosts.add(host)
                }
                _state.update { it.copy(favicons = it.favicons + (host to small)) }
            }
        }
    }

    override fun onShieldBlocked(tabId: String, host: String) {
        val count = shieldCounts.merge(tabId, 1, Int::plus) ?: 1
        if (_state.value.activeTabId == tabId) _state.update { it.copy(shieldBlockedCount = count) }
    }

    override fun onSslError(tabId: String, host: String) {
        if (_state.value.activeTabId == tabId) {
            _state.update { it.copy(sslErrorHost = host.ifBlank { "this site" }, isLoadingPage = false, progress = 100) }
        }
    }

    override fun onExternalIntent(intent: Intent) {
        runCatching { appContext.startActivity(intent) }
    }

    override fun onFileChooser(request: ValueCallback<Array<Uri>>?) {
        pendingFileChooser = request
        if (request != null) _fileChooserRequested.tryEmit(Unit)
    }

    override fun onCurtainCandidate(tabId: String, selector: String, label: String) {
        val current = _state.value
        if (!current.curtainActive || current.activeTabId != tabId) return
        _state.update { it.copy(curtainCandidate = CurtainCandidate(tabId, selector, label), curtainActive = true) }
    }

    override fun onPeekLink(tabId: String, url: String, label: String) {
        if (_state.value.activeTabId != tabId) return
        peekTabId = tabId
        _state.update { it.copy(peekLink = PeekLink(UrlSanitizer.sanitize(url), label)) }
    }

    fun dismissPeek() {
        peekTabId = null
        _state.update { it.copy(peekLink = null) }
    }

    fun openPeekInTab(private: Boolean = false) {
        val link = _state.value.peekLink ?: return
        dismissPeek()
        openUrl(link.url, private = private || _state.value.activeTab()?.isPrivate == true)
    }

    override fun onMediaState(tabId: String, playing: Boolean) {
        _state.update { current ->
            val next = if (playing) current.playingTabs + tabId else current.playingTabs - tabId
            if (next == current.playingTabs) current else current.copy(playingTabs = next)
        }
    }

    fun pauseMediaForTab(tabId: String) {
        pool?.pauseMedia(tabId)
        _state.update { it.copy(playingTabs = it.playingTabs - tabId) }
    }

    override fun onHttpUpgraded(tabId: String, httpUrl: String) {
        val sanitized = UrlSanitizer.sanitize(httpUrl)
        pendingHttpFallback[tabId] = UrlClassifier.upgradeToHttps(sanitized) to sanitized
    }

    override fun onMainFrameFailed(tabId: String, failedUrl: String): Boolean {
        val pending = pendingHttpFallback[tabId] ?: return false
        if (pending.first != failedUrl) return false
        if (_state.value.activeTabId != tabId) return false
        lastFailedUrl[tabId] = failedUrl
        _state.update {
            it.copy(
                httpFallbackPromptHost = UrlClassifier.displayDomain(pending.second),
                isLoadingPage = false,
                progress = 100
            )
        }
        return true
    }

    override fun onPullRefresh(tabId: String) {
        if (!_state.value.prefs.pullToRefresh) return
        pool?.get(tabId)?.webView?.reload()
    }

    override fun onScrollChanged(scrollY: Int, scrollingDown: Boolean) {
        if (scrollY > 80 && scrollingDown) togglePillCollapse(true)
        else if (!scrollingDown) togglePillCollapse(false)
        if (scrollY % 200 == 0) updateTabScroll(scrollY)
    }

    override fun onDownload(url: String, userAgent: String?, contentDisposition: String?, mimeType: String?) {
        enqueueDownload(url, fileNameFrom(url, contentDisposition), mimeType)
    }

    private fun fileNameFrom(url: String, disposition: String?): String {
        val match = Regex("filename\\*=UTF-8''([^;]+)|filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)
            .find(disposition.orEmpty())
        val name = match?.groupValues?.getOrNull(1) ?: match?.groupValues?.getOrNull(2)
        return name?.ifBlank { null } ?: Uri.parse(url).lastPathSegment?.take(80) ?: "download.bin"
    }

    fun sleepTab(id: String) {
        if (_state.value.tabs.none { it.id == id }) return
        viewModelScope.launch {
            val tab = getTab(id) ?: return@launch
            if (tab.isPrivate) {
                pool?.destroyTab(id)
            } else {
                // WebView methods must run on the main thread; Room suspend calls handle their own IO.
                val thumb = pool?.sleepTab(id)
                db.tabDao().get(id)?.let { db.tabDao().update(it.copy(thumbnailPath = thumb ?: it.thumbnailPath)) }
            }
            _state.update { it.copy(awakeTabIds = it.awakeTabIds - id, playingTabs = it.playingTabs - id) }
        }
    }

    fun deliverFileChooserUris(uris: Array<Uri>) {
        pendingFileChooser?.onReceiveValue(uris)
        pendingFileChooser = null
    }

    override fun onRenderProcessGone(tabId: String) {
        pool?.dropCrashedTab(tabId)
        loadedUrls.remove(tabId)
        val wasActive = _state.value.activeTabId == tabId
        _state.update {
            it.copy(
                isLoadingPage = if (wasActive) false else it.isLoadingPage,
                progress = if (wasActive) 0 else it.progress,
                canGoForward = if (wasActive) false else it.canGoForward,
                // Key the WebView host on this so a fresh renderer view is attached.
                rendererEpoch = it.rendererEpoch + 1,
                awakeTabIds = pool?.liveTabIds() ?: emptySet()
            )
        }
        if (wasActive) showToast("Page renderer restarted")
    }

    override fun onWebPermissionRequest(kind: String, permissions: Array<String>) {
        viewModelScope.launch {
            _webPermissionRequests.emit(WebPermissionPrompt(kind, permissions.toList()))
        }
    }

    fun onWebPermissionResult(kind: String, results: Map<String, Boolean>) {
        pool?.deliverWebPermissionResult(kind, results)
    }

    override fun onFullscreenView(view: View?) = setFullscreenView(view)

    override fun onFindResults(active: Int, total: Int) {
        _state.update { it.copy(findActive = active, findTotal = total) }
    }

    companion object {
        const val NEW_TAB_URL = "cobweb://newtab"
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Cobweb/1.2"
    }
}

private object SpaceAccentHex {
    const val GRAPHITE = "#52525B"
    const val COBALT = "#2563EB"
}

fun TabEntity.displayAddress(): String = when {
    url == BrowserViewModel.NEW_TAB_URL -> ""
    url.contains("appassets.androidplatform.net/offline/") -> title.ifBlank { "Saved page" }
    else -> UrlClassifier.displayDomain(url).ifBlank { url }
}

fun HistoryEntity.displayHost(): String = UrlClassifier.displayDomain(url)
fun BookmarkEntity.displayHost(): String = UrlClassifier.displayDomain(url)
