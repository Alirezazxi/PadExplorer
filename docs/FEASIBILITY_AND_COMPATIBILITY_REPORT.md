# PadExplorer — Android Platform Feasibility & Compatibility Report

**Target Platform:** Android 10 (API 29) through Android 16 (API 36), optimized for Xiaomi Tablets running MIUI 14 & HyperOS 1.x / 2.x (e.g., Redmi Pad SE, Xiaomi Pad 6/7).  
**Privilege Architecture:** Standard Storage APIs + `MANAGE_EXTERNAL_STORAGE` + SAF (`DocumentsUI`) + Shizuku `UserService` (`dev.rikka.shizuku:api:13.1.5` & `dev.rikka.shizuku:provider:13.1.5`).

---

## 1. Executive Summary

Modern Android file management without root privileges requires a layered storage access architecture. Google's multi-release Scoped Storage enforcement (API 30–36) progressively isolated external app-specific directories (`/storage/emulated/0/Android/data` and `/storage/emulated/0/Android/obb`) from standard APIs, `MANAGE_EXTERNAL_STORAGE`, and eventually the Storage Access Framework (`DocumentsUI`).

For **PadExplorer**, full-featured file management—including recursive directory size calculation, bulk copy/move/rename/delete, and ZIP archiving inside `Android/data` and `Android/obb` on non-rooted Xiaomi tablets—is **feasible and production-ready** by combining:

1. **`MANAGE_EXTERNAL_STORAGE` (All Files Access)** for general shared storage (`/storage/emulated/0/*` excluding `Android/data` and `Android/obb`).
2. **Shizuku `UserService` (Shell UID 2000)** via `dev.rikka.shizuku:api:13.1.5` for direct POSIX/Java I/O inside `Android/data` and `Android/obb` on Android 11–16 without root.
3. **SAF (`ACTION_OPEN_DOCUMENT_TREE`)** as a fallback mechanism for older Android 11–12 builds or unpatched `DocumentsUI` instances where Shizuku is not active.

**Hard Platform Boundary:** Neither `MANAGE_EXTERNAL_STORAGE`, SAF, nor Shizuku running as Shell (`UID 2000`) can access another application's private internal storage at `/data/user/0/<package>` (or `/data/data/<package>`). That boundary is enforced by Linux DAC permissions and SELinux policy and strictly requires Root (`UID 0`).

---

## 2. Scoped Storage Evolution (Android 10 – Android 16)

| Release | API Level | Key Storage & Privacy Changes |
| :--- | :--- | :--- |
| **Android 10** | API 29 | Scoped Storage introduced as opt-in (`android:requestLegacyExternalStorage="true"`). Apps targeting API 29 could still use direct `java.io.File` paths across shared storage, including `Android/data` and `Android/obb`. |
| **Android 11** | API 30 | **Scoped Storage enforced** via **FUSE** (`MediaProvider`). `requestLegacyExternalStorage` ignored for API 30+ targets. `MANAGE_EXTERNAL_STORAGE` introduced for file managers, but `MediaProvider` explicitly blocks `Android/data` and `Android/obb` even when granted. SAF (`DocumentsUI`) still permitted selecting `Android/data` root on early builds. |
| **Android 12 / 12L** | API 31–32 | FUSE performance optimizations (`MediaProvider` caching). `Android/data` and `Android/obb` remain blocked under `MANAGE_EXTERNAL_STORAGE`. SAF directory-tree grants to `Android/data` and `Android/obb` begin tightening in late security patches. |
| **Android 13** | API 33 | Granular media permissions (`READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO`) replace `READ_EXTERNAL_STORAGE`. `DocumentsUI` blocks granting tree access to the **root** of `Android/data` and `Android/obb` ("Can't use this folder — To protect your privacy, choose another folder"). Package-specific subfolder grants (`Android/data/<pkg>`) remain possible on some OEM builds. |
| **Android 14** | API 34 | `DocumentsUI` security updates (including late-2023/Feb-2024 Play System / AOSP patches) block or hide `Android/data` and `Android/obb` subfolders in the SAF picker on updated devices. Apps cannot enumerate existing package folders under `Android/data` without SAF/Shizuku. `SELECTED_PHOTOS_ACCESS` (`READ_MEDIA_VISUAL_USER_SELECTED`) introduced. |
| **Android 15** | API 35 | Tighter `MediaProvider` and `DocumentsUI` enforcement across AOSP and OEM skins (including HyperOS 2.x). Aggressive privacy blocking on external/removable storage roots and `Android/data` / `Android/obb`. Shizuku (ADB Shell `UID 2000`) remains the primary non-root mechanism for full `Android/data` and `Android/obb` I/O. |
| **Android 16** | API 36 | Continues strict `MediaProvider`/FUSE isolation of `/Android/data` and `/Android/obb` from standard apps and `MANAGE_EXTERNAL_STORAGE`. Legacy storage workarounds (`appops set ... legacy_storage`) and unpatched `DocumentsUI` bypasses are largely closed; Shizuku (`UID 2000`) via Wireless Debugging remains functional because `shell` retains ADB-level external storage access. |

---

## 3. Directory-by-Directory Behavior Without Root

### 3.1 `/storage/emulated/0/Android/data`
- **Purpose:** App-specific external storage (`Context.getExternalFilesDir()`, `getExternalCacheDir()`). Stores game assets, downloads, databases, and app caches.
- **Non-Root Access:**
  - **Standard / `MANAGE_EXTERNAL_STORAGE`:** Blocked by FUSE/`MediaProvider`. Directory listings return empty or throw `EACCES` / `ENOENT` for other packages' directories.
  - **SAF (`DocumentsUI`):** Blocked at root on Android 13+; subfolder access is blocked or unreliable on Android 14–16 depending on `DocumentsUI` patch level.
  - **Shizuku (`UID 2000`):** **Full Read/Write/Delete/Stat access.** Shell `UID 2000` bypasses app-level `MediaProvider` package filtering on `/storage/emulated/0/Android/data` (or `/sdcard/Android/data`), enabling PadExplorer to list all package folders, compute recursive sizes, copy/move/rename/delete files, and create/extract ZIP archives.

### 3.2 `/storage/emulated/0/Android/obb`
- **Purpose:** Opaque Binary Blob expansion files for large apps and games.
- **Non-Root Access:**
  - **Standard / `MANAGE_EXTERNAL_STORAGE`:** Blocked identically to `Android/data`.
  - **SAF (`DocumentsUI`):** Blocked at root on Android 13+; unreliable/blocked on Android 14–16.
  - **Shizuku (`UID 2000`):** **Full Read/Write/Delete/Stat access.**

### 3.3 `/storage/emulated/0/Android/media`
- **Purpose:** App-specific media directories (e.g., WhatsApp/Telegram media folders) indexed by `MediaStore`.
- **Non-Root Access:**
  - **Standard Media Permissions:** Readable via `MediaStore` for media files.
  - **`MANAGE_EXTERNAL_STORAGE`:** **Full Read/Write access** via direct `java.io.File` APIs without needing SAF or Shizuku.
  - **Shizuku (`UID 2000`):** Also accessible, though `MANAGE_EXTERNAL_STORAGE` is faster and requires no background service.

### 3.4 `/data/user/0` (and `/data/data`)
- **Purpose:** App-private internal storage (SharedPreferences, SQLite databases, private keys, internal `files/` and `cache/`).
- **Non-Root Access:**
  - **Standard / `MANAGE_EXTERNAL_STORAGE` / SAF:** **Completely inaccessible.**
  - **Shizuku (`UID 2000`):** **Completely inaccessible.** Linux discretionary access control (DAC) sets directory ownership to each app's unique `u0_aXXX` UID with `0700` permissions, and SELinux policy confines the `shell` domain (`u:r:shell:s0`) from reading `app_data_file` contexts.
  - **Root (`UID 0` / Sui):** Only Root can traverse `/data/user/0`. PadExplorer must explicitly communicate this boundary to users and never claim Shell-mode Shizuku can read `/data/user/0`.

---

## 4. Why `MANAGE_EXTERNAL_STORAGE` Does Not Grant `Android/data` or `Android/obb` Access

A common misconception is that `MANAGE_EXTERNAL_STORAGE` ("All Files Access") restores pre-Android 11 unrestricted filesystem access. In reality:

1. **FUSE Interception:** Starting in Android 11, `/storage/emulated/0` is mounted through a **FUSE (Filesystem in Userspace)** daemon managed by the `MediaProvider` system module (`com.android.providers.media.module`).
2. **Policy Gate in `MediaProvider`:** Every `open()`, `readdir()`, `mkdir()`, `unlink()`, and `stat()` call from an app process passes through `MediaProvider`.
3. **Explicit Exclusion:** `MediaProvider` checks whether the target path falls under `Android/data/` or `Android/obb/`. Even when the calling UID holds `MANAGE_EXTERNAL_STORAGE` (`OP_MANAGE_EXTERNAL_STORAGE`), `MediaProvider` **explicitly denies** access to any `Android/data/<other_pkg>` or `Android/obb/<other_pkg>` path. Only the owning package (matching UID), `DocumentsUI` (with special system flags), MTP, or `shell` (`UID 2000`) / `root` (`UID 0`) can traverse those directories.

---

## 5. SAF (`DocumentsUI`) Restrictions & Xiaomi MIUI / HyperOS Behaviors

### 5.1 SAF (`DocumentsUI`) Tightening in Android 13–16
- **Android 11–12:** File managers invoked `Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)` pre-populated with `DocumentsContract.EXTRA_INITIAL_URI` pointing to `Android/data`. Users tapped "Use this folder" once to grant persistent `UriPermission`.
- **Android 13 (API 33):** `DocumentsUI` (`com.google.android.documentsui` / `com.android.documentsui`) explicitly blacklists `Android/data` and `Android/obb` root URIs, displaying *"Can't use this folder — To protect your privacy, choose another folder."*
- **Android 14–16 (API 34–36):** Updated `DocumentsUI` builds further block selecting individual `Android/data/<package>` subdirectories in the system picker. Furthermore, SAF operations route through `ContentResolver` IPC, resulting in **5x–20x slower** throughput for recursive size scans and bulk file copies compared to direct POSIX I/O.

### 5.2 Xiaomi MIUI & HyperOS Specific Behaviors
Xiaomi's MIUI and HyperOS introduce aggressive OEM security and power-management restrictions that directly impact PadExplorer and Shizuku:

1. **Two Separate USB Debugging Toggles:**
   - Standard **`USB debugging`** in Developer Options is **not sufficient** on MIUI/HyperOS for full Shizuku/ADB capabilities.
   - Users must also enable **`USB debugging (Security settings)`** (which requires a Xiaomi/Mi Account sign-in on many ROMs and displays a 3-step countdown warning). Without this toggle, HyperOS restricts ADB Shell (`UID 2000`) from performing certain Binder/permission-granting operations and may cause Shizuku-dependent apps to fail with `SecurityException` or silent permission denials.
2. **`Disable permission monitoring` (ROM-Dependent):**
   - Present on certain MIUI/HyperOS/ColorOS-derived builds near the bottom of Developer Options. When present, enabling **`Disable permission monitoring`** prevents the OEM security center from killing or revoking Shizuku's Binder/AppOps privileges.
3. **HyperOS Background Process Killing & Battery Saver:**
   - HyperOS aggressively terminates background services and secondary processes when the screen turns off or memory pressure rises.
   - **Impact on PadExplorer & Shizuku:** Both Shizuku (`moe.shizuku.privileged.api`) and PadExplorer should be configured with **Battery saver → No restrictions** (بدون محدودیت) and **Autostart** enabled if long-running file transfers or persistent Shizuku sessions are expected.
4. **HyperOS Package Installer & Unknown Sources:**
   - Sideloading PadExplorer requires enabling **Install unknown apps** for the browser or file manager used to open the APK, accompanied by a 10-second security countdown dialog on HyperOS.

---

## 6. Shizuku `UserService` Architecture (`13.1.5`)

PadExplorer integrates the official Shizuku SDK:
- `dev.rikka.shizuku:api:13.1.5`
- `dev.rikka.shizuku:provider:13.1.5`

### 6.1 IPC & Process Model
1. **Binder Handshake (`ShizukuProvider`):** Declared in `AndroidManifest.xml` as a `ContentProvider` (`rikka.shizuku.ShizukuProvider`). When Shizuku is running, it delivers the system Binder to PadExplorer without requiring root.
2. **Permission Check:**
   - `Shizuku.pingBinder()` verifies the Shizuku server is alive.
   - `Shizuku.checkSelfPermission()` / `Shizuku.requestPermission(REQUEST_CODE)` prompts the user once to authorize PadExplorer inside the Shizuku app.
   - `Shizuku.getUid()` returns `2000` (ADB/Wireless Debugging) or `0` (Root/Sui).
3. **`UserService` Execution (`Shizuku.bindUserService`):**
   - Instead of spawning slow `su`/`sh` CLI subshells for every file operation, PadExplorer defines an AIDL interface (e.g., `IFileBridgeService.aidl`) and binds a `UserService` (`Shizuku.UserServiceArgs`).
   - Shizuku spawns a **separate privileged process** running PadExplorer's Java/Kotlin (and optional JNI) code directly under **Shell `UID 2000`** (or `UID 0` on Sui).
   - **Performance Advantage:** Directory traversal, `stat()` calls for recursive folder sizing, `FileInputStream`/`FileOutputStream` buffering, and `ZipOutputStream` archiving execute at **native speed** inside the `UserService` process, streaming only lightweight progress/metadata back to the PadExplorer UI over AIDL Binder.
   - **Lifecycle Note:** Calling `Shizuku.unbindUserService(...)` alone does **not** terminate the `UserService` process; the service must expose an explicit `destroy()` AIDL method (`System.exit(0)`) to clean up cleanly when PadExplorer exits or no longer needs privileged I/O.

### 6.2 Shell UID 2000 vs. Root UID 0 (Sui) & Reboot Behavior
- **Shell `UID 2000` (Wireless Debugging / ADB):**
  - Requires **zero root** and keeps the bootloader locked (preserving Play Integrity / banking apps).
  - Grants full R/W access to `/storage/emulated/0/Android/data` and `/storage/emulated/0/Android/obb`.
  - **Reboot Behavior:** Because Android resets the `adbd` daemon and kills user-space ADB processes on reboot, **Shizuku stops after every tablet restart** and must be started again via **Wireless Debugging** (1-tap inside Shizuku once Developer Options & Wireless Debugging are enabled).
- **Root `UID 0` (Sui / Magisk / KernelSU):**
  - If the user has a rooted device with Sui, `Shizuku.getUid()` returns `0`. PadExplorer's `UserService` automatically inherits `UID 0` (including `/data/user/0` access) and persists across reboots without manual restart.

---

## 7. Android & HyperOS Compatibility Matrix

| Android Version | Standard (`MediaStore` / `File`) | `MANAGE_EXTERNAL_STORAGE` | SAF (`DocumentsUI`) | Shizuku (`UID 2000` `UserService`) |
| :--- | :--- | :--- | :--- | :--- |
| **Android 10 (API 29)** | Full R/W with `requestLegacyExternalStorage` | N/A (not required) | Full R/W | Full R/W (optional; not needed) |
| **Android 11–12 (API 30–32)** | Shared media only; `Android/data` & `obb` blocked | All shared storage **except** `Android/data` & `obb` | `Android/data` & `obb` accessible on most builds | **Full R/W** on `Android/data` & `obb` (native speed) |
| **Android 13 (API 33)** | Granular media only; `Android/data` & `obb` blocked | All shared storage **except** `Android/data` & `obb` | Root `Android/data` **blocked**; per-app subfolder workaround on some ROMs | **Full R/W** on `Android/data` & `obb` |
| **Android 14 (API 34) / HyperOS 1** | Granular media only; `Android/data` & `obb` blocked | All shared storage **except** `Android/data` & `obb` | Root & subfolders **blocked** on updated `DocumentsUI` | **Full R/W** on `Android/data` & `obb` *(requires `USB debugging (Security settings)`)* |
| **Android 15 (API 35) / HyperOS 2** | Granular media only; `Android/data` & `obb` blocked | All shared storage **except** `Android/data` & `obb` | **Blocked** for `Android/data` & `obb` | **Full R/W** on `Android/data` & `obb` *(requires `USB debugging (Security settings)`)* |
| **Android 16 (API 36) / HyperOS 2+** | Granular media only; `Android/data` & `obb` blocked | All shared storage **except** `Android/data` & `obb` | **Blocked** for `Android/data` & `obb` | **Full R/W** on `Android/data` & `obb` *(requires Wireless Debugging + Security settings)* |

*Note: Across **all** Android versions (10–16), `/data/user/0` remains strictly inaccessible to Standard, `MANAGE_EXTERNAL_STORAGE`, SAF, and Shizuku `UID 2000`.*

---

## 8. Honest Limitations & Architectural Recommendations for PadExplorer

1. **No `/data/user/0` Access Without Root:** PadExplorer must clearly indicate in the UI that `/data/user/0` is OS-protected and requires Root (`UID 0`). Do not attempt to mask `EACCES` errors there.
2. **Post-Reboot Shizuku Prompt:** Because Shizuku (`UID 2000`) stops on every reboot, PadExplorer should detect `Shizuku.pingBinder() == false` on launch and present a friendly one-tap banner (*"Shizuku is stopped — tap to open Shizuku & Start via Wireless Debugging"*).
3. **HyperOS Battery Optimization Guard:** On first launch on Xiaomi devices (`Build.MANUFACTURER.equalsIgnoreCase("Xiaomi")`), guide the user to set PadExplorer and Shizuku to **No restrictions** in Battery settings so background ZIP compression and large `Android/data` copies are never killed by HyperOS.
4. **Dual-Engine Routing:** Route `/storage/emulated/0/*` (Downloads, DCIM, Documents, `Android/media`) through `MANAGE_EXTERNAL_STORAGE` direct I/O, and route `/storage/emulated/0/Android/data` and `/storage/emulated/0/Android/obb` exclusively through the Shizuku `UserService` AIDL bridge (with SAF fallback only on Android 11–12).
