# Cobweb 🕸️ v1.2.0 — Build & Verification Report

Build date: 2026-12-26 (UTC)
Host: Linux aarch64, 8 cores, ~5.5 GiB RAM (+ 6 GiB swap), OpenJDK 21.0.13.1, Gradle 8.11.1
Package: `com.cobweb.browser` · versionName `1.2.0` · versionCode `3`
SDK: minSdk 28 · targetSdk 35 · compileSdk 35

## Unit tests

Command (run together with the debug build):

```bash
./gradlew testDebugUnitTest assembleDebug --offline --no-daemon --console=plain
```

Result: **38 tests, 0 failures, 0 errors, 0 skipped** (`BUILD SUCCESSFUL`).

| Test class | Tests | Result |
| --- | ---: | --- |
| `UrlClassifierTest` | 6 | PASS |
| `UrlSanitizerTest` | 5 | PASS |
| `OmniboxCommandsTest` | 4 | PASS |
| `ShieldEngineTest` | 4 | PASS |
| `CurtainManagerTest` | 4 | PASS |
| `SearchSuggestClientTest` | 4 | PASS |
| `WebPermissionPolicyTest` (new) | 4 | PASS |
| `BackupManagerTest` | 3 | PASS |
| `FolderPathTest` | 2 | PASS |
| `PreferencesDefaultsTest` (new) | 2 | PASS |
| **Total** | **38** | **PASS** |

Test XML/HTML results are archived in `cobweb-v1.2.0-test-results.zip`.

## Build rounds and environment notes

- The build host stopped/restarted the shell session under memory pressure
  when long Gradle runs overlapped unrelated high-CPU/memory work. The v1.2.0
  debug build completed cleanly on its first full run; a release run was
  interrupted after Kotlin compilation and R8 had completed, then resumed from
  cache and finished successfully.
- `gradle.properties` keeps Kotlin compilation in-process with the 2560 MB
  Gradle heap, `org.gradle.parallel=false`, and
  `android.enableR8.fullMode=false` from v1.1.0. Debug ran with
  `--max-workers=2`; the resumed release run used `--max-workers=1` and a
  2304 MB JVM heap override (`-Xmx2304m -XX:MaxMetaspaceSize=512m
  -XX:ReservedCodeCacheSize=160m -XX:ActiveProcessorCount=4
  -XX:+UseParallelGC`).
- No new dependencies were added. All builds ran `--offline --no-daemon`;
  lint-vital tasks were skipped for the release build due to host limits,
  while R8 minification (`isMinifyEnabled = true`) and resource shrinking
  (`isShrinkResources = true`) ran as part of `assembleRelease`.
- Debug Kotlin compile produced deprecation warnings only (WebView deprecated
  setters/constants, `Icons.Filled` auto-mirrored suggestions), plus one
  "condition is always 'true'" warning in `BrowserScreen.kt:116`; no errors.
- Release log: `BUILD SUCCESSFUL in 1m 58s` — 48 actionable tasks
  (5 executed, 43 up-to-date). The resumed run executed `shrinkReleaseRes`,
  `convertShrunkResourcesToBinaryRelease`, `optimizeReleaseResources`,
  `packageRelease`, and `createReleaseApkListingFileRedirect`.

## Release build

Command (release-lint tasks skipped on the constrained ARM host; R8 and
resource shrinking enabled):

```bash
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_SDK_ROOT=/path/to/android-sdk
export COBWEB_KEYSTORE=/absolute/path/to/cobweb-release.keystore
export COBWEB_KEYSTORE_PASSWORD=...
export COBWEB_KEY_ALIAS=cobweb
export COBWEB_KEY_PASSWORD=...
./gradlew assembleRelease \
  -x lintVitalRelease -x lintVitalReportRelease -x lintVitalAnalyzeRelease \
  --offline --no-daemon --console=plain --max-workers=1
```

Result: **BUILD SUCCESSFUL in 1m 58s** (resumed run; 48 tasks: 5 executed,
43 up-to-date after compilation and R8 completed).

- R8 rules: `proguard-android.txt` + `app/proguard-rules.pro`
- Release artifact: `app/build/outputs/apk/release/app-release.apk`
- Size: **5,476,978 bytes** (5.22 MiB / 5.48 MB)
- SHA-256: `b7166b930a5dbc3986a89a9cf1ba60d74cbf1969247d9101c04c9818383cbe7e`
- Zip entries: 132 (single `classes.dex`, `resources.arsc`)
- Release mapping: `app/build/outputs/mapping/release/mapping.txt` (16.9 MB,
  not committed)

### Manifest checks (`aapt2 dump badging`)

```
package: name='com.cobweb.browser' versionCode='3' versionName='1.2.0'
minSdkVersion:'28'
targetSdkVersion:'35'
application-label:'Cobweb'
launchable-activity: name='com.cobweb.browser.MainActivity'
```

Verified in the merged release manifest:

- `android:usesCleartextTraffic="false"`
- `android:networkSecurityConfig="@xml/network_security_config"`
- `android:fullBackupContent="@xml/backup_rules"`
- `android:dataExtractionRules="@xml/data_extraction_rules"`
- `android:allowBackup="true"` with the above exclusion rules applied
- Permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`,
  optional `CAMERA`, `RECORD_AUDIO`, `ACCESS_FINE_LOCATION`,
  `ACCESS_COARSE_LOCATION` (no new manifest permissions in v1.2.0; camera,
  microphone and location are requested at runtime only when a site asks),
  plus the signature-level
  `com.cobweb.browser.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` added by
  AndroidX Core
- `android.hardware.camera` and `android.hardware.microphone` declared
  `android:required="false"`
- `androidx.core.content.FileProvider` with authority
  `com.cobweb.browser.fileprovider`, `exported="false"`,
  `grantUriPermissions="true"` for downloads and sharing
- `MainActivity` `launchMode="singleTask"`, `supportsPictureInPicture="true"`,
  `configChanges` for orientation/screen size/uiMode; HTTP/HTTPS VIEW and
  text/plain SEND intent filters unchanged
- `androidx.startup.InitializationProvider` (EmojiCompat, ProcessLifecycle,
  ProfileInstaller initializers) present from AndroidX libraries

### Bundled assets verified in APK

`assets/error.html`, `assets/js/curtain_apply.js`,
`assets/js/curtain_picker.js`, `assets/js/page_bridge.js`,
`assets/js/readability.js`, `assets/shield/blocklist_domains.txt`, and the
compiled notification icon resource `drawable/ic_stat_cobweb`
(`0x7f040009`). The APK also carries `assets/dexopt/baseline.prof` and
`baseline.profm` shipped by AndroidX library dependencies; no Baseline
Profile Gradle plugin, module, or new dependency was added.

### Signing (`apksigner verify --verbose --print-certs`)

- Verified: **true**
- Scheme: APK Signature Scheme v2 (compatible with Android 9+); v1/v3/v4
  not used; 1 signer
- Signer DN: `CN=Cobweb Browser, OU=Cobweb, O=Cobweb, L=Hyderabad, ST=Telangana, C=IN`
- Key: RSA 4096-bit
- Certificate SHA-256: `e087f75099194e865867364bd68ed7f2e840a660c83364d6a268e3dbdc183525`
- Certificate SHA-1: `2f222d2dd70ec561d91b3c5f6a4871fbd7f1dbf4`
- Public key SHA-256: `8c3fe185f24d9d4124dad4b228597fbb1c7c1dcedfa1a9b31b5b605eaea91571`
- **Identical certificate to v1.0.0 and v1.1.0** — v1.2.0 installs as an
  in-place update and keeps existing data. Room schema remains **v2** (no
  migration required); backup preferences add `dynamicColor`, `reduceMotion`
  and `downloadLocation` with safe defaults for older backups.
- The signing keystore is kept outside the repository and is not committed.

## Debug build

Command: `./gradlew testDebugUnitTest assembleDebug --offline --no-daemon
--console=plain` (with `testDebugUnitTest` already up to date / passing).
Result: **BUILD SUCCESSFUL in 4m 7s** — 45 actionable tasks (11 executed,
34 up-to-date, including a fresh `compileDebugKotlin`).

- Artifact: `app/build/outputs/apk/debug/app-debug.apk`
- Size: **58,074,027 bytes** (55.38 MiB, unminified with debug symbols)
- SHA-256: `d6079addac34b8ef361a3484668ca7127a74922e21d252eb381da051bc5e504f`
- Zip entries: 143

## Verification limits

No Android emulator or physical device was available in the build environment.
Verification consists of JVM unit tests (38/38 passing), debug and release Gradle
assembly, R8 + resource shrinking, merged-manifest inspection, APK v2 signature
verification, bundled asset/resource checks, backup/schema static review, and
static code review.

**Not runtime-verified on hardware:** async `WebViewCompat.startUpWebView()`
startup, renderer-death recovery (`onRenderProcessGone`) and WebView re-keying,
memory-trim cache/favicon pruning, runtime website permission prompts
(camera/microphone/location) and the app-wide grant disclosure flow, Material
You dynamic color on Android 12+, reduced-motion behavior, Home omnibox/engine
badge/recent chips, tab multi-select and swipe-to-close, Bing search and
suggestions, Split View at 600 dp, downloads location choice, PiP, SAF folder
sync, file picker, Shield/Curtain/Reader injection on real sites, live upgrade
from v1.1.0/v1.0.0, and WebView multi-profile support.

Deferred to a later scoped release: Baseline Profile / Macrobenchmark module
(offline dependency cache has no Baseline Profile dependency), PDF preview,
Read Later, page translation, voice input, and optional Safe Browsing.

## Release assets (GitHub)

- `cobweb-v1.2.0-release.apk` — signed, R8-minified release APK
- `cobweb-v1.2.0-debug.apk` — debug APK for sideloading/testing
- `cobweb-v1.2.0-test-results.zip` — JUnit XML + HTML test report
- `cobweb-v1.2.0-docs.zip` — README, licence, notices, `agent.md`, PRD/TRD/Design, v1.2 requirements specs, dev log, build report, release notes, logo
- `SHA256SUMS.txt` — checksums for all uploaded assets

Repository: https://github.com/Mohammedsayeed-builder/Cobweb
Release: https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.2.0
