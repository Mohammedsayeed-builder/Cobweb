# Cobweb 🕸️ v1.1.0 — Build & Verification Report

Build date: 2026-12-25 (UTC)
Host: Linux aarch64, 8 cores, ~5.5 GiB RAM, JDK 21, Gradle 8.11.1
Package: `com.cobweb.browser` · versionName `1.1.0` · versionCode `2`
SDK: minSdk 28 · targetSdk 35 · compileSdk 35

## Unit tests

Command (run together with the debug build):

```bash
gradle testDebugUnitTest assembleDebug --offline --no-daemon --console=plain
```

Result: **30 tests, 0 failures, 0 errors, 0 skipped** (`BUILD SUCCESSFUL`).

| Test class | Tests | Result |
| --- | ---: | --- |
| `UrlClassifierTest` | 5 | PASS |
| `UrlSanitizerTest` | 5 | PASS |
| `OmniboxCommandsTest` | 4 | PASS |
| `ShieldEngineTest` | 4 | PASS |
| `CurtainManagerTest` | 4 | PASS |
| `BackupManagerTest` | 3 | PASS |
| `SearchSuggestClientTest` | 3 | PASS |
| `FolderPathTest` | 2 | PASS |

Test XML/HTML results are archived in `cobweb-v1.1.0-test-results.zip`.

## Build rounds and environment notes

- The first debug compile surfaced 7 errors in `SettingsScreen.kt`: trailing
  `SwitchRow` lambdas referenced `checked` instead of their `Boolean` parameter.
  They were changed to `{ enabled -> ... it.copy(field = enabled) }` and the
  build passed with warnings only (deprecated WebView settings and
  `Icons.Filled` auto-mirror notes).
- Because the build host has ~5.5 GiB RAM and repeated two-JVM runs were
  killed under memory pressure, `gradle.properties` now runs Kotlin compilation
  in-process with a 2560 MB Gradle heap
  (`kotlin.compiler.execution.strategy=in-process`, `-Xmx2560m
  -XX:MaxMetaspaceSize=512m -XX:+UseParallelGC`). With that change the debug
  build completed in 1h 9m and the release build in 37m 29s.
- Release R8 runs with `android.enableR8.fullMode=false` (full-mode R8
  exceeded the host limits in earlier builds); `isMinifyEnabled = true` and
  `isShrinkResources = true` still run.

## Release build

Command (release-lint tasks skipped on the slow ARM host; all build/shrink tasks enabled):

```bash
export COBWEB_KEYSTORE=/path/to/cobweb-release.keystore
export COBWEB_KEYSTORE_PASSWORD=...
export COBWEB_KEY_ALIAS=cobweb
export COBWEB_KEY_PASSWORD=...
gradle assembleRelease \
  -x lintVitalRelease -x lintVitalReportRelease -x lintVitalAnalyzeRelease \
  --offline --no-daemon --console=plain
```

Result: **BUILD SUCCESSFUL in 37m 29s** — 48 tasks (27 executed, 1 from cache, 20 up-to-date).

- R8 rules: `proguard-android.txt` + `app/proguard-rules.pro`
- Release artifact: `app/build/outputs/apk/release/app-release.apk`
- Size: 5,362,286 bytes (5.36 MB)
- SHA-256: `9b8b9edca7501cea6a4aee135bbfece4b2da6fe2a7f5b084707d8369d5c5e1b4`

### Manifest checks (`aapt2 dump badging`)

```
package: name='com.cobweb.browser' versionCode='2' versionName='1.1.0'
minSdkVersion:'28'
targetSdkVersion:'35'
application-label:'Cobweb'
```

Verified in the merged manifest binary:

- `android:usesCleartextTraffic="false"`
- `android:networkSecurityConfig="@xml/network_security_config"`
- `android:fullBackupContent="@xml/backup_rules"`
- `android:dataExtractionRules="@xml/data_extraction_rules"`
- `android:allowBackup="true"` with the above exclusion rules applied
- `android.permission.POST_NOTIFICATIONS` requested alongside the existing
  `INTERNET`, `ACCESS_NETWORK_STATE`, and optional site camera/microphone/
  location permission declarations carried over from v1.0.0
- `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`,
  `exported="false"`) for download notifications and sharing

### Bundled assets verified in APK

`assets/error.html`, `assets/js/curtain_apply.js`,
`assets/js/curtain_picker.js`, `assets/js/page_bridge.js`,
`assets/js/readability.js`, `assets/shield/blocklist_domains.txt`, and the
compiled notification icon resource `drawable/ic_stat_cobweb`
(`0x7f040009`). The release APK contains 132 zip entries.

### Signing (`apksigner verify --verbose --print-certs`)

- Verified: **true**
- Scheme: APK Signature Scheme v2 (compatible with Android 9+)
- Signer DN: `CN=Cobweb Browser, OU=Cobweb, O=Cobweb, L=Hyderabad, ST=Telangana, C=IN`
- Key: RSA 4096-bit
- Certificate SHA-256: `e087f75099194e865867364bd68ed7f2e840a660c83364d6a268e3dbdc183525`
- Certificate SHA-1: `2f222d2dd70ec561d91b3c5f6a4871fbd7f1dbf4`
- **Identical certificate to v1.0.0** — v1.1.0 installs as an in-place update
  and keeps existing data (Room `MIGRATION_1_2`).
- The signing keystore is kept outside the repository and is not committed.

## Debug build

Command: same debug command above. Result: **BUILD SUCCESSFUL**.

- Artifact: `app/build/outputs/apk/debug/app-debug.apk`
- Size: 57,893,799 bytes (55.2 MB, unminified with debug symbols)
- SHA-256: `cab54df55ad50f3be704d5cfae530e8dbf0f83f629f8e8ab139ae8e854b8f83d`

## Verification limits

No Android emulator or physical device was available in the build environment.
Verification consists of JVM unit tests (30/30 passing), APK compile/assembly for
debug and release, R8/resource shrinking, merged-manifest inspection, APK
signature verification, bundled-asset verification, and static code review.
Runtime interaction on a real device (WebView engine behaviour, Room migration
on a live v1.0.0 install, PiP, downloads, file picker, private profile support,
tablet Split View) remains to be tested on hardware.

## Release assets (GitHub)

- `cobweb-v1.1.0-release.apk` — signed, R8-minified release APK
- `cobweb-v1.1.0-debug.apk` — debug APK for sideloading/testing
- `cobweb-v1.1.0-test-results.zip` — JUnit XML + HTML test report
- `cobweb-v1.1.0-docs.zip` — PRD/TRD/Design, v1.1 upgrade specs, dev log, build report, release notes, logo
- `SHA256SUMS.txt` — checksums for all uploaded assets

Repository: https://github.com/Mohammedsayeed-builder/Cobweb
Release: https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.1.0
