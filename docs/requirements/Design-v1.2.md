# Cobweb Browser UI/UX Redesign

## Design direction

Cobweb should be minimalist, content-focused, and calm: the webpage is the hero, and browser chrome should stay out of the way. Take inspiration from driceroland/Search's sparse browser philosophy, but adapt it to Android rather than copying its macOS layout.

### Principles
- Keep the interface uncluttered; avoid unnecessary toolbars, suggestion panes, sign-in prompts, and attention-grabbing widgets.
- Use one omnibox for both URL entry and web search.
- Make common navigation actions reachable with one hand.
- Use Material 3 with consistent spacing, typography, and adaptive light/dark themes.
- Prefer immediate, meaningful feedback over blank screens or excessive animation.
- Maintain Cobweb's privacy-first, local-first character.

## Main screens

### Home / Search
- Present a prominent omnibox with the active search-engine icon and a clear Go/submit action.
- Offer voice input only if implemented as an optional, privacy-transparent feature.
- Keep quick links, speed-dial tiles, and recent history optional and sparse.
- Avoid a crowded dashboard or automatically surfacing private browsing history.

### Active page
- Let the WebView occupy most of the screen.
- Use a subtle progress bar or indicator while navigation is underway.
- Keep the omnibox and key actions reachable near the bottom, or allow browser chrome to hide on scroll if this remains discoverable and accessible.
- Provide bookmark, share, and overflow actions without overcrowding the primary browsing view.
- Support pull-to-refresh where it does not conflict with page interactions.
- Display the current title or URL in a compact, legible way.

### Tab manager and Spaces
- Provide a grid or list tab switcher with page thumbnails where practical.
- Clearly distinguish private tabs using a label or restrained visual treatment.
- Support swipe-to-close and multi-select actions.
- Allow tabs to be pinned or grouped into Spaces.
- Keep tab management responsive even when many tabs exist.

### Reader Mode
- Provide a discoverable one-tap Reader Mode control.
- Remove page clutter while retaining article text and relevant images.
- Offer readable typography, adjustable text size, and strong contrast.
- Clearly indicate when Reader Mode is active and provide an easy exit.

### Settings
Organize settings into clear groups, such as:
- Search engine and omnibox
- Privacy and security
- Appearance and accessibility
- Tabs and browsing
- Downloads and offline pages
- Data, backup, and restore

Use consistent Material 3 components and clear descriptions for privacy-affecting options.

## Adaptive layout
- **Phone / folded device:** single-column layout with bottom-reachable controls.
- **Tablet / unfolded foldable:** consider a two-pane layout, navigation rail, or tab/bookmark panel beside web content.
- Respect fold hinges, posture, window size, and safe areas.
- Test folded and unfolded states rather than treating a large screen as simply a stretched phone.

## Loading and perceived performance
- Avoid blank app-owned screens while internal UI data is loading.
- Use lightweight placeholders or skeletons for Cobweb-owned lists and panels when appropriate.
- For arbitrary websites, use WebView progress and navigation feedback; do not pretend an app-generated skeleton accurately predicts a site's content.
- Keep animations subtle and avoid shimmer effects that distract or affect accessibility.

## Accessibility
- Use legible `sp` typography and respect system font scaling.
- Provide at least 48 dp touch targets for interactive controls.
- Label icon-only controls for TalkBack.
- Maintain adequate contrast in light and dark themes.
- Respect reduced-motion preferences.
- Localize user-facing strings and use descriptive labels.
- Consider high-contrast options and convenient text-size controls.

## Acceptance criteria
- The page remains the primary visual focus.
- Common browser actions are easy to reach and require minimal taps.
- Home, tabs, and settings remain uncluttered and understandable.
- Phone and large-screen layouts adapt without clipping or hinge obstruction.
- Accessibility checks cover TalkBack, font scaling, touch targets, contrast, and motion.
- UI feedback remains smooth under tab switching and page loading.

## Research references
- Search browser project: https://github.com/driceroland/Search
- Android foldables guidance: https://developer.android.com/develop/adaptive-apps/guides/foldables/learn-about-foldables
- Skeleton screens: https://www.nngroup.com/articles/skeleton-screens/
