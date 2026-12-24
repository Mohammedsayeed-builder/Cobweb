# Master Coding Agent Prompt — Build `[App Name]` for Android

Copy and paste the prompt inside the block below directly into your coding agent (Cursor, Claude Code, Codex, Windsurf, etc.). Place `prd.md`, `trd.md`, and `design.md` in your project's `docs/` folder (and optionally clone `https://github.com/driceroland/Search` alongside your repo for architecture reference).

---

```markdown
You are a senior Android Engineer specializing in Kotlin, Jetpack Compose, Material 3, Android System WebView (`androidx.webkit`), and high-performance mobile browsers.

Your mission is to build **`[App Name]`** (package: `com.[yourdomain].[appname]`) — a small, fast, quiet, privacy-first native Android browser inspired by the open-source macOS/iOS browser **Search** (`https://github.com/driceroland/Search`, MIT license).

## 0. Mandatory Pre-Flight Reading
Before writing any code:
1. Read **`docs/prd.md`**, **`docs/trd.md`**, and **`docs/design.md`** completely. Treat them as the single source of truth for features, architecture, database schema, security rules, and visual design tokens.
2. If the reference repo `driceroland/Search` exists in the workspace, inspect these files strictly for behavior, edge cases, and design philosophy (do NOT try to compile Swift on Android):
   - `README.md`, `ROADMAP.md`, `PERF-NOTES.md`
   - `Sources/Search/Design.swift` (theme color pairs & styling)
   - `Sources/Search/Session.swift` (lazy tab restoration & sleeping logic)
   - `Sources/Search/Shield.swift` (ad/tracker blocking logic)
   - `Sources/Search/Curtain.swift` (per-site element hiding selectors)
   - `Sources/Search/EngineSuggest.swift` (sensitive query filtering before suggestions)
3. Respect the license note: use `[App Name]` and an original vector icon — do NOT use the name "Search" or Office Commun's logo.

## 1. Non-Negotiable Architecture & Guardrails
- **Native Kotlin + Jetpack Compose + Android System WebView (`androidx.webkit`).** Do NOT bundle Chromium, Flutter, React Native, or GeckoView.
- **No bloat, no tracking:** Zero analytics SDKs, zero telemetry, zero mandatory accounts, zero AI sidebars, zero news feeds.
- **Main thread safety:** Never run Room queries, file I/O, or ad-blocklist parsing on `Dispatchers.Main`.
- **Security hardening:**
  - `allowFileAccess = false`, `allowContentAccess = false`, `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`, `safeBrowsingEnabled = true`, `javaScriptCanOpenWindowsAutomatically = false`.
  - Never auto-proceed on SSL errors (`handler.proceed()` is forbidden without an explicit user warning flow).
  - Use `WebViewCompat.addWebMessageListener()` for JS-to-Kotlin messaging where possible instead of broad `addJavascriptInterface()`.
  - Serve internal HTML (Reader Mode, error pages) via `WebViewAssetLoader` (`https://appassets.androidplatform.net/`), never raw `file:///`.
  - Handle external schemes (`tel:`, `mailto:`, `sms:`, `intent:`, `geo:`) safely with `ActivityNotFoundException` handling.
- **Private mode isolation:** Use `androidx.webkit` `ProfileStore` (`MULTI_PROFILE`) when supported; otherwise fall back cleanly to non-persistent/no-cache cleanup on close, exclude private tabs from `HistoryEntity` and search suggestions, and enable `FLAG_SECURE` when a private tab is active.
- **Design fidelity:** Follow `docs/design.md` strictly — bottom floating omnibox pill, edge-to-edge layout, calm neutral Light/Dark themes with muted Space accent colors, crisp hairline dividers, `48dp` minimum touch targets, and letter-badge favicon fallbacks.

## 2. Step-by-Step Execution Plan (Do Not Skip Gates)

Work strictly in phases. **After each phase, run `./gradlew testDebugUnitTest assembleDebug` and fix every error/warning before advancing.**

### Phase 1 — Project Scaffold & Design System
1. Initialize the Gradle (Kotlin DSL) Android project with Version Catalog (`libs.versions.toml`), Compose BOM, Material 3, Room, DataStore, `androidx.webkit`, and Coroutines.
2. Implement `ui/theme/Color.kt`, `Type.kt`, `Shape.kt`, `Theme.kt` matching every semantic token in `docs/design.md` (Light, Dark, Private surfaces, and Space accent palette).
3. Configure `AndroidManifest.xml` (edge-to-edge, `supportsPictureInPicture="true"`, internet permission, intent filters for `http`/`https` browser role).
4. **Verify:** `./gradlew assembleDebug`.

### Phase 2 — Data Layer & Core Browser Shell (MVP)
1. Implement Room entities & DAOs from `docs/trd.md`: `SpaceEntity`, `TabEntity`, `HistoryEntity`, `BookmarkEntity`, `SiteSettingsEntity`, `HiddenElementEntity`.
2. Build `UrlClassifier.kt` (URL vs. search query detection, HTTPS-first upgrade) and `SearchSuggestClient.kt` (opt-in, **off by default**, with strict local filtering so URLs, paths, emails, and token-like strings are never sent). Write unit tests for both.
3. Build `WebViewPool.kt` with LRU eviction (active tab + up to 2 warm tabs), `BrowserWebViewClient.kt`, and `BrowserChromeClient.kt` (progress bar, title, favicon caching, fullscreen video, file chooser).
4. Build `BrowserScreen`, `BottomOmniboxPill` (resting domain view, expanded URL/search input docked above keyboard via `imePadding()`, collapse-on-scroll, tab count badge, site lock icon), and New Tab screen (quiet pinned shortcuts grid).
5. Implement Predictive Back handling, undo-close-tab snackbar, local Bookmarks/History sheets, and `DownloadManager` integration with Downloads sheet.
6. **Verify:** `./gradlew testDebugUnitTest assembleDebug`.

### Phase 3 — Spaces, Tab Switcher Sheet & Sleeping Tabs
1. Implement `TabSwitcherSheet` with **Grid (2-col)** and **Large Cards** toggle, horizontal **Pinned Shortcuts** strip, **Space selector** with colored dots and `+ New Space` creation, search-open-tabs filter, and sleeping-tab indicator.
2. Implement swipe-on-pill gesture to switch Spaces/tabs smoothly with subtle haptic feedback.
3. Implement tab sleeping: capture downscaled JPEG thumbnail (`filesDir/thumbnails/`), persist `url`, `title`, and `scrollY` to Room, detach/destroy idle `WebView` instances after configurable timeout (default 30 min), and restore seamlessly on tap. Respect per-tab `keepAwake`.
4. **Verify:** `./gradlew testDebugUnitTest assembleDebug`.

### Phase 4 — Shield (Ad Blocker) & Curtain (Element Hider)
1. Create `assets/shield/blocklist_domains.txt` with a clean starter list of known ad/tracker domains (and support loading larger lists cleanly).
2. Implement `ShieldEngine.kt`: async load on `Dispatchers.Default` into an immutable `HashSet<String>`, lock-free $O(\text{labels})$ suffix matching in `shouldInterceptRequest()`, never block main-frame navigation, respect per-site allowlist, and track blocked count per tab. Write unit tests.
3. Create `assets/js/curtain_picker.js` and `assets/js/curtain_apply.js`.
4. Implement `CurtainManager.kt`: inject per-host CSS (`display: none !important`) early via `addDocumentStartJavaScript` (with `onPageStarted`/`onPageFinished` fallback) and wire the interactive element-picker highlight overlay + **Cancel / Undo / Hide** bottom bar. Escape all selectors strictly.
5. **Verify:** `./gradlew testDebugUnitTest assembleDebug`.

### Phase 5 — Reader Mode, Private Tabs, PiP & Site Card
1. Build `SiteCardSheet` (Shield toggle + blocked count, Desktop Site toggle, Reading Mode trigger, Hide Element trigger, Keep Awake toggle, Page Zoom, Hidden Elements viewer/reset, Copy/Share, Find on Page).
2. Bundle Mozilla `Readability.js` in `assets/js/readability.js`, build `ReaderModeController.kt`, and create `ReaderOverlay` with Light/Sepia/Dark themes, Sans/Serif toggle, and font size slider.
3. Implement Private Mode isolation (`ProfileStore` where supported + safe cleanup fallback + `FLAG_SECURE` + no history/suggestions).
4. Implement Picture-in-Picture transition when leaving during fullscreen video playback.
5. Implement inline **Find on Page** bar with match counter (`2 of 7`) and previous/next controls.
6. **Verify:** `./gradlew testDebugUnitTest assembleDebug`.

### Phase 6 — Polish, Settings, Tablet Split View & Local Backup
1. Build `SettingsScreen` matching the IA in `docs/design.md` (General, Privacy & Shield, Appearance, Advanced).
2. Implement optional **Darken Light Pages** in dark mode, custom New Tab backdrop (color/gradient/image), and auto-close inactive tabs.
3. Implement optional **Split View** for screens `>= 600dp` wide (two side-by-side WebViews with draggable divider).
4. Implement `LocalBackupManager.kt` to export/import bookmarks, spaces, pins, and hidden-element CSS rules as JSON using Android Storage Access Framework.
5. Confirm R8/ProGuard release rules work cleanly (`./gradlew assembleRelease` or dry-run validation).
6. **Verify:** Run full unit tests + debug build, review `docs/design.md` contrast/touch-target checklist, and summarize what works, any device-level limitations (e.g., WebView version needed for `MULTI_PROFILE`), and clear instructions to run the APK.

## 3. Code Quality & Output Rules
- Keep files modular, idiomatic, and cleanly commented — one clear responsibility per file, mirroring Search's repo clarity.
- Never leave stubbed `TODO()` crashes, dead buttons, or fake placeholder data in finished screens.
- After completing each phase, give a concise summary of files created/changed, test results, and immediately check off the phase before moving to the next.
```
