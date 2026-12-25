# 🕸️ Cobweb

<p align="center">
  <img src="docs/cobweb-logo.svg" alt="Cobweb spiderweb logo" width="96" height="96" />
</p>

**Cobweb** is a small, fast, quiet, privacy-first native Android browser built with Kotlin, Jetpack Compose, Material 3, and Android System WebView. The 🕸️ spiderweb is its mark: everything unrelated to the page stays out of the way.

- **No Chromium bundle, no accounts, no feed, no AI sidebar, no telemetry.**
- **Min SDK 28 (Android 9)** · **Target SDK 35** · **Kotlin 2.0 + Jetpack Compose** · **MIT License**

**[⬇️ Download the latest signed APK](https://github.com/Mohammedsayeed-builder/Cobweb/releases/latest)** · [Release notes](docs/RELEASE_NOTES.md)

## What's inside (v1.1.0)

| Feature | Notes |
| --- | --- |
| **Bottom omnibox pill** | `52.dp` floating pill with four idle controls (Site/Shield status, domain-only center text, tab-switcher count badge, overflow menu), `2.dp` progress hairline, swipe left/right through tabs, swipe up to open the Tab Switcher, and safe pull-to-refresh on the page |
| **Local-first omnibox** | `/` commands (`/private`, `/reader`, `/hide`, `/history`, `/bookmarks`, `/downloads`, `/settings`, `/clear`), site shortcuts (`yt `, `w `, `g `, `ddg `, `gh `), local tab/bookmark/history suggestions first, redirect unwrapping and tracking-parameter stripping. Remote suggestions are **off by default** and are never requested from Private tabs |
| **Lazy tabs, sleeping tabs & Archived Tabs** | Only the active tab plus up to 2 warm tabs hold a live `WebView`; idle tabs sleep with a snapshot and scroll position. Multi-step undo close and a 30-day Archived Tabs list |
| **Spaces, pin folders & nested bookmarks** | Named Spaces with muted accents, Pinned tiles and folders up to 3 levels deep, bookmarks nested up to 3 levels, Grid / Large Cards tab switcher |
| **Shield** | Lock-free host-suffix ad & tracker blocker with a bundled fallback list and an **updatable HTTPS blocklist** (manual refresh or weekly on Wi-Fi), per-tab blocked count and a global default. Tracking query parameters are stripped before navigation |
| **Curtain ("Hide Anything")** | Interactive picker with a dashed indigo highlight bar, preview + Undo snackbar, per-site rules list (toggle / remove / clear) and sanitized per-site custom CSS |
| **Site Card & cookies** | Grouped Site Card with privacy/appearance controls, per-host cookie names view/clear, third-party cookie toggle, desktop mode, zoom, find-on-page |
| **Link Peek** | Long-press a link for a compact peek sheet with `Open in Tab` and `Close` — no accidental navigation |
| **Reading Mode** | Bundled Mozilla Readability.js; Light `#FAFAFB` / Sepia `#F4EFE6` / Dark `#141416` themes, high-contrast mode, serif/sans toggle, 85–150% text scale, `Aa` popover, `1.6` line height, `640.dp` column |
| **Private tabs** | Memory-only private tabs (never written to Room), `FLAG_SECURE`, no history, no suggestions, no cookies or site settings read/written, purged on close, task removal and startup |
| **Downloads & Offline pages** | Download notifications with progress, pause/resume/retry/completion via `POST_NOTIFICATIONS` and `FileProvider`, in-app Downloads list, and **Save Page for Offline** |
| **Library** | Searchable bookmarks and history, Downloads, Offline Pages and the Archived Tabs chip |
| **Backup v2 & folder sync** | Portable local JSON export/import covering Spaces, non-private tabs, bookmarks, site settings, hidden elements and preferences, plus optional Storage Access Framework folder sync |
| **Fullscreen protection** | A subtle overlay pill — `"Swipe down or press Back to exit fullscreen"` — whenever a page enters fullscreen video, plus Picture-in-Picture and optional auto-PiP |
| **Accessibility & tablet layout** | WCAG ≥ 4.5:1 contrast tokens, `48.dp` touch targets, TalkBack descriptions, high-contrast Reader mode, font-scale friendly layouts, darken web pages, and a two-tab Split View on wide screens (`≥ 840dp`) |
| **Security** | `usesCleartextTraffic="false"` + strict network security config, explicit opt-in HTTP interstitial, backup/transfer rules excluding private data and caches, hardened `WebSettings`, safe `WebViewAssetLoader`, SSL errors never auto-proceeded, safe external-scheme handling |

## Build

```bash
./gradlew testDebugUnitTest assembleDebug
# Debug APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease   # R8 minified + resource shrunk
# Release APK: app/build/outputs/apk/release/app-release.apk
```

Requires JDK 17+ and Android SDK Platform 35. Android Studio Ladybug or newer is recommended.

For a signed release build, provide a keystore through environment variables (or place `cobweb-release.keystore` in the repo root; keystores are git-ignored):

```bash
export COBWEB_KEYSTORE=/absolute/path/to/cobweb-release.keystore
export COBWEB_KEYSTORE_PASSWORD=your-store-password
export COBWEB_KEY_ALIAS=cobweb
export COBWEB_KEY_PASSWORD=your-key-password
./gradlew assembleRelease
```

## Project layout

- `docs/requirements/` — original requirements plus the v1.1 `Design.md` and `Upgrade.md` specifications
- `docs/prd.md`, `docs/trd.md`, `docs/design.md` — current product, technical, and design specifications
- `docs/DEVELOPMENT_LOG.md`, `docs/BUILD_REPORT.md`, `docs/RELEASE_NOTES.md` — build and release history
- `app/src/main/java/com/cobweb/browser/` — Compose UI, ViewModel (UDF), Room v2 persistence, WebView engine, Shield, Curtain, downloads, backup
- `app/src/main/assets/` — starter blocklist, Curtain / bridge JS, bundled `readability.js`, offline error page
- `app/src/main/res/drawable/ic_launcher_foreground.xml` — the 🕸️ adaptive launcher icon and monochrome themed variant

## Privacy

History, bookmarks, spaces, non-private tabs, hidden elements, offline page metadata, and site settings live in an app-private Room v2 SQLite database. Private tabs are **memory-only** and are never persisted; they are purged on close, task removal, and app startup. Cookies and site data live in Android System WebView and are only sent to the owning site. Passwords and passkeys use Android Credential Manager / OS Autofill. Search suggestions are off by default and excluded entirely from Private tabs. The optional Shield list refresh is the only unsolicited-capable network request and runs only on command or weekly on Wi-Fi over HTTPS. OS backup/transfer rules exclude the database, DataStore preferences, and WebView data. No analytics or crash reporting SDKs are included. See `docs/prd.md` §6.

## Known device limitations

Android System WebView's classic cookie store is process-wide. On WebView builds supporting `MULTI_PROFILE`, Cobweb requests an isolated profile for Private tabs; otherwise Private Mode uses non-persistent/no-cache settings, and all private tabs live only in ViewModel memory and are cleared when the app process ends. HTTP links requested while HTTPS-first is active show an explicit interstitial; accepting opens the HTTP URL in the user's external browser rather than silently downgrading inside Cobweb. Settings displays which WebView profile mode the device uses.

## Attribution

Inspired by [Search](https://github.com/driceroland/Search) (MIT, Office Commun). Cobweb is an independent name and brand with an original 🕸️ vector logo. Reading Mode bundles [Mozilla Readability.js](https://github.com/mozilla/readability) (Apache 2.0). See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
