# Prebuilt APKs (`v1.0.0`, `versionCode = 1`)

- **`app-release.apk`** (`3.5M`) — R8-minified, resource-shrunk release build signed with the PKCS12 release certificate (`CN=Punyam Chauhan, O=Beautiful JSON Sorter`, SHA-256 `587f1b3d2b30a7929586893d8cef35772960eeb5c54ecc852c3afbcb2418b475`, APK Signature Scheme v2). Recommended for installing on Android devices. *(Uninstall any prior debug build first if installing over a debug keystore build.)*
- **`app-debug.apk`** (`23M`) — Unminified debuggable APK signed with `CN=Android Debug` (`SHA-256: 90ff848462eb16559635c1a4b0dde73a19973946ff8da7eea72c6a262ed7f559`).
- **`app-release-unsigned.apk`** (`3.4M`) — Unsigned R8-minified release APK built with `./gradlew assembleRelease -PskipReleaseSigning` (must be signed with `apksigner` before Android will install it).
