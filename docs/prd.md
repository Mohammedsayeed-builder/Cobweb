# Product Requirements Document (PRD)

**Project:** `Cobweb` — Quiet, Minimal Android Browser  
**Version:** v1.1.0 (upgrade from v1.0.0 baseline) · `com.cobweb.browser`  
**Platform:** Android (Phone primary; Tablet / Foldable Split View) · minSdk 28 / targetSdk 35  
**Inspired by:** [Search](https://github.com/driceroland/Search) / [driceroland/Search](https://github.com/driceroland/Search) (MIT, Office Commun)  
**Working specs:** `docs/design.md`, `docs/trd.md`; source specs in `docs/requirements/` (`Design.md`, `Upgrade.md`, plus originals).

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
- Original requirement documents and new v1.1 specs are archived in `docs/requirements/`.

---

## 3. Target Users

- **Minimalist mobile users** who want a quiet, fast browser without feeds or bloat.
- **Tab organisers** using Spaces, pinned folders, nested bookmarks, lazy/sleeping tabs, archived tabs, and Split View on tablets.
- **Privacy-conscious users** wanting memory-only Private tabs, no key leaks, per-host cookie control, cleartext blocking, and zero telemetry.
- **Mid-range / low-RAM device users** benefiting from lazy tabs, sleeping tabs and lightweight native UI.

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
| Analytics / telemetry / crash reporting | Not collected | Never |
| OS cloud backup | Excluded by `backup_rules` and `data_extraction_rules` | Never |

Backup export/import v2 and optional SAF folder sync are entirely user-initiated; sync writes only a local `cobweb-backup.json` into the chosen document tree and never uploads anywhere.

---

## 7. Release Acceptance & Quality Targets

- `testDebugUnitTest` passes all unit tests (URL sanitizer, commands, folder paths, backup, shield, curtain, classifier, suggestions).
- `assembleDebug` and signed R8 release `assembleRelease` succeed with resource shrinking.
- Manifest contains `usesCleartextTraffic="false"`, backup rules, `POST_NOTIFICATIONS`, FileProvider; APK contains `page_bridge.js`, `curtain_*.js`, `readability.js`, blocklist fallback, `ic_stat_cobweb`.
- Room v2 migration explicit; no destructive fallback in source.
- Cold start, sheets, private flow, downloads, and device-level WebView behaviour remain to be verified on physical device/emulator when available; verification here is JVM tests + assembly + signature + static review, documented in `docs/BUILD_REPORT.md`.
- Release version `1.1.0` (versionCode `2`) installed as update over v1.0.0 using the same signing key; `FLAG_SECURE`, WebView settings, and Room migration preserve existing user data non-destructively.
