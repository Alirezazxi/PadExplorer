package com.padexplorer.app.core.storage

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import com.padexplorer.app.core.model.AccessStatus
import com.padexplorer.app.core.model.BackendType
import com.padexplorer.app.core.model.DeviceDiagnostics
import com.padexplorer.app.core.model.FileEntry
import com.padexplorer.app.core.model.OperationResult
import com.padexplorer.app.core.model.StorageCapabilities
import com.padexplorer.app.core.model.StorageVolumeInfo
import com.padexplorer.app.core.security.PathSecurity
import com.padexplorer.app.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Coordinates Standard, SAF, and Shizuku storage backends, selecting the optimal backend
 * per path and providing storage volume enumeration & device diagnostics.
 */
class StorageRouter(
    private val context: Context,
    val standardBackend: StandardStorageBackend,
    val safBackend: SafStorageBackend,
    val shizukuBackend: ShizukuStorageBackend,
    val shizukuManager: ShizukuManager
) {

    constructor(context: Context, shizukuManager: ShizukuManager) : this(
        context = context.applicationContext,
        standardBackend = StandardStorageBackend(context.applicationContext),
        safBackend = SafStorageBackend(context.applicationContext),
        shizukuBackend = ShizukuStorageBackend(shizukuManager),
        shizukuManager = shizukuManager
    )

    suspend fun detectCapabilities(path: String): StorageCapabilities {
        val normPath = PathSecurity.normalizePath(path)

        if (normPath.startsWith("content://", ignoreCase = true)) {
            return safBackend.detectCapabilities(normPath)
        }

        if (StandardStorageBackend.isInternalAppPrivateRoot(normPath)) {
            val uid = shizukuManager.status.value.backendUid
            if (uid == 0) {
                return shizukuBackend.detectCapabilities(normPath)
            }
            return StorageCapabilities(
                backend = BackendType.RESTRICTED,
                accessStatus = AccessStatus.ACCESS_RESTRICTED,
                reasonCode = "APP_PRIVATE_INTERNAL_STORAGE",
                humanReadableReason = "App-private internal storage (/data/user/0) is isolated by Android SELinux. Neither Standard, SAF, nor Shell UID 2000 Shizuku can read other apps' private data without root (UID 0)."
            )
        }

        if (StandardStorageBackend.isScopedAndroidDataOrObb(normPath) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        ) {
            val shizukuCaps = shizukuBackend.detectCapabilities(normPath)
            if (shizukuCaps.canList || shizukuCaps.canReadMetadata) {
                return shizukuCaps
            }

            val safCaps = safBackend.detectCapabilities(normPath)
            if (safCaps.accessStatus != AccessStatus.PERMISSION_REQUIRED) {
                return safCaps
            }

            val shizukuNote = if (shizukuManager.status.value.isRunning) {
                "Grant Shizuku permission to PadExplorer"
            } else {
                "Start and authorize Shizuku"
            }
            return StorageCapabilities(
                backend = BackendType.RESTRICTED,
                accessStatus = AccessStatus.ACCESS_RESTRICTED,
                reasonCode = "SCOPED_STORAGE_RESTRICTED",
                humanReadableReason = "Android 11+ restricts direct access to Android/data and Android/obb. $shizukuNote, or grant folder access via SAF."
            )
        }

        val standardCaps = standardBackend.detectCapabilities(normPath)
        if (standardCaps.canList || standardCaps.accessStatus == AccessStatus.WRITE_ENABLED ||
            standardCaps.accessStatus == AccessStatus.READ_ONLY
        ) {
            return standardCaps
        }

        val safCaps = safBackend.detectCapabilities(normPath)
        if (safCaps.accessStatus == AccessStatus.WRITE_ENABLED ||
            safCaps.accessStatus == AccessStatus.READ_ONLY
        ) {
            return safCaps
        }

        val shizukuCaps = shizukuBackend.detectCapabilities(normPath)
        if (shizukuCaps.canList || shizukuCaps.accessStatus == AccessStatus.WRITE_ENABLED ||
            shizukuCaps.accessStatus == AccessStatus.READ_ONLY
        ) {
            return shizukuCaps
        }

        return standardCaps
    }

    suspend fun resolveBackend(path: String): StorageBackend? {
        val caps = detectCapabilities(path)
        return when (caps.backend) {
            BackendType.STANDARD -> standardBackend
            BackendType.SAF -> safBackend
            BackendType.SHIZUKU -> shizukuBackend
            BackendType.RESTRICTED -> null
        }
    }

    suspend fun listDirectory(
        path: String,
        includeHidden: Boolean = false
    ): OperationResult<List<FileEntry>> {
        val caps = detectCapabilities(path)
        val backend = backendFor(caps.backend)
            ?: return OperationResult.Failure(
                errorCode = caps.reasonCode ?: caps.accessStatus.name,
                message = caps.humanReadableReason ?: "Access restricted: $path"
            )
        return backend.listDirectory(path, includeHidden)
    }

    suspend fun getMetadata(path: String): OperationResult<FileEntry> {
        val caps = detectCapabilities(path)
        val backend = backendFor(caps.backend)
            ?: return OperationResult.Failure(
                errorCode = caps.reasonCode ?: caps.accessStatus.name,
                message = caps.humanReadableReason ?: "Access restricted: $path"
            )
        return backend.getMetadata(path)
    }

    suspend fun createDirectory(parentPath: String, name: String): OperationResult<FileEntry> {
        val caps = detectCapabilities(parentPath)
        val backend = backendFor(caps.backend)
            ?: return OperationResult.Failure(
                errorCode = caps.reasonCode ?: caps.accessStatus.name,
                message = caps.humanReadableReason ?: "Access restricted: $parentPath"
            )
        return backend.createDirectory(parentPath, name)
    }

    suspend fun createEmptyFile(parentPath: String, name: String): OperationResult<FileEntry> {
        val caps = detectCapabilities(parentPath)
        val backend = backendFor(caps.backend)
            ?: return OperationResult.Failure(
                errorCode = caps.reasonCode ?: caps.accessStatus.name,
                message = caps.humanReadableReason ?: "Access restricted: $parentPath"
            )
        return backend.createEmptyFile(parentPath, name)
    }

    suspend fun rename(path: String, newName: String): OperationResult<FileEntry> {
        val caps = detectCapabilities(path)
        val backend = backendFor(caps.backend)
            ?: return OperationResult.Failure(
                errorCode = caps.reasonCode ?: caps.accessStatus.name,
                message = caps.humanReadableReason ?: "Access restricted: $path"
            )
        return backend.rename(path, newName)
    }

    suspend fun copy(
        sourcePath: String,
        destDirPath: String,
        overwrite: Boolean = false
    ): OperationResult<FileEntry> {
        val srcCaps = detectCapabilities(sourcePath)
        val destCaps = detectCapabilities(destDirPath)
        if (srcCaps.backend == BackendType.RESTRICTED) {
            return OperationResult.Failure(
                errorCode = srcCaps.reasonCode ?: "ACCESS_RESTRICTED",
                message = srcCaps.humanReadableReason ?: "Source access restricted: $sourcePath"
            )
        }
        if (destCaps.backend == BackendType.RESTRICTED) {
            return OperationResult.Failure(
                errorCode = destCaps.reasonCode ?: "ACCESS_RESTRICTED",
                message = destCaps.humanReadableReason ?: "Destination access restricted: $destDirPath"
            )
        }

        // If either side requires Shizuku and Shizuku is active, Shizuku can handle both POSIX paths
        if (srcCaps.backend == BackendType.SHIZUKU || destCaps.backend == BackendType.SHIZUKU) {
            val shizukuSrc = shizukuBackend.detectCapabilities(sourcePath)
            val shizukuDest = shizukuBackend.detectCapabilities(destDirPath)
            if (shizukuSrc.canCopy && shizukuDest.canCreateFiles) {
                return shizukuBackend.copy(sourcePath, destDirPath, overwrite)
            }
        }

        val backend = backendFor(srcCaps.backend) ?: standardBackend
        return backend.copy(sourcePath, destDirPath, overwrite)
    }

    suspend fun move(
        sourcePath: String,
        destDirPath: String,
        overwrite: Boolean = false
    ): OperationResult<FileEntry> {
        val srcCaps = detectCapabilities(sourcePath)
        val destCaps = detectCapabilities(destDirPath)
        if (srcCaps.backend == BackendType.RESTRICTED) {
            return OperationResult.Failure(
                errorCode = srcCaps.reasonCode ?: "ACCESS_RESTRICTED",
                message = srcCaps.humanReadableReason ?: "Source access restricted: $sourcePath"
            )
        }
        if (destCaps.backend == BackendType.RESTRICTED) {
            return OperationResult.Failure(
                errorCode = destCaps.reasonCode ?: "ACCESS_RESTRICTED",
                message = destCaps.humanReadableReason ?: "Destination access restricted: $destDirPath"
            )
        }

        if (srcCaps.backend == BackendType.SHIZUKU || destCaps.backend == BackendType.SHIZUKU) {
            val shizukuSrc = shizukuBackend.detectCapabilities(sourcePath)
            val shizukuDest = shizukuBackend.detectCapabilities(destDirPath)
            if (shizukuSrc.canMove && shizukuDest.canCreateFiles) {
                return shizukuBackend.move(sourcePath, destDirPath, overwrite)
            }
        }

        val backend = backendFor(srcCaps.backend) ?: standardBackend
        return backend.move(sourcePath, destDirPath, overwrite)
    }

    suspend fun delete(path: String, recursive: Boolean = false): OperationResult<Unit> {
        val caps = detectCapabilities(path)
        val backend = backendFor(caps.backend)
            ?: return OperationResult.Failure(
                errorCode = caps.reasonCode ?: caps.accessStatus.name,
                message = caps.humanReadableReason ?: "Access restricted: $path"
            )
        return backend.delete(path, recursive)
    }

    suspend fun search(
        rootPath: String,
        query: String,
        extensionFilter: String? = null,
        recursive: Boolean = true,
        includeHidden: Boolean = false
    ): OperationResult<List<FileEntry>> {
        val caps = detectCapabilities(rootPath)
        val backend = backendFor(caps.backend)
            ?: return OperationResult.Failure(
                errorCode = caps.reasonCode ?: caps.accessStatus.name,
                message = caps.humanReadableReason ?: "Access restricted: $rootPath"
            )
        return backend.search(rootPath, query, extensionFilter, recursive, includeHidden)
    }

    fun getStorageVolumes(context: Context = this.context): List<StorageVolumeInfo> {
        val volumes = mutableListOf<StorageVolumeInfo>()
        val storageManager = context.getSystemService(StorageManager::class.java)

        if (storageManager != null) {
            for (volume in storageManager.storageVolumes) {
                val dir = resolveVolumeDirectory(volume) ?: continue
                val rootPath = PathSecurity.normalizePath(dir.absolutePath)
                val (totalBytes, availableBytes) = readStatFs(rootPath)
                val usedBytes = (totalBytes - availableBytes).coerceAtLeast(0L)
                val id = volume.uuid ?: if (volume.isPrimary) "primary" else rootPath
                val label = volume.getDescription(context)?.takeIf { it.isNotBlank() }
                    ?: if (volume.isPrimary) "Internal Storage" else "External Storage"

                volumes.add(
                    StorageVolumeInfo(
                        id = id,
                        label = label,
                        rootPath = rootPath,
                        totalBytes = totalBytes,
                        usedBytes = usedBytes,
                        availableBytes = availableBytes,
                        isRemovable = volume.isRemovable,
                        isPrimary = volume.isPrimary
                    )
                )
            }
        }

        if (volumes.isEmpty()) {
            @Suppress("DEPRECATION")
            val primaryPath = PathSecurity.normalizePath(
                Environment.getExternalStorageDirectory().absolutePath
            )
            val (totalBytes, availableBytes) = readStatFs(primaryPath)
            volumes.add(
                StorageVolumeInfo(
                    id = "primary",
                    label = "Internal Storage",
                    rootPath = primaryPath,
                    totalBytes = totalBytes,
                    usedBytes = (totalBytes - availableBytes).coerceAtLeast(0L),
                    availableBytes = availableBytes,
                    isRemovable = false,
                    isPrimary = true
                )
            )
        }

        return volumes
    }

    suspend fun collectDeviceDiagnostics(context: Context = this.context): DeviceDiagnostics =
        withContext(Dispatchers.IO) {
            shizukuManager.refreshStatus()

            val manufacturer = Build.MANUFACTURER ?: "Unknown"
            val model = Build.MODEL ?: "Unknown"
            val brand = Build.BRAND ?: "Unknown"
            val device = Build.DEVICE ?: "Unknown"
            val isXiaomiFamily = manufacturer.lowercase().contains("xiaomi") ||
                brand.lowercase().contains("xiaomi") ||
                brand.lowercase().contains("redmi") ||
                brand.lowercase().contains("poco")

            val miuiVersion = getSystemProperty("ro.miui.ui.version.name")
            val hyperOsVersion = getSystemProperty("ro.mi.os.version.name")
            val incremental = getSystemProperty("ro.build.version.incremental")
            val miuiOrHyperOs = when {
                !hyperOsVersion.isNullOrBlank() && !incremental.isNullOrBlank() ->
                    "HyperOS $hyperOsVersion ($incremental)"
                !hyperOsVersion.isNullOrBlank() -> "HyperOS $hyperOsVersion"
                !miuiVersion.isNullOrBlank() && !incremental.isNullOrBlank() ->
                    "MIUI $miuiVersion ($incremental)"
                !miuiVersion.isNullOrBlank() -> "MIUI $miuiVersion"
                else -> null
            }

            val hasManageExternalStorage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else {
                false
            }

            val primaryRoot = getStorageVolumes(context).firstOrNull { it.isPrimary }?.rootPath
                ?: "/storage/emulated/0"

            DeviceDiagnostics(
                manufacturer = manufacturer,
                model = model,
                brand = brand,
                device = device,
                androidVersion = Build.VERSION.RELEASE ?: "Unknown",
                apiLevel = Build.VERSION.SDK_INT,
                securityPatch = Build.VERSION.SECURITY_PATCH ?: "Unknown",
                buildFingerprint = Build.FINGERPRINT ?: "Unknown",
                miuiOrHyperOsVersion = miuiOrHyperOs,
                isXiaomiFamily = isXiaomiFamily,
                hasManageExternalStorage = hasManageExternalStorage,
                shizukuStatus = shizukuManager.status.value,
                androidDataStatus = detectCapabilities("$primaryRoot/Android/data"),
                androidObbStatus = detectCapabilities("$primaryRoot/Android/obb"),
                androidMediaStatus = detectCapabilities("$primaryRoot/Android/media")
            )
        }

    private fun backendFor(type: BackendType): StorageBackend? {
        return when (type) {
            BackendType.STANDARD -> standardBackend
            BackendType.SAF -> safBackend
            BackendType.SHIZUKU -> shizukuBackend
            BackendType.RESTRICTED -> null
        }
    }

    private fun resolveVolumeDirectory(volume: StorageVolume): File? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            volume.directory?.let { return it }
        }
        return try {
            val method = StorageVolume::class.java.getMethod("getPathFile")
            method.invoke(volume) as? File
        } catch (_: Exception) {
            if (volume.isPrimary) {
                @Suppress("DEPRECATION")
                Environment.getExternalStorageDirectory()
            } else {
                null
            }
        }
    }

    private fun readStatFs(path: String): Pair<Long, Long> {
        return try {
            val stat = StatFs(path)
            stat.totalBytes to stat.availableBytes
        } catch (_: Exception) {
            0L to 0L
        }
    }

    @SuppressLint("PrivateApi")
    private fun getSystemProperty(key: String): String? {
        return try {
            val sysProps = Class.forName("android.os.SystemProperties")
            val getMethod = sysProps.getMethod("get", String::class.java)
            val value = getMethod.invoke(null, key) as? String
            value?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }
}
