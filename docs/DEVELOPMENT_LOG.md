# Cobweb 🕸️ — Development Log (v1.0.0)

This document records how Cobweb was built, verified, and released so the full
history and source survive even if the original build machine is wiped.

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
| Version | `1.0.0` (versionCode 1) |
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
