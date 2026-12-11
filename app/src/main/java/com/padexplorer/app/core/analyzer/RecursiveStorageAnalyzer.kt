package com.padexplorer.app.core.analyzer

import com.padexplorer.app.core.model.BackendType
import com.padexplorer.app.core.model.ChildFolderSummary
import com.padexplorer.app.core.model.DirectoryAnalysisResult
import com.padexplorer.app.core.model.FileEntry
import com.padexplorer.app.core.model.OperationResult
import com.padexplorer.app.core.model.ScanProgress
import com.padexplorer.app.core.model.SortDirection
import com.padexplorer.app.core.model.SortOption
import com.padexplorer.app.core.storage.StorageBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Non-blocking, cancellable recursive directory analyzer on [Dispatchers.IO].
 *
 * Uses bounded concurrency ([maxConcurrency]) and iterative directory queues to avoid
 * exhausting threads or overflowing the call stack on deep directory hierarchies.
 */
class RecursiveStorageAnalyzer(
    private val cache: AnalysisCache? = null,
    private val maxConcurrency: Int = DEFAULT_MAX_CONCURRENCY
) {
    init {
        require(maxConcurrency > 0) { "maxConcurrency must be positive, was $maxConcurrency" }
    }

    private data class ChildAccumulator(
        val name: String,
        val path: String,
        val bytes: Long,
        val fileCount: Long,
        val subdirectoryCount: Long,
        val inaccessibleCount: Int,
        val accessibleEntries: Long,
        val lastModifiedMillis: Long?,
        val distribution: Map<String, Long>
    ) {
        fun toSummary(): ChildFolderSummary {
            // Distinguish 0-byte accessible folders (0L, complete=true) from unknown/inaccessible (null, complete=false)
            val resolvedSize: Long? = when {
                inaccessibleCount > 0 && accessibleEntries == 0L && bytes == 0L -> null
                else -> bytes
            }
            return ChildFolderSummary(
                name = name,
                path = path,
                sizeBytes = resolvedSize,
                fileCount = fileCount,
                subdirectoryCount = subdirectoryCount,
                isComplete = inaccessibleCount == 0,
                inaccessibleCount = inaccessibleCount
            )
        }
    }

    private sealed interface ListedItem {
        val name: String
        val path: String
        val isDirectory: Boolean
        val sizeBytes: Long?
        val lastModifiedMillis: Long?
        val extension: String
        val isSymlink: Boolean
    }

    private data class RawFileItem(
        override val name: String,
        override val path: String,
        override val isDirectory: Boolean,
        override val sizeBytes: Long?,
        override val lastModifiedMillis: Long?,
        override val extension: String,
        override val isSymlink: Boolean
    ) : ListedItem

    private sealed interface ListingOutcome {
        data class Success(val items: List<ListedItem>) : ListingOutcome
        data object Inaccessible : ListingOutcome
    }

    /**
     * Emits progressive [ScanProgress] updates as a cold [Flow] on [Dispatchers.IO].
     */
    fun analyzeFlow(
        rootPath: String,
        backend: StorageBackend? = null,
        includeHidden: Boolean = true,
        forceRefresh: Boolean = false
    ): Flow<ScanProgress> = flow {
        analyze(
            rootPath = rootPath,
            backend = backend,
            includeHidden = includeHidden,
            forceRefresh = forceRefresh,
            onProgress = { progress -> emit(progress) }
        )
    }.flowOn(Dispatchers.IO)

    /**
     * Performs recursive analysis of [rootPath] and returns a [DirectoryAnalysisResult].
     * When [cache] is configured and [forceRefresh] is false, returns a valid cached result.
     */
    suspend fun analyze(
        rootPath: String,
        backend: StorageBackend? = null,
        includeHidden: Boolean = true,
        forceRefresh: Boolean = false,
        onProgress: (suspend (ScanProgress) -> Unit)? = null
    ): DirectoryAnalysisResult = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            cache?.get(rootPath)?.let { cached ->
                onProgress?.invoke(
                    ScanProgress(
                        rootPath = cached.path,
                        currentPath = cached.path,
                        scannedFiles = cached.fileCount,
                        scannedDirectories = cached.totalNestedSubdirectoryCount,
                        accumulatedBytes = cached.totalSizeBytes,
                        inaccessibleCount = cached.inaccessibleEntriesCount.coerceAtLeast(0),
                        isRunning = false
                    )
                )
                return@withContext cached
            }
        }

        val startTime = System.currentTimeMillis()
        val backendUsed = backend?.backendType ?: BackendType.STANDARD
        val rootCanonical = resolveCanonicalPath(rootPath)
        val rootBoundaryPrefix = if (rootCanonical == "/") "/" else "$rootCanonical/"
        val visitedPaths = ConcurrentHashMap.newKeySet<String>()
        if (rootCanonical != null) {
            visitedPaths.add(rootCanonical)
        } else {
            visitedPaths.add(normalizePath(rootPath))
        }

        val scannedFiles = AtomicLong(0L)
        val scannedDirs = AtomicLong(0L)
        val accumulatedBytes = AtomicLong(0L)
        val inaccessibleCount = AtomicInteger(0)
        val lastProgressEmitMillis = AtomicLong(0L)

        suspend fun maybeEmitProgress(currentPath: String, force: Boolean = false) {
            val callback = onProgress ?: return
            val now = System.currentTimeMillis()
            val prev = lastProgressEmitMillis.get()
            if (force || now - prev >= PROGRESS_THROTTLE_MILLIS) {
                if (force || lastProgressEmitMillis.compareAndSet(prev, now)) {
                    callback(
                        ScanProgress(
                            rootPath = rootPath,
                            currentPath = currentPath,
                            scannedFiles = scannedFiles.get(),
                            scannedDirectories = scannedDirs.get(),
                            accumulatedBytes = accumulatedBytes.get(),
                            inaccessibleCount = inaccessibleCount.get(),
                            isRunning = !force
                        )
                    )
                }
            }
        }

        maybeEmitProgress(rootPath, force = false)

        val rootListing = listDirectory(rootPath, backend, includeHidden)
        val rootName = extractName(rootPath)

        if (rootListing is ListingOutcome.Inaccessible) {
            val duration = (System.currentTimeMillis() - startTime).coerceAtLeast(0L)
            val result = DirectoryAnalysisResult(
                path = rootPath,
                name = rootName,
                totalSizeBytes = 0L,
                fileCount = 0L,
                directSubdirectoryCount = 0,
                totalNestedSubdirectoryCount = 0L,
                lastModifiedMillis = resolveLastModified(rootPath, backend),
                fileTypeDistribution = emptyMap(),
                scanDurationMillis = duration,
                inaccessibleEntriesCount = 1,
                isComplete = false,
                backendUsed = backendUsed,
                childSummaries = emptyList()
            )
            onProgress?.invoke(
                ScanProgress(
                    rootPath = rootPath,
                    currentPath = rootPath,
                    scannedFiles = 0L,
                    scannedDirectories = 0L,
                    accumulatedBytes = 0L,
                    inaccessibleCount = 1,
                    isRunning = false
                )
            )
            return@withContext result
        }

        val items = (rootListing as ListingOutcome.Success).items
        var rootBytes = 0L
        var rootFileCount = 0L
        var rootLastModified = resolveLastModified(rootPath, backend)
        val rootDistribution = mutableMapOf<String, Long>()
        val directSubdirs = mutableListOf<ListedItem>()

        for (item in items) {
            currentCoroutineContext().ensureActive()
            item.lastModifiedMillis?.let { mod ->
                if (rootLastModified == null || mod > rootLastModified!!) {
                    rootLastModified = mod
                }
            }
            if (item.isDirectory) {
                directSubdirs.add(item)
            } else {
                val fileSize = item.sizeBytes
                if (fileSize == null) {
                    inaccessibleCount.incrementAndGet()
                } else {
                    rootBytes += fileSize
                    rootFileCount++
                    scannedFiles.incrementAndGet()
                    accumulatedBytes.addAndGet(fileSize)
                    val category = categorizeExtension(item.extension)
                    rootDistribution[category] = (rootDistribution[category] ?: 0L) + fileSize
                }
            }
        }

        val semaphore = Semaphore(maxConcurrency)
        val childResults: List<ChildAccumulator> = coroutineScope {
            directSubdirs.map { dirItem ->
                async {
                    scanDirectChildTree(
                        childItem = dirItem,
                        rootCanonical = rootCanonical,
                        rootBoundaryPrefix = rootBoundaryPrefix,
                        visitedPaths = visitedPaths,
                        backend = backend,
                        includeHidden = includeHidden,
                        semaphore = semaphore,
                        globalScannedFiles = scannedFiles,
                        globalScannedDirs = scannedDirs,
                        globalAccumulatedBytes = accumulatedBytes,
                        globalInaccessibleCount = inaccessibleCount,
                        onDirectoryVisited = { currentPath ->
                            maybeEmitProgress(currentPath, force = false)
                        }
                    )
                }
            }.awaitAll()
        }

        var totalBytes = rootBytes
        var totalFiles = rootFileCount
        var totalNestedDirs = 0L
        val combinedDistribution = rootDistribution.toMutableMap()
        val summaries = ArrayList<ChildFolderSummary>(childResults.size)

        for (child in childResults) {
            totalBytes += child.bytes
            totalFiles += child.fileCount
            // Count the direct child itself + all nested subdirectories inside it
            totalNestedDirs += 1L + child.subdirectoryCount
            child.lastModifiedMillis?.let { mod ->
                if (rootLastModified == null || mod > rootLastModified!!) {
                    rootLastModified = mod
                }
            }
            for ((category, bytes) in child.distribution) {
                combinedDistribution[category] = (combinedDistribution[category] ?: 0L) + bytes
            }
            summaries.add(child.toSummary())
        }

        val totalInaccessible = inaccessibleCount.get()
        val duration = (System.currentTimeMillis() - startTime).coerceAtLeast(0L)
        val result = DirectoryAnalysisResult(
            path = rootPath,
            name = rootName,
            totalSizeBytes = totalBytes,
            fileCount = totalFiles,
            directSubdirectoryCount = directSubdirs.size,
            totalNestedSubdirectoryCount = totalNestedDirs,
            lastModifiedMillis = rootLastModified,
            fileTypeDistribution = combinedDistribution,
            scanDurationMillis = duration,
            inaccessibleEntriesCount = totalInaccessible,
            isComplete = totalInaccessible == 0,
            backendUsed = backendUsed,
            childSummaries = summaries
        )

        cache?.put(result)

        onProgress?.invoke(
            ScanProgress(
                rootPath = rootPath,
                currentPath = rootPath,
                scannedFiles = totalFiles,
                scannedDirectories = totalNestedDirs,
                accumulatedBytes = totalBytes,
                inaccessibleCount = totalInaccessible,
                isRunning = false
            )
        )

        result
    }

    private suspend fun scanDirectChildTree(
        childItem: ListedItem,
        rootCanonical: String?,
        rootBoundaryPrefix: String,
        visitedPaths: MutableSet<String>,
        backend: StorageBackend?,
        includeHidden: Boolean,
        semaphore: Semaphore,
        globalScannedFiles: AtomicLong,
        globalScannedDirs: AtomicLong,
        globalAccumulatedBytes: AtomicLong,
        globalInaccessibleCount: AtomicInteger,
        onDirectoryVisited: suspend (String) -> Unit
    ): ChildAccumulator {
        if (!shouldDescend(childItem, rootCanonical, rootBoundaryPrefix, visitedPaths)) {
            return ChildAccumulator(
                name = childItem.name,
                path = childItem.path,
                bytes = 0L,
                fileCount = 0L,
                subdirectoryCount = 0L,
                inaccessibleCount = 0,
                accessibleEntries = 0L,
                lastModifiedMillis = childItem.lastModifiedMillis,
                distribution = emptyMap()
            )
        }

        globalScannedDirs.incrementAndGet()

        var childBytes = 0L
        var childFiles = 0L
        var childNestedDirs = 0L
        var childInaccessible = 0
        var accessibleEntries = 0L
        var childLastModified = childItem.lastModifiedMillis
        val distribution = mutableMapOf<String, Long>()

        val queue = ArrayDeque<String>()
        queue.addLast(childItem.path)

        while (queue.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val currentDirPath = queue.removeFirst()
            onDirectoryVisited(currentDirPath)

            val outcome = semaphore.withPermit {
                currentCoroutineContext().ensureActive()
                listDirectory(currentDirPath, backend, includeHidden)
            }

            if (outcome is ListingOutcome.Inaccessible) {
                childInaccessible++
                globalInaccessibleCount.incrementAndGet()
                continue
            }

            val entries = (outcome as ListingOutcome.Success).items
            for (entry in entries) {
                currentCoroutineContext().ensureActive()
                entry.lastModifiedMillis?.let { mod ->
                    if (childLastModified == null || mod > childLastModified!!) {
                        childLastModified = mod
                    }
                }
                if (entry.isDirectory) {
                    if (shouldDescend(entry, rootCanonical, rootBoundaryPrefix, visitedPaths)) {
                        accessibleEntries++
                        childNestedDirs++
                        globalScannedDirs.incrementAndGet()
                        queue.addLast(entry.path)
                    }
                } else {
                    val size = entry.sizeBytes
                    if (size == null) {
                        childInaccessible++
                        globalInaccessibleCount.incrementAndGet()
                    } else {
                        accessibleEntries++
                        childBytes += size
                        childFiles++
                        globalScannedFiles.incrementAndGet()
                        globalAccumulatedBytes.addAndGet(size)
                        val category = categorizeExtension(entry.extension)
                        distribution[category] = (distribution[category] ?: 0L) + size
                    }
                }
            }
        }

        return ChildAccumulator(
            name = childItem.name,
            path = childItem.path,
            bytes = childBytes,
            fileCount = childFiles,
            subdirectoryCount = childNestedDirs,
            inaccessibleCount = childInaccessible,
            accessibleEntries = accessibleEntries,
            lastModifiedMillis = childLastModified,
            distribution = distribution
        )
    }

    private fun shouldDescend(
        item: ListedItem,
        rootCanonical: String?,
        rootBoundaryPrefix: String,
        visitedPaths: MutableSet<String>
    ): Boolean {
        val path = item.path
        // Filesystem paths undergo canonical boundary + cycle checks
        if (path.startsWith("/")) {
            val canonical = resolveCanonicalPath(path) ?: return false
            if (rootCanonical != null) {
                val withinRoot = canonical == rootCanonical || canonical.startsWith(rootBoundaryPrefix)
                if (!withinRoot) return false
            }
            return visitedPaths.add(canonical)
        }
        // Non-filesystem URIs (e.g., content:// SAF) are deduplicated by normalized path
        return visitedPaths.add(normalizePath(path))
    }

    private suspend fun listDirectory(
        path: String,
        backend: StorageBackend?,
        includeHidden: Boolean
    ): ListingOutcome {
        if (backend != null && backend.backendType != BackendType.STANDARD) {
            return when (val result = backend.listDirectory(path, includeHidden)) {
                is OperationResult.Success -> ListingOutcome.Success(
                    result.data.map { entry ->
                        RawFileItem(
                            name = entry.name,
                            path = entry.path,
                            isDirectory = entry.isDirectory,
                            sizeBytes = entry.sizeBytes,
                            lastModifiedMillis = entry.lastModifiedMillis,
                            extension = entry.extension,
                            isSymlink = entry.isSymlink
                        )
                    }
                )
                is OperationResult.Failure -> ListingOutcome.Inaccessible
            }
        }

        val dir = File(path)
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) {
            return ListingOutcome.Inaccessible
        }
        val children = try {
            dir.listFiles()
        } catch (_: SecurityException) {
            null
        } ?: return ListingOutcome.Inaccessible

        val items = ArrayList<ListedItem>(children.size)
        for (child in children) {
            if (!includeHidden && child.isHidden) continue
            val isSymlink = isSymbolicLink(child)
            val isDir = child.isDirectory
            val size: Long? = if (isDir) {
                null
            } else if (child.canRead()) {
                child.length()
            } else {
                null
            }
            val ext = if (isDir) "" else child.name.substringAfterLast('.', "")
            items.add(
                RawFileItem(
                    name = child.name,
                    path = child.absolutePath,
                    isDirectory = isDir,
                    sizeBytes = size,
                    lastModifiedMillis = child.lastModified().takeIf { it > 0L },
                    extension = ext,
                    isSymlink = isSymlink
                )
            )
        }
        return ListingOutcome.Success(items)
    }

    private suspend fun resolveLastModified(path: String, backend: StorageBackend?): Long? {
        if (backend != null && backend.backendType != BackendType.STANDARD) {
            return when (val meta = backend.getMetadata(path)) {
                is OperationResult.Success -> meta.data.lastModifiedMillis
                is OperationResult.Failure -> null
            }
        }
        return File(path).lastModified().takeIf { it > 0L }
    }

    private fun resolveCanonicalPath(path: String): String? {
        if (!path.startsWith("/")) return null
        return try {
            File(path).canonicalPath
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun isSymbolicLink(file: File): Boolean {
        return try {
            val parent = file.parentFile ?: return file.absolutePath != file.canonicalPath
            val canonicalParent = parent.canonicalFile
            val fileInCanonicalParent = File(canonicalParent, file.name)
            fileInCanonicalParent.canonicalFile != fileInCanonicalParent.absoluteFile
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun extractName(path: String): String {
        val trimmed = path.trimEnd('/')
        if (trimmed.isEmpty()) return "/"
        return trimmed.substringAfterLast('/')
    }

    private fun normalizePath(path: String): String {
        val trimmed = path.trim()
        return if (trimmed == "/") "/" else trimmed.trimEnd('/')
    }

    companion object {
        const val DEFAULT_MAX_CONCURRENCY: Int = 4
        private const val PROGRESS_THROTTLE_MILLIS: Long = 50L

        const val CATEGORY_APK_OBB = "APK/OBB"
        const val CATEGORY_VIDEO = "Video"
        const val CATEGORY_IMAGE = "Image"
        const val CATEGORY_AUDIO = "Audio"
        const val CATEGORY_ARCHIVE = "Archive"
        const val CATEGORY_DOCUMENT = "Document"
        const val CATEGORY_DATABASE = "Database"
        const val CATEGORY_OTHER = "Other"

        private val APK_OBB_EXTENSIONS = setOf("apk", "apks", "xapk", "apkm", "aab", "obb")
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v", "3gp", "ts", "mpg", "mpeg"
        )
        private val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "svg", "raw", "dng", "ico",
            "tiff", "tif"
        )
        private val AUDIO_EXTENSIONS = setOf(
            "mp3", "aac", "flac", "wav", "ogg", "opus", "m4a", "wma", "amr", "mid", "midi"
        )
        private val ARCHIVE_EXTENSIONS = setOf(
            "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "zst", "iso", "cab"
        )
        private val DOCUMENT_EXTENSIONS = setOf(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf",
            "odt", "ods", "odp", "json", "xml", "html", "htm", "log", "epub"
        )
        private val DATABASE_EXTENSIONS = setOf(
            "db", "sqlite", "sqlite3", "db-wal", "db-shm", "realm", "mdb", "accdb", "sql"
        )

        fun categorizeExtension(extension: String): String {
            val normalized = extension.trim().lowercase(Locale.ROOT)
            return when {
                normalized in APK_OBB_EXTENSIONS -> CATEGORY_APK_OBB
                normalized in VIDEO_EXTENSIONS -> CATEGORY_VIDEO
                normalized in IMAGE_EXTENSIONS -> CATEGORY_IMAGE
                normalized in AUDIO_EXTENSIONS -> CATEGORY_AUDIO
                normalized in ARCHIVE_EXTENSIONS -> CATEGORY_ARCHIVE
                normalized in DOCUMENT_EXTENSIONS -> CATEGORY_DOCUMENT
                normalized in DATABASE_EXTENSIONS -> CATEGORY_DATABASE
                else -> CATEGORY_OTHER
            }
        }

        fun sortChildSummaries(
            summaries: List<ChildFolderSummary>,
            sortOption: SortOption,
            direction: SortDirection = SortDirection.ASCENDING
        ): List<ChildFolderSummary> {
            val comparator = when (sortOption) {
                SortOption.NAME -> {
                    val base = compareBy<ChildFolderSummary> { it.name.lowercase(Locale.ROOT) }
                    if (direction == SortDirection.DESCENDING) base.reversed() else base
                }
                SortOption.SIZE_DESC -> compareBy<ChildFolderSummary>(
                    { it.sizeBytes == null },
                    { -(it.sizeBytes ?: 0L) },
                    { it.name.lowercase(Locale.ROOT) }
                )
                SortOption.SIZE_ASC -> compareBy<ChildFolderSummary>(
                    { it.sizeBytes == null },
                    { it.sizeBytes ?: 0L },
                    { it.name.lowercase(Locale.ROOT) }
                )
                SortOption.LAST_MODIFIED -> {
                    val base = compareBy<ChildFolderSummary> { it.name.lowercase(Locale.ROOT) }
                    if (direction == SortDirection.DESCENDING) base.reversed() else base
                }
                SortOption.FILE_COUNT -> {
                    if (direction == SortDirection.DESCENDING) {
                        compareByDescending<ChildFolderSummary> { it.fileCount }
                            .thenBy { it.name.lowercase(Locale.ROOT) }
                    } else {
                        compareBy<ChildFolderSummary>(
                            { it.fileCount },
                            { it.name.lowercase(Locale.ROOT) }
                        )
                    }
                }
                SortOption.SUBDIRECTORY_COUNT -> {
                    if (direction == SortDirection.DESCENDING) {
                        compareByDescending<ChildFolderSummary> { it.subdirectoryCount }
                            .thenBy { it.name.lowercase(Locale.ROOT) }
                    } else {
                        compareBy<ChildFolderSummary>(
                            { it.subdirectoryCount },
                            { it.name.lowercase(Locale.ROOT) }
                        )
                    }
                }
            }
            return summaries.sortedWith(comparator)
        }

        fun sortFileEntries(
            entries: List<FileEntry>,
            sortOption: SortOption,
            direction: SortDirection = SortDirection.ASCENDING,
            directoriesFirst: Boolean = true
        ): List<FileEntry> {
            val primaryComparator: Comparator<FileEntry> = when (sortOption) {
                SortOption.NAME -> {
                    val base = compareBy<FileEntry> { it.name.lowercase(Locale.ROOT) }
                    if (direction == SortDirection.DESCENDING) base.reversed() else base
                }
                SortOption.SIZE_DESC -> compareBy<FileEntry>(
                    { it.sizeBytes == null },
                    { -(it.sizeBytes ?: 0L) },
                    { it.name.lowercase(Locale.ROOT) }
                )
                SortOption.SIZE_ASC -> compareBy<FileEntry>(
                    { it.sizeBytes == null },
                    { it.sizeBytes ?: 0L },
                    { it.name.lowercase(Locale.ROOT) }
                )
                SortOption.LAST_MODIFIED -> {
                    if (direction == SortDirection.DESCENDING) {
                        compareBy<FileEntry>(
                            { it.lastModifiedMillis == null },
                            { -(it.lastModifiedMillis ?: 0L) },
                            { it.name.lowercase(Locale.ROOT) }
                        )
                    } else {
                        compareBy<FileEntry>(
                            { it.lastModifiedMillis == null },
                            { it.lastModifiedMillis ?: 0L },
                            { it.name.lowercase(Locale.ROOT) }
                        )
                    }
                }
                SortOption.FILE_COUNT, SortOption.SUBDIRECTORY_COUNT -> {
                    if (direction == SortDirection.DESCENDING) {
                        compareBy<FileEntry>(
                            { it.childCount == null },
                            { -(it.childCount ?: 0) },
                            { it.name.lowercase(Locale.ROOT) }
                        )
                    } else {
                        compareBy<FileEntry>(
                            { it.childCount == null },
                            { it.childCount ?: 0 },
                            { it.name.lowercase(Locale.ROOT) }
                        )
                    }
                }
            }

            val finalComparator = if (directoriesFirst) {
                compareByDescending<FileEntry> { it.isDirectory }.then(primaryComparator)
            } else {
                primaryComparator
            }
            return entries.sortedWith(finalComparator)
        }

        fun formatSize(bytes: Long?, unknownLabel: String = "Unknown"): String {
            if (bytes == null || bytes < 0L) return unknownLabel
            if (bytes < 1024L) return "$bytes B"
            val units = arrayOf("KB", "MB", "GB", "TB")
            var value = bytes.toDouble() / 1024.0
            var unitIndex = 0
            while (value >= 1024.0 && unitIndex < units.lastIndex) {
                value /= 1024.0
                unitIndex++
            }
            return String.format(Locale.US, "%.1f %s", value, units[unitIndex])
        }
    }
}
