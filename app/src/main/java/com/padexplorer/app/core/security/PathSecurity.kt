package com.padexplorer.app.core.security

import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * Security and path-normalization utilities for PadExplorer.
 * Guards against path traversal, symlink loops, Zip-Slip attacks, and filename collisions.
 */
object PathSecurity {

    private val MULTIPLE_SLASHES = Regex("/+")
    private val INVALID_FILENAME_CHARS = Regex("[/\\\\\\u0000]")

    /**
     * Normalizes a POSIX file path by collapsing redundant slashes and resolving
     * "." and ".." segments lexically without touching the filesystem.
     * Content URIs are returned trimmed as-is.
     */
    fun normalizePath(rawPath: String): String {
        val trimmed = rawPath.trim()
        if (trimmed.isEmpty()) return "/"
        if (trimmed.startsWith("content://", ignoreCase = true)) {
            return trimmed
        }

        val isAbsolute = trimmed.startsWith("/")
        val normalizedSlashes = trimmed.replace('\\', '/').replace(MULTIPLE_SLASHES, "/")
        val segments = normalizedSlashes.split('/')
        val stack = ArrayDeque<String>()

        for (segment in segments) {
            when {
                segment.isEmpty() || segment == "." -> continue
                segment == ".." -> {
                    if (stack.isNotEmpty() && stack.last() != "..") {
                        stack.removeLast()
                    } else if (!isAbsolute) {
                        stack.addLast("..")
                    }
                }
                else -> stack.addLast(segment)
            }
        }

        val joined = stack.joinToString("/")
        return if (isAbsolute) {
            if (joined.isEmpty()) "/" else "/$joined"
        } else {
            joined.ifEmpty { "." }
        }
    }

    /**
     * Joins a parent path and a child segment safely after normalizing.
     */
    fun joinPath(parentPath: String, childName: String): String {
        val cleanParent = normalizePath(parentPath)
        val cleanChild = sanitizeFileName(childName)
        return if (cleanParent == "/") "/$cleanChild" else "$cleanParent/$cleanChild"
    }

    /**
     * Returns true if [targetPath] is the same as [basePath] or a strict descendant of [basePath].
     * Uses lexical normalization; for symlink-aware checks use [isDescendantOrSameCanonical].
     */
    fun isDescendantOrSame(basePath: String, targetPath: String): Boolean {
        val normBase = normalizePath(basePath)
        val normTarget = normalizePath(targetPath)
        if (normBase == "/") return normTarget.startsWith("/")
        return normTarget == normBase || normTarget.startsWith("$normBase/")
    }

    /**
     * Canonical-path variant of [isDescendantOrSame] that resolves symlinks via the filesystem.
     */
    fun isDescendantOrSameCanonical(baseDir: File, targetFile: File): Boolean {
        return try {
            val baseCanonical = baseDir.canonicalPath
            val targetCanonical = targetFile.canonicalPath
            if (baseCanonical == File.separator) {
                targetCanonical.startsWith(File.separator)
            } else {
                targetCanonical == baseCanonical ||
                    targetCanonical.startsWith(baseCanonical + File.separator)
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Sanitizes a single filename (not a path) by removing path separators, null bytes,
     * and preventing "." or ".." traversal segments.
     */
    fun sanitizeFileName(name: String): String {
        val trimmed = name.trim()
        val replaced = trimmed.replace(INVALID_FILENAME_CHARS, "_")
        return when {
            replaced.isEmpty() || replaced == "." || replaced == ".." -> "unnamed"
            else -> replaced
        }
    }

    /**
     * Returns true if [name] is a valid, non-traversal single filename.
     */
    fun isValidFileName(name: String): Boolean {
        if (name.isBlank()) return false
        if (name == "." || name == "..") return false
        if (name.contains('/') || name.contains('\\') || name.contains('\u0000')) return false
        return true
    }

    /**
     * Detects whether [file] is a symbolic link using NIO [Files.isSymbolicLink].
     */
    fun isSymlink(file: File): Boolean {
        return try {
            Files.isSymbolicLink(file.toPath())
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Detects whether [path] is a symbolic link using NIO [Files.isSymbolicLink].
     */
    fun isSymlink(path: Path): Boolean {
        return try {
            Files.isSymbolicLink(path)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Resolves duplicate filename collisions by appending " (1)", " (2)", etc. before the extension:
     * e.g., `file.txt` -> `file (1).txt`, `.gitignore` -> `.gitignore (1)`.
     */
    fun resolveCollisionName(existingNames: Collection<String>, desiredName: String): String {
        val existingSet = if (existingNames is Set<String>) existingNames else existingNames.toHashSet()
        if (desiredName !in existingSet) return desiredName

        val lastDot = desiredName.lastIndexOf('.')
        val (baseName, extension) = if (lastDot > 0) {
            desiredName.substring(0, lastDot) to desiredName.substring(lastDot)
        } else {
            desiredName to ""
        }

        var counter = 1
        while (true) {
            val candidate = "$baseName ($counter)$extension"
            if (candidate !in existingSet) {
                return candidate
            }
            counter++
        }
    }

    /**
     * Validates a ZIP entry path against [destDir] to prevent Zip-Slip directory traversal.
     * Returns the canonical target [File] if safe, or throws [SecurityException] otherwise.
     */
    @Throws(SecurityException::class)
    fun resolveSafeZipEntryPath(destDir: File, entryName: String): File {
        if (entryName.isEmpty() || entryName.contains('\u0000')) {
            throw SecurityException("Invalid ZIP entry name: '$entryName'")
        }
        val normalizedEntry = entryName.replace('\\', '/')
        val destCanonical = destDir.canonicalFile
        val targetCanonical = File(destCanonical, normalizedEntry).canonicalFile

        val isSafe = targetCanonical.path == destCanonical.path ||
            targetCanonical.path.startsWith(destCanonical.path + File.separator)
        if (!isSafe) {
            throw SecurityException(
                "Zip-Slip detected: entry '$entryName' resolves outside '${destDir.path}'"
            )
        }
        return targetCanonical
    }
}
