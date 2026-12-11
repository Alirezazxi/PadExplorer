package com.padexplorer.app.core.archive

import com.padexplorer.app.core.model.OperationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Pure Java ZIP archive creation and extraction manager running on [Dispatchers.IO]
 * with Zip-Slip path traversal protection, progress callbacks, and coroutine cancellation.
 */
class ZipArchiveManager(
    private val bufferSize: Int = DEFAULT_BUFFER_SIZE
) {
    init {
        require(bufferSize > 0) { "bufferSize must be positive, was $bufferSize" }
    }

    /**
     * Compresses [sourceFiles] into [outputZipFile].
     *
     * Invokes [onProgress] with `(currentEntry, processedBytes)` as entries are written.
     */
    suspend fun createZip(
        sourceFiles: List<File>,
        outputZipFile: File,
        onProgress: ((currentEntry: String, processedBytes: Long) -> Unit)? = null
    ): OperationResult<File> = withContext(Dispatchers.IO) {
        if (sourceFiles.isEmpty()) {
            return@withContext OperationResult.Failure(
                errorCode = "EMPTY_INPUT",
                message = "No source files selected for ZIP creation."
            )
        }

        val missing = sourceFiles.firstOrNull { !it.exists() }
        if (missing != null) {
            return@withContext OperationResult.Failure(
                errorCode = "SOURCE_NOT_FOUND",
                message = "Source path does not exist: ${missing.absolutePath}"
            )
        }

        val canonicalOutputPath = try {
            outputZipFile.canonicalPath
        } catch (e: IOException) {
            return@withContext OperationResult.Failure(
                errorCode = "INVALID_OUTPUT_PATH",
                message = "Cannot resolve output ZIP path: ${outputZipFile.absolutePath}",
                cause = e
            )
        }

        outputZipFile.parentFile?.let { parent ->
            if (!parent.exists() && !parent.mkdirs()) {
                return@withContext OperationResult.Failure(
                    errorCode = "CREATE_DIR_FAILED",
                    message = "Failed to create output directory: ${parent.absolutePath}"
                )
            }
        }

        var processedBytes = 0L
        val buffer = ByteArray(bufferSize)

        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outputZipFile))).use { zos ->
                for (source in sourceFiles) {
                    currentCoroutineContext().ensureActive()
                    val baseParent = source.parentFile
                    processedBytes = writeEntryRecursively(
                        zos = zos,
                        file = source,
                        baseDir = baseParent,
                        canonicalOutputPath = canonicalOutputPath,
                        buffer = buffer,
                        initialProcessedBytes = processedBytes,
                        onProgress = onProgress
                    )
                }
            }
            OperationResult.Success(
                data = outputZipFile,
                message = "Archive created: ${outputZipFile.name}"
            )
        } catch (e: CancellationException) {
            outputZipFile.delete()
            throw e
        } catch (e: IOException) {
            outputZipFile.delete()
            OperationResult.Failure(
                errorCode = "ZIP_CREATE_IO_ERROR",
                message = "Failed to create ZIP archive: ${e.message ?: "I/O error"}",
                cause = e
            )
        } catch (e: SecurityException) {
            outputZipFile.delete()
            OperationResult.Failure(
                errorCode = "ZIP_CREATE_SECURITY_ERROR",
                message = "Permission denied while creating ZIP archive: ${e.message ?: "Access denied"}",
                cause = e
            )
        }
    }

    /**
     * Extracts [zipFile] into [destDir] with strict Zip-Slip protection.
     *
     * Invokes [onProgress] with `(currentEntry, processedBytes)` as entries are extracted.
     */
    suspend fun extractZip(
        zipFile: File,
        destDir: File,
        overwrite: Boolean = true,
        onProgress: ((currentEntry: String, processedBytes: Long) -> Unit)? = null
    ): OperationResult<File> = withContext(Dispatchers.IO) {
        if (!zipFile.exists() || !zipFile.isFile) {
            return@withContext OperationResult.Failure(
                errorCode = "ARCHIVE_NOT_FOUND",
                message = "ZIP archive does not exist: ${zipFile.absolutePath}"
            )
        }

        if (!destDir.exists() && !destDir.mkdirs()) {
            return@withContext OperationResult.Failure(
                errorCode = "CREATE_DIR_FAILED",
                message = "Failed to create destination directory: ${destDir.absolutePath}"
            )
        }

        val canonicalDestDir = try {
            destDir.canonicalFile
        } catch (e: IOException) {
            return@withContext OperationResult.Failure(
                errorCode = "INVALID_DEST_PATH",
                message = "Cannot resolve destination directory: ${destDir.absolutePath}",
                cause = e
            )
        }
        val canonicalDestPath = canonicalDestDir.path
        val canonicalDestPrefix = if (canonicalDestPath.endsWith(File.separator)) {
            canonicalDestPath
        } else {
            canonicalDestPath + File.separator
        }

        var processedBytes = 0L
        val buffer = ByteArray(bufferSize)

        try {
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    currentCoroutineContext().ensureActive()
                    val entryName = entry.name
                    val targetFile = File(canonicalDestDir, entryName)
                    val canonicalTargetPath = targetFile.canonicalPath

                    if (canonicalTargetPath != canonicalDestPath &&
                        !canonicalTargetPath.startsWith(canonicalDestPrefix)
                    ) {
                        throw SecurityException("Zip-Slip path traversal blocked: $entryName")
                    }

                    if (entry.isDirectory) {
                        if (!targetFile.exists() && !targetFile.mkdirs()) {
                            throw IOException("Failed to create directory: ${targetFile.absolutePath}")
                        }
                        onProgress?.invoke(entryName, processedBytes)
                    } else {
                        val parent = targetFile.parentFile
                        if (parent != null && !parent.exists() && !parent.mkdirs()) {
                            throw IOException("Failed to create parent directory: ${parent.absolutePath}")
                        }

                        if (!overwrite && targetFile.exists()) {
                            onProgress?.invoke(entryName, processedBytes)
                        } else {
                            BufferedOutputStream(FileOutputStream(targetFile)).use { out ->
                                var read = zis.read(buffer)
                                while (read != -1) {
                                    currentCoroutineContext().ensureActive()
                                    out.write(buffer, 0, read)
                                    processedBytes += read
                                    read = zis.read(buffer)
                                }
                            }
                            onProgress?.invoke(entryName, processedBytes)
                        }
                    }

                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            OperationResult.Success(
                data = destDir,
                message = "Archive extracted to: ${destDir.name}"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            OperationResult.Failure(
                errorCode = "ZIP_SLIP_DETECTED",
                message = e.message ?: "Blocked unsafe ZIP entry path.",
                cause = e
            )
        } catch (e: IOException) {
            OperationResult.Failure(
                errorCode = "ZIP_EXTRACT_IO_ERROR",
                message = "Failed to extract ZIP archive: ${e.message ?: "I/O error"}",
                cause = e
            )
        }
    }

    private suspend fun writeEntryRecursively(
        zos: ZipOutputStream,
        file: File,
        baseDir: File?,
        canonicalOutputPath: String,
        buffer: ByteArray,
        initialProcessedBytes: Long,
        onProgress: ((currentEntry: String, processedBytes: Long) -> Unit)?
    ): Long {
        currentCoroutineContext().ensureActive()
        if (file.canonicalPath == canonicalOutputPath) {
            return initialProcessedBytes
        }

        val entryName = buildRelativeEntryName(file, baseDir)
        var processedBytes = initialProcessedBytes

        if (file.isDirectory) {
            val dirEntryName = if (entryName.endsWith("/")) entryName else "$entryName/"
            zos.putNextEntry(ZipEntry(dirEntryName))
            zos.closeEntry()
            onProgress?.invoke(dirEntryName, processedBytes)

            val children = file.listFiles() ?: emptyArray()
            for (child in children) {
                processedBytes = writeEntryRecursively(
                    zos = zos,
                    file = child,
                    baseDir = baseDir,
                    canonicalOutputPath = canonicalOutputPath,
                    buffer = buffer,
                    initialProcessedBytes = processedBytes,
                    onProgress = onProgress
                )
            }
        } else if (file.isFile) {
            val zipEntry = ZipEntry(entryName).apply {
                time = file.lastModified()
            }
            zos.putNextEntry(zipEntry)
            BufferedInputStream(FileInputStream(file)).use { input ->
                var read = input.read(buffer)
                while (read != -1) {
                    currentCoroutineContext().ensureActive()
                    zos.write(buffer, 0, read)
                    processedBytes += read
                    read = input.read(buffer)
                }
            }
            zos.closeEntry()
            onProgress?.invoke(entryName, processedBytes)
        }

        return processedBytes
    }

    private fun buildRelativeEntryName(file: File, baseDir: File?): String {
        val raw = if (baseDir != null) {
            file.relativeTo(baseDir).path
        } else {
            file.name
        }
        return raw.replace(File.separatorChar, '/')
    }

    companion object {
        const val DEFAULT_BUFFER_SIZE: Int = 64 * 1024
    }
}
