# Cobweb Browser — Design System & UI Specification

> Inspired directly by **Search** (`github.com/driceroland/Search`, MIT) by Office Commun — adapted for Android, Jetpack Compose, and Material 3.

---

## 1. Core Design Philosophy

**"A quiet browser."**  
The browser is a tool, not a destination. Chrome should stay out of the way so the web page is always the hero.

1. **Zero clutter, zero noise**: No news feeds, no promotional banners, no suggestion sidebars, no account prompts, and no decorative badges fighting for attention.
2. **One field does the work**: Type a URL, a search query, or a quick command into a single calm omnibox field.
3. **Calm density & generous whitespace**: Prefer clean alignment, `1.dp` hairline dividers, and open breathing room over heavy drop shadows or nested boxes.
4. **Honest state**: Private mode, Shield blocking, Curtain rules, and background audio should be subtly visible without shouting.
5. **Fast by default**: Motion is short, crisp, and purposeful (`150ms–220ms`); new-tab murals are static and drawn once so they cost zero battery while browsing.

---

## 2. Color Tokens (Light, Dark & Private)

Limit the interface to **neutral surfaces + 1 hairline border + 1 accent**. Only Private mode shifts the surface temperature so the user can never confuse normal and private browsing.

| Token | Light Mode | Dark Mode | Private Mode | Purpose |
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

**Spaces Color Palette** (used only as a tiny dot, left bar, or subtle tinted pill):
- Graphite `#52525B` · Indigo `#6366F1` · Cobalt `#2563EB` · Teal `#0D9488` · Sage `#16A34A` · Amber `#D97706` · Coral `#E11D48` · Plum `#7C3AED`

**Contrast Rule**: Every body label and icon must maintain **WCAG >= 4.5:1** contrast against its parent surface.

---

## 3. Typography Scale

Use the clean system sans-serif (`FontFamily.SansSerif`, or **Inter** / **Plus Jakarta Sans** if bundled). Reserve `FontFamily.Serif` strictly for **Reader Mode**.

| Role | Size / Line Height | Weight | Tracking | Usage |
| :--- | :--- | :--- | :--- | :--- |
| `displayTitle` | `24sp / 30sp` | `SemiBold (600)` | `-0.4sp` | Settings/Library sheet headers |
| `pageTitle` | `16sp / 22sp` | `Medium (500)` | `-0.2sp` | Sheet titles, Reader header |
| `omniboxDomain` | `15sp / 20sp` | `Medium (500)` | `-0.1sp` | Idle `BottomOmniboxPill` domain |
| `rowTitle` | `15sp / 20sp` | `Normal (400)` | `0sp` | Tab titles, bookmarks, settings rows |
| `rowSubtitle` | `12sp / 16sp` | `Normal (400)` | `0sp` | Full URL, timestamps, helper text |
| `sectionLabel` | `11sp / 14sp` | `SemiBold (600)` | `+0.6sp` | Uppercase group headers (`PRIVACY`, `TABS`) |
| `badgeCount` | `11sp / 12sp` | `SemiBold (600)` | `0sp` | Tab count pill, Shield/Curtain counters |

---

## 4. Spacing, Shape & Elevation

- **Base grid**: `4.dp` / `8.dp`.
- **Screen horizontal padding**: `16.dp`.
- **Section gap**: `24.dp`.
- **Card / grid gap**: `12.dp`.
- **Internal card / row padding**: `12.dp` vertical, `16.dp` horizontal.
- **Minimum touch target**: `48.dp × 48.dp` on every tappable control.
- **Corner radii**:
  - `BottomOmniboxPill`: `28.dp` (full capsule pill).
  - Bottom sheets (`ModalBottomSheet`): `24.dp` top corners.
  - Tab cards / grouped settings containers: `16.dp`.
  - Pinned tiles / favicon squares / badges: `12.dp`.
  - Action chips / segmented toggle pills: `10.dp`.
- **Elevation & "Glass" Chrome**:
  - Prefer flat `surface` + `1.dp hairline` border over heavy Material drop shadows.
  - On `BottomOmniboxPill` and `TabSwitcherSheet` bottom bars, use a translucent frosted glass feel (`surface.copy(alpha = 0.88f)` with subtle blur where supported, or crisp opaque fallback on older Android versions).

---

## 5. Screen-by-Screen Layout Specification

### 5.1 Browser Screen & `BottomOmniboxPill`
Keep the main browser screen almost completely empty except for the page and a single floating bottom pill.

- **Idle `BottomOmniboxPill` (height: `52.dp`, horizontal margin: `12.dp`, bottom padding: `8.dp + navigationBars`)**:
  - **Left**: Site status / Shield icon (`40.dp` tap zone with `48.dp` hit slop). Shows a clean lock/shield outline; displays a subtle `5.dp` dot only if trackers were blocked or Curtain rules are active on this host. Tapping opens `SiteCardSheet`.
  - **Center**: Centered **host/domain only** (e.g., `wikipedia.org`). No `https://`, no query strings. If Private mode is active, show a small incognito glyph next to the domain.
  - **Right 1**: Tab switcher button — a crisp `22.dp` rounded-square outline (`1.5.dp` stroke) containing the active Space's tab count (`1–99` or `∞`).
  - **Right 2**: Overflow menu (`···` / `MoreVert`) opening a compact popover/sheet for Reader Mode, Hide Element (Curtain), Share, Find on Page, Bookmark, Downloads, and Settings.
- **Progress Indicator**: `2.dp` `LinearProgressHairline` tucked along the very top inner edge of the pill.
- **Scroll Behavior**: Smoothly slide/compact the pill to minimal height when scrolling down; restore immediately on scroll up.
- **Gestures**:
  - Swipe left / right on the pill → switch previous / next tab in the current Space.
  - Swipe up on the pill → open `TabSwitcherSheet`.
- **Editing State (`OmniboxEditing`)**:
  - Pill smoothly rises above the IME (`imePadding()`), expands to full width with clear (`×`) button.
  - Suggestion list shows **local matches first** (open tabs → bookmarks → history → quick `/commands`), separated by subtle `1.dp` hairlines.
  - Remote search suggestions appear only when `suggestions_enabled = true` and **never** in Private tabs.

### 5.2 `NewTabScreen` (Quiet Start Page)
Inspired by **Search**'s calm blank/mural start page:
- **Background**: Solid `canvas` or optional static low-contrast mural/image (`new_tab_backdrop`) rendered once with a gentle vignette so text remains readable.
- **Upper space**: Intentional breathing room (minimum 20–25% empty space). Optional subtle Cobweb wordmark/space name in `textMuted`.
- **Pinned Shortcuts Grid (`PinnedTile`)**:
  - Compact `4-column` grid (`2 rows` max before scrolling) of `56.dp` rounded-square tiles (`16.dp` radius).
  - Shows a crisp favicon or monochrome **Letter Badge** (`WebLogo` / `LetterBadge`) + a 1-line truncated title (`11sp textSecondary`).
  - Supports pin folders (tiny `2×2` preview grid inside the tile).
  - Keep it strictly personal pins — **no trending news, no ads, no suggested articles**.
- **Bottom anchor**: Quiet `Spaces` pill row right above the `BottomOmniboxPill` so users can jump between Work / Personal / Research spaces with one thumb.

### 5.3 `TabSwitcherSheet`
Inspired by **Search**'s compact sidebar organization adapted to a phone screen:
- **Top header**: Active Space name (tappable to switch) + small subtle icon for **What's Playing** (only visible if another tab is playing audio) + `Search tabs` icon.
- **Tab grid / list**:
  - Toggleable via `tab_view_mode`: **2-column Grid** (default) or **Compact List** (great for 15+ open tabs).
  - **Grid `TabCard`**: `16.dp` rounded card with `1.dp hairline` border (or `1.5.dp` Space-colored border for the active tab). Clean `32.dp` top bar with favicon + 1-line truncated title + close (`×`). Clean thumbnail below; **sleeping tabs** appear slightly dimmed with a tiny moon icon.
- **Bottom control bar** (single clean row):
  - **Spaces icon** (opens `SpacesSheet`).
  - **Segmented toggle**: `Normal` | `Private` (with Private tint transition).
  - **`+` New Tab pill** (primary high-contrast button).

### 5.4 `SiteCardSheet` (Per-Site Privacy & Tools)
Group controls inside rounded grouped containers (`surface` on `canvas`, separated by `1.dp hairline` dividers):
1. **Header**: Favicon, domain (`pageTitle`), connection status pill (`Secure · HTTPS` or `Not private`), and a 4-item **ActionChip** row: `Reload` · `Bookmark` · `Desktop` · `Share`.
2. **PRIVACY group**:
   - **Shield** toggle (subtitle: `"Blocked 12 trackers on this site"`).
   - **JavaScript** toggle.
   - **Cookies & Storage** row (shows cookie count + one-tap `"Clear site"` action).
3. **APPEARANCE & TOOLS group**:
   - **Zoom** inline stepper (`-` · `100%` · `+`).
   - **Reader Mode** action row.
   - **Curtain (Hide Element)** row (`"Pick element"` + counter badge if rules exist, tapping opens the rule list/custom CSS editor).
   - **Keep Site Awake** toggle (prevents sleeping under timeout).

### 5.5 `ReaderOverlay`
Inspired by **Search**'s quiet typography-first reading mode:
- Fullscreen edge-to-edge surface with **3 themes**: `Light (#FAFAFB)`, `Sepia (#F4EFE6)`, and `Dark (#141416)` (plus optional high contrast).
- Readable centered column (`maxWidth = 640.dp` on tablets/foldables, `20.dp` horizontal padding on phones).
- Serif (`FontFamily.Serif`) or clean Sans toggle, comfortable `1.6×` line height, and crisp `Aa` popover at the bottom corner for font scale (`85%–150%`), theme, and serif toggle.

### 5.6 `CurtainBar` (Interactive Element Picker)
- Thin floating pill anchored above the bottom safe area (`surfaceElevated`, `1.dp` indigo dashed accent border matching `#6366F1` picker overlay).
- Shows terse prompt: `"Tap an element to hide"` + `Cancel` button.
- After tap: previews the selector briefly (`div.newsletter-popup`), hides it, and shows a single **Undo** snackbar (`"Hidden on this site · Undo"`).

### 5.7 Library Sheets (`BookmarksSheet`, `HistorySheet`, `DownloadsSheet`)
- Unified `LibraryContainer` with a clean segmented tab bar at the top: `Bookmarks` | `History` | `Downloads`.
- Search bar directly beneath the tabs (filters instantly in memory/Room).
- **History** includes a subtle filter chip for **`Archived Tabs`** (auto-closed idle tabs kept 30 days).
- Clean empty states (`EmptyNote`): single calm line of muted text, zero cartoon illustrations or clutter.

### 5.8 `SettingsScreen`
Grouped list layout mirroring **Search**'s concise, no-nonsense settings:
- Sections: `GENERAL` · `SEARCH` · `PRIVACY & SHIELD` · `TABS` · `APPEARANCE` · `DATA & BACKUP` · `ABOUT`.
- Each row is `52.dp–60.dp` tall: concise title (`rowTitle`), optional 1-line subtitle (`rowSubtitle`), right-aligned switch or current value pill.
- No nested 4-level sub-screens when a clean `OptionsRow` or inline bottom sheet works.

---

## 6. Motion & Haptics

| Interaction | Duration / Curve | Haptic |
| :--- | :--- | :--- |
| Omnibox expand / collapse | `180ms`, `FastOutSlowInEasing` | None |
| Bottom sheet enter / exit | `220ms`, `FastOutSlowInEasing` | None |
| Tab close / Undo snackbar | `160ms`, slide + fade | `HapticFeedbackType.TextHandleMove` |
| Shield / Curtain / Bookmark toggle | `150ms`, crossfade + color shift | `HapticFeedbackType.LongPress` (light) |
| Tab swipe on omnibox | Interactive spring follow | Subtle tick on threshold |

---

## 7. Ready-to-Use UI Redesign Prompt

Copy and paste this prompt into your coding assistant to apply this design system directly to Cobweb's Compose UI:

```text
Redesign Cobweb's Jetpack Compose (Material 3) UI following the quiet, minimalist aesthetic of driceroland/Search (github.com/driceroland/Search).

Design Rules:
- Keep the web page as the hero: minimize chrome, remove drop shadows, use 1.dp hairline borders (#E4E4E8 light / #2A2A32 dark / #352D46 private).
- Implement semantic CobwebColors tokens in Theme.kt for Light (#FAFAFB / #FFFFFF), Dark (#111113 / #1A1A1E), and Private (#141219 / #1D1926 with #A78BFA accent).
- Use a strict 4.dp/8.dp spacing grid, 16.dp outer padding, 48.dp minimum touch targets, and WCAG >= 4.5:1 text contrast.
- BottomOmniboxPill: 52.dp capsule pill with frosted surface, 2.dp top inner progress hairline, 4 controls max when idle (Shield/status icon, centered domain-only text, rounded-square tab count badge, overflow menu). Add swipe left/right to switch tabs and swipe up for TabSwitcherSheet.
- NewTabScreen: Ultra-minimal canvas with optional static backdrop, 4-column pinned tiles (favicon or monochrome letter badge + 1-line title), and a quiet Spaces selector above the omnibox. Zero news feeds or promo cards.
- TabSwitcherSheet: 2-column grid (or compact list) with 16.dp rounded TabCards, active Space indicator, Normal/Private segmented toggle, and + New Tab pill in a single bottom bar.
- SiteCardSheet: Grouped surface containers with header + 4 ActionChips (Reload, Bookmark, Desktop, Share), Privacy toggles (Shield with blocked count, JS, Cookies), and Appearance/Tools (Zoom stepper, Reader, Curtain rule count, Keep Awake).
- LibraryContainer: Unified Bookmarks | History | Downloads segmented sheet with instant search and calm empty states.
- SettingsScreen: Clean grouped rows with concise 1-line subtitles and inline toggles/option pills.
- ReaderOverlay: Centered reading column (maxWidth 640.dp), Light/Sepia/Dark themes, Serif/Sans toggle, 1.6x line height, and compact Aa popover.
- Motion: 150-220ms ease-out transitions with light haptics on toggles and tab close.

Start by updating Theme.kt and BottomOmniboxPill.kt, keeping all existing ViewModel state hooks intact.
```
