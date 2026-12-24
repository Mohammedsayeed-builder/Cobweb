# 🕸️ Cobweb

<p align="center">
  <img src="docs/cobweb-logo.svg" alt="Cobweb spiderweb logo" width="96" height="96" />
</p>

**Cobweb** is a small, fast, quiet, privacy-first native Android browser built with Kotlin, Jetpack Compose, Material 3, and Android System WebView. The 🕸️ spiderweb is its mark: everything unrelated to the page stays out of the way.

- **No Chromium bundle, no accounts, no feed, no AI sidebar, no telemetry.**
- **Min SDK 28 (Android 9)** · **Target SDK 35** · **Kotlin + Jetpack Compose** · **MIT License**

**[⬇️ Download the latest signed APK](https://github.com/Mohammedsayeed-builder/Cobweb/releases/latest)** · [Release notes](docs/RELEASE_NOTES.md)

## What's inside

| Feature | Notes |
| --- | --- |
| **Bottom omnibox pill** | Unified URL/search field, HTTPS-first upgrade, loading hairline, Space dot, swipe left/right to switch Spaces, collapses on downward scroll |
| **Search engines & suggestions** | DuckDuckGo, Google, Brave Search, Kagi, custom template · suggestions **off by default**, with local URL/path/email/secret filtering |
| **Lazy tabs & sleeping tabs** | Only the active tab + up to 2 warm tabs hold a live `WebView`; idle tabs save a JPEG snapshot and scroll position, then release memory · Keep Awake per tab |
| **Spaces & pins** | Named Spaces with muted accent colors, pinned shortcuts with letter-badge favicon fallback, tab switcher in Grid or Large Cards view |
| **Shield** | Lock-free O(labels) host-suffix ad & tracker blocker running in `shouldInterceptRequest()`, on by default with per-site toggle and blocked counter |
| **Curtain ("Hide Anything")** | Tap any element to hide it; selectors are saved per site and injected before first paint via `addDocumentStartJavaScript` |
| **Reading Mode** | Bundled Mozilla Readability.js; Light/Sepia/Dark, Sans/Serif, adjustable text size, zero external network requests |
| **Private tabs** | `FLAG_SECURE`, no history, no suggestions, best-effort `ProfileStore` / non-persistent isolation and cleanup on exit |
| **Picture-in-Picture** | Fullscreen video follows you out of the app |
| **Find on Page** | Inline match counter and previous/next jumps |
| **Library & downloads** | Searchable local bookmarks & history, Android `DownloadManager` integration and in-app Downloads panel |
| **Backup** | Portable local JSON export/import via Storage Access Framework (no server) |
| **Security** | Hardened `WebSettings`, safe `WebViewAssetLoader` for internal pages, SSL errors never auto-proceeded, safe external-scheme handling |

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

- `docs/prd.md`, `docs/trd.md`, `docs/design.md` — product, technical, and design specifications
- `app/src/main/java/com/cobweb/browser/` — Compose UI, ViewModel (UDF), Room persistence, WebView engine, Shield, Curtain, backup
- `app/src/main/assets/` — compact starter blocklist, Curtain JS, bundled `readability.js`, offline error page
- `app/src/main/res/drawable/ic_launcher_foreground.xml` — the 🕸️ adaptive launcher icon and monochrome themed variant

## Privacy

History, bookmarks, spaces, tabs, hidden elements, and site settings live in an app-private Room SQLite database. Cookies and site data live in Android System WebView and are only sent to the owning site. Passwords and passkeys use Android Credential Manager / OS Autofill. Search suggestions are off by default. No analytics or crash reporting SDKs are included. See `docs/prd.md` §6.

## Known device limitations

Android System WebView's classic cookie store is process-wide. On WebView builds supporting `MULTI_PROFILE`, Cobweb uses an isolated profile when available; otherwise Private Mode uses non-persistent/no-cache settings and clears cookies and site data when private tabs close. Settings displays which mode your device uses.

## Attribution

Inspired by [Search](https://github.com/driceroland/Search) (MIT, Office Commun). Cobweb is an independent name and brand with an original 🕸️ vector logo. Reading Mode bundles [Mozilla Readability.js](https://github.com/mozilla/readability) (Apache 2.0). See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
