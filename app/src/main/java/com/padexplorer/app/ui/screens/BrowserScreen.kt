package com.padexplorer.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.padexplorer.app.R
import com.padexplorer.app.core.model.AccessStatus
import com.padexplorer.app.core.model.FileEntry
import com.padexplorer.app.core.model.SortOption
import com.padexplorer.app.core.model.StorageCapabilities
import com.padexplorer.app.core.model.ViewMode
import com.padexplorer.app.ui.ClipboardMode
import com.padexplorer.app.ui.MainUiState
import com.padexplorer.app.ui.components.AccessStatusBadge
import com.padexplorer.app.ui.components.BreadcrumbBar
import com.padexplorer.app.ui.components.ConfirmDestructiveDialog
import com.padexplorer.app.ui.components.FileIcon
import com.padexplorer.app.ui.components.formatByteSize
import java.text.DateFormat
import java.util.Date

@Composable
fun BrowserScreen(
    uiState: MainUiState,
    onOpenPath: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onRefresh: () -> Unit,
    onToggleSelection: (String) -> Unit,
    onClearSelection: () -> Unit,
    onInspectEntry: (FileEntry?) -> Unit,
    onSetViewMode: (ViewMode) -> Unit,
    onSetSortOption: (SortOption) -> Unit,
    onToggleHidden: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onCreateDirectory: (String) -> Unit,
    onCreateFile: (String) -> Unit,
    onRenameEntry: (String, String) -> Unit,
    onStageClipboard: (ClipboardMode) -> Unit,
    onPasteClipboard: () -> Unit,
    onDeletePaths: (List<String>) -> Unit,
    onCompressSelected: (String) -> Unit,
    onExtractZip: (String) -> Unit,
    onAnalyzePath: (String) -> Unit,
    onShareOrOpen: (FileEntry, Boolean) -> Unit,
    onOpenShizukuSetup: () -> Unit,
    onOpenSafPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val caps = uiState.currentCapabilities
    var showSortMenu by remember { mutableStateOf(false) }
    var showCreateMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showZipDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var deleteTargets by remember { mutableStateOf<List<String>?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Toolbar
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onNavigateUp) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                        }
                        if (caps != null) {
                            AccessStatusBadge(status = caps.accessStatus)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val isFav = uiState.currentPath in uiState.favorites
                        IconButton(onClick = { onToggleFavorite(uiState.currentPath) }) {
                            Icon(
                                imageVector = if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = stringResource(R.string.action_favorite)
                            )
                        }
                        IconButton(onClick = { onAnalyzePath(uiState.currentPath) }) {
                            Icon(Icons.Rounded.Analytics, contentDescription = stringResource(R.string.action_analyze))
                        }
                        IconButton(onClick = onToggleHidden) {
                            Icon(
                                imageVector = if (uiState.showHiddenFiles) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = stringResource(R.string.action_toggle_hidden)
                            )
                        }
                        IconButton(onClick = {
                            onSetViewMode(if (uiState.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST)
                        }) {
                            Icon(
                                imageVector = if (uiState.viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.Rounded.ViewList,
                                contentDescription = stringResource(R.string.action_toggle_view)
                            )
                        }
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(Icons.Rounded.Sort, contentDescription = stringResource(R.string.action_sort))
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                SortOption.entries.take(4).forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt.name) },
                                        onClick = {
                                            onSetSortOption(opt)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        if (caps?.canCreateDirectories == true || caps?.canCreateFiles == true) {
                            Box {
                                IconButton(onClick = { showCreateMenu = true }) {
                                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_create))
                                }
                                DropdownMenu(expanded = showCreateMenu, onDismissRequest = { showCreateMenu = false }) {
                                    if (caps.canCreateDirectories) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.action_new_folder)) },
                                            leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                                            onClick = {
                                                showCreateMenu = false
                                                showNewFolderDialog = true
                                            }
                                        )
                                    }
                                    if (caps.canCreateFiles) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.action_new_file)) },
                                            leadingIcon = { Icon(Icons.Rounded.NoteAdd, null) },
                                            onClick = {
                                                showCreateMenu = false
                                                showNewFileDialog = true
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        if (uiState.clipboard != null && caps?.canCreateFiles == true) {
                            IconButton(onClick = onPasteClipboard) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = stringResource(R.string.action_paste))
                            }
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_refresh))
                        }
                    }
                }

                BreadcrumbBar(currentPath = uiState.currentPath, onNavigate = onOpenPath)
            }
        }

        // Selection Action Bar
        if (uiState.selectedPaths.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Rounded.Close, contentDescription = null)
                        }
                        Text(
                            text = stringResource(R.string.selected_count, uiState.selectedPaths.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row {
                        if (caps?.canCopy == true) {
                            IconButton(onClick = { onStageClipboard(ClipboardMode.COPY) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.action_copy))
                            }
                        }
                        if (caps?.canMove == true) {
                            IconButton(onClick = { onStageClipboard(ClipboardMode.MOVE) }) {
                                Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = stringResource(R.string.action_move))
                            }
                        }
                        IconButton(onClick = { showZipDialog = true }) {
                            Icon(Icons.Rounded.Archive, contentDescription = stringResource(R.string.action_compress_zip))
                        }
                        if (uiState.selectedPaths.size == 1 && caps?.canRename == true) {
                            val single = uiState.entries.firstOrNull { it.path == uiState.selectedPaths.first() }
                            if (single != null) {
                                IconButton(onClick = { renameTarget = single }) {
                                    Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = stringResource(R.string.action_rename))
                                }
                            }
                        }
                        if (caps?.canDelete == true) {
                            IconButton(onClick = { deleteTargets = uiState.selectedPaths.toList() }) {
                                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete))
                            }
                        }
                    }
                }
            }
        }

        // Capability Restriction Banner when directory cannot be listed
        if (caps != null && !caps.canList) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = caps.humanReadableReason ?: stringResource(R.string.access_restricted_default),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenShizukuSetup) {
                            Text(stringResource(R.string.action_open_shizuku_setup))
                        }
                        OutlinedButton(onClick = onOpenSafPicker) {
                            Text(stringResource(R.string.action_grant_saf_folder))
                        }
                    }
                }
            }
        }

        // Responsive Tablet Split Layout (List/Grid + Details Panel)
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWideTablet = maxWidth >= 720.dp
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when {
                        uiState.isLoadingEntries -> {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        }
                        uiState.entries.isEmpty() && caps?.canList == true -> {
                            Text(
                                text = stringResource(R.string.empty_folder),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        uiState.viewMode == ViewMode.LIST -> {
                            LazyColumn(
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(uiState.entries, key = { it.path }) { entry ->
                                    FileListRow(
                                        entry = entry,
                                        selected = entry.path in uiState.selectedPaths,
                                        selectionActive = uiState.selectedPaths.isNotEmpty(),
                                        onClick = {
                                            if (uiState.selectedPaths.isNotEmpty()) {
                                                onToggleSelection(entry.path)
                                            } else if (entry.isDirectory) {
                                                onOpenPath(entry.path)
                                            } else {
                                                onInspectEntry(entry)
                                                onShareOrOpen(entry, true)
                                            }
                                        },
                                        onLongClick = { onToggleSelection(entry.path) },
                                        onInspect = { onInspectEntry(entry) }
                                    )
                                }
                            }
                        }
                        else -> {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 150.dp),
                                contentPadding = PaddingValues(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(uiState.entries, key = { it.path }) { entry ->
                                    FileGridCard(
                                        entry = entry,
                                        selected = entry.path in uiState.selectedPaths,
                                        onClick = {
                                            if (uiState.selectedPaths.isNotEmpty()) {
                                                onToggleSelection(entry.path)
                                            } else if (entry.isDirectory) {
                                                onOpenPath(entry.path)
                                            } else {
                                                onInspectEntry(entry)
                                                onShareOrOpen(entry, true)
                                            }
                                        },
                                        onLongClick = { onToggleSelection(entry.path) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Tablet Side Details Panel
                if (isWideTablet && uiState.inspectedEntry != null) {
                    Surface(
                        modifier = Modifier
                            .width(340.dp)
                            .fillMaxHeight(),
                        tonalElevation = 3.dp
                    ) {
                        FileDetailsPanel(
                            entry = uiState.inspectedEntry,
                            capabilities = caps,
                            onClose = { onInspectEntry(null) },
                            onAnalyzeFolder = { onAnalyzePath(it.path) },
                            onExtractZip = { onExtractZip(it.path) },
                            onRename = { renameTarget = it },
                            onDelete = { deleteTargets = listOf(it.path) },
                            onShare = { onShareOrOpen(it, false) },
                            onOpenWith = { onShareOrOpen(it, true) },
                            onCopyPath = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("path", it.path))
                            }
                        )
                    }
                }
            }
        }
    }

    // Modal Details Dialog for compact screens
    val inspected = uiState.inspectedEntry
    val isCompactScreen = LocalConfiguration.current.screenWidthDp < 840
    if (isCompactScreen && inspected != null) {
        Dialog(onDismissRequest = { onInspectEntry(null) }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth().height(520.dp)
            ) {
                FileDetailsPanel(
                    entry = inspected,
                    capabilities = caps,
                    onClose = { onInspectEntry(null) },
                    onAnalyzeFolder = { onAnalyzePath(it.path) },
                    onExtractZip = { onExtractZip(it.path) },
                    onRename = { renameTarget = it },
                    onDelete = { deleteTargets = listOf(it.path) },
                    onShare = { onShareOrOpen(it, false) },
                    onOpenWith = { onShareOrOpen(it, true) },
                    onCopyPath = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("path", it.path))
                    }
                )
            }
        }
    }

    // Dialogs
    if (showNewFolderDialog) {
        TextInputDialog(
            title = stringResource(R.string.action_new_folder),
            initialValue = "",
            onDismiss = { showNewFolderDialog = false },
            onConfirm = {
                showNewFolderDialog = false
                onCreateDirectory(it)
            }
        )
    }

    if (showNewFileDialog) {
        TextInputDialog(
            title = stringResource(R.string.action_new_file),
            initialValue = "new_file.txt",
            onDismiss = { showNewFileDialog = false },
            onConfirm = {
                showNewFileDialog = false
                onCreateFile(it)
            }
        )
    }

    if (showZipDialog) {
        TextInputDialog(
            title = stringResource(R.string.action_compress_zip),
            initialValue = "archive.zip",
            onDismiss = { showZipDialog = false },
            onConfirm = {
                showZipDialog = false
                onCompressSelected(it)
            }
        )
    }

    renameTarget?.let { target ->
        TextInputDialog(
            title = stringResource(R.string.action_rename),
            initialValue = target.name,
            onDismiss = { renameTarget = null },
            onConfirm = {
                renameTarget = null
                onRenameEntry(target.path, it)
            }
        )
    }

    deleteTargets?.let { targets ->
        ConfirmDestructiveDialog(
            title = stringResource(R.string.confirm_delete_title),
            message = stringResource(R.string.confirm_delete_message, targets.size, targets.firstOrNull().orEmpty()),
            onConfirm = {
                deleteTargets = null
                onDeletePaths(targets)
            },
            onDismiss = { deleteTargets = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRow(
    entry: FileEntry,
    selected: Boolean,
    selectionActive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onInspect: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionActive) {
                Checkbox(checked = selected, onCheckedChange = { onLongClick() })
            }
            FileIcon(entry = entry)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sizeLabel = when {
                    entry.isDirectory -> stringResource(R.string.label_folder)
                    entry.sizeBytes != null -> formatByteSize(entry.sizeBytes)
                    else -> stringResource(R.string.label_unknown_size)
                }
                val dateLabel = entry.lastModifiedMillis?.let {
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))
                } ?: ""
                Text(
                    text = "$sizeLabel  •  $dateLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onInspect) {
                Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.action_details))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridCard(
    entry: FileEntry,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FileIcon(entry = entry, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (entry.isDirectory) stringResource(R.string.label_folder)
                else entry.sizeBytes?.let { formatByteSize(it) } ?: stringResource(R.string.label_unknown_size),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FileDetailsPanel(
    entry: FileEntry,
    capabilities: StorageCapabilities?,
    onClose: () -> Unit,
    onAnalyzeFolder: (FileEntry) -> Unit,
    onExtractZip: (FileEntry) -> Unit,
    onRename: (FileEntry) -> Unit,
    onDelete: (FileEntry) -> Unit,
    onShare: (FileEntry) -> Unit,
    onOpenWith: (FileEntry) -> Unit,
    onCopyPath: (FileEntry) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.details_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = null)
            }
        }
        AccessStatusBadge(status = entry.accessStatus)
        HorizontalDivider()

        DetailRow(stringResource(R.string.detail_name), entry.name)
        DetailRow(stringResource(R.string.detail_path), entry.path)
        DetailRow(stringResource(R.string.detail_extension), entry.extension.ifEmpty { "-" })
        DetailRow(stringResource(R.string.detail_mime), entry.mimeType ?: "-")
        DetailRow(
            stringResource(R.string.detail_size),
            entry.sizeBytes?.let { "${formatByteSize(it)} ($it B)" } ?: stringResource(R.string.label_unknown_size)
        )
        DetailRow(
            stringResource(R.string.detail_modified),
            entry.lastModifiedMillis?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "-"
        )
        DetailRow(
            stringResource(R.string.detail_created),
            entry.creationTimeMillis?.let { DateFormat.getDateTimeInstance().format(Date(it)) } ?: "-"
        )
        DetailRow(stringResource(R.string.detail_backend), entry.backendType.name)

        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onCopyPath(entry) }, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.action_copy_path))
            }
            if (entry.isDirectory) {
                Button(onClick = { onAnalyzeFolder(entry) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_analyze))
                }
            }
        }
        if (!entry.isDirectory) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onOpenWith(entry) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_open_with))
                }
                OutlinedButton(onClick = { onShare(entry) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_share))
                }
            }
            if (entry.extension.equals("zip", ignoreCase = true) && capabilities?.canCreateFiles == true) {
                Button(onClick = { onExtractZip(entry) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Unarchive, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_extract_zip))
                }
            }
        }
        if (capabilities?.canRename == true) {
            OutlinedButton(onClick = { onRename(entry) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_rename))
            }
        }
        if (capabilities?.canDelete == true) {
            OutlinedButton(onClick = { onDelete(entry) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank()
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
