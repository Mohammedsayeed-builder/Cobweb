# Cobweb 🕸️ v1.0.0 — Build & Verification Report

Build date: 2026-12-24 (UTC)
Host: Linux aarch64, 8 cores, JDK 17/21 toolchain, Gradle 8.11.1
Package: `com.cobweb.browser` · versionName `1.0.0` · versionCode `1`
SDK: minSdk 28 · targetSdk 35 · compileSdk 35

## Unit tests

Command:

```bash
gradle testDebugUnitTest --no-daemon --console=plain
```

Result: **14 tests, 0 failures, 0 errors, 0 skipped** (`BUILD SUCCESSFUL`).

| Test class | Tests | Result |
| --- | ---: | --- |
| `UrlClassifierTest` | 5 | PASS |
| `SearchSuggestClientTest` | 3 | PASS |
| `CurtainManagerTest` | 3 | PASS |
| `ShieldEngineTest` | 2 | PASS |
| `BackupManagerTest` | 1 | PASS |

Test XML results are archived in the GitHub release assets (`cobweb-v1.0.0-test-results.zip`).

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

Result: **BUILD SUCCESSFUL** — 48 tasks, 7 executed.

- `isMinifyEnabled = true`, `isShrinkResources = true`
- R8 rules: `proguard-android.txt` + `app/proguard-rules.pro` (R8 non-optimizing mode was used because optimizing/full-mode R8 exceeded the build host timeout; shrinking and obfuscation still run)
- Release artifact: `app/build/outputs/apk/release/app-release.apk`
- Size: 5,168,020 bytes (5.17 MB)
- SHA-256: `81b517f12d59724fe808650d3a89df1e6029d1094994fbd1dc060ea6adaf5f2e`

### Manifest checks (`aapt dump badging`)

```
package: name='com.cobweb.browser' versionCode='1' versionName='1.0.0'
compileSdkVersion='35' compileSdkVersionCodename='15'
sdkVersion:'28'
targetSdkVersion:'35'
application-label:'Cobweb'
```

Bundled assets verified in APK: `assets/error.html`, `assets/js/curtain_apply.js`,
`assets/js/curtain_picker.js`, `assets/js/readability.js`,
`assets/shield/blocklist_domains.txt`.

### Signing (`apksigner verify --verbose --print-certs`)

- Verified: **true**
- Scheme: APK Signature Scheme v2 (compatible with Android 9+)
- Signer DN: `CN=Cobweb Browser, OU=Cobweb, O=Cobweb, L=Hyderabad, ST=Telangana, C=IN`
- Key: RSA 4096-bit
- Certificate SHA-256: `e087f75099194e865867364bd68ed7f2e840a660c83364d6a268e3dbdc183525`
- Certificate SHA-1: `2f222d2dd70ec561d91b3c5f6a4871fbd7f1dbf4`
- The signing keystore was generated for v1.0.0 and is intentionally kept outside the repository.

## Debug build

Command:

```bash
gradle assembleDebug --offline --no-daemon --console=plain
```

Result: **BUILD SUCCESSFUL**. Debug artifact: `app/build/outputs/apk/debug/app-debug.apk`
(attached to the GitHub release for sideloading/testing; see `SHA256SUMS.txt` for its checksum).

## Verification limits

No Android emulator or physical device was available in the build environment.
Verification consists of JVM unit tests, APK compile/assembly, manifest inspection,
APK signature verification, and static code review. Runtime interaction on a real
device (WebView engine behaviour, PiP, downloads, file picker, private profile
support) remains untested here.

## Release assets (GitHub)

- `cobweb-v1.0.0-release.apk` — signed, R8-minified release APK
- `cobweb-v1.0.0-debug.apk` — debug APK for sideloading/testing
- `cobweb-v1.0.0-test-results.zip` — JUnit XML + HTML test report
- `cobweb-v1.0.0-docs.zip` — PRD/TRD/Design, original requirements, dev log, build report, release notes, logo
- `SHA256SUMS.txt` — checksums for all uploaded assets

Repository: https://github.com/Mohammedsayeed-builder/Cobweb
Release: https://github.com/Mohammedsayeed-builder/Cobweb/releases/tag/v1.0.0
