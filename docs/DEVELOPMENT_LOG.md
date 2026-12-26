# Cobweb 🕸️ — Development Log (v1.0.0 → v1.1.0)

This document records how Cobweb was built, verified, and released so the full
history and source survive even if the original build machine is wiped.

- **v1.0.0** (versionCode 1): initial release, 2026-12-24.
- **v1.1.0** (versionCode 2): design refresh, privacy/security hardening, and
  upgrade-roadmap features, 2026-12-25. See the v1.1.0 section at the end.

## Starting point

The project began from four user-supplied planning documents:

- `docs/requirements/PRD-original.md`
- `docs/requirements/TRD-original.md`
- `docs/requirements/Design-original.md`
- `docs/requirements/Agent-Prompt-original.md`

The reference repository `driceroland/Search` (MIT, Office Commun) was cloned
read-only for architectural inspiration. Cobweb is an independent name, code
base, and original 🕸️ vector logo. The adapted working specs live next to
this log as `docs/prd.md`, `docs/trd.md`, and `docs/design.md`.

## Product decisions

| Decision | Value |
| --- | --- |
| App name | **Cobweb** |
| Package / application ID | `com.cobweb.browser` |
| Version | `1.1.0` (versionCode 2); v1.0.0 baseline (versionCode 1) |
| Logo | Original 🕸️ spiderweb adaptive vector icon (`ic_launcher_foreground.xml` + monochrome variant), also in `docs/cobweb-logo.svg` |
| Stack | Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01), Material 3, Room 2.6.1 (KSP), DataStore Preferences, AndroidX WebKit 1.14.0, Coroutines 1.9.0 |
| SDK | minSdk 28 (Android 9), target/compileSdk 35, R8 minified release with resource shrinking |
| License | MIT (project code); Mozilla Readability.js Apache 2.0; See `THIRD_PARTY_NOTICES.md` |

## Implemented feature set

- **Bottom omnibox pill**: unified URL/search input, HTTPS-first upgrade, search/history suggestions (off by default with local sensitive-input filtering), Space colour dot, swipe left/right to switch Spaces, loading hairline, scroll collapse, long-press bookmark, overflow menu, Paste chip.
- **Tabs**: lazy creation, LRU pool (active + up to 2 warm tabs, 1 on low-RAM devices), sleeping tabs with JPEG snapshot + scroll position restore, `Keep Awake` per tab, pinned shortcuts with letter badges, undo close, Grid / Large Cards switcher, private tabs (`FLAG_SECURE`, no history, no suggestions, isolated `ProfileStore` profile when `MULTI_PROFILE` is supported, cleanup on exit).
- **Spaces**: named colour-coded Spaces stored in Room, create/delete/switch, space-scoped tabs and pins.
- **Shield**: lock-free host-suffix blocker in `shouldInterceptRequest()` using bundled `assets/shield/blocklist_domains.txt`, never blocks main frame, per-site toggle, blocked counter.
- **Curtain ("Hide Anything")**: injected picker (`curtain_picker.js`) sends sanitized candidate via origin-safe `WebMessageListener`; selectors validated in `CurtainManager`, saved per host in Room, injected before first paint via `addDocumentStartJavaScript` and updated on change.
- **Reading Mode**: bundled Mozilla Readability.js extracted through `evaluateJavascript`, native Compose reader with Light/Sepia/Dark, Serif/Sans, font-size slider, stripped active/remote content and blocked network loads.
- **Private browsing**: private tabs, profile isolation fallback, `FLAG_SECURE` recents protection, private session data cleanup, excluded from history and suggestions.
- **Picture-in-Picture**: fullscreen video overlay + PiP FAB, automatic PiP on home when fullscreen video is active.
- **Find on Page**: inline query bar with match counter and previous/next/close.
- **Library & downloads**: bookmarks, searchable history, Android `DownloadManager` integration and in-app Downloads sheet.
- **Settings**: search engine selection (DuckDuckGo, Google, Brave, Kagi, custom HTTPS template), suggestions toggle, HTTPS-first, Shield default, theme (System/Light/Dark), algorithmic darkening, tab view style, new-tab backdrop, sleeping timeout, auto-close preference, private screenshot protection, backup export/import.
- **Local backup**: portable JSON export/import via Storage Access Framework (`LocalBackupManager`, versioned format).
- **Security hardening**: JavaScript/file/content access limited per site, mixed content never allowed, safe browsing enabled, SSL errors always cancelled with a native blocking interstitial (never `handler.proceed()`), safe external-scheme allowlist (`tel`, `mailto`, `sms`, `geo`, `market`, `intent` intent parsing restricted to `Intent.parseUri` with `URI_INTENT_SCHEME`), internal error/asset pages served through `WebViewAssetLoader` at `https://appassets.androidplatform.net`, no auto-proceed, file chooser via SAF.

## How the build environment was assembled

The original machine had no Android SDK, so the toolchain was assembled under
`/tmp/opencode` and used only for building; nothing machine-specific is
required by the repository beyond JDK 17+ and Android SDK 35:

1. Downloaded Android platform 35 `android.jar` and Google's Linux build-tools
   r35 archive (for `core-lambda-stubs.jar` and tool reference).
2. Placed Termux aarch64 build tools (`aapt2`, `zipalign`, `d8`, `r8`,
   `apksigner`, `aidl`, etc.) into `android-sdk/build-tools/35.0.0` and wired
   Gradle via `android.aapt2FromMavenOverride` and `android.builder.sdkDownload=false`.
3. Used Gradle 8.11.1 distribution and a standard Gradle wrapper
   (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`,
   `gradle/wrapper/gradle-wrapper.properties` → Gradle 8.11.1).
4. Dependencies resolved from Google Maven and Maven Central. `org.json:json`
   is a unit-test-only dependency so `LocalBackupManager` JSON round-trips run
   against a real implementation instead of Android's mockable stub.

## Build and test history

- Initial implementation committed as `fb64206` (`feat: initial Cobweb 🕸️ Android browser implementation`).
- Compile-fix rounds resolved: duplicate color accessor (`cobwebPalette`), missing `activeTab` import, `replaceFirst` argument types, `ColumnScope` receiver in `LibrarySheets`, `Grid2X2` → `GridView`, WebKit `ScriptHandler.remove()` API, `DownloadManager.COLUMN_MEDIA_TYPE`, `WebViewAssetLoader` builder, and Compose experimental opt-ins.
- Unit tests fixed/added:
  - `UrlClassifierTest` — fixed `upgradeToHttps()` off-by-one (`substring(7)`), made `displayDomain()` return empty for non-HTTP schemes.
  - `BackupManagerTest` — real `org.json` on unit-test classpath.
  - `SearchSuggestClientTest`, `ShieldEngineTest`, `CurtainManagerTest` — passing.
- Runtime review fixes after first successful debug build:
  - `WebViewHost` now swaps pooled WebViews inside a `FrameLayout` container instead of leaving a stale WebView attached across tab switches; scroll listener attached on attach.
  - `onPageFinished` records the final URL in `loadedUrls` to avoid reload loops; `onCurtainCandidate` only accepts events for the active tab while picker is active.
  - Curtain registers one document-start script at a time via `ScriptHandler.remove()` and supports clearing hidden CSS.
  - `WebViewPool.evictExcept()` no longer recurses infinitely when all live tabs are active/keep-awake.
  - `sleepTab()` runs WebView teardown on the main thread; Room suspend calls handle their own IO.
  - `onResume()` resumes pooled WebViews.
  - Reader overlay respects status bar insets; tab switcher search icon focuses the filter; removed an unbounded `weight` spacer inside a scrollable row.
- Final verification: see `docs/BUILD_REPORT.md` for exact commands, test results, APK sizes, signing certificate fingerprints, and SHA-256 checksums.

## Release

- Repository: https://github.com/Mohammedsayeed-builder/Cobweb
- Release: https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.0.0
- Tag: `v1.0.0`
- Assets: signed release APK (`Cobweb-1.0.0.apk`), debug APK, release notes, test reports, and checksum manifest where attached.
- Signing key: a 4096-bit RSA keystore was generated for v1.0.0 and is kept outside the repository; it is **not** committed. Future releases must be signed with the same keystore to install as an update.

## Returning to this project

```bash
git clone https://github.com/Mohammedsayeed-builder/Cobweb.git
cd Cobweb
./gradlew testDebugUnitTest assembleDebug
# optional signed release:
export COBWEB_KEYSTORE=/path/to/cobweb-release.keystore
export COBWEB_KEYSTORE_PASSWORD=...
export COBWEB_KEY_ALIAS=cobweb
export COBWEB_KEY_PASSWORD=...
./gradlew assembleRelease
```

No emulator or physical device was available in the build environment, so
runtime verification was static review + JVM unit tests + successful APK
assembly/signing; device-level testing is the next recommended step.

## v1.1.0 upgrade (2026-12-25)

v1.1.0 applies two new working specs copied to `docs/requirements/Design.md`
and `docs/requirements/Upgrade.md`. The name **Cobweb**, package
`com.cobweb.browser`, 🕸️ vector logo, MIT-style licence/attribution,
Kotlin 2.0.21 + Compose/Material 3 + Android System WebView stack, minSdk 28 /
targetSdk 35, and local-first / account-free / zero-telemetry posture are
unchanged.

### Design refresh

- **Semantic tokens** in `ui/theme/`: exact Light (`#FAFAFB`, `#FFFFFF`),
  Dark (`#111113`, `#1A1A1E`), Private (`#141219`, `#1D1926`, `#A78BFA`)
  palettes, `textMuted`, `success`, eight-step type scale, 4/8 spacing,
  150–220 ms motion, 48.dp touch targets and TalkBack `contentDescription`s.
- **Bottom omnibox pill**: 52.dp pill with four idle controls, top-inner 2.dp
  progress hairline, domain-only idle text, IME editing surface, swipe
  left/right to change tabs, swipe up for the tab switcher, local-first
  suggestions, Paste chip, long-press bookmark, overflow.
- **New Tab**: quiet New Tab with static backdrop options, 4-column pinned
  tiles, pin folders (nested groups), Spaces row above the omnibox, and
  recently visited cards.
- **Tab switcher**: header with Space name + What's Playing + search, grid/list
  cards, sleeping tabs dimmed with moon marker, single bottom bar
  `Spaces | Normal/Private segmented | + New Tab`.
- **Site Card**: grouped Privacy & Appearance, ActionChips, per-tab blocked
  count, Cookies & Storage (per-host cookie names + clear, third-party
  toggle), Curtain rules summary, custom CSS.
- **Library**: Bookmarks | History | Downloads with nested bookmark folders
  (≤3 levels), search, and Archived Tabs / Offline pages chips.
- **Settings**: seven sections (General, Search, Privacy & Shield, Tabs,
  Appearance, Data & Backup, About) using the new token system.
- **Reader**: Light `#FAFAFB` / Sepia `#F4EFE6` / Dark `#141416` themes plus
  high contrast, 640.dp reading column, 85–150% scale, `Aa` popover,
  serif/sans, 1.6 line-height.
- **Curtain bar**: dashed indigo `CurtainBar`, candidate preview, Undo
  snackbar, rules list with enable/disable/remove/clear and custom CSS.

### Security & privacy hardening

- **Cleartext blocked at the platform layer**:
  `usesCleartextTraffic="false"`, strict `network_security_config.xml`
  (only localhost/127.0.0.1 loopback exempt). With HTTPS-first active, HTTP
  navigation raises an explicit opt-in interstitial; confirming delegates the
  HTTP URL to the external browser instead of downgrading Cobweb. Pending
  fallback/error state is cleared on consent.
- **Private tabs are memory-only**: kept in an in-memory `privateTabs` map;
  never written to Room/history/thumbnails/backups, purged on close, task
  removal and startup (legacy v1 private rows deleted). Private tabs never
  read or write persisted site settings, hidden elements, cookie data,
  thumbnails, favicons, CSS/Shield caches, or backups; private CSS/shield
  lambdas are scoped to transient state; `FLAG_SECURE` retained.
- **Zero-keystroke-leak omnibox**: suggestions remain off by default, local
  suggestions appear only when enabled, remote suggestions are never sent from
  Private tabs and sensitive inputs (URLs, emails, tokens) are filtered by
  `SearchSuggestClient`/`UrlClassifier` tests.
- **Backup exclusions**: `backup_rules.xml` and `data_extraction_rules.xml`
  exclude database, DataStore, thumbnails, favicons, offline pages, shield
  cache, shared prefs, WebView data and caches from OS backup/transfer.
- **Fullscreen spoofing warning**: `FullscreenVideoOverlay` shows
  `"Swipe down or press Back to exit fullscreen"`; swipe-down and Back both
  exit fullscreen/video.
- **Link & URL hygiene**: `UrlSanitizer` strips tracking parameters and safely
  unwraps common redirectors (tests cover loops/unsafe targets);
  `UrlClassifier` rejects unsafe schemes and keeps the external-scheme
  allowlist.

### Upgrade features

- **Updatable Shield**: bundled asset fallback plus HTTPS-only filter list
  refresh on demand and weekly over Wi-Fi (`ShieldBlocklistUpdater`), blocklist
  hot-swap, per-tab blocked count; third-party cookies toggle and per-host
  cookie list/clear in the Site Card.
- **Tab lifecycle**: lazy tabs, sleeping snapshots, multi-step undo close,
  30-day Archived Tabs (restore/delete/clear), What's Playing row, auto-PiP,
  and tablet Split View on wide screens. `sleepTab` runs on the main thread;
  `evictExcept` is non-recursive.
- **Link Peek**: `page_bridge.js` reports long-pressed links; a bottom sheet
  previews them with **Open in Tab** / **Close**.
- **Organisation**: pin folders (≤3 levels) and nested bookmarks (≤3 levels)
  validated by `FolderPath`; rename/move/delete supported.
- **Omnibox power commands**: `/private`, `/reader`, `/hide`, `/history`,
  `/bookmarks`, `/downloads`, `/settings`, `/clear` and site shortcuts
  (`yt `, `w `, `g `, `ddg `, `gh `) via `OmniboxCommands`.
- **Backup v2 + folder sync**: versioned JSON now covers Spaces, non-private
  tabs, bookmarks, site settings, hidden elements and preferences (private
  tabs/history excluded by mappers). Optional SAF folder sync writes/restores
  `cobweb-backup.json`; `BackupManagerTest` covers round-trip and privacy
  filtering.
- **Downloads & offline**: `DownloadNotifier` posts progress/pause/resume/
  completion notifications using `POST_NOTIFICATIONS` + `FileProvider`
  (`file_paths.xml`), paired with DownloadManager controls and retry/delete;
  **Save Page for Offline** stores and reopens `offline_pages`.
- **Accessibility**: font scaling, high-contrast reader, algorithmic page
  darkening, semantic descriptions on controls, and 48.dp targets.
- **Safe pull-to-refresh**: `CobwebWebView` only triggers at root scroll top
  and never consumes touch events, preserving inner scrollers and canvas apps.
- **Reader mode** strips active/remote content and blocks loads as before.

### Data layer & migration

- Room database bumped to **v2** with explicit `MIGRATION_1_2` in
  `CobwebDatabase`; `fallbackToDestructiveMigration()` removed. The migration
  adds `tabs.folder`, `archived_tabs`, `offline_pages` and
  `hidden_elements.enabled`; SQL was checked column-for-column against
  `Entities.kt`. Private tabs/history never enter the DB.

### Build, test and release (v1.1.0)

- One compile-fix round: `SettingsScreen.kt` `SwitchRow` trailing lambdas used
  an unbound `checked` reference; changed to named `enabled` parameters.
- Unit tests: **30/30 passing** across 8 classes (`UrlClassifierTest`,
  `UrlSanitizerTest`, `OmniboxCommandsTest`, `ShieldEngineTest`,
  `CurtainManagerTest`, `BackupManagerTest`, `SearchSuggestClientTest`,
  `FolderPathTest`).
- `gradle.properties` tuned for the 5.5 GiB ARM host: Kotlin compilation runs
  in-process with a 2560 MB Gradle heap (`kotlin.compiler.execution.strategy=in-process`,
  ParallelGC) to avoid OOM kills while keeping builds deterministic.
- Debug APK: 57,893,799 bytes, SHA-256
  `cab54df55ad50f3be704d5cfae530e8dbf0f83f629f8e8ab139ae8e854b8f83d`.
- Signed release APK: 5,362,286 bytes (R8 minified + resource shrunk),
  SHA-256 `9b8b9edca7501cea6a4aee135bbfece4b2da6fe2a7f5b084707d8369d5c5e1b4`,
  versionCode 2 / versionName 1.1.0, signed with the **same v1.0.0
  certificate** (SHA-256
  `e087f75099194e865867364bd68ed7f2e840a660c83364d6a268e3dbdc183525`).
- Verification limits unchanged: no emulator/device; tests + assembly +
  manifest/signature/asset checks + static review only. Details and asset
  checklist are in `docs/BUILD_REPORT.md`.
- Release: https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.1.0
- Docs updated for v1.1.0: `README.md`, `docs/design.md`, `docs/prd.md`,
  `docs/trd.md`, `docs/RELEASE_NOTES.md`, this log, `docs/BUILD_REPORT.md`,
  plus spec copies under `docs/requirements/`.

---

## v1.2.0 upgrade (2026-12-26)

Scope: performance guide (`Performance-v1.2.md`), feature additions
(`Features-v1.2.md`), and design refresh (`Design-v1.2.md`). Kept the
browser small, local-first, account-free, and telemetry-free; database
schema stayed at **v2** (no new tables/columns), version bumped to
`versionCode 3` / `versionName 1.2.0`, desktop UA `Cobweb/1.2`.

### Performance & resilience

- **Async WebView startup:** `WebViewStartup.warmUp` runs from
  `CobwebApplication.onCreate` on a single-thread background executor. It
  checks `WebViewFeature.isStartupFeatureSupported(...)` and calls
  `WebViewCompat.startUpWebView()` with `WebViewStartUpConfig` built on a
  guarded executor and `setShouldRunUiThreadStartUpTasks(false)`. No
  renderer-priority override. Failure is swallowed so browsing is unaffected.
- **Off-main initialization:** `AppContainer.initialize` now runs on
  `Dispatchers.IO` (private-session purge, Shield cache load, pool creation).
  Debug-only StrictMode policy added to `CobwebApplication`.
- **Renderer-death recovery:** `BrowserWebViewClient.onRenderProcessGone`
  returns `true` and emits `onRenderProcessGone(tabId)`. `WebViewPool`
  drops/destroys the dead runtime; `BrowserViewModel` clears loaded-URL state,
  resets loading/progress/forward state, bumps `rendererEpoch`, and
  `WebViewHost` wraps `AndroidView` in `key(rendererEpoch)` so a fresh WebView
  reloads the tab URL.
- **Memory trimming:** `MainActivity.onTrimMemory` forwards real pressure
  levels to `BrowserViewModel.onTrimMemory` → `WebViewPool.trimMemory`
  (`clearCache(false)`) plus favicon pruning; `TRIM_MEMORY_UI_HIDDEN` is
  deliberately ignored.
- **Compose efficiency:** `@Immutable` on `UiState`/value models; keyed
  `LazyColumn` items with `contentType` in Settings and Tab Switcher.
- **Not done:** Baseline Profile / Macrobenchmark module (dependency absent
  from the offline cache; no uncached dependency added).

### Features

- **Bing search:** `SearchEngines.BING` (`https://www.bing.com/search?q=%s`),
  suggestions at `https://api.bing.com/osjson.aspx?query=%s`, label/badge
  helpers (`Bi` badge), OpenSearch JSON parsing, and unit tests.
- **Back/Forward:** `UiState.canGoForward`, `goBack()`/`goForward()`, and
  overflow menu items; Forward is enabled only when possible.
- **Tab multi-select & swipe-to-close:** `selectedTabIds`, long-press/tap
  selection, selection header (`N selected`, Select all, Clear), bottom
  actions (`Pin`/`Unpin`, `Close N`), batch `closeTabs(ids)` (single undo
  entry for the last batch; immediate tab-row removal for batch consistency),
  and horizontal swipe-to-close with reduced-motion snap.
- **Website permissions:** `BrowserChromeClient` holds pending
  `PermissionRequest`/geolocation callbacks and emits
  `onWebPermissionRequest(kind, permissions)`. New pure `WebPermissionPolicy`
  maps WebView resource strings to Android runtime permissions and grants
  only OS-granted resources; unsupported resources (e.g. MIDI sysex) are
  denied. `MainActivity` gained a dedicated `webPermissionLauncher` with
  `pendingWebPermissionKind`; results flow through
  `BrowserViewModel.onWebPermissionResult` → `WebViewPool` → all live chrome
  clients. Added `AppPermissionsList` (`ui/components/AppPermissions.kt`) to
  `SiteCardSheet` and a Settings → Privacy & security → App permissions
  shortcut, with plain app-wide grant disclosure and system-settings link.
  No new manifest permissions were added (CAMERA, RECORD_AUDIO,
  ACCESS_FINE/COARSE_LOCATION were already declared in v1.0.0/v1.1.0).
- **Home refresh:** `HomeOmnibox` (EngineBadge + 48 dp **Go**), recent local
  history chips (up to 6 deduplicated domains, hidden on Private), responsive
  pinned grid (up to 12 entries; 4 columns on phones, 6 at ≥600 dp).
- **Download location:** preference `downloadLocation` (`"downloads"`
  → public `Download/Cobweb`; `"app"` → external files dir `Download/Cobweb`).
- **Deferred:** PDF preview, Read Later, page translation, voice input,
  optional Safe Browsing.

### Design refresh

- Overflow menu Back/Forward; editing omnibox shows engine badge + Go.
- Settings reorganized into seven sections (Search & omnibox, Privacy &
  security, Appearance & accessibility, Tabs & browsing, Downloads & offline,
  Data, backup & restore, About), centered at max `720.dp`, with **Reset
  settings to defaults** confirmation dialog. `PreferencesDefaults.reset`
  resets browsing preferences while preserving active Space id, sync folder
  URI, last sync time and Shield cache metadata.
- **Material You dynamic color:** opt-in `dynamicColor` preference (API 31+,
  normal tabs only) maps a dynamic light/dark `ColorScheme` into
  `CobwebColors` via `onAccentOverride`; `CobwebTheme` accepts
  `dynamicColor`/`reduceMotion`. Settings row only shown on Android 12+.
- **Reduce motion:** `reduceMotion` preference combined with system
  `animator_duration_scale == 0` exposes `LocalReducedMotion`; pill height,
  Normal/Private toggle colors, and tab swipe-close use `snap()`/skip; the
  Curtain preview delay is removed.
- **Responsive:** Split View threshold lowered from 840 dp to **600 dp**;
  Tab Switcher grid uses 2/3/4 columns; Home pinned grid 4/6 columns.

### Tests & backup

- Unit tests grew from 30 to **38** across 10 classes: added Bing
  template/suggest/classify checks, Bing `osjson` parsing, new-preference
  backup round-trip + invalid `downloadLocation` fallback, new
  `PreferencesDefaultsTest` (2) and `WebPermissionPolicyTest` (4).
- Backup v2 adds `dynamicColor`, `reduceMotion`, `downloadLocation` to
  preferences JSON (`BackupMappers`/`LocalBackupManager`), with safe defaults
  for older backups.
- Room schema remains v2; no migration required. No manifest edits were
  required for v1.2.0; the merged manifest still carries cleartext=false,
  network security config, backup rules, POST_NOTIFICATIONS, existing site
  permission declarations, and FileProvider.

### Build, test and release (v1.2.0)

- Debug build (`testDebugUnitTest assembleDebug --offline --no-daemon
  --console=plain`, `--max-workers=2`, fresh `compileDebugKotlin`):
  **BUILD SUCCESSFUL in 4m 7s** — 45 tasks (11 executed, 34 up-to-date),
  warnings only (deprecated WebView APIs/`Icons.Filled`, one
  always-true-condition note in `BrowserScreen.kt:116`). Debug APK:
  **58,074,027 bytes** (143 entries), SHA-256
  `d6079addac34b8ef361a3484668ca7127a74922e21d252eb381da051bc5e504f`.
- Release build (`assembleRelease -x lintVitalRelease
  -x lintVitalReportRelease -x lintVitalAnalyzeRelease --offline
  --no-daemon --console=plain --max-workers=1` with 2304 MB JVM override):
  a prior run was interrupted by a host-session restart after release Kotlin
  compilation/R8; the resumed run finished **BUILD SUCCESSFUL in 1m 58s** —
  48 tasks (5 executed, 43 up-to-date). Signed R8-minified + resource-shrunk
  release APK: **5,476,978 bytes** (132 entries), SHA-256
  `b7166b930a5dbc3986a89a9cf1ba60d74cbf1969247d9101c04c9818383cbe7e`,
  versionCode 3 / versionName 1.2.0.
- `apksigner verify --verbose --print-certs`: verified true, APK Signature
  Scheme v2, single signer, RSA 4096-bit, certificate SHA-256
  `e087f75099194e865867364bd68ed7f2e840a660c83364d6a268e3dbdc183525` —
  the **same v1.0.0/v1.1.0 certificate**, so v1.2.0 installs as an in-place
  update. `aapt2 dump badging` confirms package `com.cobweb.browser`,
  versionCode 3 / versionName 1.2.0, minSdk 28, target/compileSdk 35, label
  Cobweb, launchable `com.cobweb.browser.MainActivity`.
- Merged manifest verified: `usesCleartextTraffic="false"`, network security
  config, backup/data-extraction rules, `allowBackup="true"`,
  POST_NOTIFICATIONS plus existing optional CAMERA/RECORD_AUDIO/FINE+COARSE
  LOCATION declarations, non-required camera/microphone features,
  FileProvider (`com.cobweb.browser.fileprovider`, not exported), PiP, and
  AndroidX startup/ProfileInstaller components.
- APK assets verified: `assets/error.html`, `assets/js/curtain_apply.js`,
  `assets/js/curtain_picker.js`, `assets/js/page_bridge.js`,
  `assets/js/readability.js`, `assets/shield/blocklist_domains.txt`, and
  compiled `drawable/ic_stat_cobweb` (`0x7f040009`). Library-shipped
  `assets/dexopt/baseline.prof`/`.profm` are present from AndroidX
  dependencies; no Baseline Profile module/plugin/dependency was added.
- Unit tests: **38/38 passing** across 10 classes (`UrlClassifierTest` 6,
  `UrlSanitizerTest` 5, `OmniboxCommandsTest` 4, `ShieldEngineTest` 4,
  `CurtainManagerTest` 4, `SearchSuggestClientTest` 4,
  `WebPermissionPolicyTest` 4, `BackupManagerTest` 3, `FolderPathTest` 2,
  `PreferencesDefaultsTest` 2); archived in
  `cobweb-v1.2.0-test-results.zip`.
- Verification limits: still no emulator/device; only JVM tests, debug/release
  assembly, R8/resource shrinking, manifest/asset/signature checks, and static
  review. Runtime behavior (async startup, renderer recovery, trim memory,
  permission prompts, dynamic color, reduced motion, downloads, PiP, SAF,
  Split View, upgrade from v1.1.0) requires hardware testing. Exact commands,
  hashes and asset details are in `docs/BUILD_REPORT.md`.
- Release: https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.2.0 (assets published; see `agent.md` §9.4 for release id, commit and checksums)
