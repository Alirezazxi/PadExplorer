package com.padexplorer.app.core.analyzer

import com.padexplorer.app.core.model.DirectoryAnalysisResult
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe in-memory cache for [DirectoryAnalysisResult] entries with configurable TTL
 * and hierarchical invalidation.
 */
class AnalysisCache(
    private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
    private val timeProvider: () -> Long = System::currentTimeMillis
) {
    private data class CacheEntry(
        val result: DirectoryAnalysisResult,
        val cachedAtMillis: Long
    )

    private val entries = ConcurrentHashMap<String, CacheEntry>()

    fun get(path: String): DirectoryAnalysisResult? {
        if (ttlMillis <= 0L) return null
        val key = normalizePath(path)
        val entry = entries[key] ?: return null
        val ageMillis = timeProvider() - entry.cachedAtMillis
        return if (ageMillis <= ttlMillis) {
            entry.result
        } else {
            entries.remove(key, entry)
            null
        }
    }

    fun put(result: DirectoryAnalysisResult) {
        if (ttlMillis <= 0L) return
        val key = normalizePath(result.path)
        entries[key] = CacheEntry(
            result = result,
            cachedAtMillis = timeProvider()
        )
    }

    fun invalidate(path: String) {
        val key = normalizePath(path)
        entries.remove(key)
    }

    /**
     * Invalidates [affectedPath], all of its ancestor directories, and any cached descendants
     * beneath it when files or folders are created, copied, moved, renamed, or deleted.
     */
    fun invalidateHierarchy(affectedPath: String) {
        val normalized = normalizePath(affectedPath)
        if (normalized.isEmpty()) return

        // Invalidate the affected path and all cached descendants
        val descendantPrefix = if (normalized == "/") "/" else "$normalized/"
        val iterator = entries.keys.iterator()
        while (iterator.hasNext()) {
            val key = iterator.next()
            if (key == normalized || key.startsWith(descendantPrefix)) {
                iterator.remove()
            }
        }

        // Invalidate all ancestor directories up to root
        var current = parentPathOf(normalized)
        while (current != null) {
            entries.remove(current)
            current = parentPathOf(current)
        }
    }

    fun evictExpired() {
        val now = timeProvider()
        val iterator = entries.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next().value
            if (now - entry.cachedAtMillis > ttlMillis) {
                iterator.remove()
            }
        }
    }

    fun clear() {
        entries.clear()
    }

    fun size(): Int = entries.size

    private fun normalizePath(path: String): String {
        val trimmed = path.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed == "/") return "/"
        return trimmed.trimEnd('/')
    }

    private fun parentPathOf(normalizedPath: String): String? {
        if (normalizedPath.isEmpty() || normalizedPath == "/") return null
        // Preserve scheme prefixes like content://authority when walking SAF URIs
        val lastSlash = normalizedPath.lastIndexOf('/')
        if (lastSlash < 0) return null
        if (lastSlash == 0) return "/"
        val candidate = normalizedPath.substring(0, lastSlash)
        if (candidate.endsWith(":/")) return null
        return candidate
    }

    companion object {
        const val DEFAULT_TTL_MILLIS: Long = 5 * 60 * 1000L
    }
}
