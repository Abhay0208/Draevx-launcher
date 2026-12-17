package com.example.draevx.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.draevx.core.preferences.DraevxAdvancedConfig
import com.example.draevx.core.preferences.SettingsValidator
import com.example.draevx.engine.minecraft.AppearanceThemeCatalog
import com.example.draevx.engine.minecraft.DraevxFpsBoostEngine
import com.example.draevx.engine.minecraft.JavaRuntimeCompatibility
import com.example.draevx.engine.minecraft.RendererCapabilityEngine
import com.example.draevx.engine.models.AnimeHeroCatalog
import com.example.draevx.engine.models.GuiStudioConfig
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.theme.LocalDraevxStyle
import com.example.draevx.ui.theme.parseHexColor

// =============================================================================
// 1. GENERAL SETTINGS
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GeneralSettingsPanel(
    vm: DraevxViewModel,
    onReplayStartup: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val cfg by vm.advancedConfig.collectAsState()
    val settings by vm.settings.collectAsState()
    val instances by vm.instances.collectAsState()
    val latestRelease by vm.latestReleaseId.collectAsState()
    val defaults = remember { DraevxAdvancedConfig() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Language & Launcher Defaults",
                subtitle = "Global defaults applied to newly created instances (never overwrites existing per-instance settings)."
            ) {
                Text("Interface Language", style = MaterialTheme.typography.bodyMedium, color = style.text)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DraevxAdvancedConfig.SUPPORTED_LANGUAGES.forEach { (code, label) ->
                        FilterChip(
                            selected = cfg.languageCode == code,
                            onClick = { vm.updateAdvancedConfig { it.copy(languageCode = code) } },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                if (instances.isNotEmpty()) {
                    Text("Default Minecraft Instance", style = MaterialTheme.typography.bodyMedium, color = style.text)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        instances.forEach { inst ->
                            FilterChip(
                                selected = settings.selectedInstanceId == inst.id,
                                onClick = { vm.selectInstance(inst.id) },
                                label = { Text("${inst.name} (${inst.mcVersion})") }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { vm.openGameDirectory() },
                        modifier = Modifier.testTag("settings_general_open_game_dir_btn")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Game Directory")
                    }
                }

                val versionSuggestions = remember(latestRelease) {
                    listOf(latestRelease.ifBlank { "1.21.4" }, "1.21.1", "1.20.4", "1.20.1", "1.19.4", "1.16.5", "1.12.2", "1.8.9").distinct()
                }
                SettingChoiceRow(
                    title = "Default Minecraft Version",
                    description = "Pre-selected Minecraft release when opening Create Instance.",
                    options = versionSuggestions,
                    selected = cfg.defaultMcVersion,
                    onReset = { vm.updateAdvancedConfig { it.copy(defaultMcVersion = defaults.defaultMcVersion) } },
                    onSelect = { v -> vm.updateAdvancedConfig { it.copy(defaultMcVersion = v) } }
                )

                SettingChoiceRow(
                    title = "Default Mod Loader",
                    description = "Pre-selected mod loader for new instances.",
                    options = listOf("Vanilla", "Fabric", "Forge", "NeoForge", "Quilt"),
                    selected = cfg.defaultModLoader,
                    onReset = { vm.updateAdvancedConfig { it.copy(defaultModLoader = defaults.defaultModLoader) } },
                    onSelect = { loader -> vm.updateAdvancedConfig { it.copy(defaultModLoader = loader) } }
                )
            }
        }

        item {
            SettingSectionCard(title = "Launch, Startup & Confirmations") {
                SettingToggleRow(
                    title = "Confirm before launching",
                    description = "Ask for confirmation showing instance version, loader, and RAM before starting Minecraft.",
                    checked = cfg.confirmBeforeLaunch,
                    onReset = { vm.updateAdvancedConfig { it.copy(confirmBeforeLaunch = defaults.confirmBeforeLaunch) } },
                    testTagName = "toggle_confirm_launch"
                ) { v -> vm.updateAdvancedConfig { it.copy(confirmBeforeLaunch = v) } }

                SettingToggleRow(
                    title = "Confirm before deleting instances",
                    description = "Require explicit confirmation before removing any Minecraft instance or world folder.",
                    checked = cfg.confirmBeforeDeleteInstance,
                    onReset = { vm.updateAdvancedConfig { it.copy(confirmBeforeDeleteInstance = defaults.confirmBeforeDeleteInstance) } }
                ) { v -> vm.updateAdvancedConfig { it.copy(confirmBeforeDeleteInstance = v) } }

                SettingToggleRow(
                    title = "Launch Minecraft automatically after installation",
                    description = "Start newly installed instances immediately once SHA-1 verification completes.",
                    checked = cfg.autoLaunchAfterInstall,
                    onReset = { vm.updateAdvancedConfig { it.copy(autoLaunchAfterInstall = defaults.autoLaunchAfterInstall) } }
                ) { v -> vm.updateAdvancedConfig { it.copy(autoLaunchAfterInstall = v) } }

                SettingToggleRow(
                    title = "Keep launcher running in background",
                    description = "Preserve download queue and session logs while Minecraft is active.",
                    checked = cfg.keepLauncherInBackground,
                    onReset = { vm.updateAdvancedConfig { it.copy(keepLauncherInBackground = defaults.keepLauncherInBackground) } }
                ) { v -> vm.updateAdvancedConfig { it.copy(keepLauncherInBackground = v) } }

                SettingToggleRow(
                    title = "Startup animation",
                    description = "Play the cinematic anime DRAEVX splash sequence when opening the app.",
                    checked = settings.startupAnimationEnabled && !cfg.skipStartupAnimation
                ) { v ->
                    vm.updateAdvancedConfig { it.copy(skipStartupAnimation = !v) }
                    vm.updateLauncherSettings { it.copy(startupAnimationEnabled = v) }
                }

                SettingToggleRow(
                    title = "Skip startup animation",
                    description = "Jump directly into the launcher workspace without playing the intro.",
                    checked = cfg.skipStartupAnimation
                ) { v ->
                    vm.updateAdvancedConfig { it.copy(skipStartupAnimation = v) }
                    vm.updateLauncherSettings { it.copy(startupAnimationEnabled = !v) }
                }

                SettingToggleRow(
                    title = "Start in last opened section",
                    description = "Reopen the last visited launcher tab (Home, Instances, Mod Hub, Settings) on next start.",
                    checked = cfg.startInLastSection
                ) { v -> vm.updateAdvancedConfig { it.copy(startInLastSection = v) } }

                SettingToggleRow(
                    title = "Remember last selected instance",
                    description = "Restore your active Minecraft instance automatically across sessions.",
                    checked = cfg.rememberLastSelectedInstance
                ) { v -> vm.updateAdvancedConfig { it.copy(rememberLastSelectedInstance = v) } }

                SettingToggleRow(
                    title = "Use DRAEVX-themed game loading screen",
                    description = "When off (default), displays the authentic official Minecraft-style loading sequence before launch.",
                    checked = cfg.useDraevxLoadingScreen
                ) { v -> vm.updateAdvancedConfig { it.copy(useDraevxLoadingScreen = v) } }

                OutlinedButton(onClick = onReplayStartup) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Preview Anime Startup Sequence")
                }
            }
        }

        item {
            SettingSectionCard(title = "Updates & Notifications") {
                SettingToggleRow(
                    title = "Automatically check for updates",
                    description = "Check official Mojang release manifests and DRAEVX release status on startup.",
                    checked = cfg.autoCheckUpdates
                ) { v -> vm.updateAdvancedConfig { it.copy(autoCheckUpdates = v) } }

                SettingToggleRow(
                    title = "Automatically download launcher updates",
                    description = "Pre-fetch verified HTTPS update metadata when on unmetered connections.",
                    checked = cfg.autoDownloadUpdates
                ) { v -> vm.updateAdvancedConfig { it.copy(autoDownloadUpdates = v) } }

                SettingToggleRow(
                    title = "Show notifications",
                    description = "Display launcher status banners for completed installs, verifications, and errors.",
                    checked = cfg.showNotifications
                ) { v -> vm.updateAdvancedConfig { it.copy(showNotifications = v) } }

                SettingToggleRow(
                    title = "Show installation progress",
                    description = "Show real-time byte-by-byte download and SHA-1 verification progress overlays.",
                    checked = cfg.showInstallProgress
                ) { v -> vm.updateAdvancedConfig { it.copy(showInstallProgress = v) } }
            }
        }
    }
}

// =============================================================================
// 2. APPEARANCE SETTINGS (ALL 10 THEMES + LIVE PREVIEW + ARTWORK)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceSettingsPanel(
    vm: DraevxViewModel,
    onReplayStartup: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val cfg by vm.advancedConfig.collectAsState()
    val settings by vm.settings.collectAsState()
    val gui by vm.activeGuiConfig.collectAsState()

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            vm.importPhotoFromPicker("global", uri)
        }
    }

    val startupArtPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            vm.importPhotoFromPicker("startup", uri)
        }
    }

    val accentSwatches = remember {
        listOf("#60A5FA", "#38BDF8", "#818CF8", "#F472B6", "#FB7185", "#34D399", "#F59E0B", "#22D3EE")
    }
    val bgSwatches = remember {
        listOf("#0D1321", "#111318", "#0B1120", "#171122", "#181424", "#0A101D", "#0F141B", "#F1F5F9")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Live Theme Preview Card
        item {
            SettingSectionCard(
                title = "Live Theme Preview",
                subtitle = "Changes apply across the entire DRAEVX launcher in real time.",
                badge = AppearanceThemeCatalog.byId(cfg.appearanceThemeId).name,
                badgeColor = style.primary
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(gui.theme.cornerRadiusDp.dp))
                        .background(style.background.copy(alpha = 0.85f))
                        .border(1.dp, style.primary.copy(alpha = 0.55f), RoundedCornerShape(gui.theme.cornerRadiusDp.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("DRAEVX Anime Launcher", style = MaterialTheme.typography.titleMedium, color = style.text)
                        Text(
                            "Font: ${gui.theme.fontFamilyKey} • Radius: ${gui.theme.cornerRadiusDp}dp • Scale: ${cfg.uiScalePercent}% • Opacity: ${(gui.theme.cardTransparency * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = style.mutedText
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill("MC 1.21.4", style.secondary)
                        StatusPill("PLAY", style.primary)
                    }
                }
            }
        }

        // All 10 Themes Grid
        item {
            SettingSectionCard(
                title = "Themes (10 Built-In Styles)",
                subtitle = "Light, Dark, Midnight, Anime Blue, Anime Pink, Sakura, Cyberpunk, Dark Fantasy, Minimal & Custom"
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppearanceThemeCatalog.THEMES.forEach { spec ->
                        val isSel = cfg.appearanceThemeId == spec.id
                        val primaryCol = parseHexColor(spec.colors.primaryHex, style.primary)
                        val bgCol = parseHexColor(spec.colors.backgroundHex, style.background)
                        val accentCol = parseHexColor(spec.colors.accentHex, style.accent)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) style.primary.copy(alpha = 0.24f) else style.cardBase.copy(alpha = 0.6f))
                                .border(1.2.dp, if (isSel) style.primary else style.subtleStrokeColor, RoundedCornerShape(12.dp))
                                .clickable { vm.applyAppearanceTheme(spec.id) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("theme_chip_${spec.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(bgCol).border(0.75.dp, Color.White.copy(alpha = 0.4f), CircleShape))
                                Box(Modifier.size(12.dp).clip(CircleShape).background(primaryCol))
                                Box(Modifier.size(12.dp).clip(CircleShape).background(accentCol))
                            }
                            Text(
                                spec.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSel) style.text else style.mutedText
                            )
                        }
                    }
                }
            }
        }

        // Custom Colors, Surface & Typography
        item {
            SettingSectionCard(title = "Colors, Surfaces, Typography & Layout") {
                Text("Accent Color", style = MaterialTheme.typography.bodyMedium, color = style.text)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    accentSwatches.forEach { hex ->
                        val col = parseHexColor(hex, style.primary)
                        val sel = gui.theme.primaryHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else Color.Transparent, CircleShape)
                                .clickable {
                                    vm.updateAdvancedConfig { it.copy(appearanceThemeId = "custom") }
                                    vm.updateLiveAppearanceConfig { g ->
                                        g.copy(theme = g.theme.copy(presetName = "Custom", primaryHex = hex, buttonHex = hex))
                                    }
                                }
                        )
                    }
                }

                Text("Background Color", style = MaterialTheme.typography.bodyMedium, color = style.text)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    bgSwatches.forEach { hex ->
                        val col = parseHexColor(hex, style.background)
                        val sel = gui.theme.backgroundHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(if (sel) 2.5.dp else 1.dp, if (sel) style.primary else Color.White.copy(alpha = 0.35f), CircleShape)
                                .clickable {
                                    vm.updateAdvancedConfig { it.copy(appearanceThemeId = "custom") }
                                    val isLight = hex.equals("#F1F5F9", ignoreCase = true)
                                    vm.updateLiveAppearanceConfig { g ->
                                        g.copy(
                                            theme = g.theme.copy(
                                                presetName = "Custom",
                                                backgroundHex = hex,
                                                cardHex = if (isLight) "#FFFFFF" else "#162036",
                                                textHex = if (isLight) "#0F172A" else "#F8FAFC",
                                                mutedTextHex = if (isLight) "#475569" else "#94A3B8"
                                            )
                                        )
                                    }
                                }
                        )
                    }
                }

                SettingChoiceRow(
                    title = "Sidebar Style",
                    description = "Adjust navigation rail width, labels, and dock position.",
                    options = listOf("Glass Rail", "Compact Icons", "Wide Labels", "Right Dock"),
                    selected = cfg.sidebarStyle,
                    onSelect = { vm.applySidebarStyle(it) }
                )

                SettingChoiceRow(
                    title = "Font Family",
                    description = "Choose from DRAEVX's bundled local typography sets.",
                    options = GuiStudioConfig.FONT_FAMILIES,
                    selected = gui.theme.fontFamilyKey,
                    onSelect = { font ->
                        vm.updateLiveAppearanceConfig { g -> g.copy(theme = g.theme.copy(fontFamilyKey = font)) }
                    }
                )

                SettingSliderRow(
                    title = "Card Transparency",
                    valueLabel = "${(gui.theme.cardTransparency * 100).toInt()}%",
                    description = "Controls glass opacity of panels over your anime wallpaper.",
                    value = gui.theme.cardTransparency,
                    range = 0.45f..0.98f,
                    onReset = { vm.updateLiveAppearanceConfig { g -> g.copy(theme = g.theme.copy(cardTransparency = 0.80f)) } }
                ) { v -> vm.updateLiveAppearanceConfig { g -> g.copy(theme = g.theme.copy(cardTransparency = v)) } }

                SettingSliderRow(
                    title = "Background Blur Intensity",
                    valueLabel = "${settings.wallpaperBlurDp.toInt()} dp",
                    description = "Softens wallpaper behind glass cards for higher contrast.",
                    value = settings.wallpaperBlurDp,
                    range = 0f..24f,
                    onReset = { vm.updateLauncherSettings { it.copy(wallpaperBlurDp = 0f) } }
                ) { v -> vm.updateLauncherSettings { it.copy(wallpaperBlurDp = v) } }

                SettingSliderRow(
                    title = "Border Radius",
                    valueLabel = "${gui.theme.cornerRadiusDp} dp",
                    description = "Roundness of cards, chips, and launcher buttons.",
                    value = gui.theme.cornerRadiusDp.toFloat(),
                    range = 6f..28f,
                    onReset = { vm.updateLiveAppearanceConfig { g -> g.copy(theme = g.theme.copy(cornerRadiusDp = 18)) } }
                ) { v -> vm.updateLiveAppearanceConfig { g -> g.copy(theme = g.theme.copy(cornerRadiusDp = v.toInt())) } }

                SettingSliderRow(
                    title = "Font Size Scale",
                    valueLabel = "${(gui.theme.fontScale * 100).toInt()}%",
                    description = "Scales headings and body labels across the launcher.",
                    value = gui.theme.fontScale,
                    range = 0.85f..1.25f,
                    onReset = { vm.updateLiveAppearanceConfig { g -> g.copy(theme = g.theme.copy(fontScale = 1.0f)) } }
                ) { v -> vm.updateLiveAppearanceConfig { g -> g.copy(theme = g.theme.copy(fontScale = v)) } }

                SettingSliderRow(
                    title = "UI Scaling",
                    valueLabel = "${cfg.uiScalePercent}%",
                    description = "Adjust interface density for phones, foldables, and tablets.",
                    value = cfg.uiScalePercent.toFloat(),
                    range = 85f..120f,
                    onReset = { vm.updateAdvancedConfig { it.copy(uiScalePercent = 100) } }
                ) { v -> vm.updateAdvancedConfig { it.copy(uiScalePercent = (v.toInt() / 5) * 5) } }
            }
        }

        // Motion & Anime Artwork
        item {
            SettingSectionCard(title = "Motion, Anime Characters & Custom Wallpapers") {
                SettingChoiceRow(
                    title = "Animation Intensity",
                    description = "Control transition speed and ambient glow responsiveness.",
                    options = listOf("Off", "Subtle", "Normal", "Vivid"),
                    selected = cfg.animationIntensity,
                    onSelect = { level -> vm.updateAdvancedConfig { it.copy(animationIntensity = level) } }
                )

                SettingToggleRow(
                    title = "Reduced Motion",
                    description = "Disable screen transitions and ambient motion effects for battery or accessibility.",
                    checked = settings.reducedMotionEnabled
                ) { v -> vm.updateLauncherSettings { it.copy(reducedMotionEnabled = v) } }

                SettingToggleRow(
                    title = "Dynamic Backgrounds",
                    description = "Enable subtle atmospheric gradients and animated glow accents.",
                    checked = cfg.dynamicBackgroundsEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(dynamicBackgroundsEnabled = v) } }

                Text("Home Anime Character Artwork", style = MaterialTheme.typography.bodyMedium, color = style.text)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnimeHeroCatalog.PRESETS.forEach { preset ->
                        FilterChip(
                            selected = settings.heroCharacterKey == preset.key,
                            onClick = { vm.selectHeroCharacterPreset(preset.key, applyRecommendedTheme = false) },
                            label = { Text(preset.label) }
                        )
                    }
                }

                Text("Startup Screen Theme Artwork", style = MaterialTheme.typography.bodyMedium, color = style.text)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnimeHeroCatalog.PRESETS.forEach { preset ->
                        FilterChip(
                            selected = settings.startupThemeKey == preset.key,
                            onClick = { vm.selectStartupThemePreset(preset.key) },
                            label = { Text(preset.label) }
                        )
                    }
                }

                SettingSliderRow(
                    title = "Background Brightness",
                    valueLabel = "${(settings.wallpaperBrightness * 100).toInt()}%",
                    description = "Adjust wallpaper luminance behind UI elements.",
                    value = settings.wallpaperBrightness,
                    range = 0.45f..1.35f,
                    onReset = { vm.updateLauncherSettings { it.copy(wallpaperBrightness = 1.0f) } }
                ) { v -> vm.updateLauncherSettings { it.copy(wallpaperBrightness = v) } }

                SettingSliderRow(
                    title = "Overlay Darkness",
                    valueLabel = "${(settings.wallpaperOverlayOpacity * 100).toInt()}%",
                    description = "Dark scrim tint over artwork to ensure crisp text legibility.",
                    value = settings.wallpaperOverlayOpacity,
                    range = 0.10f..0.85f,
                    onReset = { vm.updateLauncherSettings { it.copy(wallpaperOverlayOpacity = 0.48f) } }
                ) { v -> vm.updateLauncherSettings { it.copy(wallpaperOverlayOpacity = v) } }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { wallpaperPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Wallpaper")
                    }
                    OutlinedButton(
                        onClick = { startupArtPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Startup Art")
                    }
                    OutlinedButton(onClick = { vm.navigateTo("gui_studio") }) {
                        Icon(Icons.Default.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Full GUI Studio")
                    }
                    OutlinedButton(onClick = onReplayStartup) {
                        Text("Replay Startup")
                    }
                }
            }
        }
    }
}

// =============================================================================
// 3. MINECRAFT SETTINGS
// =============================================================================

@Composable
internal fun MinecraftSettingsPanel(vm: DraevxViewModel) {
    val cfg by vm.advancedConfig.collectAsState()
    val storage by vm.storageSummary.collectAsState()
    var gameDirInput by remember(cfg.defaultGameDir) { mutableStateOf(cfg.defaultGameDir) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Game Directory & Instance Isolation",
                subtitle = "Per-instance custom paths always take priority over the global directory below."
            ) {
                OutlinedTextField(
                    value = gameDirInput,
                    onValueChange = { gameDirInput = it },
                    label = { Text("Default Game Directory (blank = app private instances dir)") },
                    placeholder = { Text(vm.storageAnalyzer.instancesDir.absolutePath) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.openGameDirectory() },
                        modifier = Modifier.testTag("settings_mc_open_game_dir_btn")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Game Directory")
                    }
                    OutlinedButton(
                        onClick = {
                            vm.updateAdvancedConfig { it.copy(defaultGameDir = gameDirInput.trim()) }
                            vm.showToast("Updated default Minecraft directory")
                        }
                    ) { Text("Save Directory") }
                    OutlinedButton(
                        onClick = {
                            gameDirInput = ""
                            vm.updateAdvancedConfig { it.copy(defaultGameDir = "") }
                        }
                    ) { Text("Use App Default") }
                }

                SettingToggleRow(
                    title = "Version isolation",
                    description = "Keep each instance's worlds, mods, configs, and resource packs in its own isolated folder.",
                    checked = cfg.versionIsolation
                ) { v -> vm.updateAdvancedConfig { it.copy(versionIsolation = v) } }

                SettingToggleRow(
                    title = "Shared libraries cache",
                    description = "Share official Mojang & mod loader JAR libraries across instances to save storage (${storage.categories.find { it.key == "libraries" }?.fileCount ?: 0} cached).",
                    checked = cfg.sharedLibrariesEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(sharedLibrariesEnabled = v) } }
            }
        }

        item {
            SettingSectionCard(title = "Version Catalog & Asset Integrity") {
                SettingToggleRow(
                    title = "Enable snapshots",
                    description = "Include weekly Mojang development snapshots in the version selector.",
                    checked = cfg.enableSnapshots
                ) { v -> vm.updateAdvancedConfig { it.copy(enableSnapshots = v) } }

                SettingToggleRow(
                    title = "Show old Minecraft versions (Beta & Alpha)",
                    description = "Include historical Mojang Beta and Alpha builds (requires Java 8).",
                    checked = cfg.showOldMinecraftVersions
                ) { v -> vm.updateAdvancedConfig { it.copy(showOldMinecraftVersions = v) } }

                SettingToggleRow(
                    title = "Allow experimental versions",
                    description = "Expose pre-releases and experimental combat/data snapshots.",
                    checked = cfg.allowExperimentalVersions
                ) { v -> vm.updateAdvancedConfig { it.copy(allowExperimentalVersions = v) } }

                SettingToggleRow(
                    title = "Auto-install required assets & libraries",
                    description = "Automatically download missing Mojang libraries and assets before launching.",
                    checked = cfg.autoInstallRequiredAssets
                ) { v -> vm.updateAdvancedConfig { it.copy(autoInstallRequiredAssets = v) } }

                SettingToggleRow(
                    title = "Verify files before launch (SHA-1)",
                    description = "Validate client JAR checksums before handing off to the Java runtime.",
                    checked = cfg.verifyAssetsOnLaunch
                ) { v -> vm.updateAdvancedConfig { it.copy(verifyAssetsOnLaunch = v) } }
            }
        }

        item {
            SettingSectionCard(title = "Session Lifecycle & Game Logs") {
                SettingToggleRow(
                    title = "Keep launcher logs",
                    description = "Persist sanitized launcher and Minecraft launch logs to app storage.",
                    checked = cfg.keepLauncherLogs
                ) { v -> vm.updateAdvancedConfig { it.copy(keepLauncherLogs = v) } }

                SettingToggleRow(
                    title = "Show game output on launch",
                    description = "Display live stdout/stderr console diagnostics during launch.",
                    checked = cfg.showGameOutputOnLaunch
                ) { v -> vm.updateAdvancedConfig { it.copy(showGameOutputOnLaunch = v) } }

                SettingToggleRow(
                    title = "Keep launcher open while playing",
                    description = "Keep DRAEVX active in memory so you can switch instances quickly after exiting.",
                    checked = cfg.keepLauncherOpenWhilePlaying
                ) { v ->
                    vm.updateAdvancedConfig {
                        it.copy(keepLauncherOpenWhilePlaying = v, autoCloseAfterGameStarts = !v)
                    }
                }

                SettingToggleRow(
                    title = "Auto-close launcher after game starts",
                    description = "Minimize launcher resources once the game process begins running.",
                    checked = cfg.autoCloseAfterGameStarts
                ) { v ->
                    vm.updateAdvancedConfig {
                        it.copy(autoCloseAfterGameStarts = v, keepLauncherOpenWhilePlaying = !v)
                    }
                }
            }
        }
    }
}

// =============================================================================
// 4. JAVA RUNTIME SETTINGS (JAVA 8, 17, 21, 25 + COMPATIBILITY CHECKS)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JavaRuntimeSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val cfg by vm.advancedConfig.collectAsState()
    val runtimes by vm.javaRuntimes.collectAsState()
    val telemetry by vm.telemetry.snapshot.collectAsState()
    val instances by vm.instances.collectAsState()
    val selectedInstance = instances.find { it.id == vm.settings.collectAsState().value.selectedInstanceId } ?: instances.firstOrNull()

    var manualPathInput by remember(cfg.manualJavaExecutablePath) { mutableStateOf(cfg.manualJavaExecutablePath) }
    val manualValidation = remember(manualPathInput) {
        if (manualPathInput.isBlank()) null else JavaRuntimeCompatibility.validateManualJavaPath(manualPathInput)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Device ABI & Automatic Runtime Selection",
                subtitle = "Detected CPU ABIs: ${telemetry.supportedAbis.joinToString(", ")} • Primary: ${telemetry.primaryAbi}",
                badge = telemetry.primaryAbi.uppercase(),
                badgeColor = style.secondary
            ) {
                SettingToggleRow(
                    title = "Auto-select Java runtime per Minecraft version",
                    description = "Automatically picks Java 8 (<=1.16.5), Java 17 (1.17–1.20.4), or Java 21 (1.20.5+).",
                    checked = cfg.autoSelectJavaRuntime
                ) { v -> vm.updateAdvancedConfig { it.copy(autoSelectJavaRuntime = v) } }

                if (selectedInstance != null) {
                    val recMajor = JavaRuntimeCompatibility.recommendedJavaMajorForMinecraft(selectedInstance.mcVersion)
                    val activeRt = runtimes.find { it.id == selectedInstance.javaRuntimeId } ?: runtimes.find { it.isDefault }
                    val compat = JavaRuntimeCompatibility.evaluateCompatibility(
                        javaMajor = activeRt?.majorVersion ?: 21,
                        mcVersion = selectedInstance.mcVersion,
                        loaderType = selectedInstance.loaderType
                    )
                    if (compat.severity != "OK") {
                        SettingWarningBanner(compat.message, isError = compat.severity == "INCOMPATIBLE")
                    } else {
                        Text(
                            "Active Instance '${selectedInstance.name}' (MC ${selectedInstance.mcVersion} / ${selectedInstance.loaderType}): Recommended Java $recMajor — ${compat.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF34D399)
                        )
                    }
                }

                OutlinedButton(onClick = { vm.rescanJavaRuntimesOnDisk(); vm.showToast("Rescanned Java runtime directories") }) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Rescan Installed Runtimes")
                }
            }
        }

        // Java 8 / 17 / 21 / 25 Android Runtimes
        item {
            SettingSectionCard(
                title = "Supported Android OpenJDK Runtimes (8, 17, 21, 25)",
                subtitle = "Desktop x86/Windows/macOS JVMs are rejected; only Android-compiled ELF binaries can run."
            ) {
                runtimes.forEach { rt ->
                    val dist = JavaRuntimeCompatibility.SUPPORTED_ANDROID_DISTRIBUTIONS.find { it.majorVersion == rt.majorVersion }
                    val abiSupported = dist == null || telemetry.supportedAbis.any { it in dist.supportedAbis }
                    val compat = selectedInstance?.let {
                        JavaRuntimeCompatibility.evaluateCompatibility(rt.majorVersion, it.mcVersion, it.loaderType)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (rt.isDefault) style.primary.copy(alpha = 0.16f) else style.cardBase.copy(alpha = 0.55f))
                            .border(1.dp, if (rt.isDefault) style.primary else style.subtleStrokeColor, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(rt.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = style.text)
                                    StatusPill("Java ${rt.majorVersion}", style.secondary)
                                    if (rt.isDefault) StatusPill("GLOBAL DEFAULT", style.primary)
                                    StatusPill(
                                        if (rt.binaryExists) "READY" else "NOT INSTALLED",
                                        if (rt.binaryExists) Color(0xFF34D399) else Color(0xFFFBBF24)
                                    )
                                }
                                Text("${rt.vendor} • ABI: ${rt.architecture}", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                                Text("Path: ${rt.installPath}", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                            }
                        }

                        dist?.let {
                            Text(it.releaseNotes, style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                        }
                        if (!abiSupported) {
                            SettingWarningBanner("This runtime requires 64-bit ABI (${dist?.supportedAbis?.joinToString()}) — not matched on ${telemetry.primaryAbi}.", isError = true)
                        }
                        if (compat != null && compat.severity != "OK") {
                            SettingWarningBanner(compat.message, isError = compat.severity == "INCOMPATIBLE")
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!rt.isDefault) {
                                OutlinedButton(onClick = {
                                    vm.setDefaultJavaRuntime(rt)
                                    vm.updateAdvancedConfig { it.copy(globalDefaultJavaRuntimeId = rt.id) }
                                }) { Text("Set Global Default") }
                            }
                            if (selectedInstance != null && selectedInstance.javaRuntimeId != rt.id) {
                                OutlinedButton(onClick = { vm.assignJavaRuntimeToInstance(selectedInstance, rt.id) }) {
                                    Text("Use for '${selectedInstance.name}'")
                                }
                            }
                            dist?.officialProjectUrl?.let { url ->
                                OutlinedButton(onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                }) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Official Android JRE Release")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Manual Java Executable Path
        item {
            SettingSectionCard(
                title = "Manual Android Java Executable Path",
                subtitle = "Optional override pointing to a local Android OpenJDK runtime folder or bin/java executable."
            ) {
                OutlinedTextField(
                    value = manualPathInput,
                    onValueChange = { manualPathInput = it },
                    label = { Text("Android Java path (e.g. /data/user/0/.../jre21/bin/java)") },
                    singleLine = true,
                    isError = manualValidation != null && !manualValidation.first,
                    modifier = Modifier.fillMaxWidth().testTag("manual_java_path_input")
                )
                manualValidation?.let { (valid, msg) ->
                    if (valid) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = Color(0xFF34D399))
                    } else {
                        SettingWarningBanner(msg, isError = true)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (manualPathInput.isBlank() || manualValidation?.first == true) {
                                vm.updateAdvancedConfig { it.copy(manualJavaExecutablePath = manualPathInput.trim()) }
                                vm.showToast("Saved manual Java executable setting")
                            } else {
                                vm.showToast("Cannot apply invalid or desktop Java executable path")
                            }
                        }
                    ) { Text("Apply Path") }
                    OutlinedButton(
                        onClick = {
                            manualPathInput = ""
                            vm.updateAdvancedConfig { it.copy(manualJavaExecutablePath = "") }
                        }
                    ) { Text("Clear Override") }
                }
            }
        }
    }
}

// =============================================================================
// 5. MEMORY & PERFORMANCE SETTINGS
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryPerformanceSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val cfg by vm.advancedConfig.collectAsState()
    val telemetry by vm.telemetry.snapshot.collectAsState()
    val safeMaxMb = remember(telemetry.totalRamMb) { SettingsValidator.computeSafeMaxRamMb(telemetry.totalRamMb) }
    val ramUsageFraction = if (telemetry.totalRamMb > 0) (telemetry.usedRamMb.toFloat() / telemetry.totalRamMb).coerceIn(0f, 1f) else 0.5f

    var jvmArgsInput by remember(cfg.globalJvmArgs) { mutableStateOf(cfg.globalJvmArgs) }
    val jvmWarnings = remember(jvmArgsInput) { SettingsValidator.validateJvmArgs(jvmArgsInput) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Device Memory & Safe RAM Allocation",
                subtitle = "Total: ${telemetry.totalRamMb} MB • Free: ${telemetry.availableRamMb} MB • Recommended: ${telemetry.recommendedRamMb} MB • Safe Cap: $safeMaxMb MB",
                badge = "${cfg.maxMemoryMb} MB MAX",
                badgeColor = style.primary
            ) {
                LinearProgressIndicator(
                    progress = { ramUsageFraction },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                    color = if (ramUsageFraction > 0.85f) Color(0xFFFB7185) else style.secondary
                )

                val sliderMax = safeMaxMb.coerceAtLeast(1024).toFloat()
                SettingSliderRow(
                    title = "Maximum RAM (-Xmx)",
                    valueLabel = "${cfg.maxMemoryMb} MB",
                    description = "Upper JVM heap limit for new launches (clamped to Android safe RAM bounds).",
                    value = cfg.maxMemoryMb.toFloat().coerceIn(512f, sliderMax),
                    range = 512f..sliderMax,
                    onReset = { vm.updateAdvancedConfig { it.copy(maxMemoryMb = telemetry.recommendedRamMb) } }
                ) { v ->
                    val stepped = ((v.toInt() / 128) * 128).coerceIn(512, safeMaxMb)
                    vm.updateAdvancedConfig { it.copy(maxMemoryMb = stepped, minMemoryMb = it.minMemoryMb.coerceAtMost(stepped)) }
                }

                SettingSliderRow(
                    title = "Minimum RAM (-Xms)",
                    valueLabel = "${cfg.minMemoryMb} MB",
                    description = "Initial JVM heap reserved on startup.",
                    value = cfg.minMemoryMb.toFloat().coerceIn(256f, cfg.maxMemoryMb.toFloat()),
                    range = 256f..cfg.maxMemoryMb.toFloat().coerceAtLeast(512f),
                    onReset = { vm.updateAdvancedConfig { it.copy(minMemoryMb = 512.coerceAtMost(it.maxMemoryMb)) } }
                ) { v ->
                    val stepped = ((v.toInt() / 128) * 128).coerceIn(256, cfg.maxMemoryMb)
                    vm.updateAdvancedConfig { it.copy(minMemoryMb = stepped) }
                }

                if (cfg.maxMemoryMb > telemetry.recommendedRamMb + 512) {
                    SettingWarningBanner(
                        "Allocating ${cfg.maxMemoryMb} MB exceeds the recommended ${telemetry.recommendedRamMb} MB for this device and may trigger Android's Low Memory Killer (LMK)."
                    )
                }
            }
        }

        item {
            SettingSectionCard(
                title = "Performance Profiles & FPS Boost",
                subtitle = "Global profile for new instances. Visit FPS Boost to apply directly to an existing instance."
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DraevxFpsBoostEngine.PROFILES.forEach { profile ->
                        FilterChip(
                            selected = cfg.performanceProfile == profile.id,
                            onClick = {
                                vm.updateAdvancedConfig {
                                    it.copy(
                                        performanceProfile = profile.id,
                                        globalJvmArgs = if (profile.id == "Custom") it.globalJvmArgs else profile.jvmFlags
                                    )
                                }
                            },
                            label = { Text(profile.label) }
                        )
                    }
                }
                val activeProfile = DraevxFpsBoostEngine.PROFILES.find { it.id == cfg.performanceProfile }
                activeProfile?.let {
                    Text(it.description, style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                }
                OutlinedButton(onClick = { vm.navigateTo("fps_boost") }) {
                    Text("Open DRAEVX FPS Boost Center →")
                }
            }
        }

        item {
            SettingSectionCard(title = "Garbage Collector & Validated JVM Arguments") {
                SettingChoiceRow(
                    title = "Garbage Collector",
                    description = "G1GC is recommended for Android. ZGC requires Java 21+ (auto-falls back to G1GC on older Java).",
                    options = listOf("G1GC", "SerialGC", "ParallelGC", "ZGC"),
                    selected = cfg.garbageCollector,
                    onReset = { vm.updateAdvancedConfig { it.copy(garbageCollector = "G1GC") } },
                    onSelect = { gc -> vm.updateAdvancedConfig { it.copy(garbageCollector = gc) } }
                )

                SettingChoiceRow(
                    title = "Memory Optimization Preset",
                    description = "Applies curated GC pause and heap region flags.",
                    options = listOf("Mobile Balanced", "Low-RAM Compact", "High-Throughput Modded", "Minimal Pause"),
                    selected = cfg.memoryOptimizationPreset,
                    onSelect = { preset ->
                        val flags = when (preset) {
                            "Low-RAM Compact" -> "-XX:+UseSerialGC -XX:+DisableExplicitGC"
                            "High-Throughput Modded" -> "-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:G1HeapRegionSize=16M -XX:MaxGCPauseMillis=35"
                            "Minimal Pause" -> "-XX:+UseG1GC -XX:MaxGCPauseMillis=20 -XX:+UnlockExperimentalVMOptions -XX:G1NewSizePercent=30"
                            else -> "-XX:+UseG1GC -XX:+UnlockExperimentalVMOptions -XX:G1NewSizePercent=20"
                        }
                        jvmArgsInput = flags
                        vm.updateAdvancedConfig { it.copy(memoryOptimizationPreset = preset, globalJvmArgs = flags) }
                    }
                )

                SettingSliderRow(
                    title = "GC Threads",
                    valueLabel = "${cfg.gcThreads} threads",
                    description = "Parallel garbage collector worker threads (Device CPU cores: ${telemetry.cpuCores}).",
                    value = cfg.gcThreads.toFloat(),
                    range = 1f..minOf(8, telemetry.cpuCores.coerceAtLeast(2)).toFloat(),
                    onReset = { vm.updateAdvancedConfig { it.copy(gcThreads = 2) } }
                ) { v -> vm.updateAdvancedConfig { it.copy(gcThreads = v.toInt()) } }

                OutlinedTextField(
                    value = jvmArgsInput,
                    onValueChange = { jvmArgsInput = it },
                    label = { Text("Global Custom JVM Arguments") },
                    isError = jvmWarnings.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().testTag("global_jvm_args_input")
                )
                jvmWarnings.forEach { warn ->
                    SettingWarningBanner(warn, isError = warn.contains("Blocked"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val clean = SettingsValidator.sanitizeJvmArgs(jvmArgsInput)
                            jvmArgsInput = clean
                            vm.updateAdvancedConfig { it.copy(globalJvmArgs = clean) }
                            vm.showToast("Saved validated JVM arguments")
                        }
                    ) { Text("Validate & Save JVM Args") }
                }

                SettingToggleRow(
                    title = "Debug GC Logging (-Xlog:gc)",
                    description = "Emit JVM garbage collection pauses into Minecraft launch diagnostics.",
                    checked = cfg.debugGcLogging
                ) { v -> vm.updateAdvancedConfig { it.copy(debugGcLogging = v) } }
            }
        }
    }
}

// =============================================================================
// 6. VIDEO & RENDERER SETTINGS (REAL DEVICE CAPABILITY EVALUATION)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VideoRendererSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val cfg by vm.advancedConfig.collectAsState()
    val settings by vm.settings.collectAsState()
    val telemetry by vm.telemetry.snapshot.collectAsState()

    val renderers = remember(telemetry, settings.experimentalZinkVulkan) {
        RendererCapabilityEngine.evaluateForTelemetry(telemetry, settings.experimentalZinkVulkan)
    }
    val activeSpec = renderers.find { it.id == settings.selectedRenderer } ?: renderers.first()

    var customW by remember(cfg.customResWidth) { mutableStateOf(if (cfg.customResWidth > 0) cfg.customResWidth.toString() else "") }
    var customH by remember(cfg.customResHeight) { mutableStateOf(if (cfg.customResHeight > 0) cfg.customResHeight.toString() else "") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Graphics Renderer Backend",
                subtitle = "Detected OpenGL ES ${telemetry.openGlEsVersion} • Hardware Vulkan: ${if (telemetry.vulkanSupported) "Supported" else "Not Detected"} • ABI: ${telemetry.primaryAbi}",
                badge = settings.selectedRenderer,
                badgeColor = style.primary
            ) {
                renderers.forEach { spec ->
                    val isSel = settings.selectedRenderer == spec.id
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) style.primary.copy(alpha = 0.2f) else style.cardBase.copy(alpha = 0.5f))
                            .border(1.dp, if (isSel) style.primary else style.subtleStrokeColor, RoundedCornerShape(12.dp))
                            .clickable(enabled = spec.supportedOnDevice) {
                                vm.updateLauncherSettings { it.copy(selectedRenderer = spec.id) }
                            }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(spec.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = if (spec.supportedOnDevice) style.text else style.mutedText)
                                if (spec.recommended) StatusPill("RECOMMENDED", Color(0xFF34D399))
                                if (!spec.supportedOnDevice) StatusPill("UNSUPPORTED", Color(0xFFFB7185))
                            }
                            Text(spec.graphicsApi, style = MaterialTheme.typography.labelSmall, color = style.secondary)
                        }
                        Text(spec.description, style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                        Text(spec.compatibilityNote, style = MaterialTheme.typography.labelSmall, color = if (spec.supportedOnDevice) style.secondary else Color(0xFFFB7185))
                    }
                }
            }
        }

        item {
            SettingSectionCard(title = "Resolution, Display & Frame Pacing") {
                SettingChoiceRow(
                    title = "Resolution Scale (${settings.resolutionScale}%)",
                    description = "Lowering render scale improves GPU frame rates on high-DPI Android displays.",
                    options = listOf("25%", "40%", "50%", "60%", "70%", "80%", "90%", "100%"),
                    selected = "${settings.resolutionScale}%",
                    onReset = { vm.updateLauncherSettings { it.copy(resolutionScale = 80) } },
                    onSelect = { pct ->
                        val parsed = pct.removeSuffix("%").toIntOrNull() ?: 80
                        vm.updateLauncherSettings { it.copy(resolutionScale = parsed) }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customW,
                        onValueChange = { customW = it.filter(Char::isDigit).take(4) },
                        label = { Text("Custom Width (0=Auto)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customH,
                        onValueChange = { customH = it.filter(Char::isDigit).take(4) },
                        label = { Text("Custom Height (0=Auto)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val w = customW.toIntOrNull() ?: 0
                            val h = customH.toIntOrNull() ?: 0
                            vm.updateAdvancedConfig { it.copy(customResWidth = w, customResHeight = h) }
                            vm.showToast(if (w > 0 && h > 0) "Custom resolution set to ${w}x${h}" else "Resolution set to Auto")
                        }
                    ) { Text("Apply") }
                }

                SettingSliderRow(
                    title = "FPS Limit",
                    valueLabel = "${settings.fpsLimit} FPS",
                    description = "Maximum frame rate written to Minecraft options.txt.",
                    value = settings.fpsLimit.toFloat(),
                    range = 30f..240f,
                    onReset = { vm.updateLauncherSettings { it.copy(fpsLimit = 60) } }
                ) { v -> vm.updateLauncherSettings { it.copy(fpsLimit = (v.toInt() / 10) * 10) } }

                SettingToggleRow(
                    title = "VSync",
                    description = "Synchronize Minecraft frames to display refresh to prevent screen tearing.",
                    checked = settings.vsyncEnabled
                ) { v -> vm.updateLauncherSettings { it.copy(vsyncEnabled = v) } }

                SettingToggleRow(
                    title = "Fullscreen Immersive Mode",
                    description = "Hide Android navigation and status bars during gameplay.",
                    checked = settings.fullscreenEnabled
                ) { v -> vm.updateLauncherSettings { it.copy(fullscreenEnabled = v) } }

                SettingToggleRow(
                    title = "Android Sustained Performance Mode",
                    description = "Request predictable thermal clocks on supported Android devices.",
                    checked = settings.sustainedPerformanceMode
                ) { v -> vm.updateLauncherSettings { it.copy(sustainedPerformanceMode = v) } }

                SettingToggleRow(
                    title = "Alternate SurfaceView Rendering",
                    description = "Use dedicated hardware SurfaceView overlay for lower presentation latency.",
                    checked = settings.alternateSurfaceRendering
                ) { v -> vm.updateLauncherSettings { it.copy(alternateSurfaceRendering = v) } }
            }
        }

        item {
            SettingSectionCard(title = "Minecraft Quality & Framebuffer Options") {
                SettingChoiceRow(
                    title = "Graphics Quality",
                    description = "Default graphicsMode written to new Minecraft instances.",
                    options = listOf("Fast", "Fancy", "Fabulous"),
                    selected = settings.graphicsQuality,
                    onSelect = { q -> vm.updateLauncherSettings { it.copy(graphicsQuality = q) } }
                )

                SettingChoiceRow(
                    title = "Framebuffer Format",
                    description = if (activeSpec.supportsHdrFramebuffer) "HDR/FP16 available on ${activeSpec.id}." else "HDR/FP16 requires Vulkan/Zink; RGBA8888 or RGB565 active.",
                    options = if (activeSpec.supportsHdrFramebuffer) listOf("Auto (RGBA8888)", "RGB565 (Low Bandwidth)", "HDR/FP16 (Vulkan)") else listOf("Auto (RGBA8888)", "RGB565 (Low Bandwidth)"),
                    selected = cfg.framebufferMode,
                    onSelect = { fb -> vm.updateAdvancedConfig { it.copy(framebufferMode = fb) } }
                )

                SettingSliderRow(
                    title = "Default Render Distance",
                    valueLabel = "${cfg.defaultRenderDistance} chunks",
                    description = "Global default for new instances (existing instances keep their own render distance).",
                    value = cfg.defaultRenderDistance.toFloat(),
                    range = 2f..24f
                ) { v -> vm.updateAdvancedConfig { it.copy(defaultRenderDistance = v.toInt()) } }

                SettingSliderRow(
                    title = "Default Simulation Distance",
                    valueLabel = "${cfg.defaultSimulationDistance} chunks",
                    description = "Controls entity & redstone ticking distance.",
                    value = cfg.defaultSimulationDistance.toFloat(),
                    range = 2f..16f
                ) { v -> vm.updateAdvancedConfig { it.copy(defaultSimulationDistance = v.toInt()) } }

                SettingSliderRow(
                    title = "Mipmap Levels",
                    valueLabel = "${cfg.mipmapLevels}x",
                    description = "Smooths distant block textures (0 = fastest, 4 = sharpest).",
                    value = cfg.mipmapLevels.toFloat(),
                    range = 0f..4f,
                    steps = 3
                ) { v -> vm.updateAdvancedConfig { it.copy(mipmapLevels = v.toInt()) } }

                SettingChoiceRow(
                    title = "Anti-Aliasing",
                    description = if (activeSpec.supportsMsaa) "Hardware MSAA supported by ${activeSpec.id}." else "Hardware MSAA is unsupported by ${activeSpec.id}; only Off or shader FXAA available.",
                    options = if (activeSpec.supportsMsaa) listOf("Off", "FXAA", "MSAA 2x", "MSAA 4x") else listOf("Off", "FXAA"),
                    selected = cfg.antiAliasingMode,
                    onSelect = { aa -> vm.updateAdvancedConfig { it.copy(antiAliasingMode = aa) } }
                )

                SettingChoiceRow(
                    title = "Anisotropic Filtering",
                    description = if (activeSpec.supportsAnisotropic) "Improves oblique texture sharpness on ${activeSpec.id}." else "Not supported on ${activeSpec.id} driver.",
                    options = if (activeSpec.supportsAnisotropic) listOf("0", "2", "4", "8", "16") else listOf("0"),
                    selected = cfg.anisotropicFiltering.toString(),
                    onSelect = { af -> vm.updateAdvancedConfig { it.copy(anisotropicFiltering = af.toIntOrNull() ?: 0) } }
                )
            }
        }
    }
}
