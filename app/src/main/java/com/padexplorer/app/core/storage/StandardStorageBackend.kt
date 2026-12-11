package com.padexplorer.app.core.storage

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import com.padexplorer.app.core.model.AccessStatus
import com.padexplorer.app.core.model.BackendType
import com.padexplorer.app.core.model.FileEntry
import com.padexplorer.app.core.model.OperationResult
import com.padexplorer.app.core.model.StorageCapabilities
import com.padexplorer.app.core.security.PathSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes

class StandardStorageBackend(
    private val context: Context
) : StorageBackend {

    override val backendType: BackendType = BackendType.STANDARD

    override suspend fun detectCapabilities(path: String): StorageCapabilities =
        withContext(Dispatchers.IO) {
            detectCapabilitiesSync(path)
        }

    private fun detectCapabilitiesSync(rawPath: String): StorageCapabilities {
        val normPath = PathSecurity.normalizePath(rawPath)

        if (isInternalAppPrivateRoot(normPath)) {
            return StorageCapabilities(
                backend = BackendType.STANDARD,
                accessStatus = AccessStatus.ACCESS_RESTRICTED,
                reasonCode = "APP_PRIVATE_INTERNAL_STORAGE",
                humanReadableReason = "App-private internal storage (/data/user/0) is isolated by Android SELinux and cannot be accessed by Standard storage."
            )
        }

        if (isScopedAndroidDataOrObb(normPath)) {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                StorageCapabilities(
                    backend = BackendType.STANDARD,
                    accessStatus = AccessStatus.ACCESS_RESTRICTED,
                    reasonCode = "SCOPED_STORAGE_RESTRICTED",
                    humanReadableReason = "Android 11+ restricts Standard file access to Android/data and Android/obb. Use Shizuku or grant folder access via SAF."
                )
            } else if (!hasLegacyReadPermission()) {
                StorageCapabilities(
                    backend = BackendType.STANDARD,
                    accessStatus = AccessStatus.PERMISSION_REQUIRED,
                    reasonCode = "READ_EXTERNAL_STORAGE_REQUIRED",
                    humanReadableReason = "Storage read permission is required to access this folder."
                )
            } else {
                buildFileCapabilities(File(normPath))
            }
        }

        if (!hasStorageAccessPermission()) {
            val reasonCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                "MANAGE_EXTERNAL_STORAGE_REQUIRED"
            } else {
                "READ_EXTERNAL_STORAGE_REQUIRED"
            }
            val reason = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                "All Files Access (MANAGE_EXTERNAL_STORAGE) is required to browse and manage shared storage."
            } else {
                "Storage permission (READ_EXTERNAL_STORAGE) is required to browse shared storage."
            }
            return StorageCapabilities(
                backend = BackendType.STANDARD,
                accessStatus = AccessStatus.PERMISSION_REQUIRED,
                reasonCode = reasonCode,
                humanReadableReason = reason
            )
        }

        return buildFileCapabilities(File(normPath))
    }

    private fun buildFileCapabilities(file: File): StorageCapabilities {
        val canRead = file.canRead()
        val canWrite = file.canWrite() && hasLegacyWriteOrManagePermission()

        if (!canRead && file.exists()) {
            return StorageCapabilities(
                backend = BackendType.STANDARD,
                accessStatus = AccessStatus.ACCESS_RESTRICTED,
                reasonCode = "POSIX_READ_DENIED",
                humanReadableReason = "Standard backend lacks read permission for ${file.path}."
            )
        }

        val status = if (canWrite) AccessStatus.WRITE_ENABLED else AccessStatus.READ_ONLY
        return StorageCapabilities(
            backend = BackendType.STANDARD,
            accessStatus = status,
            canList = canRead,
            canReadFiles = canRead,
            canReadMetadata = file.exists(),
            canCalculateRecursiveSize = canRead,
            canCreateDirectories = canWrite,
            canCreateFiles = canWrite,
            canCopy = canRead,
            canMove = canWrite,
            canRename = canWrite,
            canDelete = canWrite
        )
    }

    override suspend fun listDirectory(
        path: String,
        includeHidden: Boolean
    ): OperationResult<List<FileEntry>> = withContext(Dispatchers.IO) {
        val normPath = PathSecurity.normalizePath(path)
        val caps = detectCapabilitiesSync(normPath)
        if (!caps.canList) {
            return@withContext OperationResult.Failure(
                errorCode = caps.reasonCode ?: caps.accessStatus.name,
                message = caps.humanReadableReason ?: "Cannot list directory: $normPath"
            )
        }

        val dir = File(normPath)
        if (!dir.exists()) {
            return@withContext OperationResult.Failure("NOT_FOUND", "Directory does not exist: $normPath")
        }
        if (!dir.isDirectory) {
            return@withContext OperationResult.Failure("NOT_A_DIRECTORY", "Path is not a directory: $normPath")
        }

        val children = dir.listFiles()
            ?: return@withContext OperationResult.Failure(
                errorCode = "LIST_FAILED",
                message = "Unable to list directory contents: $normPath"
            )

        val entries = children.mapNotNull { child ->
            val isHidden = child.isHidden || child.name.startsWith(".")
            if (!includeHidden && isHidden) return@mapNotNull null
            toFileEntry(child, caps.accessStatus)
        }
        OperationResult.Success(entries)
    }

    override suspend fun getMetadata(path: String): OperationResult<FileEntry> =
        withContext(Dispatchers.IO) {
            val normPath = PathSecurity.normalizePath(path)
            val caps = detectCapabilitiesSync(normPath)
            if (caps.accessStatus == AccessStatus.ACCESS_RESTRICTED ||
                caps.accessStatus == AccessStatus.PERMISSION_REQUIRED
            ) {
                return@withContext OperationResult.Failure(
                    errorCode = caps.reasonCode ?: caps.accessStatus.name,
                    message = caps.humanReadableReason ?: "Access denied: $normPath"
                )
            }

            val file = File(normPath)
            if (!file.exists() && !PathSecurity.isSymlink(file)) {
                return@withContext OperationResult.Failure("NOT_FOUND", "Path does not exist: $normPath")
            }
            OperationResult.Success(toFileEntry(file, caps.accessStatus))
        }

    override suspend fun createDirectory(
        parentPath: String,
        name: String
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        if (!PathSecurity.isValidFileName(name)) {
            return@withContext OperationResult.Failure("INVALID_NAME", "Invalid directory name: $name")
        }
        val normParent = PathSecurity.normalizePath(parentPath)
        val caps = detectCapabilitiesSync(normParent)
        if (!caps.canCreateDirectories) {
            return@withContext OperationResult.Failure(
                errorCode = caps.reasonCode ?: "PERMISSION_DENIED",
                message = caps.humanReadableReason ?: "Cannot create directory in: $normParent"
            )
        }

        val target = File(normParent, name)
        if (target.exists()) {
            return@withContext OperationResult.Failure("ALREADY_EXISTS", "Directory already exists: ${target.path}")
        }
        if (!target.mkdirs() && !target.isDirectory) {
            return@withContext OperationResult.Failure("CREATE_FAILED", "Failed to create directory: ${target.path}")
        }
        OperationResult.Success(toFileEntry(target, caps.accessStatus))
    }

    override suspend fun createEmptyFile(
        parentPath: String,
        name: String
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        if (!PathSecurity.isValidFileName(name)) {
            return@withContext OperationResult.Failure("INVALID_NAME", "Invalid file name: $name")
        }
        val normParent = PathSecurity.normalizePath(parentPath)
        val caps = detectCapabilitiesSync(normParent)
        if (!caps.canCreateFiles) {
            return@withContext OperationResult.Failure(
                errorCode = caps.reasonCode ?: "PERMISSION_DENIED",
                message = caps.humanReadableReason ?: "Cannot create file in: $normParent"
            )
        }

        val target = File(normParent, name)
        if (target.exists()) {
            return@withContext OperationResult.Failure("ALREADY_EXISTS", "File already exists: ${target.path}")
        }
        return@withContext try {
            if (target.createNewFile()) {
                OperationResult.Success(toFileEntry(target, caps.accessStatus))
            } else {
                OperationResult.Failure("CREATE_FAILED", "Failed to create file: ${target.path}")
            }
        } catch (e: Exception) {
            OperationResult.Failure("CREATE_FAILED", e.message ?: "Failed to create file", e)
        }
    }

    override suspend fun rename(path: String, newName: String): OperationResult<FileEntry> =
        withContext(Dispatchers.IO) {
            if (!PathSecurity.isValidFileName(newName)) {
                return@withContext OperationResult.Failure("INVALID_NAME", "Invalid name: $newName")
            }
            val normPath = PathSecurity.normalizePath(path)
            val caps = detectCapabilitiesSync(normPath)
            if (!caps.canRename) {
                return@withContext OperationResult.Failure(
                    errorCode = caps.reasonCode ?: "PERMISSION_DENIED",
                    message = caps.humanReadableReason ?: "Cannot rename: $normPath"
                )
            }

            val source = File(normPath)
            val parent = source.parentFile
                ?: return@withContext OperationResult.Failure("INVALID_PATH", "Cannot rename root path")
            if (!source.exists()) {
                return@withContext OperationResult.Failure("NOT_FOUND", "Source does not exist: $normPath")
            }

            val dest = File(parent, newName)
            if (dest.exists()) {
                return@withContext OperationResult.Failure("ALREADY_EXISTS", "Target already exists: ${dest.path}")
            }

            if (source.renameTo(dest)) {
                OperationResult.Success(toFileEntry(dest, caps.accessStatus))
            } else {
                OperationResult.Failure("RENAME_FAILED", "Failed to rename ${source.name} to $newName")
            }
        }

    override suspend fun copy(
        sourcePath: String,
        destDirPath: String,
        overwrite: Boolean
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        val normSrc = PathSecurity.normalizePath(sourcePath)
        val normDestDir = PathSecurity.normalizePath(destDirPath)

        val srcCaps = detectCapabilitiesSync(normSrc)
        if (!srcCaps.canCopy) {
            return@withContext OperationResult.Failure(
                errorCode = srcCaps.reasonCode ?: "PERMISSION_DENIED",
                message = srcCaps.humanReadableReason ?: "Cannot read source: $normSrc"
            )
        }
        val destCaps = detectCapabilitiesSync(normDestDir)
        if (!destCaps.canCreateFiles) {
            return@withContext OperationResult.Failure(
                errorCode = destCaps.reasonCode ?: "PERMISSION_DENIED",
                message = destCaps.humanReadableReason ?: "Cannot write to destination: $normDestDir"
            )
        }

        val srcFile = File(normSrc)
        val destDir = File(normDestDir)
        if (!srcFile.exists()) {
            return@withContext OperationResult.Failure("NOT_FOUND", "Source does not exist: $normSrc")
        }
        if (!destDir.exists() || !destDir.isDirectory) {
            return@withContext OperationResult.Failure("NOT_A_DIRECTORY", "Destination is not a directory: $normDestDir")
        }
        if (srcFile.isDirectory && PathSecurity.isDescendantOrSame(normSrc, normDestDir)) {
            return@withContext OperationResult.Failure("INVALID_OPERATION", "Cannot copy a directory into itself")
        }

        val destFile = File(destDir, srcFile.name)
        if (destFile.exists() && !overwrite) {
            return@withContext OperationResult.Failure("ALREADY_EXISTS", "Destination already exists: ${destFile.path}")
        }

        return@withContext try {
            copyRecursivelySafe(srcFile, destFile, overwrite, HashSet())
            OperationResult.Success(toFileEntry(destFile, destCaps.accessStatus))
        } catch (e: Exception) {
            OperationResult.Failure("COPY_FAILED", e.message ?: "Copy failed", e)
        }
    }

    override suspend fun move(
        sourcePath: String,
        destDirPath: String,
        overwrite: Boolean
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        val normSrc = PathSecurity.normalizePath(sourcePath)
        val normDestDir = PathSecurity.normalizePath(destDirPath)

        val srcCaps = detectCapabilitiesSync(normSrc)
        if (!srcCaps.canMove) {
            return@withContext OperationResult.Failure(
                errorCode = srcCaps.reasonCode ?: "PERMISSION_DENIED",
                message = srcCaps.humanReadableReason ?: "Cannot move source: $normSrc"
            )
        }
        val destCaps = detectCapabilitiesSync(normDestDir)
        if (!destCaps.canCreateFiles) {
            return@withContext OperationResult.Failure(
                errorCode = destCaps.reasonCode ?: "PERMISSION_DENIED",
                message = destCaps.humanReadableReason ?: "Cannot write to destination: $normDestDir"
            )
        }

        val srcFile = File(normSrc)
        val destDir = File(normDestDir)
        if (!srcFile.exists()) {
            return@withContext OperationResult.Failure("NOT_FOUND", "Source does not exist: $normSrc")
        }
        if (!destDir.exists() || !destDir.isDirectory) {
            return@withContext OperationResult.Failure("NOT_A_DIRECTORY", "Destination is not a directory: $normDestDir")
        }
        if (srcFile.isDirectory && PathSecurity.isDescendantOrSame(normSrc, normDestDir)) {
            return@withContext OperationResult.Failure("INVALID_OPERATION", "Cannot move a directory into itself")
        }

        val destFile = File(destDir, srcFile.name)
        if (destFile.canonicalPath == srcFile.canonicalPath) {
            return@withContext OperationResult.Success(toFileEntry(destFile, destCaps.accessStatus))
        }
        if (destFile.exists()) {
            if (!overwrite) {
                return@withContext OperationResult.Failure("ALREADY_EXISTS", "Destination already exists: ${destFile.path}")
            }
            if (!destFile.deleteRecursively()) {
                return@withContext OperationResult.Failure("DELETE_FAILED", "Cannot overwrite existing destination: ${destFile.path}")
            }
        }

        if (srcFile.renameTo(destFile)) {
            return@withContext OperationResult.Success(toFileEntry(destFile, destCaps.accessStatus))
        }

        return@withContext try {
            copyRecursivelySafe(srcFile, destFile, overwrite = true, visited = HashSet())
            if (!srcFile.deleteRecursively()) {
                OperationResult.Failure("MOVE_PARTIAL", "Copied to destination, but failed to remove source: $normSrc")
            } else {
                OperationResult.Success(toFileEntry(destFile, destCaps.accessStatus))
            }
        } catch (e: Exception) {
            OperationResult.Failure("MOVE_FAILED", e.message ?: "Move failed", e)
        }
    }

    override suspend fun delete(path: String, recursive: Boolean): OperationResult<Unit> =
        withContext(Dispatchers.IO) {
            val normPath = PathSecurity.normalizePath(path)
            val caps = detectCapabilitiesSync(normPath)
            if (!caps.canDelete) {
                return@withContext OperationResult.Failure(
                    errorCode = caps.reasonCode ?: "PERMISSION_DENIED",
                    message = caps.humanReadableReason ?: "Cannot delete: $normPath"
                )
            }

            val file = File(normPath)
            if (!file.exists() && !PathSecurity.isSymlink(file)) {
                return@withContext OperationResult.Failure("NOT_FOUND", "Path does not exist: $normPath")
            }

            val deleted = if (file.isDirectory && !PathSecurity.isSymlink(file)) {
                if (recursive) {
                    file.deleteRecursively()
                } else {
                    file.delete()
                }
            } else {
                file.delete()
            }

            if (deleted) {
                OperationResult.Success(Unit)
            } else {
                OperationResult.Failure("DELETE_FAILED", "Failed to delete: $normPath")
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
        val caps = detectCapabilitiesSync(normRoot)
        if (!caps.canList) {
            return@withContext OperationResult.Failure(
                errorCode = caps.reasonCode ?: caps.accessStatus.name,
                message = caps.humanReadableReason ?: "Cannot search directory: $normRoot"
            )
        }

        val rootDir = File(normRoot)
        if (!rootDir.exists() || !rootDir.isDirectory) {
            return@withContext OperationResult.Failure("NOT_A_DIRECTORY", "Root is not a directory: $normRoot")
        }

        val normalizedQuery = query.trim().lowercase()
        val normalizedExt = extensionFilter?.trim()?.removePrefix(".")?.lowercase()?.takeIf { it.isNotEmpty() }
        val results = mutableListOf<FileEntry>()
        val visitedDirs = HashSet<String>()
        val queue = ArrayDeque<File>()
        queue.addLast(rootDir)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val canonical = try {
                current.canonicalPath
            } catch (_: Exception) {
                continue
            }
            if (!visitedDirs.add(canonical)) continue

            val children = current.listFiles() ?: continue
            for (child in children) {
                val isHidden = child.isHidden || child.name.startsWith(".")
                if (!includeHidden && isHidden) continue

                val nameMatches = normalizedQuery.isEmpty() || child.name.lowercase().contains(normalizedQuery)
                val extMatches = normalizedExt == null ||
                    (!child.isDirectory && child.extension.lowercase() == normalizedExt)

                if (nameMatches && extMatches) {
                    results.add(toFileEntry(child, caps.accessStatus))
                }

                if (recursive && child.isDirectory && !PathSecurity.isSymlink(child)) {
                    queue.addLast(child)
                }
            }
        }

        OperationResult.Success(results)
    }

    private fun copyRecursivelySafe(
        src: File,
        dest: File,
        overwrite: Boolean,
        visited: MutableSet<String>
    ) {
        if (src.isDirectory && !PathSecurity.isSymlink(src)) {
            val canonical = src.canonicalPath
            if (!visited.add(canonical)) return
            if (!dest.exists() && !dest.mkdirs()) {
                throw IllegalStateException("Cannot create destination directory: ${dest.path}")
            }
            src.listFiles()?.forEach { child ->
                copyRecursivelySafe(child, File(dest, child.name), overwrite, visited)
            }
        } else {
            val options = if (overwrite) {
                arrayOf(StandardCopyOption.REPLACE_EXISTING)
            } else {
                emptyArray()
            }
            Files.copy(src.toPath(), dest.toPath(), *options)
        }
    }

    private fun toFileEntry(file: File, accessStatus: AccessStatus): FileEntry {
        val nioPath = file.toPath()
        val attrs = try {
            Files.readAttributes(nioPath, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        } catch (_: Exception) {
            null
        }
        val isSymlink = attrs?.isSymbolicLink ?: PathSecurity.isSymlink(nioPath)
        val isDir = attrs?.isDirectory ?: file.isDirectory
        val ext = if (isDir) "" else file.extension.lowercase()
        val mime = if (isDir || ext.isEmpty()) {
            null
        } else {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        }
        val sizeBytes = if (isDir) {
            null
        } else {
            attrs?.size() ?: file.length()
        }
        val lastModified = attrs?.lastModifiedTime()?.toMillis()?.takeIf { it > 0L }
            ?: file.lastModified().takeIf { it > 0L }
        val creationTime = attrs?.creationTime()?.toMillis()?.takeIf { it > 0L }
        val childCount = if (isDir && file.canRead()) {
            file.list()?.size
        } else {
            null
        }

        return FileEntry(
            name = file.name.ifEmpty { "/" },
            path = PathSecurity.normalizePath(file.absolutePath),
            uriString = null,
            isDirectory = isDir,
            sizeBytes = sizeBytes,
            lastModifiedMillis = lastModified,
            creationTimeMillis = creationTime,
            extension = ext,
            mimeType = mime,
            isHidden = file.isHidden || file.name.startsWith("."),
            isSymlink = isSymlink,
            backendType = BackendType.STANDARD,
            accessStatus = accessStatus,
            childCount = childCount
        )
    }

    private fun hasStorageAccessPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            hasLegacyReadPermission()
        }
    }

    private fun hasLegacyReadPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasLegacyWriteOrManagePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    companion object {
        private const val ANDROID_DATA_PREFIX = "/storage/emulated/0/Android/data"
        private const val ANDROID_OBB_PREFIX = "/storage/emulated/0/Android/obb"
        private const val DATA_USER_0_PREFIX = "/data/user/0"
        private const val DATA_DATA_PREFIX = "/data/data"
        private const val DATA_USER_DE_0_PREFIX = "/data/user_de/0"

        fun isScopedAndroidDataOrObb(normPath: String): Boolean {
            return PathSecurity.isDescendantOrSame(ANDROID_DATA_PREFIX, normPath) ||
                PathSecurity.isDescendantOrSame(ANDROID_OBB_PREFIX, normPath)
        }

        fun isInternalAppPrivateRoot(normPath: String): Boolean {
            return PathSecurity.isDescendantOrSame(DATA_USER_0_PREFIX, normPath) ||
                PathSecurity.isDescendantOrSame(DATA_DATA_PREFIX, normPath) ||
                PathSecurity.isDescendantOrSame(DATA_USER_DE_0_PREFIX, normPath)
        }
    }
}
