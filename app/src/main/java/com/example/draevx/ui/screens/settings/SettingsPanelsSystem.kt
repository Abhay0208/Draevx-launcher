package com.example.draevx.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.core.database.isLocalAccount
import com.example.draevx.core.preferences.SettingsValidator
import com.example.draevx.core.storage.formatBytes
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.theme.LocalDraevxStyle

// =============================================================================
// 11. DOWNLOADS SETTINGS
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DownloadsSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val cfg by vm.advancedConfig.collectAsState()
    val settings by vm.settings.collectAsState()
    val tasks by vm.downloadTasks.collectAsState()

    val activeCount = tasks.count { it.status == "DOWNLOADING" || it.status == "QUEUED" }
    val pausedCount = tasks.count { it.status == "PAUSED" }
    val totalSpeed = tasks.filter { it.status == "DOWNLOADING" }.sumOf { it.speedBytesPerSec }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Download Engine Configuration",
                subtitle = "All Minecraft, Mod Loader, and Mod downloads are strictly restricted to official HTTPS hosts.",
                badge = if (totalSpeed > 0) "${formatBytes(totalSpeed)}/s" else "$activeCount Active",
                badgeColor = style.secondary
            ) {
                SettingChoiceRow(
                    title = "Official Download Source",
                    description = "DRAEVX exclusively downloads verified upstream packages from official Mojang, Modrinth, Fabric, Quilt, Forge & NeoForge servers.",
                    options = listOf("Official Mojang / Modrinth"),
                    selected = cfg.downloadSource,
                    onSelect = { src -> vm.updateAdvancedConfig { it.copy(downloadSource = src) } }
                )

                SettingSliderRow(
                    title = "Max Concurrent Downloads",
                    valueLabel = "${settings.maxConcurrentDownloads} parallel",
                    description = "Controls CentralDownloadManager concurrency semaphore.",
                    value = settings.maxConcurrentDownloads.toFloat(),
                    range = 1f..6f,
                    steps = 4,
                    onReset = { vm.updateLauncherSettings { it.copy(maxConcurrentDownloads = 3) } }
                ) { v -> vm.updateLauncherSettings { it.copy(maxConcurrentDownloads = v.toInt()) } }

                SettingSliderRow(
                    title = "Retry Count on Failure",
                    valueLabel = "${cfg.downloadRetryCount} retries",
                    description = "Automatic HTTP resume retry attempts when a stream drops.",
                    value = cfg.downloadRetryCount.toFloat(),
                    range = 0f..6f,
                    steps = 5
                ) { v -> vm.updateAdvancedConfig { it.copy(downloadRetryCount = v.toInt()) } }

                SettingSliderRow(
                    title = "Download Stream Timeout",
                    valueLabel = "${cfg.downloadTimeoutSec}s",
                    description = "Connection and read timeout window for large JAR/pack streams.",
                    value = cfg.downloadTimeoutSec.toFloat(),
                    range = 10f..90f
                ) { v -> vm.updateAdvancedConfig { it.copy(downloadTimeoutSec = v.toInt()) } }

                SettingToggleRow(
                    title = "Auto-retry failed downloads",
                    description = "Automatically retry partial range requests up to the retry count above.",
                    checked = cfg.autoRetryDownloads
                ) { v -> vm.updateAdvancedConfig { it.copy(autoRetryDownloads = v) } }

                SettingToggleRow(
                    title = "Verify downloaded files (SHA-1)",
                    description = "Cryptographically verify every downloaded JAR and library before installation.",
                    checked = settings.verifyShaDownloads
                ) { v -> vm.updateLauncherSettings { it.copy(verifyShaDownloads = v) } }

                SettingToggleRow(
                    title = "Wi-Fi Only Downloads",
                    description = "Block large downloads when running on metered mobile data.",
                    checked = settings.wifiOnlyDownloads
                ) { v -> vm.updateLauncherSettings { it.copy(wifiOnlyDownloads = v) } }

                SettingToggleRow(
                    title = "Download Notifications",
                    description = "Show status banners when queued downloads complete or fail.",
                    checked = cfg.downloadNotificationsEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(downloadNotificationsEnabled = v) } }
            }
        }

        item {
            SettingSectionCard(
                title = "Live Queue Control (${tasks.size} total • $pausedCount paused)",
                subtitle = "Pause, resume, or clear completed download history."
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { vm.downloadManager.pauseAllActive() }) {
                        Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pause All")
                    }
                    OutlinedButton(onClick = { vm.downloadManager.resumeAllPaused() }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Resume Paused")
                    }
                    OutlinedButton(onClick = { vm.downloadManager.clearHistory(); vm.showToast("Cleared completed downloads") }) {
                        Text("Clear Completed")
                    }
                    Button(
                        onClick = { vm.navigateTo("downloads") },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button)
                    ) { Text("Open Full Download Manager →") }
                }
            }
        }
    }
}

// =============================================================================
// 12. STORAGE SETTINGS (REAL DISK BREAKDOWN + SAFE CLEANUP + BACKUP/RESTORE)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StorageSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val storage by vm.storageSummary.collectAsState()
    val telemetry by vm.telemetry.snapshot.collectAsState()
    val instances by vm.instances.collectAsState()
    val selectedInst = instances.find { it.id == vm.settings.collectAsState().value.selectedInstanceId } ?: instances.firstOrNull()

    var confirmAction by remember { mutableStateOf<String?>(null) }

    val restoreBackupPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && selectedInst != null) {
            vm.restoreBackupFromUri(uri, selectedInst.id)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            val usedPct = if (telemetry.totalStorageBytes > 0L) {
                ((telemetry.totalStorageBytes - telemetry.freeStorageBytes).toFloat() / telemetry.totalStorageBytes).coerceIn(0f, 1f)
            } else 0f
            SettingSectionCard(
                title = "Storage Overview",
                subtitle = "DRAEVX Data: ${formatBytes(storage.totalLauncherBytes)} • Device Free Space: ${formatBytes(telemetry.freeStorageBytes)} / ${formatBytes(telemetry.totalStorageBytes)}",
                badge = formatBytes(storage.totalLauncherBytes),
                badgeColor = style.primary
            ) {
                LinearProgressIndicator(
                    progress = { usedPct },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                    color = if (usedPct > 0.90f) Color(0xFFFB7185) else style.secondary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { vm.refreshStorage(); vm.telemetry.refresh() }) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Recalculate")
                    }
                    OutlinedButton(onClick = { confirmAction = "cache" }) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear Cache")
                    }
                    OutlinedButton(onClick = { confirmAction = "temp" }) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clean Temp & Thumbnails")
                    }
                    Button(
                        onClick = { vm.navigateTo("downloads") },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button)
                    ) { Text("Open Storage Manager →") }
                }
            }
        }

        item {
            SettingSectionCard(
                title = "Directories & Storage Breakdown",
                subtitle = "Minecraft versions, libraries, instances, shaders, resource packs, backups & cache."
            ) {
                storage.categories.forEach { cat ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(style.cardBase.copy(alpha = 0.5f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(cat.label, style = MaterialTheme.typography.bodyMedium, color = style.text)
                            Text("${cat.fileCount} files • ${cat.path}", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                        }
                        StatusPill(formatBytes(cat.bytes), style.secondary)
                    }
                }
            }
        }

        item {
            SettingSectionCard(
                title = "Backup, Restore & Export Data",
                subtitle = "Safely archive worlds, mods, and settings without risking data loss."
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (selectedInst != null) {
                        Button(
                            onClick = { vm.backupInstance(selectedInst) },
                            colors = ButtonDefaults.buttonColors(containerColor = style.button)
                        ) { Text("Backup '${selectedInst.name}' (.zip)") }
                        OutlinedButton(onClick = { restoreBackupPicker.launch(arrayOf("application/zip", "application/octet-stream")) }) {
                            Text("Restore Backup into '${selectedInst.name}'")
                        }
                    }
                    OutlinedButton(onClick = { vm.exportFullConfigBackupToStorage() }) {
                        Text("Export Settings Backup to Backups/")
                    }
                }
            }
        }
    }

    confirmAction?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(if (action == "cache") "Clear Launcher Cache?" else "Clean Temp Files & Thumbnails?") },
            text = {
                Text("This safely removes temporary cache files and partial downloads. Your Minecraft worlds, instances, mods, and saves are never deleted.")
            },
            confirmButton = {
                Button(onClick = {
                    if (action == "cache") vm.clearLauncherCache() else vm.cleanTempFiles()
                    confirmAction = null
                }) { Text("Clean Now") }
            },
            dismissButton = { TextButton(onClick = { confirmAction = null }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// 13. NETWORK SETTINGS (LIVE HTTPS PROBES + PROXY + TLS VALIDATION)
// =============================================================================

@Composable
internal fun NetworkSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val cfg by vm.advancedConfig.collectAsState()
    val telemetry by vm.telemetry.snapshot.collectAsState()
    val probes by vm.networkProbes.collectAsState()
    val isTesting by vm.isTestingNetwork.collectAsState()

    var proxyHost by remember(cfg.proxyHost) { mutableStateOf(cfg.proxyHost) }
    var proxyPort by remember(cfg.proxyPort) { mutableStateOf(cfg.proxyPort.toString()) }
    val proxyError = remember(cfg.proxyEnabled, proxyHost, proxyPort) {
        SettingsValidator.validateProxy(cfg.proxyEnabled, proxyHost, proxyPort.toIntOrNull() ?: -1)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Connection Status & Live Server Diagnostics",
                subtitle = "Tests real HTTPS reachability, HTTP status, round-trip latency, and TLS cipher suites against official servers.",
                badge = if (telemetry.isOnline) "ONLINE" else "OFFLINE",
                badgeColor = if (telemetry.isOnline) Color(0xFF34D399) else Color(0xFFFB7185)
            ) {
                Button(
                    onClick = { vm.runNetworkDiagnostics() },
                    enabled = !isTesting,
                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                    modifier = Modifier.testTag("network_run_diagnostics_btn")
                ) {
                    Icon(Icons.Default.WifiFind, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isTesting) "Testing Official Endpoints…" else "Run Connection Test")
                }

                probes.forEach { probe ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(style.cardBase.copy(alpha = 0.5f))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(probe.name, style = MaterialTheme.typography.bodyMedium, color = style.text)
                            Text(
                                if (probe.reachable) "${probe.latencyMs} ms • HTTP ${probe.httpCode} • ${probe.tlsInfo}"
                                else "Failed: ${probe.error ?: "Unreachable"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (probe.reachable) style.secondary else Color(0xFFFB7185)
                            )
                        }
                        StatusPill(
                            if (probe.reachable) "OK" else "FAIL",
                            if (probe.reachable) Color(0xFF34D399) else Color(0xFFFB7185)
                        )
                    }
                }
            }
        }

        item {
            SettingSectionCard(title = "HTTP Client, Timeout & TLS Security") {
                SettingSliderRow(
                    title = "Network Timeout",
                    valueLabel = "${cfg.networkTimeoutSec}s",
                    description = "Applied immediately to OkHttp connect/write/read timeouts.",
                    value = cfg.networkTimeoutSec.toFloat(),
                    range = 5f..90f
                ) { v -> vm.updateAdvancedConfig { it.copy(networkTimeoutSec = v.toInt()) } }

                SettingSliderRow(
                    title = "API Retry Count",
                    valueLabel = "${cfg.networkRetryCount} retries",
                    description = "Retries for transient manifest and API failures.",
                    value = cfg.networkRetryCount.toFloat(),
                    range = 0f..5f,
                    steps = 4
                ) { v -> vm.updateAdvancedConfig { it.copy(networkRetryCount = v.toInt()) } }

                SettingToggleRow(
                    title = "HTTP Keep-Alive",
                    description = "Reuse persistent HTTPS connections for faster library batch downloads.",
                    checked = cfg.httpKeepAlive
                ) { v -> vm.updateAdvancedConfig { it.copy(httpKeepAlive = v) } }

                SettingToggleRow(
                    title = "Enforce TLS Certificate Validation",
                    description = "Always validate server X.509 certificates against Android system trust store (recommended & locked on for security).",
                    checked = true,
                    enabled = false
                ) {}
            }
        }

        item {
            SettingSectionCard(
                title = "Proxy Configuration",
                subtitle = "Route launcher HTTPS requests through a custom HTTP or SOCKS proxy."
            ) {
                SettingToggleRow(
                    title = "Enable Custom Proxy",
                    description = "Apply proxy settings to Mojang, Modrinth, and Mod Loader HTTP clients.",
                    checked = cfg.proxyEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(proxyEnabled = v) } }

                if (cfg.proxyEnabled) {
                    SettingChoiceRow(
                        title = "Proxy Protocol",
                        description = "Standard HTTP CONNECT or SOCKS5 proxy.",
                        options = listOf("HTTP", "SOCKS"),
                        selected = cfg.proxyType,
                        onSelect = { t -> vm.updateAdvancedConfig { it.copy(proxyType = t) } }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = proxyHost,
                            onValueChange = { proxyHost = it },
                            label = { Text("Proxy Host / IP") },
                            singleLine = true,
                            isError = proxyError != null,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = proxyPort,
                            onValueChange = { proxyPort = it.filter(Char::isDigit).take(5) },
                            label = { Text("Port") },
                            singleLine = true,
                            isError = proxyError != null,
                            modifier = Modifier.weight(0.6f)
                        )
                        Button(onClick = {
                            val portInt = proxyPort.toIntOrNull() ?: 8080
                            val err = SettingsValidator.validateProxy(true, proxyHost, portInt)
                            if (err == null) {
                                vm.updateAdvancedConfig { it.copy(proxyHost = proxyHost.trim(), proxyPort = portInt) }
                                vm.showToast("Applied ${cfg.proxyType} proxy ${proxyHost.trim()}:$portInt")
                            } else {
                                vm.showToast(err)
                            }
                        }) { Text("Save") }
                    }
                    proxyError?.let { SettingWarningBanner(it, isError = true) }
                }
            }
        }
    }
}

// =============================================================================
// 14. ACCOUNTS SETTINGS (LOCAL OFFLINE + MICROSOFT OAUTH + KEYSTORE VAULT)
// =============================================================================

@Composable
internal fun AccountsSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val accounts by vm.microsoftAccounts.collectAsState()
    val deviceCode by vm.deviceCodeState.collectAsState()
    val authStatus by vm.authStatusMessage.collectAsState()

    var localUsername by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Local Offline Account (No Authentication Required)",
                subtitle = "Create a local player profile to launch & play Minecraft immediately without Microsoft sign-in.",
                badge = "NO LOGIN",
                badgeColor = Color(0xFF34D399)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = localUsername,
                        onValueChange = { localUsername = it; localError = null },
                        label = { Text("Minecraft Username (3–16 chars)") },
                        placeholder = { Text("e.g. Kirito, Yuki_01, Steve") },
                        singleLine = true,
                        isError = localError != null,
                        modifier = Modifier.weight(1f).testTag("settings_local_username_input")
                    )
                    Button(
                        onClick = {
                            vm.createLocalAccount(localUsername) { err ->
                                if (err == null) {
                                    localUsername = ""
                                    localError = null
                                } else {
                                    localError = err
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button),
                        modifier = Modifier.testTag("settings_create_local_account_btn")
                    ) { Text("Add Local") }
                }
                localError?.let { SettingWarningBanner(it, isError = true) }
            }
        }

        item {
            SettingSectionCard(
                title = "Saved Profiles (${accounts.size})",
                subtitle = "Switch active player or remove accounts cleanly."
            ) {
                if (accounts.isEmpty()) {
                    Text("No accounts configured yet. Add a Local Offline Account above or sign in with Microsoft below.", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                } else {
                    accounts.forEach { acct ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (acct.isActive) style.primary.copy(alpha = 0.16f) else style.cardBase.copy(alpha = 0.55f))
                                .border(1.dp, if (acct.isActive) style.primary else style.subtleStrokeColor, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(acct.username, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = style.text)
                                    StatusPill(
                                        if (acct.isLocalAccount) "LOCAL OFFLINE" else "MICROSOFT",
                                        if (acct.isLocalAccount) Color(0xFF34D399) else style.secondary
                                    )
                                    if (acct.isActive) StatusPill("ACTIVE", style.primary)
                                }
                                Text("UUID: ${acct.mcUuid}", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!acct.isActive) {
                                    Button(
                                        onClick = { vm.switchActiveAccount(acct) },
                                        colors = ButtonDefaults.buttonColors(containerColor = style.button)
                                    ) { Text("Use") }
                                }
                                OutlinedButton(onClick = { vm.signOutAccount(acct) }) { Text("Sign Out") }
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingSectionCard(
                title = "Microsoft OAuth 2.0 (Online Mode)",
                subtitle = "Tokens are encrypted with Android Keystore AES-256-GCM and never written to plain-text settings files.",
                badge = if (vm.tokenVault.isKeyStoreAvailable()) "KEYSTORE AES-256" else "VAULT UNAVAILABLE",
                badgeColor = style.secondary
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { vm.startMicrosoftSignIn() }) {
                        Text("Sign In with Microsoft (Device Code)")
                    }
                    StatusPill(
                        if (vm.msAuthClient.isClientIdConfigured()) "CLIENT ID READY" else "CLIENT ID OPTIONAL",
                        if (vm.msAuthClient.isClientIdConfigured()) Color(0xFF34D399) else style.mutedText
                    )
                }
                authStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = style.secondary)
                }
                deviceCode?.let { dc ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(style.primary.copy(alpha = 0.16f))
                            .border(1.dp, style.primary, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("CODE: ${dc.userCode}", style = MaterialTheme.typography.headlineSmall, color = style.text)
                        Text("Open ${dc.verificationUri} and enter this code, then verify below.", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(dc.verificationUri))) }
                            }) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Open Microsoft Link")
                            }
                            Button(onClick = { vm.completeMicrosoftSignIn() }) { Text("Verify Sign-In") }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// 15. MOD LOADERS SETTINGS (VANILLA, FABRIC, FORGE, NEOFORGE, QUILT)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModLoadersSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val cfg by vm.advancedConfig.collectAsState()
    val compatMap by vm.loaderCompatibility.collectAsState()
    val instances by vm.instances.collectAsState()
    val activeInst = instances.find { it.id == vm.settings.collectAsState().value.selectedInstanceId } ?: instances.firstOrNull()
    val targetMc = activeInst?.mcVersion ?: cfg.defaultMcVersion

    LaunchedEffect(targetMc) {
        if (compatMap.isEmpty() && cfg.loaderAutoFetchMetadata) {
            vm.refreshLoaderCompatibility(targetMc)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Default Mod Loader & Metadata Policy",
                subtitle = "Live compatibility evaluated for Minecraft $targetMc via official Fabric, Quilt, Forge & NeoForge APIs."
            ) {
                SettingChoiceRow(
                    title = "Default Mod Loader for New Instances",
                    description = "Used when creating a new instance.",
                    options = listOf("Vanilla", "Fabric", "Forge", "NeoForge", "Quilt"),
                    selected = cfg.defaultModLoader,
                    onSelect = { l -> vm.updateAdvancedConfig { it.copy(defaultModLoader = l) } }
                )

                SettingToggleRow(
                    title = "Auto-fetch Official Loader Metadata",
                    description = "Query official loader Maven & Meta APIs for live compatible versions.",
                    checked = cfg.loaderAutoFetchMetadata
                ) { v -> vm.updateAdvancedConfig { it.copy(loaderAutoFetchMetadata = v) } }

                SettingToggleRow(
                    title = "Verify Loader Artifact Checksums",
                    description = "Require SHA-1 integrity checks on official loader libraries and installers.",
                    checked = cfg.loaderVerifyChecksums
                ) { v -> vm.updateAdvancedConfig { it.copy(loaderVerifyChecksums = v) } }

                OutlinedButton(onClick = { vm.refreshLoaderCompatibility(targetMc); vm.showToast("Refreshing loader metadata for MC $targetMc") }) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Refresh Compatibility for MC $targetMc")
                }
            }
        }

        // Separate Dedicated Cards for Vanilla, Fabric, Forge, NeoForge, Quilt
        val loaderSpecs = listOf(
            Triple("Vanilla", "Official Mojang Minecraft client with zero mod loader overhead.", "Built-in"),
            Triple("Fabric", "Lightweight modern mod loader — best for Sodium, Lithium & FPS Boost.", cfg.preferredFabricVersion),
            Triple("Forge", "Classic mod loader supporting extensive 1.12.2–1.20.4 & 1.21 modpacks.", cfg.preferredForgeVersion),
            Triple("NeoForge", "Modern Forge successor for Minecraft 1.20.2+ and 1.21.x mod ecosystems.", cfg.preferredNeoForgeVersion),
            Triple("Quilt", "Community-driven Fabric-compatible loader with extended APIs.", cfg.preferredQuiltVersion)
        )

        loaderSpecs.forEach { (loaderName, desc, preferred) ->
            item(key = "loader_card_$loaderName") {
                val state = compatMap[loaderName]
                val statusLabel = when {
                    loaderName == "Vanilla" -> "ALWAYS READY"
                    state == null -> "NOT CHECKED"
                    state.isLoading -> "CHECKING…"
                    state.isCompatible -> "${state.versions.size} VERSIONS"
                    else -> "NO BUILD FOR $targetMc"
                }
                val statusColor = when {
                    loaderName == "Vanilla" || state?.isCompatible == true -> Color(0xFF34D399)
                    state?.isLoading == true -> style.secondary
                    else -> Color(0xFFFBBF24)
                }
                SettingSectionCard(
                    title = "$loaderName Loader",
                    subtitle = desc,
                    badge = statusLabel,
                    badgeColor = statusColor
                ) {
                    Text(
                        "Preferred Channel: $preferred • Active Instances using $loaderName: ${instances.count { it.loaderType.equals(loaderName, true) }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.mutedText
                    )
                    if (state != null && state.versions.isNotEmpty() && loaderName != "Vanilla") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.versions.take(6).forEach { ver ->
                                FilterChip(
                                    selected = preferred == ver,
                                    onClick = {
                                        vm.updateAdvancedConfig { c ->
                                            when (loaderName) {
                                                "Fabric" -> c.copy(preferredFabricVersion = ver)
                                                "Forge" -> c.copy(preferredForgeVersion = ver)
                                                "NeoForge" -> c.copy(preferredNeoForgeVersion = ver)
                                                "Quilt" -> c.copy(preferredQuiltVersion = ver)
                                                else -> c
                                            }
                                        }
                                    },
                                    label = { Text(ver, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    } else if (state != null && !state.isLoading && !state.isCompatible) {
                        Text(state.statusText, style = MaterialTheme.typography.labelSmall, color = Color(0xFFFBBF24))
                    }
                }
            }
        }
    }
}
