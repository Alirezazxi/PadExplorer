package com.padexplorer.app.ui.screens

import android.os.Environment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.padexplorer.app.R
import com.padexplorer.app.core.model.ShizukuStatus
import com.padexplorer.app.core.model.StorageVolumeInfo
import com.padexplorer.app.ui.AppDestination
import com.padexplorer.app.ui.AppLanguage
import com.padexplorer.app.ui.MainUiState
import com.padexplorer.app.ui.components.AccessStatusBadge
import com.padexplorer.app.ui.components.StorageUsageBar
import com.padexplorer.app.ui.components.formatByteSize
import java.io.File

private data class QuickFolderItem(
    val title: String,
    val path: String,
    val icon: ImageVector,
    val isProtected: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    uiState: MainUiState,
    shizukuStatus: ShizukuStatus,
    onOpenPath: (String) -> Unit,
    onAnalyzePath: (String) -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val root = Environment.getExternalStorageDirectory().absolutePath
    val isCurrentlyRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val quickFolders = listOf(
        QuickFolderItem("Android/data", "$root/Android/data", Icons.Rounded.Android, isProtected = true),
        QuickFolderItem("Android/obb", "$root/Android/obb", Icons.Rounded.FolderSpecial, isProtected = true),
        QuickFolderItem("Android/media", "$root/Android/media", Icons.Rounded.Folder),
        QuickFolderItem(stringResource(R.string.folder_downloads), "$root/Download", Icons.Rounded.Download),
        QuickFolderItem(stringResource(R.string.folder_documents), "$root/Documents", Icons.Rounded.Folder),
        QuickFolderItem(stringResource(R.string.folder_dcim), "$root/DCIM", Icons.Rounded.Image),
        QuickFolderItem(stringResource(R.string.folder_movies), "$root/Movies", Icons.Rounded.Movie),
        QuickFolderItem(stringResource(R.string.folder_music), "$root/Music", Icons.Rounded.MusicNote)
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Responsive Header: Title + Wrapping Action Buttons (Never squishes on narrow screens)
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.dashboard_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = { onAnalyzePath(root) }) {
                        Icon(Icons.Rounded.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_analyze_storage),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(onClick = { onNavigate(AppDestination.PERMISSIONS) }) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.nav_permissions),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            val nextLang = if (isCurrentlyRtl) AppLanguage.EN else AppLanguage.FA
                            onSetLanguage(nextLang)
                        }
                    ) {
                        Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isCurrentlyRtl) "English" else "فارسی",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Storage Volumes
        item {
            Text(
                text = stringResource(R.string.section_storage_volumes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        items(uiState.volumes.size) { index ->
            val vol: StorageVolumeInfo = uiState.volumes[index]
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenPath(vol.rootPath) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = vol.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatByteSize(vol.availableBytes)} ${stringResource(R.string.label_free_of)} ${formatByteSize(vol.totalBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { onAnalyzePath(vol.rootPath) }) {
                            Text(
                                text = stringResource(R.string.action_analyze),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    StorageUsageBar(
                        usedBytes = vol.usedBytes,
                        totalBytes = vol.totalBytes,
                        label = vol.label
                    )
                }
            }
        }

        // Shizuku Quick Status Card
        item {
            val diag = uiState.diagnostics
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(AppDestination.SHIZUKU) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.shizuku_card_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        val statusText = when {
                            !shizukuStatus.isInstalled -> stringResource(R.string.shizuku_not_installed)
                            !shizukuStatus.isRunning -> stringResource(R.string.shizuku_stopped)
                            !shizukuStatus.isPermissionGranted -> stringResource(R.string.shizuku_permission_needed)
                            shizukuStatus.isUserServiceBound -> stringResource(R.string.shizuku_connected_uid, shizukuStatus.backendUid ?: 2000)
                            else -> stringResource(R.string.shizuku_ready_to_bind)
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (diag != null) {
                            Spacer(Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AccessStatusBadge(status = diag.androidDataStatus.accessStatus)
                                AccessStatusBadge(status = diag.androidObbStatus.accessStatus)
                            }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(onClick = { onNavigate(AppDestination.SHIZUKU) }) {
                        Text(
                            text = stringResource(R.string.action_configure),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Quick Access Folders Responsive Grid (No nested scroll clipping)
        item {
            Text(
                text = stringResource(R.string.section_quick_access),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cols = when {
                    maxWidth < 340.dp -> 1
                    maxWidth < 680.dp -> 2
                    else -> 3
                }
                val rows = quickFolders.chunked(cols)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { item ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onOpenPath(item.path) },
                                    shape = RoundedCornerShape(14.dp),
                                    tonalElevation = 2.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = if (item.isProtected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.isProtected) {
                                                Text(
                                                    text = stringResource(R.string.label_protected_dir),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            repeat(cols - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Favorites & Recent Directories
        if (uiState.favorites.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.section_favorites),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(uiState.favorites.size) { idx ->
                val favPath = uiState.favorites.elementAt(idx)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPath(favPath) },
                    shape = RoundedCornerShape(12.dp),
                    tonalElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Text(File(favPath).name.ifEmpty { favPath }, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (uiState.recentDirectories.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.section_recent_dirs),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            items(uiState.recentDirectories.take(5).size) { idx ->
                val recPath = uiState.recentDirectories[idx]
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPath(recPath) },
                    shape = RoundedCornerShape(12.dp),
                    tonalElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(10.dp))
                        Text(recPath, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
