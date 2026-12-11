package com.padexplorer.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.padexplorer.app.BuildConfig
import com.padexplorer.app.R
import com.padexplorer.app.core.model.DeviceDiagnostics
import com.padexplorer.app.core.model.FileEntry
import com.padexplorer.app.ui.AppLanguage
import com.padexplorer.app.ui.MainUiState
import com.padexplorer.app.ui.components.AccessStatusBadge
import com.padexplorer.app.ui.components.FileIcon
import com.padexplorer.app.ui.components.formatByteSize

@Composable
fun SearchScreen(
    uiState: MainUiState,
    onRunSearch: (String, String, Boolean) -> Unit,
    onCancelSearch: () -> Unit,
    onOpenResult: (FileEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf(uiState.searchQuery) }
    var extension by remember { mutableStateOf(uiState.searchExtension) }
    var recursive by remember { mutableStateOf(uiState.searchRecursive) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.search_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "${stringResource(R.string.search_scope)}: ${uiState.currentPath}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.search_query_hint)) },
                singleLine = true,
                modifier = Modifier.weight(2f)
            )
            OutlinedTextField(
                value = extension,
                onValueChange = { extension = it },
                label = { Text(stringResource(R.string.search_ext_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = recursive, onCheckedChange = { recursive = it })
                Text(stringResource(R.string.search_recursive))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (uiState.isSearching) {
                    OutlinedButton(onClick = onCancelSearch) {
                        Icon(Icons.Rounded.Cancel, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_cancel))
                    }
                }
                Button(onClick = { onRunSearch(query, extension, recursive) }) {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_search))
                }
            }
        }

        if (uiState.isSearching) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(uiState.searchResults, key = { it.path }) { entry ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenResult(entry) },
                    shape = RoundedCornerShape(12.dp),
                    tonalElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FileIcon(entry = entry)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(entry.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            text = entry.sizeBytes?.let { formatByteSize(it) } ?: "-",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionsScreen(
    diagnostics: DeviceDiagnostics?,
    onOpenAllFilesSettings: () -> Unit,
    onOpenSafPicker: () -> Unit,
    onOpenShizukuSetup: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.permissions_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_refresh))
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.perm_all_files_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.perm_all_files_desc), style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = if (diagnostics?.hasManageExternalStorage == true) stringResource(R.string.status_granted) else stringResource(R.string.status_not_granted),
                        color = if (diagnostics?.hasManageExternalStorage == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(onClick = onOpenAllFilesSettings) {
                        Text(stringResource(R.string.action_grant_all_files))
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.perm_saf_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.perm_saf_desc), style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = onOpenSafPicker) {
                        Text(stringResource(R.string.action_grant_saf_folder))
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.perm_shizuku_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.perm_shizuku_desc), style = MaterialTheme.typography.bodySmall)
                    if (diagnostics != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccessStatusBadge(diagnostics.androidDataStatus.accessStatus)
                            AccessStatusBadge(diagnostics.androidObbStatus.accessStatus)
                        }
                    }
                    Button(onClick = onOpenShizukuSetup) {
                        Text(stringResource(R.string.action_open_shizuku_setup))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onToggleDarkTheme: () -> Unit,
    onToggleHiddenFiles: () -> Unit,
    onSetAppLanguage: (AppLanguage) -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.setting_dark_theme), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.setting_dark_theme_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = uiState.darkTheme, onCheckedChange = { onToggleDarkTheme() })
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.setting_show_hidden), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.setting_show_hidden_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = uiState.showHiddenFiles, onCheckedChange = { onToggleHiddenFiles() })
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(stringResource(R.string.setting_language), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.setting_language_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.appLanguage == AppLanguage.SYSTEM,
                            onClick = { onSetAppLanguage(AppLanguage.SYSTEM) },
                            label = { Text(stringResource(R.string.lang_system)) }
                        )
                        FilterChip(
                            selected = uiState.appLanguage == AppLanguage.FA,
                            onClick = { onSetAppLanguage(AppLanguage.FA) },
                            label = { Text(stringResource(R.string.lang_persian)) }
                        )
                        FilterChip(
                            selected = uiState.appLanguage == AppLanguage.EN,
                            onClick = { onSetAppLanguage(AppLanguage.EN) },
                            label = { Text(stringResource(R.string.lang_english)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DiagnosticsScreen(
    diagnostics: DeviceDiagnostics?,
    onRunSelfTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.nav_diagnostics),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Button(onClick = onRunSelfTest) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_run_diagnostics))
                }
            }
        }
        if (diagnostics != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("PadExplorer v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", fontWeight = FontWeight.Bold)
                        Text("Manufacturer / Model: ${diagnostics.manufacturer} ${diagnostics.model}")
                        Text("Android: ${diagnostics.androidVersion} (API ${diagnostics.apiLevel})")
                        Text("Security Patch: ${diagnostics.securityPatch}")
                        Text("MIUI / HyperOS: ${diagnostics.miuiOrHyperOsVersion ?: "Not detected"}")
                        Text("Build Fingerprint: ${diagnostics.buildFingerprint}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.diag_protected_paths), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Android/data")
                            AccessStatusBadge(diagnostics.androidDataStatus.accessStatus)
                        }
                        Text(diagnostics.androidDataStatus.humanReadableReason ?: "-", style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Android/obb")
                            AccessStatusBadge(diagnostics.androidObbStatus.accessStatus)
                        }
                        Text(diagnostics.androidObbStatus.humanReadableReason ?: "-", style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Android/media")
                            AccessStatusBadge(diagnostics.androidMediaStatus.accessStatus)
                        }
                    }
                }
            }
        }
    }
}
