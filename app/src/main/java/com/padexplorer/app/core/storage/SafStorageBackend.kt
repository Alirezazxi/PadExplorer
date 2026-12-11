package com.padexplorer.app.core.storage

import android.content.Context
import android.content.UriPermission
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.padexplorer.app.core.model.AccessStatus
import com.padexplorer.app.core.model.BackendType
import com.padexplorer.app.core.model.FileEntry
import com.padexplorer.app.core.model.OperationResult
import com.padexplorer.app.core.model.StorageCapabilities
import com.padexplorer.app.core.security.PathSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SafStorageBackend(
    private val context: Context
) : StorageBackend {

    override val backendType: BackendType = BackendType.SAF

    private data class ResolvedSafTarget(
        val documentFile: DocumentFile,
        val posixPath: String,
        val treePermission: UriPermission?
    )

    override suspend fun detectCapabilities(path: String): StorageCapabilities =
        withContext(Dispatchers.IO) {
            detectCapabilitiesSync(path)
        }

    private fun detectCapabilitiesSync(path: String): StorageCapabilities {
        val resolved = resolveTarget(path)
            ?: return StorageCapabilities(
                backend = BackendType.SAF,
                accessStatus = AccessStatus.PERMISSION_REQUIRED,
                reasonCode = "SAF_NOT_GRANTED",
                humanReadableReason = "No persisted SAF folder permission covers this path."
            )

        val doc = resolved.documentFile
        val permRead = resolved.treePermission?.isReadPermission ?: true
        val permWrite = resolved.treePermission?.isWritePermission ?: true

        val canRead = permRead && doc.canRead()
        val canWrite = permWrite && doc.canWrite()

        if (!canRead) {
            return StorageCapabilities(
                backend = BackendType.SAF,
                accessStatus = AccessStatus.ACCESS_RESTRICTED,
                reasonCode = "SAF_READ_DENIED",
                humanReadableReason = "SAF document provider denied read access for this location."
            )
        }

        val status = if (canWrite) AccessStatus.WRITE_ENABLED else AccessStatus.READ_ONLY
        return StorageCapabilities(
            backend = BackendType.SAF,
            accessStatus = status,
            canList = canRead && doc.isDirectory,
            canReadFiles = canRead,
            canReadMetadata = doc.exists(),
            canCalculateRecursiveSize = canRead && doc.isDirectory,
            canCreateDirectories = canWrite && doc.isDirectory,
            canCreateFiles = canWrite && doc.isDirectory,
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
        val resolved = resolveTarget(path)
            ?: return@withContext OperationResult.Failure(
                errorCode = "SAF_NOT_GRANTED",
                message = "No persisted SAF permission covers: $path"
            )

        val dir = resolved.documentFile
        if (!dir.exists()) {
            return@withContext OperationResult.Failure("NOT_FOUND", "Directory does not exist: $path")
        }
        if (!dir.isDirectory) {
            return@withContext OperationResult.Failure("NOT_A_DIRECTORY", "Path is not a directory: $path")
        }
        if (!dir.canRead()) {
            return@withContext OperationResult.Failure("PERMISSION_DENIED", "Cannot read SAF directory: $path")
        }

        val status = if (resolved.treePermission?.isWritePermission != false && dir.canWrite()) {
            AccessStatus.WRITE_ENABLED
        } else {
            AccessStatus.READ_ONLY
        }

        val entries = dir.listFiles().mapNotNull { child ->
            val name = child.name ?: return@mapNotNull null
            val isHidden = name.startsWith(".")
            if (!includeHidden && isHidden) return@mapNotNull null
            val childPosix = if (resolved.posixPath.startsWith("content://")) {
                child.uri.toString()
            } else {
                PathSecurity.joinPath(resolved.posixPath, name)
            }
            toFileEntry(child, childPosix, status)
        }
        OperationResult.Success(entries)
    }

    override suspend fun getMetadata(path: String): OperationResult<FileEntry> =
        withContext(Dispatchers.IO) {
            val resolved = resolveTarget(path)
                ?: return@withContext OperationResult.Failure(
                    errorCode = "SAF_NOT_GRANTED",
                    message = "No persisted SAF permission covers: $path"
                )
            val doc = resolved.documentFile
            if (!doc.exists()) {
                return@withContext OperationResult.Failure("NOT_FOUND", "Document does not exist: $path")
            }
            val status = if (resolved.treePermission?.isWritePermission != false && doc.canWrite()) {
                AccessStatus.WRITE_ENABLED
            } else {
                AccessStatus.READ_ONLY
            }
            OperationResult.Success(toFileEntry(doc, resolved.posixPath, status))
        }

    override suspend fun createDirectory(
        parentPath: String,
        name: String
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        if (!PathSecurity.isValidFileName(name)) {
            return@withContext OperationResult.Failure("INVALID_NAME", "Invalid directory name: $name")
        }
        val resolved = resolveTarget(parentPath)
            ?: return@withContext OperationResult.Failure(
                errorCode = "SAF_NOT_GRANTED",
                message = "No persisted SAF permission covers: $parentPath"
            )
        val parent = resolved.documentFile
        if (!parent.isDirectory || !parent.canWrite() || resolved.treePermission?.isWritePermission == false) {
            return@withContext OperationResult.Failure("PERMISSION_DENIED", "Cannot write to SAF directory: $parentPath")
        }
        if (parent.findFile(name) != null) {
            return@withContext OperationResult.Failure("ALREADY_EXISTS", "Directory already exists: $name")
        }
        val created = parent.createDirectory(name)
            ?: return@withContext OperationResult.Failure("CREATE_FAILED", "SAF provider failed to create directory: $name")

        val childPosix = if (resolved.posixPath.startsWith("content://")) {
            created.uri.toString()
        } else {
            PathSecurity.joinPath(resolved.posixPath, created.name ?: name)
        }
        OperationResult.Success(toFileEntry(created, childPosix, AccessStatus.WRITE_ENABLED))
    }

    override suspend fun createEmptyFile(
        parentPath: String,
        name: String
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        if (!PathSecurity.isValidFileName(name)) {
            return@withContext OperationResult.Failure("INVALID_NAME", "Invalid file name: $name")
        }
        val resolved = resolveTarget(parentPath)
            ?: return@withContext OperationResult.Failure(
                errorCode = "SAF_NOT_GRANTED",
                message = "No persisted SAF permission covers: $parentPath"
            )
        val parent = resolved.documentFile
        if (!parent.isDirectory || !parent.canWrite() || resolved.treePermission?.isWritePermission == false) {
            return@withContext OperationResult.Failure("PERMISSION_DENIED", "Cannot write to SAF directory: $parentPath")
        }
        if (parent.findFile(name) != null) {
            return@withContext OperationResult.Failure("ALREADY_EXISTS", "File already exists: $name")
        }

        val ext = name.substringAfterLast('.', "").lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        val created = parent.createFile(mime, name)
            ?: return@withContext OperationResult.Failure("CREATE_FAILED", "SAF provider failed to create file: $name")

        val childPosix = if (resolved.posixPath.startsWith("content://")) {
            created.uri.toString()
        } else {
            PathSecurity.joinPath(resolved.posixPath, created.name ?: name)
        }
        OperationResult.Success(toFileEntry(created, childPosix, AccessStatus.WRITE_ENABLED))
    }

    override suspend fun rename(path: String, newName: String): OperationResult<FileEntry> =
        withContext(Dispatchers.IO) {
            if (!PathSecurity.isValidFileName(newName)) {
                return@withContext OperationResult.Failure("INVALID_NAME", "Invalid name: $newName")
            }
            val resolved = resolveTarget(path)
                ?: return@withContext OperationResult.Failure(
                    errorCode = "SAF_NOT_GRANTED",
                    message = "No persisted SAF permission covers: $path"
                )
            val doc = resolved.documentFile
            if (!doc.canWrite() || resolved.treePermission?.isWritePermission == false) {
                return@withContext OperationResult.Failure("PERMISSION_DENIED", "Cannot rename SAF document: $path")
            }
            if (!doc.renameTo(newName)) {
                return@withContext OperationResult.Failure("RENAME_FAILED", "SAF provider failed to rename to $newName")
            }
            val newPosix = if (resolved.posixPath.startsWith("content://")) {
                doc.uri.toString()
            } else {
                val parentPosix = resolved.posixPath.substringBeforeLast('/', "")
                if (parentPosix.isEmpty()) "/$newName" else "$parentPosix/$newName"
            }
            OperationResult.Success(toFileEntry(doc, newPosix, AccessStatus.WRITE_ENABLED))
        }

    override suspend fun copy(
        sourcePath: String,
        destDirPath: String,
        overwrite: Boolean
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        val srcResolved = resolveTarget(sourcePath)
            ?: return@withContext OperationResult.Failure("SAF_NOT_GRANTED", "No SAF permission for source: $sourcePath")
        val destResolved = resolveTarget(destDirPath)
            ?: return@withContext OperationResult.Failure("SAF_NOT_GRANTED", "No SAF permission for destination: $destDirPath")

        val srcDoc = srcResolved.documentFile
        val destDir = destResolved.documentFile
        if (!srcDoc.exists() || !srcDoc.canRead()) {
            return@withContext OperationResult.Failure("PERMISSION_DENIED", "Cannot read source: $sourcePath")
        }
        if (!destDir.isDirectory || !destDir.canWrite() || destResolved.treePermission?.isWritePermission == false) {
            return@withContext OperationResult.Failure("PERMISSION_DENIED", "Cannot write to destination: $destDirPath")
        }
        if (srcDoc.isDirectory && !srcResolved.posixPath.startsWith("content://") &&
            !destResolved.posixPath.startsWith("content://") &&
            PathSecurity.isDescendantOrSame(srcResolved.posixPath, destResolved.posixPath)
        ) {
            return@withContext OperationResult.Failure("INVALID_OPERATION", "Cannot copy a directory into itself")
        }

        val name = srcDoc.name ?: "unnamed"
        val existing = destDir.findFile(name)
        if (existing != null && !overwrite) {
            return@withContext OperationResult.Failure("ALREADY_EXISTS", "Destination already exists: $name")
        }

        return@withContext try {
            val copied = copyDocumentRecursively(srcDoc, destDir, overwrite)
            val childPosix = if (destResolved.posixPath.startsWith("content://")) {
                copied.uri.toString()
            } else {
                PathSecurity.joinPath(destResolved.posixPath, copied.name ?: name)
            }
            OperationResult.Success(toFileEntry(copied, childPosix, AccessStatus.WRITE_ENABLED))
        } catch (e: Exception) {
            OperationResult.Failure("COPY_FAILED", e.message ?: "SAF copy failed", e)
        }
    }

    override suspend fun move(
        sourcePath: String,
        destDirPath: String,
        overwrite: Boolean
    ): OperationResult<FileEntry> = withContext(Dispatchers.IO) {
        val srcResolved = resolveTarget(sourcePath)
            ?: return@withContext OperationResult.Failure("SAF_NOT_GRANTED", "No SAF permission for source: $sourcePath")
        if (!srcResolved.documentFile.canWrite() || srcResolved.treePermission?.isWritePermission == false) {
            return@withContext OperationResult.Failure("PERMISSION_DENIED", "Cannot delete source after move: $sourcePath")
        }
        val copyResult = copy(sourcePath, destDirPath, overwrite)
        if (copyResult is OperationResult.Failure) return@withContext copyResult

        val copiedEntry = (copyResult as OperationResult.Success).data
        if (!srcResolved.documentFile.delete()) {
            OperationResult.Failure("MOVE_PARTIAL", "Copied to destination, but failed to delete SAF source: $sourcePath")
        } else {
            OperationResult.Success(copiedEntry)
        }
    }

    override suspend fun delete(path: String, recursive: Boolean): OperationResult<Unit> =
        withContext(Dispatchers.IO) {
            val resolved = resolveTarget(path)
                ?: return@withContext OperationResult.Failure("SAF_NOT_GRANTED", "No SAF permission for: $path")
            val doc = resolved.documentFile
            if (!doc.exists()) {
                return@withContext OperationResult.Failure("NOT_FOUND", "Document does not exist: $path")
            }
            if (!doc.canWrite() || resolved.treePermission?.isWritePermission == false) {
                return@withContext OperationResult.Failure("PERMISSION_DENIED", "Cannot delete SAF document: $path")
            }
            if (doc.isDirectory && !recursive && doc.listFiles().isNotEmpty()) {
                return@withContext OperationResult.Failure("NOT_EMPTY", "Directory is not empty: $path")
            }
            if (doc.delete()) {
                OperationResult.Success(Unit)
            } else {
                OperationResult.Failure("DELETE_FAILED", "SAF provider failed to delete: $path")
            }
        }

    override suspend fun search(
        rootPath: String,
        query: String,
        extensionFilter: String?,
        recursive: Boolean,
        includeHidden: Boolean
    ): OperationResult<List<FileEntry>> = withContext(Dispatchers.IO) {
        val resolved = resolveTarget(rootPath)
            ?: return@withContext OperationResult.Failure("SAF_NOT_GRANTED", "No SAF permission for: $rootPath")
        val rootDoc = resolved.documentFile
        if (!rootDoc.isDirectory || !rootDoc.canRead()) {
            return@withContext OperationResult.Failure("PERMISSION_DENIED", "Cannot search SAF directory: $rootPath")
        }

        val status = if (resolved.treePermission?.isWritePermission != false && rootDoc.canWrite()) {
            AccessStatus.WRITE_ENABLED
        } else {
            AccessStatus.READ_ONLY
        }
        val normalizedQuery = query.trim().lowercase()
        val normalizedExt = extensionFilter?.trim()?.removePrefix(".")?.lowercase()?.takeIf { it.isNotEmpty() }

        val results = mutableListOf<FileEntry>()
        val queue = ArrayDeque<Pair<DocumentFile, String>>()
        queue.addLast(rootDoc to resolved.posixPath)

        while (queue.isNotEmpty()) {
            val (currentDoc, currentPosix) = queue.removeFirst()
            for (child in currentDoc.listFiles()) {
                val name = child.name ?: continue
                val isHidden = name.startsWith(".")
                if (!includeHidden && isHidden) continue

                val childPosix = if (currentPosix.startsWith("content://")) {
                    child.uri.toString()
                } else {
                    PathSecurity.joinPath(currentPosix, name)
                }

                val ext = if (child.isDirectory) "" else name.substringAfterLast('.', "").lowercase()
                val nameMatches = normalizedQuery.isEmpty() || name.lowercase().contains(normalizedQuery)
                val extMatches = normalizedExt == null || (!child.isDirectory && ext == normalizedExt)

                if (nameMatches && extMatches) {
                    results.add(toFileEntry(child, childPosix, status))
                }
                if (recursive && child.isDirectory) {
                    queue.addLast(child to childPosix)
                }
            }
        }

        OperationResult.Success(results)
    }

    fun getPersistedSafPaths(): List<String> {
        return context.contentResolver.persistedUriPermissions
            .filter { it.isReadPermission }
            .mapNotNull { perm ->
                try {
                    if (DocumentsContract.isTreeUri(perm.uri)) {
                        docIdToPosixPath(DocumentsContract.getTreeDocumentId(perm.uri)) ?: perm.uri.toString()
                    } else {
                        perm.uri.toString()
                    }
                } catch (_: Exception) {
                    null
                }
            }
    }

    private fun copyDocumentRecursively(
        src: DocumentFile,
        destDir: DocumentFile,
        overwrite: Boolean
    ): DocumentFile {
        val name = src.name ?: "unnamed"
        val existing = destDir.findFile(name)
        if (src.isDirectory) {
            val targetDir = when {
                existing != null && existing.isDirectory -> existing
                existing != null && overwrite -> {
                    existing.delete()
                    destDir.createDirectory(name)
                        ?: throw IllegalStateException("Failed to create directory: $name")
                }
                else -> destDir.createDirectory(name)
                    ?: throw IllegalStateException("Failed to create directory: $name")
            }
            for (child in src.listFiles()) {
                copyDocumentRecursively(child, targetDir, overwrite)
            }
            return targetDir
        } else {
            if (existing != null && overwrite) {
                existing.delete()
            }
            val mime = src.type ?: "application/octet-stream"
            val targetFile = destDir.createFile(mime, name)
                ?: throw IllegalStateException("Failed to create file: $name")
            context.contentResolver.openInputStream(src.uri)?.use { input ->
                context.contentResolver.openOutputStream(targetFile.uri, "wt")?.use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                } ?: throw IllegalStateException("Cannot open output stream for: $name")
            } ?: throw IllegalStateException("Cannot open input stream for: $name")
            return targetFile
        }
    }

    private fun resolveTarget(pathOrUri: String): ResolvedSafTarget? {
        if (pathOrUri.startsWith("content://", ignoreCase = true)) {
            val uri = try {
                Uri.parse(pathOrUri)
            } catch (_: Exception) {
                return null
            }
            val matchingPerm = context.contentResolver.persistedUriPermissions.firstOrNull { perm ->
                perm.isReadPermission && (perm.uri == uri || pathOrUri.startsWith(perm.uri.toString()))
            }
            val doc = if (DocumentsContract.isTreeUri(uri)) {
                DocumentFile.fromTreeUri(context, uri)
            } else {
                DocumentFile.fromSingleUri(context, uri)
            } ?: return null
            val posix = try {
                if (DocumentsContract.isTreeUri(uri)) {
                    docIdToPosixPath(DocumentsContract.getDocumentId(uri)) ?: pathOrUri
                } else {
                    pathOrUri
                }
            } catch (_: Exception) {
                pathOrUri
            }
            return ResolvedSafTarget(doc, posix, matchingPerm)
        }

        val normPath = PathSecurity.normalizePath(pathOrUri)
        val (targetVol, targetRel) = posixPathToVolumeAndRel(normPath) ?: return null

        var bestMatch: Pair<UriPermission, String>? = null
        for (perm in context.contentResolver.persistedUriPermissions) {
            if (!perm.isReadPermission) continue
            val treeDocId = try {
                if (DocumentsContract.isTreeUri(perm.uri)) {
                    DocumentsContract.getTreeDocumentId(perm.uri)
                } else {
                    continue
                }
            } catch (_: Exception) {
                continue
            }
            val colonIdx = treeDocId.indexOf(':')
            if (colonIdx <= 0) continue
            val treeVol = treeDocId.substring(0, colonIdx)
            val treeRel = treeDocId.substring(colonIdx + 1).trim('/')

            if (treeVol != targetVol) continue
            val covers = treeRel.isEmpty() ||
                targetRel == treeRel ||
                targetRel.startsWith("$treeRel/")
            if (!covers) continue

            val remaining = if (treeRel.isEmpty()) {
                targetRel
            } else {
                targetRel.removePrefix(treeRel).trimStart('/')
            }
            if (bestMatch == null || remaining.length < bestMatch.second.length) {
                bestMatch = perm to remaining
            }
        }

        val (perm, remainingRel) = bestMatch ?: return null
        var current: DocumentFile = DocumentFile.fromTreeUri(context, perm.uri) ?: return null
        if (remainingRel.isNotEmpty()) {
            for (segment in remainingRel.split('/')) {
                if (segment.isEmpty()) continue
                current = current.findFile(segment) ?: return null
            }
        }
        return ResolvedSafTarget(current, normPath, perm)
    }

    private fun posixPathToVolumeAndRel(normPath: String): Pair<String, String>? {
        return when {
            normPath == "/storage/emulated/0" -> "primary" to ""
            normPath.startsWith("/storage/emulated/0/") -> {
                "primary" to normPath.removePrefix("/storage/emulated/0/")
            }
            normPath.startsWith("/storage/") -> {
                val rest = normPath.removePrefix("/storage/")
                val slashIdx = rest.indexOf('/')
                if (slashIdx < 0) {
                    rest to ""
                } else {
                    rest.substring(0, slashIdx) to rest.substring(slashIdx + 1)
                }
            }
            else -> null
        }
    }

    private fun docIdToPosixPath(docId: String): String? {
        val colonIdx = docId.indexOf(':')
        if (colonIdx <= 0) return null
        val vol = docId.substring(0, colonIdx)
        val rel = docId.substring(colonIdx + 1).trim('/')
        val root = if (vol == "primary") "/storage/emulated/0" else "/storage/$vol"
        return if (rel.isEmpty()) root else "$root/$rel"
    }

    private fun toFileEntry(
        doc: DocumentFile,
        posixPath: String,
        accessStatus: AccessStatus
    ): FileEntry {
        val name = doc.name ?: posixPath.substringAfterLast('/', "unnamed")
        val isDir = doc.isDirectory
        val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
        val mime = if (isDir) {
            null
        } else {
            doc.type ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        }
        return FileEntry(
            name = name,
            path = posixPath,
            uriString = doc.uri.toString(),
            isDirectory = isDir,
            sizeBytes = if (isDir) null else doc.length(),
            lastModifiedMillis = doc.lastModified().takeIf { it > 0L },
            creationTimeMillis = null,
            extension = ext,
            mimeType = mime,
            isHidden = name.startsWith("."),
            isSymlink = false,
            backendType = BackendType.SAF,
            accessStatus = accessStatus,
            childCount = null
        )
    }
}
