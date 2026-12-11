package com.padexplorer.app

import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.padexplorer.app.ui.AppDestination
import com.padexplorer.app.ui.AppLanguage
import com.padexplorer.app.ui.MainViewModel
import com.padexplorer.app.ui.screens.AboutScreen
import com.padexplorer.app.ui.screens.AnalyzerScreen
import com.padexplorer.app.ui.screens.BrowserScreen
import com.padexplorer.app.ui.screens.DashboardScreen
import com.padexplorer.app.ui.screens.DiagnosticsScreen
import com.padexplorer.app.ui.screens.PermissionsScreen
import com.padexplorer.app.ui.screens.SearchScreen
import com.padexplorer.app.ui.screens.SettingsScreen
import com.padexplorer.app.ui.screens.ShizukuSetupScreen
import com.padexplorer.app.ui.theme.PadExplorerTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsState()
            val shizukuStatus by viewModel.shizukuStatus.collectAsState()
            val snackbarHostState = remember { SnackbarHostState() }
            var showMoreSheet by remember { mutableStateOf(false) }

            val baseConfig = LocalConfiguration.current
            val systemLocale = baseConfig.locales[0] ?: Locale.getDefault()
            val targetLocale = when (uiState.appLanguage) {
                AppLanguage.FA -> Locale("fa")
                AppLanguage.EN -> Locale("en")
                AppLanguage.SYSTEM -> systemLocale
            }

            val baseContext = this@MainActivity
            val localizedContext = remember(uiState.appLanguage, baseConfig) {
                val config = Configuration(baseContext.resources.configuration)
                config.setLocale(targetLocale)
                config.setLayoutDirection(targetLocale)
                baseContext.createConfigurationContext(config)
            }
            val localizedConfig = remember(localizedContext) {
                localizedContext.resources.configuration
            }
            val targetDirection = if (targetLocale.language.equals("fa", ignoreCase = true)) {
                LayoutDirection.Rtl
            } else {
                LayoutDirection.Ltr
            }

            val safPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { uri: Uri? ->
                if (uri != null) {
                    viewModel.persistSafUri(uri)
                }
            }

            LaunchedEffect(uiState.statusBannerMessage) {
                val msg = uiState.statusBannerMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearBanner()
                }
            }

            BackHandler(enabled = uiState.destination == AppDestination.BROWSER) {
                if (!viewModel.navigateBackInHistory()) {
                    viewModel.navigateTo(AppDestination.DASHBOARD)
                }
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig,
                LocalLayoutDirection provides targetDirection
            ) {
                PadExplorerTheme(darkTheme = uiState.darkTheme) {
                    val isTabletOrWide = LocalConfiguration.current.screenWidthDp >= 600

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!isTabletOrWide) {
                                NavigationBar {
                                    NavigationBarItem(
                                        selected = uiState.destination == AppDestination.DASHBOARD,
                                        onClick = { viewModel.navigateTo(AppDestination.DASHBOARD) },
                                        icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                                        label = { Text(stringResource(R.string.nav_dashboard), maxLines = 1) }
                                    )
                                    NavigationBarItem(
                                        selected = uiState.destination == AppDestination.BROWSER,
                                        onClick = { viewModel.navigateTo(AppDestination.BROWSER) },
                                        icon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                                        label = { Text(stringResource(R.string.nav_browser), maxLines = 1) }
                                    )
                                    NavigationBarItem(
                                        selected = uiState.destination == AppDestination.ANALYZER,
                                        onClick = { viewModel.navigateTo(AppDestination.ANALYZER) },
                                        icon = { Icon(Icons.Rounded.Analytics, contentDescription = null) },
                                        label = { Text(stringResource(R.string.nav_analyzer), maxLines = 1) }
                                    )
                                    NavigationBarItem(
                                        selected = uiState.destination == AppDestination.SHIZUKU,
                                        onClick = { viewModel.navigateTo(AppDestination.SHIZUKU) },
                                        icon = { Icon(Icons.Rounded.Terminal, contentDescription = null) },
                                        label = { Text(stringResource(R.string.nav_shizuku), maxLines = 1) }
                                    )
                                    val isSecondarySelected = uiState.destination in setOf(
                                        AppDestination.SEARCH,
                                        AppDestination.PERMISSIONS,
                                        AppDestination.SETTINGS,
                                        AppDestination.DIAGNOSTICS,
                                        AppDestination.ABOUT
                                    )
                                    NavigationBarItem(
                                        selected = isSecondarySelected,
                                        onClick = { showMoreSheet = true },
                                        icon = { Icon(Icons.Rounded.MoreHoriz, contentDescription = null) },
                                        label = { Text(stringResource(R.string.nav_more), maxLines = 1) }
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (isTabletOrWide) {
                                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                    Column(
                                        modifier = Modifier.verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        NavigationRailItem(
                                            selected = uiState.destination == AppDestination.DASHBOARD,
                                            onClick = { viewModel.navigateTo(AppDestination.DASHBOARD) },
                                            icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_dashboard)) }
                                        )
                                        NavigationRailItem(
                                            selected = uiState.destination == AppDestination.BROWSER,
                                            onClick = { viewModel.navigateTo(AppDestination.BROWSER) },
                                            icon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_browser)) }
                                        )
                                        NavigationRailItem(
                                            selected = uiState.destination == AppDestination.ANALYZER,
                                            onClick = { viewModel.navigateTo(AppDestination.ANALYZER) },
                                            icon = { Icon(Icons.Rounded.Analytics, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_analyzer)) }
                                        )
                                        NavigationRailItem(
                                            selected = uiState.destination == AppDestination.SEARCH,
                                            onClick = { viewModel.navigateTo(AppDestination.SEARCH) },
                                            icon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_search)) }
                                        )
                                        NavigationRailItem(
                                            selected = uiState.destination == AppDestination.SHIZUKU,
                                            onClick = { viewModel.navigateTo(AppDestination.SHIZUKU) },
                                            icon = { Icon(Icons.Rounded.Terminal, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_shizuku)) }
                                        )
                                        NavigationRailItem(
                                            selected = uiState.destination == AppDestination.PERMISSIONS,
                                            onClick = { viewModel.navigateTo(AppDestination.PERMISSIONS) },
                                            icon = { Icon(Icons.Rounded.Security, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_permissions)) }
                                        )
                                        NavigationRailItem(
                                            selected = uiState.destination == AppDestination.SETTINGS,
                                            onClick = { viewModel.navigateTo(AppDestination.SETTINGS) },
                                            icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_settings)) }
                                        )
                                        NavigationRailItem(
                                            selected = uiState.destination == AppDestination.DIAGNOSTICS,
                                            onClick = { viewModel.navigateTo(AppDestination.DIAGNOSTICS) },
                                            icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_diagnostics)) }
                                        )
                                        NavigationRailItem(
                                            selected = uiState.destination == AppDestination.ABOUT,
                                            onClick = { viewModel.navigateTo(AppDestination.ABOUT) },
                                            icon = { Icon(Icons.Rounded.Groups, contentDescription = null) },
                                            label = { Text(stringResource(R.string.nav_about)) }
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when (uiState.destination) {
                                    AppDestination.DASHBOARD -> DashboardScreen(
                                        uiState = uiState,
                                        shizukuStatus = shizukuStatus,
                                        onOpenPath = { viewModel.openPath(it) },
                                        onAnalyzePath = { viewModel.startStorageAnalysis(it) },
                                        onNavigate = { viewModel.navigateTo(it) },
                                        onSetLanguage = { viewModel.setAppLanguage(it) }
                                    )

                                    AppDestination.BROWSER -> BrowserScreen(
                                        uiState = uiState,
                                        onOpenPath = { viewModel.openPath(it) },
                                        onNavigateUp = { viewModel.navigateUp() },
                                        onRefresh = { viewModel.refreshCurrentDirectory() },
                                        onToggleSelection = { viewModel.toggleSelection(it) },
                                        onClearSelection = { viewModel.clearSelection() },
                                        onInspectEntry = { viewModel.inspectEntry(it) },
                                        onSetViewMode = { viewModel.setViewMode(it) },
                                        onSetSortOption = { viewModel.setSortOption(it) },
                                        onToggleHidden = { viewModel.toggleShowHiddenFiles() },
                                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                                        onCreateDirectory = { viewModel.createDirectory(it) },
                                        onCreateFile = { viewModel.createEmptyFile(it) },
                                        onRenameEntry = { p, n -> viewModel.renameEntry(p, n) },
                                        onStageClipboard = { viewModel.stageClipboard(it) },
                                        onPasteClipboard = { viewModel.pasteClipboard() },
                                        onDeletePaths = { viewModel.deletePaths(it) },
                                        onCompressSelected = { viewModel.compressSelectedToZip(it) },
                                        onExtractZip = { viewModel.extractZip(it) },
                                        onAnalyzePath = { viewModel.startStorageAnalysis(it) },
                                        onShareOrOpen = { entry, openMode ->
                                            viewModel.shareOrOpenFile(entry, entry.name, openMode)
                                        },
                                        onOpenShizukuSetup = { viewModel.navigateTo(AppDestination.SHIZUKU) },
                                        onOpenSafPicker = { safPickerLauncher.launch(null) }
                                    )

                                    AppDestination.ANALYZER -> AnalyzerScreen(
                                        uiState = uiState,
                                        onStartAnalysis = { viewModel.startStorageAnalysis(it, forceRefresh = true) },
                                        onCancelAnalysis = { viewModel.cancelStorageAnalysis() },
                                        onSortChange = { viewModel.setAnalyzerSortOption(it) },
                                        onOpenChildFolder = { viewModel.openPath(it) }
                                    )

                                    AppDestination.SEARCH -> SearchScreen(
                                        uiState = uiState,
                                        onRunSearch = { q, ext, rec -> viewModel.runSearch(q, ext, rec) },
                                        onCancelSearch = { viewModel.cancelSearch() },
                                        onOpenResult = { entry ->
                                            if (entry.isDirectory) {
                                                viewModel.openPath(entry.path)
                                            } else {
                                                viewModel.inspectEntry(entry)
                                                viewModel.navigateTo(AppDestination.BROWSER)
                                            }
                                        }
                                    )

                                    AppDestination.SHIZUKU -> ShizukuSetupScreen(
                                        status = shizukuStatus,
                                        isXiaomiFamily = uiState.diagnostics?.isXiaomiFamily == true,
                                        miuiOrHyperOsVersion = uiState.diagnostics?.miuiOrHyperOsVersion,
                                        onRequestPermission = { viewModel.requestShizukuPermission() },
                                        onReconnectService = { viewModel.reconnectShizuku() },
                                        onOpenShizukuApp = { viewModel.openShizukuApp() },
                                        onOpenShizukuWebsite = { viewModel.openShizukuWebsite() }
                                    )

                                    AppDestination.PERMISSIONS -> PermissionsScreen(
                                        diagnostics = uiState.diagnostics,
                                        onOpenAllFilesSettings = { viewModel.openAllFilesAccessSettings() },
                                        onOpenSafPicker = { safPickerLauncher.launch(null) },
                                        onOpenShizukuSetup = { viewModel.navigateTo(AppDestination.SHIZUKU) },
                                        onRefresh = { viewModel.refreshDiagnostics() }
                                    )

                                    AppDestination.SETTINGS -> SettingsScreen(
                                        uiState = uiState,
                                        onToggleDarkTheme = { viewModel.toggleDarkTheme() },
                                        onToggleHiddenFiles = { viewModel.toggleShowHiddenFiles() },
                                        onSetAppLanguage = { viewModel.setAppLanguage(it) }
                                    )

                                    AppDestination.DIAGNOSTICS -> DiagnosticsScreen(
                                        diagnostics = uiState.diagnostics,
                                        onRunSelfTest = { viewModel.refreshDiagnostics() }
                                    )

                                    AppDestination.ABOUT -> AboutScreen()
                                }
                            }
                        }

                        if (showMoreSheet) {
                            ModalBottomSheet(onDismissRequest = { showMoreSheet = false }) {
                                Column(modifier = Modifier.padding(bottom = 24.dp)) {
                                    SecondaryNavItem(
                                        icon = Icons.Rounded.Search,
                                        title = stringResource(R.string.nav_search),
                                        onClick = {
                                            showMoreSheet = false
                                            viewModel.navigateTo(AppDestination.SEARCH)
                                        }
                                    )
                                    SecondaryNavItem(
                                        icon = Icons.Rounded.Security,
                                        title = stringResource(R.string.nav_permissions),
                                        onClick = {
                                            showMoreSheet = false
                                            viewModel.navigateTo(AppDestination.PERMISSIONS)
                                        }
                                    )
                                    SecondaryNavItem(
                                        icon = Icons.Rounded.Settings,
                                        title = stringResource(R.string.nav_settings),
                                        onClick = {
                                            showMoreSheet = false
                                            viewModel.navigateTo(AppDestination.SETTINGS)
                                        }
                                    )
                                    SecondaryNavItem(
                                        icon = Icons.Rounded.Info,
                                        title = stringResource(R.string.nav_diagnostics),
                                        onClick = {
                                            showMoreSheet = false
                                            viewModel.navigateTo(AppDestination.DIAGNOSTICS)
                                        }
                                    )
                                    SecondaryNavItem(
                                        icon = Icons.Rounded.Groups,
                                        title = stringResource(R.string.nav_about),
                                        onClick = {
                                            showMoreSheet = false
                                            viewModel.navigateTo(AppDestination.ABOUT)
                                        }
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SecondaryNavItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    )
}
