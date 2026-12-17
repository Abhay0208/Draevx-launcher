package com.example.draevx.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.core.preferences.SettingsCategory
import com.example.draevx.ui.components.DraevxGlassCard
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.theme.LocalDraevxStyle

internal fun iconForSettingsCategory(category: SettingsCategory): ImageVector = when (category) {
    SettingsCategory.GENERAL -> Icons.Default.Settings
    SettingsCategory.APPEARANCE -> Icons.Default.Palette
    SettingsCategory.MINECRAFT -> Icons.Default.SportsEsports
    SettingsCategory.JAVA_RUNTIME -> Icons.Default.Coffee
    SettingsCategory.MEMORY_PERFORMANCE -> Icons.Default.Memory
    SettingsCategory.VIDEO_RENDERER -> Icons.Default.DisplaySettings
    SettingsCategory.CONTROLS_INPUT -> Icons.Default.Gamepad
    SettingsCategory.KEYBOARD_MOUSE -> Icons.Default.Keyboard
    SettingsCategory.TOUCH_CONTROLS -> Icons.Default.TouchApp
    SettingsCategory.AUDIO -> Icons.Default.VolumeUp
    SettingsCategory.DOWNLOADS -> Icons.Default.Download
    SettingsCategory.STORAGE -> Icons.Default.Storage
    SettingsCategory.NETWORK -> Icons.Default.Wifi
    SettingsCategory.ACCOUNTS -> Icons.Default.AccountCircle
    SettingsCategory.MOD_LOADERS -> Icons.Default.Extension
    SettingsCategory.ADVANCED -> Icons.Default.Tune
    SettingsCategory.DEVELOPER -> Icons.Default.Code
    SettingsCategory.PRIVACY_SECURITY -> Icons.Default.Security
    SettingsCategory.ABOUT -> Icons.Default.Info
}

@Composable
fun SettingsCenterScreen(
    vm: DraevxViewModel,
    onReplayStartup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()

    var selectedCategoryId by rememberSaveable { mutableStateOf(SettingsCategory.GENERAL.id) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showResetAllDialog by remember { mutableStateOf(false) }
    var showResetCategoryDialog by remember { mutableStateOf(false) }

    val selectedCategory = remember(selectedCategoryId) {
        SettingsCategory.entries.find { it.id == selectedCategoryId } ?: SettingsCategory.GENERAL
    }

    val filteredCategories = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            SettingsCategory.entries
        } else {
            SettingsCategory.entries.filter { cat ->
                cat.title.lowercase().contains(q) ||
                    cat.subtitle.lowercase().contains(q) ||
                    cat.keywords.any { it.contains(q) }
            }
        }
    }

    // Zero-permission SAF JSON config export
    val exportConfigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(vm.exportSettingsJson().toByteArray(Charsets.UTF_8))
                }
                vm.showToast("Exported sanitized DRAEVX settings JSON")
            }.onFailure { e ->
                vm.showToast("Export failed: ${e.message}")
            }
        }
    }

    // Zero-permission SAF JSON config import
    val importConfigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                vm.importSettingsJson(raw)
            }.onFailure { e ->
                vm.showToast("Import failed: ${e.message}")
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // =====================================================================
        // LEFT SETTINGS NAVIGATION SIDEBAR (ALL 19 CATEGORIES + SEARCH)
        // =====================================================================
        DraevxGlassCard(
            modifier = Modifier
                .width(256.dp)
                .fillMaxHeight(),
            contentPadding = 10.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "SETTINGS CENTER",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                        color = style.text
                    )
                    Text(
                        "19 Categories • Auto-Saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = style.secondary
                    )
                }
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = "Settings auto-saved",
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search settings…", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search settings", modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_input")
            )

            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filteredCategories, key = { it.id }) { cat ->
                    val isSel = cat.id == selectedCategory.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) style.primary.copy(alpha = 0.22f) else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (isSel) style.primary.copy(alpha = 0.65f) else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedCategoryId = cat.id }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("settings_cat_${cat.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isSel) style.primary.copy(alpha = 0.28f) else style.background.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForSettingsCategory(cat),
                                contentDescription = null,
                                tint = if (isSel) style.primary else style.mutedText,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cat.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (isSel) style.text else style.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = cat.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = style.mutedText.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (filteredCategories.isEmpty()) {
                    item {
                        Text(
                            "No matching settings for \"$searchQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = style.mutedText,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Quick Import / Export / Reset All footer actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { importConfigLauncher.launch(arrayOf("application/json", "text/*")) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("settings_import_btn")
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { exportConfigLauncher.launch("draevx_settings.json") },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("settings_export_btn")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // =====================================================================
        // RIGHT CONTENT PANEL (HEADER + CATEGORY CONTENT)
        // =====================================================================
        DraevxGlassCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentPadding = 16.dp
        ) {
            // Top Category Header & Toolbar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(style.primary.copy(alpha = 0.2f))
                            .border(1.dp, style.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconForSettingsCategory(selectedCategory),
                            contentDescription = null,
                            tint = style.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = selectedCategory.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = style.text
                        )
                        Text(
                            text = selectedCategory.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = style.mutedText
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { showResetCategoryDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("settings_reset_category_btn")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Section", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { showResetAllDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("settings_reset_all_btn")
                    ) {
                        Text("Reset All", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFB7185))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Animated Category Panel Switcher
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val animMs = if (settings.reducedMotionEnabled) 0 else 160
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = {
                        fadeIn(tween(animMs, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween((animMs * 0.7f).toInt(), easing = FastOutSlowInEasing))
                    },
                    label = "settings_panel_transition"
                ) { cat ->
                    when (cat) {
                        SettingsCategory.GENERAL -> GeneralSettingsPanel(vm, onReplayStartup)
                        SettingsCategory.APPEARANCE -> AppearanceSettingsPanel(vm, onReplayStartup)
                        SettingsCategory.MINECRAFT -> MinecraftSettingsPanel(vm)
                        SettingsCategory.JAVA_RUNTIME -> JavaRuntimeSettingsPanel(vm)
                        SettingsCategory.MEMORY_PERFORMANCE -> MemoryPerformanceSettingsPanel(vm)
                        SettingsCategory.VIDEO_RENDERER -> VideoRendererSettingsPanel(vm)
                        SettingsCategory.CONTROLS_INPUT -> ControlsInputSettingsPanel(vm)
                        SettingsCategory.KEYBOARD_MOUSE -> KeyboardMouseSettingsPanel(vm)
                        SettingsCategory.TOUCH_CONTROLS -> TouchControlsStudioPanel(vm)
                        SettingsCategory.AUDIO -> AudioSettingsPanel(vm)
                        SettingsCategory.DOWNLOADS -> DownloadsSettingsPanel(vm)
                        SettingsCategory.STORAGE -> StorageSettingsPanel(vm)
                        SettingsCategory.NETWORK -> NetworkSettingsPanel(vm)
                        SettingsCategory.ACCOUNTS -> AccountsSettingsPanel(vm)
                        SettingsCategory.MOD_LOADERS -> ModLoadersSettingsPanel(vm)
                        SettingsCategory.ADVANCED -> AdvancedSettingsPanel(vm)
                        SettingsCategory.DEVELOPER -> DeveloperSettingsPanel(vm)
                        SettingsCategory.PRIVACY_SECURITY -> PrivacySecuritySettingsPanel(vm)
                        SettingsCategory.ABOUT -> AboutDraevxPanel(vm)
                    }
                }
            }
        }
    }

    if (showResetCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showResetCategoryDialog = false },
            title = { Text("Reset ${selectedCategory.title}?") },
            text = {
                Text("Restore all options in '${selectedCategory.title}' back to recommended DRAEVX defaults? Your Minecraft instances, worlds, mods, and accounts will not be touched.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetCategoryDialog = false
                        vm.resetSettingsCategory(selectedCategory)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = style.button)
                ) { Text("Reset Section") }
            },
            dismissButton = {
                TextButton(onClick = { showResetCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetAllDialog) {
        AlertDialog(
            onDismissRequest = { showResetAllDialog = false },
            title = { Text("Reset All Launcher Settings?") },
            text = {
                Text("This restores every DRAEVX global setting and appearance theme to factory defaults. Your Minecraft instances, worlds, installed mods, and accounts remain safely preserved.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetAllDialog = false
                        vm.resetAllSettings()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48))
                ) { Text("Restore Defaults") }
            },
            dismissButton = {
                TextButton(onClick = { showResetAllDialog = false }) { Text("Cancel") }
            }
        )
    }
}

// =============================================================================
// SHARED REUSABLE SETTINGS CENTER UI COMPONENTS
// =============================================================================

@Composable
internal fun SettingSectionCard(
    title: String,
    subtitle: String? = null,
    badge: String? = null,
    badgeColor: Color? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalDraevxStyle.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(style.background.copy(alpha = 0.45f))
            .border(1.dp, style.subtleStrokeColor, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = style.text
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = style.mutedText
                    )
                }
            }
            if (!badge.isNullOrBlank()) {
                StatusPill(badge, badgeColor ?: style.secondary)
            }
        }
        content()
    }
}

@Composable
internal fun SettingToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean = true,
    onReset: (() -> Unit)? = null,
    testTagName: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    val style = LocalDraevxStyle.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(style.cardBase.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) style.text else style.mutedText
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = style.mutedText
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (onReset != null) {
                IconButton(onClick = onReset, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.RestartAlt,
                        contentDescription = "Reset $title",
                        tint = style.mutedText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                modifier = if (testTagName != null) Modifier.testTag(testTagName) else Modifier
            )
        }
    }
}

@Composable
internal fun SettingSliderRow(
    title: String,
    valueLabel: String,
    description: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onReset: (() -> Unit)? = null,
    onValueChange: (Float) -> Unit
) {
    val style = LocalDraevxStyle.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(style.cardBase.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = style.text)
                Text(description, style = MaterialTheme.typography.bodySmall, color = style.mutedText)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(valueLabel, style.primary)
                if (onReset != null) {
                    IconButton(onClick = onReset, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Reset $title", tint = style.mutedText, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingChoiceRow(
    title: String,
    description: String,
    options: List<String>,
    selected: String,
    onReset: (() -> Unit)? = null,
    onSelect: (String) -> Unit
) {
    val style = LocalDraevxStyle.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(style.cardBase.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = style.text)
                Text(description, style = MaterialTheme.typography.bodySmall, color = style.mutedText)
            }
            if (onReset != null) {
                IconButton(onClick = onReset, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.RestartAlt, contentDescription = "Reset $title", tint = style.mutedText, modifier = Modifier.size(17.dp))
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { opt ->
                FilterChip(
                    selected = selected == opt,
                    onClick = { onSelect(opt) },
                    label = { Text(opt, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }
    }
}

@Composable
internal fun SettingWarningBanner(
    message: String,
    isError: Boolean = false
) {
    val tint = if (isError) Color(0xFFFB7185) else Color(0xFFFBBF24)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (isError) Icons.Default.BugReport else Icons.Default.Warning,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = tint
        )
    }
}

internal fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}
