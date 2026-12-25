# Technical Requirements Document (TRD)

**Project:** `Cobweb` — Lightweight Native Android Browser · **Version:** v1.1.0  
**Package:** `com.cobweb.browser`  
**SDK:** minSdk 28 (Android 9), targetSdk / compileSdk 35  
**Stack:** Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01) + Material 3, Room 2.6.1 (KSP), DataStore Preferences, AndroidX WebKit 1.14.0, Coroutines 1.9.0, Android System WebView, R8 release shrinking  
**Source specs:** `docs/requirements/Design.md`, `docs/requirements/Upgrade.md`

---

## 1. Architecture Overview

Single-activity, MVVM + Unidirectional Data Flow (UDF) with Compose and Android System WebView.

```text
┌─────────────────────────────────────────────────────────────────┐
│ MainActivity (edge-to-edge, PiP, intent/SAF/file pickers, back)   │
│  BrowserScreen  •  BottomOmniboxPill  •  NewTabScreen             │
│  WebViewHost    •  TabSwitcherSheet   •  SiteCardSheet            │
│  ReaderOverlay  •  SettingsScreen     •  LibrarySheets            │
│  SpacesSheet    •  CurtainBar / peek / HTTP+SSL interstitials     │
└───────────────────────────────┬─────────────────────────────────┘
                                │ StateFlow<UiState> / intents
┌───────────────────────────────▼─────────────────────────────────┐
│ BrowserViewModel (UDF, state machine, undo/archive, downloads)   │
├───────────────┬────────────────┬────────────────┬───────────────┤
│ Search        │ Storage        │ Engines        │ Background    │
│ UrlClassifier │ Room v2 DB     │ WebViewPool    │ DownloadNotifier
│ UrlSanitizer  │ DAOs/Mappers   │ BrowserWebViewClient / Chrome   │
│ OmniboxCommands│ DataStore     │ PrivateSessionManager           │
│ SearchSuggest │ LocalBackupMgr │ ShieldEngine + Updater          │
│               │ FolderPath     │ CurtainManager / Reader         │
└───────────────┴────────────────┴────────────────┴───────────────┘
```

`AppContainer` is a small manual DI container holding the database, preferences repository, private session manager, Shield engine, and WebView pool. `CobwebApplication` initializes it asynchronously; private session startup purge runs before tabs are loaded.

### Module map

| Area | Files |
| --- | --- |
| App shell | `MainActivity.kt`, `CobwebApplication.kt`, `AppContainer.kt`, `BrowserViewModel.kt` |
| Data | `data/db/{Entities,Daos,CobwebDatabase}.kt`, `data/prefs/PreferencesRepository.kt`, `data/model/{Models,FolderPath}.kt` |
| Search | `search/{UrlClassifier,UrlSanitizer,OmniboxCommands,SearchSuggestClient}.kt` |
| Engine | `engine/{WebViewPool,CobwebWebView,BrowserWebViewClient,BrowserChromeClient,BrowserCallbacks,PrivateSessionManager,ReaderModeController}.kt` |
| Shield | `shield/{ShieldEngine,ShieldBlocklistUpdater}.kt` |
| Curtain | `curtain/CurtainManager.kt`, `assets/js/curtain_picker.js`, `curtain_apply.js` |
| Downloads | `download/DownloadNotifier.kt` |
| Backup | `backup/{LocalBackupManager,BackupMappers}.kt` |
| UI | `ui/theme/*`, `ui/browser/*`, `ui/tabs/*`, `ui/site/*`, `ui/library/*`, `ui/reader/*`, `ui/settings/*`, `ui/components/WebLogo.kt` |
| Assets / XML | `assets/{error.html, js/page_bridge.js, js/readability.js, shield/blocklist_domains.txt}`, `res/xml/{backup_rules,data_extraction_rules,file_paths,network_security_config}.xml`, `res/drawable/ic_stat_cobweb.xml` |

---

## 2. Data Schema & Room Migration (v2)

Entities in `data/db/Entities.kt`:

- `SpaceEntity(id, name, colorHex, iconKey, sortOrder)`
- `TabEntity(id, spaceId, groupId, folder, url, title, faviconPath, thumbnailPath, isPinned, isPrivate, keepAwake, scrollY, lastAccessedAt, sortOrder, webStatePath)`
- `HistoryEntity(id, url, title, visitedAt)`
- `BookmarkEntity(id, url, title, folder, createdAt)`
- `SiteSettingsEntity(host, shieldEnabled, desktopMode, jsEnabled, zoomPercent, customCss)`
- `HiddenElementEntity(id, host, cssSelector, createdAt, enabled)`
- `ArchivedTabEntity(id, spaceId, url, title, thumbnailPath, archivedAt)` (index `archivedAt`)
- `OfflinePageEntity(id, url, title, savedAt)`

`CobwebDatabase` version = **2**, built with `.addMigrations(MIGRATION_1_2)` only (no `fallbackToDestructiveMigration()`). `MIGRATION_1_2` executes:

```sql
ALTER TABLE `tabs` ADD COLUMN `folder` TEXT;
ALTER TABLE `hidden_elements` ADD COLUMN `enabled` INTEGER NOT NULL DEFAULT 1;
CREATE TABLE IF NOT EXISTS `archived_tabs` (... PRIMARY KEY(`id`));
CREATE INDEX IF NOT EXISTS `index_archived_tabs_archivedAt` ON `archived_tabs` (`archivedAt`);
CREATE TABLE IF NOT EXISTS `offline_pages` (... PRIMARY KEY(`id`));
```

DAOs cover spaces, tabs, history, bookmarks, site settings, hidden elements, archived tabs and offline pages. All DB/file I/O runs off the main thread via coroutines (`Dispatchers.IO`/Room suspend DAOs).

### Preferences (DataStore)

`BrowserPreferences`: `searchEngine` (`duckduckgo` default), `customSearchTemplate`, `suggestionsEnabled=false`, `httpsFirst=true`, `shieldDefault=true`, `blockThirdPartyCookies=true`, `themeMode=system`, `darkenPages=false`, `pullToRefresh=true`, `tabViewMode=grid`, `sleepingTimeoutMinutes=30`, `autoCloseDays=7`, `newTabBackdrop=solid`, `privateScreenshotProtection=true`, `autoPip=true`, `activeSpaceId=personal`, `syncFolderUri`, `lastSyncAt`, `shieldFilterUrl`, `shieldLastUpdated`.

### Backup format v2

`LocalBackupManager` (with `org.json`) serializes `{app:"Cobweb", version:2, exportedAt, spaces, tabs, bookmarks, hiddenElements, siteSettings, pinnedTabs, preferences}`. `BackupMappers` converts entities to/from JSON explicitly (never data-class `toString`). Private tabs are excluded from export and import. Optional SAF folder sync writes/reads `cobweb-backup.json` inside a user-picked document tree using `DocumentsContract` child/document URIs, with persistable read/write permission taken in `MainActivity`.

---

## 3. Security & Privacy Architecture

### 3.1 Cleartext policy & HTTP opt-in

- Manifest: `android:usesCleartextTraffic="false"`, `android:networkSecurityConfig="@xml/network_security_config"`.
- `network_security_config.xml`: base `cleartextTrafficPermitted="false"`; only `localhost` / `127.0.0.1` exempt for local development.
- With HTTPS-first enabled, an explicit `http://` load is intercepted before WebView navigation. The ViewModel shows an interstitial (`httpFallbackPromptHost`). `allowHttpForHost(host)` records consent and delegates the confirmed HTTP URL to an external browser via `ACTION_VIEW` (never silently downgrading inside Cobweb). `dismissHttpFallback()` clears pending state.

### 3.2 Backup & transfer rules

- `res/xml/backup_rules.xml` (`fullBackupContent`) and `res/xml/data_extraction_rules.xml` exclude: `cobweb.db` + `-wal`/`-shm`, `datastore/cobweb_preferences.preferences_pb`, `thumbnails/`, `favicons/`, `offline/`, shield cache file, `shared_prefs/`, and `app_webview/`.
- OS cloud backup therefore carries no browsing history, tabs, private state, thumbnails, or WebView caches.

### 3.3 Private mode (memory-only + isolation)

- `BrowserViewModel` holds `privateTabs: MutableMap<String, TabEntity>` in memory only. Private tabs are never inserted into Room/history/thumbnails. `persistTab` routes private entities to the memory map instead of Room.
- On startup, any legacy persisted private rows (`isPrivate = 1`) are purged from Room (`PRAGMA secure_delete` / deletion + `PrivateSessionManager.purgeOnStartup()`), and private memory tabs are cleared when the app process dies.
- Private tab close, task removal (`onAppClosing()`), and app destroy destroy associated WebViews without snapshots.
- `FLAG_SECURE` is applied on the window when the active tab is private and `privateScreenshotProtection` is enabled.
- `PrivateSessionManager`: when `WebViewFeature.MULTI_PROFILE` is supported, private tabs use an isolated `ProfileStore` profile; otherwise fallback settings apply (`LOAD_NO_CACHE`, `saveFormData=false`, no DOM/database storage, third-party cookies blocked) and private cookies/cache are cleared on close/startup.
- Private data boundary in ViewModel: `observeState`/`refreshSiteState` substitute default `SiteSettingsEntity` and empty hidden/cookie lists for private tabs; `setSiteSettings` skips Room and shared caches and applies transient CSS directly via `evaluateJavascript`; `clearSiteData`, `confirmCurtainHide`, `undoCurtainHide`, hidden-element mutations and `clearHiddenElements` refuse/no-op in private tabs; `onFavicon` clears `privateFaviconHosts` when a normal-tab favicon for the same host arrives; `WebViewPool` accepts host-keyed provider lambdas so private state never touches shared caches.

### 3.4 Zero-keystroke-leak omnibox

- `submitInput`/`onAddressChanged` build suggestions from local sources first: open tabs → bookmarks → history → matching `/` commands. `SearchSuggestClient` is called only when `suggestionsEnabled=true` **and** active tab is not private, after local sensitive-input filtering (URLs, emails, file paths, secret-like tokens).
- Remote suggestions never requested from private tabs even if the global toggle is on.

### 3.5 URL hardening

- `UrlSanitizer.sanitize`: unwraps common redirect wrappers (`/url?q=`, `l.php?u=`, `out?url=`, `redirect?url=`, etc.) up to a bounded depth, then removes cross-site tracking parameters (`utm_*`, `fbclid`, `gclid`, `msclkid`, `mc_cid`, `igshid`, etc.) while preserving meaningful params. Pure Kotlin; returns input on failure.
- `UrlClassifier`: upgrades bare hosts to HTTPS when enabled, detects search vs URL vs scheme, provides display domain, desktop UA, and `searchUrl`.
- `WebView` settings: `javaScriptEnabled` per-site, `allowFileAccess=false`, `allowContentAccess=false`, `allowFileAccessFromFileURLs=false`, `allowUniversalAccessFromFileURLs=false`, `mixedContentMode=NEVER_ALLOW`, `safeBrowsingEnabled=true`, `javaScriptCanOpenWindowsAutomatically=false`; internal pages served from `WebViewAssetLoader` at `https://appassets.androidplatform.net`.
- SSL errors always cancel with native blocking interstitial (`onSslErrorDismiss`), never `proceed()`.
- External schemes (`tel`, `mailto`, `sms`, `geo`, `market`, `intent`) handled through a safe allowlist with `Intent.parseUri` restricted and exceptions caught.

### 3.6 Fullscreen anti-spoofing

- `BrowserChromeClient.onShowCustomView` calls `setFullscreenView(view)`; state sets `fullscreenHint=true` and displays `"Swipe down or press Back to exit fullscreen"` for ~3 seconds. Back dispatcher exits fullscreen before navigating back; downward swipe/gesture also calls `exitFullscreen()`. PiP uses `supportsPictureInPicture` and optional auto-PiP when leaving the app during media playback.

---

## 4. Core Engines

### 4.1 WebViewPool & lazy/sleeping tabs

- `WebViewPool` maps `tabId -> TabRuntime(webView, client, chrome, isPrivate)` in an access-ordered `LinkedHashMap`, capped at active tab + 1–2 warm tabs (`isLowRamDevice` reduces warm cap).
- Creation is lazy; only active/selected tabs materialize a live WebView. `acquire()` accepts host-keyed provider lambdas: `curtainCss(host)`, `isShieldEnabled(host)`, `allowHttp(host)` so live per-host changes apply without stale state.
- `sleepTab(id)` captures a downscaled JPEG thumbnail (never for private), removes/destroys the WebView on the main thread, and returns the thumbnail path. Scroll position persists in `TabEntity.scrollY`. `evictExcept()` is iterative to avoid recursion when all tabs are pinned/awake. `resumeAll()`/`pauseAll()` follow activity lifecycle.
- `CobwebWebView` adds non-consuming safe pull-to-refresh (armed only at scroll top; respects `pullToRefresh` prefs) and exposes media metrics.
- `page_bridge.js` (installed by `WebViewCompat.addWebMessageListener` / document-start injection when supported) reports long-press link peeks, media playing state, and Curtain candidates.
- Closing a tab supports multi-step undo (`undoCloseTab`); auto-close idle tabs archive to `archived_tabs` retained 30 days (`ArchivedTabEntity`), with thumbnail cleanup maintenance.

### 4.2 Shield & blocklist refresh

- `ShieldEngine`: lock-free host-suffix lookup (`a.b.tracker.com` → `b.tracker.com` → `tracker.com`); O(label count) per request in `shouldInterceptRequest`; never blocks main frame; per-tab blocked counter; per-host enabled provider.
- Fallback list bundled at `assets/shield/blocklist_domains.txt`.
- `ShieldBlocklistUpdater`: refreshes from configured HTTPS URL only; validates and sanitizes domain lines; writes an app-private cache file read at next startup as fallback; user-triggered refresh from Settings or silent weekly refresh on unmetered (Wi-Fi) network via ConnectivityManager; never plain HTTP. `updateShieldFilters()` and `maybeWeeklyShieldRefresh()` drive it from ViewModel; capped timestamp persisted.

### 4.3 Curtain ("Hide Anything")

- `CurtainManager` validates/sanitizes generated selectors and custom CSS (CSS injection escaping, length caps), builds CSS (`display:none !important`) and document-start scripts.
- `CurtainRulesSheet`: lists per-host hidden elements with enable toggle, delete, clear-all, and per-host custom CSS editor.
- Picker: `curtain_picker.js` (via `page_bridge.js`) highlights candidates; events arrive through origin-scoped `WebMessageListener`; candidate accepted only for active tab with picker open; preview bar + confirm; Undo snackbar restores previous state (`curtainUndo`).
- Injection uses `WebViewCompat.addDocumentStartJavaScript` when supported with remove/replace handling to keep a single document-start handler, plus `onPageStarted`/`onPageFinished` reinforcement fallback. In `BrowserWebViewClient.applyCurtain`, the document-start script is removed/re-added and evaluated. Private tabs use transient CSS only and never persist hidden elements.

### 4.4 Reading Mode

- `ReaderModeController` injects bundled Mozilla `readability.js`, parses JSON article (`title`, `byline`, `siteName`, `content`, `excerpt`) and returns `Article`. `ReaderOverlay` renders Compose-native HTML-free reading view with Light `#FAFAFB`, Sepia `#F4EFE6`, Dark `#141416` themes, high contrast, serif/sans, 85–150% scale, `1.6` line height, `640.dp` max width, `Aa` popover. No network requests.

### 4.5 Downloads & offline pages

- `BrowserViewModel` intercepts `DownloadListener` and `setDownloadListener` requests, enqueues via Android `DownloadManager` with cookies/UA/notification visibility; maps `DownloadItem` state including pause/resume (`remove`/`addRequestForDownloadedFile` or resume request), retry, delete; polls/updates via `refreshDownloads()`.
- `DownloadNotifier` creates a notification channel and posts progress/paused/completed/failed notifications using `POST_NOTIFICATIONS` (requested only when the first download starts; Android 13+). Small icon `ic_stat_cobweb`.
- Opening downloads uses `DownloadManager.getUriForDownloadedFile` or `FileProvider` (`file_paths.xml` exposes downloads/offline as needed) with read grants; unknown files opened via external viewer safely.
- `savePageOffline()`: evaluates JS to capture current document HTML (size cap 4 MB), writes HTML snapshot to `filesDir/offline/`, records `OfflinePageEntity`; `openOfflinePage` loads via `https://appassets.androidplatform.net/offline/...` through `WebViewAssetLoader`; listed in Library and deletable.

### 4.6 Link Peek

- Long-press link detection in `page_bridge.js` sends `{type:"cobweb-peek", url, label}` via `WebMessageListener`. ViewModel sets `peekLink`; `BrowserScreen` renders Peek sheet with `Open in Tab` (`openPeekInTab` sanitizes, dismisses, opens) and `Close` (`dismissPeek`). HTTP URLs follow normal HTTP-first opt-in. Only http/https shown.

### 4.7 Omnibox commands & shortcuts

- `OmniboxCommands.parse(input)`: leading `/` matches commands; keyword + space + query maps to search URL templates (`yt`, `w`, `g`, `ddg`, `gh`); unknown commands produce `Unknown(token)` with calm toast.
- Commands supported in ViewModel `executeCommand`: `/private` (new private tab), `/reader` (enter reader on active page), `/hide` (start Curtain picker), `/history` (History sheet), `/bookmarks` (Bookmarks sheet), `/downloads` (Downloads sheet), `/settings` (Settings sheet), `/clear` (clear history/private data after confirmation semantics).
- `OmniboxCommands.suggestions(query)` yields local `/` command rows when editing starts with `/`; `shortcutHint()` exposes hints in editing state.

### 4.8 Pin folders & nested bookmarks

- `FolderPath` normalizes paths (`A/B/C`), trims/sanitizes invalid chars, caps depth at `MAX_DEPTH = 3`, returns `null` for blank. Used by `setPinFolder(tabId, raw)` and `setBookmarkFolder(bookmark, raw)`.
- New Tab groups pinned tabs by folder into `PinnedFolderTile` (compact 2×2 preview) with long-press edit dialog (folder path, Move, Unpin); individual pins remain `PinnedTile` with folder edit on long-press. Bookmarks sheet edits folder similarly.

### 4.9 Fullscreen, speech/media, split view

- `onMediaState` tracks `playingTabs`; Tab Switcher shows What's Playing with pause action (`pauseMediaForTab`). `autoPip` enters PiP on `onUserLeaveHint` when active tab is playing or fullscreen.
- Split View: enabled on wide screens (`screenWidthDp >= 840`) via `setSplitView`; `secondaryTabId` renders second `WebViewHost` side-by-side in `BrowserScreen`; refuses when no second tab with calm toast.

### 4.10 Accessibility & theming

- Semantic tokens in `Color.kt`; `CobwebTheme(themeMode, private)` selects Light / Dark / Private palette and Material 3 scheme; `Type.kt` defines eight-role scale; `Shape.kt` defines radii; `SettingsScreen` uses `BuildConfig.VERSION_NAME`.
- TalkBack descriptions on icon-only buttons, toggleable roles, and states; touch targets use `size(48.dp)` / `heightIn(min = 48.dp)`.
- Dynamic font scale via `sp`; Reader explicit 85–150% scale + high contrast; darken pages via `WebSettingsCompat.setAlgorithmicDarkeningAllowed` when feature is supported.

---

## 5. Build, Dependencies & Proguard

- `app/build.gradle.kts`: `versionCode = 2`, `versionName = "1.1.0"`, minSdk 28, target/compileSdk 35, Compose enabled, `buildFeatures.buildConfig = true`; release `isMinifyEnabled = true`, `isShrinkResources = true`, `proguard-android.txt` + `app/proguard-rules.pro`. Release signing reads env vars `COBWEB_KEYSTORE`, `COBWEB_KEYSTORE_PASSWORD`, `COBWEB_KEY_ALIAS`, `COBWEB_KEY_PASSWORD` (keystore never committed).
- Dependencies: AndroidX Core/Activity/Compose Material3/Icons, Lifecycle ViewModel/Compose, Room runtime/ktx/compiler (KSP), DataStore Preferences, WebKit, Coroutines; `org.json:json` testImplementation only for real JSON round-trip tests.
- Unit tests: `UrlClassifierTest`, `SearchSuggestClientTest`, `ShieldEngineTest`, `CurtainManagerTest`, `BackupManagerTest`, `UrlSanitizerTest`, `OmniboxCommandsTest`, `FolderPathTest`.
- Root `gradle.properties`: memory limits and R8 full-mode disabled for the constrained environment; wrapper Gradle 8.11.1.

---

## 6. Verification Approach

No emulator/device is available; verification comprises:
1. `testDebugUnitTest` JVM unit tests (all pure logic: classification, suggestions filter, sanitizer, commands, folder paths, Shield, Curtain sanitization, backup round-trips).
2. `assembleDebug` and signed `assembleRelease` (with resource shrinking and R8), manifest/`aapt` inspection, `apksigner verify`.
3. Static review of all modified files, privacy boundaries, Room migration SQL matching entities, backup XML exclusions, and asset presence in the APK.
Device-level verification (WebView behavior, downloads, PiP, SAF, notifications) is the documented remaining step; see `docs/BUILD_REPORT.md`.
