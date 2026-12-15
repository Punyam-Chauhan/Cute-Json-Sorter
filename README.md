# Beautiful JSON Sorter

A modern Android app built with **Jetpack Compose**, **Material You (Material 3 Dynamic Color)**, and **Coil 3** to upload, inspect, sort, filter, group, and export multi-format JSON files — with built-in **Private Image Server** configuration.

## Features

- **Multi-Format JSON Ingestion**:
  - **Keyed Object Maps** (e.g., `students.json` `{ "63685": { ... } }`), preserving the outer record key as `_key`.
  - **Arrays of Objects** (e.g., fee receipts `[{ ..., "fields": { ... }, "final_value": "19,664.00" }]`).
  - **Wrapped API Objects** (e.g., `{ "data": [ ... ] }`, `{ "students": { ... } }`).
  - **JSON Lines / NDJSON** (`.jsonl` / `.ndjson`) & primitives lists.
  - Import via Android Document Picker (`OpenDocument`), "Open With" from file managers, Paste Raw JSON, URL fetch, or built-in synthetic samples.
- **Type-Aware Sorting, Filtering & Grouping**:
  - Multi-level sort rules with **Numeric** (handles comma-formatted strings like `"19,664.00"`), **Natural Text** (`"T-2"` < `"T-10"`), **Chronological Date/Time** (`dd-MM-yyyy hh:mm:ss a`, ISO-8601, etc.), and **Text Length** strategies.
  - One-tap **Hide Empty** filter chip for null-only / scraper placeholder rows.
  - Faceted multi-value filters with live counts, text search across nested fields, numeric range filters, and collapsible group headers with numeric sums.
  - Customizable **Card Role & Schema Mapper** + **Export** back to Formatted/Compact JSON, NDJSON, or CSV.
- **Private Image Server Configuration**:
  - Disabled by default until enabled and configured in **Images / Settings**.
  - Supports **Smart Auto**, **Private Base URL Override** (rewriting `image_url` filenames or `{id}.{ext}` onto your server), **URL Template** (`{baseUrl}/{student_id}.{ext}`, `{_key}`, `{id_no}`, etc.), and **JSON URL Direct** (with optional GitHub `/blob/` to `raw.githubusercontent.com` conversion).
  - Supports **Bearer Token**, **Basic Auth**, and **Custom Header** authentication encrypted at rest using **Android Keystore (AES-GCM)**.
  - Optional toggles for LAN cleartext `http://` servers and self-signed SSL certificates, plus a **Test Image Fetch** preview right inside Settings.
- **Material You & Modern Android APIs**:
  - Material 3 Dynamic Color (`dynamicLightColorScheme` / `dynamicDarkColorScheme` on Android 12+), Edge-to-Edge, Predictive Back, SplashScreen API, Adaptive `NavigationBar` / `NavigationRail`, Preferences DataStore, Type-Safe Navigation Compose, and Coil 3 + OkHttp.

## Opening & Building

1. Open `/mnt/e/Scrapper/app` in **Android Studio** (Meerkat / Narwhal or newer with Android SDK 35 and JDK 17+).
2. Let Android Studio sync Gradle.
3. Run unit tests & lint:
   ```bash
   ./gradlew testDebugUnitTest lintDebug
   ```
4. Build debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
5. Build signed release APK (copy `keystore.properties.example` to `keystore.properties` and point `storeFile` to your release keystore; both are gitignored):
   ```bash
   ./gradlew assembleRelease
   ```
   To build an unsigned release APK without modifying `keystore.properties`:
   ```bash
   ./gradlew assembleRelease -PskipReleaseSigning
   ```

## Repository Documentation & Artifacts

- [`DEVELOPMENT_HISTORY.md`](DEVELOPMENT_HISTORY.md) — Chronological engineering, optimization, and signing timeline.
- [`builds/`](builds/) — Debug (`app-debug.apk`), signed release (`app-release.apk`), and unsigned release (`app-release-unsigned.apk`) builds for `v1.0.0`.
- [`history/`](history/) — Archived Gradle build logs, Android Lint reports, and JUnit unit test reports.
