# Design System & UI/UX Specification (`design.md`)

**Project:** `Cobweb` — Quiet, Minimal Android Browser · **Version:** v1.2.0
**Design North Star:** *Nothing in the way.* The web page is the hero; chrome stays calm, sparse, and within thumb reach. Source spec: `docs/requirements/Design.md`.

---

## 1. Visual Philosophy

- **Tool, not a billboard:** Zero promotional badges, zero feeds, zero AI sidebars, zero decorative gradients or heavy shadows.
- **Content-first framing:** Full edge-to-edge WebView rendering. Chrome is reduced to a single floating bottom pill and transient sheets.
- **One-handed reach:** Primary controls — Site Card, tab switcher, overflow menu — live inside the `52.dp` `BottomOmniboxPill`. New Tab adds a quiet Spaces row directly above it.
- **Calm hierarchy:** Neutral surfaces + one hairline + one accent. Colour appears only through user Space accents, webpage content, and semantic status (Private `#A78BFA`, danger, success).
- **Honest state:** Private mode, Shield blocking, Curtain rules, and background audio are indicated subtly and truthfully, never loudly.
- **Static, fast new tab:** New-tab backdrops are static (drawn once) to avoid battery cost.

---

## 2. Colour Tokens (WCAG ≥ 4.5:1)

Implemented as `CobwebColors` in `ui/theme/Color.kt` and supplied via `LocalCobwebColors` / `cobwebPalette`. Composables never hard-code hex values.

| Token | Light | Dark | Private | Usage |
| :--- | :--- | :--- | :--- | :--- |
| `canvas` | `#FAFAFB` | `#111113` | `#141219` | Screen background & sheet base |
| `surface` | `#FFFFFF` | `#1A1A1E` | `#1D1926` | Omnibox pill, cards, grouped rows |
| `surfaceElevated` | `#F2F2F5` | `#232329` | `#262033` | Active tab tint, chips, segmented controls |
| `hairline` | `#E4E4E8` | `#2A2A32` | `#352D46` | `1.dp` borders and subtle dividers |
| `textPrimary` | `#141417` | `#F4F4F6` | `#F5F2FA` | Titles, active domain, primary body |
| `textSecondary` | `#63636B` | `#9E9EA8` | `#A99FBD` | URLs, metadata, helper labels |
| `textMuted` | `#8E8E98` | `#6E6E78` | `#7A7090` | Placeholders, disabled icons |
| `accent` | `#18181B` | `#F4F4F6` | `#A78BFA` | Focused outline, primary actions, toggles |
| `danger` | `#DC2626` | `#F87171` | `#F87171` | Destructive actions, TLS error interstitial |
| `success` | `#16A34A` | `#4ADE80` | `#4ADE80` | Verified HTTPS, saved confirmations |

**Space accent palette** (dots, left bars, faint tinted pills only): Graphite `#52525B`, Indigo `#6366F1`, Cobalt `#2563EB`, Teal `#0D9488`, Sage `#16A34A`, Amber `#D97706`, Coral `#E11D48`, Plum `#7C3AED`. Default active Space accent: Indigo. `SpaceAccents.entries` exposes the eight selectable pairs.

**Private mode:** Entire theme shifts to the deep-plum palette with lavender `#A78BFA` accent. The active private tab is never confusable with normal browsing.

---

## 3. Typography (`CobwebText`)

System sans-serif (`FontFamily.SansSerif`); `FontFamily.Serif` is reserved for Reader Mode.

| Role | Size / Line height | Weight | Tracking | Usage |
| :--- | :--- | :--- | :--- | :--- |
| `displayTitle` | `24sp / 30sp` | SemiBold 600 | `-0.4sp` | Settings / Library / Spaces headers |
| `pageTitle` | `16sp / 22sp` | Medium 500 | `-0.2sp` | Sheet titles, Reader header |
| `omniboxDomain` | `15sp / 20sp` | Medium 500 | `-0.1sp` | Idle `BottomOmniboxPill` domain |
| `rowTitle` | `15sp / 20sp` | Normal 400 | `0sp` | Tab titles, bookmarks, settings rows |
| `rowSubtitle` | `12sp / 16sp` | Normal 400 | `0sp` | Full URL, timestamps, helper text |
| `sectionLabel` | `11sp / 14sp` | SemiBold 600 | `+0.6sp` | Uppercase group headers |
| `badgeCount` | `11sp / 12sp` | SemiBold 600 | `0sp` | Tab count badge, Shield / Curtain counters |

Text scales naturally with Android font scale; fixed row heights are avoided where content can grow, and omnibox text is single-line ellipsized.

---

## 4. Spacing, Shape & Elevation

- **Grid:** `4.dp` / `8.dp` base; screen horizontal padding `16.dp`; section gap `24.dp`; card grid gap `12.dp`; row padding `12.dp` vertical / `16.dp` horizontal.
- **Minimum touch target:** `48.dp × 48.dp` for every tappable control (even when the visual glyph is `18–24.dp`).
- **Radii (`CobwebShapes`):**
  - `BottomOmniboxPill`: full capsule (`28.dp`).
  - Bottom sheets: `24.dp` top corners.
  - Tab cards / grouped containers: `16.dp`.
  - Pinned tiles / favicon squares / badges: `12.dp`.
  - Action chips / segmented pills: `10.dp`.
- **Elevation:** Flat `surface` with `1.dp hairline` border preferred over drop shadows. Bottom pill uses frosted `surface.copy(alpha = 0.88f)` glass feel with crisp opaque fallback via `frosted()`.

---

## 5. Screen Specifications

### 5.1 Browser Screen & `BottomOmniboxPill`
- **Viewport:** Full-bleed `WebView` behind transparent system bars.
- **Idle pill:** Height `52.dp`, horizontal margin `12.dp`, bottom padding `8.dp + navigationBars`.
  - **Left:** Site status / Shield icon in a `40.dp` visual zone with `48.dp` hit slop; `5.dp` semantic dot when trackers were blocked on this host or Curtain rules are active. Opens `SiteCardSheet`.
  - **Center:** Domain-only host label (`wikipedia.org`), never scheme, path, or query. Private tab shows small incognito glyph. Tap expands to editing.
  - **Right 1:** Tab count badge in a crisp `22.dp` rounded-square outline (`1.5.dp` stroke) with active Space count (`1–99` or `∞`). Opens `TabSwitcherSheet`.
  - **Right 2:** Overflow menu (`···`) → Reader Mode, Hide Element (Curtain), Share, Find on Page, Bookmark, Downloads, Settings.
- **Progress:** `2.dp` `LinearProgressIndicator` tucked along the very top inner edge of the pill.
- **Scroll behaviour:** Slides/compacts on downward scroll; restores on upward scroll; toggled via `pillCollapsed`.
- **Gestures:** Swipe left/right switches tabs in the current Space (`onPillSwipe` + subtle haptic tick on tick/handoff); swipe up opens `TabSwitcherSheet`; pull-to-refresh only when enabled and `WebView` is at scroll top (non-consuming gesture).
- **Editing state:** Rises above IME (`imePadding()`), expands full width with clear (`×`). Suggestions: local first (open tabs → bookmarks → history → `/commands`), separated by hairlines. Remote search suggestions appear only when `suggestionsEnabled` is on and **never** in Private tabs. `/` commands and `yt `/`w ` shortcuts are recognised via `OmniboxCommands`.

### 5.2 `NewTabScreen`
- **Backdrop:** Solid `canvas` (default), soft static gradient, or optional mural keyed by `newTabBackdrop`, drawn once with gentle vignette.
- **Breathing room:** Intentional upper whitespace; quiet `WebLogo` / Space label in muted ink.
- **Pinned shortcuts:** Up to 4-column grid of `PinnedTile`s (`56.dp` rounded squares, `16.dp` radius, favicon or monochrome letter badge + 1-line title). Supports **pin folders** (compact `2×2` preview grid, folder name, tap folder to open) and up to 3 folder levels. Long-press a tile edits its folder / unpins; no trend lists, news, or ads.
- **Spaces row:** Quiet horizontal row of Space pills above the bottom omnibox to switch Space in one thumb tap.
- **Zero results:** Calm single-line empty state.

### 5.3 `TabSwitcherSheet`
- **Header:** Active Space name (tap opens `SpacesSheet`), **What's Playing** row when audio/video is active (tap to switch, pause control), grid/list toggle, and search icon that expands the in-sheet filter. In selection mode the header becomes `N selected`, `Select all`, `Clear`.
- **Content:** Responsive Grid (`2/3/4` columns at `<480dp` / `≥480dp` / `≥720dp`) or Large Cards list via `tabViewMode`. Cards use `16.dp` radius, `1.dp` hairline, active Space accent border, favicon, truncated title, close (`×`); sleeping tabs are dimmed with a moon glyph and Private tabs are never thumbnailed.
- **Multi-select & gestures:** Long-press a card to enter selection mode (tap toggles selection); bottom bar offers `Pin selected`/`Unpin selected` and `Close (N)`. Horizontal **swipe-to-close** is enabled for individual cards when not selecting; reduced motion skips the slide animation.
- **Bottom bar (single row):** Spaces icon · `Normal | Private` segmented toggle · `+ New Tab` primary pill. Swipe up from omnibox opens this sheet; private segment opens a new private tab.

### 5.4 `SiteCardSheet` & `CurtainRulesSheet`
- **Header:** Favicon, domain (`pageTitle`), full URL preview, connection pill (`Private · HTTPS`, `Secure · HTTPS`, or `Not secure`). Action chips: `Reload`, `Bookmark`, `Desktop`, `Share`.
- **Privacy group:** Shield toggle with per-tab blocked count (`"Blocked N trackers on this site"`), JavaScript toggle, **Cookies & Storage** row showing per-host cookie names with one-tap `Clear site` (private tabs show empty state and refuse clearing persisted data).
- **Appearance & Tools group:** Zoom stepper (`− 100% +`), Reader Mode row, Curtain row (rule count badge opens `CurtainRulesSheet` with rule toggles, remove, custom CSS), Keep Site Awake toggle, Find on Page, Save Page Offline.
- **Private behaviour:** Site settings and Curtain controls are transient/applied only to the private tab; persisted rules, cookies and caches are never read or written.

### 5.5 `Curtain` ("Hide Anything")
- Interactive picker highlights tapped DOM candidates via dashed indigo (Space/Indigo `#6366F1`) overlay and floating `CurtainBar` with terse prompt and `Cancel`/`Hide` actions.
- After a tap, previews the sanitized selector briefly, hides it, and shows a single **Undo** snackbar (`"Hidden on this site · Undo"`). Undo restores the element and removes the rule. Rules can be toggled or deleted later in `CurtainRulesSheet`; custom CSS is sanitized and capped.

### 5.6 `LibraryContainer` (Bookmarks | History | Downloads)
- Unified sheet with segmented tabs `Bookmarks` · `History` · `Downloads`, instant search bar beneath, and calm single-line empty states.
- **History** includes an `Archived Tabs` filter chip (auto-archived idle tabs kept for 30 days; restore/delete/clear).
- **Downloads** rows show live progress, pause/resume/retry/delete, and open via `FileProvider`/`DownloadManager`. Offline saved pages appear as a filter/action and open inside Cobweb.
- **Bookmarks** support nested folders up to 3 levels (`FolderPath`), move/edit folder, delete, and open.

### 5.7 `ReaderOverlay`
- Fullscreen reader with exact themes: **Light `#FAFAFB`**, **Sepia `#F4EFE6`**, **Dark `#141416`**, plus high-contrast option.
- Centered column max width `640.dp`, `20.dp` phone padding, serif/sans toggle, `1.6×` line height, scale `85%–150%`.
- Compact `Aa` popover for theme, serif toggle, high contrast, and scale slider; minimal top bar with Back to Webpage.

### 5.8 `SettingsScreen`
Centered `720.dp` max-width sheet with seven grouped sections using `SectionLabel` + grouped rounded containers and stable `key`/`contentType` lazy items:
1. `SEARCH & OMNIBOX` — default search engine (DuckDuckGo, Google, Brave, Bing, Kagi, custom HTTPS template), suggestions off by default, custom template editor, address-bar command reference.
2. `PRIVACY & SECURITY` — Shield default, block third-party cookies, Shield list status + manual HTTPS update + custom list URL, private screenshot protection, HTTPS-first note, **App permissions** shortcut, clear history, clear private session data.
3. `APPEARANCE & ACCESSIBILITY` — theme (System / Light / Dark), opt-in **Dynamic color (Material You)** on Android 12+ (normal tabs only), **Reduce motion**, darken web pages, New Tab backdrop.
4. `TABS & BROWSING` — sleeping timeout, archive idle tabs, tab switcher Grid/List, Manage Spaces, pull-to-refresh, auto-PiP.
5. `DOWNLOADS & OFFLINE` — **Download location** (`Downloads/Cobweb` or app storage), Open downloads, Saved pages note.
6. `DATA, BACKUP & RESTORE` — export/import v2 local JSON backup, choose sync folder (SAF), sync now, restore from sync folder, last sync timestamp, **Reset settings to defaults** with confirmation dialog.
7. `ABOUT` — version (`BuildConfig.VERSION_NAME`), open-source licenses/attribution.

### 5.8a `Home` / `NewTabScreen` additions (v1.2.0)
- **Home omnibox:** Prominent pill with active `EngineBadge`, placeholder that adapts for Private, and a `52.dp` wide **Go** button (48 dp tall) that also submits via IME Go.
- **Recent chips:** Up to 6 deduplicated local-history domains in a horizontally scrollable chip row, hidden on Private tabs. Tapping opens the URL locally.
- **Pinned grid:** Up to 12 pinned entries/folders; **4 columns** on phones and **6 columns** at `≥600dp`; folders open the existing folder sheet.

### 5.8b `SiteCardSheet` permissions
- Adds an `APP PERMISSIONS · ALL SITES` group listing Camera, Microphone and Location with current grant state, an `Allow` action that requests the OS runtime permission, and `Open system settings`. Copy states plainly that grants apply to all sites on the device and are requested only when a site asks.

### 5.8c Responsive & adaptive layout (v1.2.0)
- Two-pane Split View threshold lowered to **`≥600dp`** window width, with responsive swatch/grid layouts above; phone layout remains single-column with bottom-reachable controls.
- Settings content caps at `720.dp` and centers on tablets/unfolded foldables.
- Renderer recovery re-keys the WebView host without disturbing surrounding sheets/omnibox.

### 5.9 `SpacesSheet`
- Header, one-line subtitle, list of Spaces with colour dot, tab count, active check, delete (when >1 Space), then `NEW SPACE` name field, an 8-accent swatch grid (`48.dp` targets), and `Create Space` primary pill.

### 5.10 Overlays
- **Fullscreen spoofing hint:** A subtle overlay pill at the top/safe area — `"Swipe down or press Back to exit fullscreen"` — shown for ~3 seconds when a page enters fullscreen video and dismissible/auto-exiting through Back/down gesture.
- **HTTP opt-in interstitial:** Calm sheet explaining HTTPS failed, with `Open over HTTP` (delegates confirmed HTTP URL to external browser via `ACTION_VIEW`) and `Cancel`.
- **SSL error interstitial:** Native blocking sheet; SSL errors are never proceeded.
- **Link Peek sheet:** Long-press link preview showing URL/domain with `Open in Tab` and `Close` — Entering a tab uses the link cleanly; no accidental load.

---

## 6. Motion & Haptics

- Short, crisp transitions (`150–220ms`) with cubic `FastOutSlowIn`-style ease; no bouncy animations.
- Haptic feedback: subtle tick/handoff when switching tabs via pill swipe, light haptic on Curtain enter/confirm and long-press actions; tab-close undo uses `TextHandleMove`-class light feedback where available. Haptics respect system settings.
- Sheet enter/exit is a gentle fade + subtle vertical slide; tab cards fade on close and undo restore.
- **Reduced motion:** `cobwebReducedMotion` combines the in-app **Reduce motion** preference with Android's system `animator_duration_scale == 0`. It snaps pill height and Normal/Private tab toggle color transitions, skips tab swipe-close animation, and removes the Curtain preview delay so hiding happens immediately.

---

## 7. Accessibility Checklist

- All interactive controls have a `48.dp` minimum hit target.
- Content descriptions on status/shield icon, tab count badge, close buttons, Space dots, sleeping indicator, What's Playing pause, and color swatches.
- Semantic roles (`Role.Button`, `Role.Tab`, etc.) and selectable/checked state where applicable.
- WCAG ≥ 4.5:1 contrast for all text, including Private palette and Reader themes.
- Font scaling supported; rows use `heightIn(min = ...)`, titles truncate/ellipsize, and Reader supports explicit `85%–150%` scaling plus high contrast.
- Darken web pages option uses WebKit algorithmic darkening only when supported; no JS injection.
- Reduce-motion respect: in-app preference plus system animator scale flips custom animations to snap/skip (pill, Normal/Private toggle, tab swipe-close, Curtain preview delay).
- **Dynamic color:** opt-in Material You tonal roles map onto Cobweb semantic tokens with `onAccentOverride` and `>=4.5:1` text roles; disabled automatically in Private tabs and unavailable below Android 12.
- **TalkBack additions:** Engine badge announces `"Search engine: <label>"`, history chips announce `"Open recent <host>"`, Home Go button is labelled, and permissions rows expose title/subtitle/state.
- Touch targets remain `>=48.dp` (including new Home Go, selection header actions, tab multi-select controls, permission Allow/System settings rows).
