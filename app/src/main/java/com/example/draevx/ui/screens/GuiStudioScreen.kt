package com.example.draevx.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.engine.models.DashboardWidgetConfig
import com.example.draevx.engine.models.GuiStudioConfig
import com.example.draevx.ui.components.DraevxGlassCard
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.theme.DraevxDynamicTheme
import com.example.draevx.ui.theme.LocalDraevxStyle
import com.example.draevx.ui.theme.parseHexColor
import java.util.UUID

private val GUI_STUDIO_SECTIONS = listOf(
    "1. Dashboard Layout",
    "2. Wallpapers & Artwork",
    "3. Character Placement",
    "4. Colors & Themes",
    "5. Cards & Widgets",
    "6. Navigation",
    "7. Typography",
    "8. Effects & Animations",
    "9. Presets & Profiles",
    "10. Import / Export"
)

private val COLOR_SWATCHES = listOf(
    "#60A5FA", "#3B82F6", "#38BDF8", "#22D3EE", "#818CF8", "#A78BFA",
    "#F472B6", "#FB7185", "#34D399", "#F59E0B", "#0D1321", "#0B1120",
    "#162036", "#18202B", "#251E35", "#283754", "#F8FAFC", "#94A3B8"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuiStudioScreen(
    vm: DraevxViewModel,
    onReplayStartup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val style = LocalDraevxStyle.current
    val draft by vm.guiDraft.collectAsState()
    val settings by vm.settings.collectAsState()
    val canUndo by vm.canUndo.collectAsState()
    val canRedo by vm.canRedo.collectAsState()
    val profiles by vm.guiProfiles.collectAsState()
    val downloadedArt by vm.downloadedArtworks.collectAsState()
    val context = LocalContext.current

    var activeSection by remember { mutableIntStateOf(0) }
    var activeSlotKeyForPicker by remember { mutableStateOf("main_wallpaper") }
    var newProfileName by remember { mutableStateOf("") }
    var importJsonText by remember { mutableStateOf("") }

    // Zero-permission Android Photo Picker (Google Play Policy compliant!)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            vm.importPhotoFromPicker(activeSlotKeyForPicker, uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        // Live Editor Top Bar: Undo / Redo / Reset / Cancel / Apply
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("CUSTOMIZE DRAEVX — ANIME GUI STUDIO", style = MaterialTheme.typography.headlineMedium, color = style.text)
                Text("Live editor • Changes persist after restart • Safe default fallback", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.undoGuiDraft() }, enabled = canUndo, modifier = Modifier.testTag("gui_undo_button")) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (canUndo) style.text else style.mutedText)
                }
                IconButton(onClick = { vm.redoGuiDraft() }, enabled = canRedo, modifier = Modifier.testTag("gui_redo_button")) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (canRedo) style.text else style.mutedText)
                }
                OutlinedButton(onClick = { vm.resetGuiDraftToDefault() }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }
                OutlinedButton(onClick = { vm.startGuiEditorDraft(); vm.navigateTo("home") }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text("Cancel")
                }
                Button(
                    onClick = { vm.applyGuiDraft() },
                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                    modifier = Modifier.testTag("gui_apply_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Apply & Save")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 3-Pane Landscape Studio: Section Menu | Active Editor | Live Preview
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Pane 1: 10 Sections Rail
            DraevxGlassCard(
                modifier = Modifier
                    .width(190.dp)
                    .fillMaxHeight(),
                contentPadding = 8.dp
            ) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    itemsIndexed(GUI_STUDIO_SECTIONS) { idx, label ->
                        val selected = idx == activeSection
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) style.primary.copy(alpha = 0.28f) else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (selected) style.primary else Color.Transparent,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { activeSection = idx }
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) style.text else style.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Pane 2: Real Functional Editor Controls
            DraevxGlassCard(
                modifier = Modifier
                    .weight(1.35f)
                    .fillMaxHeight(),
                contentPadding = 14.dp
            ) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    when (activeSection) {
                        // 1. DASHBOARD LAYOUT
                        0 -> {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Dashboard Widgets (Reorder, Resize, Show/Hide)", style = MaterialTheme.typography.titleMedium, color = style.text)
                                    OutlinedButton(onClick = {
                                        vm.updateGuiDraft { cfg ->
                                            val nextIdx = cfg.widgets.size
                                            cfg.copy(
                                                widgets = cfg.widgets + DashboardWidgetConfig(
                                                    id = "w_custom_${UUID.randomUUID().toString().take(5)}",
                                                    type = "CUSTOM_BANNER",
                                                    label = "Custom Anime Banner ${nextIdx + 1}",
                                                    visible = true,
                                                    order = nextIdx,
                                                    widthUnits = 2,
                                                    heightDp = 150
                                                )
                                            )
                                        }
                                    }) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Widget")
                                    }
                                }
                            }
                            val sortedWidgets = draft.widgets.sortedBy { it.order }
                            itemsIndexed(sortedWidgets, key = { _, w -> w.id }) { idx, w ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(style.background.copy(alpha = 0.55f))
                                        .border(1.dp, style.border, RoundedCornerShape(12.dp))
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${w.label} (${w.type})", style = MaterialTheme.typography.titleMedium, color = style.text)
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    if (idx > 0) {
                                                        vm.updateGuiDraft { cfg ->
                                                            val list = cfg.widgets.sortedBy { it.order }.toMutableList()
                                                            val tmp = list[idx - 1]
                                                            list[idx - 1] = list[idx].copy(order = idx - 1)
                                                            list[idx] = tmp.copy(order = idx)
                                                            cfg.copy(widgets = list)
                                                        }
                                                    }
                                                },
                                                enabled = idx > 0
                                            ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = style.secondary) }
                                            IconButton(
                                                onClick = {
                                                    if (idx < sortedWidgets.lastIndex) {
                                                        vm.updateGuiDraft { cfg ->
                                                            val list = cfg.widgets.sortedBy { it.order }.toMutableList()
                                                            val tmp = list[idx + 1]
                                                            list[idx + 1] = list[idx].copy(order = idx + 1)
                                                            list[idx] = tmp.copy(order = idx)
                                                            cfg.copy(widgets = list)
                                                        }
                                                    }
                                                },
                                                enabled = idx < sortedWidgets.lastIndex
                                            ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = style.secondary) }
                                            IconButton(onClick = {
                                                vm.updateGuiDraft { cfg ->
                                                    cfg.copy(widgets = cfg.widgets.map { if (it.id == w.id) it.copy(visible = !it.visible) else it })
                                                }
                                            }) {
                                                Icon(
                                                    if (w.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                    contentDescription = "Toggle Visibility",
                                                    tint = if (w.visible) style.primary else style.mutedText
                                                )
                                            }
                                            if (w.type == "CUSTOM_BANNER") {
                                                IconButton(onClick = {
                                                    vm.updateGuiDraft { cfg -> cfg.copy(widgets = cfg.widgets.filterNot { it.id == w.id }) }
                                                }) { Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color(0xFFF43F5E)) }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Width: ${w.widthUnits} col", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                                        Slider(
                                            value = w.widthUnits.toFloat(),
                                            onValueChange = { v ->
                                                vm.updateGuiDraft { cfg ->
                                                    cfg.copy(widgets = cfg.widgets.map { if (it.id == w.id) it.copy(widthUnits = v.toInt()) else it })
                                                }
                                            },
                                            valueRange = 1f..3f,
                                            steps = 1,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text("H: ${w.heightDp}dp", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                                        Slider(
                                            value = w.heightDp.toFloat(),
                                            onValueChange = { v ->
                                                vm.updateGuiDraft { cfg ->
                                                    cfg.copy(widgets = cfg.widgets.map { if (it.id == w.id) it.copy(heightDp = v.toInt()) else it })
                                                }
                                            },
                                            valueRange = 120f..260f,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            item {
                                SliderControlRow(
                                    label = "Grid Spacing (${draft.theme.cardSpacingDp} dp)",
                                    value = draft.theme.cardSpacingDp.toFloat(),
                                    range = 6f..24f
                                ) { v -> vm.updateGuiDraft { it.copy(theme = it.theme.copy(cardSpacingDp = v.toInt())) } }
                                SliderControlRow(
                                    label = "Card Inner Padding (${draft.theme.cardPaddingDp} dp)",
                                    value = draft.theme.cardPaddingDp.toFloat(),
                                    range = 8f..26f
                                ) { v -> vm.updateGuiDraft { it.copy(theme = it.theme.copy(cardPaddingDp = v.toInt())) } }
                            }
                        }

                        // 2. WALLPAPERS & ARTWORK (ALL 11 SLOTS)
                        1 -> {
                            item {
                                Text("Artwork Slots (11 Customizable Slots)", style = MaterialTheme.typography.titleMedium, color = style.text)
                                Text("Choose downloaded offline anime artwork, browse online, or pick via Android Photo Picker.", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                            }
                            items(draft.artworkSlots, key = { it.slotKey }) { slot ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(style.background.copy(alpha = 0.55f))
                                        .border(1.dp, style.border, RoundedCornerShape(12.dp))
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(slot.label, style = MaterialTheme.typography.titleMedium, color = style.text)
                                            Text(
                                                if (slot.imageUri.isBlank()) "Default / Empty" else slot.imageUri.substringAfterLast('/'),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = style.mutedText,
                                                maxLines = 1
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    activeSlotKeyForPicker = slot.slotKey
                                                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Device", style = MaterialTheme.typography.labelSmall)
                                            }
                                            OutlinedButton(
                                                onClick = { vm.navigateTo("anime_gallery") },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text("Online", style = MaterialTheme.typography.labelSmall)
                                            }
                                            if (slot.imageUri.isNotBlank()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        vm.updateGuiDraft { cfg ->
                                                            cfg.copy(artworkSlots = cfg.artworkSlots.map {
                                                                if (it.slotKey == slot.slotKey) it.copy(imageUri = "", scale = 1f, offsetX = 0f, offsetY = 0f) else it
                                                            })
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) { Text("Clear", style = MaterialTheme.typography.labelSmall) }
                                            }
                                        }
                                    }

                                    if (downloadedArt.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            downloadedArt.take(6).forEach { art ->
                                                FilterChip(
                                                    selected = slot.imageUri == art.localPath,
                                                    onClick = {
                                                        vm.updateGuiDraft { cfg ->
                                                            cfg.copy(artworkSlots = cfg.artworkSlots.map {
                                                                if (it.slotKey == slot.slotKey) it.copy(imageUri = art.localPath) else it
                                                            })
                                                        }
                                                    },
                                                    label = { Text(art.title.take(16), style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("Fill", "Fit", "Crop").forEach { mode ->
                                            FilterChip(
                                                selected = slot.scaleMode == mode,
                                                onClick = {
                                                    vm.updateGuiDraft { cfg ->
                                                        cfg.copy(artworkSlots = cfg.artworkSlots.map {
                                                            if (it.slotKey == slot.slotKey) it.copy(scaleMode = mode) else it
                                                        })
                                                    }
                                                },
                                                label = { Text(mode) }
                                            )
                                        }
                                    }
                                    SliderControlRow("Opacity (${(slot.opacity * 100).toInt()}%)", slot.opacity, 0.1f..1.0f) { v ->
                                        vm.updateGuiDraft { cfg ->
                                            cfg.copy(artworkSlots = cfg.artworkSlots.map { if (it.slotKey == slot.slotKey) it.copy(opacity = v) else it })
                                        }
                                    }
                                    SliderControlRow("Scale (${String.format(java.util.Locale.US, "%.2f", slot.scale)}x)", slot.scale, 0.6f..2.0f) { v ->
                                        vm.updateGuiDraft { cfg ->
                                            cfg.copy(artworkSlots = cfg.artworkSlots.map { if (it.slotKey == slot.slotKey) it.copy(scale = v) else it })
                                        }
                                    }
                                }
                            }
                        }

                        // 3. CHARACTER ARTWORK & STARTUP SCREEN
                        2 -> {
                            item {
                                Text("Home Hero Character & Startup Screen", style = MaterialTheme.typography.titleMedium, color = style.text)
                                Spacer(Modifier.height(6.dp))
                                Text("Home Hero Character", style = MaterialTheme.typography.labelLarge, color = style.secondary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    com.example.draevx.engine.models.AnimeHeroCatalog.PRESETS.forEach { preset ->
                                        FilterChip(
                                            selected = settings.heroCharacterKey == preset.key,
                                            onClick = { vm.selectHeroCharacterPreset(preset.key, applyRecommendedTheme = false) },
                                            label = { Text(preset.label) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text("Startup Screen Background", style = MaterialTheme.typography.labelLarge, color = style.secondary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    com.example.draevx.engine.models.AnimeHeroCatalog.PRESETS.forEach { preset ->
                                        FilterChip(
                                            selected = settings.startupThemeKey == preset.key,
                                            onClick = { vm.selectStartupThemePreset(preset.key) },
                                            label = { Text(preset.label) }
                                        )
                                    }
                                }
                                ToggleRow("Enable Cinematic Anime Startup", settings.startupAnimationEnabled) { v ->
                                    vm.updateLauncherSettings { it.copy(startupAnimationEnabled = v) }
                                }
                                OutlinedButton(onClick = onReplayStartup) {
                                    Text("Preview Startup Animation")
                                }
                                Spacer(Modifier.height(10.dp))
                                Text("Character Framing & Positioning", style = MaterialTheme.typography.titleMedium, color = style.text)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Left", "Right", "Hidden").forEach { side ->
                                        FilterChip(
                                            selected = draft.effects.characterSide == side,
                                            onClick = { vm.updateGuiDraft { it.copy(effects = it.effects.copy(characterSide = side)) } },
                                            label = { Text(side) }
                                        )
                                    }
                                }
                                SliderControlRow("Character Scale (${String.format(java.util.Locale.US, "%.2f", draft.effects.characterScale)}x)", draft.effects.characterScale, 0.8f..1.4f) { v ->
                                    vm.updateGuiDraft { it.copy(effects = it.effects.copy(characterScale = v)) }
                                }
                                SliderControlRow("Horizontal Offset", draft.effects.characterOffsetX, -1f..1f) { v ->
                                    vm.updateGuiDraft { it.copy(effects = it.effects.copy(characterOffsetX = v)) }
                                }
                                SliderControlRow("Vertical Offset", draft.effects.characterOffsetY, -1f..1f) { v ->
                                    vm.updateGuiDraft { it.copy(effects = it.effects.copy(characterOffsetY = v)) }
                                }
                            }
                        }

                        // 4. COLORS & THEMES (ALL 7 EDITABLE PRESETS)
                        3 -> {
                            item {
                                Text("Theme Presets (All 7 Fully Editable)", style = MaterialTheme.typography.titleMedium, color = style.text)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GuiStudioConfig.THEME_PRESETS.forEach { preset ->
                                        FilterChip(
                                            selected = draft.theme.presetName == preset.presetName,
                                            onClick = { vm.updateGuiDraft { it.copy(theme = preset) } },
                                            label = { Text(preset.presetName) },
                                            leadingIcon = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(12.dp)
                                                        .clip(CircleShape)
                                                        .background(parseHexColor(preset.primaryHex))
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                            item {
                                ColorTokenEditor("Primary Color", draft.theme.primaryHex) { hex ->
                                    vm.updateGuiDraft { it.copy(theme = it.theme.copy(primaryHex = hex, presetName = "Custom Theme")) }
                                }
                                ColorTokenEditor("Secondary Color", draft.theme.secondaryHex) { hex ->
                                    vm.updateGuiDraft { it.copy(theme = it.theme.copy(secondaryHex = hex, presetName = "Custom Theme")) }
                                }
                                ColorTokenEditor("Accent Color", draft.theme.accentHex) { hex ->
                                    vm.updateGuiDraft { it.copy(theme = it.theme.copy(accentHex = hex, presetName = "Custom Theme")) }
                                }
                                ColorTokenEditor("Background Surface", draft.theme.backgroundHex) { hex ->
                                    vm.updateGuiDraft { it.copy(theme = it.theme.copy(backgroundHex = hex, presetName = "Custom Theme")) }
                                }
                                ColorTokenEditor("Card Surface", draft.theme.cardHex) { hex ->
                                    vm.updateGuiDraft { it.copy(theme = it.theme.copy(cardHex = hex, presetName = "Custom Theme")) }
                                }
                                ColorTokenEditor("Button Color", draft.theme.buttonHex) { hex ->
                                    vm.updateGuiDraft { it.copy(theme = it.theme.copy(buttonHex = hex, presetName = "Custom Theme")) }
                                }
                                ColorTokenEditor("Border Color", draft.theme.borderHex) { hex ->
                                    vm.updateGuiDraft { it.copy(theme = it.theme.copy(borderHex = hex, presetName = "Custom Theme")) }
                                }
                            }
                        }

                        // 5. CARDS & WIDGETS
                        4 -> {
                            item {
                                Text("Card Geometry & Widget Labels", style = MaterialTheme.typography.titleMedium, color = style.text)
                                SliderControlRow("Corner Radius (${draft.theme.cornerRadiusDp} dp)", draft.theme.cornerRadiusDp.toFloat(), 0f..30f) { v ->
                                    vm.updateGuiDraft { it.copy(theme = it.theme.copy(cornerRadiusDp = v.toInt())) }
                                }
                                SliderControlRow("Card Opacity (${(draft.theme.cardTransparency * 100).toInt()}%)", draft.theme.cardTransparency, 0.3f..0.98f) { v ->
                                    vm.updateGuiDraft { it.copy(theme = it.theme.copy(cardTransparency = v)) }
                                }
                                SliderControlRow("Border Width (${String.format(java.util.Locale.US, "%.1f", draft.theme.borderWidthDp)} dp)", draft.theme.borderWidthDp, 0f..3.5f) { v ->
                                    vm.updateGuiDraft { it.copy(theme = it.theme.copy(borderWidthDp = v)) }
                                }
                            }
                            items(draft.widgets, key = { "lbl_${it.id}" }) { w ->
                                OutlinedTextField(
                                    value = w.label,
                                    onValueChange = { txt ->
                                        vm.updateGuiDraft { cfg ->
                                            cfg.copy(widgets = cfg.widgets.map { if (it.id == w.id) it.copy(label = txt) else it })
                                        }
                                    },
                                    label = { Text("Label for ${w.type}") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // 6. NAVIGATION EDITOR
                        5 -> {
                            item {
                                Text("Navigation Sidebar Configuration", style = MaterialTheme.typography.titleMedium, color = style.text)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Left", "Right").forEach { pos ->
                                        FilterChip(
                                            selected = draft.navigation.sidebarPosition == pos,
                                            onClick = { vm.updateGuiDraft { it.copy(navigation = it.navigation.copy(sidebarPosition = pos)) } },
                                            label = { Text("$pos Sidebar") }
                                        )
                                    }
                                }
                                ToggleRow("Icon-Only Mode", draft.navigation.iconOnlyMode) { checked ->
                                    vm.updateGuiDraft { it.copy(navigation = it.navigation.copy(iconOnlyMode = checked)) }
                                }
                                SliderControlRow("Sidebar Width (${draft.navigation.sidebarWidthDp} dp)", draft.navigation.sidebarWidthDp.toFloat(), 72f..185f) { v ->
                                    vm.updateGuiDraft { it.copy(navigation = it.navigation.copy(sidebarWidthDp = v.toInt())) }
                                }
                                Text("Toggle Optional Sections (Home & Settings/Security are permanently protected)", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                            }
                            itemsIndexed(draft.navigation.itemOrder) { idx, navId ->
                                val isEssential = navId in GuiStudioConfig.ESSENTIAL_NAV_IDS
                                val isDisabled = navId in draft.navigation.disabledOptionalItems
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(style.background.copy(alpha = 0.5f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isEssential) {
                                            Icon(Icons.Default.Lock, contentDescription = "Essential", tint = style.secondary, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Text(navId.replace("_", " ").uppercase(), style = MaterialTheme.typography.labelMedium, color = style.text)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                if (idx > 0) {
                                                    vm.updateGuiDraft { cfg ->
                                                        val list = cfg.navigation.itemOrder.toMutableList()
                                                        val prev = list[idx - 1]
                                                        list[idx - 1] = list[idx]
                                                        list[idx] = prev
                                                        cfg.copy(navigation = cfg.navigation.copy(itemOrder = list))
                                                    }
                                                }
                                            },
                                            enabled = idx > 0
                                        ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp)) }
                                        Switch(
                                            checked = !isDisabled,
                                            enabled = !isEssential,
                                            onCheckedChange = { enable ->
                                                vm.updateGuiDraft { cfg ->
                                                    val next = cfg.navigation.disabledOptionalItems.toMutableSet()
                                                    if (enable) next.remove(navId) else next.add(navId)
                                                    cfg.copy(navigation = cfg.navigation.copy(disabledOptionalItems = next))
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // 7. TYPOGRAPHY
                        6 -> {
                            item {
                                Text("Bundled Local Font Families", style = MaterialTheme.typography.titleMedium, color = style.text)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GuiStudioConfig.FONT_FAMILIES.forEach { fam ->
                                        FilterChip(
                                            selected = draft.theme.fontFamilyKey == fam,
                                            onClick = { vm.updateGuiDraft { it.copy(theme = it.theme.copy(fontFamilyKey = fam)) } },
                                            label = { Text(fam) }
                                        )
                                    }
                                }
                                SliderControlRow("Font Scale (${(draft.theme.fontScale * 100).toInt()}%)", draft.theme.fontScale, 0.85f..1.30f) { v ->
                                    vm.updateGuiDraft { it.copy(theme = it.theme.copy(fontScale = v)) }
                                }
                                Text("Font Weight", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Normal", "Medium", "SemiBold", "Bold").forEach { w ->
                                        FilterChip(
                                            selected = draft.theme.fontWeightKey == w,
                                            onClick = { vm.updateGuiDraft { it.copy(theme = it.theme.copy(fontWeightKey = w)) } },
                                            label = { Text(w) }
                                        )
                                    }
                                }
                                Text("Icon Style", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Filled", "Outlined").forEach { ic ->
                                        FilterChip(
                                            selected = draft.theme.iconStyle == ic,
                                            onClick = { vm.updateGuiDraft { it.copy(theme = it.theme.copy(iconStyle = ic)) } },
                                            label = { Text(ic) }
                                        )
                                    }
                                }
                            }
                        }

                        // 8. EFFECTS, MOTION & BACKDROP ATMOSPHERE
                        7 -> {
                            item {
                                Text("Visual Effects, Motion & Thermal Safety", style = MaterialTheme.typography.titleMedium, color = style.text)
                                ToggleRow("Reduced Motion (Disable Particles & Transitions)", settings.reducedMotionEnabled) { v ->
                                    vm.updateLauncherSettings { it.copy(reducedMotionEnabled = v) }
                                }
                                ToggleRow("Subtle Ambient Particles", draft.effects.animatedWallpaperEnabled) { v ->
                                    vm.updateGuiDraft { it.copy(effects = it.effects.copy(animatedWallpaperEnabled = v)) }
                                }
                                ToggleRow("Smooth Screen Transitions", draft.effects.smoothTransitionsEnabled) { v ->
                                    vm.updateGuiDraft { it.copy(effects = it.effects.copy(smoothTransitionsEnabled = v)) }
                                }
                                ToggleRow("Accent Glow Borders (Optional)", draft.effects.neonGlowEnabled) { v ->
                                    vm.updateGuiDraft { it.copy(effects = it.effects.copy(neonGlowEnabled = v)) }
                                }
                                SliderControlRow("Backdrop Blur (${settings.wallpaperBlurDp.toInt()} dp)", settings.wallpaperBlurDp, 0f..20f) { v ->
                                    vm.updateLauncherSettings { it.copy(wallpaperBlurDp = v) }
                                }
                                SliderControlRow("Backdrop Brightness (${(settings.wallpaperBrightness * 100).toInt()}%)", settings.wallpaperBrightness, 0.5f..1.30f) { v ->
                                    vm.updateLauncherSettings { it.copy(wallpaperBrightness = v) }
                                }
                                SliderControlRow("Backdrop Overlay Opacity (${(settings.wallpaperOverlayOpacity * 100).toInt()}%)", settings.wallpaperOverlayOpacity, 0.20f..0.85f) { v ->
                                    vm.updateLauncherSettings { it.copy(wallpaperOverlayOpacity = v) }
                                }
                            }
                        }

                        // 9. PRESETS & PROFILES
                        8 -> {
                            item {
                                Text("Save As New Named GUI Profile", style = MaterialTheme.typography.titleMedium, color = style.text)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = newProfileName,
                                        onValueChange = { newProfileName = it },
                                        placeholder = { Text("e.g., Sakura Night Layout") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            if (newProfileName.isNotBlank()) {
                                                vm.applyGuiDraft(saveAsNewName = newProfileName)
                                                newProfileName = ""
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = style.button)
                                    ) { Text("Save Profile") }
                                }
                            }
                            items(profiles, key = { it.id }) { prof ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (prof.isActive) style.primary.copy(alpha = 0.22f) else style.background.copy(alpha = 0.5f))
                                        .border(1.dp, if (prof.isActive) style.primary else style.border, RoundedCornerShape(10.dp))
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(prof.name, style = MaterialTheme.typography.titleMedium, color = style.text)
                                        Text("Base: ${prof.presetBase}", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (!prof.isActive) {
                                            OutlinedButton(onClick = { vm.switchGuiProfile(prof) }) { Text("Load") }
                                        } else {
                                            StatusPill("ACTIVE", Color(0xFF34D399))
                                        }
                                        IconButton(onClick = { vm.duplicateGuiProfile(prof) }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate")
                                        }
                                        IconButton(onClick = { vm.deleteGuiProfile(prof) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF43F5E))
                                        }
                                    }
                                }
                            }
                        }

                        // 10. IMPORT / EXPORT
                        else -> {
                            item {
                                val exported = remember(draft) { vm.exportActiveGuiJson() }
                                Text("Export / Import GUI Profile JSON", style = MaterialTheme.typography.titleMedium, color = style.text)
                                OutlinedButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("DRAEVX GUI Layout", exported))
                                    vm.showToast("Copied layout JSON to clipboard")
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy Active Profile JSON")
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF06050B))
                                        .padding(8.dp)
                                ) {
                                    Text(exported.take(650), style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = importJsonText,
                                    onValueChange = { importJsonText = it },
                                    label = { Text("Paste DRAEVX Layout JSON to Import") },
                                    minLines = 3,
                                    maxLines = 5,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        if (vm.importGuiJson(importJsonText)) {
                                            importJsonText = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = style.button)
                                ) { Text("Validate & Import Layout") }
                            }
                        }
                    }
                }
            }

            // Pane 3: Live Mini Preview reflecting draft instantly!
            DraevxDynamicTheme(guiConfig = draft) {
                val previewStyle = LocalDraevxStyle.current
                Column(
                    modifier = Modifier
                        .weight(0.85f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(previewStyle.background)
                        .border(1.5.dp, previewStyle.primary.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("LIVE PREVIEW", style = MaterialTheme.typography.labelMedium, color = previewStyle.secondary)
                        StatusPill(draft.theme.presetName, previewStyle.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (draft.navigation.sidebarPosition == "Left") {
                            MiniNavBarPreview(draft.navigation.iconOnlyMode, previewStyle.primary, previewStyle.cardBase)
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(previewStyle.cardSpacing / 2)
                        ) {
                            draft.widgets.filter { it.visible }.sortedBy { it.order }.take(4).forEach { w ->
                                DraevxGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    accentBorder = w.type == "HERO_PLAY",
                                    contentPadding = 8.dp
                                ) {
                                    Text(w.label, style = MaterialTheme.typography.titleMedium, color = previewStyle.text, maxLines = 1)
                                    Text(
                                        "${w.type} • ${w.widthUnits}col • ${w.heightDp}dp",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = previewStyle.mutedText
                                    )
                                }
                            }
                        }
                        if (draft.navigation.sidebarPosition == "Right") {
                            MiniNavBarPreview(draft.navigation.iconOnlyMode, previewStyle.primary, previewStyle.cardBase)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Font: ${draft.theme.fontFamilyKey} • Radius: ${draft.theme.cornerRadiusDp}dp • Alpha: ${(draft.theme.cardTransparency * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = previewStyle.mutedText
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniNavBarPreview(iconOnly: Boolean, primary: Color, cardBg: Color) {
    Column(
        modifier = Modifier
            .width(if (iconOnly) 24.dp else 44.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .background(cardBg.copy(alpha = 0.85f))
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        repeat(5) { idx ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (idx == 0) primary else primary.copy(alpha = 0.25f))
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorTokenEditor(
    label: String,
    currentHex: String,
    onSelectHex: (String) -> Unit
) {
    val style = LocalDraevxStyle.current
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = style.text)
            Text(currentHex, style = MaterialTheme.typography.labelSmall, color = style.secondary)
        }
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            COLOR_SWATCHES.forEach { hex ->
                val selected = hex.equals(currentHex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(parseHexColor(hex))
                        .border(if (selected) 2.5.dp else 1.dp, if (selected) Color.White else style.border, CircleShape)
                        .clickable { onSelectHex(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun SliderControlRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val style = LocalDraevxStyle.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = style.text)
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val style = LocalDraevxStyle.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = style.text, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
