package com.padexplorer.app.core.storage

import com.padexplorer.app.core.model.BackendType
import com.padexplorer.app.core.model.FileEntry
import com.padexplorer.app.core.model.OperationResult
import com.padexplorer.app.core.model.StorageCapabilities

interface StorageBackend {
    val backendType: BackendType

    suspend fun detectCapabilities(path: String): StorageCapabilities

    suspend fun listDirectory(
        path: String,
        includeHidden: Boolean = false
    ): OperationResult<List<FileEntry>>

    suspend fun getMetadata(path: String): OperationResult<FileEntry>

    suspend fun createDirectory(parentPath: String, name: String): OperationResult<FileEntry>

    suspend fun createEmptyFile(parentPath: String, name: String): OperationResult<FileEntry>

    suspend fun rename(path: String, newName: String): OperationResult<FileEntry>

    suspend fun copy(
        sourcePath: String,
        destDirPath: String,
        overwrite: Boolean = false
    ): OperationResult<FileEntry>

    suspend fun move(
        sourcePath: String,
        destDirPath: String,
        overwrite: Boolean = false
    ): OperationResult<FileEntry>

    suspend fun delete(path: String, recursive: Boolean = false): OperationResult<Unit>

    suspend fun search(
        rootPath: String,
        query: String,
        extensionFilter: String? = null,
        recursive: Boolean = true,
        includeHidden: Boolean = false
    ): OperationResult<List<FileEntry>>
}
