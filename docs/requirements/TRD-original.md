# Technical Requirements Document (TRD)

**Project:** `[App Name]` — Lightweight Native Android Browser  
**Reference Repo:** `https://github.com/driceroland/Search` (Swift/macOS — studied for architecture & behavior, not compiled directly)  
**Target:** Android (`minSdk 28` / Android 9.0, `targetSdk` latest stable SDK)  
**Language:** Kotlin + Jetpack Compose  

---

## 1. Architecture Overview

The app uses a **single-activity, MVVM + Unidirectional Data Flow (UDF)** architecture in Kotlin with Jetpack Compose and **Android System WebView** (`android.webkit.WebView` + `androidx.webkit`).

```text
┌──────────────────────────────────────────────────────────┐
│                     UI Layer (Compose)                    │
│  BrowserScreen  •  BottomOmniboxPill  •  TabSwitcherSheet │
│  SiteCardSheet  •  ReaderOverlay      •  SettingsScreen   │
└───────────────────────────┬──────────────────────────────┘
                            │ StateFlow<UiState> / Intents
┌───────────────────────────▼──────────────────────────────┐
│                  ViewModel / Domain Layer                 │
│  BrowserViewModel  •  TabManager  •  SpaceManager         │
│  SearchSuggestUseCase  •  UrlClassifier                   │
└───────┬───────────────────┬───────────────────┬──────────┘
        │                   │                   │
┌───────▼────────┐  ┌───────▼────────┐  ┌───────▼──────────┐
│  Web Engine    │  │  Interception  │  │   Persistence    │
│  WebViewPool   │  │  ShieldEngine  │  │   Room DB        │
│  TabStateCache │  │  CurtainScript │  │   DataStore      │
│  PiP / Reader  │  │  Readability   │  │   Downloads      │
└────────────────┘  └────────────────┘  └──────────────────┘
```

### Core Tech Stack
- **Language:** Kotlin (Coroutines + `StateFlow` / `SharedFlow`)
- **UI:** Jetpack Compose + Material 3 + Edge-to-Edge (`enableEdgeToEdge()`)
- **Web Rendering:** `android.webkit.WebView` + `androidx.webkit` (for `WebViewCompat`, `WebSettingsCompat`, `WebViewAssetLoader`, `WebViewFeature`)
- **Local DB:** Room (SQLite) for tabs, spaces, bookmarks, history, per-site rules, and hidden CSS selectors
- **Preferences:** Jetpack DataStore (Preferences) for lightweight settings
- **Networking (Suggestions only):** OkHttp (or `HttpURLConnection` to minimize APK size) — off by default
- **DI:** Simple manual `AppContainer` (keeps APK small & compile times fast) or Hilt if project grows
- **In-Page Scripts:** Bundled minimal JS/CSS assets (`readability.js`, `curtain_picker.js`, `curtain_apply.js`) served or injected via `androidx.webkit`
- **Passwords & Passkeys:** Android **Credential Manager API** + native Autofill support
- **Build System:** Gradle (Kotlin DSL) with Version Catalog (`libs.versions.toml`), R8/ProGuard enabled for release builds

---

## 2. Reference Mapping: `driceroland/Search` (Swift) → Android (Kotlin)

When inspecting the cloned `driceroland/Search/Sources/Search/` directory, map each file's responsibility directly as follows:

| macOS Swift Source | Android Kotlin Module | Translation Strategy |
| --- | --- | --- |
| `Design.swift` | `ui/theme/Theme.kt`, `Color.kt`, `Type.kt` | Mirror semantic light/dark color pairs & minimalist spacing tokens. |
| `Session.swift` | `data/TabManager.kt`, `engine/WebViewPool.kt` | Store tab metadata in Room; lazily instantiate/destroy `WebView` instances on demand. |
| `Shield.swift` | `shield/ShieldEngine.kt` | Replace `WKContentRuleList` with an indexed domain/suffix blocklist checked in `WebViewClient.shouldInterceptRequest()`. |
| `Curtain.swift` | `curtain/CurtainManager.kt`, `assets/curtain_*.js` | Store CSS selectors per host in Room; inject `<style>` rules early via `WebViewCompat.addDocumentStartJavaScript()` (with `onPageStarted`/`onPageFinished` fallback). |
| `EngineSuggest.swift` | `search/SearchSuggestClient.kt` | Port the URL / path / email / secret-key filtering regexes so private text is never sent to a search suggestion endpoint. |
| `Vault.swift` | OS Autofill + Credential Manager | Do **not** build a custom password SQLite vault; delegate to Android Credential Manager & Autofill framework. |
| `ICloudSync.swift` | `backup/LocalBackupManager.kt` | Skip Apple iCloud; implement optional local JSON export/import in v1.x. |
| `Handoff.swift` | Android Share Sheet / App Links | N/A on Android; rely on standard `ACTION_SEND` / `ACTION_VIEW`. |
| `Extensions.swift` | Excluded for v1 | Android System WebView lacks `WKWebExtension` / Chrome extension APIs. |
| `Updater.swift` | Play Store / Release Check | Do not self-update silently via sideload; handle updates via Play or user-initiated release link. |

---

## 3. Recommended Project Structure

```text
app/src/main/
├── assets/
│   ├── shield/
│   │   └── blocklist_domains.txt     # Compact, pre-processed ad/tracker domains
│   └── js/
│       ├── readability.js            # Mozilla Readability (bundled locally)
│       ├── curtain_picker.js         # Element highlight & CSS selector generator
│       └── curtain_apply.js          # Helper to inject per-site CSS rules safely
├── java/com/[domain]/[appname]/
│   ├── MainActivity.kt               # Edge-to-edge host, PiP callbacks, intent handling
│   ├── BrowserApplication.kt         # AppContainer init + async ShieldEngine load
│   ├── data/
│   │   ├── db/                       # Room Database, DAOs, Entities
│   │   ├── prefs/                    # DataStore settings repository
│   │   └── model/                    # Domain models (TabItem, Space, SiteSettings)
│   ├── engine/
│   │   ├── WebViewPool.kt            # LRU pool of live WebViews (cap: 2-3 normal)
│   │   ├── BrowserWebViewClient.kt   # Shield interception, HTTPS-first, SSL, external intents
│   │   ├── BrowserChromeClient.kt    # Progress, favicon, fullscreen video, file chooser, perms
│   │   ├── ReaderModeController.kt   # Executes readability.js & parses JSON article output
│   │   └── PrivateSessionManager.kt  # Ephemeral WebView/cookie isolation handling
│   ├── shield/
│   │   └── ShieldEngine.kt           # Fast O(labels) host suffix lookup + per-site allowlist
│   ├── curtain/
│   │   └── CurtainManager.kt         # Selector persistence + JS injection bridge
│   ├── search/
│   │   ├── UrlClassifier.kt          # URL vs. search query detection + HTTPS upgrade
│   │   └── SearchSuggestClient.kt    # Opt-in suggestions with sensitive-input filter
│   ├── ui/
│   │   ├── theme/                    # Color, Type, Shape, Space tint tokens
│   │   ├── browser/                  # BrowserScreen, WebViewHost, BottomOmniboxPill
│   │   ├── tabs/                     # TabSwitcherSheet (Grid & Cards), SpaceStrip
│   │   ├── site/                     # SiteCardSheet (Shield, Curtain, Desktop, Zoom, Info)
│   │   ├── reader/                   # ReaderOverlay composable
│   │   ├── library/                  # Bookmarks, History, Downloads sheets
│   │   └── settings/                 # SettingsScreen
│   └── backup/
│       └── LocalBackupManager.kt     # JSON export/import via Storage Access Framework
└── res/
    ├── drawable/                     # Adaptive launcher icon & vector icons
    ├── values/                       # strings.xml, themes.xml
    └── xml/                          # file_paths.xml, network_security_config.xml
```

---

## 4. Data Schema (Room Entities)

```kotlin
@Entity(tableName = "spaces")
data class SpaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String,          // Accent tint for active space
    val iconKey: String,           // Simple letter or icon identifier
    val sortOrder: Int
)

@Entity(
    tableName = "tabs",
    indices = [Index("spaceId"), Index("isPrivate"), Index("isPinned")]
)
data class TabEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val groupId: String?,
    val url: String,
    val title: String,
    val faviconPath: String?,      // Local cached small PNG in filesDir/favicons/
    val thumbnailPath: String?,    // Compressed JPEG snapshot for switcher card
    val isPinned: Boolean,
    val isPrivate: Boolean,
    val keepAwake: Boolean,
    val scrollY: Int,
    val lastAccessedAt: Long,
    val sortOrder: Int,
    val webStatePath: String?      // Optional serialized Bundle bytes for active/warm restore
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
    val folder: String?,
    val createdAt: Long
)

@Entity(tableName = "site_settings")
data class SiteSettingsEntity(
    @PrimaryKey val host: String,  // Normalized lowercase host without www.
    val shieldEnabled: Boolean = true,
    val desktopMode: Boolean = false,
    val jsEnabled: Boolean = true,
    val zoomPercent: Int = 100,
    val customCss: String? = null
)

@Entity(
    tableName = "hidden_elements",
    indices = [Index("host")]
)
data class HiddenElementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val host: String,
    val cssSelector: String,
    val createdAt: Long
)
```

---

## 5. Deep-Dive Technical Designs

### 5.1 WebView Pool & Sleeping Tabs (`WebViewPool.kt`)
- Maintain an `LruCache` / `LinkedHashMap` mapping `tabId -> WebView` with a tight cap:
  - **Normal tabs:** Active tab + up to 2 most-recent non-sleeping tabs (configurable by device RAM via `ActivityManager.isLowRamDevice`).
  - **Keep-awake tabs:** Exempt from eviction until explicit close or extreme OS memory pressure (`onTrimMemory`).
- **Sleeping transition:**
  1. Capture lightweight downscaled JPEG thumbnail (max width ~540px, quality ~70%) for the Tab Switcher card.
  2. Save current `url`, `title`, and `scrollY` to Room.
  3. Detach `WebView` from parent, call `stopLoading()`, `onPause()`, `removeAllViews()`, and `destroy()`.
- **Waking transition:**
  1. Re-inflate `WebView`, load `url` (or restore saved back-forward `Bundle` if available).
  2. Restore `scrollY` once `onPageFinished` fires.
- **Process/App Death:** On `onStop()`, persist active tab state cleanly so cold restart restores exact tab list instantly without loading inactive tabs.

### 5.2 Shield Ad & Tracker Blocker (`ShieldEngine.kt`)
- **Zero main-thread blocking:** Load and parse `assets/shield/blocklist_domains.txt` on `Dispatchers.Default` at app startup into a compact immutable `HashSet<String>` (lowercased exact hostnames/parent domains).
- **Host suffix matching:** Given `request.url.host`, walk dot-separated suffixes (`a.b.tracker.com` → `b.tracker.com` → `tracker.com`). Stop as soon as a match is found — $O(\text{label count})$, zero regex backtracking inside `shouldInterceptRequest()`.
- **Blocking rule:**
  - Never block the main document (`request.isForMainFrame == true`) to avoid breaking direct links.
  - Check whether the page's host is allowlisted (`SiteSettingsEntity.shieldEnabled == false`).
  - If blocked, return an empty `WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))` and increment an in-memory per-tab blocked counter.
- **Thread safety:** `shouldInterceptRequest()` runs on a WebView background thread — `ShieldEngine` must be lock-free/read-only after initialization.

### 5.3 Curtain Element Hider (`CurtainManager.kt`)
1. **Apply mode (blocking clutter before paint):**
   - Check `WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)`.
   - Store a clean JSON map of `{ host: [selectors] }` or inject per-host `<style id="__curtain_style">` with `{selector} { display: none !important; }` using `addDocumentStartJavaScript` when supported, and reinforce on `onPageStarted`/`onPageFinished` as a fallback.
   - Escape all selector strings strictly before JS injection (never blindly concatenate raw strings).
2. **Picker mode ("Hide Anything"):**
   - Inject `curtain_picker.js`, which attaches a capturing `click` listener and renders a semi-transparent highlight overlay on tapped elements.
   - Generate a minimal, resilient CSS selector (prefer `#id`, semantic classes, or short `tag > nth-of-type` path).
   - Send the candidate selector back via a scoped `@JavascriptInterface` (or `WebViewCompat.addWebMessageListener` — preferred for origin safety) so the native UI displays a bottom **Hide / Cancel / Undo** bar.
   - On confirm, save to `HiddenElementEntity` and immediately re-apply CSS.

### 5.4 Reading Mode (`ReaderModeController.kt`)
- Bundle Mozilla's `Readability.js` in `assets/js/readability.js` (Apache 2.0 license).
- When user triggers Reading Mode, evaluate `readability.js` + `new Readability(document.cloneNode(true)).parse()`.
- Parse returned JSON (`title`, `byline`, `siteName`, `content`, `excerpt`) in Kotlin and render in a clean Compose/HTML **Reader Overlay** (no external network requests, adjustable font size and light/sepia/dark palette).

### 5.5 Private Mode Isolation
- **Reality of Android System WebView:** Unlike `WKWebsiteDataStore.nonPersistent()` on Apple platforms, Android's classic `CookieManager` is process-wide by default.
- **Best-effort reliable isolation strategy:**
  1. When `WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)` is true (modern Android System WebView), create/use a dedicated profile via `ProfileStore` for Private Mode!
  2. Fallback for older WebView versions: configure `WebSettings` with `saveFormData = false`, `cacheMode = LOAD_NO_CACHE`, `domStorageEnabled` isolated, clear cookies/cache on private session exit, and warn/document clearly in Settings if the device WebView lacks `MULTI_PROFILE`.
  3. Never write private tabs to `HistoryEntity`, never trigger `SearchSuggestClient`, and set `FLAG_SECURE` on the window while a private tab is active (blocks recents-switcher screenshots).

### 5.6 Picture-in-Picture (Floating Video)
- Declare `android:supportsPictureInPicture="true"` and `android:configChanges="screenSize|smallestScreenSize|screenLayout|orientation"` in `AndroidManifest.xml`.
- Track fullscreen video playback inside `WebChromeClient.onShowCustomView()` / `onHideCustomView()`.
- When `onUserLeaveHint()` fires during video playback (or user taps PiP), call `enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(...).build())`.

### 5.7 Security & Hardening Checklist
- **HTTPS-First:** Auto-upgrade typed bare domains to `https://`; show a clear inline warning/retry only if HTTPS fails and user chooses to continue over HTTP.
- **Strict `WebSettings`:**
  - `allowFileAccess = false`
  - `allowContentAccess = false` (except where strictly needed for uploads/asset loader)
  - `allowFileAccessFromFileURLs = false`
  - `allowUniversalAccessFromFileURLs = false`
  - `mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE` (or `NEVER_ALLOW` for stricter security)
  - `safeBrowsingEnabled = true`
  - `javaScriptCanOpenWindowsAutomatically = false`
- **Safe local assets:** Serve any internal HTML (e.g., Reader Mode, error page) via `WebViewAssetLoader` using the reserved `https://appassets.androidplatform.net/` domain rather than `file:///android_asset/`.
- **External schemes:** Handle `tel:`, `mailto:`, `sms:`, `geo:`, `market:`, and `intent:` safely inside `shouldOverrideUrlLoading()` with proper `try/catch (ActivityNotFoundException)` and avoid launching arbitrary intents without user gesture.
- **JS Bridge Safety:** Prefer `WebViewCompat.addWebMessageListener()` over `addJavascriptInterface()` whenever communicating with web content.
- **SSL Errors:** Never auto-call `handler.proceed()` on `onReceivedSslError()`. Show a clear native blocking interstitial with "Go Back" (default) and optional advanced warning.

---

## 6. Performance & Build Targets

- **Main thread rule:** No DB queries, file I/O, or filter-list parsing on `Dispatchers.Main`.
- **R8 shrinking:** Enable `isMinifyEnabled = true` and `isShrinkResources = true` for release builds.
- **Testing Matrix:**
  - Unit tests: `UrlClassifier`, `SearchSuggestClient` sensitive-input filter, `ShieldEngine` host suffix matching, `CurtainManager` selector escaping.
  - UI/Instrumented tests: Bottom omnibox URL/search submission, Space switching, Private tab exclusion from History, Tab sleeping/waking lifecycle.
- **Verification Gate:** `./gradlew assembleDebug` and `./gradlew testDebugUnitTest` must pass with zero warnings/errors at the end of every implementation phase.
