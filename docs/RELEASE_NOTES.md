# Cobweb 🕸️ v1.2.0

Cobweb v1.2.0 is a performance, features, and design refresh on top of v1.1.0. Same package (`com.cobweb.browser`), same 🕸️ spiderweb mark, still small, quiet, local-first, account-free, and telemetry-free. Database schema remains v2, so v1.2.0 installs over v1.1.0 or v1.0.0 and keeps your data.

## Performance & resilience

- **Async WebView startup:** `WebViewStartup` checks `WebViewCompat.isStartupFeatureSupported` and calls `WebViewCompat.startUpWebView()` with a background executor and `setShouldRunUiThreadStartUpTasks(false)` when supported, falling back safely on older WebView builds. No renderer priority override.
- **Off-main app initialization:** `AppContainer.initialize` runs on `Dispatchers.IO`; debug builds enable StrictMode logging.
- **Renderer-death recovery:** `onRenderProcessGone` now drops the crashed runtime, clears stale tab load state, and re-keys the WebView host (`rendererEpoch`) so the tab reloads its URL in a fresh WebView instead of crashing the browser.
- **Memory-pressure trimming:** `MainActivity.onTrimMemory` forwards real pressure levels to clear live WebView caches and prune favicon caches; `TRIM_MEMORY_UI_HIDDEN` is ignored so warm tabs stay fast.
- **Compose efficiency:** `@Immutable` UI/value models, keyed `LazyColumn` items with `contentType` in Settings and the Tab Switcher, and a responsive grid/Large Cards layout.

## Features

- **Bing search:** added Bing (`https://www.bing.com/search?q=%s`) with OpenSearch JSON suggestions (`https://api.bing.com/osjson.aspx?query=%s`). Suggestions remain off by default, are never requested from Private tabs, and sensitive input is filtered locally.
- **Back & Forward:** overflow menu now has explicit Back and Forward actions; Forward enables only when the active page can navigate forward.
- **Tab multi-select & swipe-to-close:** long-press or tap to select tabs, then Select all, Clear, Pin/Unpin selected, or Close N. Individual cards can be swiped closed when not selecting.
- **Website permissions with honest disclosure:** camera, microphone, and location requests from websites now show a calm explanation and request the OS runtime permission only when needed and missing; unsupported resources are denied. A new **App permissions** list in the Site Card and Settings → Privacy & security shows grant state, Allow, and Open system settings, and states plainly that Android grants apply app-wide rather than per-site.
- **Home refresh:** prominent home omnibox with search-engine badge and **Go**, recent local-history chips (hidden on Private tabs), and a responsive pinned grid (up to 12 entries; 4 columns on phones, 6 at ≥600 dp).
- **Responsive layout:** Split View now enables from **600 dp** width (previously 840 dp); Tab Switcher grid adapts 2/3/4 columns; Settings content centers at a 720 dp maximum width.
- **Material You dynamic color (opt-in):** on Android 12+, matches wallpaper tones in normal tabs only, mapped onto Cobweb’s semantic tokens. Private tabs keep the fixed deep-plum palette.
- **Reduce motion:** new in-app setting combines with Android’s animator scale to snap pill/toggle/swipe animations and remove the Curtain preview delay.
- **Reset settings to defaults:** confirmation dialog resets browsing preferences while preserving Spaces, tabs, bookmarks, history, sync folder, and Shield cache.
- **Download location choice:** keep downloads in public `Downloads/Cobweb` (default) or app external storage. Backup v2 round-trips the new download, dynamic color, and reduced-motion preferences.

## Design system

- Home omnibox, engine badge and Go button, responsive pinned grid, and recent chips follow the calm Cobweb visual language.
- Settings reorganized into seven clear sections: Search & omnibox, Privacy & security, Appearance & accessibility, Tabs & browsing, Downloads & offline, Data, backup & restore, About.
- New controls keep ≥48 dp touch targets, TalkBack labels, and ≥4.5:1 contrast.

## Not included / deferred

- Baseline Profiles and Macrobenchmark modules are intentionally skipped (Baseline Profile dependency is not in the offline build cache; no speculative dependencies added).
- PDF preview and Read Later are deferred to a later scoped release, along with page translation, voice input, and optional Safe Browsing.

## Install

- Signed update-compatible release APK (`versionCode 3`, `versionName 1.2.0`) — install over v1.1.0/v1.0.0 to keep data. Same package and signing certificate as prior releases.
- Debug APK, unit test results, docs, and checksums attached to the release.
- Signing keystore is not committed; future releases must reuse the same keystore.

## Known limitations

- Website permission grants are app-wide at the OS level (Android does not scope camera/mic/location to individual sites in this flow); the UI discloses this.
- Private tabs remain memory-only and isolated; on WebView builds without `MULTI_PROFILE` the cookie store is process-wide and Private Mode relies on non-persistent/no-cache WebView settings.
- Renderer recovery reloads the tab URL; unsaved form input in a crashed tab is lost. Memory-trim behavior requires hardware verification.
- Device-level runtime verification (async startup, renderer death, trim memory, runtime permission prompts, dynamic color, reduced motion, downloads, PiP, SAF) was not possible in the build environment (no emulator/device); verification is 38 JVM unit tests + APK assembly/signing + static review. See `docs/BUILD_REPORT.md`.
