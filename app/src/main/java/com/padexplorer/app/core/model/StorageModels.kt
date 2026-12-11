package com.padexplorer.app.core.model

enum class BackendType {
    STANDARD,
    SAF,
    SHIZUKU,
    RESTRICTED
}

enum class AccessStatus {
    WRITE_ENABLED,
    READ_ONLY,
    PERMISSION_REQUIRED,
    SHIZUKU_DISCONNECTED,
    ACCESS_RESTRICTED,
    SCAN_INCOMPLETE
}

data class StorageCapabilities(
    val backend: BackendType,
    val accessStatus: AccessStatus,
    val canList: Boolean = false,
    val canReadFiles: Boolean = false,
    val canReadMetadata: Boolean = false,
    val canCalculateRecursiveSize: Boolean = false,
    val canCreateDirectories: Boolean = false,
    val canCreateFiles: Boolean = false,
    val canCopy: Boolean = false,
    val canMove: Boolean = false,
    val canRename: Boolean = false,
    val canDelete: Boolean = false,
    val reasonCode: String? = null,
    val humanReadableReason: String? = null
)

data class FileEntry(
    val name: String,
    val path: String,
    val uriString: String? = null,
    val isDirectory: Boolean,
    val sizeBytes: Long?, // null means unknown/inaccessible, distinct from 0L
    val lastModifiedMillis: Long?,
    val creationTimeMillis: Long? = null,
    val extension: String,
    val mimeType: String?,
    val isHidden: Boolean,
    val isSymlink: Boolean = false,
    val backendType: BackendType,
    val accessStatus: AccessStatus,
    val childCount: Int? = null
)

data class DirectoryAnalysisResult(
    val path: String,
    val name: String,
    val totalSizeBytes: Long,
    val fileCount: Long,
    val directSubdirectoryCount: Int,
    val totalNestedSubdirectoryCount: Long,
    val lastModifiedMillis: Long?,
    val fileTypeDistribution: Map<String, Long>, // extension/category -> bytes
    val scanDurationMillis: Long,
    val inaccessibleEntriesCount: Int,
    val isComplete: Boolean,
    val backendUsed: BackendType,
    val childSummaries: List<ChildFolderSummary> = emptyList(),
    val analyzedAtMillis: Long = System.currentTimeMillis()
)

data class ChildFolderSummary(
    val name: String,
    val path: String,
    val sizeBytes: Long?,
    val fileCount: Long,
    val subdirectoryCount: Long,
    val isComplete: Boolean,
    val inaccessibleCount: Int
)

data class ScanProgress(
    val rootPath: String,
    val currentPath: String,
    val scannedFiles: Long,
    val scannedDirectories: Long,
    val accumulatedBytes: Long,
    val inaccessibleCount: Int,
    val isRunning: Boolean
)

data class ShizukuStatus(
    val isInstalled: Boolean = false,
    val isRunning: Boolean = false,
    val isPermissionGranted: Boolean = false,
    val isUserServiceBound: Boolean = false,
    val backendUid: Int? = null,
    val lastConnectedMillis: Long? = null,
    val compatibilityNote: String = ""
)

data class StorageVolumeInfo(
    val id: String,
    val label: String,
    val rootPath: String,
    val totalBytes: Long,
    val usedBytes: Long,
    val availableBytes: Long,
    val isRemovable: Boolean,
    val isPrimary: Boolean
)

data class DeviceDiagnostics(
    val manufacturer: String,
    val model: String,
    val brand: String,
    val device: String,
    val androidVersion: String,
    val apiLevel: Int,
    val securityPatch: String,
    val buildFingerprint: String,
    val miuiOrHyperOsVersion: String?,
    val isXiaomiFamily: Boolean,
    val hasManageExternalStorage: Boolean,
    val shizukuStatus: ShizukuStatus,
    val androidDataStatus: StorageCapabilities,
    val androidObbStatus: StorageCapabilities,
    val androidMediaStatus: StorageCapabilities
)

enum class SortOption {
    NAME,
    SIZE_DESC,
    SIZE_ASC,
    LAST_MODIFIED,
    FILE_COUNT,
    SUBDIRECTORY_COUNT
}

enum class SortDirection {
    ASCENDING,
    DESCENDING
}

enum class ViewMode {
    LIST,
    GRID
}

sealed class OperationResult<out T> {
    data class Success<T>(val data: T, val message: String? = null) : OperationResult<T>()
    data class Failure(
        val errorCode: String,
        val message: String,
        val cause: Throwable? = null
    ) : OperationResult<Nothing>()
}
