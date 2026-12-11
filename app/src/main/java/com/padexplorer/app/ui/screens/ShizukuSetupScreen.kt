package com.padexplorer.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.padexplorer.app.R
import com.padexplorer.app.core.model.ShizukuStatus
import com.padexplorer.app.ui.theme.PadExplorerTheme
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShizukuSetupScreen(
    status: ShizukuStatus,
    isXiaomiFamily: Boolean = false,
    miuiOrHyperOsVersion: String? = null,
    onRequestPermission: () -> Unit,
    onReconnectService: () -> Unit,
    onOpenShizukuApp: () -> Unit,
    onOpenShizukuWebsite: () -> Unit,
    onNavigateBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.shizuku_screen_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                navigationIcon = {
                    if (onNavigateBack != null) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.nav_back)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWideTablet = maxWidth >= 840.dp

            if (isWideTablet) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        HeaderIntroBanner()
                        ShizukuLiveStatusCard(status = status)
                        HyperOsCompatibilityBanner(
                            isXiaomiFamily = isXiaomiFamily,
                            miuiOrHyperOsVersion = miuiOrHyperOsVersion,
                            compatibilityNote = status.compatibilityNote
                        )
                        ShizukuActionButtons(
                            status = status,
                            onRequestPermission = onRequestPermission,
                            onReconnectService = onReconnectService,
                            onOpenShizukuApp = onOpenShizukuApp,
                            onOpenShizukuWebsite = onOpenShizukuWebsite
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ShizukuNineStepWizard()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HeaderIntroBanner()
                    ShizukuLiveStatusCard(status = status)
                    HyperOsCompatibilityBanner(
                        isXiaomiFamily = isXiaomiFamily,
                        miuiOrHyperOsVersion = miuiOrHyperOsVersion,
                        compatibilityNote = status.compatibilityNote
                    )
                    ShizukuActionButtons(
                        status = status,
                        onRequestPermission = onRequestPermission,
                        onReconnectService = onReconnectService,
                        onOpenShizukuApp = onOpenShizukuApp,
                        onOpenShizukuWebsite = onOpenShizukuWebsite
                    )
                    ShizukuNineStepWizard()
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun HeaderIntroBanner() {
    Text(
        text = stringResource(R.string.shizuku_screen_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ShizukuLiveStatusCard(status: ShizukuStatus) {
    val extColors = PadExplorerTheme.extendedColors

    val uidText = when (status.backendUid) {
        2000 -> stringResource(R.string.shizuku_value_uid_shell)
        0 -> stringResource(R.string.shizuku_value_uid_root)
        null -> stringResource(R.string.shizuku_value_uid_unknown)
        else -> stringResource(R.string.shizuku_value_uid_other, status.backendUid)
    }

    val lastConnectedText = status.lastConnectedMillis?.let { millis ->
        DateFormat.getDateTimeInstance(
            DateFormat.MEDIUM,
            DateFormat.SHORT,
            Locale.getDefault()
        ).format(Date(millis))
    } ?: stringResource(R.string.shizuku_value_never_connected)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.shizuku_status_card_title),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            StatusRow(
                label = stringResource(R.string.shizuku_label_installed),
                value = if (status.isInstalled) {
                    stringResource(R.string.shizuku_value_installed)
                } else {
                    stringResource(R.string.shizuku_value_not_installed)
                },
                isPositive = status.isInstalled,
                positiveColor = extColors.accessible,
                negativeColor = extColors.restricted
            )
            StatusRow(
                label = stringResource(R.string.shizuku_label_running),
                value = if (status.isRunning) {
                    stringResource(R.string.shizuku_value_running)
                } else {
                    stringResource(R.string.shizuku_value_stopped)
                },
                isPositive = status.isRunning,
                positiveColor = extColors.accessible,
                negativeColor = extColors.warning
            )
            StatusRow(
                label = stringResource(R.string.shizuku_label_permission),
                value = if (status.isPermissionGranted) {
                    stringResource(R.string.shizuku_value_granted)
                } else {
                    stringResource(R.string.shizuku_value_denied)
                },
                isPositive = status.isPermissionGranted,
                positiveColor = extColors.accessible,
                negativeColor = extColors.warning
            )
            StatusRow(
                label = stringResource(R.string.shizuku_label_user_service),
                value = if (status.isUserServiceBound) {
                    stringResource(R.string.shizuku_value_bound)
                } else {
                    stringResource(R.string.shizuku_value_unbound)
                },
                isPositive = status.isUserServiceBound,
                positiveColor = extColors.shizukuConnected,
                negativeColor = extColors.warning
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.shizuku_label_backend_uid),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = uidText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.shizuku_label_last_connected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = lastConnectedText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    value: String,
    isPositive: Boolean,
    positiveColor: Color,
    negativeColor: Color
) {
    val tint = if (isPositive) positiveColor else negativeColor
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isPositive) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = tint
            )
        }
    }
}

@Composable
private fun HyperOsCompatibilityBanner(
    isXiaomiFamily: Boolean,
    miuiOrHyperOsVersion: String?,
    compatibilityNote: String
) {
    val extColors = PadExplorerTheme.extendedColors
    val showBanner = isXiaomiFamily || !miuiOrHyperOsVersion.isNullOrBlank() || compatibilityNote.isNotBlank()
    if (!showBanner) return

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = extColors.warningContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = extColors.warning,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.shizuku_hyperos_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = extColors.warning
                )
                if (!miuiOrHyperOsVersion.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.shizuku_hyperos_version_label, miuiOrHyperOsVersion),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = compatibilityNote.ifBlank {
                        stringResource(R.string.shizuku_hyperos_banner_body)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShizukuActionButtons(
    status: ShizukuStatus,
    onRequestPermission: () -> Unit,
    onReconnectService: () -> Unit,
    onOpenShizukuApp: () -> Unit,
    onOpenShizukuWebsite: () -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onRequestPermission,
            enabled = status.isInstalled && status.isRunning,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.shizuku_action_request_permission))
        }

        FilledTonalButton(
            onClick = onReconnectService,
            enabled = status.isInstalled && status.isRunning && status.isPermissionGranted,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.shizuku_action_reconnect))
        }

        OutlinedButton(
            onClick = onOpenShizukuApp,
            enabled = status.isInstalled,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            colors = ButtonDefaults.outlinedButtonColors()
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.shizuku_action_open_app))
        }

        OutlinedButton(
            onClick = onOpenShizukuWebsite,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.shizuku_action_download_info))
        }
    }
}

private data class WizardStep(
    val number: Int,
    val titleRes: Int,
    val descriptionRes: Int,
    val icon: ImageVector
)

@Composable
private fun ShizukuNineStepWizard() {
    val steps = listOf(
        WizardStep(1, R.string.shizuku_step_1_title, R.string.shizuku_step_1_desc, Icons.Rounded.Info),
        WizardStep(2, R.string.shizuku_step_2_title, R.string.shizuku_step_2_desc, Icons.Rounded.FolderOpen),
        WizardStep(3, R.string.shizuku_step_3_title, R.string.shizuku_step_3_desc, Icons.Rounded.Shield),
        WizardStep(4, R.string.shizuku_step_4_title, R.string.shizuku_step_4_desc, Icons.Rounded.TabletAndroid),
        WizardStep(5, R.string.shizuku_step_5_title, R.string.shizuku_step_5_desc, Icons.Rounded.DeveloperMode),
        WizardStep(6, R.string.shizuku_step_6_title, R.string.shizuku_step_6_desc, Icons.Rounded.Key),
        WizardStep(7, R.string.shizuku_step_7_title, R.string.shizuku_step_7_desc, Icons.Rounded.Wifi),
        WizardStep(8, R.string.shizuku_step_8_title, R.string.shizuku_step_8_desc, Icons.Rounded.VerifiedUser),
        WizardStep(9, R.string.shizuku_step_9_title, R.string.shizuku_step_9_desc, Icons.Rounded.PowerSettingsNew)
    )

    var expandedStep by rememberSaveable { mutableStateOf<Int?>(1) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.shizuku_wizard_title),
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = stringResource(R.string.shizuku_wizard_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        steps.forEach { step ->
            val isExpanded = expandedStep == step.number
            WizardStepCard(
                step = step,
                expanded = isExpanded,
                onToggle = {
                    expandedStep = if (isExpanded) null else step.number
                }
            )
        }
    }
}

@Composable
private fun WizardStepCard(
    step: WizardStep,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (expanded) {
                MaterialTheme.colorScheme.surfaceContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            if (expanded) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = step.number.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (expanded) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                }

                Icon(
                    imageVector = step.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.shizuku_step_number, step.number),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(step.titleRes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(step.descriptionRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
