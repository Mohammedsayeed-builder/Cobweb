# Cobweb 🕸️ — Complete Project & Agent Reference (`agent.md`)

> Single-file source of truth for understanding, maintaining, and extending **Cobweb**.
> Repository: **`Mohammedsayeed-builder/Cobweb`** — <https://github.com/Mohammedsayeed-builder/Cobweb>
> Current release: **v1.2.0** (`versionCode 3`) — <https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.2.0>
> Previous releases: **v1.1.0** (`versionCode 2`) — <https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.1.0> · **v1.0.0** (`versionCode 1`) — <https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.0.0>
> Last synced: 2026-12-26 (UTC). v1.2.0 ships from `main` (release commit `882b139`, release id `497970209`; see §9.3–9.4).

---

## 1. Identity at a Glance

| Item | Value |
| --- | --- |
| App name | **Cobweb** (label `Cobweb`, tagline "A quiet web browser") |
| Logo / mark | Original 🕸️ spiderweb vector (`ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `docs/cobweb-logo.svg`, in-app `WebLogo`); notification icon `ic_stat_cobweb` |
| Application ID / package / namespace | `com.cobweb.browser` |
| Version | `versionName = "1.2.0"`, `versionCode = 3` |
| Platform | Android native (phone primary; tablet/foldable two-tab Split View) |
| SDK | `minSdk 28` (Android 9), `targetSdk 35`, `compileSdk 35`, build-tools `35.0.0` |
| Language | **Kotlin 2.0.21** (JVM target 17; Java 17 source/target compatibility) + JavaScript assets (`page_bridge.js`, `curtain_picker.js`, `curtain_apply.js`, bundled `readability.js`) + XML resources |
| Core UI | Jetpack Compose (BOM `2024.12.01`), Material 3, Material Icons Extended |
| Rendering engine | Android System WebView (no bundled Chromium), AndroidX WebKit `1.14.0`; async `WebViewCompat.startUpWebView()` startup when supported, renderer-death recovery |
| Persistence | Room `2.6.1` (SQLite `cobweb.db`, schema **v2**) + DataStore Preferences `1.1.1` + app-private files |
| Async | Kotlin Coroutines `1.9.0`, `StateFlow` |
| Build system | Gradle **8.11.1** wrapper + Android Gradle Plugin `8.7.3` + KSP `2.0.21-1.0.27` |
| Release optimization | R8 minification + resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) |
| Project licence | **MIT License**, Copyright (c) 2026 Cobweb contributors (see `LICENSE`) |
| Third-party licences | Mozilla **Readability.js** — Apache License 2.0; inspiration/adapted code from **driceroland/Search** — MIT License (see `THIRD_PARTY_NOTICES.md`) |
| GitHub owner | **Mohammedsayeed-builder** |
| GitHub repository | **Cobweb** — <https://github.com/Mohammedsayeed-builder/Cobweb> |
| Default branch | `main` |
| Signing | Same v1.0.0 RSA 4096-bit keystore/certificate, stored outside the repo; cert SHA-256 `e087f75099194e865867364bd68ed7f2e840a660c83364d6a268e3dbdc183525` |

**One-sentence description:** Cobweb is a small, fast, quiet, local-first Android browser built on the device's Android System WebView with Jetpack Compose, designed around a single bottom omnibox pill and privacy-preserving built-in tools — zero accounts, zero feeds, zero AI sidebar, zero telemetry.

---

## 2. Product Vision, Principles & Non-Goals

### Principles

1. **Tool, not a billboard:** The web page is the hero. No news feed, shopping widgets, sponsored tiles, rewards, wallets, AI sidebar, or mandatory sign-in.
2. **Engine already on device:** Android System WebView keeps the APK small and idle memory low; no Chromium bundle or WebExtension runtime.
3. **Privacy by default:** Private tabs are memory-only; zero telemetry/analytics/crash SDKs; search suggestions off by default and never sent from Private tabs; cleartext blocked by default; OS backup excludes browsing data.
4. **Built-in essentials:** Shield, Curtain, Reading Mode, lazy/sleeping/archived tabs, downloads with notifications, offline pages, Link Peek, Spaces, pin folders, local backup, and folder sync work with no extensions.
5. **One-handed ergonomics:** A single `52.dp` pill at the bottom, bottom sheets, and thumb-reach gestures.
6. **Calm, honest state:** Accurate private-mode chrome (deep plum + lavender), per-tab blocked counts, explicit HTTP/SSL/owner warnings.
7. **Safe upgrades:** Every Room schema change uses an explicit `Migration`; no destructive fallback.

### Non-goals (explicitly out of scope)

- Bundled Chromium or WebExtension runtime.
- Built-in AI assistant / summarizer.
- Proprietary cloud account/backend or silent auto-update.
- News feed, rewards, VPN, wallet, sponsored content.
- Telemetry, analytics, or crash-reporting SDKs.

### Target users

Minimalist mobile users; tab organisers (Spaces, pin folders, nested bookmarks, sleeping/archived tabs, Split View); privacy-conscious users; mid-range/low-RAM device users.

---

## 3. Technology Stack, Architecture & Repository Map

### 3.1 Dependencies (`gradle/libs.versions.toml`)

| Component | Version |
| --- | --- |
| AGP | `8.7.3` |
| Kotlin / Compose compiler plugin | `2.0.21` |
| KSP | `2.0.21-1.0.27` |
| Compose BOM | `2024.12.01` |
| AndroidX Core KTX | `1.15.0` |
| Lifecycle (`runtime-ktx`, `viewmodel-compose`, `runtime-compose`) | `2.8.7` |
| Activity Compose | `1.9.3` |
| Room runtime / ktx / compiler | `2.6.1` |
| DataStore Preferences | `1.1.1` |
| AndroidX WebKit | `1.14.0` |
| Kotlinx Coroutines (Android/Test) | `1.9.0` |
| JUnit | `4.13.2` |
| `org.json:json` (unit tests only) | `20240303` |
| AndroidX Test JUnit / Compose UI test manifest | `1.2.1` / BOM |

Potential permissions & features are declared in `AndroidManifest.xml` (see §8.6).

### 3.2 Architecture

Single-activity, **MVVM + Unidirectional Data Flow (UDF)**:

```text
┌────────────────────────────────────────────────────────────────────┐
│ MainActivity (edge-to-edge, PiP, intents, SAF/file pickers, back)  │
│  BrowserScreen ─ BottomOmniboxPill ─ NewTabScreen ─ WebViewHost    │
│  TabSwitcherSheet ─ SiteCardSheet ─ CurtainRulesSheet              │
│  ReaderOverlay ─ SettingsScreen ─ LibraryContainer                 │
│  SpacesSheet ─ PeekSheet ─ CurtainBar ─ HTTP / SSL interstitials   │
└───────────────────────────────┬────────────────────────────────────┘
                                │ StateFlow<UiState> / user intents
┌───────────────────────────────▼────────────────────────────────────┐
│ BrowserViewModel (UDF state machine, undo/archive, downloads,      │
│ backup, privacy boundary, omnibox, curtains, reader, split view)   │
├──────────────────┬──────────────────┬──────────────────┬───────────┤
│ Search           │ Storage          │ Engines          │ Helpers   │
│ UrlClassifier    │ Room v2 DB/DAOs  │ WebViewPool      │ Download- │
│ UrlSanitizer     │ DataStore prefs  │ CobwebWebView    │ Notifier  │
│ OmniboxCommands  │ BackupMappers    │ BrowserWebView-  │ LocalBackup│
│ SearchSuggest-   │ FolderPath       │ Client/Chrome    │ Manager   │
│ Client           │                  │ PrivateSession-  │           │
│                  │                  │ Manager          │           │
│                  │                  │ ShieldEngine +   │           │
│                  │                  │ Updater          │           │
│                  │                  │ CurtainManager   │           │
│                  │                  │ ReaderModeCtrl   │           │
└──────────────────┴──────────────────┴──────────────────┴───────────┘
```

- `AppContainer` is a small manual DI container holding the database, `PreferencesRepository`, `PrivateSessionManager`, `ShieldEngine`, and `WebViewPool`.
- `CobwebApplication` initializes the container and WebView startup asynchronously; `AppContainer.initialize` runs on `Dispatchers.IO`; private-session startup purge runs before tabs are loaded. Debug builds enable StrictMode penalty logging.
- `BrowserViewModel` exposes a single `StateFlow<UiState>` observed by Compose. UI sends intents (function calls) and never manipulates storage or WebViews directly (except `WebViewHost` rendering pooled views).
- `WebViewStartup.configure(app)` checks `WebViewCompat.isStartupFeatureSupported` for AsyncStartUp features and calls `WebViewCompat.startUpWebView()` with a background single-thread executor and `setShouldRunUiThreadStartUpTasks(false)` when supported; otherwise WebView starts lazily as before.
- `WebPermissionPolicy` is pure logic mapping WebView permission resources to Android runtime permissions; `BrowserChromeClient` holds pending WebView permission requests/geolocation callbacks until `MainActivity`'s dedicated `webPermissionLauncher` completes.

### 3.3 Module / file map

| Area | Files |
| --- | --- |
| App shell | `app/src/main/java/com/cobweb/browser/{CobwebApplication,AppContainer,MainActivity,BrowserViewModel}.kt` |
| Data layer | `data/db/{Entities,Daos,CobwebDatabase}.kt`, `data/prefs/{PreferencesRepository,PreferencesDefaults}.kt`, `data/model/{Models,FolderPath}.kt` |
| Search / URLs | `search/{UrlClassifier,UrlSanitizer,OmniboxCommands,SearchSuggestClient}.kt` |
| WebView engine | `engine/{WebViewPool,CobwebWebView,WebViewStartup,BrowserWebViewClient,BrowserChromeClient,WebPermissionPolicy,BrowserCallbacks,PrivateSessionManager,ReaderModeController}.kt` |
| Shield | `shield/{ShieldEngine,ShieldBlocklistUpdater}.kt` |
| Curtain | `curtain/CurtainManager.kt`, `assets/js/curtain_picker.js`, `assets/js/curtain_apply.js` |
| Downloads | `download/DownloadNotifier.kt` |
| Backup | `backup/{LocalBackupManager,BackupMappers}.kt` |
| UI theme | `ui/theme/{Color,Type,Shape,Theme}.kt` |
| Browser UI | `ui/browser/{BrowserScreen,BottomOmniboxPill,NewTabScreen,WebViewHost,FindOnPageBar}.kt` |
| Tabs UI | `ui/tabs/{TabSwitcherSheet,SpacesSheet}.kt` |
| Site / Curtain UI | `ui/site/SiteCardSheet.kt` (contains `SiteCardSheet`, `CurtainRulesSheet`, `CurtainBar`) |
| Library UI | `ui/library/LibrarySheets.kt` |
| Reader UI | `ui/reader/ReaderOverlay.kt` |
| Settings UI | `ui/settings/SettingsScreen.kt` |
| Components | `ui/components/{WebLogo,EngineBadge,AppPermissions}.kt` |
| Assets | `assets/error.html`, `assets/js/{page_bridge,curtain_picker,curtain_apply,readability}.js`, `assets/shield/blocklist_domains.txt` |
| XML resources | `res/xml/{backup_rules,data_extraction_rules,file_paths,network_security_config}.xml`, `res/drawable/ic_stat_cobweb.xml`, launcher drawables/mipmaps, `values/{colors,strings,themes}.xml` |
| Unit tests | `app/src/test/java/com/cobweb/browser/{UrlClassifier,SearchSuggestClient,ShieldEngine,CurtainManager,BackupManager,UrlSanitizer,OmniboxCommands,FolderPath,PreferencesDefaults,WebPermissionPolicy}Test.kt` |
| Build / docs | `build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradlew`, `gradle/libs.versions.toml`, `README.md`, `THIRD_PARTY_NOTICES.md`, `LICENSE`, `agent.md`, `docs/*` |

### 3.4 Build configuration

- `app/build.gradle.kts`: `namespace`/`applicationId = com.cobweb.browser`, `compileSdk 35`, `buildToolsVersion 35.0.0`, `minSdk 28`, `targetSdk 35`, `versionCode 3`, `versionName 1.2.0`, Compose enabled, `buildConfig = true`. Desktop UA suffix `Cobweb/1.2`.
- Release build type: `isMinifyEnabled = true`, `isShrinkResources = true`, ProGuard files `proguard-android.txt` + `app/proguard-rules.pro` (`-keepattributes JavascriptInterface, SourceFile, LineNumberTable`, keep `com.cobweb.browser.curtain.**`, `-dontwarn androidx.webkit.**`).
- Release signing config is created only when `COBWEB_KEYSTORE` env var is set (or `cobweb-release.keystore` exists in repo root — git-ignored). Env vars: `COBWEB_KEYSTORE`, `COBWEB_KEYSTORE_PASSWORD`, `COBWEB_KEY_ALIAS` (default `cobweb`), `COBWEB_KEY_PASSWORD`.
- `gradle.properties` (host-tuned for the 5.5 GiB ARM build machine):
  `org.gradle.jvmargs=-Xmx2560m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=192m -XX:+UseParallelGC -Dfile.encoding=UTF-8`,
  `org.gradle.parallel=false`, `org.gradle.workers.max=4`,
  `kotlin.compiler.execution.strategy=in-process`,
  `android.enableR8.fullMode=false`,
  `org.gradle.caching=true`, `android.useAndroidX=true`, `android.nonTransitiveRClass=true`, `kotlin.code.style=official`.
- Wrapper: Gradle 8.11.1. Root `.gitignore` excludes `app/build`, `build`, `.gradle`, `.kotlin`, `local.properties`, `*.apk`, `*.aab`, `*.keystore`, `*.jks`.

---

## 4. How Cobweb Works — Full Function Reference

### 4.1 App shell & lifecycle (`MainActivity`, `CobwebApplication`, `AppContainer`)

- **Single activity** `MainActivity`, `launchMode="singleTask"`, `configChanges` handles size/orientation/keyboard/uiMode to avoid recreation where possible.
- Edge-to-edge Compose UI; window insets handled by Compose + `WindowInsets.navigationBars` for the pill and sheets.
- **Intent handling** (`handleIntent`):
  - `ACTION_VIEW` for `http`/`https` URLs → `viewModel.openUrl(...)`.
  - `ACTION_SEND` `text/plain` → share text/(URL) into the browser.
  - Content/file URIs → `openPickedFile(uri)`; shared files via `sharedFileUri(File)` with `FileProvider`.
- **File picker:** `ActivityResultContracts.GetMultipleContents` forwards selected URIs to the WebView `<input type=file>` callback (`deliverFileChooserUris`).
- **Backup pickers:** `CreateDocument("application/json")` (export), `OpenDocument()` (import), `OpenDocumentTree()` (SAF folder sync; takes persistable read/write permission).
- **Notification permission:** requested via `RequestMultiplePermissions` only when a user starts a download (`POST_NOTIFICATIONS` on Android 13+). A separate `webPermissionLauncher` handles camera/microphone/location requests initiated by websites (pending kind kept in `pendingWebPermissionKind`, guarded against duplicate launches); results flow through `BrowserViewModel.onWebPermissionResult` → `WebViewPool.deliverPermissionResult` to live chrome clients.
- **Trim memory (v1.2):** `onTrimMemory(level)` forwards real pressure levels (`RUNNING_LOW`, `RUNNING_CRITICAL`, `BACKGROUND`, `MODERATE`, `COMPLETE`) to `BrowserViewModel.onTrimMemory` → `WebViewPool.trimMemory` (`clearCache(false)` on live runtimes) + favicon pruning. `TRIM_MEMORY_UI_HIDDEN` is deliberately ignored so warm caches survive simple backgrounding.
- **Back handling** (`OnBackPressedCallback`): dismisses active overlays/sheets/Peek/HTTP/SSL interstitials/fullscreen/Curtain picker, closes find bar, exits Reader, else `goBackIfPossible()`; at the root delegates to system/background as appropriate.
- **PiP:** `enterPip()`, `onUserLeaveHint()`; `supportsPictureInPicture="true"`; auto-PiP when a video is playing/fullscreen and enabled.
- **Lifecycle:** `onResume` resumes pooled WebViews + `viewModel.onAppForeground()` (weekly Shield check/maintenance); `onPause`/`onStop` pause WebViews; `onDestroy` calls `viewModel.onAppClosing()` + pool destroy (private tabs purged, no artifacts). A maintenance coroutine/tick handles idle tab archiving, expired archived-tab/thumbnail cleanup, and Shield weekly refresh.
- **PiP / fullscreen:** `BrowserChromeClient.onShowCustomView` → `setFullscreenView(view)`; `FullscreenVideoOverlay` displays the warning hint; `exitFullscreen()` restores.

### 4.2 State machine (`BrowserViewModel`)

- `UiState` contains: `prefs`, `tabs`, `privateTabs` merged into `tabs`, `activeTabId`, `secondaryTabId`, `activeSpaceId`, `spaces`, `bookmarks`, `history`, `archivedTabs`, `offlinePages`, `downloads`, `siteSettings`, `hiddenElements`, `siteCookies`, `shieldBlockedCount`, `secure`, `isLoadingPage`, `progress`, `pillCollapsed`, `omniboxExpanded`, `addressText`, `suggestions`, `localSuggestions`, `find*`, `reader*`, `sheet`, `curtain*`, `fullscreen*`, `peekLink`, `httpFallbackPromptHost`, `sslErrorHost`, `splitView`, `playingTabs`, `awakeTabIds`, `undoCloseTab`, `toast`, plus v1.2 `canGoForward`, `selectedTabIds`, `rendererEpoch`, `sheet`, `webPermissionRequests` flow, etc.
- All state updates happen on `viewModelScope` (main dispatcher); DB/file/network work is wrapped in `Dispatchers.IO` or Room suspend DAOs.
- **Private tabs** are stored only in an in-memory `privateTabs: MutableMap<String, TabEntity>`; `persistTab()` routes private entities there and never to Room. `mergedTabs()` combines persisted normal tabs + memory private tabs. On startup, any legacy persisted private rows are purged.
- Undo-close queue, archived tabs, and toast/state flows are in-memory/Host-managed.
- `@Immutable` annotations on `UiState` and value models (v1.2) help Compose skip recomposition; `rendererEpoch` is bumped after a renderer crash so `WebViewHost` recreates its `AndroidView` via `key(rendererEpoch)`, and `selectedTabIds` drives tab multi-select.

### 4.3 Bottom omnibox pill & navigation

**Idle pill** (`52.dp` tall, horizontal margin `12.dp`, bottom padding `8.dp + navigationBars`, `PillShape = 28.dp` capsule, frosted surface):

| Control | Behaviour |
| --- | --- |
| Left: Site/Shield status | `40.dp` visual zone with `48.dp` hit target; small semantic dot when trackers were blocked/Curtain rules active; opens `SiteCardSheet`. |
| Centre: domain-only label | Displays normalized domain only (never scheme/path/query); Private tab shows incognito glyph + lavender private styling; tapping expands the omnibox into editing mode. |
| Right 1: tab count badge | `22.dp` rounded-square outline (`1.5.dp` stroke) showing active Space tab count (`1–99` or `∞`); opens `TabSwitcherSheet`. |
| Right 2: overflow `···` | Dropdown menu: New tab, New private tab, **Back** (disabled at start), **Forward** (enabled only when `canGoForward`), Stop loading/Reload, Bookmark, Reading mode, Hide element, Find on page, Save page offline, Share, Copy URL, Split View (≥600 dp only), Downloads, Settings. |
| Progress hairline | `2.dp` `LinearProgressIndicator` at the top inner edge of the pill while loading. |
| Editing extras | `EngineBadge` (engine label/icon) and explicit **Go** button (`48.dp` tall); pill height animation uses `snap()` under reduced motion. |
| Scroll collapse | Pill compacts/slides on downward scroll, restores on upward scroll (`pillCollapsed`). |

**Gestures:**

- Swipe pill **left/right** → `onPillSwipe(±1)` switches to adjacent tab in the same Space and privacy mode, with subtle haptics.
- Swipe **up** → opens `TabSwitcherSheet`.
- **Pull-to-refresh** on `CobwebWebView` only when `pullToRefresh` pref is enabled and the root document is at scroll top; never consumes touch events and never fires inside inner scrollers/canvas gestures.
- Long-press bookmark behavior / Paste chip in editing state.

**Editing state:** pill rises above IME (`imePadding()`), expands full width, shows the active `EngineBadge` plus a **Go** submit button, clear (`×`) control, keyboard search/enter action. Text is selected/address updated via `addressText`. Submitting runs `submitInput`:
1. Parse `/commands` (`OmniboxCommands.parse`) and keyword shortcuts.
2. Else classify input with `UrlClassifier.classify` (URL vs search using selected engine + `httpsFirst`).
3. Sanitize URLs with `UrlSanitizer.sanitize`; preserve original HTTP URL if HTTPS-first upgraded an explicit `http://` input so HTTP opt-in can intercept.
4. Collapse omnibox and navigate in the active tab (or new tab semantics where applicable).

**Suggestions (local-first; zero-keystroke leak):**

- Priority: open tabs → bookmarks → history → matching `/commands` → optional remote suggestions.
- `suggestionsEnabled` defaults **false**.
- Remote suggestions (`SearchSuggestClient.suggest`) are only requested when enabled **and** the active tab is not Private, and only after `isSendable()` local sensitive-input filtering rejects URLs, email addresses, file paths, colon schemes, and secret-like tokens/digit sequences. Timeouts: connect 1.2 s, read 0.8 s; max 6 results; max query length 80 chars.
- Parses OpenSearch-style JSON arrays (including Bing `osjson.aspx`; tests cover parsing and templates). Engine label/suggest helpers drive `EngineBadge`.

**Omnibox `/commands`:**

| Command | Action |
| --- | --- |
| `/private` | Open a new Private tab |
| `/reader` | Enter Reading Mode for the active page |
| `/hide` | Start the Curtain element picker |
| `/history` | Open History sheet |
| `/bookmarks` | Open Bookmarks sheet |
| `/downloads` | Open Downloads sheet |
| `/settings` | Open Settings sheet |
| `/clear` | Clear history and private session data |

Unknown `/token` yields a calm "Unknown command" toast rather than searching. Typing `/` lists matching command suggestions with hints.

**Keyword shortcuts** (require keyword + space + non-empty query):

| Shortcut | Destination template |
| --- | --- |
| `yt ` | `https://www.youtube.com/results?search_query=%s` |
| `w ` | `https://en.wikipedia.org/w/index.php?search=%s` |
| `g ` | `https://www.google.com/search?q=%s` |
| `ddg ` | `https://duckduckgo.com/?q=%s` |
| `gh ` | `https://github.com/search?q=%s` |

**Search engines** (`SearchEngines.entries`):

| Key | Label | Search template | Suggestions endpoint |
| --- | --- | --- | --- |
| `duckduckgo` (default) | DuckDuckGo | `https://duckduckgo.com/?q=%s` | `https://duckduckgo.com/ac/?q=%s&type=list` |
| `google` | Google | `https://www.google.com/search?q=%s` | `https://suggestqueries.google.com/complete/search?client=firefox&q=%s` |
| `brave` | Brave Search | `https://search.brave.com/search?q=%s` | `https://search.brave.com/api/suggest?q=%s` |
| `bing` | Bing | `https://www.bing.com/search?q=%s` | `https://api.bing.com/osjson.aspx?query=%s` |
| `kagi` | Kagi | `https://kagi.com/search?q=%s` | none |
| `custom` | Custom | user template (must start `https://` and contain `%s`; otherwise falls back to DuckDuckGo) | same HTTPS template if valid |

**URL classification & hardening (`UrlClassifier`, `UrlSanitizer`):**

- Bare hostnames / IPv4 / `localhost` get `https://` prefixed when HTTPS-first; `http://` is upgraded to `https://` (but explicit HTTP input is tracked so the opt-in interstitial can appear).
- Search vs URL detection; host normalization lowercases, strips trailing dot and `www.`; display domain returns empty for non-HTTP(S).
- Unsafe schemes rejected for navigation: `javascript`, `data`, `file`, `content`, `vbscript`, `blob`, `about`.
- Safe external schemes allowed through external intents: `tel`, `mailto`, `sms`, `geo`, `market`, `intent` (with `Intent.parseUri` and exception handling).
- `UrlSanitizer.sanitize` unwraps known redirector URLs up to 4 passes — Google `/url?q=`, Facebook `l.php?u=`, DuckDuckGo `/l/?uddg=`, YouTube `/redirect?q=`, Reddit `out.reddit.com?url=`, LinkedIn `/redir/?url=`, Bing `/ck/?u=` — then removes tracking query keys (`utm_*`, `fbclid`, `gclid`, `dclid`, `gbraid`, `wbraid`, `msclkid`, `gclsrc`, `mc_cid`, `mc_eid`, `igshid`, `yclid`, `twclid`, `ttclid`, `li_fat_id`, `_hsenc`, `_hsmi`, `hsctatracking`, `vero_id`, `vero_conv`, `oly_enc_id`, `oly_anon_id`, `s_cid`, `spm`, `scm`, `mkt_tok`, `trk_contact`, `trk_msg`, `trk_module`, `trk_sid`, `__hssc`, `__hstc`, `__hsfp`). Preserves fragment/functional params; returns input unchanged on any failure.
- Internal `error.html` page is served via `WebViewAssetLoader` at `https://appassets.androidplatform.net/assets/error.html` (offline-friendly, no external requests).

### 4.4 New Tab screen (`NewTabScreen`)

- **Static backdrop** keyed by `newTabBackdrop`: `solid` (default `canvas`), `gradient` (soft vertical accent tint), `mural` (static radial accent tint). Drawn once, no animation/battery cost.
- Quiet upper breathing room (~22% top), `WebLogo` + active Space label.
- **Home omnibox:** prominent pill with the active `EngineBadge`, Private-aware placeholder, and a `48.dp`-tall **Go** action (also submits via IME Go). Submitting routes through the same `submitInput` logic as the bottom pill.
- **Recent chips:** up to 6 deduplicated local-history domains shown as horizontally scrollable chips; **hidden on Private tabs**; tapping opens the URL locally.
- **Spaces row** above the omnibox lists all Spaces as pills (colour dot + name); tap switches Space.
- **Pinned tiles grid (responsive, up to 12 entries):** `4` columns on phones, `6` columns at `≥600dp`; `PinnedTile` `56.dp` rounded square (`TileShape` 12.dp), favicon or monochrome letter badge + one-line title. Pinned tabs belong to the active Space and are non-private.
- **Pin folders:** pinned tabs with a `folder` path group into `PinnedFolderTile` (compact preview grid, folder name, tap opens a folder view/dialog); up to **3 folder levels** via `FolderPath` (`MAX_DEPTH = 3`, segments trimmed, invalid `<>`/`\` removed, each segment max 24 chars). Long-press a pinned tile opens "Pin folder" dialog with folder path field, Move, Unpin, Cancel.
- No feeds, trend lists, ads, or recommended content.

### 4.5 Tabs, Spaces, lazy/sleeping tabs & Archived Tabs

**Spaces:**

- Named colour-coded groups persisted in Room (`SpaceEntity`: `id`, `name`, `colorHex`, `iconKey`, `sortOrder`); default `personal` Space created if none exist.
- Eight muted accents: Graphite `#52525B`, Indigo `#6366F1` (default active accent), Cobalt `#2563EB`, Teal `#0D9488`, Sage `#16A34A`, Amber `#D97706`, Coral `#E11D48`, Plum `#7C3AED`.
- `SpacesSheet`: list of Spaces with colour dot, tab count, active check, delete (blocked when only one Space), create form with name field + 8-swatch accent grid + Create button.
- Switching Space updates `activeSpaceId` and activates most-recent tab in that Space (or creates a New Tab).
- Pinned tabs and tabs are scoped per Space; tab switcher and adjacent-tab swipe stay within the active Space and privacy mode.

**Tab pool / lazy tabs (`WebViewPool`):**

- `tabId -> TabRuntime(webView, client, chrome, isPrivate)` in an access-ordered `LinkedHashMap`; cap = active tab + 2 warm tabs (1 warm tab on low-RAM devices).
- **Renderer death (v1.2):** `BrowserWebViewClient.onRenderProcessGone` returns `true` and emits `onRenderProcessGone(tabId)`; `WebViewPool.dropCrashedTab` removes/destroys the dead runtime and ViewModel clears load state, `canGoForward`, resets progress, and bumps `rendererEpoch`; `WebViewHost` keys `AndroidView` on `rendererEpoch`, so a fresh WebView reloads the tab URL.
- **Memory trim (v1.2):** `WebViewPool.trimMemory` clears live WebView caches at real pressure levels; `MainActivity.onTrimMemory` only forwards pressured levels; favicon pruning runs alongside.
- **Permission delivery (v1.2):** `WebViewPool.deliverPermissionResult` dispatches OS permission results to all live chrome clients (`BrowserChromeClient.onWebPermissionResult`), which grant only resources backed by an OS grant and deny the rest.
- Only tabs that need a live `WebView` are materialised.
- `sleepTab(id)` captures a downscaled JPEG thumbnail (`filesDir/thumbnails/<tabId>.jpg`, width capped at 540 px, JPEG 70; never for private), destroys the WebView runtime, stores `thumbnailPath`; `scrollY` is persisted in `TabEntity`. On re-activation the tab resumes URL/scroll/state.
- `destroyTab(id)` removes a private WebView without snapshot/logging.
- `evictExcept()` is iterative (never recurses infinitely when tabs are keep-awake/active).
- Runtime creation receives host-keyed provider lambdas (`curtainCss(host)`, `isShieldEnabled(host)`, `allowHttp(host)`) so per-host changes apply dynamically without stale closure state.
- `CobwebWebView` adds conservative pull-to-refresh and media metrics.
- Keep-awake tabs (`keepAwake`) are excluded from sleeping.

**Tab lifecycle:**

- `newTab(private=false)`, `closeTab(id)` (supports multi-step undo via `undoCloseTab`), `duplicateTab(id)`, `togglePin(id)`, `setPinFolder(tabId, raw)`, `switchAdjacentTab(direction)`, `activateTab(id)`.
- **Multi-select (v1.2):** `setTabSelection`, `toggleTabSelection`, `clearTabSelection`, `closeTabs(ids)` (removes all selected at once; refreshes the newly active tab, resets selection, keeps one undo entry for the last batch) and `setTabsPinned(ids, pinned)`. Selection clears when switching Normal/Private or leaving the tab switcher.
- **Forward navigation (v1.2):** `canGoForward` tracked from WebView history; `goBack`/`goForward`; new navigations clear forward availability.
- Idle tabs auto-close to **Archived Tabs** after `autoCloseDays` days (default 7; `0` = never): stored in `archived_tabs` with URL/title/space/thumbnail/archivedAt, retained **30 days**, restored via `restoreArchivedTab` or deleted; expired entries/thumbnails cleaned by `maintenanceTick()`.
- `sleepingTimeoutMinutes` controls when background tabs sleep (default 30; options 5/15/30/60/Never=0).
- **What's Playing:** `page_bridge.js` reports media-playing state to native (`cobweb-media`); `playingTabs` powers a "What's Playing" row in the tab switcher with tap-to-switch and pause control (`pauseMediaForTab`, JS `window.__cobwebPauseMedia()`).
- **Split View:** on wide screens (**`screenWidthDp >= 600` since v1.2**, previously 840), overflow menu toggles Split View rendering the active tab and `secondaryTabId` side-by-side via two `WebViewHost`s; refuses with a calm toast if no second tab exists; disabled/fallback on phones.
- **Private tabs:** separated via Normal/Private segmented control in tab switcher; private tab count/active state isolated; closing private tab destroys WebView without artifacts.

**Tab Switcher (`TabSwitcherSheet`):**

- Header: active Space name (tap opens `SpacesSheet`), **What's Playing** row when audio/video is active, grid/list toggle, and search icon toggling an in-sheet filter ("Search open tabs"). While selecting, the header becomes `N selected` with `Select all` and `Clear`, and the bottom bar offers `Pin selected`/`Unpin selected` and `Close (N)`.
- Responsive Grid (**2/3/4 columns** by width: `<480dp` / `≥480dp` / `≥720dp`) or Large Cards list controlled by `tabViewMode` (`grid` / `list`); active tab has Space/private accent border; sleeping tabs dimmed (alpha 0.62) with a moon `☾` marker; each card shows favicon/letter badge, truncated title/domain, close button; private tabs never have thumbnails.
- **Multi-select:** long-press a card to enter selection mode; tapping toggles selection; `Select all` / `Clear`; `Pin`/`Unpin` and `Close N` act on the selection.
- **Swipe-to-close:** horizontal swipe on an individual card closes it (disabled while selecting); animation snaps under reduced motion.
- Single bottom bar: Spaces icon | `Normal | Private` segmented toggle (animated 180 ms background; `snap()` under reduced motion) | `+ New Tab` primary pill (creates normal/private tab according to selected segment).
- Empty states: "No tabs in this Space" / "No private tabs".

### 4.6 Shield (ad & tracker blocker) and Site Card

**ShieldEngine:**

- Lock-free `@Volatile` immutable set of blocked domains; lookup walks dot-separated host suffixes (e.g. `a.b.tracker.com` → `b.tracker.com` → `tracker.com`); single-label hosts match exactly; strips leading `www.`.
- `shouldBlock(requestHost, isMainFrame, siteShieldEnabled)`: never blocks the main document; respects per-site Shield toggle; used inside `BrowserWebViewClient.shouldInterceptRequest` for subresources.
- Blocklist source: bundled `assets/shield/blocklist_domains.txt` fallback; when a cached file exists at `filesDir/shield/blocklist.txt` (1..8 MB) it is loaded instead at startup.
- Blocklist parser accepts newline-delimited domains, ignores comments (`#`, `!`), strips `||` prefix and trailing `^`/`/`, validates hostname syntax, rejects pure-IP-like entries.
- **Updatable list** (`ShieldBlocklistUpdater`): HTTPS only (`require(url.startsWith("https://"))`), timeouts 10 s connect / 15 s read, max 8 MB, requires ≥10 valid domains; writes atomically to cache. Refreshed on user command (Settings "Update Shield filter list") or silently once per week when last update > 7 days and device is on unmetered Wi-Fi with internet capability (`maybeWeeklyShieldRefresh` in ViewModel); failure falls back to existing list. This weekly Wi-Fi refresh is the only background network request; it only downloads the filter list from the configured HTTPS URL.
- Per-tab `shieldBlockedCount` shown in the Site Card ("Blocked N trackers on this site") and pill status dot.

**Site Card (`SiteCardSheet`):**

- Header: favicon/letter badge, host (`pageTitle`), full URL preview, connection pill (`Private · HTTPS` / `Secure · HTTPS` / `Not secure`).
- Action chips row: **Reload**, **Bookmark**, **Desktop** (desktop UA toggle), **Share**.
- **Privacy group:**
  - **Shield** toggle per site with blocked count subtitle.
  - **JavaScript** toggle per site ("Allowed on this site" / "Blocked · reload to apply").
  - **Cookies & Storage** row: shows count and up to 2 lines of cookie names for the host; **Clear site** chip. In code, tapping the chip refreshes the cookie list (`refreshSiteCookies`), long-pressing clears site data (`clearSiteData`: cookies + WebStorage/localStorage/sessionStorage/origin data, clears caches/tabs' site data); private tabs show "Not stored in Private" and never read/clear persisted cookies.
  - **Block third-party cookies** global toggle ("Applies to all normal tabs"), default on. Applied through CookieManager / WebView settings where supported (see limitations).
- **App permissions (v1.2):** `AppPermissionsList` section ("APP PERMISSIONS · ALL SITES") lists Camera, Microphone and Location with current grant state, an **Allow** action that requests the OS runtime permission, and **Open system settings**; copy states plainly that grants apply to all sites on the device and are requested only when a site asks.
- **Appearance & Tools group:**
  - **Zoom** stepper `− 100% +` from `50%` to `200%` in `10%` steps (`siteSettings.zoomPercent`, applied via `WebSettings.textZoom`).
  - **Reader Mode** row → closes sheet and enters Reading Mode.
  - **Curtain (Hide Element)** row with count subtitle → opens `CurtainRulesSheet` (or picker from there).
  - **Keep Site Awake** toggle per tab.
- Bottom of sheet shows current URL (max 2 lines).

### 4.7 Curtain ("Hide Anything")

- **CurtainManager** validates selectors and custom CSS:
  - `sanitizeSelector`: accepts safe CSS selectors, rejects dangerous injection characters/patterns; `buildCss` generates `selector { display: none !important; }` rules.
  - `sanitizeCustomCss`: max 20,000 chars, strips dangerous constructs (`@import`, `javascript:`, `expression(`, `url(javascript...)`, etc.), escapes braces/safety.
- **Picker flow:** overflow "Hide element" / Site Card / `/hide` → `startCurtainPicker()` sets `curtainActive=true`; `curtain_picker.js` (via `page_bridge.js` WebMessageListener "cobwebCurtain") highlights tapped DOM candidates with a dashed indigo overlay and floating `CurtainBar` (prompt, Cancel, Hide). Native accepts candidates only for the active tab while picker is active (`onCurtainCandidate`), sanitizes selector, persists `HiddenElementEntity(host, cssSelector, enabled=true)` (normal tabs only), previews briefly, then shows a single Undo snackbar ("Hidden on this site · Undo"). `undoCurtainHide()` removes the rule and restores the element.
- **Rules sheet (`CurtainRulesSheet`):** lists per-host hidden elements with enable/disable toggle, delete (one by one), "Restore all on this site" (clear), **Pick element** button, and **custom CSS** text area with Save CSS / Clear. Custom CSS stored in `SiteSettingsEntity.customCss` per host.
- **Injection:** `BrowserWebViewClient` injects a document-start script via `WebViewCompat.addDocumentStartJavaScript` when supported (single script replaced/handled through `ScriptHandler.remove()`), with `onPageStarted`/`onPageFinished` reinforcement fallback; `curtain_apply.js` creates/updates `<style id="__cobweb_curtain_style">`. Private tabs use transient CSS applied only to the private WebView and never persist rules.

### 4.8 Reading Mode (`ReaderModeController`, `ReaderOverlay`)

- Extracts article by evaluating bundled **Mozilla Readability.js** (Apache 2.0) against the active document, parsing JSON fields (`title`, `byline`, `siteName`, `content`, `excerpt`) into an `Article`; no network requests.
- Native Compose overlay (`ReaderOverlay`) renders clean reading view with:
  - Themes: **Light `#FAFAFB`**, **Sepia `#F4EFE6`**, **Dark `#141416`**; **high-contrast** mode.
  - Typography: **serif / sans** toggle; text scale **85%–150%** via `Aa` popover slider or `A−` / `A+` (±5%); line height `1.6`; max reading column `640.dp`; phone padding `20.dp`.
  - Minimal top bar with back to webpage; `Aa` appearance popover.
- Reader appearance (`readerTheme`, `readerSerif`, `readerFontScale`, `readerHighContrast`) is held in `UiState` only — it is not persisted to DataStore and not included in backups.

### 4.9 Library — Bookmarks, History, Downloads, Offline Pages, Archived Tabs

`LibraryContainer` is one modal sheet with segmented tabs **Bookmarks | History | Downloads**, an instant search field directly beneath, and calm empty states.

- **Bookmarks:** title/URL, open on tap, delete, folder badge; **nested folders up to 3 levels** (`FolderPath.normalize`, dialog "Move bookmark" with prompt "Folder path · up to 3 levels (e.g. Work/Docs)"); move/clear folder.
- **History:** searchable list grouped/displayed with title, domain, formatted timestamp; tap opens URL in current tab; delete individual; clear all history; **Archived Tabs** filter chip (`Archived Tabs (N)`) toggles archived list with restore/delete, "Clear archived" (and "Clear history" action); archived tabs retained 30 days.
- **Downloads:** in-app download rows with filename, state/progress, file size, and actions: **pause / resume**, **retry** on failure, **delete**, open completed download (via `DownloadManager` URI or `FileProvider`), share. Running rows show a `2.dp` `LinearProgressIndicator`.
- **Offline pages:** shown in Library under Downloads heading as saved pages; tap opens snapshot inside Cobweb via `https://appassets.androidplatform.net/offline/<id>.html`; delete removes HTML file + Room row.
- **Download notifications** (`DownloadNotifier`):
  - Notification channel `cobweb_downloads` ("Downloads", importance default, description "Download progress and completed files").
  - Progress notification (silent, ongoing, deterministic or indeterminate progress, "Downloading… N%", Manage action opens `ACTION_VIEW_DOWNLOADS`).
  - Completion notification: "Download complete"; content intent opens file with `ACTION_VIEW` + MIME; actions **Open** and **Share** (`ACTION_SEND` + `FileProvider` URI); auto-cancel.
  - Failure notification: "Download failed".
  - Respects runtime `POST_NOTIFICATIONS` permission and system notification enablement; if notifications unavailable, DownloadManager handles notification visibility (`VISIBILITY_VISIBLE_NOTIFY_COMPLETED`) or hidden.
  - Notification IDs based on `7100 + (downloadId % 100000)`.
- **Save Page for Offline:** overflow "Save page offline" evaluates JS to capture current document HTML (`document.documentElement.outerHTML`) capped at **4,000,000 characters**; rejects larger pages ("Page too large to save offline"); saves to `filesDir/offline/<id>.html`, records `OfflinePageEntity`; toast "Saved for offline"; listed in Library and openable/deletable offline.
- **Download enqueue:** `DownloadListener`/DownloadManager requests with cookies and UA; files go to Downloads via `DownloadManager.Request` (`filesDir/shared` / external download dirs configured via `file_paths.xml`: `shared/`, `offline/`, `cache/thumbnails`, external `Download/`, `Download/Cobweb/`).

### 4.10 Link Peek

- `page_bridge.js` listens for long-press (~520 ms, cancels on >12 px movement) or context-menu on `<a href>` elements; only `http/https` links emit `{type:'cobweb-peek', url, label}` via `window.cobwebCurtain.postMessage`.
- Click suppression window (900 ms) prevents accidental navigation after a long-press.
- ViewModel stores `peekLink` (`PeekLink(url, label)`); `BrowserScreen` opens a modal bottom sheet `PeekSheet` showing "Link preview", label/domain/URL, with buttons **Open in Tab** (`openPeekInTab` sanitizes URL, dismisses, opens in active/new-tab; HTTP follows normal opt-in) and **Close** (`dismissPeek`).

### 4.11 Find on Page, Fullscreen, PiP & interstitials

- **Find on Page:** `FindOnPageBar` inline with query field, match counter (`findTotal`), previous/next, close; uses WebView `setFindListener`/`findAllAsync`; `setFindOpen`, `onFindQuery`, `findNext(reverse)`.
- **Fullscreen video / anti-spoofing:** `FullscreenVideoOverlay` renders custom view with a subtle overlay pill — **"Swipe down or press Back to exit fullscreen"** — shown for ~3 s when a page enters fullscreen; swipe-down or Back exits via `exitFullscreen()`. Back dispatcher checks fullscreen before other navigation.
- **Picture-in-Picture:** fullscreen video overlay + PiP FAB / `enterPip()`; `supportsPictureInPicture`; `autoPip` (default true) enters PiP from `onUserLeaveHint` if active tab is playing media or fullscreen.
- **HTTP opt-in interstitial:** when HTTPS-first upgrades an explicit `http://` navigation, an interstitial (`httpFallbackPromptHost`) explains the page is not secure; **Open over HTTP** → `allowHttpForHost(host)` records one-time consent, clears pending fallback/last failed URL, and delegates the confirmed HTTP URL to the **external browser** via `ACTION_VIEW` (Cobweb never silently downgrades or loads cleartext itself); **Cancel** dismisses (`dismissHttpFallback`).
- **SSL error interstitial:** `onReceivedSslError` cancels and shows native blocking dialog (`sslErrorHost`); never calls `handler.proceed()`; `onSslErrorDismiss` closes.
- **Error page:** bundled `error.html` styled for light/dark, shows target URL and "Go back"; "Nothing was sent anywhere from this page."

### 4.12 Private mode

- **Memory-only tabs:** private tabs exist only in `BrowserViewModel.privateTabs`; never written to Room, history, thumbnails, favicons, backups, or suggestions. Purged on close, task/app destruction (`onAppClosing`), and startup (`recoverPrivateTabsFromDisk` deletes any legacy v1 private rows in Room; legacy private data is not revived).
- **Screenshot protection:** `FLAG_SECURE` is set on the window when active tab is private and `privateScreenshotProtection` is enabled (default true).
- **Isolation:** `PrivateSessionManager` uses an isolated WebView `Profiles`/`ProfileStore` when `WebViewFeature.MULTI_PROFILE` is supported; otherwise falls back to `LOAD_NO_CACHE`, `saveFormData=false`, `savePassword=false`, no DOM/database storage, third-party cookies blocked, and clears private cookies/cache on close/startup.
- **Persistence boundary:** for private tabs `refreshSiteState` supplies defaults (no Room site settings read/writes), hidden elements list is empty, cookies are not read; `setSiteSettings` skips Room and shared caches and applies transient CSS directly via `evaluateJavascript`; `updateCustomCss` shows "Custom CSS applied to this Private tab" / "cleared for this Private tab"; `clearSiteData`, Curtain confirm/undo/toggle/remove/clear refuse or no-op; `onFavicon` for normal tabs clears private host cache; WebView pool providers are host-keyed so private state never touches shared caches (`curtainCssCache`, `siteShieldCache`).
- **Suggestions:** local only; remote suggestions never sent from Private tabs even if `suggestionsEnabled=true`.
- **Home & appearance:** Home recent-history chips are hidden on Private tabs; Material You dynamic color is never applied to the Private palette (fixed deep plum + lavender).
- **Backup:** private tabs are explicitly excluded by export mappers and never included in folder sync.
- **Window styling:** entire palette switches to the deep-plum Private palette with lavender `#A78BFA` accent.

### 4.13 Backup v2, Import/Export & SAF Folder Sync

- **Format:** JSON (`LocalBackupManager.VERSION = 2`, `app: "Cobweb"`, `exportedAt`) containing:
  `spaces`, `tabs` (non-private only), `bookmarks`, `hiddenElements`, `siteSettings`, `pinnedTabs`, `preferences`.
- **Mappers (`BackupMappers`):** explicit JSON per entity (never data-class `toString`). Tabs force `isPrivate = false` on both export and import; private data can never be revived. Insane/blank IDs regenerate UUID; SiteSettings zoom clamped 50–200; preferences fallback to current base values when missing.
- **Preferences included:** `searchEngine` (now incl. `bing`), `customSearchTemplate`, `suggestionsEnabled`, `httpsFirst`, `shieldDefault`, `blockThirdPartyCookies`, `themeMode`, `darkenPages`, `pullToRefresh`, `tabViewMode`, `sleepingTimeoutMinutes`, `autoCloseDays`, `newTabBackdrop`, `privateScreenshotProtection`, `autoPip`, plus v1.2 `dynamicColor`, `reduceMotion`, `downloadLocation` (`"downloads"` default, invalid values fall back to `"downloads"` on import).
- **Export:** SAF `CreateDocument("application/json")` → `LocalBackupManager.write`.
- **Import:** SAF `OpenDocument()` → `read` → `applyBackupData` replaces/merges stored data under a transaction-like sequence, shows toast; invalid file → "Import failed" style toast.
- **Folder sync:** user picks a document tree (`OpenDocumentTree`, persistable read/write permission stored in `syncFolderUri`); writes `cobweb-backup.json` into that tree via `DocumentsContract` (finds existing child or creates one, `application/json`); "Sync now" (`syncToFolder`) stores `lastSyncAt` and shows toast; "Restore from folder" (`restoreFromSyncFolder`) reads `cobweb-backup.json` from the chosen tree. Entirely local; never uploads anywhere.
- **OS backup exclusions:** see §8.3 — backups/transfer exclude database, DataStore, thumbnails, favicons, offline pages, shield cache, shared prefs, WebView data, cache dirs.

### 4.14 Accessibility, tablet layout & gestures

- WCAG ≥ 4.5:1 colour contrast in all themes; `48.dp` minimum touch targets; TalkBack `contentDescription`s on icon-only controls, status/shield dot, tab badge, close buttons, Space dots, sleeping indicator, pause control, color swatches; semantic roles where applicable.
- Text uses `sp` and natural font scaling; rows use `heightIn(min=...)`; titles ellipsize; Reader offers explicit 85–150% scale + high contrast.
- Algorithmic darkening for web pages via WebKit when supported (`darkenPages`, only in dark mode); no JS injection.
- Split View on wide screens (**`≥ 600dp`** since v1.2) for two tabs side-by-side.
- **Dynamic color (v1.2):** opt-in Material You (`dynamicColor`) on API 31+, normal tabs only; `dynamicCobwebColors` maps tonal roles onto `CobwebColors` with `onAccentOverride` keeping accent-backed text at ≥4.5:1. Settings content caps at `720dp` and centers.
- **Reduced motion (v1.2):** in-app `reduceMotion` pref OR system `ANIMATOR_DURATION_SCALE == 0` sets `LocalReducedMotion`; pill height, Normal/Private toggle colors, tab swipe-close animations snap/skip, and Curtain preview delay is removed. Default motion remains 150–220 ms ease with subtle haptics, no bouncy effects.
- New TalkBack labels: engine badge ("Search engine: …"), Home Go, recent chips ("Open recent …"), permission rows expose title/subtitle/state; all new controls keep `≥48dp` targets.

---

## 5. Design System & UI/UX

**North Star:** *Nothing in the way.* The web page is the hero; chrome stays calm, sparse, and within thumb reach.

### 5.1 Colour tokens (`ui/theme/Color.kt`)

| Token | Light | Dark | Private |
| --- | --- | --- | --- |
| `canvas` | `#FAFAFB` | `#111113` | `#141219` |
| `surface` | `#FFFFFF` | `#1A1A1E` | `#1D1926` |
| `surfaceElevated` | `#F2F2F5` | `#232329` | `#262033` |
| `hairline` | `#E4E4E8` | `#2A2A32` | `#352D46` |
| `textPrimary` | `#141417` | `#F4F4F6` | `#F5F2FA` |
| `textSecondary` | `#63636B` | `#9E9EA8` | `#A99FBD` |
| `textMuted` | `#8E8E98` | `#6E6E78` | `#7A7090` |
| `accent` | `#18181B` | `#F4F4F6` | `#A78BFA` |
| `danger` | `#DC2626` | `#F87171` | `#F87171` |
| `success` | `#16A34A` | `#4ADE80` | `#4ADE80` |

- `onAccent` = dark text (`#141417`) on light accent in dark/private, white in light.
- Private theme is always dark (`isDark = true`), deep plum, lavender accent; never confusable with normal browsing.
- Space accents: Graphite `#52525B`, Indigo `#6366F1`, Cobalt `#2563EB`, Teal `#0D9488`, Sage `#16A34A`, Amber `#D97706`, Coral `#E11D48`, Plum `#7C3AED`.
- Composable colours come from `LocalCobwebColors` / `cobwebPalette`, never hard-coded hex.
- **Material You dynamic color (v1.2):** opt-in `dynamicColor` (API 31+, normal tabs only) derives `dynamicLightColorScheme`/`dynamicDarkColorScheme` and maps tonal roles through `dynamicCobwebColors(dark, scheme)` into `CobwebColors` (`onAccentOverride` preserves readable accent-backed text). Private tabs always use the fixed palette above.
- Reader themes: Light `#FAFAFB`, Sepia `#F4EFE6`, Dark `#141416`, high-contrast variants.

### 5.2 Typography (`CobwebText`, `Type.kt`)

System sans-serif (`FontFamily.SansSerif`); Reader uses serif/sans choice (`FontFamily.Serif` available).

| Role | Size / Line height | Weight | Tracking | Usage |
| --- | --- | --- | --- | --- |
| `displayTitle` | `24sp / 30sp` | SemiBold 600 | `-0.4sp` | Settings, Library, Spaces headers |
| `pageTitle` | `16sp / 22sp` | Medium 500 | `-0.2sp` | Sheet/site titles, Reader header |
| `omniboxDomain` | `15sp / 20sp` | Medium 500 | `-0.1sp` | Idle pill domain |
| `rowTitle` | `15sp / 20sp` | Normal 400 | `0` | Tabs, bookmarks, settings rows |
| `rowSubtitle` | `12sp / 16sp` | Normal 400 | `0` | URLs, timestamps, helper text |
| `sectionLabel` | `11sp / 14sp` | SemiBold 600 | `+0.6sp` | Uppercase group headers |
| `badgeCount` | `11sp / 12sp` | SemiBold 600 | `0` | Tab badge, counters/chips |

Material 3 `Typography` maps titleLarge/pageTitle, titleMedium/rowTitle, bodyLarge/bodyMedium/rowTitle, bodySmall/rowSubtitle, labelSmall/sectionLabel.

### 5.3 Spacing, shape, elevation, motion

- Spacing grid `4.dp`/`8.dp`; screen horizontal padding `16.dp`; section gap `24.dp`; grid gap `12.dp`; rows `12.dp` vertical / `16.dp` horizontal padding.
- Minimum touch target **48.dp × 48.dp** everywhere.
- Radii: pill full capsule (`PillShape 28.dp`), bottom sheets `24.dp` top corners, cards/grouped containers `16.dp` (`CardShape`), tiles/favicons/badges `12.dp` (`TileShape`), chips/segmented controls `10.dp` (`ChipShape`); Material `CobwebShapes`: extraSmall 10, small 12, medium 16, large 20, extraLarge 24.
- Elevation: flat `surface` with `1.dp hairline` borders; frosted translucent pill (`surface.copy(alpha ≈ 0.88f)`) with opaque fallback.
- Motion: `150–220 ms` ease (`FastOutSlowIn`-style/tween); no bouncy animations; short haptics on tab swipe handoff, Curtain confirm, long-press, close undo.
- **Reduced motion (v1.2):** `LocalReducedMotion` (pref `reduceMotion` OR system `animator_duration_scale == 0`) switches pill height, Normal/Private toggle colors, tab swipe-close animations to `snap()` and removes the Curtain preview delay.

### 5.4 Screen-by-screen UI summary

- **BrowserScreen:** full-bleed `WebView` (via `WebViewHost`, re-keyed by `rendererEpoch`) behind transparent bars; overlays in order: ReaderOverlay (if active), fullscreen video overlay, Link Peek sheet, modal sheets, omnibox/pill, New Tab, Find bar, Curtain picker/undo, interstitials, toast.
- **BottomOmniboxPill:** see §4.3.
- **NewTabScreen:** Home omnibox (engine badge + Go), recent chips (normal tabs only), responsive pinned grid (4/6 cols, max 12) — see §4.4.
- **TabSwitcherSheet:** see §4.5.
- **SiteCardSheet / CurtainRulesSheet:** see §4.6–4.7.
- **LibraryContainer:** see §4.9.
- **ReaderOverlay:** see §4.8.
- **SettingsScreen:** centered content (max `720.dp`) with 7 grouped sections in a scrollable sheet (`LazyColumn`, 560 dp height, keyed `contentType` items): Search & omnibox, Privacy & security, Appearance & accessibility, Tabs & browsing, Downloads & offline, Data, backup & restore, About — see §6. Includes confirmation dialog for **Reset settings to defaults**.
- **SpacesSheet:** see §4.5.
- **Overlays:** Fullscreen warning pill (`"Swipe down or press Back to exit fullscreen"`), HTTP opt-in interstitial (Open over HTTP / Cancel), SSL blocking interstitial, Link Peek (`Open in Tab` / `Close`), Curtain bar + Undo snackbar, toasts.

---

## 6. Every Option, Setting & Default Value

### 6.1 Settings screen (all user-facing options)

**1. Search & omnibox**
| Setting | Options | Default |
| --- | --- | --- |
| Search engine | DuckDuckGo, Google, Brave Search, **Bing**, Kagi, Custom | DuckDuckGo |
| Custom search URL | text field; must be HTTPS and contain `%s` (shown when engine = Custom) | empty |
| Search suggestions | on/off ("Off by default · never sent from Private tabs") | off (`false`) |
| Address bar commands | info row listing `/private · /reader · /hide · /history · /bookmarks · /downloads · /settings · /clear` | — |

**2. Privacy & security**
| Setting | Options | Default |
| --- | --- | --- |
| Shield (ads & trackers) | global default on/off ("On by default · configurable per site") | on (`true`) |
| Block third-party cookies | on/off ("Cookies for unrelated domains are blocked") | on (`true`) |
| Update Shield filter list | action; shows "Last updated <date> · HTTPS" or "Uses bundled list until updated · HTTPS" | manual action |
| Filter list URL | HTTPS-only text field, default `https://raw.githubusercontent.com/Mohammedsayeed-builder/Cobweb/main/app/src/main/assets/shield/blocklist_domains.txt` | DefaultShieldUrl |
| Private tab screenshot protection | on/off ("Hide recents preview while a private tab is active") | on (`true`) |
| Private browsing | info row: "Memory-only tabs · never saved to history, favicons, thumbnails or backups" | — |
| HTTPS-first | info row: "Always on · HTTP pages ask before leaving Cobweb" | `true` |
| **App permissions (v1.2)** | opens permissions list (Camera, Microphone, Location; OS grant state, Allow, Open system settings; app-wide disclosure) | OS-denied until granted |
| Clear browsing history | destructive action (`clearHistory()`) | — |
| Clear private session data | destructive action (`clearPrivateData()`) | — |

**3. Appearance & accessibility**
| Setting | Options | Default |
| --- | --- | --- |
| Theme | System (`system`), Light (`light`), Dark (`dark`) | System |
| **Dynamic color (Material You) (v1.2)** | on/off ("Match wallpaper colors · normal tabs only"); row shown only on Android 12+ | off (`false`) |
| **Reduce motion (v1.2)** | on/off ("Minimize transitions and delays") | off (`false`) |
| Darken light pages | on/off ("Algorithmic darkening in dark mode") | off (`false`) |
| New tab backdrop | `Solid` (`solid`), `Gradient` (`gradient`), `Mural` (`mural`) | `solid` |

**4. Tabs & browsing**
| Setting | Options | Default |
| --- | --- | --- |
| Sleeping tab timeout | 5 min (`5`), 15 min (`15`), 30 min (`30`), 60 min (`60`), Never (`0`) | 30 min |
| Archive idle tabs after | Never (`0`), 1 day (`1`), 7 days (`7`), 30 days (`30`) | 7 days |
| Archived Tabs | info "Kept in History for 30 days instead of being closed" | — |
| Tab switcher style | Grid (`grid`), Compact List (`list`) | Grid |
| Manage Spaces | action → opens `SpacesSheet` | — |
| Pull to refresh | on/off ("Only at the very top of a page") | on (`true`) |
| Auto picture-in-picture | on/off ("When leaving a tab or app with video playing") | on (`true`) |

**5. Downloads & offline (v1.2)**
| Setting | Options | Default |
| --- | --- | --- |
| **Download location (v1.2)** | **Downloads/Cobweb** (`downloads`, public Downloads via DownloadManager) or **App storage** (`app`, app external files Download dir) | `downloads` |
| Open downloads | opens Downloads sheet (progress, pause, retry, open finished files) | — |
| Saved pages | info "Save a page offline from the menu · kept locally on this device" | — |

**6. Data, backup & restore**
| Setting | Behaviour |
| --- | --- |
| Export backup | Opens SAF `CreateDocument("application/json")`; exports v2 JSON (spaces, non-private tabs, bookmarks, hidden elements, site settings, pinned tabs, prefs incl. dynamicColor/reduceMotion/downloadLocation) |
| Import backup | Opens SAF `OpenDocument`; imports v2 JSON; never includes private tabs/history; invalid file fails gracefully; invalid `downloadLocation` falls back to `downloads` |
| Folder sync | Chooses SAF document tree (persists URI); subtitle shows folder label `LocalBackupManager.syncFolderLabel(...)` |
| Sync now | Writes `cobweb-backup.json` into sync folder; shows last sync date/time |
| Restore from folder | Reads `cobweb-backup.json` from the chosen sync folder and applies it |
| **Reset settings to defaults (v1.2)** | Confirmation dialog ("Reset" danger / "Cancel"); resets browsing preferences via `PreferencesDefaults.reset` while preserving active Space id, sync folder URI, last sync time and Shield cache metadata — Spaces, tabs, bookmarks and history are untouched |

**7. About**
- Logo, "Cobweb 🕸️", "Version ${BuildConfig.VERSION_NAME} · Native Android WebView" (now 1.2.0).
- "Local-first by design" — "No analytics, no telemetry, no accounts. Data stays on this device unless you export it."
- "Open source" — "MIT License · Includes Readability.js (Apache 2.0) and ideas adapted from Search (MIT)."

### 6.2 Per-site / per-tab options

- **Per-host (`SiteSettingsEntity`):** `shieldEnabled` (default true), `desktopMode` (default false), `jsEnabled` (default true), `zoomPercent` (default 100, range 50–200 step 10), `customCss` (nullable, sanitized).
- **Per-host hidden elements (`HiddenElementEntity`):** `cssSelector`, `enabled` (default true), `createdAt`.
- **Per-tab (`TabEntity`):** `isPinned`, `folder` (≤3 levels), `keepAwake`, `scrollY`, `thumbnailPath`, `faviconPath`, `groupId`, `sortOrder`, `lastAccessedAt`, `webStatePath`; `isPrivate` is always false for persisted tabs.
- **Bookmarks:** `folder` path optional, ≤3 levels.
- **Spaces:** `name`, `colorHex` from the 8 Space accents, `iconKey`, `sortOrder`.
- **Reader:** theme (Light/Sepia/Dark), high contrast, serif/sans, scale 85–150%.
- **Curtain:** custom CSS max 20,000 chars; selector rules enabled/disabled individually.

### 6.3 Preference keys in DataStore (`cobweb_preferences.preferences_pb`)

| Key | Type | Default |
| --- | --- | --- |
| `search_engine` | string | `duckduckgo` |
| `custom_search_template` | string | `""` |
| `suggestions_enabled` | bool | `false` |
| `https_first` | bool | `true` |
| `shield_default` | bool | `true` |
| `block_third_party_cookies` | bool | `true` |
| `theme_mode` | string | `system` |
| `darken_pages` | bool | `false` |
| `dynamic_color` (v1.2) | bool | `false` |
| `reduce_motion` (v1.2) | bool | `false` |
| `download_location` (v1.2) | string (`downloads` \| `app`) | `downloads` |
| `pull_to_refresh` | bool | `true` |
| `tab_view_mode` | string | `grid` |
| `sleeping_timeout_minutes` | int | `30` |
| `auto_close_days` | int | `7` |
| `new_tab_backdrop` | string | `solid` |
| `private_screenshot_protection` | bool | `true` |
| `auto_pip` | bool | `true` |
| `active_space_id` | string | `personal` |
| `sync_folder_uri` | string | `""` |
| `last_sync_at` | long | `0` |
| `shield_last_updated` | long | `0` |
| `shield_filter_url` | string | `DEFAULT_SHIELD_URL` (raw GitHub HTTPS blocklist URL) |

---

## 7. Data Model, Storage & Permissions

### 7.1 Room v2 schema (`cobweb.db`)

| Entity / table | Fields |
| --- | --- |
| `SpaceEntity` (`spaces`) | `id` PK, `name`, `colorHex`, `iconKey`, `sortOrder` |
| `TabEntity` (`tabs`, indices `spaceId`, `isPrivate`, `isPinned`) | `id` PK, `spaceId`, `groupId?`, `folder?`, `url`, `title`, `faviconPath?`, `thumbnailPath?`, `isPinned`, `isPrivate`, `keepAwake`, `scrollY`, `lastAccessedAt`, `sortOrder`, `webStatePath?` |
| `HistoryEntity` (`history`, indices `visitedAt`, `url`) | `id` auto PK, `url`, `title`, `visitedAt` |
| `BookmarkEntity` (`bookmarks`, index `url`) | `id` PK, `url`, `title`, `folder?`, `createdAt` |
| `SiteSettingsEntity` (`site_settings`) | `host` PK, `shieldEnabled=true`, `desktopMode=false`, `jsEnabled=true`, `zoomPercent=100`, `customCss?` |
| `HiddenElementEntity` (`hidden_elements`, index `host`) | `id` auto PK, `host`, `cssSelector`, `createdAt`, `enabled=true` |
| `ArchivedTabEntity` (`archived_tabs`, index `archivedAt`) | `id` PK, `spaceId`, `url`, `title`, `thumbnailPath?`, `archivedAt` |
| `OfflinePageEntity` (`offline_pages`) | `id` PK, `url`, `title`, `savedAt` |

**Database version = 2** (`CobwebDatabase`, `.addMigrations(MIGRATION_1_2)` only; `fallbackToDestructiveMigration()` removed). `MIGRATION_1_2` SQL:

```sql
ALTER TABLE `tabs` ADD COLUMN `folder` TEXT;
ALTER TABLE `hidden_elements` ADD COLUMN `enabled` INTEGER NOT NULL DEFAULT 1;
CREATE TABLE IF NOT EXISTS `archived_tabs` (
    `id` TEXT NOT NULL, `spaceId` TEXT NOT NULL, `url` TEXT NOT NULL,
    `title` TEXT NOT NULL, `thumbnailPath` TEXT, `archivedAt` INTEGER NOT NULL,
    PRIMARY KEY(`id`)
);
CREATE INDEX IF NOT EXISTS `index_archived_tabs_archivedAt` ON `archived_tabs` (`archivedAt`);
CREATE TABLE IF NOT EXISTS `offline_pages` (
    `id` TEXT NOT NULL, `url` TEXT NOT NULL, `title` TEXT NOT NULL,
    `savedAt` INTEGER NOT NULL, PRIMARY KEY(`id`)
);
```

DAOs cover all entities (Flows for reactive lists, suspend inserts/queries/deletes, clear operations). Private tabs/history never enter Room. `webStatePath` is reserved for saved WebView state; `groupId` is nullable tab grouping metadata.

### 7.2 App-private files

| Data | Location |
| --- | --- |
| Database | `filesDir/databases/cobweb.db` (+ `-wal`, `-shm`) |
| DataStore prefs | `filesDir/datastore/cobweb_preferences.preferences_pb` |
| Tab thumbnails | `filesDir/thumbnails/<tabId>.jpg` (540 px wide max, JPEG 70) |
| Favicons | `filesDir/favicons/` |
| Offline HTML snapshots | `filesDir/offline/<id>.html` (max 4 MB text) |
| Shield list cache | `filesDir/shield/blocklist.txt` (max 8 MB; bundled fallback `assets/shield/blocklist_domains.txt`) |
| Shared files / caches | `filesDir/shared/`; `cache/thumbnails/` (FileProvider paths) |
| DownloadManager files | system Downloads (`Download/`, `Download/Cobweb/` external paths; requests via DownloadManager) |
| WebView data | standard app `app_webview/` (excluded from OS backup/transfer) |

### 7.3 Manifest, permissions & components

- Permissions declared: `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, `RECORD_AUDIO`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `POST_NOTIFICATIONS`.
  - Optional features: `android.hardware.camera` (`required=false`), `android.hardware.microphone` (`required=false`). Camera/mic/location declarations support sites that request those capabilities; `POST_NOTIFICATIONS` is only requested when a download starts.
- Application attributes: `allowBackup="true"` with `fullBackupContent="@xml/backup_rules"`, `dataExtractionRules="@xml/data_extraction_rules"`, `usesCleartextTraffic="false"`, `networkSecurityConfig="@xml/network_security_config"`, `supportsPictureInPicture="true"`, icon/roundIcon launcher.
- Activity `.MainActivity`: exported, `singleTask`, `configChanges` (screenSize, smallestScreenSize, screenLayout, orientation, keyboardHidden, uiMode), `supportsPictureInPicture`, `windowSoftInputMode="adjustResize"`.
  - Intent filters: MAIN/LAUNCHER; VIEW for `http` / `https`; SEND `text/plain`.
- Provider: `androidx.core.content.FileProvider` authority `${applicationId}.fileprovider` (`com.cobweb.browser.fileprovider`), `exported=false`, `grantUriPermissions=true`, `file_paths.xml`:
  - `files/shared/`, `files/offline/`, `cache/thumbnails/`, external `Download/`, external `Download/Cobweb/`.

### 7.4 Backup JSON v2 shape

```json
{
  "app": "Cobweb",
  "version": 2,
  "exportedAt": 1760000000000,
  "spaces": [{ "id": "...", "name": "Personal", "colorHex": "#52525B", "iconKey": "...", "sortOrder": 0 }],
  "tabs": [{ "id": "...", "spaceId": "...", "groupId": null, "folder": null, "url": "https://...", "title": "...", "faviconPath": null, "thumbnailPath": null, "isPinned": false, "isPrivate": false, "keepAwake": false, "scrollY": 0, "lastAccessedAt": 0, "sortOrder": 0, "webStatePath": null }],
  "bookmarks": [{ "id": "...", "url": "https://...", "title": "...", "folder": "Work/Docs", "createdAt": 0 }],
  "hiddenElements": [{ "host": "example.com", "cssSelector": "#ad", "createdAt": 0, "enabled": true }],
  "siteSettings": [{ "host": "example.com", "shieldEnabled": true, "desktopMode": false, "jsEnabled": true, "zoomPercent": 100, "customCss": null }],
  "pinnedTabs": [],
  "preferences": {
    "searchEngine": "duckduckgo", "customSearchTemplate": "", "suggestionsEnabled": false,
    "httpsFirst": true, "shieldDefault": true, "blockThirdPartyCookies": true,
    "themeMode": "system", "darkenPages": false, "dynamicColor": false, "reduceMotion": false,
    "downloadLocation": "downloads", "pullToRefresh": true,
    "tabViewMode": "grid", "sleepingTimeoutMinutes": 30, "autoCloseDays": 7,
    "newTabBackdrop": "solid", "privateScreenshotProtection": true, "autoPip": true
  }
}
```

Private tabs are never exported and `isPrivate` is forced `false` on import. Optional folder sync writes this same JSON as `cobweb-backup.json` in a user-chosen SAF document tree.

---

## 8. Security, Privacy & Known Limitations

### 8.1 Cleartext & transport policy

- `AndroidManifest.xml`: `android:usesCleartextTraffic="false"` + `android:networkSecurityConfig="@xml/network_security_config"`.
- `network_security_config.xml`: base config `cleartextTrafficPermitted="false"` with system trust anchors; only `localhost` and `127.0.0.1` exempt for development.
- HTTP-first navigation interstitial: explicit user opt-in; confirmation delegates to external browser via `ACTION_VIEW` (never loads cleartext in Cobweb). `allowHttpForHost` also clears pending fallback and last failed URL for that tab.
- SSL errors always cancel and show native blocking interstitial; `handler.proceed()` is never called.
- External schemes handled via safe allowlist (`tel`, `mailto`, `sms`, `geo`, `market`, `intent`) using `Intent.parseUri` with exceptions caught; unsafe schemes (`javascript:`, `data:`, `file:`, `content:`, `blob:`, `about:`, `vbscript:`) rejected by URL classifier.

### 8.2 WebView hardening (`WebViewPool`, `BrowserWebViewClient`, `BrowserChromeClient`)

- `allowFileAccess = false`, `allowContentAccess = false`, `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`, `mixedContentMode = MIXED_CONTENT_NEVER_ALLOW`, `safeBrowsingEnabled = true`, `javaScriptCanOpenWindowsAutomatically = false`, `databaseEnabled`/`saveFormData` conservative, `javaScriptEnabled` per-site (`siteSettings.jsEnabled`), `textZoom` per-site zoom, desktop UA when `desktopMode`.
- Internal pages (`error.html`, `/offline/<id>.html`, `assets/js/*`) served through `WebViewAssetLoader` at `https://appassets.androidplatform.net` (no `file://` access).
- Curtain document-start script loaded/injected while active; one handler at a time; SVG/cross-origin isolated message listener via WebKit.
- WebView pool receives host-keyed provider lambdas to avoid stale per-host state.

### 8.3 OS backup & device transfer exclusions

- `res/xml/backup_rules.xml` (`fullBackupContent`, API 28–30): excludes `cobweb.db`, `cobweb.db-wal`, `cobweb.db-shm`, DataStore prefs file and `datastore/`, `thumbnails/`, `favicons/`, `offline/`, `shield/`, all `sharedpref`, `app_webview/`, `cache/`, `code_cache/`.
- `res/xml/data_extraction_rules.xml` (API 31+): both `<cloud-backup>` and `<device-transfer>` exclude DB + WAL/SHM, `datastore/`, `thumbnails/`, `favicons/`, `offline/`, `shield/`, `sharedpref`, `app_webview/`.

### 8.4 Privacy guarantees summary

| Data | Storage | Leaves device? |
| --- | --- | --- |
| History, bookmarks, Spaces, non-private tabs, hidden elements, offline metadata, site settings | App-private Room SQLite v2 | Never |
| Private tabs & private session state | ViewModel memory only | Never |
| Preferences, sync folder URI, shield update timestamps | App-private DataStore | Never except user-exported backup |
| Offline snapshots, thumbnails, favicons | App-private `filesDir` | Never (excluded from OS backup) |
| Shield blocklist cache | App-private file + bundled fallback | Refreshed over HTTPS only on command or weekly Wi-Fi |
| Cookies/site data | Android System WebView store (private isolated/no-cache where supported) | Only to owning site |
| Passwords/passkeys | Android Credential Manager / OS Autofill | Never stored by Cobweb |
| Website permissions (camera, mic, location) | Android OS app-level runtime grant; pending WebView requests held in memory only; unsupported resources denied | Never |
| Search suggestions | Off by default; never from Private tabs (DuckDuckGo, Google, Brave, Bing, custom; Kagi has none) | Only to selected engine if user enables |
| Analytics / telemetry / crash reporting | Not collected | Never |
| OS cloud backup/transfer | Excluded by rules | Never |

### 8.5 Known limitations & implementation caveats

- **HTTP opt-in delegates externally:** because platform cleartext is off, confirming HTTP opens the external browser instead of rendering in Cobweb.
- **WebView cookie store scope:** Android System WebView's cookie store is process-wide on builds without `MULTI_PROFILE`; Cobweb requests an isolated profile for Private tabs when supported, otherwise falls back to non-persistent/no-cache settings and memory-only private tabs. Settings/About info can reflect WebView profile support via `supportsMultiProfile()`.
- **Cookie Clear chip wiring:** in `SiteCardSheet.kt`, the "Clear site" chip currently calls `refreshSiteCookies()` on normal tap and `clearSiteData()` on long-press. Keep this in mind when testing or adjusting the UX.
- **Runtime verification:** build environment had no Android emulator or physical device. Verification for v1.2.0 is JVM unit tests (38/38), debug/release assembly, R8/resource shrinking, manifest inspection, APK signature verification, bundled-asset checks, and static code review. Device-level runtime testing (async `startUpWebView`, renderer-death recovery, `onTrimMemory` cache trimming, runtime web permission prompts, dynamic color, reduced motion, WebView behavior, PiP, SAF, downloads, notifications, split view, profile support) remains the next validation step.
- **Website permissions are app-wide:** Android runtime permissions cannot be scoped per website by this flow. Cobweb requests camera/mic/location only when a site asks and grants only OS-granted resources; the UI discloses the app-wide scope and links to system settings. Pending WebView requests are held in `BrowserChromeClient` and delivered app-wide via `WebViewPool.deliverPermissionResult`.
- **Renderer recovery & trim limits:** `onRenderProcessGone` returns true and re-keys the WebView host to reload the tab URL; unsaved form input in the crashed tab is lost. Memory trim clears WebView caches at real pressure levels only (`TRIM_MEMORY_UI_HIDDEN` ignored); effects require hardware verification.
- **Batch tab close:** `closeTabs(ids)` keeps a single undo entry for the last batch (not one per tab) and refreshes the newly active tab.
- **Deferred / skipped:** Baseline Profile module (`androidx.baselineprofile` not in the offline dependency cache), PDF preview, Read Later, page translation, voice input, optional Safe Browsing.
- **R8 full mode:** disabled (`android.enableR8.fullMode=false`) on this host; minification and resource shrinking remain enabled.
- **Signing keystore:** not committed; kept outside repository. Future releases must reuse the same keystore to install as an update over v1.2.0/v1.1.0/v1.0.0.

---

## 9. Build, Tests, Signing, Release & Verification

### 9.1 Commands

```bash
# Unit tests (JVM)
./gradlew testDebugUnitTest --offline --no-daemon --console=plain

# Debug build + tests
./gradlew testDebugUnitTest assembleDebug --offline --no-daemon --console=plain
# → app/build/outputs/apk/debug/app-debug.apk

# Signed release build (R8 minified + resource shrunk)
export COBWEB_KEYSTORE=/absolute/path/to/cobweb-release.keystore
export COBWEB_KEYSTORE_PASSWORD=...
export COBWEB_KEY_ALIAS=cobweb
export COBWEB_KEY_PASSWORD=...
./gradlew assembleRelease \
  -x lintVitalRelease -x lintVitalReportRelease -x lintVitalAnalyzeRelease \
  --offline --no-daemon --console=plain
# → app/build/outputs/apk/release/app-release.apk
```

Requires JDK 17+ and Android SDK Platform 35 / build-tools 35.0.0.

### 9.2 Test suite (38 tests, 10 classes, all passing for v1.2.0)

| Test class | Tests | Coverage |
| --- | ---: | --- |
| `UrlClassifierTest` | 6 | HTTPS upgrade, search detection, host/domain normalization, unsafe schemes, safe external schemes, **Bing engine/template/classify** |
| `UrlSanitizerTest` | 5 | Tracking-param stripping, non-HTTP passthrough, redirector unwrapping, unsafe targets/loops, case-insensitive tracking keys |
| `OmniboxCommandsTest` | 4 | All `/` commands, unknown commands, shortcut expansion, command suggestions |
| `ShieldEngineTest` | 4 | Exact/parent-suffix matches, main-frame/disabled-site protection, hot-swapping blocklist, parsing hosts/adblock lines |
| `CurtainManagerTest` | 4 | Safe selectors, injection rejection, custom CSS sanitization/disabled rules, JS escaping + CSS building |
| `BackupManagerTest` | 3 | v2 JSON round-trip (incl. new v1.2 prefs), mapper never revives private state, preference fallback when missing/invalid download location |
| `SearchSuggestClientTest` | 4 | Plain words sendable; URLs/paths/emails/secrets never sent; OpenSearch JSON parsing; **Bing suggest endpoint/parse** |
| `FolderPathTest` | 2 | Separators/whitespace normalization; depth cap at 3 + invalid segment sanitization |
| `PreferencesDefaultsTest` (v1.2) | 2 | Reset restores default browsing prefs; preserves Space, sync folder, sync time and Shield metadata |
| `WebPermissionPolicyTest` (v1.2) | 4 | Resource-to-permission mapping, grant only OS-granted resources, deny unsupported resources, geolocation/camera/mic cases |

### 9.3 v1.2.0 build & release results (2026-12-26 UTC)

- **Debug build:** `BUILD SUCCESSFUL in 4m 7s` — 45 tasks (11 executed, 34 up-to-date, fresh `compileDebugKotlin`); `app-debug.apk`, **58,074,027 bytes**, 143 entries, SHA-256 `d6079addac34b8ef361a3484668ca7127a74922e21d252eb381da051bc5e504f`. Warnings only: deprecated WebView APIs/`Icons.Filled` auto-mirror suggestions, one always-true-condition note at `BrowserScreen.kt:116`.
- **Release build:** `BUILD SUCCESSFUL in 1m 58s` — 48 tasks (5 executed, 43 up-to-date) on the resumed run after a host-session restart (compilation + R8 had completed before the interruption); `app-release.apk`, **5,476,978 bytes (5.22 MiB / 5.48 MB)**, 132 entries, SHA-256 `b7166b930a5dbc3986a89a9cf1ba60d74cbf1969247d9101c04c9818383cbe7e`. R8 minify + resource shrink enabled; `android.enableR8.fullMode=false` retained for host limits; release-lint tasks skipped on this host.
- **Badging:** `package: name='com.cobweb.browser' versionCode='3' versionName='1.2.0'`; `minSdkVersion:'28'`; `targetSdkVersion:'35'`; `compileSdkVersion='35'`; `application-label:'Cobweb'`; launchable activity `com.cobweb.browser.MainActivity`.
- **Merged manifest checks:** cleartext false, network security config, backup rules, data extraction rules, `allowBackup="true"`, POST_NOTIFICATIONS plus existing optional CAMERA/RECORD_AUDIO/FINE+COARSE_LOCATION declarations (no new manifest permissions in v1.2.0), camera/microphone features `required="false"`, `FileProvider` authority `com.cobweb.browser.fileprovider` (`exported="false"`, `grantUriPermissions="true"`), AndroidX startup/ProfileInstaller initializers and internal signature permission.
- **APK assets verified:** `assets/error.html`, `assets/js/curtain_apply.js`, `assets/js/curtain_picker.js`, `assets/js/page_bridge.js`, `assets/js/readability.js`, `assets/shield/blocklist_domains.txt`, compiled drawable resource `drawable/ic_stat_cobweb` (`0x7f040009`). Library-shipped `assets/dexopt/baseline.prof`/`.profm` come from AndroidX dependencies; no Baseline Profile module/plugin/new dependency was added.
- **Signing (`apksigner verify --verbose --print-certs`):**
  - Verified: **true**; APK Signature Scheme v2 (v1/v3/v4 not used); single signer.
  - DN: `CN=Cobweb Browser, OU=Cobweb, O=Cobweb, L=Hyderabad, ST=Telangana, C=IN`
  - Key: RSA 4096-bit.
  - Certificate SHA-256: `e087f75099194e865867364bd68ed7f2e840a660c83364d6a268e3dbdc183525` (same as v1.0.0/v1.1.0)
  - Certificate SHA-1: `2f222d2dd70ec561d91b3c5f6a4871fbd7f1dbf4`
  - Public key SHA-256: `8c3fe185f24d9d4124dad4b228597fbb1c7c1dcedfa1a9b31b5b605eaea91571`.
- **Unit tests:** **38/38 passing** across 10 classes (0 failures/errors/skipped); see §9.2.

### 9.3a v1.1.0 build & release results (2026-12-25 UTC) — previous release

- **Debug build:** `BUILD SUCCESSFUL in 1h 9m 11s` (after compile fix) — `app-debug.apk`, **57,893,799 bytes**, SHA-256 `cab54df55ad50f3be704d5cfae530e8dbf0f83f629f8e8ab139ae8e854b8f83d`.
- **Release build:** `BUILD SUCCESSFUL in 37m 29s` — 48 tasks (27 executed, 1 from cache, 20 up-to-date); `app-release.apk`, **5,362,286 bytes (5.36 MB)**, SHA-256 `9b8b9edca7501cea6a4aee135bbfece4b2da6fe2a7f5b084707d8369d5c5e1b4`.
- **Badging:** `package: name='com.cobweb.browser' versionCode='2' versionName='1.1.0'`; `minSdkVersion:'28'`; `targetSdkVersion:'35'`; `application-label:'Cobweb'`; launchable activity `com.cobweb.browser.MainActivity`.
- **Merged manifest checks:** cleartext false, network security config, backup rules, data extraction rules, POST_NOTIFICATIONS, FileProvider present.
- **APK assets verified:** `assets/error.html`, `assets/js/curtain_apply.js`, `assets/js/curtain_picker.js`, `assets/js/page_bridge.js`, `assets/js/readability.js`, `assets/shield/blocklist_domains.txt`, compiled drawable resource `drawable/ic_stat_cobweb` (0x7f040009). 132 zip entries.
- **Signing (`apksigner verify --verbose --print-certs`):**
  - Verified: **true**; APK Signature Scheme v2; single signer.
  - DN: `CN=Cobweb Browser, OU=Cobweb, O=Cobweb, L=Hyderabad, ST=Telangana, C=IN`
  - Key: RSA 4096-bit.
  - Certificate SHA-256: `e087f75099194e865867364bd68ed7f2e840a660c83364d6a268e3dbdc183525` (same as v1.0.0)
  - Certificate SHA-1: `2f222d2dd70ec561d91b3c5f6a4871fbd7f1dbf4`
  - Public key SHA-256: `8c3fe185f24d9d4124dad4b228597fbb1c7c1dcedfa1a9b31b5b605eaea91571`.
- **Compiler warnings** were deprecations only (WebView deprecated setters, `Icons.Filled.ArrowBack/MenuBook/List` auto-mirrored suggestions, `BrowserScreen` condition warning); no errors.

### 9.4 Release assets (GitHub)

Current release v1.2.0: <https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.2.0> (release id `497970209`, target commit `882b139fa607724fac6b2c99c952a0ff22e1a84b`).

| Asset | Size | SHA-256 / download |
| --- | ---: | --- |
| `cobweb-v1.2.0-release.apk` | 5,476,978 B | `b7166b930a5dbc3986a89a9cf1ba60d74cbf1969247d9101c04c9818383cbe7e` · <https://github.com/Mohammedsayeed-builder/Cobweb/releases/download/v1.2.0/cobweb-v1.2.0-release.apk> |
| `cobweb-v1.2.0-debug.apk` | 58,074,027 B | `d6079addac34b8ef361a3484668ca7127a74922e21d252eb381da051bc5e504f` · <https://github.com/Mohammedsayeed-builder/Cobweb/releases/download/v1.2.0/cobweb-v1.2.0-debug.apk> |
| `cobweb-v1.2.0-test-results.zip` | 21,725 B | `6adac9c3f5d558033aa5d6e3244e47e538177854d81015558db2a67745fbaf32` · <https://github.com/Mohammedsayeed-builder/Cobweb/releases/download/v1.2.0/cobweb-v1.2.0-test-results.zip> |
| `cobweb-v1.2.0-docs.zip` | 131,811 B | `cd729e5a96e842019a8d935b3973f9f3ee748a8433b0deeb22a27d04b05744d7` · <https://github.com/Mohammedsayeed-builder/Cobweb/releases/download/v1.2.0/cobweb-v1.2.0-docs.zip> |
| `SHA256SUMS.txt` | 368 B | `3bd28ee570aadf2137c8339ca7193b8eee733689da4a6aaf0f6e5100f3f34652` · <https://github.com/Mohammedsayeed-builder/Cobweb/releases/download/v1.2.0/SHA256SUMS.txt> |

Previous release v1.1.0: <https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.1.0> (release id `497331551`, target commit `580557c4c23a4ebc71479106711cdcc50745a46c`).

| Asset | Size | SHA-256 / download |
| --- | ---: | --- |
| `cobweb-v1.1.0-release.apk` | 5,362,286 B | `9b8b9edca7501cea6a4aee135bbfece4b2da6fe2a7f5b084707d8369d5c5e1b4` · <https://github.com/Mohammedsayeed-builder/Cobweb/releases/download/v1.1.0/cobweb-v1.1.0-release.apk> |
| `cobweb-v1.1.0-debug.apk` | 57,893,799 B | `cab54df55ad50f3be704d5cfae530e8dbf0f83f629f8e8ab139ae8e854b8f83d` · <https://github.com/Mohammedsayeed-builder/Cobweb/releases/download/v1.1.0/cobweb-v1.1.0-debug.apk> |
| `cobweb-v1.1.0-test-results.zip` | 20,400 B | `016d534e6613790c336aae202a1f11aecc968dc03e94eb09f4fb898740928ef1` · <https://github.com/Mohammedsayeed-builder/Cobweb/releases/download/v1.1.0/cobweb-v1.1.0-test-results.zip> |
| `cobweb-v1.1.0-docs.zip` | 77,935 B | `c3c97a2a1eb00dfa4406d4e513f5ee66783838e5b95caebce0fb72779536d7de` · <https://github.com/Mohammedsayeed-builder/Cobweb/releases/download/v1.1.0/cobweb-v1.1.0-docs.zip> |
| `SHA256SUMS.txt` | 368 B | <https://github.com/Mohammedsayeed-builder/Cobweb/releases/download/v1.1.0/SHA256SUMS.txt> |

v1.0.0 release (baseline, versionCode 1, release id `495744207`, APK 5,168,020 bytes, SHA-256 `81b517f12d59724fe808650d3a89df1e6029d1094994fbd1dc060ea6adaf5f2e`): <https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.0.0>. Commits: `fb64206` initial implementation, `32008e4` v1.0.0 fixes/docs/release, `580557c` v1.1.0 upgrade, `882b139` v1.2.0 upgrade.

### 9.5 Verification limits (honest status)

No Android emulator or physical device was available during development. Verified for v1.2.0: JVM tests (38/38), debug/release Gradle assembly, R8 + resource shrinking, merged manifest inspection, APK v2 signature verification, bundled asset/resource checks, Room schema v2 unchanged, privacy-boundary static review. **Not yet runtime-verified on hardware:** async `startUpWebView` startup, renderer-death recovery, memory-trim cache/favicon pruning, runtime web permission prompts (camera/mic/location), Material You dynamic color, reduced motion, WebView engine behavior, live upgrade from v1.1.0/v1.0.0, PiP, downloads/notifications, SAF folder sync, file picker, Curtain/Reader injection on real sites, Split View at 600 dp, WebView multi-profile support.

---

## 10. Working Rules for Future Agents / Contributors

When modifying Cobweb, preserve these invariants:

1. **Brand & licence:** Keep name **Cobweb**, package `com.cobweb.browser`, original 🕸️ vector logo, MIT `LICENSE`, `THIRD_PARTY_NOTICES.md` attribution (Readability.js Apache 2.0; Search inspiration MIT). Never rebrand to or reuse "Search"/Office Commun marks.
2. **Privacy is non-negotiable:** No analytics, telemetry, crash SDKs, accounts, ads, feeds, push promo, or unsolicited network calls. Only network activity: page loads by WebView, opt-in search suggestions (never Private; DuckDuckGo/Google/Brave/Bing/custom HTTPS), user-triggered/weekly Wi-Fi Shield blocklist refresh over HTTPS, and user-initiated downloads. Private tabs must stay memory-only and isolated from Room/caches/settings/cookies/suggestions/backups/Home recent chips/dynamic color. Website permissions are requested from the OS only when a site asks, granted only if OS-granted, and disclosed as app-wide.
3. **Security defaults:** Keep `usesCleartextTraffic="false"`, strict `network_security_config`, explicit HTTP opt-in interstitial delegating externally, SSL never proceeded, hardened WebSettings, safe external schemes, backup exclusions, `POST_NOTIFICATIONS` gating, FileProvider non-exported.
4. **Schema discipline:** Any Room entity/schema change requires bumping DB version and adding an explicit `Migration` with SQL matching entities; `fallbackToDestructiveMigration()` must never return. Update `agent.md`/docs and migration checks.
5. **Design system:** Use semantic tokens from `ui/theme/Color.kt`, `CobwebText`, `CobwebShapes`, 4/8 spacing, ≥48 dp touch targets, ≥4.5:1 contrast, calm concise copy, TalkBack descriptions, 150–220 ms motion (with `LocalReducedMotion` snapping), exact reader themes, opt-in dynamic color via `onAccentOverride` and never in Private tabs. Avoid hard-coded colours and bloat.
6. **Performance & build:** Keep APK small, WebView pool lazy/sleeping capped, no new heavy dependencies; preserve R8 minify/resource shrink and Gradle wrapper. On this constrained host keep Kotlin in-process / memory settings in `gradle.properties` unless build hardware improves. Keep WebView startup async/feature-checked, never override renderer priority without profiling, keep `onRenderProcessGone` recovery and memory-trim handling intact.
7. **Tests:** Add/update JVM unit tests for every pure-logic change (`UrlSanitizer`, `OmniboxCommands`, `FolderPath`, `ShieldEngine`, `CurtainManager`, `BackupManager`, classification, suggestion filtering, etc.). Run `testDebugUnitTest` + `assembleDebug`; then signed `assembleRelease` for releases.
8. **Secrets:** Never commit keystores, passwords, PATs, `local.properties`, APKs, or build outputs (`.gitignore` enforced). Release signing uses the existing external keystore via env vars; future releases must reuse it for update compatibility.
9. **Release checklist:** bump `versionCode`/`versionName`; update docs (`README.md`, `docs/design.md`, `docs/prd.md`, `docs/trd.md`, `docs/RELEASE_NOTES.md`, `docs/BUILD_REPORT.md`, `docs/DEVELOPMENT_LOG.md`, `agent.md`); run tests + debug + signed R8 release; verify `aapt2 dump badging`, merged manifest, APK assets, `apksigner verify`; commit/push `main`; create GitHub release at the release commit; attach APK/debug/test-results zip/docs zip/SHA256SUMS; report checksums and verification limits honestly.
10. **Documentation sync:** Keep all progress, source, docs, builds, and release artifacts synced to GitHub so local storage can be cleared safely.

### Useful quick prompts for an agent

- "Read `agent.md` first; then inspect the relevant source files listed in §3.3 before editing."
- "Preserve §10 invariants; add unit tests; run Gradle build before proposing a release."

---

## 11. Documentation Index

| Document | Purpose |
| --- | --- |
| `agent.md` (this file) | Complete single-file project + agent reference |
| `README.md` | Public project overview, build/release links, privacy summary |
| `LICENSE` | MIT License (Copyright (c) 2026 Cobweb contributors) |
| `THIRD_PARTY_NOTICES.md` | Search (MIT) and Readability.js (Apache 2.0) notices |
| `docs/prd.md` | Product Requirements Document v1.2.0 |
| `docs/trd.md` | Technical Requirements Document v1.2.0 |
| `docs/design.md` | Design System & UI/UX Specification v1.2.0 |
| `docs/RELEASE_NOTES.md` | v1.2.0 release notes |
| `docs/BUILD_REPORT.md` | Detailed v1.2.0 build, test, signing, verification report |
| `docs/DEVELOPMENT_LOG.md` | Full development history v1.0.0 → v1.2.0 |
| `docs/requirements/Design.md`, `docs/requirements/Upgrade.md` | v1.1 source specs |
| `docs/requirements/{Performance,Features,Design}-v1.2.md` | v1.2 source specs (performance guide, features, design) |
| `docs/requirements/PRD-original.md`, `TRD-original.md`, `Design-original.md`, `Agent-Prompt-original.md` | Original v1.0 planning specs |
| `docs/agent-prompt.md`, `docs/cobweb-logo.svg` | Original agent prompt and logo asset |

---

*End of `agent.md` — Cobweb 🕸️ v1.2.0 · `com.cobweb.browser` · MIT License · <https://github.com/Mohammedsayeed-builder/Cobweb>*
