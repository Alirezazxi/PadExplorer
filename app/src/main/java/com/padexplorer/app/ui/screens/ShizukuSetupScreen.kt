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
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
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
                        ShizukuNineStepWizard(isXiaomiFamily = isXiaomiFamily)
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
                    ShizukuNineStepWizard(isXiaomiFamily = isXiaomiFamily)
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

private data class BilingualStep(
    val number: Int,
    val icon: ImageVector,
    val titleFa: String,
    val descFa: String,
    val titleEn: String,
    val descEn: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShizukuNineStepWizard(isXiaomiFamily: Boolean) {
    var selectedXiaomi by rememberSaveable { mutableStateOf(isXiaomiFamily) }
    var isPersianGuide by rememberSaveable {
        mutableStateOf(Locale.getDefault().language.equals("fa", ignoreCase = true))
    }
    var expandedStep by rememberSaveable { mutableStateOf<Int?>(1) }

    val steps = if (selectedXiaomi) {
        listOf(
            BilingualStep(
                number = 1,
                icon = Icons.Rounded.Info,
                titleFa = "سرویس Shizuku چیست و چه کاری انجام می‌دهد؟",
                descFa = "Shizuku یک ابزار متن‌باز و ایمن است که به برنامه‌های مجاز مانند پد اکسپلورر اجازه می‌دهد بدون نیاز به روت، با سطح دسترسی ADB Shell (شناسهٔ UID 2000) به رابط‌های رسمی سیستم‌عامل اندروید متصل شوند. تمام عملیات کاملاً آفلاین و روی خود دستگاه انجام می‌شود.",
                titleEn = "What is Shizuku and how does it work?",
                descEn = "Shizuku is an open-source bridge that lets authorized apps like PadExplorer access official Android system APIs using ADB Shell privileges (UID 2000) without rooting. Everything runs locally and offline on your device."
            ),
            BilingualStep(
                number = 2,
                icon = Icons.Rounded.FolderOpen,
                titleFa = "چرا برای پوشه‌های Android/data و Android/obb به Shizuku نیاز داریم؟",
                descFa = "از اندروید ۱۱ به بعد، دسترسی مستقیم به پوشه‌های «Android/data» و «Android/obb» محدود شده و در اندروید ۱۴ و ۱۵+ این محدودیت سخت‌تر شده است. با فعال‌سازی Shizuku، می‌توانید محتوای این پوشه‌ها را با سرعت بالا مشاهده، کپی، جابه‌جا یا تحلیل کنید.",
                titleEn = "Why is Shizuku needed for Android/data and Android/obb?",
                descEn = "Since Android 11 (and even more strictly on Android 14–16), direct access to Android/data and Android/obb is blocked by Scoped Storage. Shizuku restores fast, reliable browsing, copying, and size analysis for these folders."
            ),
            BilingualStep(
                number = 3,
                icon = Icons.Rounded.Shield,
                titleFa = "نکتهٔ مهم: Shizuku روت نیست و گارانتی را باطل نمی‌کند",
                descFa = "راه‌اندازی Shizuku به هیچ وجه بوت‌لودر را باز نمی‌کند، فایل‌های سیستمی را تغییر نمی‌دهد و به امنیت دستگاه آسیبی نمی‌رساند. این روش صرفاً از قابلیت رسمی اشکال‌زدایی بی‌سیم اندروید (Wireless Debugging) استفاده می‌کند.",
                titleEn = "Important: Shizuku is NOT root",
                descEn = "Shizuku does not unlock the bootloader, modify system partitions, or void your warranty. It uses Android's built-in Wireless Debugging (ADB) feature."
            ),
            BilingualStep(
                number = 4,
                icon = Icons.Rounded.TabletAndroid,
                titleFa = "فعال‌سازی گزینه‌های برنامه‌نویس در شیائومی (HyperOS / MIUI)",
                descFa = "وارد «تنظیمات (Settings)» ← «دربارهٔ تبلت/گوشی (About tablet / phone)» شوید و روی «نسخهٔ سیستم‌عامل (OS version / MIUI version)» ۷ بار پشت سر هم ضربه بزنید تا پیام «شما اکنون برنامه‌نویس هستید» نمایش داده شود.",
                titleEn = "Enable Developer Options on Xiaomi (HyperOS / MIUI)",
                descEn = "Open Settings → About tablet/phone, then tap 'OS version' (or 'MIUI version') 7 times in a row until you see 'You are now a developer!'."
            ),
            BilingualStep(
                number = 5,
                icon = Icons.Rounded.DeveloperMode,
                titleFa = "روشن کردن اشکال‌زدایی بی‌سیم و تنظیمات امنیتی شیائومی",
                descFa = "به «تنظیمات» ← «تنظیمات بیشتر (Additional settings)» ← «گزینه‌های برنامه‌نویس (Developer options)» بروید و این ۳ گزینه را روشن کنید:\n۱. «اشکال‌زدایی USB» (USB debugging)\n۲. «اشکال‌زدایی بی‌سیم» (Wireless debugging) — دستگاه باید به Wi-Fi متصل باشد.\n۳. «اشکال‌زدایی USB (تنظیمات امنیتی)» یا «USB debugging (Security settings)» — در شیائومی فعال‌سازی این گزینه الزامی است و ممکن است نیاز به ورود به حساب شیائومی (Mi Account) داشته باشد.",
                titleEn = "Enable Wireless Debugging & Xiaomi Security Settings",
                descEn = "Go to Settings → Additional settings → Developer options and turn ON:\n1. USB debugging\n2. Wireless debugging (Wi-Fi must be connected)\n3. USB debugging (Security settings) — Mandatory on Xiaomi/HyperOS; you may need to sign in to your Mi Account."
            ),
            BilingualStep(
                number = 6,
                icon = Icons.Rounded.Key,
                titleFa = "جفت‌سازی (Pairing) برنامهٔ Shizuku با کد ۶ رقمی",
                descFa = "۱. برنامهٔ Shizuku را باز کنید و روی دکمهٔ «Pairing» بزنید (اعلان‌های Shizuku را مجاز کنید).\n۲. وارد «Developer options» ← «Wireless debugging» شوید و روی «Pair device with pairing code» بزنید.\n۳. کد ۶ رقمی نمایش‌داده‌شده را در اعلان Shizuku وارد و ارسال کنید تا جفت‌سازی با موفقیت انجام شود.",
                titleEn = "Pair Shizuku using the 6-digit Pairing Code",
                descEn = "1. Open Shizuku and tap 'Pairing' (allow notifications for Shizuku).\n2. Go to Developer options → Wireless debugging → tap 'Pair device with pairing code'.\n3. Enter the 6-digit code into the Shizuku notification prompt and submit."
            ),
            BilingualStep(
                number = 7,
                icon = Icons.Rounded.Wifi,
                titleFa = "شروع به کار سرویس Shizuku",
                descFa = "به صفحهٔ اصلی برنامهٔ Shizuku برگردید و در بخش «Start via Wireless debugging» دکمهٔ «Start» را بزنید. چند ثانیه صبر کنید تا وضعیت در بالای صفحه به «Shizuku is running» (با شناسهٔ UID 2000) تغییر کند.",
                titleEn = "Start the Shizuku Service",
                descEn = "Return to the Shizuku main screen and tap 'Start' under 'Start via Wireless debugging'. Wait a few seconds until the status shows 'Shizuku is running' (UID 2000)."
            ),
            BilingualStep(
                number = 8,
                icon = Icons.Rounded.VerifiedUser,
                titleFa = "اعطای مجوز به پد اکسپلورر و اتصال پل فایل‌ها",
                descFa = "به همین صفحه در پد اکسپلورر برگردید:\n۱. دکمهٔ «درخواست مجوز Shizuku» را بزنید و گزینهٔ «Allow all the time» را انتخاب کنید.\n۲. سپس دکمهٔ «اتصال مجدد سرویس» را بزنید تا وضعیت UserService به «متصل و آماده» تغییر یابد.",
                titleEn = "Authorize PadExplorer & Bind Service",
                descEn = "Return to this screen in PadExplorer:\n1. Tap 'Request Shizuku Permission' and choose 'Allow all the time'.\n2. Tap 'Reconnect Service' until UserService shows 'Bound & Ready'."
            ),
            BilingualStep(
                number = 9,
                icon = Icons.Rounded.PowerSettingsNew,
                titleFa = "راه‌اندازی مجدد پس از خاموش و روشن شدن دستگاه",
                descFa = "در اندروید، سرویس‌های ADB با ری‌استارت دستگاه متوقف می‌شوند. پس از هر بار ری‌استارت، فقط کافی است به Wi-Fi متصل باشید، «Wireless debugging» را روشن کنید و در برنامهٔ Shizuku دکمهٔ «Start» را بزنید (دیگر نیازی به Pairing مجدد نیست).",
                titleEn = "Restarting Shizuku After a Device Reboot",
                descEn = "Android stops ADB services on reboot. After restarting your device, simply connect to Wi-Fi, turn on Wireless debugging, and tap 'Start' in Shizuku (no re-pairing required)."
            )
        )
    } else {
        listOf(
            BilingualStep(
                number = 1,
                icon = Icons.Rounded.Info,
                titleFa = "سرویس Shizuku چیست و چه کاری انجام می‌دهد؟",
                descFa = "Shizuku یک ابزار متن‌باز و رسمی است که به پد اکسپلورر اجازه می‌دهد بدون روت، از طریق دسترسی ADB Shell (شناسهٔ UID 2000) به پوشه‌های محدودشدهٔ اندروید دسترسی پیدا کند. تمام مراحل کاملاً آفلاین و روی خود گوشی یا تبلت انجام می‌شود.",
                titleEn = "What is Shizuku and how does it work?",
                descEn = "Shizuku is an open-source bridge that allows PadExplorer to use ADB Shell privileges (UID 2000) without root access. All operations stay 100% offline on your phone or tablet."
            ),
            BilingualStep(
                number = 2,
                icon = Icons.Rounded.FolderOpen,
                titleFa = "چرا در سایر گوشی‌ها و تبلت‌ها هم به Shizuku نیاز داریم؟",
                descFa = "محدودیت پوشه‌های «Android/data» و «Android/obb» در تمام برندها (سامسونگ، گوگل پیکسل، لنوو، موتورولا، وان‌پلاس و...) از اندروید ۱۱ تا ۱۵+ اعمال می‌شود. Shizuku دسترسی سریع و کامل به این مسیرها را در همهٔ این دستگاه‌ها ممکن می‌کند.",
                titleEn = "Why is Shizuku needed on Samsung, Pixel, Lenovo & others?",
                descEn = "Scoped Storage restrictions on Android/data and Android/obb apply across all Android 11–16 devices (Samsung One UI, Google Pixel, Lenovo, Motorola, OnePlus). Shizuku restores full access across all of them."
            ),
            BilingualStep(
                number = 3,
                icon = Icons.Rounded.Shield,
                titleFa = "امنیت و حفظ گارانتی (بدون روت و بدون دستکاری سیستم)",
                descFa = "این روش هیچ تغییری در رام، بوت‌لودر یا Knox (در سامسونگ) ایجاد نمی‌کند و فقط از ابزار استاندارد «اشکال‌زدایی بی‌سیم» خود اندروید استفاده می‌کند.",
                titleEn = "Safe & Warranty-Friendly (No Root, No Knox Trip)",
                descEn = "This method does not unlock the bootloader, modify system partitions, or trip Samsung Knox. It strictly uses standard Android Wireless Debugging."
            ),
            BilingualStep(
                number = 4,
                icon = Icons.Rounded.TabletAndroid,
                titleFa = "فعال‌سازی گزینه‌های برنامه‌نویس (سامسونگ، پیکسل، لنوو و سایر برندها)",
                descFa = "به «تنظیمات (Settings)» ← «دربارهٔ تلفن/تبلت (About phone / tablet)» بروید.\n• در گوشی‌ها و تبلت‌های سامسونگ، ابتدا وارد «اطلاعات نرم‌افزار (Software information)» شوید.\n• سپس روی «شمارهٔ ساخت (Build number)» ۷ بار پشت سر هم ضربه بزنید و در صورت درخواست، رمز یا الگوی صفحه را وارد کنید.",
                titleEn = "Enable Developer Options (Samsung, Pixel, Lenovo & Others)",
                descEn = "Open Settings → About phone/tablet.\n• On Samsung One UI, tap 'Software information' first.\n• Tap 'Build number' 7 times consecutively and enter your PIN/pattern if prompted."
            ),
            BilingualStep(
                number = 5,
                icon = Icons.Rounded.DeveloperMode,
                titleFa = "فعال‌سازی اشکال‌زدایی بی‌سیم (Wireless debugging)",
                descFa = "به «تنظیمات» ← «سیستم (System)» ← «گزینه‌های برنامه‌نویس (Developer options)» بروید (در سامسونگ، «Developer options» در پایین‌ترین بخش تنظیمات قرار دارد).\n• به یک شبکهٔ Wi-Fi متصل شوید و گزینهٔ «اشکال‌زدایی بی‌سیم (Wireless debugging)» را روشن کنید.\n• نکته برای گوشی‌های Oppo / Realme / OnePlus: در انتهای این صفحه، گزینهٔ «Disable permission monitoring» را هم روشن کنید.",
                titleEn = "Enable Wireless Debugging",
                descEn = "Open Settings → System → Developer options (on Samsung, Developer options is at the bottom of Settings).\n• Connect to Wi-Fi and turn ON 'Wireless debugging'.\n• Tip for OnePlus / Oppo / Realme: also enable 'Disable permission monitoring' near the bottom of Developer options."
            ),
            BilingualStep(
                number = 6,
                icon = Icons.Rounded.Key,
                titleFa = "جفت‌سازی (Pairing) Shizuku با کد ۶ رقمی",
                descFa = "۱. برنامهٔ Shizuku را باز کرده و روی «Pairing» بزنید (مجوز اعلان را بدهید).\n۲. وارد «Wireless debugging» شوید و روی «Pair device with pairing code» بزنید.\n۳. نکتهٔ کاربردی: اگر اعلان کد ظاهر نشد، صفحه را به‌صورت دوقسمتی (Split Screen) باز کنید تا تنظیمات و Shizuku کنار هم باشند، سپس کد ۶ رقمی را وارد کنید.",
                titleEn = "Pair Shizuku with the 6-digit Code",
                descEn = "1. Open Shizuku and tap 'Pairing' (grant notification permission if asked).\n2. Open 'Wireless debugging' and tap 'Pair device with pairing code'.\n3. Tip: If the notification prompt doesn't appear, use Split Screen with Settings and Shizuku side by side, then enter the 6-digit code."
            ),
            BilingualStep(
                number = 7,
                icon = Icons.Rounded.Wifi,
                titleFa = "اجرای سرویس Shizuku",
                descFa = "به صفحهٔ اصلی Shizuku برگردید و در بخش «Start via Wireless debugging» دکمهٔ «Start» را بزنید. پس از چند ثانیه عبارت «Shizuku is running» با دسترسی UID 2000 نمایش داده می‌شود.",
                titleEn = "Start the Shizuku Service",
                descEn = "Go back to Shizuku's home screen and tap 'Start' under 'Start via Wireless debugging'. Wait a few seconds until 'Shizuku is running' (UID 2000) appears."
            ),
            BilingualStep(
                number = 8,
                icon = Icons.Rounded.VerifiedUser,
                titleFa = "اتصال پد اکسپلورر به Shizuku",
                descFa = "به همین صفحه در پد اکسپلورر برگردید:\n۱. روی «درخواست مجوز Shizuku» بزنید و گزینهٔ «Allow all the time» را انتخاب کنید.\n۲. دکمهٔ «اتصال مجدد سرویس» را بزنید تا اتصال UserService کامل شود.",
                titleEn = "Grant Permission & Connect PadExplorer",
                descEn = "Return to this screen in PadExplorer:\n1. Tap 'Request Shizuku Permission' and select 'Allow all the time'.\n2. Tap 'Reconnect Service' to bind the file service."
            ),
            BilingualStep(
                number = 9,
                icon = Icons.Rounded.PowerSettingsNew,
                titleFa = "شروع مجدد پس از ری‌استارت دستگاه",
                descFa = "پس از هر بار خاموش و روشن شدن گوشی یا تبلت، کافی است Wi-Fi متصل باشد، «Wireless debugging» را روشن کنید و در برنامهٔ Shizuku فقط دکمهٔ «Start» را بزنید.",
                titleEn = "Quick Resume After Device Reboot",
                descEn = "After rebooting your phone or tablet, simply ensure Wi-Fi is connected, turn on Wireless debugging, and tap 'Start' in Shizuku—no re-pairing needed."
            )
        )
    }

    val wizardDirection = if (isPersianGuide) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides wizardDirection) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (isPersianGuide) {
                    "راهنمای گام‌به‌گام راه‌اندازی Shizuku (۹ مرحله)"
                } else {
                    "Step-by-Step Shizuku Setup Guide (9 Steps)"
                },
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = if (isPersianGuide) {
                    "نوع دستگاه و زبان راهنما را انتخاب کنید و برای مشاهدهٔ جزئیات روی هر مرحله ضربه بزنید."
                } else {
                    "Select your device brand and guide language, then tap any step to expand details."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Device Brand & Language Selectors
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedXiaomi,
                    onClick = { selectedXiaomi = true },
                    label = {
                        Text(
                            if (isPersianGuide) "شیائومی (HyperOS / MIUI)"
                            else "Xiaomi (HyperOS / MIUI)"
                        )
                    }
                )
                FilterChip(
                    selected = !selectedXiaomi,
                    onClick = { selectedXiaomi = false },
                    label = {
                        Text(
                            if (isPersianGuide) "سایر دستگاه‌ها (سامسونگ، پیکسل...)"
                            else "Other Android (Samsung, Pixel...)"
                        )
                    }
                )
                FilterChip(
                    selected = isPersianGuide,
                    onClick = { isPersianGuide = true },
                    label = { Text("فارسی (RTL)") }
                )
                FilterChip(
                    selected = !isPersianGuide,
                    onClick = { isPersianGuide = false },
                    label = { Text("English (LTR)") }
                )
            }

            steps.forEach { step ->
                val isExpanded = expandedStep == step.number
                WizardStepCard(
                    step = step,
                    isPersian = isPersianGuide,
                    expanded = isExpanded,
                    onToggle = {
                        expandedStep = if (isExpanded) null else step.number
                    }
                )
            }
        }
    }
}

@Composable
private fun WizardStepCard(
    step: BilingualStep,
    isPersian: Boolean,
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
                        text = if (isPersian) "مرحله ${step.number}" else "Step ${step.number}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (isPersian) step.titleFa else step.titleEn,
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
                        text = if (isPersian) step.descFa else step.descEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
