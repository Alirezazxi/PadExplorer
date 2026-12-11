# PadExplorer — Advanced Android File Manager & Storage Analyzer

**PadExplorer** is a privacy-first, 100% offline Android file manager and recursive storage analyzer built with **Kotlin**, **Jetpack Compose**, and **Material 3**. Designed for **Xiaomi tablets and phones (HyperOS / MIUI)** as well as **all Android 8.0–16+ phones and tablets**, it features instant **Persian (RTL)** and **English (LTR)** language switching with bundled **Gohar** Persian typography.

## Key Capabilities

- **Modular Storage Backends**:
  - `StandardStorageBackend`: Shared internal storage, SD card, and USB OTG via `MANAGE_EXTERNAL_STORAGE` (Android 11+) or legacy storage permissions (Android 8–10).
  - `SafStorageBackend`: Storage Access Framework (`DocumentFile`) with persisted URI tree permissions for user-authorized folders.
  - `ShizukuStorageBackend`: Official **Shizuku API 13.1.5** `UserService` running as Shell UID (`2000`) via Wireless Debugging (or Root UID `0` via Sui) for legitimate non-root inspection of `/storage/emulated/0/Android/data` and `/storage/emulated/0/Android/obb` where permitted by the OS.
- **Recursive Storage Analysis Engine**:
  - Non-blocking coroutine-based scanning with bounded concurrency, live progress, cancellation, symlink-loop protection, and hierarchical cache invalidation.
  - Child-folder breakdown, file-type byte distribution, and strict distinction between empty (`0 B`) and inaccessible (`Unknown`) folders.
- **Open With & Archive Tools**:
  - Open any file (videos, PDFs, audio, images, APKs) with external apps (e.g., MX Player, VLC) via `FileProvider` — including automatic temporary cache streaming for Shizuku-protected `Android/data` and `Android/obb` files.
  - Built-in ZIP creation and extraction with Zip-Slip path traversal protection.
- **Responsive Phone & Tablet UI + Instant Language Switcher**:
  - **Tablets (`>= 600dp`)**: Scrollable `NavigationRail`, multi-pane file details panel, and adaptive multi-column grids.
  - **Phones (`< 600dp`)**: Bottom `NavigationBar` + `More` bottom sheet and modal file details dialog.
  - Switch instantly between **Persian (RTL)** and **English (LTR)** from the Dashboard or Settings without changing system language.
- **Bilingual 9-Step Shizuku Setup Wizard**:
  - Built-in interactive guide in both **Persian (RTL)** and **English (LTR)** with dedicated instructions for **Xiaomi (HyperOS / MIUI)** and **Other Android Devices (Samsung One UI, Google Pixel, Lenovo, OnePlus, etc.)**.
- **Offline-First Security & Privacy**:
  - Zero `INTERNET` permission, zero analytics, zero ads, zero telemetry.
  - Universal APK (`armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`) compatible with Android 8.0+ (API 26+).

## Download & Installation

1. Open the [**Releases**](../../releases) section of this repository.
2. Download **`PadExplorer-release-signed.apk`** (Universal APK for all Android phones and tablets).
3. Install it on your device. *(If Google Play Protect displays an "unrecognized developer" notice for sideloaded APKs, tap **More details → Install anyway**.)*

## Build Instructions

### Option 1: GitHub Actions (No Android Studio Required)
1. Push changes to `main`/`master` or trigger **Build PadExplorer APK & Run Tests** in the **Actions** tab.
2. Every run executes unit tests, builds Debug & Release APKs, runs `zipalign` + `apksigner` (v2/v3), and publishes **`PadExplorer-release-signed.apk`** to **Releases** and **Artifacts**.

### Option 2: Android Studio / Local CLI
- **Requirements**: JDK 17, Android SDK 35 (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`), Gradle 8.9.
- Run unit tests: `gradle testDebugUnitTest`
- Build debug APK: `gradle assembleDebug`
- Build release APK: `gradle assembleRelease`

## Documentation
- `docs/FEASIBILITY_AND_COMPATIBILITY_REPORT.md` — Android 11–16+ Scoped Storage, HyperOS/MIUI & Shizuku compatibility matrix.
- `docs/USER_MANUAL_FA.md` — Complete Persian user manual & installation guide.
- `docs/QA_AND_SECURITY_REPORT.md` — Unit test scope, security audit, and residual risk disclosure.

## Author & Community
- **Developer**: Alireza Abbaszadeh
- **Telegram Civil Engineering Group**: [@CivilUMA](https://t.me/CivilUMA)
