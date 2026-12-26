# Product Requirements Document (PRD)

**Project:** `Cobweb` — Quiet, Minimal Android Browser
**Version:** v1.2.0 (upgrade from v1.1.0; v1.0.0 baseline) · `com.cobweb.browser`
**Platform:** Android (Phone primary; Tablet / Foldable Split View) · minSdk 28 / targetSdk 35  
**Inspired by:** [Search](https://github.com/driceroland/Search) / [driceroland/Search](https://github.com/driceroland/Search) (MIT, Office Commun)  
**Working specs:** `docs/design.md`, `docs/trd.md`; source specs in `docs/requirements/` (`Design.md`, `Upgrade.md`, `Performance-v1.2.md`, `Features-v1.2.md`, `Design-v1.2.md`, plus originals).

---

## 1. Product Vision & Principles

`Cobweb` is a small, fast, quiet, local-first Android browser built on Android System WebView. It has no accounts, no feeds, no AI sidebar, no telemetry, and no bundled Chromium. Everything the user needs — ad/tracker blocking, element hiding, reading mode, sleeping/archived tabs, spaces, pin folders, offline pages, local backup — works out of the box.

1. **Zero bloat, zero noise:** No news feeds, shopping widgets, wallets, sponsored tiles, or mandatory sign-in.
2. **Engine already on device:** Android System WebView keeps the APK small and idle memory low.
3. **Privacy by default:** Private tabs are memory-only; zero telemetry/analytics; search suggestions off by default and never sent from Private tabs; cleartext blocked by default; OS backups exclude browsing data.
4. **Built-in essentials:** Shield, Curtain, Reading Mode, sleeping/archived tabs, downloads with notifications, offline pages, Link Peek, and local backup work with no extensions.
5. **One-handed ergonomics:** Single `52.dp` bottom pill, bottom sheets, and swipe gestures in thumb reach.
6. **Calm, honest state:** Accurate private-mode chrome, per-tab blocked counts, explicit HTTP/SSL/owner warnings.
7. **Safe upgrades:** Every schema change uses an explicit Room `Migration`; no destructive fallback.

---

## 2. Licensing & Brand Requirements

- **Name / package / logo preserved:** **Cobweb** (`com.cobweb.browser`), original 🕸️ spiderweb vector adaptive launcher icon + monochrome variant, MIT license for project code, Mozilla Readability.js Apache 2.0 notice, Search inspiration attribution. No reuse of "Search" / Office Commun branding.
- Original requirement documents and v1.1 / v1.2 specs are archived in `docs/requirements/`.

---

## 3. Target Users

- **Minimalist mobile users** who want a quiet, fast browser without feeds or bloat.
- **Tab organisers** using Spaces, pinned folders, nested bookmarks, lazy/sleeping tabs, archived tabs, and Split View on tablets.
- **Privacy-conscious users** wanting memory-only Private tabs, no key leaks, per-host cookie control, cleartext blocking, and zero telemetry.
- **Mid-range / low-RAM device users** benefiting from lazy tabs, sleeping tabs, async WebView startup, memory-pressure trimming and lightweight native UI.

---

## 4. Non-Goals (out of scope)

- No Chromium bundle or WebExtension runtime.
- No built-in AI assistant / summarizer.
- No proprietary cloud account/backend; optional backup uses local JSON + user-chosen SAF folder.
- No news feed, rewards, VPN, wallet, or silent self-update.
- No telemetry, analytics or crash-reporting SDKs.

---

## 5. Feature Requirements

### P0 — Security, Privacy & Core Reliability

| ID | Feature | Acceptance Criteria |
| --- | --- | --- |
| **P0-1** | **Hardened cleartext & backup rules** | Manifest sets `usesCleartextTraffic="false"` and `networkSecurityConfig`; base cleartext disabled except localhost/127.0.0.1. With HTTPS-first, HTTP loads require explicit opt-in interstitial; confirming explains and opens the HTTP URL in the external browser (`ACTION_VIEW`) — never silently downgrades inside Cobweb. `fullBackupContent` + `dataExtractionRules` exclude DB, DataStore, thumbnails, favicons, offline pages, shield cache, shared prefs and WebView data. |
| **P0-2** | **Private tabs memory-only** | Private tabs live only in `BrowserViewModel` memory; never inserted into Room, history, thumbnails, or suggestions. Purged on close, task removal/app finish, and app startup (including legacy v1 private rows). Private flag forces `FLAG_SECURE` when enabled. Private tabs never read/write persisted site settings, hidden elements, cookies, caches or shield cache. |
| **P0-3** | **Zero-keystroke-leak omnibox** | Local-first suggestions (open tabs → bookmarks → history → local `/commands`). `suggestionsEnabled` off by default; when enabled, sensitive input is locally filtered; **never** sends keystrokes or queries to a search-suggest endpoint from Private tabs. |
| **P0-4** | **Fullscreen spoofing protection** | Fullscreen video shows a brief calm overlay: `"Swipe down or press Back to exit fullscreen"`; Back/down gesture exits fullscreen reliably. |
| **P0-5** | **Room migration discipline** | Schema v2 adds `tabs.folder`, `hidden_elements.enabled`, and tables `archived_tabs`, `offline_pages` via explicit `MIGRATION_1_2`; `fallbackToDestructiveMigration()` removed. |

### P1 — Core Browser Improvements

| ID | Feature | Acceptance Criteria |
| --- | --- | --- |
| **P1-1** | **Updatable Shield & redirect/tracking cleanup** | `ShieldEngine` loads bundled fallback list then refreshes from configured HTTPS URL on user command or weekly on unmetered Wi-Fi; cached copy persisted safely. Per-tab blocked count shown in site card/pill. `UrlSanitizer` unwraps common redirect wrappers (bounded depth) and strips cross-site tracking query params before navigation. |
| **P1-2** | **Per-site cookie manager** | Site card lists cookie names for the active host, allows one-tap clear of cookies/localStorage/sessionStorage/origin data, and exposes a global block-third-party-cookies toggle. Private tabs show empty/unavailable state and skip persisted data. |
| **P1-3** | **Smarter Curtain** | Picker bar, preview, confirm and Undo snackbar; per-site rules list (`CurtainRulesSheet`) with enable/disable, delete, clear-all and sanitized custom CSS. Rules inject before first paint via document-start script with fallback. Private tabs refuse persisted editing and apply transient CSS only to the private view. |
| **P1-4** | **Tab lifecycle & Archived Tabs** | Lazy tabs, sleeping tabs with snapshot/scroll restore, multi-step undo for closed tabs, 30-day Archived Tabs list (restore/delete/clear). Private tabs are destroyed without artifacts. |
| **P1-5** | **Link Peek** | Long-press link shows compact Peek sheet with `Open in Tab` and `Close`; no background navigation before choice. |

### P2 — Power Features, Accessibility & Polish

| ID | Feature | Acceptance Criteria |
| --- | --- | --- |
| **P2-1** | **Pin folders & nested bookmarks** | Pinned shortcuts can belong to a folder path up to 3 levels (`FolderPath`), grouped on New Tab and editable via long-press; bookmarks support nested folders up to 3 levels. |
| **P2-2** | **Omnibox commands & shortcuts** | `/` commands: `/private`, `/reader`, `/hide`, `/history`, `/bookmarks`, `/downloads`, `/settings`, `/clear` with suggestions; site shortcuts such as `yt `, `w `, `g `, `ddg `, `gh ` search the query. Unknown commands show a calm error. |
| **P2-3** | **Enhanced local backup & folder sync** | Backup format v2 includes spaces, non-private tabs, bookmarks, site settings, hidden elements, pinned tabs and preferences; explicitly never private tabs. Optional SAF folder sync writes/reads `cobweb-backup.json` in a user-picked tree with persisted permission; UI shows last sync and folder label. |
| **P2-4** | **Download notifications & offline pages** | Downloads routed to Android `DownloadManager`; notification progress via `POST_NOTIFICATIONS` (requested only when a download starts) with pause/resume/retry/completion states; in-app Downloads list; open downloads with `FileProvider`/DownloadManager URI. Save Page for Offline captures HTML (size-capped) into app files, listed and openable offline; metadata in `offline_pages`. |
| **P2-5** | **Accessibility & adaptive layout** | WCAG ≥ 4.5:1 tokens; `48.dp` targets; TalkBack descriptions; Reader themes Light `#FAFAFB` / Sepia `#F4EFE6` / Dark `#141416`, high contrast, 85–150% scale, `640.dp` column, serif/sans, `Aa` popover, `1.6` line-height; darken pages option; system font scaling; tablet Split View for two tabs on wide screens with safe fallback. |
| **P2-6** | **One-handed gestures & pull-to-refresh** | Pill swipe left/right switches tabs (`onPillSwipe`, subtle haptics), swipe up opens Tab Switcher; safe pull-to-refresh only when enabled and page is at top, without consuming horizontal/tap gestures. |

### v1.2.0 — Performance, Features & Design Refresh

| ID | Feature | Acceptance Criteria |
| --- | --- | --- |
| **V12-1** | **Async WebView startup & off-main init** | `WebViewStartup` checks `WebViewCompat.isStartupFeatureSupported` and calls `WebViewCompat.startUpWebView()` on a background single-thread executor with `setShouldRunUiThreadStartUpTasks(false)` when supported, falling back to default init otherwise. `AppContainer.initialize` runs on `Dispatchers.IO`; debug builds enable StrictMode; UI/value models annotated `@Immutable`, lazy lists keyed with `contentType`. |
| **V12-2** | **Renderer resilience & memory trimming** | `BrowserWebViewClient.onRenderProcessGone` drops the crashed tab runtime from the pool and returns `true`; ViewModel clears tab load state, bumps `rendererEpoch`, and the host re-keys `AndroidView` so a fresh WebView reloads the tab URL. `MainActivity.onTrimMemory` forwards real pressure levels to `BrowserViewModel.trimMemory`, which trims WebView caches and prunes stale favicons/thumbnails without treating `TRIM_MEMORY_UI_HIDDEN` as pressure. |
| **V12-3** | **Bing, navigation & tab multi-select** | Adds Bing search engine (`https://www.bing.com/search?q=%s`) with OpenSearch JSON suggestions (`https://api.bing.com/osjson.aspx?query=%s`), engine label/badge helpers. Overflow menu gains **Back** and **Forward** (Forward enabled only when `canGoForward`). Tab switcher supports long-press/tap multi-select with `N selected`, Select all, Clear, Pin/Unpin selected, Close N, plus swipe-to-close. |
| **V12-4** | **Website permissions with honest OS-level disclosure** | `BrowserChromeClient` holds pending permission/geolocation requests; `WebPermissionPolicy` maps WebView resources (camera, microphone, geolocation) to runtime permissions and denies unsupported resources. `MainActivity` uses a dedicated launcher, grants only OS-granted resources, and delivers results to chrome clients. Site Card and Settings show an **App permissions** list with state, Allow (requests OS permission), and Open system settings; copy discloses Android grants are app-wide, not per-site. |
| **V12-5** | **Home omnibox, recent chips & responsive grids** | Home shows a prominent omnibox with active `EngineBadge` and **Go**; recent local-history chips (up to 6, deduplicated, hidden on Private); pinned grid up to 12 entries with 4 columns on phones and 6 at `≥600dp`. Tab switcher grid adapts 2/3/4 columns by width. Split View threshold lowered to `≥600dp`; Settings centered at max `720dp`. |
| **V12-6** | **Appearance, motion & download controls** | Opt-in Material You dynamic color (Android 12+, normal tabs only; mapped onto `CobwebColors` with `onAccentOverride`); **Reduce motion** preference combined with system `animator_duration_scale == 0` snaps pill/toggle/swipe animations and skips the Curtain preview delay. Settings adds **Reset settings to defaults** with confirmation (preserves Spaces, tabs, sync folder, Shield cache) and a download-location choice (`Downloads/Cobweb` or app external storage). Backup v2 round-trips the new preferences. |

### Retained Baseline Features

- Bottom omnibox pill with HTTPS-first, Space dot, progress hairline, scroll compact.
- Spaces with muted accents, create/delete/switch; pinned tiles with letter-badge fallback.
- Tab switcher Grid / Large Cards, tab search, What's Playing, Normal/Private segments, Spaces entry, + New Tab.
- Shield network-layer host-suffix blocker (bundled + updatable list), per-site toggle, default on.
- Reading Mode using bundled Readability.js; Find on Page; Picture-in-Picture with optional auto-PiP.
- Library with bookmarks, searchable history, downloads; local-only data.
- Settings grouped in seven concise sections; themes; darken pages; new-tab backdrop.
- Passwords/passkeys delegated to Android Credential Manager / Autofill.

---

## 6. Privacy & Data Guarantees

| Data | Storage | Leaves device? |
| --- | --- | --- |
| History, bookmarks, Spaces, non-private tabs, hidden elements, offline metadata, site settings | App-private Room SQLite v2 (`cobweb.db`) | Never |
| Private tabs, private session state | ViewModel memory only | Never |
| Preferences incl. sync folder URI, shield cache metadata | App-private DataStore | Never (except via user-exported backup) |
| Offline snapshots / thumbnails / favicons | App-private filesDir | Never (excluded from OS backup) |
| Shield blocklist cache | App-private file, bundled fallback | Refreshed over HTTPS from configured URL on command/weekly Wi-Fi only |
| Cookies & site data | Android System WebView (private tabs isolated/no-cache where supported, purged on close) | Only to owning site |
| HTTP opt-in confirmation | Native interstitial; confirmed HTTP URL handed to external browser | Explicit user action only |
| Passwords/passkeys | Android Credential Manager / OS Autofill | Never stored by Cobweb |
| Search suggestions | Off by default; never in Private tabs | Only to selected engine if user enables |
| Website permissions (camera, mic, location) | Android OS runtime grant (app-wide; Cobweb holds a pending WebView request only in memory and grants only OS-granted resources) | Never |
| Analytics / telemetry / crash reporting | Not collected | Never |
| OS cloud backup | Excluded by `backup_rules` and `data_extraction_rules` | Never |

Backup export/import v2 and optional SAF folder sync are entirely user-initiated; sync writes only a local `cobweb-backup.json` into the chosen document tree and never uploads anywhere. Camera, microphone and location are OS app-level runtime permissions requested only when a website asks; Android does not scope these grants per website, so the permission UI says so plainly and links to system settings to revoke. Optional Bing suggestions follow the same rules as other engines: off by default, never requested from Private tabs, and sensitive input is filtered locally.

---

## 7. Release Acceptance & Quality Targets

- `testDebugUnitTest` passes all 38 unit tests (URL sanitizer, commands, folder paths, backup, shield, curtain, classifier, suggestions incl. Bing, preferences defaults/reset, web permission policy).
- `assembleDebug` and signed R8 release `assembleRelease` succeed with resource shrinking (Baseline Profiles intentionally skipped: dependency not in the offline cache).
- Manifest contains `usesCleartextTraffic="false"`, backup rules, `POST_NOTIFICATIONS`, FileProvider; APK contains `page_bridge.js`, `curtain_*.js`, `readability.js`, blocklist fallback, `ic_stat_cobweb`.
- Room v2 migration explicit; no destructive fallback in source.
- Cold start (including `startUpWebView`), renderer-death recovery, memory-trim behavior, sheets, private flow, downloads, runtime web permissions, dynamic color, and reduced motion remain to be verified on a physical device/emulator when available; verification here is JVM tests + assembly + signature + static review, documented in `docs/BUILD_REPORT.md`.
- Release version `1.2.0` (versionCode `3`) installs as an update over v1.1.0/v1.0.0 using the same signing key; DB schema stays at version 2 (no migration needed), new preferences default safely, and `FLAG_SECURE`, WebView settings, and Room data are preserved.
