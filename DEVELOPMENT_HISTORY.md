# Development History — Beautiful JSON Sorter

> Chronological development log compiled from session milestones, build logs, test reports, and codebase history (`v1.0.0`, `applicationId = com.beautifuljsonsorter`).

---

## 1. Core Foundation & Multi-Format JSON Engine
- Created Android project in Kotlin + Jetpack Compose targeting `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26` (`Java 17`).
- Built `JsonDatasetParser` supporting:
  - **Keyed object maps** (`students.json` style `{ "63685": { ... } }`), preserving the outer key as `_key`
  - **Arrays of objects** (scraper receipt rows with nested `fields`)
  - **Wrapped API responses** (`{ "data": [...] }`, `{ "students": {...} }`)
  - **JSON Lines / NDJSON** (`.jsonl`, `.ndjson`) & primitive lists
- Built Private Image Server stack (`ImageUrlResolver`, `PrivateImageNetworkClient`, `SecretCipher`) using **Android Keystore (AES-GCM)** for Bearer/Basic/Header credentials, plus opt-in LAN cleartext `http://` (`network_security_config.xml`) and self-signed TLS modes.
- Implemented dataset persistence (`DatasetRepository`), DataStore settings (`SettingsRepository`), and JSON/NDJSON/CSV exports (`DatasetExporter`).

## 2. Search, Multi-Filtering, Insights & Material You UI
- Fixed search matching (`RecordSorterAndFilter`) across nested fields and flattened keys.
- Built `FilterBottomSheet` (faceted multi-value counts, numeric range filters, *Hide Empty* chip), `SortBottomSheet`, `GroupBottomSheet`, `FieldMapperSheet`, `InsightsBottomSheet` (`DatasetAnalytics`), and user-selectable Material You color themes (`ThemeColorScheme`, `ui/theme/`).

## 3. Title Case Normalization, Clustering, Custom Rules & Roommate Discovery
- Normalized display strings to clean **Title Case** (`FieldValueNormalizer`).
- Implemented automatic equivalence clustering for punctuation and degree/branch abbreviations (e.g., `Dr. Jalaj` ↔ `Dr Jalaj`, `ECE` ↔ `Electronics and Communication Engineering`).
- Added hostel room equivalence rules (e.g., Bipin Rawat `T`-prefixed rooms matching Tagore rooms like `Bipin T12` ↔ `Tagore 12` / `Tagore T12`) alongside user-editable custom aliasing rules.
- Kept datasets strictly isolated by default and added batch/semester-aware **roommate discovery** in `RecordDetailSheet` and cross-semester timeline inspection (`IdentityHistorySheet`).

## 4. Fluid Scroll Chrome, Multi-Dataset Selection & Dataset Combiner
- Added `ScrollChromeController` for smooth dynamic collapsing/expanding top and bottom chrome during list scrolling.
- Enabled selecting multiple imported datasets (`DatasetSwitcherSheet`) and joining two datasets by user-chosen primary key via `DatasetCombiner` and `CombineDatasetsSheet`.

## 5. Native Splash Screen & Typography Polish
- Unified launch branding with Android 12+ `SplashScreen` API (`androidx.core:core-splashscreen`), removing redundant in-app splash overlap and artificial startup delay (`splash_branding.png` / `splash_badge_icon.xml`, *"Made with ❤️ by Punyam Chauhan"* footer).
- Styled splash/display typography cleanly (Montserrat).

## 6. Deep Code Audit, Optimization, Lint & Dependency Upgrades
- **`SecretCipher.kt`**: Added `@Volatile` key cache + `@Synchronized` key creation/lookup to eliminate KeyStore races and redundant loads.
- **`PrivateImageNetworkClient.kt`**: Shared a single OkHttp connection/thread pool (`plainClient` + `.newBuilder()`) across standard, relaxed-TLS, test fetch, and URL-import requests; added content-based `equals`/`hashCode` on `ImageTestResult`.
- **`BeautifulJsonSorterApp.kt`**: Configured bounded Coil 3 `MemoryCache` (20%) and `DiskCache` (64 MB in `cacheDir/image_cache`).
- **`JsonDatasetParser.kt`**: Rewrote `inferFieldSchemas` into a single-pass O(N) accumulator (`FieldAccumulator`, capped at 150 primitive samples).
- **`FieldValueNormalizer.kt`, `ImageUrlResolver.kt`, `DatasetCombiner.kt`**: Precompiled regexes, hoisted constant key lists, grouped multi-word typo candidates by word count, and bounded quadratic clustering to columns with `2..400` distinct non-custom values.
- **`DatasetExporter.kt`, `SortBottomSheet.kt`, `DatasetRepository.kt`, `ZoomableImageDialog.kt`**: Migrated to enum-safe `FieldType` checks, KTX `toUri()`, `AsyncImage` + `onState` zoom dialog with clamped pan bounds (`maxX`, `maxY`), and cleaned unused imports across UI screens/sheets.
- **Manifest & Resources**: Renamed `mipmap-anydpi-v26` → `mipmap-anydpi` (resolved `ObsoleteSdkInt`) and added `tools:targetApi="33"` for `android:enableOnBackInvokedCallback="true"` (resolved `UnusedAttribute`).
- **SDK 35 Dependency Upgrades (`gradle/libs.versions.toml`)**: AGP `8.8.2`, Core KTX `1.16.0`, Core SplashScreen `1.2.0`, Lifecycle `2.9.0`, Activity Compose `1.10.1`, Compose BOM `2025.05.01`, Navigation Compose `2.9.0`, DataStore `1.1.7`, Coil 3 `3.2.0`.

## 7. Release Keystore Signing & Repository Archival
- Generated dedicated PKCS12 release keystore (`release.keystore`, RSA 2048-bit) and gitignored `keystore.properties` / `*.keystore` / `*.jks`.
- Added `-PskipReleaseSigning` property support in `app/build.gradle.kts` so both signed (`app-release.apk`) and unsigned (`app-release-unsigned.apk`) R8-minified release APKs can be produced cleanly alongside `app-debug.apk`.
- Verified **24 / 24** unit tests across 9 test suites, **0 Lint errors** (`lintDebug` & `lintVitalRelease`), R8 shrinking/minification, and APK Signature Scheme v2 verification.
