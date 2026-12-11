# PadExplorer — Advanced Android File Manager for Xiaomi Tablets (MIUI / HyperOS)

**PadExplorer** is a privacy-first, offline-only Android tablet file manager built with **Kotlin**, **Jetpack Compose**, and **Material 3**, specifically optimized for Xiaomi tablets (such as the Redmi Pad SE family) running **MIUI** or **HyperOS**, with **Persian (RTL)** as the primary language and **English (LTR)** support.

## Key Capabilities

- **Modular Storage Backends**:
  - `StandardStorageBackend`: Shared internal storage, SD card, and USB OTG via `MANAGE_EXTERNAL_STORAGE` (Android 11+) or legacy storage permissions (Android 8–10).
  - `SafStorageBackend`: Storage Access Framework (`DocumentFile`) with persisted URI tree permissions for user-authorized folders.
  - `ShizukuStorageBackend`: Official **Shizuku API 13.1.5** `UserService` running as Shell UID (`2000`) via Wireless Debugging (or Root UID `0` via Sui) for legitimate non-root inspection of `/storage/emulated/0/Android/data` and `/storage/emulated/0/Android/obb` where permitted by the OS.
- **Recursive Storage Analysis Engine**:
  - Non-blocking coroutine-based scanning with bounded concurrency, live progress, cancellation, symlink-loop protection, and hierarchical cache invalidation.
  - Independent child-folder breakdown (e.g., `cache/`, `files/`, `databases/`, `shared_prefs/` inside `Android/data/<pkg>`), file-type byte distribution, and strict distinction between `0 B` folders and `Unknown` / inaccessible folders.
- **Offline-First Security & Privacy**:
  - Zero `INTERNET` permission, zero analytics, zero ads, zero cloud sync.
  - Path normalization, traversal guards, Zip-Slip validation, collision-safe copy/move, and explicit confirmation dialogs for destructive operations.
- **Full Tablet UI (RTL Persian + English)**:
  - Responsive tablet navigation rail + multi-pane friendly layouts, Light & Dark Material 3 themes, 9-step Persian Shizuku Setup Wizard, Permissions Manager, and Hardware/HyperOS Diagnostics.

## Build Instructions

### Option 1: GitHub Actions (No Android Studio Required)
1. Push this repository to GitHub (or upload the extracted project).
2. Open the **Actions** tab and run **Build PadExplorer APK & Run Tests**.
3. Download the `PadExplorer-APKs-and-Checksums` artifact containing `PadExplorer-debug.apk`, `PadExplorer-release-signed.apk`, and `SHA256SUMS.txt`.

### Option 2: Android Studio / Local CLI
- **Requirements**: JDK 17, Android SDK 35 (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`), Gradle 8.9.
- Run unit tests: `gradle testDebugUnitTest`
- Build debug APK: `gradle assembleDebug`
- Build release APK: `gradle assembleRelease`

## Documentation
- `docs/FEASIBILITY_AND_COMPATIBILITY_REPORT.md` — Android 11–16+ Scoped Storage, HyperOS/MIUI & Shizuku compatibility matrix.
- `docs/USER_MANUAL_FA.md` — Complete Persian user manual & non-technical installation guide.
- `docs/QA_AND_SECURITY_REPORT.md` — Unit test scope, security audit, and residual risk disclosure.
