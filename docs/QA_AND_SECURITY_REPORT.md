# PadExplorer QA & Security Report (WFA-MA v4)

**Application:** `com.padexplorer.app` (PadExplorer)  
**Target Platform:** Android 8.0+ (API 26–35), Xiaomi Pad / HyperOS tablets & Android phones  
**Date:** 2026-12-11  
**Author:** Agent F (QA & Security Engineer)

---

## 1. Completed Features & Architecture Verification

Source-level inspection confirms the following core modules are implemented and integrated:

| Component | File | Verified Capabilities |
|---|---|---|
| Domain & Capability Models | `core/model/StorageModels.kt` | `BackendType` (`STANDARD`, `SAF`, `SHIZUKU`, `RESTRICTED`), `AccessStatus`, `StorageCapabilities`, `FileEntry` (nullable `sizeBytes` distinguishing unknown vs `0L`), `DirectoryAnalysisResult`, `ChildFolderSummary`, `SortOption`, `OperationResult`. |
| Path & Filename Security | `core/security/PathSecurity.kt` | Lexical path normalization (`normalizePath`), traversal containment (`isDescendantOrSame`, `isDescendantOrSameCanonical`), filename sanitization (`sanitizeFileName`, `isValidFileName`), symlink detection (`isSymlink`), collision numbering (`resolveCollisionName`), and Zip-Slip containment (`resolveSafeZipEntryPath`). |
| Analysis Cache | `core/analyzer/AnalysisCache.kt` | Thread-safe `ConcurrentHashMap` cache with configurable TTL, trailing-slash normalization, `evictExpired`, single-path `invalidate`, and ancestor + descendant `invalidateHierarchy`. |
| Recursive Storage Analyzer | `core/analyzer/RecursiveStorageAnalyzer.kt` | Non-blocking `Dispatchers.IO` recursive traversal using bounded `Semaphore` concurrency and iterative `ArrayDeque` queues (preventing stack overflow), symlink/canonical cycle protection, 0-byte vs inaccessible folder distinction, extension categorization, and sorting (`NAME`, `SIZE_DESC`, `SIZE_ASC`, `LAST_MODIFIED`, `FILE_COUNT`, `SUBDIRECTORY_COUNT`). |
| ZIP Archive Manager | `core/archive/ZipArchiveManager.kt` | Pure-Java `ZipOutputStream`/`ZipInputStream` compression and extraction on `Dispatchers.IO` with coroutine cancellation cleanup, `overwrite` control, progress callbacks, and canonical Zip-Slip blocking (`ZIP_SLIP_DETECTED`). |
| Storage Routing & Shizuku IPC | `core/storage/StorageRouter.kt`, `shizuku/ShizukuFileService.kt` | Capability-driven routing across Standard, SAF, and Shizuku AIDL `UserService` (`IFileExplorerService`), isolating `/data/user/0` as `RESTRICTED` unless UID 0, and routing Android 11+ `Android/data` and `Android/obb` through Shizuku or SAF. |

---

## 2. Threat Model & Security Controls

### 2.1 Offline-First Zero-`INTERNET` Guarantee
- `app/src/main/AndroidManifest.xml` declares **no** `android.permission.INTERNET` or `ACCESS_NETWORK_STATE`.
- All file operations, recursive size analysis, and ZIP archiving execute strictly on-device with zero telemetry or outbound network surface.

### 2.2 Zero Shell Concatenation / Command Injection Surface
- Static grep across `app/src/main/` confirms **zero** occurrences of `Runtime.getRuntime`, `ProcessBuilder`, or `.exec(`.
- Privileged Shizuku operations in `ShizukuFileService.kt` execute strictly via `java.io.File` and `java.nio.file.Files` APIs over Binder AIDL, eliminating shell-escaping and command-injection vulnerabilities even when filenames contain spaces, quotes, or metacharacters.

### 2.3 Zip-Slip & Path Traversal Protection
- `ZipArchiveManager.extractZip` resolves `destDir.canonicalFile` and verifies every `ZipEntry` against `canonicalDestPath` / `canonicalDestPrefix` before creating directories or writing bytes, returning `OperationResult.Failure("ZIP_SLIP_DETECTED", ...)` on any escape attempt.
- `PathSecurity.resolveSafeZipEntryPath` additionally rejects empty names, NUL bytes (`\u0000`), and backslash-encoded traversal (`..\..\`).
- `PathSecurity.isDescendantOrSame` and `isDescendantOrSameCanonical` enforce segment-boundary prefix checks (`$normBase/`), preventing sibling prefix bypasses (e.g., `/storage/emulated/00` matching `/storage/emulated/0`).

### 2.4 Symlink Loop & Cycle Protection
- `RecursiveStorageAnalyzer.shouldDescend` resolves canonical paths for POSIX filesystem entries, enforces `rootCanonical` boundary containment, and deduplicates via a concurrent `visitedPaths` set so cyclic symlinks or `..` loops terminate immediately without infinite recursion.
- `ShizukuFileService.computeDirectoryStatsJson` similarly tracks `visitedCanonicalDirs` and skips symlinks when `followSymlinks = false`.

### 2.5 Capability-Gated Destructive Actions
- Every backend returns explicit `StorageCapabilities` booleans (`canList`, `canReadFiles`, `canCreateDirectories`, `canCreateFiles`, `canCopy`, `canMove`, `canRename`, `canDelete`) alongside `AccessStatus`.
- `StorageRouter` enforces SELinux / Scoped Storage boundaries before exposing operations, marking app-private `/data/user/0` as `BackendType.RESTRICTED` (`APP_PRIVATE_INTERNAL_STORAGE`) under non-root UID 2000 and falling back cleanly when Shizuku or SAF permissions are absent.

---

## 3. Honest Test Scope Disclosure

### 3.1 Covered by JVM Unit Tests (Authored in `app/src/test/java/com/padexplorer/app/`)
1. `PathSecurityTest.kt`: Path normalization, content URI preservation, traversal & sibling-prefix containment, canonical containment, filename sanitization/validation, collision suffixing (`file.txt` -> `file (1).txt` -> `file (2).txt`), and Zip-Slip rejection.
2. `AnalysisCacheTest.kt`: Put/get with trailing-slash normalization, deterministic TTL expiration via injected clock, disabled-TTL behavior, `evictExpired`, single-key `invalidate`, and `invalidateHierarchy` ancestor/descendant clearing while preserving unrelated sibling branches.
3. `RecursiveStorageAnalyzerTest.kt`: Recursive totals/counts/categories via `kotlinx.coroutines.test.runTest` and fake `StorageBackend`, symlink/canonical cycle termination (both fake backend and real `Files.createSymbolicLink`), 0-byte empty folder vs inaccessible/partial folder distinction, and `sortChildSummaries` across all sort modes.
4. `ZipArchiveManagerTest.kt`: ZIP creation and extraction round-trip with nested directories via JUnit `@Rule TemporaryFolder`, empty/missing input error codes, `overwrite = false` preservation, and `ZIP_SLIP_DETECTED` rejection of `../../evil.sh`.

### 3.2 NOT Executed in This Sandbox Environment
- **Gradle / Android SDK compilation:** Neither the Android SDK nor Gradle wrapper network dependencies are available in this offline sandbox (only `/usr/bin/java` is present). Consequently, `./gradlew test`, `./gradlew lint`, and APK compilation (`assembleDebug` / `assembleRelease`) were **not** executed here.
- **On-device Xiaomi HyperOS & Shizuku verification:** Android instrumented tests (`androidTest`), SAF `DocumentFile` URI persistence, `MANAGE_EXTERNAL_STORAGE` runtime flows, and live Shizuku UID 2000 Binder IPC on physical Xiaomi HyperOS tablets were **not** executed in this sandbox and require verification on target hardware.

---

## 4. Android & HyperOS Compatibility Matrix & Residual Risks

| Android / HyperOS Tier | Expected Primary Backend | `Android/data` & `Android/obb` Behavior | Key Residual Risks & Mitigations |
|---|---|---|---|
| Android 8.0–10 (API 26–29) | `STANDARD` | Direct filesystem access with legacy storage permissions (`maxSdkVersion` 29/32, `requestLegacyExternalStorage="true"`). | Scoped storage opt-out ignored on Android 11+ upgrades; handled dynamically by `StorageRouter`. |
| Android 11–12L (API 30–32) | `STANDARD` + `SAF` / `SHIZUKU` | `MANAGE_EXTERNAL_STORAGE` covers shared media/downloads; `Android/data` and `obb` require SAF or Shizuku. | OEM SAF picker may block `Android/data` root selection on patched builds; Shizuku fallback mitigates. |
| Android 13–15 / Xiaomi HyperOS (API 33–35) | `STANDARD` + `SHIZUKU` (preferred for `Android/data`) | HyperOS/MIUI restricts SAF access to `Android/data` and `Android/obb`; Shizuku (`moe.shizuku.privileged.api`) provides Shell UID 2000 access. | **Residual Risk 1:** HyperOS background battery/autostart restrictions or "USB Debugging (Security settings)" toggle can prevent Shizuku service binding.<br>**Residual Risk 2:** `/data/user/0` remains inaccessible without root (UID 0), surfaced as `ACCESS_RESTRICTED`.<br>**Residual Risk 3:** `AnalysisCache.normalizePath` does not resolve `..` segments internally (unlike `PathSecurity.normalizePath`); callers should pass normalized paths. |
