package com.padexplorer.app

import com.padexplorer.app.core.analyzer.AnalysisCache
import com.padexplorer.app.core.model.BackendType
import com.padexplorer.app.core.model.DirectoryAnalysisResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AnalysisCacheTest {

    private fun sampleResult(path: String, sizeBytes: Long = 1024L): DirectoryAnalysisResult {
        val name = path.trimEnd('/').substringAfterLast('/').ifEmpty { "/" }
        return DirectoryAnalysisResult(
            path = path,
            name = name,
            totalSizeBytes = sizeBytes,
            fileCount = 1L,
            directSubdirectoryCount = 0,
            totalNestedSubdirectoryCount = 0L,
            lastModifiedMillis = 1_700_000_000_000L,
            fileTypeDistribution = mapOf("Other" to sizeBytes),
            scanDurationMillis = 12L,
            inaccessibleEntriesCount = 0,
            isComplete = true,
            backendUsed = BackendType.STANDARD
        )
    }

    @Test
    fun putAndGet_returnsCachedResultAndNormalizesTrailingSlash() {
        var now = 1_000L
        val cache = AnalysisCache(ttlMillis = 60_000L, timeProvider = { now })

        val result = sampleResult("/storage/emulated/0/Download", sizeBytes = 4096L)
        cache.put(result)

        assertEquals(result, cache.get("/storage/emulated/0/Download"))
        assertEquals(result, cache.get("/storage/emulated/0/Download/"))
        assertEquals(1, cache.size())
    }

    @Test
    fun get_expiresEntriesAfterTtl() {
        var now = 10_000L
        val cache = AnalysisCache(ttlMillis = 5_000L, timeProvider = { now })

        cache.put(sampleResult("/storage/emulated/0/Documents"))
        assertNotNull(cache.get("/storage/emulated/0/Documents"))

        now = 15_000L // age == ttlMillis (still valid)
        assertNotNull(cache.get("/storage/emulated/0/Documents"))

        now = 15_001L // age > ttlMillis (expired)
        assertNull(cache.get("/storage/emulated/0/Documents"))
        assertEquals(0, cache.size())
    }

    @Test
    fun nonPositiveTtl_disablesCaching() {
        val cache = AnalysisCache(ttlMillis = 0L)
        cache.put(sampleResult("/storage/emulated/0/Download"))
        assertNull(cache.get("/storage/emulated/0/Download"))
        assertEquals(0, cache.size())
    }

    @Test
    fun evictExpired_removesOnlyExpiredEntries() {
        var now = 1_000L
        val cache = AnalysisCache(ttlMillis = 5_000L, timeProvider = { now })

        cache.put(sampleResult("/storage/emulated/0/Old"))
        now = 4_000L
        cache.put(sampleResult("/storage/emulated/0/Fresh"))

        now = 7_000L
        cache.evictExpired()

        assertNull(cache.get("/storage/emulated/0/Old"))
        assertNotNull(cache.get("/storage/emulated/0/Fresh"))
        assertEquals(1, cache.size())
    }

    @Test
    fun invalidate_removesSingleEntryOnly() {
        val cache = AnalysisCache(ttlMillis = 60_000L)
        cache.put(sampleResult("/storage/emulated/0/Download"))
        cache.put(sampleResult("/storage/emulated/0/Pictures"))

        cache.invalidate("/storage/emulated/0/Download/")

        assertNull(cache.get("/storage/emulated/0/Download"))
        assertNotNull(cache.get("/storage/emulated/0/Pictures"))
    }

    @Test
    fun invalidateHierarchy_clearsAncestorsAndAffectedSubtreeWhilePreservingSiblings() {
        val cache = AnalysisCache(ttlMillis = 60_000L)

        // Ancestor chain of /storage/emulated/0/Android/data/com.game/cache/a.bin
        val affectedAncestors = listOf(
            "/storage/emulated/0",
            "/storage/emulated/0/Android",
            "/storage/emulated/0/Android/data",
            "/storage/emulated/0/Android/data/com.game",
            "/storage/emulated/0/Android/data/com.game/cache"
        )
        // Unrelated sibling branches that must remain cached
        val unrelatedSiblings = listOf(
            "/storage/emulated/0/Download",
            "/storage/emulated/0/Android/obb",
            "/storage/emulated/0/Android/data/com.other"
        )

        (affectedAncestors + unrelatedSiblings).forEach { path ->
            cache.put(sampleResult(path))
        }

        cache.invalidateHierarchy("/storage/emulated/0/Android/data/com.game/cache/a.bin")

        for (path in affectedAncestors) {
            assertNull("Expected ancestor '$path' to be invalidated", cache.get(path))
        }
        for (path in unrelatedSiblings) {
            assertNotNull("Expected sibling '$path' to remain cached", cache.get(path))
        }
    }

    @Test
    fun invalidateHierarchy_alsoClearsCachedDescendants() {
        val cache = AnalysisCache(ttlMillis = 60_000L)
        cache.put(sampleResult("/storage/emulated/0/Android/data/com.game"))
        cache.put(sampleResult("/storage/emulated/0/Android/data/com.game/files"))
        cache.put(sampleResult("/storage/emulated/0/Android/data/com.game/cache"))
        cache.put(sampleResult("/storage/emulated/0/Android/data/com.other"))

        cache.invalidateHierarchy("/storage/emulated/0/Android/data/com.game")

        assertNull(cache.get("/storage/emulated/0/Android/data/com.game"))
        assertNull(cache.get("/storage/emulated/0/Android/data/com.game/files"))
        assertNull(cache.get("/storage/emulated/0/Android/data/com.game/cache"))
        assertNotNull(cache.get("/storage/emulated/0/Android/data/com.other"))
    }
}
