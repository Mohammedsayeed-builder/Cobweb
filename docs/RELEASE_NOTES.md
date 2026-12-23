# Cobweb 🕸️ v1.0.0

First release of **Cobweb** — a small, fast, quiet, privacy-first native Android browser (Kotlin + Jetpack Compose + Android System WebView, minSdk 28 / Android 9+).

## Highlights

- 🕸️ Original **spiderweb** adaptive launcher icon and monochrome themed variant.
- Bottom floating omnibox pill with HTTPS-first, Space dot, swipe-to-switch Spaces, progress hairline, and scroll collapse.
- Lazy tabs, sleeping tabs with snapshots and scroll restore, Spaces, pinned shortcuts, Grid / Large Cards tab switcher, undo close.
- **Shield** ad & tracker blocker (network-layer, per-site toggle, blocked counter) and **Curtain** "Hide Anything" element zapper (persisted per-site CSS injected before first paint).
- **Reading Mode** powered by bundled Mozilla Readability.js, Private Tabs, Picture-in-Picture, Find on Page.
- Bookmarks, local history, Android `DownloadManager` panel, per-site controls, Themes, local JSON backup/export/import.
- Zero telemetry, zero accounts, zero bundled Chromium.

## Notes

- Private-mode isolation uses `androidx.webkit` `ProfileStore` (`MULTI_PROFILE`) when supported by the device's Android System WebView; otherwise it falls back to non-persistent/no-cache settings and clears cookies and site data on exit. `FLAG_SECURE` is applied while a private tab is active.
- Search suggestions are **off by default** and never sent from private tabs.
- Built with [Search](https://github.com/driceroland/Search) (MIT) as architectural inspiration and Mozilla Readability.js (Apache 2.0); see `THIRD_PARTY_NOTICES.md`.
