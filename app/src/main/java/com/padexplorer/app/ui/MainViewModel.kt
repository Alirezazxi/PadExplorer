package com.padexplorer.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.padexplorer.app.PadExplorerApp
import com.padexplorer.app.core.analyzer.RecursiveStorageAnalyzer
import com.padexplorer.app.core.model.BackendType
import com.padexplorer.app.core.model.DeviceDiagnostics
import com.padexplorer.app.core.model.DirectoryAnalysisResult
import com.padexplorer.app.core.model.FileEntry
import com.padexplorer.app.core.model.OperationResult
import com.padexplorer.app.core.model.ScanProgress
import com.padexplorer.app.core.model.ShizukuStatus
import com.padexplorer.app.core.model.SortOption
import com.padexplorer.app.core.model.StorageCapabilities
import com.padexplorer.app.core.model.StorageVolumeInfo
import com.padexplorer.app.core.model.ViewMode
import com.padexplorer.app.core.security.PathSecurity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class AppDestination {
    DASHBOARD,
    BROWSER,
    ANALYZER,
    SEARCH,
    SHIZUKU,
    PERMISSIONS,
    SETTINGS,
    DIAGNOSTICS,
    ABOUT
}

enum class AppLanguage {
    SYSTEM,
    FA,
    EN
}

enum class ClipboardMode {
    COPY,
    MOVE
}

data class ClipboardState(
    val paths: List<String>,
    val mode: ClipboardMode
)

data class MainUiState(
    val destination: AppDestination = AppDestination.DASHBOARD,
    val currentPath: String = Environment.getExternalStorageDirectory().absolutePath,
    val navigationHistory: List<String> = listOf(Environment.getExternalStorageDirectory().absolutePath),
    val entries: List<FileEntry> = emptyList(),
    val currentCapabilities: StorageCapabilities? = null,
    val isLoadingEntries: Boolean = false,
    val selectedPaths: Set<String> = emptySet(),
    val inspectedEntry: FileEntry? = null,
    val viewMode: ViewMode = ViewMode.LIST,
    val sortOption: SortOption = SortOption.NAME,
    val showHiddenFiles: Boolean = false,
    val favorites: Set<String> = emptySet(),
    val recentDirectories: List<String> = emptyList(),
    val volumes: List<StorageVolumeInfo> = emptyList(),
    val clipboard: ClipboardState? = null,
    val analysisTargetPath: String? = null,
    val analysisProgress: ScanProgress? = null,
    val analysisResult: DirectoryAnalysisResult? = null,
    val analyzerSortOption: SortOption = SortOption.SIZE_DESC,
    val searchQuery: String = "",
    val searchExtension: String = "",
    val searchRecursive: Boolean = true,
    val searchResults: List<FileEntry> = emptyList(),
    val isSearching: Boolean = false,
    val diagnostics: DeviceDiagnostics? = null,
    val darkTheme: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val statusBannerMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as PadExplorerApp
    private val prefs = application.getSharedPreferences("pad_explorer_prefs", Application.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        MainUiState(
            showHiddenFiles = prefs.getBoolean("show_hidden", false),
            darkTheme = prefs.getBoolean("dark_theme", false),
            favorites = prefs.getStringSet("favorites", emptySet()) ?: emptySet()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val shizukuStatus: StateFlow<ShizukuStatus> = app.shizukuManager.status

    private var analyzeJob: Job? = null
    private var searchJob: Job? = null

    init {
        refreshDashboard()
        refreshDirectory(_uiState.value.currentPath, recordHistory = false)
        refreshDiagnostics()
    }

    fun navigateTo(destination: AppDestination) {
        _uiState.update { it.copy(destination = destination) }
        if (destination == AppDestination.DIAGNOSTICS || destination == AppDestination.PERMISSIONS) {
            refreshDiagnostics()
        } else if (destination == AppDestination.DASHBOARD) {
            refreshDashboard()
        }
    }

    fun openPath(path: String, switchToBrowser: Boolean = true) {
        val normalized = PathSecurity.normalizePath(path)
        refreshDirectory(normalized, recordHistory = true)
        if (switchToBrowser) {
            _uiState.update { it.copy(destination = AppDestination.BROWSER) }
        }
    }

    fun navigateUp(): Boolean {
        val current = _uiState.value.currentPath
        val parent = File(current).parent ?: return false
        val root = Environment.getExternalStorageDirectory().absolutePath
        if (current == root || current == "/storage" || current == "/") return false
        refreshDirectory(parent, recordHistory = true)
        return true
    }

    fun navigateBackInHistory(): Boolean {
        val history = _uiState.value.navigationHistory
        if (history.size <= 1) return false
        val updated = history.dropLast(1)
        val previous = updated.last()
        _uiState.update { it.copy(navigationHistory = updated) }
        refreshDirectory(previous, recordHistory = false)
        return true
    }

    fun refreshCurrentDirectory() {
        refreshDirectory(_uiState.value.currentPath, recordHistory = false)
    }

    private fun refreshDirectory(path: String, recordHistory: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingEntries = true, selectedPaths = emptySet()) }
            val caps = app.storageRouter.detectCapabilities(path)
            val result = app.storageRouter.listDirectory(path, _uiState.value.showHiddenFiles)
            val entries = when (result) {
                is OperationResult.Success -> RecursiveStorageAnalyzer.sortFileEntries(
                    result.data,
                    _uiState.value.sortOption
                )
                is OperationResult.Failure -> emptyList()
            }
            val banner = (result as? OperationResult.Failure)?.message
            _uiState.update { state ->
                val newHistory = if (recordHistory && state.navigationHistory.lastOrNull() != path) {
                    (state.navigationHistory + path).takeLast(30)
                } else {
                    state.navigationHistory
                }
                val newRecents = (listOf(path) + state.recentDirectories.filterNot { it == path }).take(10)
                state.copy(
                    currentPath = path,
                    navigationHistory = newHistory,
                    recentDirectories = newRecents,
                    entries = entries,
                    currentCapabilities = caps,
                    isLoadingEntries = false,
                    statusBannerMessage = banner
                )
            }
        }
    }

    fun refreshDashboard() {
        viewModelScope.launch {
            val volumes = withContext(Dispatchers.IO) {
                app.storageRouter.getStorageVolumes()
            }
            _uiState.update { it.copy(volumes = volumes) }
        }
    }

    fun refreshDiagnostics() {
        viewModelScope.launch {
            app.shizukuManager.refreshStatus()
            val diag = app.storageRouter.collectDeviceDiagnostics()
            _uiState.update { it.copy(diagnostics = diag) }
        }
    }

    fun toggleSelection(path: String) {
        _uiState.update { state ->
            val next = if (path in state.selectedPaths) {
                state.selectedPaths - path
            } else {
                state.selectedPaths + path
            }
            state.copy(selectedPaths = next)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedPaths = emptySet()) }
    }

    fun selectAll() {
        _uiState.update { state ->
            state.copy(selectedPaths = state.entries.map { it.path }.toSet())
        }
    }

    fun inspectEntry(entry: FileEntry?) {
        _uiState.update { it.copy(inspectedEntry = entry) }
    }

    fun setViewMode(mode: ViewMode) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun setSortOption(option: SortOption) {
        _uiState.update { state ->
            state.copy(
                sortOption = option,
                entries = RecursiveStorageAnalyzer.sortFileEntries(state.entries, option)
            )
        }
    }

    fun toggleShowHiddenFiles() {
        val next = !_uiState.value.showHiddenFiles
        prefs.edit().putBoolean("show_hidden", next).apply()
        _uiState.update { it.copy(showHiddenFiles = next) }
        refreshCurrentDirectory()
    }

    fun toggleDarkTheme() {
        val next = !_uiState.value.darkTheme
        prefs.edit().putBoolean("dark_theme", next).apply()
        _uiState.update { it.copy(darkTheme = next) }
    }

    fun setAppLanguage(language: AppLanguage) {
        prefs.edit().putString("app_language", language.name).apply()
        _uiState.update { it.copy(appLanguage = language) }
    }

    fun toggleFavorite(path: String) {
        _uiState.update { state ->
            val next = if (path in state.favorites) state.favorites - path else state.favorites + path
            prefs.edit().putStringSet("favorites", next).apply()
            state.copy(favorites = next)
        }
    }

    fun stageClipboard(mode: ClipboardMode) {
        val selected = _uiState.value.selectedPaths.toList()
        if (selected.isEmpty()) return
        _uiState.update {
            it.copy(
                clipboard = ClipboardState(selected, mode),
                selectedPaths = emptySet(),
                statusBannerMessage = "${selected.size} item(s) staged for ${mode.name.lowercase()}"
            )
        }
    }

    fun pasteClipboard() {
        val clip = _uiState.value.clipboard ?: return
        val destDir = _uiState.value.currentPath
        viewModelScope.launch {
            var successCount = 0
            var lastError: String? = null
            for (src in clip.paths) {
                val res = when (clip.mode) {
                    ClipboardMode.COPY -> app.storageRouter.copy(src, destDir, overwrite = false)
                    ClipboardMode.MOVE -> app.storageRouter.move(src, destDir, overwrite = false)
                }
                when (res) {
                    is OperationResult.Success -> {
                        successCount++
                        app.analysisCache.invalidateHierarchy(src)
                        app.analysisCache.invalidateHierarchy(destDir)
                    }
                    is OperationResult.Failure -> lastError = res.message
                }
            }
            _uiState.update {
                it.copy(
                    clipboard = if (lastError == null) null else clip,
                    statusBannerMessage = lastError ?: "Completed $successCount/${clip.paths.size} item(s)"
                )
            }
            refreshCurrentDirectory()
        }
    }

    fun createDirectory(name: String) {
        val parent = _uiState.value.currentPath
        viewModelScope.launch {
            val res = app.storageRouter.createDirectory(parent, name)
            when (res) {
                is OperationResult.Success -> {
                    app.analysisCache.invalidateHierarchy(parent)
                    _uiState.update { it.copy(statusBannerMessage = "Created folder: $name") }
                    refreshCurrentDirectory()
                }
                is OperationResult.Failure -> {
                    _uiState.update { it.copy(statusBannerMessage = res.message) }
                }
            }
        }
    }

    fun createEmptyFile(name: String) {
        val parent = _uiState.value.currentPath
        viewModelScope.launch {
            val res = app.storageRouter.createEmptyFile(parent, name)
            when (res) {
                is OperationResult.Success -> {
                    app.analysisCache.invalidateHierarchy(parent)
                    _uiState.update { it.copy(statusBannerMessage = "Created file: $name") }
                    refreshCurrentDirectory()
                }
                is OperationResult.Failure -> {
                    _uiState.update { it.copy(statusBannerMessage = res.message) }
                }
            }
        }
    }

    fun renameEntry(path: String, newName: String) {
        viewModelScope.launch {
            val res = app.storageRouter.rename(path, newName)
            when (res) {
                is OperationResult.Success -> {
                    app.analysisCache.invalidateHierarchy(path)
                    _uiState.update { it.copy(statusBannerMessage = "Renamed to $newName") }
                    refreshCurrentDirectory()
                }
                is OperationResult.Failure -> {
                    _uiState.update { it.copy(statusBannerMessage = res.message) }
                }
            }
        }
    }

    fun deletePaths(paths: List<String>) {
        viewModelScope.launch {
            var deleted = 0
            var lastError: String? = null
            for (path in paths) {
                val res = app.storageRouter.delete(path, recursive = true)
                when (res) {
                    is OperationResult.Success -> {
                        deleted++
                        app.analysisCache.invalidateHierarchy(path)
                    }
                    is OperationResult.Failure -> lastError = res.message
                }
            }
            _uiState.update {
                it.copy(
                    selectedPaths = emptySet(),
                    inspectedEntry = null,
                    statusBannerMessage = lastError ?: "Deleted $deleted item(s)"
                )
            }
            refreshCurrentDirectory()
        }
    }

    fun compressSelectedToZip(archiveName: String) {
        val selected = _uiState.value.selectedPaths.toList()
        if (selected.isEmpty()) return
        val destFile = File(_uiState.value.currentPath, if (archiveName.endsWith(".zip", true)) archiveName else "$archiveName.zip")
        viewModelScope.launch {
            val res = app.zipArchiveManager.createZip(
                sourceFiles = selected.map { File(it) },
                outputZipFile = destFile
            )
            when (res) {
                is OperationResult.Success -> {
                    app.analysisCache.invalidateHierarchy(_uiState.value.currentPath)
                    _uiState.update {
                        it.copy(
                            selectedPaths = emptySet(),
                            statusBannerMessage = "Created ${destFile.name}"
                        )
                    }
                    refreshCurrentDirectory()
                }
                is OperationResult.Failure -> {
                    _uiState.update { it.copy(statusBannerMessage = res.message) }
                }
            }
        }
    }

    fun extractZip(zipPath: String) {
        val zipFile = File(zipPath)
        val destDir = File(zipFile.parentFile ?: File(_uiState.value.currentPath), zipFile.nameWithoutExtension)
        viewModelScope.launch {
            val res = app.zipArchiveManager.extractZip(zipFile = zipFile, destDir = destDir)
            when (res) {
                is OperationResult.Success -> {
                    app.analysisCache.invalidateHierarchy(destDir.absolutePath)
                    _uiState.update { it.copy(statusBannerMessage = "Extracted to ${destDir.name}") }
                    refreshCurrentDirectory()
                }
                is OperationResult.Failure -> {
                    _uiState.update { it.copy(statusBannerMessage = res.message) }
                }
            }
        }
    }

    fun startStorageAnalysis(path: String = _uiState.value.currentPath, forceRefresh: Boolean = true) {
        analyzeJob?.cancel()
        _uiState.update {
            it.copy(
                destination = AppDestination.ANALYZER,
                analysisTargetPath = path,
                analysisResult = null,
                analysisProgress = ScanProgress(
                    rootPath = path,
                    currentPath = path,
                    scannedFiles = 0L,
                    scannedDirectories = 0L,
                    accumulatedBytes = 0L,
                    inaccessibleCount = 0,
                    isRunning = true
                )
            )
        }
        analyzeJob = viewModelScope.launch {
            try {
                val backend = app.storageRouter.resolveBackend(path)
                val result = app.storageAnalyzer.analyze(
                    rootPath = path,
                    backend = backend,
                    includeHidden = _uiState.value.showHiddenFiles,
                    forceRefresh = forceRefresh,
                    onProgress = { progress ->
                        _uiState.update { it.copy(analysisProgress = progress) }
                    }
                )
                _uiState.update { state ->
                    val sorted = RecursiveStorageAnalyzer.sortChildSummaries(
                        result.childSummaries,
                        state.analyzerSortOption
                    )
                    state.copy(
                        analysisResult = result.copy(childSummaries = sorted),
                        analysisProgress = state.analysisProgress?.copy(isRunning = false)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        analysisProgress = it.analysisProgress?.copy(isRunning = false),
                        statusBannerMessage = e.message ?: "Analysis failed"
                    )
                }
            }
        }
    }

    fun cancelStorageAnalysis() {
        analyzeJob?.cancel()
        _uiState.update {
            it.copy(
                analysisProgress = it.analysisProgress?.copy(isRunning = false),
                statusBannerMessage = "Analysis cancelled"
            )
        }
    }

    fun setAnalyzerSortOption(option: SortOption) {
        _uiState.update { state ->
            val current = state.analysisResult
            val updated = current?.copy(
                childSummaries = RecursiveStorageAnalyzer.sortChildSummaries(current.childSummaries, option)
            )
            state.copy(analyzerSortOption = option, analysisResult = updated)
        }
    }

    fun runSearch(query: String, extensionFilter: String, recursive: Boolean) {
        searchJob?.cancel()
        val trimmed = query.trim()
        val ext = extensionFilter.trim().removePrefix(".")
        if (trimmed.isEmpty() && ext.isEmpty()) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        _uiState.update {
            it.copy(
                searchQuery = query,
                searchExtension = extensionFilter,
                searchRecursive = recursive,
                isSearching = true
            )
        }
        searchJob = viewModelScope.launch {
            val res = app.storageRouter.search(
                rootPath = _uiState.value.currentPath,
                query = trimmed,
                extensionFilter = ext.ifEmpty { null },
                recursive = recursive,
                includeHidden = _uiState.value.showHiddenFiles
            )
            when (res) {
                is OperationResult.Success -> _uiState.update {
                    it.copy(searchResults = res.data, isSearching = false)
                }
                is OperationResult.Failure -> _uiState.update {
                    it.copy(isSearching = false, statusBannerMessage = res.message)
                }
            }
        }
    }

    fun cancelSearch() {
        searchJob?.cancel()
        _uiState.update { it.copy(isSearching = false) }
    }

    fun persistSafUri(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(uri, flags)
        }
        refreshDiagnostics()
        refreshCurrentDirectory()
    }

    private fun resolveMimeType(entry: FileEntry): String {
        val existing = entry.mimeType?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
        if (existing != null) return existing
        val ext = entry.extension.ifBlank { entry.name.substringAfterLast('.', "") }.lowercase()
        val fromMap = if (ext.isNotBlank()) MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) else null
        if (!fromMap.isNullOrBlank()) return fromMap
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "ts", "m2ts" -> "video/mp2t"
            "flv" -> "video/x-flv"
            "3gp" -> "video/3gpp"
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "flac" -> "audio/flac"
            "ogg", "opus" -> "audio/ogg"
            "wav" -> "audio/wav"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "pdf" -> "application/pdf"
            "apk" -> "application/vnd.android.package-archive"
            "zip" -> "application/zip"
            "txt", "log", "json", "xml", "md", "csv" -> "text/plain"
            else -> "*/*"
        }
    }

    fun shareOrOpenFile(entry: FileEntry, chooserTitle: String, openMode: Boolean) {
        val context = getApplication<Application>()
        viewModelScope.launch {
            val mimeType = resolveMimeType(entry)
            val resolvedUri: Uri? = withContext(Dispatchers.IO) {
                if (entry.path.startsWith("content://", ignoreCase = true)) {
                    Uri.parse(entry.path)
                } else {
                    val directFile = File(entry.path)
                    if (directFile.exists() && directFile.canRead()) {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", directFile)
                    } else if (entry.backendType == BackendType.SHIZUKU) {
                        val tempDir = File(context.cacheDir, "open_with_temp").apply { mkdirs() }
                        val safeName = entry.name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "shared_file" }
                        val tempFile = File(tempDir, safeName)
                        when (app.shizukuBackend.copyToLocalTempFile(entry.path, tempFile)) {
                            is OperationResult.Success ->
                                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempFile)
                            is OperationResult.Failure -> null
                        }
                    } else {
                        null
                    }
                }
            }

            if (resolvedUri == null) {
                _uiState.update {
                    it.copy(statusBannerMessage = "Unable to access file for external app: ${entry.name}")
                }
                return@launch
            }

            runCatching {
                val action = if (openMode) Intent.ACTION_VIEW else Intent.ACTION_SEND
                val intent = Intent(action).apply {
                    if (openMode) {
                        setDataAndType(resolvedUri, mimeType)
                    } else {
                        type = mimeType
                        putExtra(Intent.EXTRA_STREAM, resolvedUri)
                    }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val title = if (openMode) "Open with — ${entry.name}" else chooserTitle
                context.startActivity(
                    Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure { err ->
                _uiState.update { it.copy(statusBannerMessage = err.localizedMessage ?: "No app found to open this file") }
            }
        }
    }

    fun openAllFilesAccessSettings() {
        val context = getApplication<Application>()
        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
            }
    }

    fun requestShizukuPermission() {
        app.shizukuManager.requestPermission()
    }

    fun reconnectShizuku() {
        app.shizukuManager.bindService()
        refreshDiagnostics()
    }

    fun openShizukuApp() {
        val context = getApplication<Application>()
        val launchIntent = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
        } else {
            openShizukuWebsite()
        }
    }

    fun openShizukuWebsite() {
        val context = getApplication<Application>()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }
}
