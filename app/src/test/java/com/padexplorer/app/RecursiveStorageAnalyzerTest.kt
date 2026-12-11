package com.padexplorer.app

import com.padexplorer.app.core.analyzer.AnalysisCache
import com.padexplorer.app.core.analyzer.RecursiveStorageAnalyzer
import com.padexplorer.app.core.model.AccessStatus
import com.padexplorer.app.core.model.BackendType
import com.padexplorer.app.core.model.ChildFolderSummary
import com.padexplorer.app.core.model.FileEntry
import com.padexplorer.app.core.model.OperationResult
import com.padexplorer.app.core.model.SortDirection
import com.padexplorer.app.core.model.SortOption
import com.padexplorer.app.core.model.StorageCapabilities
import com.padexplorer.app.core.storage.StorageBackend
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class RecursiveStorageAnalyzerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    /**
     * In-memory fake backend using [BackendType.SHIZUKU] so [RecursiveStorageAnalyzer]
     * delegates directory listing and metadata lookups to this backend.
     */
    private class FakeStorageBackend(
        private val tree: Map<String, OperationResult<List<FileEntry>>>,
        private val metadata: Map<String, FileEntry> = emptyMap()
    ) : StorageBackend {
        override val backendType: BackendType = BackendType.SHIZUKU

        override suspend fun detectCapabilities(path: String): StorageCapabilities =
            StorageCapabilities(
                backend = backendType,
                accessStatus = AccessStatus.READ_ONLY,
                canList = true,
                canReadFiles = true,
                canReadMetadata = true,
                canCalculateRecursiveSize = true
            )

        override suspend fun listDirectory(
            path: String,
            includeHidden: Boolean
        ): OperationResult<List<FileEntry>> {
            val outcome = tree[path] ?: return OperationResult.Failure("NOT_FOUND", "Missing: $path")
            return when (outcome) {
                is OperationResult.Success -> {
                    val filtered = if (includeHidden) {
                        outcome.data
                    } else {
                        outcome.data.filterNot { it.isHidden }
                    }
                    OperationResult.Success(filtered)
                }
                is OperationResult.Failure -> outcome
            }
        }

        override suspend fun getMetadata(path: String): OperationResult<FileEntry> {
            val entry = metadata[path]
                ?: return OperationResult.Failure("NOT_FOUND", "No metadata for $path")
            return OperationResult.Success(entry)
        }

        override suspend fun createDirectory(parentPath: String, name: String) =
            OperationResult.Failure("UNSUPPORTED", "Read-only fake")

        override suspend fun createEmptyFile(parentPath: String, name: String) =
            OperationResult.Failure("UNSUPPORTED", "Read-only fake")

        override suspend fun rename(path: String, newName: String) =
            OperationResult.Failure("UNSUPPORTED", "Read-only fake")

        override suspend fun copy(sourcePath: String, destDirPath: String, overwrite: Boolean) =
            OperationResult.Failure("UNSUPPORTED", "Read-only fake")

        override suspend fun move(sourcePath: String, destDirPath: String, overwrite: Boolean) =
            OperationResult.Failure("UNSUPPORTED", "Read-only fake")

        override suspend fun delete(path: String, recursive: Boolean) =
            OperationResult.Failure("UNSUPPORTED", "Read-only fake")

        override suspend fun search(
            rootPath: String,
            query: String,
            extensionFilter: String?,
            recursive: Boolean,
            includeHidden: Boolean
        ) = OperationResult.Failure("UNSUPPORTED", "Read-only fake")
    }

    private fun dirEntry(
        path: String,
        isSymlink: Boolean = false,
        isHidden: Boolean = false,
        lastModifiedMillis: Long? = 1_000L
    ): FileEntry {
        val name = path.substringAfterLast('/')
        return FileEntry(
            name = name,
            path = path,
            isDirectory = true,
            sizeBytes = null,
            lastModifiedMillis = lastModifiedMillis,
            extension = "",
            mimeType = null,
            isHidden = isHidden,
            isSymlink = isSymlink,
            backendType = BackendType.SHIZUKU,
            accessStatus = AccessStatus.READ_ONLY
        )
    }

    private fun fileEntry(
        path: String,
        sizeBytes: Long?,
        isHidden: Boolean = false,
        lastModifiedMillis: Long? = 2_000L
    ): FileEntry {
        val name = path.substringAfterLast('/')
        val ext = name.substringAfterLast('.', "")
        return FileEntry(
            name = name,
            path = path,
            isDirectory = false,
            sizeBytes = sizeBytes,
            lastModifiedMillis = lastModifiedMillis,
            extension = ext,
            mimeType = null,
            isHidden = isHidden,
            isSymlink = false,
            backendType = BackendType.SHIZUKU,
            accessStatus = if (sizeBytes == null) AccessStatus.ACCESS_RESTRICTED else AccessStatus.READ_ONLY
        )
    }

    @Test
    fun analyze_computesRecursiveTotalsCountsAndChildSummaries() = runTest {
        val root = "/fake/root"
        val docs = "$root/docs"
        val nested = "$docs/nested"
        val media = "$root/media"

        val backend = FakeStorageBackend(
            tree = mapOf(
                root to OperationResult.Success(
                    listOf(
                        fileEntry("$root/readme.txt", 100L),
                        dirEntry(docs),
                        dirEntry(media)
                    )
                ),
                docs to OperationResult.Success(
                    listOf(
                        fileEntry("$docs/a.pdf", 250L),
                        dirEntry(nested)
                    )
                ),
                nested to OperationResult.Success(
                    listOf(
                        fileEntry("$nested/b.md", 50L)
                    )
                ),
                media to OperationResult.Success(
                    listOf(
                        fileEntry("$media/clip.mp4", 1_000L),
                        fileEntry("$media/cover.png", 400L)
                    )
                )
            )
        )

        val analyzer = RecursiveStorageAnalyzer(cache = AnalysisCache())
        val result = analyzer.analyze(rootPath = root, backend = backend)

        assertTrue(result.isComplete)
        assertEquals(0, result.inaccessibleEntriesCount)
        assertEquals(1_800L, result.totalSizeBytes)
        assertEquals(5L, result.fileCount)
        assertEquals(2, result.directSubdirectoryCount)
        assertEquals(3L, result.totalNestedSubdirectoryCount) // docs + nested + media
        assertEquals(BackendType.SHIZUKU, result.backendUsed)

        assertEquals(400L, result.fileTypeDistribution[RecursiveStorageAnalyzer.CATEGORY_DOCUMENT])
        assertEquals(1_000L, result.fileTypeDistribution[RecursiveStorageAnalyzer.CATEGORY_VIDEO])
        assertEquals(400L, result.fileTypeDistribution[RecursiveStorageAnalyzer.CATEGORY_IMAGE])

        val docsSummary = result.childSummaries.first { it.name == "docs" }
        assertEquals(300L, docsSummary.sizeBytes)
        assertEquals(2L, docsSummary.fileCount)
        assertEquals(1L, docsSummary.subdirectoryCount)
        assertTrue(docsSummary.isComplete)

        val mediaSummary = result.childSummaries.first { it.name == "media" }
        assertEquals(1_400L, mediaSummary.sizeBytes)
        assertEquals(2L, mediaSummary.fileCount)
        assertEquals(0L, mediaSummary.subdirectoryCount)
        assertTrue(mediaSummary.isComplete)
    }

    @Test
    fun analyze_preventsSymlinkAndCanonicalCycles() = runTest {
        // Test 1: Fake backend with repeated canonical path / parent-loop reference
        val root = "/fake/cycle_root"
        val sub = "$root/sub"
        val loopBack = "$sub/.."

        val backend = FakeStorageBackend(
            tree = mapOf(
                root to OperationResult.Success(listOf(dirEntry(sub))),
                sub to OperationResult.Success(
                    listOf(
                        fileEntry("$sub/data.bin", 64L),
                        dirEntry(loopBack, isSymlink = true)
                    )
                )
            )
        )

        val analyzer = RecursiveStorageAnalyzer()
        val fakeResult = analyzer.analyze(rootPath = root, backend = backend)
        assertEquals(64L, fakeResult.totalSizeBytes)
        assertEquals(1L, fakeResult.fileCount)
        assertEquals(1L, fakeResult.totalNestedSubdirectoryCount)

        // Test 2: Real filesystem symlink loop using Standard backend
        val realRoot = tempFolder.newFolder("symlink_root")
        val realSub = File(realRoot, "child").apply { mkdirs() }
        File(realSub, "item.txt").writeBytes(ByteArray(32))
        val symlink = File(realSub, "loop_to_root").toPath()
        Files.createSymbolicLink(symlink, realRoot.toPath())

        val realResult = analyzer.analyze(rootPath = realRoot.absolutePath, backend = null)
        assertTrue(realResult.isComplete)
        assertEquals(32L, realResult.totalSizeBytes)
        assertEquals(1L, realResult.fileCount)
        assertEquals(1L, realResult.totalNestedSubdirectoryCount)
    }

    @Test
    fun analyze_distinguishesZeroByteEmptyFolderFromInaccessibleFolder() = runTest {
        val root = "/fake/mixed"
        val emptyDir = "$root/empty_ok"
        val lockedDir = "$root/locked_dir"
        val partialDir = "$root/partial_dir"

        val backend = FakeStorageBackend(
            tree = mapOf(
                root to OperationResult.Success(
                    listOf(
                        dirEntry(emptyDir),
                        dirEntry(lockedDir),
                        dirEntry(partialDir)
                    )
                ),
                emptyDir to OperationResult.Success(emptyList()),
                lockedDir to OperationResult.Failure("ACCESS_DENIED", "Permission denied"),
                partialDir to OperationResult.Success(
                    listOf(
                        fileEntry("$partialDir/readable.txt", 128L),
                        fileEntry("$partialDir/unreadable.bin", null)
                    )
                )
            )
        )

        val result = RecursiveStorageAnalyzer().analyze(rootPath = root, backend = backend)

        assertFalse(result.isComplete)
        assertEquals(2, result.inaccessibleEntriesCount)
        assertEquals(128L, result.totalSizeBytes)

        val emptySummary = result.childSummaries.first { it.name == "empty_ok" }
        assertEquals(0L, emptySummary.sizeBytes)
        assertTrue(emptySummary.isComplete)
        assertEquals(0, emptySummary.inaccessibleCount)

        val lockedSummary = result.childSummaries.first { it.name == "locked_dir" }
        assertNull(lockedSummary.sizeBytes)
        assertFalse(lockedSummary.isComplete)
        assertEquals(1, lockedSummary.inaccessibleCount)

        val partialSummary = result.childSummaries.first { it.name == "partial_dir" }
        assertEquals(128L, partialSummary.sizeBytes)
        assertFalse(partialSummary.isComplete)
        assertEquals(1, partialSummary.inaccessibleCount)
    }

    @Test
    fun sortChildSummaries_supportsAllRequiredSortOptions() {
        val summaries = listOf(
            ChildFolderSummary("beta", "/beta", sizeBytes = 500L, fileCount = 10L, subdirectoryCount = 1L, isComplete = true, inaccessibleCount = 0),
            ChildFolderSummary("Alpha", "/Alpha", sizeBytes = 2_000L, fileCount = 2L, subdirectoryCount = 5L, isComplete = true, inaccessibleCount = 0),
            ChildFolderSummary("gamma", "/gamma", sizeBytes = null, fileCount = 0L, subdirectoryCount = 0L, isComplete = false, inaccessibleCount = 1)
        )

        assertEquals(
            listOf("Alpha", "beta", "gamma"),
            RecursiveStorageAnalyzer.sortChildSummaries(summaries, SortOption.NAME, SortDirection.ASCENDING)
                .map { it.name }
        )

        assertEquals(
            listOf("Alpha", "beta", "gamma"),
            RecursiveStorageAnalyzer.sortChildSummaries(summaries, SortOption.SIZE_DESC)
                .map { it.name }
        )

        assertEquals(
            listOf("beta", "Alpha", "gamma"),
            RecursiveStorageAnalyzer.sortChildSummaries(summaries, SortOption.SIZE_ASC)
                .map { it.name }
        )

        assertEquals(
            listOf("beta", "Alpha", "gamma"),
            RecursiveStorageAnalyzer.sortChildSummaries(summaries, SortOption.FILE_COUNT, SortDirection.DESCENDING)
                .map { it.name }
        )

        assertEquals(
            listOf("Alpha", "beta", "gamma"),
            RecursiveStorageAnalyzer.sortChildSummaries(summaries, SortOption.SUBDIRECTORY_COUNT, SortDirection.DESCENDING)
                .map { it.name }
        )
    }
}
