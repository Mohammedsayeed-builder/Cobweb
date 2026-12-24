package com.cobweb.browser

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cobweb.browser.backup.BackupData
import com.cobweb.browser.backup.LocalBackupManager
import com.cobweb.browser.curtain.CurtainManager
import com.cobweb.browser.data.db.BookmarkEntity
import com.cobweb.browser.data.db.HiddenElementEntity
import com.cobweb.browser.data.db.HistoryEntity
import com.cobweb.browser.data.db.SiteSettingsEntity
import com.cobweb.browser.data.db.SpaceEntity
import com.cobweb.browser.data.db.TabEntity
import com.cobweb.browser.data.model.CurtainCandidate
import com.cobweb.browser.data.model.DownloadItem
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.data.model.activeTab
import com.cobweb.browser.data.prefs.BrowserPreferences
import com.cobweb.browser.engine.Article
import com.cobweb.browser.engine.BrowserEvents
import com.cobweb.browser.engine.ReaderModeController
import com.cobweb.browser.engine.TabRuntime
import com.cobweb.browser.search.SearchEngines
import com.cobweb.browser.search.SearchSuggestClient
import com.cobweb.browser.search.UrlClassifier
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class BrowserViewModel(private val container: AppContainer) : ViewModel(), BrowserEvents {
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val loadedUrls = mutableMapOf<String, String>()
    private var suggestJob: Job? = null
    private var toastJob: Job? = null
    var pendingFileChooser: ValueCallback<Array<Uri>>? = null
        private set
    private val _fileChooserRequested = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val fileChooserRequested: SharedFlow<Unit> = _fileChooserRequested
    var fullscreenView: View? = null
        private set

    private val db get() = container.database
    private val prefs get() = container.preferences
    private val pool get() = container.webViewPool

    init {
        viewModelScope.launch {
            combine(
                db.spaceDao().observeAll(),
                db.tabDao().observeAll(),
                db.bookmarkDao().observeAll(),
                db.historyDao().observeRecent(400),
                prefs.flow
            ) { spaces, tabs, bookmarks, history, preferences ->
                UiState(
                    spaces = spaces,
                    tabs = tabs,
                    bookmarks = bookmarks,
                    history = history,
                    prefs = preferences
                )
            }.collect { base ->
                _state.update { current ->
                    base.copy(
                        initialized = true,
                        activeSpaceId = if (base.spaces.any { it.id == base.prefs.activeSpaceId })
                            base.prefs.activeSpaceId else (base.spaces.firstOrNull()?.id ?: "personal"),
                        activeTabId = current.activeTabId?.takeIf { id -> base.tabs.any { it.id == id } }
                            ?: base.tabs.firstOrNull { !it.isPrivate }?.id,
                        addressText = current.addressText.ifBlank { current.activeTab()?.displayAddress().orEmpty() },
                        tabViewMode = base.prefs.tabViewMode,
                        sslErrorHost = current.sslErrorHost,
                        sheet = current.sheet,
                        omniboxExpanded = current.omniboxExpanded,
                        suggestions = current.suggestions,
                        historyMatches = current.historyMatches,
                        progress = current.progress,
                        isLoadingPage = current.isLoadingPage,
                        secure = current.secure,
                        pillCollapsed = current.pillCollapsed,
                        siteSettings = current.siteSettings,
                        hiddenElements = current.hiddenElements,
                        shieldBlockedCount = current.shieldBlockedCount,
                        curtainActive = current.curtainActive,
                        curtainCandidate = current.curtainCandidate,
                        readerArticle = current.readerArticle,
                        findOpen = current.findOpen,
                        findQuery = current.findQuery,
                        findActive = current.findActive,
                        findTotal = current.findTotal,
                        fullscreenVideo = current.fullscreenVideo,
                        downloads = current.downloads,
                        undoCloseTab = current.undoCloseTab,
                        toast = current.toast,
                        splitView = current.splitView,
                        secondaryTabId = current.secondaryTabId,
                        favicons = current.favicons
                    )
                }
            }
        }
        viewModelScope.launch {
            container.initialize(this@BrowserViewModel)
        }
        viewModelScope.launch {
            ensureDefaults()
        }
    }

    private suspend fun ensureDefaults() {
        val existing = db.spaceDao().getAll()
        if (existing.isEmpty()) {
            db.spaceDao().upsert(SpaceEntity("personal", "Personal", SpaceAccentHex.SLATE, "P", 0))
            db.spaceDao().upsert(SpaceEntity("work", "Work", SpaceAccentHex.OCEAN, "W", 1))
        }
        if (db.tabDao().getAll().isEmpty()) {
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
        refreshDownloads()
    }

    // ---------- Tabs & navigation ----------

    fun submitInput(raw: String, private: Boolean = false) {
        val text = raw.trim()
        if (text.isEmpty()) return
        val prefs = _state.value.prefs
        val target = UrlClassifier.classify(text, prefs.searchEngine, prefs.customSearchTemplate, prefs.httpsFirst)
        when (target) {
            is com.cobweb.browser.search.InputTarget.Web -> openUrl(target.url, private = private)
            is com.cobweb.browser.search.InputTarget.Search ->
                openUrl(UrlClassifier.searchUrl(target.query, target.engineTemplate), private = private)
        }
    }

    fun openUrl(url: String, private: Boolean = false, spaceId: String? = null) {
        viewModelScope.launch {
            val current = _state.value
            val targetSpace = spaceId ?: current.activeSpaceId
            val existing = current.activeTab()
            val tab = if (existing != null && existing.url == NEW_TAB_URL && existing.isPrivate == private && existing.spaceId == targetSpace) {
                existing.copy(url = url, title = UrlClassifier.displayDomain(url), lastAccessedAt = System.currentTimeMillis())
            } else {
                TabEntity(
                    id = UUID.randomUUID().toString(),
                    spaceId = targetSpace,
                    url = url,
                    title = UrlClassifier.displayDomain(url),
                    isPrivate = private,
                    sortOrder = current.tabs.size
                )
            }
            db.tabDao().upsert(tab)
            _state.update {
                it.copy(
                    activeTabId = tab.id,
                    addressText = tab.displayAddress(),
                    omniboxExpanded = false,
                    suggestions = emptyList(),
                    historyMatches = emptyList(),
                    sheet = SheetState.None,
                    progress = 0,
                    isLoadingPage = true
                )
            }
            refreshSiteState(UrlClassifier.displayDomain(url))
            pool?.evictExcept(tab.id, current.tabs.filter { it.keepAwake }.map { it.id }.toSet())
        }
    }

    fun newTab(private: Boolean = false) {
        viewModelScope.launch {
            val tab = TabEntity(
                id = UUID.randomUUID().toString(),
                spaceId = _state.value.activeSpaceId,
                url = NEW_TAB_URL,
                title = "New tab",
                isPrivate = private,
                sortOrder = _state.value.tabs.size
            )
            db.tabDao().upsert(tab)
            _state.update {
                it.copy(
                    activeTabId = tab.id,
                    addressText = "",
                    omniboxExpanded = false,
                    sheet = SheetState.None,
                    siteSettings = SiteSettingsEntity(""),
                    hiddenElements = emptyList(),
                    shieldBlockedCount = 0
                )
            }
        }
    }

    fun activateTab(id: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            db.tabDao().upsert(tab.copy(lastAccessedAt = System.currentTimeMillis()))
            _state.update {
                it.copy(
                    activeTabId = id,
                    addressText = tab.displayAddress(),
                    omniboxExpanded = false,
                    sheet = SheetState.None,
                    progress = 0,
                    shieldBlockedCount = 0
                )
            }
            val host = UrlClassifier.displayDomain(tab.url)
            refreshSiteState(host)
            pool?.evictExcept(id, _state.value.tabs.filter { it.keepAwake }.map { it.id }.toSet())
        }
    }

    fun closeTab(id: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == id } ?: return
        val remaining = _state.value.tabs.filter { it.id != id }
        val privateClosing = tab.isPrivate && remaining.none { it.isPrivate }
        viewModelScope.launch {
            pool?.sleepTab(id)
            db.tabDao().delete(tab)
            val next = remaining.filter { !it.isPrivate && it.spaceId == _state.value.activeSpaceId }
                .maxByOrNull { it.lastAccessedAt } ?: remaining.firstOrNull()
            _state.update {
                it.copy(
                    activeTabId = if (it.activeTabId == id) next?.id else it.activeTabId,
                    addressText = if (it.activeTabId == id) next?.displayAddress().orEmpty() else it.addressText,
                    undoCloseTab = tab,
                    sheet = if (it.sheet == SheetState.TabSwitcher && remaining.isEmpty()) SheetState.None else it.sheet
                )
            }
            if (privateClosing) container.privateSessionManager.clearPrivateData()
            showToast("Closed ${tab.title.ifBlank { UrlClassifier.displayDomain(tab.url) }}")
        }
    }

    fun undoCloseTab() {
        val tab = _state.value.undoCloseTab ?: return
        viewModelScope.launch {
            db.tabDao().upsert(tab.copy(lastAccessedAt = System.currentTimeMillis()))
            _state.update { it.copy(activeTabId = tab.id, addressText = tab.displayAddress(), undoCloseTab = null) }
        }
    }

    fun duplicateTab(id: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val copy = tab.copy(id = UUID.randomUUID().toString(), lastAccessedAt = System.currentTimeMillis())
            db.tabDao().upsert(copy)
            _state.update { it.copy(activeTabId = copy.id, addressText = copy.displayAddress()) }
        }
    }

    fun togglePin(id: String) {
        viewModelScope.launch {
            db.tabDao().get(id)?.let { db.tabDao().upsert(it.copy(isPinned = !it.isPinned)) }
        }
    }

    fun toggleKeepAwake() {
        val tab = _state.value.activeTab() ?: return
        viewModelScope.launch {
            db.tabDao().upsert(tab.copy(keepAwake = !tab.keepAwake))
            showToast(if (!tab.keepAwake) "Keeping this site awake" else "Tab may sleep when idle")
        }
    }

    fun updateTabScroll(scrollY: Int) {
        val tab = _state.value.activeTab() ?: return
        viewModelScope.launch(DispatchersIO) {
            db.tabDao().get(tab.id)?.let { db.tabDao().update(it.copy(scrollY = scrollY)) }
        }
    }

    private val DispatchersIO = kotlinx.coroutines.Dispatchers.IO

    fun reload() {
        val tab = _state.value.activeTab() ?: return
        loadedUrls.remove(tab.id)
        pool?.get(tab.id)?.webView?.reload()
    }

    fun goBack() {
        val web = pool?.get(_state.value.activeTabId ?: "")?.webView ?: return
        if (web.canGoBack()) web.goBack()
    }

    fun goForward() {
        val web = pool?.get(_state.value.activeTabId ?: "")?.webView ?: return
        if (web.canGoForward()) web.goForward()
    }

    fun stopLoading() {
        pool?.get(_state.value.activeTabId ?: "")?.webView?.stopLoading()
        _state.update { it.copy(isLoadingPage = false, progress = 100) }
    }

    // ---------- Spaces ----------

    fun switchSpace(id: String) {
        viewModelScope.launch {
            prefs.update { it.copy(activeSpaceId = id) }
            val first = _state.value.tabs.filter { it.spaceId == id && !it.isPrivate }
                .maxByOrNull { it.lastAccessedAt }
            if (first != null) {
                activateTab(first.id)
            } else {
                val tab = TabEntity(id = UUID.randomUUID().toString(), spaceId = id, url = NEW_TAB_URL, title = "New tab")
                db.tabDao().upsert(tab)
                _state.update { it.copy(activeTabId = tab.id, addressText = "", sheet = SheetState.None) }
            }
        }
    }

    fun createSpace(name: String, colorHex: String) {
        viewModelScope.launch {
            val space = SpaceEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim().ifEmpty { "Space" },
                colorHex = colorHex,
                iconKey = name.trim().take(1).uppercase(),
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
            _state.value.tabs.filter { it.spaceId == id }.forEach { pool?.sleepTab(it.id) }
            db.tabDao().deleteBySpace(id)
            db.spaceDao().delete(space)
            if (_state.value.activeSpaceId == id) switchSpace(_state.value.spaces.first { it.id != id }.id)
        }
    }

    // ---------- Omnibox ----------

    fun setOmniboxExpanded(expanded: Boolean) {
        _state.update { it.copy(omniboxExpanded = expanded, suggestions = if (expanded) it.suggestions else emptyList()) }
        if (!expanded) _state.update { it.copy(addressText = it.activeTab()?.displayAddress().orEmpty()) }
    }

    fun onAddressChanged(text: String) {
        _state.update { it.copy(addressText = text) }
        suggestJob?.cancel()
        val current = _state.value
        if (current.activeTab()?.isPrivate == true) {
            _state.update { it.copy(suggestions = emptyList(), historyMatches = emptyList()) }
            return
        }
        suggestJob = viewModelScope.launch {
            delay(120)
            val local = if (text.isNotBlank()) db.historyDao().search(text, 6) else emptyList()
            _state.update { it.copy(historyMatches = local) }
            val prefs = current.prefs
            val endpoint = SearchEngines.suggestEndpoint(prefs.searchEngine, prefs.customSearchTemplate)
            val suggestions = if (prefs.suggestionsEnabled && endpoint != null && text.isNotBlank() && !UrlClassifier.looksLikeUrl(text)) {
                SearchSuggestClient.suggest(text, endpoint)
            } else emptyList()
            _state.update { it.copy(suggestions = suggestions) }
        }
    }

    // ---------- Site settings & Curtain ----------

    private suspend fun refreshSiteState(host: String) {
        val settings = if (host.isBlank()) SiteSettingsEntity("") else
            db.siteSettingsDao().get(host) ?: SiteSettingsEntity(host, shieldEnabled = _state.value.prefs.shieldDefault)
        val hidden = if (host.isBlank()) emptyList() else db.hiddenElementDao().observeByHost(host).first()
        _state.update { it.copy(siteSettings = settings, hiddenElements = hidden) }
    }

    fun setSiteSettings(transform: (SiteSettingsEntity) -> SiteSettingsEntity) {
        val host = _state.value.siteSettings.host
        if (host.isBlank()) return
        val next = transform(_state.value.siteSettings)
        viewModelScope.launch {
            db.siteSettingsDao().upsert(next)
            _state.update { it.copy(siteSettings = next) }
            pool?.get(_state.value.activeTabId ?: "")?.webView?.let { web ->
                web.settings.javaScriptEnabled = next.jsEnabled
                web.settings.textZoom = next.zoomPercent.coerceIn(50, 200)
                web.settings.useWideViewPort = next.desktopMode
                web.settings.loadWithOverviewMode = next.desktopMode
                web.settings.userAgentString = if (next.desktopMode)
                    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Cobweb/1.0"
                else android.webkit.WebSettings.getDefaultUserAgent(container.appContext())
                pool?.get(_state.value.activeTabId ?: "")?.client?.applyCurtain(web)
            }
        }
    }

    fun currentCurtainCss(): String = CurtainManager.buildCss(_state.value.hiddenElements.map { it.cssSelector })

    fun startCurtainPicker() {
        val tabId = _state.value.activeTabId ?: return
        _state.update { it.copy(sheet = SheetState.None, curtainActive = true, curtainCandidate = null) }
        val web = pool?.get(tabId)?.webView ?: return
        runCatching {
            container.appContext().assets.open("js/curtain_picker.js").bufferedReader().use { it.readText() }
                .let { script -> web.evaluateJavascript(script, null) }
        }
        showToast("Tap an element to hide it")
    }

    fun cancelCurtainPicker() {
        val web = pool?.get(_state.value.activeTabId ?: "")?.webView
        runCatching { web?.evaluateJavascript("window.__cobwebCurtainCancel && window.__cobwebCurtainCancel();", null) }
        _state.update { it.copy(curtainActive = false, curtainCandidate = null) }
    }

    fun confirmCurtainHide() {
        val candidate = _state.value.curtainCandidate ?: return
        val selector = CurtainManager.sanitizeSelector(candidate.selector) ?: run {
            cancelCurtainPicker()
            return
        }
        val host = _state.value.siteSettings.host
        viewModelScope.launch {
            val entity = HiddenElementEntity(host = host, cssSelector = selector)
            db.hiddenElementDao().insert(entity)
            val updated = db.hiddenElementDao().observeByHost(host).first()
            _state.update {
                it.copy(
                    curtainActive = false,
                    curtainCandidate = null,
                    hiddenElements = updated
                )
            }
            pool?.get(candidate.tabId)?.client?.applyCurtain(pool!!.get(candidate.tabId)!!.webView)
            showToast("Hidden on $host")
        }
    }

    fun removeHiddenElement(element: HiddenElementEntity) {
        viewModelScope.launch {
            db.hiddenElementDao().delete(element)
            val host = _state.value.siteSettings.host
            val updated = db.hiddenElementDao().observeByHost(host).first()
            _state.update { it.copy(hiddenElements = updated) }
            pool?.get(_state.value.activeTabId ?: "")?.client
                ?.applyCurtain(pool!!.get(_state.value.activeTabId!!)!!.webView)
        }
    }

    fun clearHiddenElements() {
        val host = _state.value.siteSettings.host
        viewModelScope.launch {
            db.hiddenElementDao().clearHost(host)
            _state.update { it.copy(hiddenElements = emptyList()) }
            pool?.get(_state.value.activeTabId ?: "")?.client
                ?.applyCurtain(pool!!.get(_state.value.activeTabId!!)!!.webView)
            showToast("Restored hidden elements on $host")
        }
    }

    // ---------- Reader, Find, PiP ----------

    fun enterReaderMode() {
        val web = pool?.get(_state.value.activeTabId ?: "")?.webView ?: return
        ReaderModeController.loadScript(web) {
            ReaderModeController.extract(web) { article ->
                _state.update { it.copy(readerArticle = article) }
                if (article == null) showToast("Reading mode unavailable on this page")
            }
        }
    }

    fun exitReaderMode() = _state.update { it.copy(readerArticle = null) }

    fun setReaderAppearance(theme: String? = null, serif: Boolean? = null, scale: Float? = null) {
        _state.update { it.copy(readerTheme = theme ?: it.readerTheme, readerSerif = serif ?: it.readerSerif, readerFontScale = scale ?: it.readerFontScale) }
    }

    fun setFindOpen(open: Boolean) {
        _state.update { it.copy(findOpen = open, findQuery = if (open) it.findQuery else "", findTotal = 0, findActive = 0) }
        if (!open) pool?.get(_state.value.activeTabId ?: "")?.webView?.clearMatches()
    }

    fun findNext(reverse: Boolean = false) {
        pool?.get(_state.value.activeTabId ?: "")?.webView?.findNext(reverse)
    }

    fun onFindQuery(query: String) {
        _state.update { it.copy(findQuery = query) }
        pool?.get(_state.value.activeTabId ?: "")?.webView?.findAllAsync(query)
    }

    fun clearFileChooser() {
        pendingFileChooser?.onReceiveValue(null)
        pendingFileChooser = null
    }

    fun setFullscreenView(view: View?) {
        fullscreenView = view
        _state.update { it.copy(fullscreenVideo = view != null) }
    }

    // ---------- Library, settings, backup ----------

    fun setSheet(sheet: SheetState) {
        if (sheet == SheetState.SiteCard) {
            val host = UrlClassifier.displayDomain(_state.value.activeTab()?.url.orEmpty())
            viewModelScope.launch { refreshSiteState(host) }
        }
        _state.update { it.copy(sheet = sheet, omniboxExpanded = false) }
    }

    fun updatePrefs(transform: (BrowserPreferences) -> BrowserPreferences) {
        viewModelScope.launch { prefs.update(transform) }
    }

    fun addBookmark() {
        val tab = _state.value.activeTab() ?: return
        if (tab.url == NEW_TAB_URL) return
        viewModelScope.launch {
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

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { db.bookmarkDao().delete(bookmark) }
    }

    fun deleteHistory(entry: HistoryEntity) {
        viewModelScope.launch { db.historyDao().delete(entry) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            db.historyDao().clearAll()
            showToast("History cleared")
        }
    }

    fun refreshDownloads() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val manager = container.appContext().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val cursor = manager.query(DownloadManager.Query())
            val items = mutableListOf<DownloadItem>()
            cursor.use { c ->
                val idIdx = c.getColumnIndex(DownloadManager.COLUMN_ID)
                val titleIdx = c.getColumnIndex(DownloadManager.COLUMN_TITLE)
                val sizeIdx = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val statusIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val uriIdx = c.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
                val mimeIdx = c.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
                while (c.moveToNext()) {
                    items.add(
                        DownloadItem(
                            id = c.getLong(idIdx),
                            fileName = if (titleIdx >= 0) c.getString(titleIdx).orEmpty() else "Download",
                            sizeBytes = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L,
                            status = if (statusIdx >= 0) c.getInt(statusIdx) else 0,
                            uriString = if (uriIdx >= 0) c.getString(uriIdx) else null,
                            mimeType = if (mimeIdx >= 0) c.getString(mimeIdx) else null
                        )
                    )
                }
            }
            _state.update { it.copy(downloads = items) }
        }
    }

    fun deleteDownload(item: DownloadItem) {
        runCatching {
            item.uriString?.let { Uri.parse(it) }?.let { uri ->
                container.appContext().contentResolver.delete(uri, null, null)
            }
        }
        val manager = container.appContext().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        runCatching { manager.remove(item.id) }
        refreshDownloads()
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val data = BackupData(
                    spaces = db.spaceDao().getAll().map { JSONObject(it.toString()) },
                    bookmarks = db.bookmarkDao().search("").map { JSONObject(it.toString()) },
                    hiddenElements = db.hiddenElementDao().getAll().map { JSONObject(it.toString()) },
                    siteSettings = emptyList(),
                    pinnedTabs = db.tabDao().getAll().filter { it.isPinned }.map { JSONObject(it.toString()) }
                )
                LocalBackupManager.write(container.appContext(), uri, data)
                showToast("Backup exported")
            }.onFailure { showToast("Export failed") }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val data = LocalBackupManager.read(container.appContext(), uri)
                data.spaces.forEach { db.spaceDao().upsert(SpaceEntity(
                    id = it.optString("id"), name = it.optString("name"),
                    colorHex = it.optString("colorHex", SpaceAccentHex.SLATE),
                    iconKey = it.optString("iconKey"), sortOrder = it.optInt("sortOrder")
                )) }
                data.bookmarks.forEach { db.bookmarkDao().upsert(BookmarkEntity(
                    id = it.optString("id", UUID.randomUUID().toString()),
                    url = it.optString("url"), title = it.optString("title"),
                    folder = it.optString("folder").ifBlank { null },
                    createdAt = it.optLong("createdAt", System.currentTimeMillis())
                )) }
                data.hiddenElements.forEach { db.hiddenElementDao().insert(HiddenElementEntity(
                    host = it.optString("host"), cssSelector = it.optString("cssSelector")
                )) }
                showToast("Backup imported")
            }.onFailure { showToast("Import failed") }
        }
    }

    fun supportsMultiProfile(): Boolean = container.privateSessionManager.supportsMultiProfile

    fun clearPrivateData() {
        viewModelScope.launch {
            container.privateSessionManager.clearPrivateData()
            pool?.destroyAll()
            loadedUrls.clear()
            showToast("Private session data cleared")
        }
    }

    fun onSslErrorDismiss() = _state.update { it.copy(sslErrorHost = null) }
    fun promptHttpFallback(host: String) = _state.update { it.copy(httpFallbackPromptHost = host) }
    fun dismissHttpFallback() = _state.update { it.copy(httpFallbackPromptHost = null) }
    fun allowHttpForHost(host: String) {
        _state.update { it.copy(allowHttpHosts = it.allowHttpHosts + host, httpFallbackPromptHost = null) }
        val tab = _state.value.activeTab() ?: return
        val httpUrl = UrlClassifier.upgradeToHttps(tab.url).replaceFirst("https://", "http://")
        loadedUrls[tab.id] = httpUrl
        pool?.get(tab.id)?.webView?.loadUrl(httpUrl)
    }

    fun onPillSwipe(direction: Int) {
        val spaces = _state.value.spaces
        if (spaces.size < 2) return
        val idx = spaces.indexOfFirst { it.id == _state.value.activeSpaceId }
        val next = (idx + direction + spaces.size) % spaces.size
        switchSpace(spaces[next].id)
    }

    fun setSplitView(enabled: Boolean) {
        _state.update { it.copy(splitView = enabled, secondaryTabId = if (enabled) it.tabs.lastOrNull { t -> t.id != it.activeTabId }?.id else null) }
    }

    fun togglePillCollapse(collapsed: Boolean) = _state.update { it.copy(pillCollapsed = collapsed) }

    fun dismissToast() = _state.update { it.copy(toast = null) }

    private fun showToast(text: String) {
        _state.update { it.copy(toast = text) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch { delay(2600); _state.update { it.copy(toast = null) } }
    }

    // ---------- WebView attachment ----------

    /** Called from Compose on the main thread to obtain and load the active WebView. */
    fun obtainWebView(tab: TabEntity): WebView? {
        val engine = pool ?: return null
        val settings = _state.value.siteSettings.takeIf { it.host == UrlClassifier.displayDomain(tab.url) }
            ?: SiteSettingsEntity(UrlClassifier.displayDomain(tab.url), shieldEnabled = _state.value.prefs.shieldDefault)
        val runtime: TabRuntime = engine.acquire(
            tab = tab,
            site = settings,
            curtainCss = currentCurtainCss(),
            allowHttp = { _state.value.allowHttpHosts.contains(UrlClassifier.displayDomain(tab.url)) },
            darkenPages = _state.value.prefs.darkenPages
        )
        if (tab.url != NEW_TAB_URL && loadedUrls[tab.id] != tab.url) {
            loadedUrls[tab.id] = tab.url
            runtime.webView.loadUrl(tab.url)
        }
        return runtime.webView
    }

    // ---------- BrowserEvents ----------

    override fun onPageStarted(tabId: String, url: String) {
        _state.update { it.copy(isLoadingPage = true, progress = 5, secure = url.startsWith("https://")) }
    }

    override fun onPageFinished(tabId: String, url: String, title: String?) {
        loadedUrls[tabId] = url
        val host = UrlClassifier.displayDomain(url)
        _state.update { it.copy(isLoadingPage = false, progress = 100, secure = url.startsWith("https://")) }
        viewModelScope.launch {
            val existing = db.tabDao().get(tabId) ?: return@launch
            val updated = existing.copy(url = url, title = title ?: existing.title, lastAccessedAt = System.currentTimeMillis())
            db.tabDao().upsert(updated)
            refreshSiteState(host)
            if (!existing.isPrivate && url.startsWith("http")) {
                db.historyDao().insert(HistoryEntity(url = url, title = title ?: host, visitedAt = System.currentTimeMillis()))
            }
            val tab = _state.value.activeTab()
            if (tab?.id == tabId) _state.update { it.copy(addressText = updated.displayAddress()) }
        }
    }

    override fun onProgress(tabId: String, progress: Int) {
        _state.update { it.copy(progress = progress, isLoadingPage = progress < 100) }
    }

    override fun onTitle(tabId: String, title: String) {
        viewModelScope.launch {
            db.tabDao().get(tabId)?.let { db.tabDao().update(it.copy(title = title)) }
        }
    }

    override fun onFavicon(tabId: String, bitmap: Bitmap) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val host = UrlClassifier.displayDomain(_state.value.tabs.firstOrNull { it.id == tabId }?.url.orEmpty())
            if (host.isBlank()) return@launch
            val dir = File(container.appContext().filesDir, "favicons").apply { mkdirs() }
            val small = Bitmap.createScaledBitmap(bitmap, 48, 48, true)
            val file = File(dir, "${host.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.png")
            runCatching {
                FileOutputStream(file).use { small.compress(Bitmap.CompressFormat.PNG, 85, it) }
                _state.update { it.copy(favicons = it.favicons + (host to small)) }
            }
        }
    }

    override fun onShieldBlocked(tabId: String, host: String) {
        _state.update { it.copy(shieldBlockedCount = it.shieldBlockedCount + 1) }
    }

    override fun onSslError(tabId: String, host: String) {
        _state.update { it.copy(sslErrorHost = host.ifBlank { "this site" }, isLoadingPage = false, progress = 100) }
    }

    override fun onExternalIntent(intent: Intent) {
        runCatching { container.appContext().startActivity(intent) }
    }

    override fun onFileChooser(request: ValueCallback<Array<Uri>>?) {
        pendingFileChooser = request
        if (request != null) _fileChooserRequested.tryEmit(Unit)
    }

    fun showMessage(text: String) = showToast(text)

    fun goBackIfPossible(): Boolean {
        val web = pool?.get(_state.value.activeTabId ?: "")?.webView ?: return false
        if (!web.canGoBack()) return false
        web.goBack()
        return true
    }

    fun sleepTab(id: String) {
        if (_state.value.tabs.none { it.id == id }) return
        // WebView methods must run on the main thread; Room suspend calls handle their own IO.
        viewModelScope.launch {
            val thumb = pool?.sleepTab(id)
            db.tabDao().get(id)?.let { db.tabDao().update(it.copy(thumbnailPath = thumb ?: it.thumbnailPath)) }
        }
    }

    fun deliverFileChooserUris(uris: Array<Uri>) {
        pendingFileChooser?.onReceiveValue(uris)
        pendingFileChooser = null
    }

    override fun onFullscreenView(view: View?) = setFullscreenView(view)

    override fun onFindResults(active: Int, total: Int) {
        _state.update { it.copy(findActive = active, findTotal = total) }
    }

    override fun onCurtainCandidate(tabId: String, selector: String, label: String) {
        val current = _state.value
        if (!current.curtainActive || current.activeTabId != tabId) return
        _state.update { it.copy(curtainCandidate = CurtainCandidate(tabId, selector, label), curtainActive = true) }
    }

    override fun onScrollChanged(scrollY: Int, scrollingDown: Boolean) {
        if (scrollY > 80 && scrollingDown) togglePillCollapse(true)
        else if (!scrollingDown) togglePillCollapse(false)
        if (scrollY % 200 == 0) updateTabScroll(scrollY)
    }

    override fun onDownload(url: String, userAgent: String?, contentDisposition: String?, mimeType: String?) {
        val manager = container.appContext().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Cobweb/" + fileNameFrom(url, contentDisposition))
            if (!mimeType.isNullOrBlank()) setMimeType(mimeType)
            setTitle(fileNameFrom(url, contentDisposition))
        }
        runCatching { manager.enqueue(request) }
        refreshDownloads()
    }

    private fun fileNameFrom(url: String, disposition: String?): String {
        val match = Regex("filename\\*=UTF-8''([^;]+)|filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)
            .find(disposition.orEmpty())
        val name = match?.groupValues?.getOrNull(1) ?: match?.groupValues?.getOrNull(2)
        return name?.ifBlank { null } ?: Uri.parse(url).lastPathSegment?.take(80) ?: "download.bin"
    }

    companion object {
        const val NEW_TAB_URL = "cobweb://newtab"
    }
}

private object SpaceAccentHex {
    const val SLATE = "#64748B"
    const val OCEAN = "#3B82F6"
}

fun TabEntity.displayAddress(): String = if (url == BrowserViewModel.NEW_TAB_URL) "" else
    UrlClassifier.displayDomain(url).ifBlank { url }

fun HistoryEntity.displayHost(): String = UrlClassifier.displayDomain(url)
fun BookmarkEntity.displayHost(): String = UrlClassifier.displayDomain(url)
