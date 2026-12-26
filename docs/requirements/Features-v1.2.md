# Cobweb Browser Feature Roadmap

## Product constraints
Cobweb is a privacy-first, local-first Android browser. Prioritize user value, usability, reliability, and low resource use. Avoid feature bloat, mandatory accounts, telemetry, and unnecessary cloud services.

This roadmap distinguishes core capabilities from enhancements. Verify existing behavior in the repository before implementing anything already present.

## Core / MVP

### Omnibox and search
- One field for URL entry and web search.
- Search-engine selection for DuckDuckGo, Google, Brave, Kagi, and custom engines.
- Add Bing to the supported engine list if it is not already present.
- Optional suggestions should be disabled by default, respect privacy settings, and never expose private-mode activity.
- Consider optional voice input, with clear disclosure of any cloud processing.

### Tabs and browsing
- Open, switch, and close tabs.
- Private/incognito tabs must not be saved to normal history.
- Preserve and improve Spaces / tab groups, pinned tabs, and sleeping or archived tabs.
- Improve the tab switcher with thumbnails or a compact list.
- Add swipe-to-close and multi-select where useful.
- Verify Forward navigation; add it if missing.
- Provide Back, Forward, Reload/Stop, and Share.
- Show reliable page-load progress.

### Bookmarks, history, and reading
- Bookmarks and browsing history.
- Consider bookmark folders and import/export.
- Reader Mode with reliable article extraction and readable presentation.
- Find-in-page.
- Save pages for offline viewing and optionally provide a Read Later list.

### Downloads
- Download notifications and a download manager with progress.
- Verify interrupted-download behavior; add resume support if supported and reliable.
- Consider choosing a download location and previewing common file types such as PDFs.

### Privacy and security
- Maintain Shield ad/tracker blocking and Curtain clutter reduction.
- Keep cleartext HTTP blocking or HTTPS-first behavior configurable and clearly explained.
- Consider an optional Safe Browsing integration after evaluating privacy, network, and maintenance implications.
- Make site permissions (camera, microphone, location, etc.) explicit and manageable.
- Avoid presenting fingerprinting protections as guarantees; explain limitations accurately.

### Settings and data
- Central settings for default search engine, appearance, privacy, text size, and browser behavior.
- Organize settings into clear categories.
- Provide local backup and restore.
- Consider a reset-to-defaults option with confirmation.

## Next / Near-term enhancements
- Optional sparse home page or speed dial.
- Material You dynamic color on supported Android versions, plus polished manual light/dark palettes.
- Page translation, with service and privacy implications clearly disclosed.
- Voice search and commands as optional features.
- Accessibility improvements: high contrast, TalkBack, larger controls, and text-to-speech for articles.
- PDF preview, download-location selection, and a lightweight download file manager.
- Import/export browser data with clear scope and safe handling.
- Site-specific search shortcuts, such as a keyword that searches a selected site.
- Richer autocomplete based on local history, with privacy controls and private-mode exclusion.

## Later / advanced / optional
- Split-screen browsing on large screens and foldables.
- PWA-like site integration, subject to Android WebView limitations.
- Full extension support only if a concrete user need justifies its complexity and resource cost.
- User-provided proxy support only if it can be implemented safely and transparently.
- Experimental tab layouts and navigation gestures, validated through usability testing.
- AI features only when privacy and data handling are explicit; prefer on-device or user-controlled/self-hosted processing.

## Implementation process
1. Audit the current repository and mark each feature as present, partial, missing, or broken.
2. Identify dependencies, platform constraints, and privacy impact.
3. Prioritize features by user value, complexity, performance impact, and maintenance burden.
4. Implement in small, testable increments.
5. Add UI, privacy, accessibility, and regression tests.
6. Measure performance before and after each substantial change.

## Success criteria
- Core browser tasks require few taps and remain predictable.
- Private browsing data is isolated from normal history and suggestions.
- Feature additions do not materially worsen startup, scrolling, memory, or APK size without an explicit tradeoff.
- No mandatory account, telemetry, or unneeded remote service is introduced.
- Existing capabilities are not duplicated unnecessarily.

## Research references
- Search browser project: https://github.com/driceroland/Search
- Android adaptive/foldable guidance: https://developer.android.com/develop/adaptive-apps/guides/foldables/learn-about-foldables
