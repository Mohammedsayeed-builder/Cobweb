# Design System & UI/UX Specification (`design.md`)

**Project:** `[App Name]` — Quiet, Minimal Android Browser  
**Design North Star:** *Nothing in the way.* The browser chrome should fade into the background so the webpage owns 90%+ of the screen, echoing the calm visual restraint of **Search** (macOS & iPhone beta).

---

## 1. Visual Philosophy

- **Tool, not a billboard:** Zero promotional badges, zero loud gradients, zero floating chat bubbles, zero cluttered top toolbars.
- **Content-first framing:** Full edge-to-edge rendering. System status bar matches the page's top edge cleanly (or subtle neutral surface on Start/Library screens).
- **One-handed reach:** Primary navigation lives in a single **floating bottom pill** within thumb reach.
- **Calm color hierarchy:** Neutral monochrome chrome; color appears **only** from (a) webpage favicons/content, (b) the user's selected **Space accent color**, and (c) semantic status dots (private mode, shield warning).

---

## 2. Color Tokens (WCAG >= 4.5:1 Contrast)

Mirror Search's paired light/dark design system (`Design.swift`) using semantic Compose tokens rather than hard-coded hex values inside composables.

| Token | Light Mode | Dark Mode | Usage |
| --- | --- | --- | --- |
| `canvas` | `#FAFAFA` | `#111113` | App background behind New Tab, Switcher, Settings |
| `surface` | `#FFFFFF` | `#1B1B1F` | Bottom pill, sheets, modals, cards |
| `surfaceElevated` | `#F2F2F5` | `#25252B` | Pressed states, search input wells, segmented toggles |
| `hairline` | `#E4E4E8` | `#2E2E36` | Subtle 1dp dividers, card outlines |
| `textPrimary` | `#141417` | `#F4F4F6` | Page titles, URL domain, primary buttons |
| `textSecondary` | `#63636B` | `#9E9EA8` | Subtitles, inactive labels, timestamps, placeholders |
| `textDisabled` | `#A0A0AA` | `#5F5F69` | Disabled controls |
| `danger` | `#D93025` | `#FF6B63` | SSL warning, destructive clear history / delete actions |
| `privateBg` | `#1E1B29` | `#12101A` | Subtle deep-plum chrome shift in Private tabs |
| `privateAccent` | `#A78BFA` | `#C4B5FD` | Private indicator dot & pill ring |

### Space Accent Palette (User-Selectable)
Keep hues muted and refined — never harsh neon:
- **Slate** (`#64748B`), **Ocean** (`#3B82F6`), **Sage** (`#10B981`), **Amber** (`#D97706`), **Rose** (`#E11D48`), **Indigo** (`#6366F1`), **Stone** (`#78716C`).
- Always apply Space accents subtly: small active Space dot, pinned-row tint at 8–12% alpha, or thin 1.5dp pill indicator.

---

## 3. Typography & Spacing

Use the clean system sans-serif (**Roboto / Variable System Font**) for zero APK font bloat.

- **Page / Sheet Title:** `20sp`, SemiBold (`600`), tight tracking (`-0.3sp`)
- **Omnibox Domain (resting):** `15sp`, Medium (`500`), single line, ellipsized cleanly
- **Omnibox Editing Input:** `15sp`, Regular (`400`)
- **Body / Settings Row:** `15sp`, Regular (`400`)
- **Caption / Meta / Tab Subtitle:** `12sp`, Regular (`400`)
- **Reader Mode Title:** `26sp`, Bold (`700`), line height `32sp`
- **Reader Mode Body:** `17sp` (user-adjustable `14sp–24sp`), line height `1.6x`, serif/sans toggle, max content width `65ch` on tablets

### Spacing Scale (`4dp` grid)
- Screen horizontal padding: `16dp`
- Bottom pill outer horizontal margin: `12dp`, bottom margin: `10dp + navigationBarInset`
- Corner radii:
  - Bottom omnibox pill: `28dp` (full capsule)
  - Modal bottom sheets: `24dp` top corners
  - Tab preview cards: `16dp`
  - Pinned shortcut tiles: `14dp`
  - Buttons / chips: `12dp` or capsule

---

## 4. Core Screen Layouts

### 4.1 Browser Screen (Primary)
- **Viewport:** `WebView` occupies `100%` of the frame behind transparent/edge-to-edge bars.
- **Top loading indicator:** Ultra-thin `2dp` progress bar along the top edge (or subtle fill inside the bottom pill) — fades out smoothly on `100%`.
- **Bottom Omnibox Pill (`56dp` height):**
  - Left: **Site Shield / Lock icon** (opens Site Card sheet)
  - Center: **Domain name** when resting (e.g., `wikipedia.org`); expands into full editable URL/search bar when tapped. Subtle Space color dot or Private badge.
  - Right: **Tab count badge** (rounded square showing open tab count, taps open Tab Switcher) + **More (`⋮`)** icon (or compact overflow menu).
- **Scroll collapse behavior:** On downward scroll, gracefully shrink/tuck the pill to a slim floating bar (`36dp` height) or translate offscreen so the article breathes; restore immediately on slight upward scroll or tap.
- **Keyboard open:** Omnibox docks smoothly right above the IME (`imePadding()`) with quick-insert URL tokens (`.`, `/`, `.com`, paste-and-go) and live filtered suggestion rows stacked directly above the bar (bottom-up order so the best match is nearest the thumb).

### 4.2 Tab Switcher Sheet (Search iPhone Beta Style)
Opened by tapping the tab count pill or swiping up on the bottom pill.
- **Top / Header inside sheet:** View mode toggle (**Grid 2-col** vs. **Large Cards**) + **Search open tabs** filter icon + **Private toggle**.
- **Pinned Shortcuts Row:** Compact horizontal row of pinned icons/letter badges for the active Space (`48dp × 48dp` rounded squares with subtle Space tint). If a site has no favicon, show its clean uppercase first letter (Search's signature fallback).
- **Active Tabs Area:**
  - **Grid Mode:** 2-column cards (`aspectRatio 0.72f`) with cached page snapshot, crisp `1dp` hairline border (`2dp` accent ring on active tab), bottom title strip + small favicon + subtle `×` close button. Sleeping tabs show a soft moon/pause glyph and slightly muted opacity.
  - **Large Cards Mode:** Horizontal paged carousel or tall vertical stack for comfortable previewing.
- **Bottom Space Bar:** Horizontal pill strip of Space names with small colored dots + `+` button to create a new Space + prominent **`+ New Tab`** button.

### 4.3 Site Card Sheet (Tapping Lock / Shield Icon)
Compact rounded modal sheet (~45% max height):
- Header: Favicon, clean domain name, full URL preview, security status (`Connection is secure` / `Not secure`).
- Primary Toggles (clean 2-column or tight list):
  - **Shield (Ads & Trackers):** Toggle + subtle blocked count (e.g., `12 blocked`)
  - **Desktop Site:** Toggle
  - **Reading Mode:** One-tap action (disabled if page isn't an article)
  - **Hide Element (Curtain):** Launches interactive element zapper mode
  - **Keep Awake:** Prevent tab sleeping
- Secondary row: **Hidden elements count** (tap to view/reset), **Page Zoom** (`-` `100%` `+`), **Copy URL**, **Share**, **Find on Page**.

### 4.4 Curtain ("Hide Anything") Overlay
- Page remains visible and dimmed slightly at edges.
- Tapping any DOM element highlights it with a crisp `2dp` indigo/accent dashed border and faint tint.
- A slim floating bottom bar appears: `Hide this element?` with **Cancel**, **Undo**, and **Hide** primary button.
- After hiding, a brief toast/snackbar confirms: `Hidden on [domain] · Undo`.

### 4.5 New Tab / Start Screen
- Deliberately quiet: `canvas` background (or user-selected soft solid/gradient/photo).
- Centered/bottom-friendly grid of **Pinned shortcuts** (max 4 columns) for the current Space.
- Zero news headlines, zero trending search suggestions, zero ads.

### 4.6 Reading Mode Overlay
- Fullscreen distraction-free sheet displaying clean parsed title, optional author/site meta, and readable body prose.
- Top/bottom minimal controls that auto-hide on scroll: **Back to Webpage**, **Aa** typography sheet (Light / Sepia / Dark, Sans / Serif, font size slider).

### 4.7 Settings Screen
Grouped clean list (iOS/Search-inspired hairline rows, not heavy cards):
- **General:** Default Search Engine, Search Suggestions (Off by default), HTTPS-First, Auto-close inactive tabs, Sleeping tab timeout
- **Privacy & Shield:** Shield global default, Clear browsing data, Private tab screenshot protection
- **Appearance:** Theme (System / Light / Dark), Darken light pages in dark mode, Tab switcher style (Grid / Large Cards), New Tab backdrop
- **Advanced:** Manage Spaces, Per-site settings, Export / Import local backup, About & Open Source Licenses

---

## 5. Motion & Haptics

- **Snappy, quiet physics:** Use crisp damped springs (`stiffness = 500f`, `dampingRatio = 0.85f`) or `200ms–250ms` cubic ease-out transitions. Avoid bouncy or playful animations.
- **Tactile feedback (subtle):**
  - `HapticFeedbackType.TextHandleMove` when switching Spaces by swiping the bottom pill.
  - `HapticFeedbackType.LongPress` when entering Curtain element picker or dragging to reorder pinned tiles.
- **Shared element feel:** Tab Switcher opens smoothly from the bottom pill with gentle fade + scale (`0.96 -> 1.0`).

---

## 6. Accessibility Checklist

- Minimum interactive touch target: `48dp × 48dp` on all buttons, pill icons, and close controls (even when the visual icon is `20dp–24dp`).
- Content descriptions (`Modifier.semantics`) on lock icon, tab count badge, close buttons, Space dots, and sleeping-tab indicator.
- Support Android dynamic font scaling without clipping omnibox text or overflowing Settings rows.
- Maintain `>= 4.5:1` contrast in both Light and Dark themes, including Private Mode purple surfaces.
