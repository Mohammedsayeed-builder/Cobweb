# How to Make Cobweb Fast (Performance Guide)

## Goals
Optimize Cobweb for responsive startup, smooth browser UI, efficient WebView use, and reliable operation on ARM64 devices—including lower-memory phones.

Do not promise universal page-load or RAM numbers. Measure app startup, browser UI, website loading, and memory separately across representative devices and workloads.

## WebView startup and lifecycle

### Startup
- Review Android's current WebView startup guidance and the AndroidX WebKit version already used by the project before adopting APIs.
- Evaluate `WebViewCompat.startUpWebView()` where supported and compatible; verify the exact dependency/API requirements.
- Keep expensive initialization off the main thread where the API permits.
- Defer nonessential database reads, settings work, and other initialization until after the first useful frame.
- Avoid adding speculative or alpha prerender APIs without a compatibility, privacy, and correctness review.

### Renderer resilience
- Handle WebView renderer termination using `WebViewClient.onRenderProcessGone`.
- Recreate affected tabs gracefully and preserve recoverable navigation state.
- Keep default renderer priority unless profiling and device testing justify a change.
- Do not assume a renderer can never be killed under memory pressure.

### Tab lifecycle and memory
- Create WebViews lazily rather than instantiating every tab at startup.
- Consider a small, device-aware warm-tab limit; test active-plus-warm-tab policies instead of assuming one universal setting.
- For sleeping tabs, pause or detach only where lifecycle behavior is understood and tested.
- Destroy WebViews when tabs are permanently closed.
- Restore sleeping tabs from saved navigation state when possible.
- Respond to Android memory-trim callbacks and avoid retaining large page thumbnails or bitmaps.
- Test cookies, session state, media, timers, and page restoration when suspending tabs.

## Jetpack Compose performance
- Profile production-like **release builds** with R8 enabled; debug builds can distort performance.
- Create and ship an app-specific Baseline Profile for important user journeys.
- Use `remember` for expensive calculations that should persist across recompositions.
- Supply stable `key` and `contentType` values to lazy lists where appropriate.
- Reduce unnecessary recompositions; use `derivedStateOf` when it meaningfully limits updates.
- Defer state reads to layout/draw lambdas when appropriate.
- Keep UI state ownership clear and avoid large, unstable objects flowing through frequently recomposed UI.
- Reduce unnecessary layers, overdraw, and costly layout changes.
- Profile tab switching, scrolling, omnibox typing, and settings lists under realistic load.

## Main-thread and storage discipline
- Never perform blocking disk or network I/O on the main thread.
- Run Room queries and DataStore work through their supported asynchronous/suspending APIs.
- Add indexes for demonstrated query bottlenecks.
- Limit startup reads to data required for the first screen.
- Enable `StrictMode` in debug builds to detect accidental main-thread I/O.
- Avoid launching redundant background work for each recomposition or screen entry.

## Page loading and perceived speed
- Show accurate progress feedback while WebView navigates.
- Use skeleton placeholders for Cobweb-owned UI such as tab lists or bookmark panels.
- Do not inject fake placeholder pages or claim app-level skeletons represent arbitrary website content.
- Distinguish navigation start, first visible content, and page completion; `onPageFinished` is not a universal guarantee that all dynamic content or network activity has finished.
- Avoid unnecessary reloads, duplicate navigation, and expensive work in WebView callbacks.

## Network and caching
- Android WebView uses the system WebView/Chromium network stack; keep the system WebView current where possible.
- Avoid bundling a second browser engine unless there is a compelling product and maintenance reason.
- Respect WebView's cache behavior and avoid clearing useful cache data during routine navigation.
- Evaluate DNS or connection warm-up only with measurements and clear privacy implications.
- Keep search suggestions, translation, safety services, and other remote features optional and transparent.

## APK size and build
- Enable release shrinking/obfuscation with R8 as appropriate.
- Remove unused resources and dependencies.
- Prefer lightweight libraries and platform capabilities.
- Avoid bundling Chromium when using Android System WebView.
- Measure actual APK/AAB size, install size, and runtime memory; do not use a macOS browser's package size as a direct Android target.

## Benchmarking and profiling

Use:
- Android Macrobenchmark and `StartupTimingMetric` for startup.
- `FrameTimingMetric` or equivalent frame/jank measurement for scrolling and UI workflows.
- Android Studio CPU and Memory Profiler.
- Perfetto for main-thread activity, scheduling, frame timing, and system behavior.
- StrictMode in debug builds.
- Real ARM64 devices, including lower-end and low-memory devices.

Benchmark workflows:
1. Cold app launch to initial display.
2. Launch to fully drawn browser UI.
3. Open a new tab and navigate.
4. Switch between existing tabs.
5. Scroll a content-heavy page.
6. Open and close many tabs.
7. Restore sleeping tabs.
8. Load pages under weak network conditions.
9. Run with memory pressure and verify graceful recovery.

## KPI framework
Set baselines first, then establish realistic targets by device tier.

Track separately:
- Time to Initial Display (TTID).
- Time to Fully Drawn (TTFD).
- Omnibox interaction latency.
- Tab-switch latency.
- UI frame time and jank percentage.
- Website navigation milestones under controlled network conditions.
- App and renderer memory use under defined tab/page workloads.
- CPU, battery, crash rate, ANRs, and APK/AAB size.

Aspirational starting points may include sub-second initial UI display on representative devices and smooth 60 Hz interaction, but report percentile results and test conditions. Website load time depends heavily on network, site scripts, ads, and server response; do not treat it as a fixed app-only KPI.

## Practical optimization checklist
- [ ] Audit startup work and defer nonessential initialization.
- [ ] Verify compatible WebView startup APIs and dependency versions.
- [ ] Add renderer-death recovery.
- [ ] Make tab WebView creation lazy and lifecycle-aware.
- [ ] Profile tab suspension and memory trimming on real devices.
- [ ] Add an app-specific Baseline Profile.
- [ ] Benchmark release builds with R8.
- [ ] Check Compose list keys, state stability, and recomposition hot spots.
- [ ] Move all blocking I/O off the main thread.
- [ ] Add Macrobenchmark coverage for startup, tabs, and scrolling.
- [ ] Use Perfetto and Android Studio Profiler to investigate regressions.
- [ ] Record device, OS, WebView version, network, tab count, and test conditions with every benchmark.

## Official references
- WebView startup optimization: https://developer.android.com/develop/ui/views/layout/webapps/optimize-webview-startup
- Jetpack Compose performance: https://developer.android.com/develop/ui/compose/performance
- Baseline Profiles: https://developer.android.com/topic/performance/baselineprofiles/overview
- App startup analysis and optimization: https://developer.android.com/topic/performance/appstartup/analysis-optimization
- Android foldables guidance: https://developer.android.com/develop/adaptive-apps/guides/foldables/learn-about-foldables

## Comparison note
driceroland/Search is a macOS WebKit browser. Its minimal interface and use of the platform browser engine are useful design inspirations, but its app footprint and implementation are not direct Android APK or WebView benchmarks.
