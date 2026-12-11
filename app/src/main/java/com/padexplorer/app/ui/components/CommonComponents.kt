package com.padexplorer.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.padexplorer.app.R
import com.padexplorer.app.core.model.AccessStatus
import com.padexplorer.app.core.model.FileEntry
import com.padexplorer.app.ui.theme.PadExplorerTheme
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AccessStatusBadge(
    status: AccessStatus,
    modifier: Modifier = Modifier
) {
    val extColors = PadExplorerTheme.extendedColors
    val (label, containerColor, contentColor, icon) = when (status) {
        AccessStatus.WRITE_ENABLED -> Quad(
            stringResource(R.string.status_write_enabled),
            extColors.accessibleContainer,
            extColors.accessible,
            Icons.Rounded.VerifiedUser
        )
        AccessStatus.READ_ONLY -> Quad(
            stringResource(R.string.status_read_only),
            extColors.readOnlyContainer,
            extColors.readOnly,
            Icons.Rounded.Visibility
        )
        AccessStatus.PERMISSION_REQUIRED -> Quad(
            stringResource(R.string.status_permission_required),
            extColors.warningContainer,
            extColors.warning,
            Icons.Rounded.Security
        )
        AccessStatus.SHIZUKU_DISCONNECTED -> Quad(
            stringResource(R.string.status_shizuku_disconnected),
            extColors.warningContainer,
            extColors.warning,
            Icons.Rounded.LinkOff
        )
        AccessStatus.ACCESS_RESTRICTED -> Quad(
            stringResource(R.string.status_access_restricted),
            extColors.restrictedContainer,
            extColors.restricted,
            Icons.Rounded.Lock
        )
        AccessStatus.SCAN_INCOMPLETE -> Quad(
            stringResource(R.string.status_scan_incomplete),
            extColors.warningContainer,
            extColors.warning,
            Icons.Rounded.SyncProblem
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StorageUsageBar(
    usedBytes: Long,
    totalBytes: Long,
    label: String,
    modifier: Modifier = Modifier
) {
    val extColors = PadExplorerTheme.extendedColors
    val safeTotal = totalBytes.coerceAtLeast(1L)
    val safeUsed = usedBytes.coerceIn(0L, safeTotal)
    val fraction = (safeUsed.toDouble() / safeTotal.toDouble()).toFloat().coerceIn(0f, 1f)
    val percent = (fraction * 100f).roundToInt()

    val indicatorColor = when {
        fraction >= 0.92f -> extColors.restricted
        fraction >= 0.80f -> extColors.warning
        else -> MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(
                    R.string.storage_usage_summary,
                    formatByteSize(safeUsed),
                    formatByteSize(safeTotal),
                    percent
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = indicatorColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round
        )
    }
}

@Composable
fun BreadcrumbBar(
    currentPath: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val normalized = currentPath.trimEnd('/').ifEmpty { "/" }
    val segments = normalized.split('/').filter { it.isNotEmpty() }

    LaunchedEffect(normalized) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        // File system paths are inherently LTR even when the surrounding UI is RTL.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isAtRoot = segments.isEmpty()
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isAtRoot) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onNavigate("/") }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = stringResource(R.string.breadcrumb_root),
                            tint = if (isAtRoot) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        if (isAtRoot) {
                            Text(
                                text = "/",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                var accumulatedPath = ""
                segments.forEachIndexed { index, segment ->
                    accumulatedPath += "/$segment"
                    val targetPath = accumulatedPath
                    val isLast = index == segments.lastIndex

                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isLast) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !isLast) { onNavigate(targetPath) }
                    ) {
                        Text(
                            text = segment,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isLast) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FileIcon(
    entry: FileEntry,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    containerSize: Dp = 40.dp
) {
    val extColors = PadExplorerTheme.extendedColors
    val ext = entry.extension.lowercase(Locale.ROOT)
    val mime = entry.mimeType.orEmpty().lowercase(Locale.ROOT)

    val (icon, tint, container) = when {
        entry.isDirectory -> {
            val folderTint = when (entry.accessStatus) {
                AccessStatus.ACCESS_RESTRICTED -> extColors.restricted
                AccessStatus.SHIZUKU_DISCONNECTED,
                AccessStatus.PERMISSION_REQUIRED -> extColors.warning
                else -> extColors.goldAccent
            }
            val folderIcon = if (entry.name.equals("Android", ignoreCase = true)) {
                Icons.Rounded.FolderOpen
            } else {
                Icons.Rounded.Folder
            }
            Triple(folderIcon, folderTint, folderTint.copy(alpha = 0.14f))
        }
        ext == "apk" || ext == "apks" || ext == "xapk" -> {
            val c = Color(0xFF2E9E5B)
            Triple(Icons.Rounded.Android, c, c.copy(alpha = 0.14f))
        }
        ext == "obb" -> {
            val c = Color(0xFF7E57C2)
            Triple(Icons.Rounded.Extension, c, c.copy(alpha = 0.14f))
        }
        ext in ARCHIVE_EXTENSIONS -> {
            val c = Color(0xFFD97706)
            Triple(Icons.Rounded.FolderZip, c, c.copy(alpha = 0.14f))
        }
        ext in IMAGE_EXTENSIONS || mime.startsWith("image/") -> {
            val c = Color(0xFF0284C7)
            Triple(Icons.Rounded.Image, c, c.copy(alpha = 0.14f))
        }
        ext in VIDEO_EXTENSIONS || mime.startsWith("video/") -> {
            val c = Color(0xFFDC2626)
            Triple(Icons.Rounded.VideoFile, c, c.copy(alpha = 0.14f))
        }
        ext in AUDIO_EXTENSIONS || mime.startsWith("audio/") -> {
            val c = Color(0xFFDB2777)
            Triple(Icons.Rounded.AudioFile, c, c.copy(alpha = 0.14f))
        }
        ext in DATABASE_EXTENSIONS -> {
            val c = Color(0xFF0D9488)
            Triple(Icons.Rounded.Storage, c, c.copy(alpha = 0.14f))
        }
        ext == "pdf" || mime == "application/pdf" -> {
            val c = Color(0xFFB91C1C)
            Triple(Icons.Rounded.PictureAsPdf, c, c.copy(alpha = 0.14f))
        }
        ext in CODE_EXTENSIONS -> {
            val c = Color(0xFF2563EB)
            Triple(Icons.Rounded.Code, c, c.copy(alpha = 0.14f))
        }
        ext in TEXT_EXTENSIONS || mime.startsWith("text/") -> {
            val c = MaterialTheme.colorScheme.onSurfaceVariant
            Triple(Icons.Rounded.Description, c, c.copy(alpha = 0.12f))
        }
        else -> {
            val c = MaterialTheme.colorScheme.onSurfaceVariant
            Triple(Icons.Rounded.InsertDriveFile, c, c.copy(alpha = 0.10f))
        }
    }

    Box(
        modifier = modifier
            .size(containerSize)
            .clip(RoundedCornerShape(10.dp))
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = entry.name,
            tint = tint.copy(alpha = if (entry.isHidden) 0.65f else 1f),
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun ConfirmDestructiveDialog(
    title: String,
    message: String,
    sourcePath: String? = null,
    destinationPath: String? = null,
    itemCount: Int = 1,
    confirmLabel: String = stringResource(R.string.action_confirm),
    dismissLabel: String = stringResource(R.string.action_cancel),
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val extColors = PadExplorerTheme.extendedColors
    val accentColor = if (isDestructive) extColors.restricted else MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp)
                )
            }
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.dialog_label_item_count),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.dialog_item_count_value, itemCount),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (!sourcePath.isNullOrBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            PathSummaryRow(
                                label = stringResource(R.string.dialog_label_source),
                                path = sourcePath
                            )
                        }

                        if (!destinationPath.isNullOrBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            PathSummaryRow(
                                label = stringResource(R.string.dialog_label_destination),
                                path = destinationPath
                            )
                        }
                    }
                }

                if (isDestructive) {
                    Text(
                        text = stringResource(R.string.dialog_destructive_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = extColors.restricted
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White
                )
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = dismissLabel)
            }
        }
    )
}

@Composable
private fun PathSummaryRow(
    label: String,
    path: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = path,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun formatByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB", "PB")
    var value = bytes.toDouble()
    var unitIndex = -1
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return if (value >= 100.0) {
        String.format(Locale.US, "%.0f %s", value, units[unitIndex])
    } else if (value >= 10.0) {
        String.format(Locale.US, "%.1f %s", value, units[unitIndex])
    } else {
        String.format(Locale.US, "%.2f %s", value, units[unitIndex])
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

private val ARCHIVE_EXTENSIONS = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "zst")
private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "heic", "heif", "avif")
private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v", "flv")
private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma")
private val DATABASE_EXTENSIONS = setOf("db", "sqlite", "sqlite3", "realm", "mdb")
private val CODE_EXTENSIONS = setOf(
    "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "json", "xml",
    "html", "css", "yaml", "yml", "sh", "c", "cpp", "h", "hpp", "rs", "go", "sql", "gradle"
)
private val TEXT_EXTENSIONS = setOf("txt", "md", "log", "csv", "ini", "cfg", "conf", "properties", "rtf")
