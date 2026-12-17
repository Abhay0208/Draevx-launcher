package com.example.draevx.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.core.preferences.SettingsValidator
import com.example.draevx.engine.minecraft.RendererCapabilityEngine
import com.example.draevx.ui.components.MinecraftBlockEmblem
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.theme.LocalDraevxStyle

// =============================================================================
// 16. ADVANCED SETTINGS
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdvancedSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val cfg by vm.advancedConfig.collectAsState()
    val settings by vm.settings.collectAsState()
    val telemetry by vm.telemetry.snapshot.collectAsState()

    var envInput by remember(cfg.customEnvVariables) { mutableStateOf(cfg.customEnvVariables) }
    var extraArgsInput by remember(cfg.extraLaunchArgs) { mutableStateOf(cfg.extraLaunchArgs) }
    val envIssues = remember(envInput) { SettingsValidator.validateEnvVars(envInput) }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                vm.importSettingsJson(raw)
            }.onFailure { vm.showToast("Restore failed: ${it.message}") }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Environment Variables & Launch Arguments",
                subtitle = "Global defaults passed to Minecraft Java processes. Per-instance env vars override matching keys."
            ) {
                OutlinedTextField(
                    value = envInput,
                    onValueChange = { envInput = it },
                    label = { Text("Global Environment Variables (KEY=VALUE per line)") },
                    placeholder = { Text("MESA_GL_VERSION_OVERRIDE=4.6\nLIBGL_BATCH=1") },
                    minLines = 3,
                    maxLines = 5,
                    isError = envIssues.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                )
                envIssues.forEach { issue -> SettingWarningBanner(issue, isError = true) }

                OutlinedTextField(
                    value = extraArgsInput,
                    onValueChange = { extraArgsInput = it },
                    label = { Text("Extra Minecraft Launch Flags (e.g. --demo --quickPlaySingleplayer)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (envIssues.isEmpty()) {
                                vm.updateAdvancedConfig {
                                    it.copy(customEnvVariables = envInput.trim(), extraLaunchArgs = extraArgsInput.trim())
                                }
                                vm.showToast("Saved environment & launch arguments")
                            } else {
                                vm.showToast("Fix environment variable formatting errors first")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button)
                    ) { Text("Save Environment & Args") }
                }
            }
        }

        item {
            SettingSectionCard(title = "Diagnostics, Experimental Pipelines & Integrity") {
                SettingToggleRow(
                    title = "Debug Mode",
                    description = "Enable extended internal diagnostics across Mojang, Modrinth & Launch pipelines.",
                    checked = cfg.debugModeEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(debugModeEnabled = v) } }

                SettingToggleRow(
                    title = "Verbose Logging",
                    description = "Record DEBUG-level log events (tokens and secrets remain redacted).",
                    checked = cfg.verboseLoggingEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(verboseLoggingEnabled = v) } }

                SettingToggleRow(
                    title = "Crash Report Generation",
                    description = "Save sanitized crash reports into logs/crashes/ when a launch exits abnormally.",
                    checked = cfg.crashReportGenerationEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(crashReportGenerationEnabled = v) } }

                SettingToggleRow(
                    title = "Experimental Features (Zink / Vulkan / SurfaceView)",
                    description = "Expose experimental GPU renderers and alternate presentation surfaces.",
                    checked = cfg.experimentalFeaturesEnabled || settings.experimentalZinkVulkan
                ) { v ->
                    vm.updateAdvancedConfig { it.copy(experimentalFeaturesEnabled = v) }
                    vm.updateLauncherSettings { it.copy(experimentalZinkVulkan = v) }
                }

                SettingToggleRow(
                    title = "Verify Assets & JAR Integrity on Launch",
                    description = "Check SHA-1 checksums before launching Minecraft.",
                    checked = cfg.verifyAssetsOnLaunch
                ) { v -> vm.updateAdvancedConfig { it.copy(verifyAssetsOnLaunch = v) } }
            }
        }

        item {
            SettingSectionCard(
                title = "Native Library & Configuration Backup",
                subtitle = "Native ABI: ${telemetry.primaryAbi} • Supported: ${telemetry.supportedAbis.joinToString(", ")}"
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { vm.exportFullConfigBackupToStorage() }) {
                        Text("Backup Configuration Now")
                    }
                    OutlinedButton(onClick = { showRestoreConfirm = true }) {
                        Text("Restore Configuration from File")
                    }
                }
            }
        }
    }

    if (showRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirm = false },
            title = { Text("Restore Settings from JSON?") },
            text = { Text("Importing a settings backup replaces your global DRAEVX configuration while keeping your instances, worlds, mods, and accounts untouched.") },
            confirmButton = {
                Button(onClick = {
                    showRestoreConfirm = false
                    importJsonLauncher.launch(arrayOf("application/json", "text/*"))
                }) { Text("Choose JSON File") }
            },
            dismissButton = { TextButton(onClick = { showRestoreConfirm = false }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// 17. DEVELOPER SETTINGS (LOGS, CRASHES, JAVA/GPU/NETWORK DIAGNOSTICS)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeveloperSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val cfg by vm.advancedConfig.collectAsState()
    val logs by vm.logger.logs.collectAsState()
    val launchSession by vm.launchEngine.session.collectAsState()
    val telemetry by vm.telemetry.snapshot.collectAsState()
    val runtimes by vm.javaRuntimes.collectAsState()
    val probes by vm.networkProbes.collectAsState()

    var activeTab by remember { mutableIntStateOf(0) } // 0=App Logs, 1=MC Logs, 2=Crashes, 3=Hardware/Java/Net
    var showExportDialog by remember { mutableStateOf(false) }

    val exportReportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(vm.exportSanitizedDebugReport().toByteArray(Charsets.UTF_8))
                }
                vm.showToast("Exported sanitized debug report")
            }.onFailure { vm.showToast("Export failed: ${it.message}") }
        }
    }

    val crashFiles = remember(logs.size) { vm.logger.listCrashReports() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Developer Console & Telemetry",
                subtitle = "All exported logs and crash reports are automatically scrubbed of tokens and credentials."
            ) {
                SettingToggleRow(
                    title = "Verbose Developer Logging",
                    description = "Capture fine-grained DEBUG logs in memory and draevx_latest.log.",
                    checked = cfg.verboseLoggingEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(verboseLoggingEnabled = v) } }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(selected = activeTab == 0, onClick = { activeTab = 0 }, label = { Text("App Logs (${logs.size})") })
                    FilterChip(selected = activeTab == 1, onClick = { activeTab = 1 }, label = { Text("Minecraft Logs (${launchSession.logs.size})") })
                    FilterChip(selected = activeTab == 2, onClick = { activeTab = 2 }, label = { Text("Crash Reports (${crashFiles.size})") })
                    FilterChip(selected = activeTab == 3, onClick = { activeTab = 3 }, label = { Text("Java / GPU / Net") })
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        val info = buildString {
                            appendLine("Device: ${telemetry.deviceModel}")
                            appendLine("OS: ${telemetry.androidVersion}")
                            appendLine("ABIs: ${telemetry.supportedAbis.joinToString(", ")}")
                            appendLine("RAM: ${telemetry.availableRamMb} / ${telemetry.totalRamMb} MB (Safe Max: ${SettingsValidator.computeSafeMaxRamMb(telemetry.totalRamMb)} MB)")
                            appendLine("GPU: GLES ${telemetry.openGlEsVersion} | Vulkan=${telemetry.vulkanSupported}")
                        }
                        copyTextToClipboard(context, "DRAEVX System Info", info)
                        vm.showToast("Copied system info to clipboard")
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy System Info")
                    }
                    Button(
                        onClick = { showExportDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button)
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export Debug Report")
                    }
                    OutlinedButton(onClick = { vm.logger.clear(); vm.showToast("Cleared launcher logs & crash files") }) {
                        Text("Clear Logs")
                    }
                }
            }
        }

        item {
            SettingSectionCard(
                title = when (activeTab) {
                    0 -> "Application Logs (Latest 40)"
                    1 -> "Minecraft Session Output"
                    2 -> "Stored Crash Reports"
                    else -> "Java, Graphics & Network Diagnostics"
                }
            ) {
                when (activeTab) {
                    0 -> {
                        val recent = logs.takeLast(40).reversed()
                        if (recent.isEmpty()) {
                            Text("No log entries recorded yet.", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(style.background.copy(alpha = 0.75f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                recent.forEach { entry ->
                                    Text(
                                        "[${entry.timestamp}][${entry.level}][${entry.tag}] ${entry.message}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = when (entry.level) {
                                            "ERROR" -> Color(0xFFFB7185)
                                            "WARN" -> Color(0xFFFBBF24)
                                            else -> style.mutedText
                                        }
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        if (launchSession.logs.isEmpty()) {
                            Text("Launch a Minecraft instance to view real-time process logs here.", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(style.background.copy(alpha = 0.75f))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                launchSession.logs.takeLast(50).forEach { line ->
                                    Text(
                                        line,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = if (line.contains("[ERROR]") || line.contains("[CRASH]")) Color(0xFFFB7185) else style.mutedText
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        if (crashFiles.isEmpty()) {
                            Text("No crash reports captured. Abnormal game exits are logged here when Crash Report Generation is enabled.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF34D399))
                        } else {
                            crashFiles.take(10).forEach { file ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(style.cardBase.copy(alpha = 0.5f))
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(file.name, style = MaterialTheme.typography.bodySmall, color = style.text)
                                        Text("${file.length()} bytes", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                                    }
                                    OutlinedButton(onClick = {
                                        copyTextToClipboard(context, file.name, file.readText())
                                        vm.showToast("Copied ${file.name}")
                                    }) { Text("Copy") }
                                }
                            }
                        }
                    }

                    else -> {
                        val renderers = RendererCapabilityEngine.evaluateForTelemetry(telemetry, cfg.experimentalFeaturesEnabled)
                        Text("Java Runtimes Registered: ${runtimes.size} (Executable on disk: ${runtimes.count { it.binaryExists }})", style = MaterialTheme.typography.bodySmall, color = style.text)
                        Text("OpenGL ES: ${telemetry.openGlEsVersion} • Hardware Vulkan: ${telemetry.vulkanSupported} • Thermal: ${telemetry.thermalStatusLabel}", style = MaterialTheme.typography.bodySmall, color = style.text)
                        Text("Supported Renderers: ${renderers.filter { it.supportedOnDevice }.joinToString { it.id }}", style = MaterialTheme.typography.bodySmall, color = style.secondary)
                        Text("Network Probes Cached: ${probes.count { it.reachable }}/${probes.size} reachable", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                    }
                }
            }
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Export Sanitized Debug Report?") },
            text = { Text("Includes device model, Android API, ABI, memory/graphics telemetry, and recent logs. All access tokens, passwords, and secrets are automatically redacted.") },
            confirmButton = {
                Button(onClick = {
                    showExportDialog = false
                    exportReportLauncher.launch("draevx_debug_report.txt")
                }) { Text("Save Report File") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExportDialog = false
                    copyTextToClipboard(context, "DRAEVX Debug Report", vm.exportSanitizedDebugReport())
                    vm.showToast("Copied sanitized debug report to clipboard")
                }) { Text("Copy Instead") }
            }
        )
    }
}

// =============================================================================
// 18. PRIVACY & SECURITY SETTINGS
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PrivacySecuritySettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val cfg by vm.advancedConfig.collectAsState()
    var confirmClearAccounts by remember { mutableStateOf(false) }
    var confirmClearMeta by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Security Architecture & Token Protection",
                subtitle = "Zero plain-text credentials, strict HTTPS official domain allowlist, and Android Keystore encryption.",
                badge = if (vm.tokenVault.isKeyStoreAvailable()) "KEYSTORE AES-256" else "CHECK VAULT",
                badgeColor = Color(0xFF34D399)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF34D399).copy(alpha = 0.12f))
                        .border(1.dp, Color(0xFF34D399).copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF34D399))
                    Text(
                        "Microsoft OAuth tokens are encrypted using hardware-backed Android Keystore (AES-256-GCM) and never written into settings JSON exports, crash reports, or logs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.text
                    )
                }

                SettingToggleRow(
                    title = "Enforce TLS Certificate Validation",
                    description = "Mandatory system certificate chain verification on all Mojang, Modrinth & Microsoft HTTPS calls.",
                    checked = true,
                    enabled = false
                ) {}

                SettingToggleRow(
                    title = "Secure Update & Package Verification",
                    description = "Enforce SHA-1 checksums and official upstream domain allowlisting on every download.",
                    checked = cfg.secureUpdateVerification
                ) { v -> vm.updateAdvancedConfig { it.copy(secureUpdateVerification = v) } }

                SettingToggleRow(
                    title = "Anonymous Diagnostic Telemetry (Opt-In)",
                    description = "Off by default. DRAEVX collects zero background analytics or tracking without explicit opt-in.",
                    checked = cfg.telemetryOptIn
                ) { v -> vm.updateAdvancedConfig { it.copy(telemetryOptIn = v) } }
            }
        }

        item {
            SettingSectionCard(
                title = "Permission Summary (Least-Privilege Android)",
                subtitle = "DRAEVX uses Android's zero-permission Photo Picker & Storage Access Framework."
            ) {
                Text("• INTERNET & ACCESS_NETWORK_STATE — Official Mojang, Modrinth, Fabric, Forge & Microsoft APIs.", style = MaterialTheme.typography.bodySmall, color = style.text)
                Text("• Photo Picker (PickVisualMedia) — Zero storage permissions required for custom wallpapers & icons.", style = MaterialTheme.typography.bodySmall, color = style.text)
                Text("• Storage Access Framework (SAF) — Zero broad storage permissions required for JSON/ZIP import & export.", style = MaterialTheme.typography.bodySmall, color = style.text)
                Text("• App-Private Sandboxed Storage — Instances, worlds, and encrypted token vault stay isolated to DRAEVX.", style = MaterialTheme.typography.bodySmall, color = style.text)
            }
        }

        item {
            SettingSectionCard(
                title = "Sensitive Data Controls",
                subtitle = "Requires confirmation before clearing saved credentials or metadata."
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { confirmClearMeta = true }) {
                        Text("Clear Cached Metadata")
                    }
                    Button(
                        onClick = { confirmClearAccounts = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48))
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear All Account Data")
                    }
                }
            }
        }
    }

    if (confirmClearMeta) {
        AlertDialog(
            onDismissRequest = { confirmClearMeta = false },
            title = { Text("Clear Cached Metadata?") },
            text = { Text("Removes cached thumbnails, HTTP cache, and finished download history. Instances and worlds are unaffected.") },
            confirmButton = {
                Button(onClick = { confirmClearMeta = false; vm.clearCachedMetadata() }) { Text("Clear Metadata") }
            },
            dismissButton = { TextButton(onClick = { confirmClearMeta = false }) { Text("Cancel") } }
        )
    }

    if (confirmClearAccounts) {
        AlertDialog(
            onDismissRequest = { confirmClearAccounts = false },
            title = { Text("Erase All Account Data?") },
            text = { Text("Removes all saved Local Offline and Microsoft accounts and deletes encrypted OAuth tokens from Android Keystore. You can add or sign in again anytime.") },
            confirmButton = {
                Button(
                    onClick = { confirmClearAccounts = false; vm.clearAllAccountData() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48))
                ) { Text("Erase Account Data") }
            },
            dismissButton = { TextButton(onClick = { confirmClearAccounts = false }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// 19. ABOUT DRAEVX
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AboutDraevxPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val telemetry by vm.telemetry.snapshot.collectAsState()
    val runtimes by vm.javaRuntimes.collectAsState()
    val updateStatus by vm.updateCheckStatus.collectAsState()
    var showLicensesDialog by remember { mutableStateOf(false) }

    val defaultRt = runtimes.find { it.isDefault } ?: runtimes.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "DRAEVX Launcher",
                subtitle = "Anime-Inspired Minecraft: Java Edition Launcher for Android Landscape Devices",
                badge = "v1.0.0 (Build 1)",
                badgeColor = style.primary
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(style.cardBase)
                            .border(1.5.dp, style.primary.copy(alpha = 0.65f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        MinecraftBlockEmblem(size = 34.dp)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "DRAEVX — Minecraft Java Edition Launcher",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                            color = style.text
                        )
                        Text("Android: ${telemetry.androidVersion} • Device: ${telemetry.deviceModel}", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                        Text("CPU Architecture: ${telemetry.supportedAbis.joinToString(", ")} (${telemetry.cpuCores} cores)", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                        Text("Active Java Runtime: ${defaultRt?.name ?: "OpenJDK Mobile"} (Java ${defaultRt?.majorVersion ?: 21})", style = MaterialTheme.typography.bodySmall, color = style.secondary)
                    }
                }

                Spacer(Modifier.height(4.dp))

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { vm.checkForLauncherUpdates() },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button)
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check for Updates")
                    }
                    OutlinedButton(onClick = { showLicensesDialog = true }) {
                        Text("Open-Source Licenses")
                    }
                    OutlinedButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch"))) }
                    }) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("GitHub / Android OpenJDK")
                    }
                    OutlinedButton(onClick = {
                        copyTextToClipboard(context, "DRAEVX Bug Report", vm.exportSanitizedDebugReport())
                        vm.showToast("Copied sanitized bug report — ready to paste into an issue tracker")
                    }) {
                        Icon(Icons.Default.BugReport, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Report a Bug")
                    }
                }

                updateStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = style.secondary)
                }
            }
        }

        item {
            SettingSectionCard(
                title = "Credits & Ecosystem",
                subtitle = "Built with modern Android Kotlin, Jetpack Compose, Room, DataStore & OkHttp."
            ) {
                Text("• Official Minecraft Metadata & Assets: Mojang Piston Meta API (piston-meta.mojang.com)", style = MaterialTheme.typography.bodySmall, color = style.text)
                Text("• Mod & Modpack Distribution: Modrinth API v2 (api.modrinth.com)", style = MaterialTheme.typography.bodySmall, color = style.text)
                Text("• Mod Loaders: Official Fabric, Quilt, Minecraft Forge & NeoForge metadata repositories", style = MaterialTheme.typography.bodySmall, color = style.text)
                Text("• Notice: DRAEVX is an independent launcher and is not affiliated with Mojang AB or Microsoft Corporation.", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
            }
        }
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text("Open-Source Licenses") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("• Jetpack Compose, Room, DataStore, Navigation — Apache License 2.0", style = MaterialTheme.typography.bodySmall)
                    Text("• Kotlin Coroutines & Serialization — Apache License 2.0", style = MaterialTheme.typography.bodySmall)
                    Text("• OkHttp & Coil Image Loader — Apache License 2.0", style = MaterialTheme.typography.bodySmall)
                    Text("• OpenJDK Mobile Android Ports — GPLv2 with Classpath Exception", style = MaterialTheme.typography.bodySmall)
                    Text("• Bundled Fonts (Plus Jakarta Sans, Space Grotesk, Quicksand, Cinzel, Orbitron) — SIL Open Font License 1.1", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showLicensesDialog = false }) { Text("Close") } }
        )
    }
}
