# Cobweb Browser — Upgrade Roadmap & Implementation Prompt

> Target app: **Cobweb** (`com.cobweb.browser` v1.0.0)  
> Stack: Kotlin 2.0.21 · Jetpack Compose (Material 3) · AndroidX WebKit (`WebView`) · Room (`cobweb.db`) · Preferences DataStore (`cobweb_preferences`) · minSdk 28 / targetSdk 35  
> Inspirations: **Search** (`github.com/driceroland/Search`, MIT) by Office Commun, plus privacy, security, and usability principles from modern browser standards.

---

## Part 1: Current Baseline (From v1.0.0)

Cobweb already includes a solid, local-first foundation:
- **Shield (`ShieldEngine`)**: Blocks domains from `assets/shield/blocklist_domains.txt` with global (`shield_default`) and per-site (`site_settings.shieldEnabled`) toggles.
- **Curtain (`CurtainManager`)**: Interactive element picker (`assets/js/curtain_picker.js`), `WebViewCompat.addWebMessageListener("cobwebCurtain")`, and persistent per-host CSS rules in `hidden_elements`.
- **Reader Mode (`ReaderModeController`)**: `Readability.js` extraction rendered in `ReaderOverlay` with theme, serif, and font-scale controls.
- **Private Browsing (`PrivateSessionManager`)**: `MULTI_PROFILE` (`cobweb_private`), `isPrivate` tab flag, excluded from history, plus `private_screenshot_protection`.
- **Sleeping Tabs & Media**: Periodic `startSleepingTabsLoop` (`sleeping_timeout_minutes`), keep-awake toggle, fullscreen video overlay, and Picture-in-Picture (PiP).
- **Storage & Backup**: Room tables (`tabs`, `spaces`, `bookmarks`, `history`, `site_settings`, `hidden_elements`), DataStore preferences, and `LocalBackupManager` (`cobweb-backup-*`).

---

## Part 2: Prioritized Upgrades

### P0 — Security, Privacy & Stability Fixes (Do First)
1. **Harden Cleartext Traffic & Backup Rules**
   - Restrict `usesCleartextTraffic="true"` via `networkSecurityConfig` so HTTP loads require explicit user opt-in when `https_first` is active (showing a calm interstitial instead of silently downgrading).
   - Add explicit `fullBackupContent` and `dataExtractionRules` rules excluding `history`, `tabs` where `isPrivate = 1`, and session caches from OS cloud backups.
2. **Verify Private Mode Zero-Trace Guarantee**
   - Ensure private tabs (`isPrivate = 1`), favicons, thumbnails, and WebView caches are purged on app close, task removal, and crash recovery.
   - Never persist private tab entries to `history` or `tabs` on disk (keep private tabs in memory only, or purge reliably on process start).
3. **Zero-Keystroke-Leak Omnibox**
   - Follow **Search**'s default: autocomplete strictly from local `history`, `bookmarks`, and open `tabs` first. Keep `suggestions_enabled` **off by default** and never send typed keystrokes to a search engine while in a Private tab.
4. **Fullscreen UI-Spoofing Protection**
   - Display a brief, subtle overlay pill (`"Swipe down or press Back to exit fullscreen"`) whenever a page enters fullscreen mode so malicious sites cannot imitate Cobweb's chrome or address bar.

### P1 — Core Browser Improvements (High User Impact)
5. **Updatable Shield Filter Lists & Link Tracking Stripping**
   - Replace the static `assets/shield/blocklist_domains.txt` with a versioned, locally cached filter engine that can refresh blocklists over HTTPS on user command (or weekly Wi-Fi schedule) without an app release.
   - Add **query-parameter stripping** before navigation to remove known cross-site tracking parameters (e.g., `utm_*`, `fbclid`, `gclid`, `mc_cid`, `igshid`) and unwrap redirect links.
   - Track and display a live per-tab blocked count inside `SiteCardSheet`.
6. **Per-Site Cookie Manager & Site Controls**
   - Add a **Cookies & Storage** row in `SiteCardSheet` allowing users to view cookie count/names for the current host, selectively clear that single site's cookies/localStorage, or toggle third-party cookies.
   - Add **Per-site custom CSS** (extending Curtain's `<style id="__cobweb_curtain_style">` injector) so power users can paste a few lines of CSS to restyle noisy sites.
7. **Smarter Curtain (Hide Anything) Workflow**
   - Immediately after hiding an element, show a transient **Undo** toast/snackbar to revert the rule in one tap.
   - Display the active hidden-element count for the current host inside `SiteCardSheet`, with a clean list screen to inspect, toggle, or delete individual CSS selectors.
8. **Tab Lifecycle & Archived Tabs (Inspired by Search)**
   - **Lazy session restore**: Restore open tabs immediately in the tab switcher without loading their WebViews until tapped, drastically lowering RAM and startup cost.
   - **Archived Tabs**: Instead of permanently closing idle tabs when `sleeping_timeout_minutes` triggers, optionally archive them into `History › Archived Tabs` for 30 days.
   - **Undo Close Tab**: Keep a multi-step undo stack for recently closed tabs.
   - **What's Playing indicator**: Surface a compact pause/jump-to-tab control when another tab is playing audio or video.
   - **Auto-PiP on tab/app leave**: When leaving a tab with active fullscreen/playing video, offer or automatically trigger PiP.
9. **Link Peek Sheet**
   - Long-pressing a link (or tapping external links when configured) opens a lightweight **Peek** bottom sheet over the current page without creating a full tab clutter entry, with one-tap **"Open in Tab"** and **"Close"**.

### P2 — Power Features, Accessibility & Polish
10. **Pin Folders & Nested Bookmarks**
    - Allow organizing pinned shortcuts on `NewTabScreen` and bookmarks in `BookmarksSheet` into folders (up to 3 levels deep).
11. **Address Bar Commands**
    - Add lightweight `/` or keyword commands in `OmniboxEditing` (e.g., `/private`, `/reader`, `/hide`, `/history`, `/bookmarks`, `/downloads`, `/settings`, `/clear`) and site search shortcuts (e.g., `yt <query>`, `w <query>`).
12. **Enhanced Local Backup & Folder Sync**
    - Upgrade `LocalBackupManager` to export/import a single versioned JSON archive covering `spaces`, `tabs` (non-private), `bookmarks`, `site_settings`, `hidden_elements`, and preferences.
    - Add optional **Folder Sync** using Android's Storage Access Framework (SAF) so users can point Cobweb at a Syncthing/Nextcloud/local folder with zero proprietary servers.
13. **Download Notifications & Offline Page Save**
    - Wire your existing `POST_NOTIFICATIONS` permission to real download progress, pause/resume, and completion notifications.
    - Add **Save Page for Offline** (Reader snapshot or MHTML) for unreliable mobile connections.
14. **Accessibility & Adaptive Layout**
    - Add complete `contentDescription` labels on all icon-only controls (`BottomOmniboxPill`, `CurtainBar`, `TabSwitcherSheet`).
    - Respect system font scaling, enforce `48.dp` minimum touch targets, add a high-contrast theme in `ReaderOverlay`, and support optional **Darken light pages** in dark mode.
    - Add tablet/foldable **Split View** (2 pages side by side) when window width class is `Expanded`.
15. **One-Handed Gestures**
    - Swipe left/right on `BottomOmniboxPill` to switch adjacent tabs in the active Space.
    - Swipe up on `BottomOmniboxPill` to open `TabSwitcherSheet`.
    - Pull-to-refresh on `WebViewHost` (disabled safely when scrolling inside inner elements or Canvas apps).

---

## Part 3: Ready-to-Use Coding Agent Prompt

Copy and paste the prompt below into your coding assistant when working in the Cobweb repository:

```text
You are upgrading Cobweb (com.cobweb.browser), an Android privacy-first web browser built with Kotlin 2.0.21, Jetpack Compose (Material 3), AndroidX WebKit (WebView), Room (cobweb.db), and Preferences DataStore (cobweb_preferences).

Follow these architectural and product principles (inspired by driceroland/Search):
- Keep the app small, fast, local-first, and account-free. Zero telemetry, zero analytics, zero unsolicited network requests.
- Autocomplete from local history/bookmarks/open tabs first. Never transmit keystrokes to remote suggestion APIs in Private tabs or when suggestions are disabled.
- Make every new database change a proper Room Migration (do not use destructive fallback).
- Keep all UI strings calm, concise, and free of promotional copy.
- Maintain WCAG >= 4.5:1 contrast, 48.dp minimum touch targets, and TalkBack contentDescription labels on all icon buttons.

Implement the following upgrades in clean, reviewable steps (finish and verify compilation after each step):

1. Security & Private Mode Hardening
   - Update networkSecurityConfig and manifest rules to respect https_first and warn clearly before HTTP downgrade.
   - Exclude private browsing artifacts and history from Android Auto Backup (fullBackupContent / dataExtractionRules).
   - Ensure Private tabs never persist to Room or leak favicons/history on process death or crash.
   - Add a brief fullscreen exit warning pill when WebView enters fullscreen mode.

2. Shield v2 & Tracking-Parameter Stripping
   - Add a pure Kotlin UrlSanitizer that strips common tracking query parameters (utm_*, fbclid, gclid, igshid, mc_cid, mc_eid) on navigation.
   - Extend ShieldEngine to support loading a user-refreshable blocklist file from internal storage (falling back to assets/shield/blocklist_domains.txt) and expose a per-tab blocked-request counter.

3. Curtain Undo & Rule Manager + Per-Site CSS
   - Show an Undo snackbar immediately after hiding an element via Curtain.
   - Add a Curtain rules list sheet reachable from SiteCardSheet showing active selectors for the current host, with delete and optional custom CSS editing.

4. Per-Site Cookie Control
   - Add a per-host cookie count/clear action inside SiteCardSheet using WebView CookieManager without wiping logins for unrelated domains.

5. Lazy Tab Restore, Undo Close & Archived Tabs
   - Restore tabs lazily (instantiate WebView only when activated).
   - Add a multi-step undo stack for recently closed tabs.
   - Add an Archived Tabs section in HistorySheet for auto-archived idle tabs (30-day retention).

6. Link Peek Sheet & One-Handed Gestures
   - Add a Peek modal sheet for opening links temporarily over the current tab, with "Open in Tab" and "Close".
   - Add horizontal swipe on BottomOmniboxPill to switch tabs and swipe up to open TabSwitcherSheet.

7. Omnibox Commands & Download Notifications
   - Support quick commands in OmniboxEditing (/private, /reader, /hide, /history, /bookmarks, /downloads, /settings).
   - Use POST_NOTIFICATIONS to show real download progress and completion notifications with open/share actions via FileProvider.

8. Versioned Local Backup
   - Extend LocalBackupManager to export/import a single versioned JSON containing spaces, bookmarks, site_settings, hidden_elements, and preferences.

Before writing code, inspect the existing repository structure and list the exact files you will modify for Step 1.
```

---

## Sources & References
- **Search Browser** (`driceroland/Search`, MIT) — https://github.com/driceroland/Search & https://searchbrowser.app/
- **Browser Security** (Wikipedia) — https://en.wikipedia.org/wiki/Browser_security
- **Private Browsing** (Wikipedia) — https://en.wikipedia.org/wiki/Private_browsing
- **Internet Privacy & Tracking** (Wikipedia) — https://en.wikipedia.org/wiki/Internet_privacy
- **HTTP Cookies** (Wikipedia) — https://en.wikipedia.org/wiki/HTTP_cookie
- **Mobile Web** (Wikipedia) — https://en.wikipedia.org/wiki/Mobile_web
- **Comparison of Web Browsers** (Wikipedia) — https://en.wikipedia.org/wiki/Comparison_of_web_browsers
