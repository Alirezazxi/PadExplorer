package com.padexplorer.app.core.storage

import android.os.DeadObjectException
import android.os.RemoteException
import android.webkit.MimeTypeMap
import com.padexplorer.app.core.model.AccessStatus
import com.padexplorer.app.core.model.BackendType
import com.padexplorer.app.core.model.DirectoryAnalysisResult
import com.padexplorer.app.core.model.FileEntry
import com.padexplorer.app.core.model.OperationResult
import com.padexplorer.app.core.model.StorageCapabilities
import com.padexplorer.app.core.security.PathSecurity
import com.padexplorer.app.shizuku.IFileExplorerService
import com.padexplorer.app.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class ShizukuStorageBackend(
    private val shizukuManager: ShizukuManager
) : StorageBackend {

    override val backendType: BackendType = BackendType.SHIZUKU

    override suspend fun detectCapabilities(path: String): StorageCapabilities =
        withContext(Dispatchers.IO) {
            val normPath = PathSecurity.normalizePath(path)
            val status = shizukuManager.status.value

            if (isInternalAppPrivatePath(normPath) && status.backendUid != 0) {
                return@withContext StorageCapabilities(
                    backend = BackendType.SHIZUKU,
                    accessStatus = AccessStatus.ACCESS_RESTRICTED,
                    reasonCode = "SHELL_UID_2000_RESTRICTED",
                    humanReadableReason = "Shell UID 2000 (ADB/Shizuku) cannot access app-private internal storage (/data/user/0). Root access (UID 0) is required."
                )
            }

            if (!status.isInstalled) {
                return@withContext StorageCapabilities(
                    backend = BackendType.SHIZUKU,
                    accessStatus = AccessStatus.SHIZUKU_DISCONNECTED,
                    reasonCode = "SHIZUKU_NOT_INSTALLED",
                    humanReadableReason = "Shizuku is not installed on this device."
                )
            }

            if (!status.isRunning) {
                return@withContext StorageCapabilities(
                    backend = BackendType.SHIZUKU,
                    accessStatus = AccessStatus.SHIZUKU_DISCONNECTED,
                    reasonCode = "SHIZUKU_NOT_RUNNING",
                    humanReadableReason = "Shizuku service is not running. Start Shizuku via Wireless Debugging or ADB."
                )
            }

            if (!status.isPermissionGranted) {
                return@withContext StorageCapabilities(
                    backend = BackendType.SHIZUKU,
                    accessStatus = AccessStatus.PERMISSION_REQUIRED,
                    reasonCode = "SHIZUKU_PERMISSION_REQUIRED",
                    humanReadableReason = "Grant Shizuku permission to PadExplorer to access privileged paths."
                )
            }

            val service = shizukuManager.getService() ?: shizukuManager.awaitService(1500L)
                ?: return@withContext StorageCapabilities(
                    backend = BackendType.SHIZUKU,
                    accessStatus = AccessStatus.SHIZUKU_DISCONNECTED,
                    reasonCode = "SHIZUKU_SERVICE_UNBOUND",
                    humanReadableReason = "Shizuku UserService is not bound yet."
                )

            try {
                val uid = try {
                    service.uid
                } catch (_: Exception) {
                    status.backendUid
                }
                if (isInternalAppPrivatePath(normPath) && uid != 0) {
                    return@withContext StorageCapabilities(
                        backend = BackendType.SHIZUKU,
                        accessStatus = AccessStatus.ACCESS_RESTRICTED,
                        reasonCode = "SHELL_UID_2000_RESTRICTED",
                        humanReadableReason = "Shell UID 2000 (ADB/Shizuku) cannot access app-private internal storage (/data/user/0). Root access (UID 0) is required."
                    )
                }

                val exists = service.exists(normPath)
                val canRead = service.canRead(normPath)
                val canWrite = service.canWrite(normPath)

                if (exists && !canRead) {
                    return@withContext StorageCapabilities(
                        backend = BackendType.SHIZUKU,
                        accessStatus = AccessStatus.ACCESS_RESTRICTED,
                        reasonCode = "SHIZUKU_READ_DENIED",
                        humanReadableReason = "Shizuku (UID ${uid ?: "?"}) lacks read permission for $normPath."
                    )
                }

                val accessStatus = if (canWrite) AccessStatus.WRITE_ENABLED else AccessStatus.READ_ONLY
                StorageCapabilities(
                    backend = BackendType.SHIZUKU,
                    accessStatus = accessStatus,
                    canList = canRead,
                    canReadFiles = canRead,
                    canReadMetadata = exists,
                    canCalculateRecursiveSize = canRead,
                    canCreateDirectories = canWrite,
                    canCreateFiles = canWrite,
                    canCopy = canRead,
                    canMove = canWrite,
                    canRename = canWrite,
                    canDelete = canWrite
                )
            } catch (_: DeadObjectException) {
                shizukuManager.refreshStatus()
                disconnectedCapabilities()
            } catch (_: RemoteException) {
                shizukuManager.refreshStatus()
                disconnectedCapabilities()
            }
        }

    override suspend fun listDirectory(
        path: String,
        includeHidden: Boolean
    ): OperationResult<List<FileEntry>> = withContext(Dispatchers.IO) {
        val normPath = PathSecurity.normalizePath(path)
        checkBlockedPath(normPath)?.let { return@withContext it }

        val service = requireServiceOrFailure()
        if (service is OperationResult.Failure) return@withContext service
        val ipc = (service as OperationResult.Success).data

        return@withContext executeIpc {
            if (!ipc.exists(normPath)) {
                return@executeIpc OperationResult.Failure("NOT_FOUND", "Directory does not exist: $normPath")
            }
            if (!ipc.isDirectory(normPath)) {
                return@executeIpc OperationResult.Failure("NOT_A_DIRECTORY", "Path is not a directory: $normPath")
            }
            val json = ipc.listDirectoryJson(normPath, includeHidden)
                ?: return@executeIpc OperationResult.Failure(
                    errorCode = "PERMISSION_DENIED",
                    message = "Shizuku cannot read directory: $normPath"
                )
            val array = JSONArray(json)
            val entries = ArrayList<FileEntry>(array.length())
            for (i in 0 until array.length()) {
                entries.add(jsonToFileEntry(array.getJSONObject(i)))
            }
            OperationResult.Success(entries)
        }
    }

    override suspend fun getMetadata(path: String): OperationResult<FileEntry> =
        withContext(Dispatchers.IO) {
            val normPath = PathSecurity.normalizePath(path)
            checkBlockedPath(normPath)?.let { return@withContext it }

            val service = requireServiceOrFailure()
            if (service is OperationResult.Failure) return@withContext service
            val ipc = (service as OperationResult.Success).data

            return@withContext executeIpc {
                val json = ipc.getMetadataJson(normPath)
                    ?: return@executeIpc OperationResult.Failure("NOT_FOUND", "Path does not exist: $normPath")
                OperationResult.Success(jsonToFileEntry(JSONObject(json)))
            }
        }

    override suspend fun createDirectory(
        parentPath: String,
        name: String
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        if (!PathSecurity.isValidFileName(name)) {
            return@withContext OperationResult.Failure("INVALID_NAME", "Invalid directory name: $name")
        }
        val targetPath = PathSecurity.joinPath(parentPath, name)
        checkBlockedPath(targetPath)?.let { return@withContext it }

        val service = requireServiceOrFailure()
        if (service is OperationResult.Failure) return@withContext service
        val ipc = (service as OperationResult.Success).data

        return@withContext executeIpc {
            if (ipc.exists(targetPath)) {
                return@executeIpc OperationResult.Failure("ALREADY_EXISTS", "Directory already exists: $targetPath")
            }
            if (!ipc.mkdirs(targetPath)) {
                return@executeIpc OperationResult.Failure("CREATE_FAILED", "Shizuku failed to create directory: $targetPath")
            }
            val meta = ipc.getMetadataJson(targetPath)
                ?: return@executeIpc OperationResult.Failure("CREATE_FAILED", "Created directory metadata unavailable: $targetPath")
            OperationResult.Success(jsonToFileEntry(JSONObject(meta)))
        }
    }

    override suspend fun createEmptyFile(
        parentPath: String,
        name: String
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        if (!PathSecurity.isValidFileName(name)) {
            return@withContext OperationResult.Failure("INVALID_NAME", "Invalid file name: $name")
        }
        val targetPath = PathSecurity.joinPath(parentPath, name)
        checkBlockedPath(targetPath)?.let { return@withContext it }

        val service = requireServiceOrFailure()
        if (service is OperationResult.Failure) return@withContext service
        val ipc = (service as OperationResult.Success).data

        return@withContext executeIpc {
            if (ipc.exists(targetPath)) {
                return@executeIpc OperationResult.Failure("ALREADY_EXISTS", "File already exists: $targetPath")
            }
            if (!ipc.createEmptyFile(targetPath)) {
                return@executeIpc OperationResult.Failure("CREATE_FAILED", "Shizuku failed to create file: $targetPath")
            }
            val meta = ipc.getMetadataJson(targetPath)
                ?: return@executeIpc OperationResult.Failure("CREATE_FAILED", "Created file metadata unavailable: $targetPath")
            OperationResult.Success(jsonToFileEntry(JSONObject(meta)))
        }
    }

    override suspend fun rename(path: String, newName: String): OperationResult<FileEntry> =
        withContext(Dispatchers.IO) {
            if (!PathSecurity.isValidFileName(newName)) {
                return@withContext OperationResult.Failure("INVALID_NAME", "Invalid name: $newName")
            }
            val normPath = PathSecurity.normalizePath(path)
            checkBlockedPath(normPath)?.let { return@withContext it }

            val parentPath = normPath.substringBeforeLast('/', "")
            if (parentPath.isEmpty()) {
                return@withContext OperationResult.Failure("INVALID_PATH", "Cannot rename root path")
            }
            val destPath = PathSecurity.joinPath(parentPath, newName)

            val service = requireServiceOrFailure()
            if (service is OperationResult.Failure) return@withContext service
            val ipc = (service as OperationResult.Success).data

            return@withContext executeIpc {
                if (!ipc.exists(normPath)) {
                    return@executeIpc OperationResult.Failure("NOT_FOUND", "Source does not exist: $normPath")
                }
                if (ipc.exists(destPath)) {
                    return@executeIpc OperationResult.Failure("ALREADY_EXISTS", "Target already exists: $destPath")
                }
                if (!ipc.renameTo(normPath, destPath)) {
                    return@executeIpc OperationResult.Failure("RENAME_FAILED", "Shizuku failed to rename $normPath to $newName")
                }
                val meta = ipc.getMetadataJson(destPath)
                    ?: return@executeIpc OperationResult.Failure("RENAME_FAILED", "Renamed metadata unavailable: $destPath")
                OperationResult.Success(jsonToFileEntry(JSONObject(meta)))
            }
        }

    override suspend fun copy(
        sourcePath: String,
        destDirPath: String,
        overwrite: Boolean
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        val normSrc = PathSecurity.normalizePath(sourcePath)
        val normDestDir = PathSecurity.normalizePath(destDirPath)
        checkBlockedPath(normSrc)?.let { return@withContext it }
        checkBlockedPath(normDestDir)?.let { return@withContext it }

        val srcName = normSrc.substringAfterLast('/', "")
        if (srcName.isEmpty()) {
            return@withContext OperationResult.Failure("INVALID_PATH", "Cannot copy root path")
        }
        val destPath = PathSecurity.joinPath(normDestDir, srcName)

        val service = requireServiceOrFailure()
        if (service is OperationResult.Failure) return@withContext service
        val ipc = (service as OperationResult.Success).data

        return@withContext executeIpc {
            if (!ipc.exists(normSrc)) {
                return@executeIpc OperationResult.Failure("NOT_FOUND", "Source does not exist: $normSrc")
            }
            if (!ipc.isDirectory(normDestDir)) {
                return@executeIpc OperationResult.Failure("NOT_A_DIRECTORY", "Destination is not a directory: $normDestDir")
            }
            if (ipc.isDirectory(normSrc) && PathSecurity.isDescendantOrSame(normSrc, normDestDir)) {
                return@executeIpc OperationResult.Failure("INVALID_OPERATION", "Cannot copy a directory into itself")
            }
            if (ipc.exists(destPath) && !overwrite) {
                return@executeIpc OperationResult.Failure("ALREADY_EXISTS", "Destination already exists: $destPath")
            }
            if (!ipc.copyFile(normSrc, destPath, overwrite)) {
                return@executeIpc OperationResult.Failure("COPY_FAILED", "Shizuku failed to copy $normSrc to $destPath")
            }
            val meta = ipc.getMetadataJson(destPath)
                ?: return@executeIpc OperationResult.Failure("COPY_FAILED", "Copied metadata unavailable: $destPath")
            OperationResult.Success(jsonToFileEntry(JSONObject(meta)))
        }
    }

    override suspend fun move(
        sourcePath: String,
        destDirPath: String,
        overwrite: Boolean
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        val normSrc = PathSecurity.normalizePath(sourcePath)
        val normDestDir = PathSecurity.normalizePath(destDirPath)
        checkBlockedPath(normSrc)?.let { return@withContext it }
        checkBlockedPath(normDestDir)?.let { return@withContext it }

        val srcName = normSrc.substringAfterLast('/', "")
        if (srcName.isEmpty()) {
            return@withContext OperationResult.Failure("INVALID_PATH", "Cannot move root path")
        }
        val destPath = PathSecurity.joinPath(normDestDir, srcName)

        val service = requireServiceOrFailure()
        if (service is OperationResult.Failure) return@withContext service
        val ipc = (service as OperationResult.Success).data

        return@withContext executeIpc {
            if (!ipc.exists(normSrc)) {
                return@executeIpc OperationResult.Failure("NOT_FOUND", "Source does not exist: $normSrc")
            }
            if (!ipc.isDirectory(normDestDir)) {
                return@executeIpc OperationResult.Failure("NOT_A_DIRECTORY", "Destination is not a directory: $normDestDir")
            }
            if (ipc.isDirectory(normSrc) && PathSecurity.isDescendantOrSame(normSrc, normDestDir)) {
                return@executeIpc OperationResult.Failure("INVALID_OPERATION", "Cannot move a directory into itself")
            }
            if (ipc.exists(destPath)) {
                if (!overwrite) {
                    return@executeIpc OperationResult.Failure("ALREADY_EXISTS", "Destination already exists: $destPath")
                }
                ipc.deletePath(destPath, true)
            }

            val moved = ipc.renameTo(normSrc, destPath) ||
                (ipc.copyFile(normSrc, destPath, true) && ipc.deletePath(normSrc, true))

            if (!moved) {
                return@executeIpc OperationResult.Failure("MOVE_FAILED", "Shizuku failed to move $normSrc to $destPath")
            }
            val meta = ipc.getMetadataJson(destPath)
                ?: return@executeIpc OperationResult.Failure("MOVE_FAILED", "Moved metadata unavailable: $destPath")
            OperationResult.Success(jsonToFileEntry(JSONObject(meta)))
        }
    }

    override suspend fun delete(path: String, recursive: Boolean): OperationResult<Unit> =
        withContext(Dispatchers.IO) {
            val normPath = PathSecurity.normalizePath(path)
            checkBlockedPath(normPath)?.let { return@withContext it }

            val service = requireServiceOrFailure()
            if (service is OperationResult.Failure) return@withContext service
            val ipc = (service as OperationResult.Success).data

            return@withContext executeIpc {
                if (!ipc.exists(normPath)) {
                    return@executeIpc OperationResult.Failure("NOT_FOUND", "Path does not exist: $normPath")
                }
                if (ipc.deletePath(normPath, recursive)) {
                    OperationResult.Success(Unit)
                } else {
                    OperationResult.Failure("DELETE_FAILED", "Shizuku failed to delete: $normPath")
                }
            }
        }

    override suspend fun search(
        rootPath: String,
        query: String,
        extensionFilter: String?,
        recursive: Boolean,
        includeHidden: Boolean
    ): OperationResult<List<FileEntry>> = withContext(Dispatchers.IO) {
        val normRoot = PathSecurity.normalizePath(rootPath)
        checkBlockedPath(normRoot)?.let { return@withContext it }

        val service = requireServiceOrFailure()
        if (service is OperationResult.Failure) return@withContext service
        val ipc = (service as OperationResult.Success).data

        return@withContext executeIpc {
            if (!ipc.exists(normRoot) || !ipc.isDirectory(normRoot)) {
                return@executeIpc OperationResult.Failure("NOT_A_DIRECTORY", "Root is not a directory: $normRoot")
            }

            val normalizedQuery = query.trim().lowercase()
            val normalizedExt = extensionFilter?.trim()?.removePrefix(".")?.lowercase()?.takeIf { it.isNotEmpty() }
            val results = mutableListOf<FileEntry>()
            val queue = ArrayDeque<String>()
            val visited = HashSet<String>()
            queue.addLast(normRoot)

            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                if (!visited.add(current)) continue
                val json = ipc.listDirectoryJson(current, includeHidden) ?: continue
                val array = JSONArray(json)
                for (i in 0 until array.length()) {
                    val entry = jsonToFileEntry(array.getJSONObject(i))
                    val nameMatches = normalizedQuery.isEmpty() ||
                        entry.name.lowercase().contains(normalizedQuery)
                    val extMatches = normalizedExt == null ||
                        (!entry.isDirectory && entry.extension == normalizedExt)

                    if (nameMatches && extMatches) {
                        results.add(entry)
                    }
                    if (recursive && entry.isDirectory && !entry.isSymlink) {
                        queue.addLast(entry.path)
                    }
                }
            }
            OperationResult.Success(results)
        }
    }

    suspend fun computeDirectoryStats(
        path: String,
        followSymlinks: Boolean = false
    ): OperationResult<DirectoryAnalysisResult> = withContext(Dispatchers.IO) {
        val normPath = PathSecurity.normalizePath(path)
        checkBlockedPath(normPath)?.let { return@withContext it }

        val service = requireServiceOrFailure()
        if (service is OperationResult.Failure) return@withContext service
        val ipc = (service as OperationResult.Success).data

        return@withContext executeIpc {
            val jsonStr = ipc.computeDirectoryStatsJson(normPath, followSymlinks)
                ?: return@executeIpc OperationResult.Failure(
                    errorCode = "STATS_FAILED",
                    message = "Failed to compute directory stats via Shizuku: $normPath"
                )
            val obj = JSONObject(jsonStr)
            val distObj = obj.optJSONObject("fileTypeDistribution")
            val distribution = HashMap<String, Long>()
            if (distObj != null) {
                val keys = distObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    distribution[key] = distObj.optLong(key, 0L)
                }
            }

            OperationResult.Success(
                DirectoryAnalysisResult(
                    path = obj.optString("path", normPath),
                    name = obj.optString("name", normPath.substringAfterLast('/')),
                    totalSizeBytes = obj.optLong("totalSizeBytes", 0L),
                    fileCount = obj.optLong("fileCount", 0L),
                    directSubdirectoryCount = obj.optInt("directSubdirectoryCount", 0),
                    totalNestedSubdirectoryCount = obj.optLong("totalNestedSubdirectoryCount", 0L),
                    lastModifiedMillis = obj.optLong("lastModifiedMillis", 0L).takeIf { it > 0L },
                    fileTypeDistribution = distribution,
                    scanDurationMillis = obj.optLong("scanDurationMillis", 0L),
                    inaccessibleEntriesCount = obj.optInt("inaccessibleEntriesCount", 0),
                    isComplete = obj.optBoolean("isComplete", false),
                    backendUsed = BackendType.SHIZUKU
                )
            )
        }
    }

    private fun checkBlockedPath(normPath: String): OperationResult.Failure? {
        val uid = shizukuManager.status.value.backendUid
        if (isInternalAppPrivatePath(normPath) && uid != 0) {
            return OperationResult.Failure(
                errorCode = "ACCESS_RESTRICTED",
                message = "Shell UID 2000 (ADB/Shizuku) cannot access app-private internal storage (/data/user/0). Root access (UID 0) is required."
            )
        }
        return null
    }

    private suspend fun requireServiceOrFailure(): OperationResult<IFileExplorerService> {
        val status = shizukuManager.status.value
        if (!status.isRunning) {
            return OperationResult.Failure(
                errorCode = "SHIZUKU_DISCONNECTED",
                message = "Shizuku is not running."
            )
        }
        if (!status.isPermissionGranted) {
            return OperationResult.Failure(
                errorCode = "PERMISSION_DENIED",
                message = "Shizuku permission has not been granted to PadExplorer."
            )
        }
        val service = shizukuManager.getService() ?: shizukuManager.awaitService(2500L)
            ?: return OperationResult.Failure(
                errorCode = "SHIZUKU_DISCONNECTED",
                message = "Shizuku UserService is disconnected."
            )
        return OperationResult.Success(service)
    }

    private inline fun <T> executeIpc(block: () -> OperationResult<T>): OperationResult<T> {
        return try {
            block()
        } catch (e: DeadObjectException) {
            shizukuManager.refreshStatus()
            OperationResult.Failure("SHIZUKU_DISCONNECTED", "Shizuku binder disconnected", e)
        } catch (e: RemoteException) {
            shizukuManager.refreshStatus()
            OperationResult.Failure("SHIZUKU_DISCONNECTED", "Shizuku IPC error: ${e.message}", e)
        } catch (e: Exception) {
            OperationResult.Failure("SHIZUKU_ERROR", e.message ?: "Unexpected Shizuku error", e)
        }
    }

    suspend fun copyToLocalTempFile(
        sourcePath: String,
        destFile: File
    ): OperationResult<File> = withContext(Dispatchers.IO) {
        val normSrc = PathSecurity.normalizePath(sourcePath)
        checkBlockedPath(normSrc)?.let { return@withContext it }

        val service = requireServiceOrFailure()
        if (service is OperationResult.Failure) return@withContext service
        val ipc = (service as OperationResult.Success).data

        return@withContext executeIpc<File> {
            if (!ipc.exists(normSrc) || ipc.isDirectory(normSrc)) {
                return@executeIpc OperationResult.Failure("NOT_FOUND", "File does not exist: $normSrc")
            }
            destFile.parentFile?.mkdirs()
            var readFailed = false
            FileOutputStream(destFile).use { out ->
                var offset = 0L
                val chunkSize = 262144
                while (true) {
                    val chunk = ipc.readFileChunk(normSrc, offset, chunkSize)
                    if (chunk == null) {
                        readFailed = true
                        break
                    }
                    if (chunk.isEmpty()) break
                    out.write(chunk)
                    offset += chunk.size
                }
            }
            if (readFailed) {
                OperationResult.Failure("READ_FAILED", "Shizuku could not read $normSrc")
            } else {
                OperationResult.Success(destFile)
            }
        }
    }

    private fun jsonToFileEntry(obj: JSONObject): FileEntry {
        val isDir = obj.optBoolean("isDirectory", false)
        val ext = obj.optString("extension", "").lowercase()
        val mime = if (isDir || ext.isEmpty()) {
            null
        } else {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        }
        val canWrite = obj.optBoolean("canWrite", false)
        return FileEntry(
            name = obj.optString("name", ""),
            path = PathSecurity.normalizePath(obj.optString("path", "")),
            uriString = null,
            isDirectory = isDir,
            sizeBytes = if (obj.isNull("sizeBytes")) null else obj.optLong("sizeBytes"),
            lastModifiedMillis = if (obj.isNull("lastModifiedMillis")) null else obj.optLong("lastModifiedMillis"),
            creationTimeMillis = if (obj.isNull("creationTimeMillis")) null else obj.optLong("creationTimeMillis"),
            extension = ext,
            mimeType = mime,
            isHidden = obj.optBoolean("isHidden", false),
            isSymlink = obj.optBoolean("isSymlink", false),
            backendType = BackendType.SHIZUKU,
            accessStatus = if (canWrite) AccessStatus.WRITE_ENABLED else AccessStatus.READ_ONLY,
            childCount = if (obj.isNull("childCount")) null else obj.optInt("childCount")
        )
    }

    private fun disconnectedCapabilities(): StorageCapabilities {
        return StorageCapabilities(
            backend = BackendType.SHIZUKU,
            accessStatus = AccessStatus.SHIZUKU_DISCONNECTED,
            reasonCode = "SHIZUKU_DISCONNECTED",
            humanReadableReason = "Shizuku binder disconnected."
        )
    }

    companion object {
        private fun isInternalAppPrivatePath(normPath: String): Boolean {
            return PathSecurity.isDescendantOrSame("/data/user/0", normPath) ||
                PathSecurity.isDescendantOrSame("/data/data", normPath) ||
                PathSecurity.isDescendantOrSame("/data/user_de/0", normPath)
        }
    }
}
