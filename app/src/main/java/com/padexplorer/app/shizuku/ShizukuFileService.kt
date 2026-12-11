package com.padexplorer.app.shizuku

import android.content.Context
import android.os.Process
import androidx.annotation.Keep
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import kotlin.system.exitProcess

/**
 * Privileged Shizuku UserService running in Shizuku's separate process (typically Shell UID 2000).
 * Uses strictly java.io.File and java.nio.file.Files APIs (never Runtime.exec).
 */
class ShizukuFileService : IFileExplorerService.Stub {

    @Suppress("unused")
    private val appContext: Context?

    @Keep
    constructor() : super() {
        this.appContext = null
    }

    @Keep
    constructor(context: Context) : super() {
        this.appContext = context.applicationContext
    }

    override fun destroy() {
        exitProcess(0)
    }

    override fun getUid(): Int = Process.myUid()

    override fun exists(path: String): Boolean {
        return try {
            val file = File(path)
            file.exists() || Files.isSymbolicLink(file.toPath())
        } catch (_: Exception) {
            false
        }
    }

    override fun isDirectory(path: String): Boolean {
        return try {
            File(path).isDirectory
        } catch (_: Exception) {
            false
        }
    }

    override fun canRead(path: String): Boolean {
        return try {
            File(path).canRead()
        } catch (_: Exception) {
            false
        }
    }

    override fun canWrite(path: String): Boolean {
        return try {
            File(path).canWrite()
        } catch (_: Exception) {
            false
        }
    }

    override fun listDirectoryJson(path: String, includeHidden: Boolean): String? {
        return try {
            val dir = File(path)
            if (!dir.exists() || !dir.isDirectory) return null
            val children = dir.listFiles() ?: return null
            val array = JSONArray()
            for (child in children) {
                val isHidden = child.isHidden || child.name.startsWith(".")
                if (!includeHidden && isHidden) continue
                array.put(fileToJson(child))
            }
            array.toString()
        } catch (_: Exception) {
            null
        }
    }

    override fun getMetadataJson(path: String): String? {
        return try {
            val file = File(path)
            if (!file.exists() && !Files.isSymbolicLink(file.toPath())) return null
            fileToJson(file).toString()
        } catch (_: Exception) {
            null
        }
    }

    override fun computeDirectoryStatsJson(path: String, followSymlinks: Boolean): String? {
        return try {
            val root = File(path)
            if (!root.exists() || !root.isDirectory) return null

            val startTime = System.currentTimeMillis()
            var totalSizeBytes = 0L
            var fileCount = 0L
            var directSubdirCount = 0
            var totalNestedSubdirCount = 0L
            var inaccessibleCount = 0
            var isComplete = true
            val extDistribution = HashMap<String, Long>()
            val visitedCanonicalDirs = HashSet<String>()

            // Stack entries: (directory, depth)
            val stack = ArrayDeque<Pair<File, Int>>()
            stack.addLast(root to 0)

            while (stack.isNotEmpty()) {
                val (currentDir, depth) = stack.removeLast()
                val canonical = try {
                    currentDir.canonicalPath
                } catch (_: Exception) {
                    inaccessibleCount++
                    isComplete = false
                    continue
                }
                if (!visitedCanonicalDirs.add(canonical)) {
                    // Symlink loop or duplicate canonical directory skipped
                    continue
                }

                val children = currentDir.listFiles()
                if (children == null) {
                    inaccessibleCount++
                    isComplete = false
                    continue
                }

                for (child in children) {
                    val isSymlink = try {
                        Files.isSymbolicLink(child.toPath())
                    } catch (_: Exception) {
                        false
                    }
                    if (isSymlink && !followSymlinks) {
                        continue
                    }

                    if (child.isDirectory) {
                        if (depth == 0) {
                            directSubdirCount++
                        } else {
                            totalNestedSubdirCount++
                        }
                        stack.addLast(child to (depth + 1))
                    } else {
                        val size = try {
                            Files.size(child.toPath())
                        } catch (_: Exception) {
                            child.length()
                        }
                        fileCount++
                        totalSizeBytes += size
                        val ext = child.extension.lowercase().ifEmpty { "other" }
                        extDistribution[ext] = (extDistribution[ext] ?: 0L) + size
                    }
                }
            }

            val distJson = JSONObject()
            for ((ext, bytes) in extDistribution) {
                distJson.put(ext, bytes)
            }

            JSONObject().apply {
                put("path", root.absolutePath)
                put("name", root.name.ifEmpty { "/" })
                put("totalSizeBytes", totalSizeBytes)
                put("fileCount", fileCount)
                put("directSubdirectoryCount", directSubdirCount)
                put("totalNestedSubdirectoryCount", totalNestedSubdirCount)
                put("lastModifiedMillis", root.lastModified())
                put("scanDurationMillis", System.currentTimeMillis() - startTime)
                put("inaccessibleEntriesCount", inaccessibleCount)
                put("isComplete", isComplete)
                put("fileTypeDistribution", distJson)
            }.toString()
        } catch (_: Exception) {
            null
        }
    }

    override fun mkdirs(path: String): Boolean {
        return try {
            val dir = File(path)
            dir.mkdirs() || dir.isDirectory
        } catch (_: Exception) {
            false
        }
    }

    override fun createEmptyFile(path: String): Boolean {
        return try {
            val file = File(path)
            file.parentFile?.let { if (!it.exists()) it.mkdirs() }
            file.createNewFile()
        } catch (_: Exception) {
            false
        }
    }

    override fun renameTo(sourcePath: String, destPath: String): Boolean {
        return try {
            val src = File(sourcePath)
            val dst = File(destPath)
            src.exists() && !dst.exists() && src.renameTo(dst)
        } catch (_: Exception) {
            false
        }
    }

    override fun copyFile(sourcePath: String, destPath: String, overwrite: Boolean): Boolean {
        return try {
            val src = File(sourcePath)
            val dst = File(destPath)
            if (!src.exists()) return false
            if (dst.exists() && !overwrite) return false
            copyRecursivelySafe(src, dst, overwrite, HashSet())
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun deletePath(path: String, recursive: Boolean): Boolean {
        return try {
            val target = File(path)
            val isSymlink = Files.isSymbolicLink(target.toPath())
            if (!target.exists() && !isSymlink) return false
            if (target.isDirectory && !isSymlink) {
                if (recursive) target.deleteRecursively() else target.delete()
            } else {
                target.delete()
            }
        } catch (_: Exception) {
            false
        }
    }

    override fun readFileChunk(path: String, offset: Long, length: Int): ByteArray? {
        if (offset < 0L || length <= 0) return ByteArray(0)
        return try {
            val file = File(path)
            if (!file.exists() || !file.isFile || !file.canRead()) return null
            val cappedLength = length.coerceAtMost(MAX_CHUNK_BYTES)
            RandomAccessFile(file, "r").use { raf ->
                if (offset >= raf.length()) return ByteArray(0)
                raf.seek(offset)
                val buffer = ByteArray(cappedLength)
                val read = raf.read(buffer)
                if (read <= 0) ByteArray(0) else buffer.copyOf(read)
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun writeFileChunk(
        path: String,
        offset: Long,
        data: ByteArray,
        append: Boolean
    ): Boolean {
        return try {
            val file = File(path)
            file.parentFile?.let { if (!it.exists()) it.mkdirs() }
            if (append) {
                FileOutputStream(file, true).use { it.write(data) }
            } else {
                if (offset < 0L) return false
                RandomAccessFile(file, "rw").use { raf ->
                    raf.seek(offset)
                    raf.write(data)
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun copyRecursivelySafe(
        src: File,
        dst: File,
        overwrite: Boolean,
        visited: MutableSet<String>
    ) {
        val isSymlink = Files.isSymbolicLink(src.toPath())
        if (src.isDirectory && !isSymlink) {
            val canonical = src.canonicalPath
            if (!visited.add(canonical)) return
            if (!dst.exists() && !dst.mkdirs()) {
                throw IllegalStateException("Cannot create directory: ${dst.path}")
            }
            src.listFiles()?.forEach { child ->
                copyRecursivelySafe(child, File(dst, child.name), overwrite, visited)
            }
        } else {
            val options = if (overwrite) {
                arrayOf(StandardCopyOption.REPLACE_EXISTING)
            } else {
                emptyArray()
            }
            Files.copy(src.toPath(), dst.toPath(), *options)
        }
    }

    private fun fileToJson(file: File): JSONObject {
        val nioPath = file.toPath()
        val attrs = try {
            Files.readAttributes(nioPath, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        } catch (_: Exception) {
            null
        }
        val isSymlink = attrs?.isSymbolicLink ?: try {
            Files.isSymbolicLink(nioPath)
        } catch (_: Exception) {
            false
        }
        val isDir = attrs?.isDirectory ?: file.isDirectory
        val sizeBytes = if (isDir) null else (attrs?.size() ?: file.length())
        val lastModified = attrs?.lastModifiedTime()?.toMillis()?.takeIf { it > 0L }
            ?: file.lastModified().takeIf { it > 0L }
        val creationTime = attrs?.creationTime()?.toMillis()?.takeIf { it > 0L }
        val childCount = if (isDir && file.canRead()) file.list()?.size else null

        return JSONObject().apply {
            put("name", file.name.ifEmpty { "/" })
            put("path", file.absolutePath)
            put("isDirectory", isDir)
            put("sizeBytes", sizeBytes ?: JSONObject.NULL)
            put("lastModifiedMillis", lastModified ?: JSONObject.NULL)
            put("creationTimeMillis", creationTime ?: JSONObject.NULL)
            put("extension", if (isDir) "" else file.extension.lowercase())
            put("isHidden", file.isHidden || file.name.startsWith("."))
            put("isSymlink", isSymlink)
            put("canRead", file.canRead())
            put("canWrite", file.canWrite())
            put("childCount", childCount ?: JSONObject.NULL)
        }
    }

    companion object {
        private const val MAX_CHUNK_BYTES = 1024 * 1024
    }
}
