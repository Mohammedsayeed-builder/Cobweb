# Product Requirements Document (PRD)

**Project:** `[App Name]` (placeholder — pick an original name and icon; do not reuse "Search" or Office Commun's branding)  
**Platform:** Android (Phone primary; Tablet & Foldable responsive layout)  
**Reference Inspiration:** [Search Browser](https://searchbrowser.app/) / [driceroland/Search](https://github.com/driceroland/Search) (MIT License)  
**Status:** Ready for Engineering Implementation  

---

## 1. Product Vision & Principles

`[App Name]` is a small, fast, quiet web browser for Android built around the same philosophy as **Search**: *a tool with nothing in the way*. It uses the platform's built-in rendering engine (Android System WebView, mirroring Search's use of macOS/iOS WebKit) so the app stays lightweight, launches fast, blocks ads and trackers before they load, and avoids accounts, feeds, AI sidebars, or telemetry.

### Core Principles
1. **Zero bloat, zero noise:** No news feeds, shopping widgets, crypto wallets, sponsored tiles, or mandatory sign-in screens.
2. **Engine already on the device:** Built on Android System WebView rather than bundling Chromium, targeting a minimal APK footprint and low idle memory.
3. **Privacy by default:** No analytics, no telemetry, no crash reports sent to a developer server, and search suggestions disabled until the user opts in.
4. **Built-in essentials:** Ad/tracker blocking, per-site element hiding, reading mode, sleeping tabs, and Picture-in-Picture work out of the box with no extensions required.
5. **One-handed mobile ergonomics:** Bottom-anchored address pill and sheet-based tab switcher modeled after Search's iPhone beta rather than shrinking a desktop sidebar onto a phone screen.

---

## 2. Licensing & Brand Requirements

The reference repository `driceroland/Search` is released under the **MIT License**, which permits studying, adapting, and porting its concepts and logic. However, the repository README explicitly states that the name **"Search"** and the **app icon** belong to Office Commun and asks forks to rename before distributing.

- **Required:** Choose an original app name (`[App Name]`), application ID (`com.[yourdomain].[appname]`), and vector launcher icon before any public release.
- **Required:** Preserve MIT attribution notices if any code/algorithms/filter assets from MIT-licensed sources are directly adapted.

---

## 3. Target Users & Key Scenarios

- **Minimalist mobile users** frustrated by heavy, ad-filled mobile browsers who want instant page loads and clean reading.
- **Power tab organizers** migrating from Arc/Search/Zen who rely on **Spaces**, **Pinned sites**, and **Tab Groups** to separate work, reading, and personal tabs.
- **Privacy-conscious users** who want trackers blocked automatically, private tabs that leave no cookies or history behind, and zero background telemetry.
- **Mid-range / low-RAM Android device users** who benefit directly from lazy tab loading and aggressive tab sleeping.

---

## 4. Non-Goals (Explicitly Out of Scope for v1)

To keep the app tiny, fast, and maintainable, the following are **excluded** from v1.0:
- **No Chrome/WebExtension runtime:** Android System WebView does not support `chrome.*` extension APIs.
- **No built-in AI assistant / chatbot / summarizer.**
- **No proprietary cloud account or custom sync backend** (all data stays on-device; optional encrypted export/import covers backup).
- **No custom C++/Chromium fork.**
- **No news feed, rewards program, VPN, or built-in wallet.**

---

## 5. Feature Requirements Matrix

### Phase 1 — Core MVP (P0)
Must be complete, stable, and verified on a real Android device or emulator before moving to Phase 2.

| ID | Feature | User Story & Acceptance Criteria |
| --- | --- | --- |
| **F-01** | **Single Bottom Omnibox Pill** | One unified field at the bottom of the screen accepts URLs (`example.com`, `https://...`) or search terms. Auto-upgrades bare hostnames to HTTPS first. Displays subtle secure/insecure indicator, loading progress hairline, and domain title when resting. |
| **F-02** | **Engine Switching & Optional Suggestions** | User can pick default search engine (DuckDuckGo, Google, Brave Search, Kagi, or custom URL template). Search suggestions are **off by default**; when enabled, queries resembling URLs, file paths, emails, or secret keys are filtered out locally before sending. |
| **F-03** | **Lazy Tabs & Tab Switcher Sheet** | All open tabs live as lightweight database records (`url`, `title`, `favicon`, `spaceId`, `isPinned`). Opening the tab sheet shows tabs as a **Grid** or **Large Cards** (user toggle). Only the active tab is required to hold a live WebView. |
| **F-04** | **Spaces & Pinned Shortcuts** | Users can create named **Spaces** (e.g., Personal, Work), each with a distinct accent color. Each Space holds its own **Pinned** sites (rendered as compact icon/letter tiles) and regular tabs. Swiping horizontally on the bottom pill or tapping Space indicators switches Spaces smoothly. |
| **F-05** | **Tab Navigation & Undo Close** | Back/forward gestures (integrated with Android Predictive Back), pull-to-refresh, reload, duplicate tab, share URL, paste-and-go, and an **Undo Close Tab** snackbar (plus reopening recently closed tabs from history/switcher). |
| **F-06** | **Bookmarks & Local History** | Searchable local-only bookmarks (add/edit/delete/reorder) and searchable browsing history (grouped by date, swipe to delete, clear range or clear all). Zero history recorded in Private tabs. |
| **F-07** | **Downloads Manager** | Intercepts downloadable files via Android `DownloadManager`, shows progress/completion, and provides a clean in-app Downloads panel to open, share, or delete saved files. |

### Phase 2 — Signature "Search" Features (P1)

| ID | Feature | User Story & Acceptance Criteria |
| --- | --- | --- |
| **F-08** | **Shield (Built-in Ad & Tracker Blocker)** | On by default with a per-site toggle inside the bottom pill's site card. Blocks known third-party ad/tracker domains at the network layer before download using `shouldInterceptRequest()`. Tracks session blocked count per site (optional subtle indicator). |
| **F-09** | **Curtain ("Hide Anything" Element Zapper)** | User taps **Hide Element** from the site menu, taps any annoying cookie banner, newsletter modal, or sidebar on the page, and confirms removal. The app stores the generated CSS selector for that domain and injects `display: none !important` on future visits. Users can view and **Undo / Clear Hidden Elements** per site. |
| **F-10** | **Sleeping Tabs** | Inactive tabs not viewed for a configurable timeout (default: 30 minutes) release their underlying WebView memory while retaining URL, title, thumbnail/snapshot, and scroll position. Selecting a sleeping tab restores it seamlessly. Users can mark specific sites as **Keep Awake**. |
| **F-11** | **Reading Mode** | One-tap clean article view powered by bundled `Readability.js`. Strips navbars, ads, and overlays; displays clean typography with light/sepia/dark theme and adjustable text size. |
| **F-12** | **Private Tabs** | Dedicated private mode with isolated/ephemeral session cookies and storage. No history entries, no search suggestions, no saved form data, no cached files retained after closing private tabs. |
| **F-13** | **Floating Video (Picture-in-Picture)** | When a video plays fullscreen or the user taps PiP, leaving the app transitions smoothly into Android Picture-in-Picture mode so playback continues in a floating window. |
| **F-14** | **Find on Page** | Compact inline search bar with match counter (`2 of 7`), previous/next jumps, and match-case toggle. |

### Phase 3 — Polish, Security & Power Features (P2)

| ID | Feature | User Story & Acceptance Criteria |
| --- | --- | --- |
| **F-15** | **Themes & Page Darkening** | Light, Dark, and Follow System themes. Optional **Darken Light Pages** toggle when in dark mode. Optional calm New Tab backdrop (solid color, subtle gradient, or user-chosen image). |
| **F-16** | **Passwords & Passkeys** | Integration with Android **Credential Manager API** so system password managers (Google Password Manager, Bitwarden, 1Password, etc.) and passkeys work natively under focused fields—never auto-filling without user action. |
| **F-17** | **Per-Site Controls** | Per-site zoom level, desktop site mode toggle, JavaScript toggle, Shield toggle, Curtain hidden selector list, and optional custom per-site CSS snippet. |
| **F-18** | **Tab Groups & Auto-Close** | Collapsible named tab groups inside a Space, plus optional auto-close policy for stale non-pinned tabs (Never / 1 day / 7 days / 30 days). |
| **F-19** | **Tablet / Foldable Split View** | On screens with width `>= 600dp` (tablets/foldables in landscape), allow placing two tabs side by side with a draggable divider and focus indicator. |
| **F-20** | **Local Backup / Export** | Export/import bookmarks, spaces, pins, and hidden-element CSS rules as a portable local JSON file (no server involved). |

---

## 6. Privacy & Data Guarantees

| Data Category | Storage Location | Leaves Device? |
| --- | --- | --- |
| History, Bookmarks, Spaces, Tabs | App-private Room SQLite database | Never |
| Hidden Elements (`Curtain` CSS) | App-private Room SQLite database | Never |
| Cookies & Site Data | WebView store (cleared on demand / per private session) | Only to the owning website |
| Passwords & Passkeys | Delegated to Android Credential Manager / OS autofill | Never stored in plaintext by app |
| Search Suggestions | Off by default | Only to selected search engine when enabled |
| Analytics / Telemetry | Not collected | Never |

---

## 7. Release Acceptance & Quality Targets

- **Cold launch to interactive omnibox:** Fast enough to feel instantaneous on mid-range Android devices (no heavy database/filter-list blocking on main thread).
- **APK footprint:** Lean native Android build using System WebView (target no bundled Chromium binary).
- **Memory discipline:** Only active tab (plus at most 1–2 warm recent tabs) holds a live `WebView`; sleeping tabs must release WebView memory cleanly.
- **Zero-crash core flows:** All edge cases handled gracefully (offline/no-network error page, SSL warnings, `intent://` / `tel:` / `mailto:` external app links, file uploads via `onShowFileChooser`, camera/location permission prompts tied to WebView origins).
- **Play-safe / sideload-safe:** Signed release APK/AAB works on Android 9+ (`minSdk 28`) through latest Android release.
