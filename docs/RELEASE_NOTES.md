# Cobweb 🕸️ v1.1.0

Cobweb v1.1.0 is a privacy, security, and usability upgrade to v1.0.0. Same package (`com.cobweb.browser`), same 🕸️ spiderweb mark, still small, quiet, local-first, account-free, and telemetry-free.

## Security & privacy

- **Cleartext traffic hardened:** `usesCleartextTraffic="false"` and a strict network security config. When HTTPS-first is active, HTTP loads show an explicit opt-in interstitial; confirming opens the HTTP URL in your external browser rather than silently downgrading Cobweb.
- **Private tabs are memory-only:** never written to Room/history/thumbnails, purged on close, task removal, and startup (including legacy v1 private rows). Private tabs never read or write persisted site settings, hidden elements, cookies, caches, or shield cache. `FLAG_SECURE` protection retained.
- **Zero-keystroke-leak omnibox:** local suggestions first (open tabs → bookmarks → history → commands); remote suggestions remain off by default and are never requested from Private tabs.
- **Backup exclusions:** OS backup/transfer rules exclude the database, DataStore preferences, thumbnails, favicons, offline pages, shield cache, shared prefs, and WebView data.
- **Fullscreen spoofing warning:** a brief overlay pill — `"Swipe down or press Back to exit fullscreen"` — appears when a page enters fullscreen video.

## Browser improvements

- **Redesigned bottom omnibox pill:** `52.dp` pill with four idle controls, domain-only text, `2.dp` progress hairline, swipe left/right to switch tabs, swipe up to open the tab switcher, and safe pull-to-refresh.
- **Exact Design-system theme:** semantic Light / Dark / Private tokens, eight-role type scale, 4/8 spacing, 150–220ms motion, `48.dp` touch targets.
- **Updatable Shield & tracking cleanup:** bundled fallback blocklist plus HTTPS list refresh on command or weekly on Wi-Fi, per-tab blocked count, third-party cookie toggle, and `UrlSanitizer` redirect unwrapping + tracking-parameter stripping.
- **Curtain upgrades:** preview bar, Undo snackbar, per-site rules list with enable/disable/remove/clear and sanitized custom CSS.
- **Site Card & cookies:** grouped Privacy/Appearance controls, per-host cookie names with one-tap clear, keep-awake, zoom and reader actions.
- **Tab lifecycle:** lazy/sleeping tabs, multi-step undo close, 30-day Archived Tabs list, What's Playing row, auto-PiP, and tablet Split View on wide screens.
- **Link Peek:** long-press a link for a compact preview with `Open in Tab` / `Close`.
- **New Tab & organization:** quiet New Tab with pinned tiles, pin folders (up to 3 levels), nested bookmarks (up to 3 levels), and Spaces row above the omnibox; `SpacesSheet` for managing Spaces.
- **Omnibox power:** `/private`, `/reader`, `/hide`, `/history`, `/bookmarks`, `/downloads`, `/settings`, `/clear` commands and `yt `, `w `, `g `, `ddg `, `gh ` shortcuts.
- **Backup v2 & folder sync:** export/import now covers Spaces, non-private tabs, bookmarks, site settings, hidden elements and preferences, plus optional local Storage Access Framework folder sync (`cobweb-backup.json`).
- **Downloads & offline:** download notifications with progress/pause/resume/retry/completion (`POST_NOTIFICATIONS` + `FileProvider`) and **Save Page for Offline**.
- **Reader Mode refresh:** Light `#FAFAFB` / Sepia `#F4EFE6` / Dark `#141416`, high contrast, 85–150% scale, serif/sans, `Aa` popover, `1.6` line-height, `640.dp` column.
- **Settings:** seven concise grouped sections covering General, Search, Privacy & Shield, Tabs, Appearance, Data & Backup, and About.
- **Schema migration:** Room DB v2 with explicit `MIGRATION_1_2` (no destructive fallback). Existing v1.0.0 data upgrades in place.

## Install

- Signed update-compatible release APK (`versionCode 2`, `versionName 1.1.0`) — install over v1.0.0 to keep data.
- Attached debug APK for sideload/testing, checksums, docs, and JUnit test results.
- Reminder: signing keystore is not committed; future releases must reuse the same keystore.

## Known limitations

- HTTP opt-in delegates the confirmed HTTP page to an external browser because platform cleartext is disabled for Cobweb.
- Android System WebView's cookie store is process-wide on WebView builds without `MULTI_PROFILE`; Cobweb falls back to non-persistent/no-cache private WebViews and memory-only private tabs.
- Device-level runtime verification was not possible in this build environment (no emulator/device); verification is unit tests + APK assembly/signing + static review. See `docs/BUILD_REPORT.md`.
