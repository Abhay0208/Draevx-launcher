package com.example.draevx.ui.screens.settings

import android.media.AudioManager
import android.view.SoundEffectConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.core.preferences.DraevxAdvancedConfig
import com.example.draevx.engine.models.TouchButtonConfig
import com.example.draevx.engine.models.TouchControlPresets
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.theme.LocalDraevxStyle
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

// =============================================================================
// 7. CONTROLS & INPUT SETTINGS
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ControlsInputSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val cfg by vm.advancedConfig.collectAsState()
    val settings by vm.settings.collectAsState()

    var editingAction by remember { mutableStateOf<String?>(null) }
    var editingBinding by remember { mutableStateOf("") }

    val exportTouchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(vm.exportTouchLayoutJson().toByteArray(Charsets.UTF_8))
                }
                vm.showToast("Exported control layout profile JSON")
            }.onFailure { vm.showToast("Export failed: ${it.message}") }
        }
    }

    val importTouchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (!vm.importTouchLayoutJson(raw)) {
                    vm.showToast("Invalid control profile JSON")
                }
            }.onFailure { vm.showToast("Import failed: ${it.message}") }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Visual Custom Controls Editor",
                subtitle = "Position, resize, rotate, color-code buttons & configure advanced joystick settings across 8 built-in profiles and per-instance layouts.",
                badge = "LIVE MULTI-TOUCH",
                badgeColor = style.secondary
            ) {
                Button(
                    onClick = { vm.openControlsEditor(null) },
                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                    modifier = Modifier.testTag("settings_controls_customize_btn")
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Customize Controls")
                }
            }
        }

        item {
            SettingSectionCard(title = "Active Input Devices") {
                SettingToggleRow(
                    title = "Touch Controls Overlay",
                    description = "Enable on-screen touch HUD during Minecraft sessions.",
                    checked = cfg.touchControlsEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(touchControlsEnabled = v) } }

                SettingToggleRow(
                    title = "Hardware Keyboard Support",
                    description = "Accept physical USB/Bluetooth keyboard key events.",
                    checked = cfg.keyboardEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(keyboardEnabled = v) } }

                SettingToggleRow(
                    title = "Mouse & Trackpad Support",
                    description = "Capture external mouse pointer movement and clicks.",
                    checked = cfg.mouseEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(mouseEnabled = v) } }

                SettingToggleRow(
                    title = "Gamepad / Controller Support",
                    description = "Map Android Bluetooth/USB gamepads (Xbox, DualSense, Switch Pro) to Minecraft actions.",
                    checked = cfg.controllerEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(controllerEnabled = v) } }
            }
        }

        item {
            SettingSectionCard(title = "Sensitivity & Pointer Response") {
                SettingSliderRow(
                    title = "Mouse Sensitivity",
                    valueLabel = "${String.format(Locale.US, "%.2f", settings.mouseSensitivity)}x",
                    description = "Pointer look speed in camera & inventory views.",
                    value = settings.mouseSensitivity,
                    range = 0.25f..3.0f,
                    onReset = { vm.updateLauncherSettings { it.copy(mouseSensitivity = 1.0f) } }
                ) { v -> vm.updateLauncherSettings { it.copy(mouseSensitivity = v) } }

                SettingSliderRow(
                    title = "Scroll Wheel Sensitivity",
                    valueLabel = "${String.format(Locale.US, "%.2f", settings.scrollSensitivity)}x",
                    description = "Hotbar cycling and list scroll multiplier.",
                    value = settings.scrollSensitivity,
                    range = 0.25f..3.0f,
                    onReset = { vm.updateLauncherSettings { it.copy(scrollSensitivity = 1.0f) } }
                ) { v -> vm.updateLauncherSettings { it.copy(scrollSensitivity = v) } }

                SettingSliderRow(
                    title = "Controller Stick Sensitivity",
                    valueLabel = "${String.format(Locale.US, "%.2f", cfg.controllerSensitivity)}x",
                    description = "Right analog stick camera turn speed.",
                    value = cfg.controllerSensitivity,
                    range = 0.25f..3.0f,
                    onReset = { vm.updateAdvancedConfig { it.copy(controllerSensitivity = 1.0f) } }
                ) { v -> vm.updateAdvancedConfig { it.copy(controllerSensitivity = v) } }

                SettingToggleRow(
                    title = "Invert Mouse Y-Axis",
                    description = "Written directly to Minecraft options.txt (invertYMouse).",
                    checked = cfg.invertMouseY
                ) { v -> vm.updateAdvancedConfig { it.copy(invertMouseY = v) } }

                SettingToggleRow(
                    title = "Mouse Acceleration",
                    description = "Scale look delta dynamically with rapid flick movements.",
                    checked = cfg.mouseAccelerationEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(mouseAccelerationEnabled = v) } }
            }
        }

        item {
            SettingSectionCard(
                title = "Controller Button Mapping",
                subtitle = "Tap any action to rebind its gamepad button."
            ) {
                cfg.controllerButtonMappings.forEach { (action, buttonCode) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(style.cardBase.copy(alpha = 0.5f))
                            .clickable {
                                editingAction = action
                                editingBinding = buttonCode
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(action, style = MaterialTheme.typography.bodyMedium, color = style.text)
                        StatusPill(buttonCode, style.secondary)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { importTouchLauncher.launch(arrayOf("application/json", "text/*")) }) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import Control Profile")
                    }
                    OutlinedButton(onClick = { exportTouchLauncher.launch("draevx_controls.json") }) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export Control Profile")
                    }
                    OutlinedButton(onClick = {
                        vm.updateAdvancedConfig { it.copy(controllerButtonMappings = DraevxAdvancedConfig.DEFAULT_CONTROLLER_MAPPINGS) }
                        vm.showToast("Reset controller mappings to defaults")
                    }) { Text("Reset Mappings") }
                }
            }
        }
    }

    editingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { editingAction = null },
            title = { Text("Rebind '$action'") },
            text = {
                OutlinedTextField(
                    value = editingBinding,
                    onValueChange = { editingBinding = it.uppercase().take(24) },
                    label = { Text("Gamepad Button (e.g. BUTTON_A, TRIGGER_R2)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val clean = editingBinding.trim().ifBlank { "BUTTON_A" }
                    vm.updateAdvancedConfig { c ->
                        val next = LinkedHashMap(c.controllerButtonMappings).apply { put(action, clean) }
                        c.copy(controllerButtonMappings = next)
                    }
                    editingAction = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingAction = null }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// 8. KEYBOARD & MOUSE SETTINGS
// =============================================================================

@Composable
internal fun KeyboardMouseSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val cfg by vm.advancedConfig.collectAsState()
    val settings by vm.settings.collectAsState()
    var editingKeyAction by remember { mutableStateOf<String?>(null) }
    var editingKeyValue by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(title = "Mouse Cursor & Pointer") {
                SettingSliderRow(
                    title = "Virtual Cursor Scale",
                    valueLabel = "${(settings.mouseCursorSize * 100).toInt()}%",
                    description = "Adjust on-screen pointer cursor size for inventories and menus.",
                    value = settings.mouseCursorSize,
                    range = 0.5f..2.0f,
                    onReset = { vm.updateLauncherSettings { it.copy(mouseCursorSize = 1.0f) } }
                ) { v -> vm.updateLauncherSettings { it.copy(mouseCursorSize = v) } }

                SettingSliderRow(
                    title = "Mouse Sensitivity",
                    valueLabel = "${String.format(Locale.US, "%.2f", settings.mouseSensitivity)}x",
                    description = "Horizontal and vertical look speed.",
                    value = settings.mouseSensitivity,
                    range = 0.25f..3.0f,
                    onReset = { vm.updateLauncherSettings { it.copy(mouseSensitivity = 1.0f) } }
                ) { v -> vm.updateLauncherSettings { it.copy(mouseSensitivity = v) } }

                SettingSliderRow(
                    title = "Scroll Sensitivity",
                    valueLabel = "${String.format(Locale.US, "%.2f", settings.scrollSensitivity)}x",
                    description = "Mouse wheel hotbar and scroll speed.",
                    value = settings.scrollSensitivity,
                    range = 0.25f..3.0f,
                    onReset = { vm.updateLauncherSettings { it.copy(scrollSensitivity = 1.0f) } }
                ) { v -> vm.updateLauncherSettings { it.copy(scrollSensitivity = v) } }

                SettingToggleRow(
                    title = "Always Show Virtual Mouse Cursor",
                    description = "Keep software pointer visible even when no physical mouse is attached.",
                    checked = settings.virtualMouseAlwaysOn
                ) { v -> vm.updateLauncherSettings { it.copy(virtualMouseAlwaysOn = v) } }

                SettingToggleRow(
                    title = "Invert Mouse Y",
                    description = "Flip vertical mouse look direction.",
                    checked = cfg.invertMouseY
                ) { v -> vm.updateAdvancedConfig { it.copy(invertMouseY = v) } }

                SettingToggleRow(
                    title = "Mouse Acceleration",
                    description = "Enable velocity-based pointer acceleration.",
                    checked = cfg.mouseAccelerationEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(mouseAccelerationEnabled = v) } }
            }
        }

        item {
            SettingSectionCard(
                title = "Keyboard Keybindings",
                subtitle = "Tap any Minecraft action below to customize its physical keyboard key."
            ) {
                cfg.keyMappings.forEach { (action, keyCode) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(style.cardBase.copy(alpha = 0.5f))
                            .clickable {
                                editingKeyAction = action
                                editingKeyValue = keyCode
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(action, style = MaterialTheme.typography.bodyMedium, color = style.text)
                        StatusPill(keyCode, style.primary)
                    }
                }
                OutlinedButton(onClick = {
                    vm.updateAdvancedConfig { it.copy(keyMappings = DraevxAdvancedConfig.DEFAULT_KEY_MAPPINGS) }
                    vm.showToast("Restored default WASD Minecraft keybindings")
                }) { Text("Reset Keybindings to Default") }
            }
        }
    }

    editingKeyAction?.let { action ->
        AlertDialog(
            onDismissRequest = { editingKeyAction = null },
            title = { Text("Bind Key for '$action'") },
            text = {
                OutlinedTextField(
                    value = editingKeyValue,
                    onValueChange = { editingKeyValue = it.uppercase().take(20) },
                    label = { Text("Key Name (e.g. KEY_W, KEY_SPACE, KEY_F5)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val clean = editingKeyValue.trim().ifBlank { "KEY_UNKNOWN" }
                    vm.updateAdvancedConfig { c ->
                        val next = LinkedHashMap(c.keyMappings).apply { put(action, clean) }
                        c.copy(keyMappings = next)
                    }
                    editingKeyAction = null
                }) { Text("Save Binding") }
            },
            dismissButton = { TextButton(onClick = { editingKeyAction = null }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// 9. TOUCH CONTROLS STUDIO (VISUAL EDITOR + PRESETS + PROFILES + TEST MODE)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TouchControlsStudioPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val cfg by vm.advancedConfig.collectAsState()
    val settings by vm.settings.collectAsState()
    val allProfiles by vm.touchLayouts.collectAsState()
    val activeLayout by vm.activeTouchLayout.collectAsState()

    var presetName by remember(activeLayout?.id) { mutableStateOf(activeLayout?.presetType ?: "Classic") }
    var buttons by remember(activeLayout?.id) {
        mutableStateOf(TouchControlPresets.fromJsonSafe(activeLayout?.buttonsJson))
    }
    var selectedBtnId by remember { mutableStateOf<String?>(null) }
    var testMode by remember { mutableStateOf(false) }
    var lastTestFeedback by remember { mutableStateOf("Tap any touch button in Test Mode to verify responsiveness.") }
    var showNewProfileDialog by remember { mutableStateOf(false) }
    var newProfileName by remember { mutableStateOf("") }

    LaunchedEffect(activeLayout?.id) {
        buttons = TouchControlPresets.fromJsonSafe(activeLayout?.buttonsJson)
        presetName = activeLayout?.presetType ?: "Classic"
    }

    val exportLayoutLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(vm.exportTouchLayoutJson().toByteArray(Charsets.UTF_8))
                }
                vm.showToast("Exported Custom Controls profile JSON")
            }.onFailure { vm.showToast("Export failed: ${it.message}") }
        }
    }

    val importLayoutLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (!vm.importTouchLayoutJson(raw)) {
                    vm.showToast("Could not parse Touch Control JSON")
                }
            }.onFailure { vm.showToast("Import failed: ${it.message}") }
        }
    }

    val selectedBtn = buttons.find { it.id == selectedBtnId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Saved Profiles + Presets + Test Mode Toggle
        item {
            SettingSectionCard(
                title = "Touch Controls Studio",
                subtitle = if (testMode) lastTestFeedback else "Open the Full-Screen Visual Custom Controls Editor for Joystick tuning, 8 profiles, alignment, rotation & multi-touch test mode.",
                badge = if (testMode) "TEST MODE" else "EDIT MODE",
                badgeColor = if (testMode) Color(0xFF34D399) else style.primary
            ) {
                Button(
                    onClick = { vm.openControlsEditor(null) },
                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                    modifier = Modifier.testTag("touch_studio_customize_controls_btn")
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Customize Controls (Full-Screen Editor)")
                }
                // Saved Profiles Bar
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    allProfiles.forEach { profile ->
                        FilterChip(
                            selected = profile.isActive,
                            onClick = { vm.switchTouchProfile(profile) },
                            label = { Text(profile.name) }
                        )
                    }
                    OutlinedButton(
                        onClick = { showNewProfileDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Profile", style = MaterialTheme.typography.labelSmall)
                    }
                    if (allProfiles.size > 1 && activeLayout != null) {
                        OutlinedButton(
                            onClick = { vm.deleteTouchProfile(activeLayout!!) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFFFB7185))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFB7185))
                        }
                    }
                }

                // Built-In Presets (Classic, Compact, PvP, Survival, Custom)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Classic", "Compact", "PvP", "Survival", "Custom").forEach { preset ->
                        FilterChip(
                            selected = presetName == preset,
                            onClick = {
                                presetName = preset
                                if (preset != "Custom") {
                                    buttons = TouchControlPresets.buttonsForPreset(preset)
                                }
                            },
                            label = { Text(preset) }
                        )
                    }
                }

                // Toolbar Actions
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(
                        onClick = { testMode = !testMode },
                        colors = ButtonDefaults.buttonColors(containerColor = if (testMode) Color(0xFF10B981) else style.secondary),
                        modifier = Modifier.testTag("touch_studio_test_mode_btn")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (testMode) "Exit Test Mode" else "Test Mode")
                    }
                    if (!testMode) {
                        OutlinedButton(onClick = {
                            val newId = "btn_${UUID.randomUUID().toString().take(5)}"
                            val added = TouchButtonConfig(newId, "KEY", "KEY_G", 0.50f, 0.45f, 54, 54, cfg.touchGlobalOpacity, "Rounded")
                            buttons = buttons + added
                            selectedBtnId = newId
                            presetName = "Custom"
                        }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Button")
                        }
                    }
                    Button(
                        onClick = {
                            vm.saveTouchControlLayout(
                                buttons = buttons,
                                presetName = presetName,
                                mouseSens = settings.mouseSensitivity,
                                scrollSens = settings.scrollSensitivity,
                                virtualMouse = settings.virtualMouseAlwaysOn,
                                controllerSupport = cfg.controllerEnabled
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Layout")
                    }
                    OutlinedButton(onClick = { importLayoutLauncher.launch(arrayOf("application/json", "text/*")) }) {
                        Text("Import JSON")
                    }
                    OutlinedButton(onClick = { exportLayoutLauncher.launch("draevx_touch_layout.json") }) {
                        Text("Export JSON")
                    }
                }
            }
        }

        // Interactive Landscape Touch Canvas
        item {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(style.background.copy(alpha = 0.85f))
                    .border(
                        width = 1.5.dp,
                        color = if (testMode) Color(0xFF34D399) else style.primary.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .testTag("touch_studio_canvas")
            ) {
                val density = LocalDensity.current
                val canvasW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val canvasH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                Text(
                    text = if (testMode) "LIVE TEST MODE — TAP BUTTONS" else "LANDSCAPE HUD CANVAS — DRAG TO MOVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = style.mutedText.copy(alpha = 0.55f),
                    modifier = Modifier.align(Alignment.Center)
                )

                buttons.forEach { btn ->
                    val widthPx = with(density) { btn.widthDp.dp.toPx() }
                    val heightPx = with(density) { btn.heightDp.dp.toPx() }
                    val offsetX = (btn.xFraction * canvasW - widthPx / 2f).coerceIn(0f, (canvasW - widthPx).coerceAtLeast(0f))
                    val offsetY = (btn.yFraction * canvasH - heightPx / 2f).coerceIn(0f, (canvasH - heightPx).coerceAtLeast(0f))
                    val isSelected = !testMode && btn.id == selectedBtnId
                    val btnShape = when (btn.shape) {
                        "Circle" -> CircleShape
                        "Square" -> RoundedCornerShape(4.dp)
                        else -> RoundedCornerShape(12.dp)
                    }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                            .size(width = btn.widthDp.dp, height = btn.heightDp.dp)
                            .clip(btnShape)
                            .background(
                                (if (isSelected) style.accent else style.primary).copy(
                                    alpha = (btn.opacity * cfg.touchGlobalOpacity).coerceIn(0.2f, 0.96f)
                                )
                            )
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.45f),
                                shape = btnShape
                            )
                            .clickable {
                                if (testMode) {
                                    lastTestFeedback = "Triggered '${btn.label}' → ${btn.keyBinding} (pos ${(btn.xFraction * 100).toInt()}%, ${(btn.yFraction * 100).toInt()}%)"
                                } else {
                                    selectedBtnId = btn.id
                                }
                            }
                            .pointerInput(btn.id, testMode) {
                                if (!testMode) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        selectedBtnId = btn.id
                                        presetName = "Custom"
                                        buttons = buttons.map { item ->
                                            if (item.id == btn.id) {
                                                item.copy(
                                                    xFraction = (item.xFraction + dragAmount.x / canvasW).coerceIn(0.05f, 0.95f),
                                                    yFraction = (item.yFraction + dragAmount.y / canvasH).coerceIn(0.08f, 0.92f)
                                                )
                                            } else item
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(btn.label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                    }
                }
            }
        }

        // Selected Button Inspector (Resize, Opacity, Shape, Label, Remove)
        if (selectedBtn != null && !testMode) {
            item {
                SettingSectionCard(
                    title = "Selected Button: ${selectedBtn.label} (${selectedBtn.keyBinding})",
                    subtitle = "Fine-tune size, transparency, shape, label, or remove button."
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = selectedBtn.label,
                            onValueChange = { txt ->
                                buttons = buttons.map { if (it.id == selectedBtn.id) it.copy(label = txt.take(6)) else it }
                            },
                            label = { Text("Label") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = selectedBtn.keyBinding,
                            onValueChange = { txt ->
                                buttons = buttons.map { if (it.id == selectedBtn.id) it.copy(keyBinding = txt.uppercase().take(18)) else it }
                            },
                            label = { Text("Keycode") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            buttons = buttons.filterNot { it.id == selectedBtn.id }
                            selectedBtnId = null
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove button", tint = Color(0xFFFB7185))
                        }
                    }

                    SettingSliderRow(
                        title = "Button Size",
                        valueLabel = "${selectedBtn.widthDp} dp",
                        description = "Touch target size for this control.",
                        value = selectedBtn.widthDp.toFloat(),
                        range = 38f..96f
                    ) { v ->
                        val sz = v.toInt()
                        buttons = buttons.map { if (it.id == selectedBtn.id) it.copy(widthDp = sz, heightDp = sz) else it }
                    }

                    SettingSliderRow(
                        title = "Button Opacity",
                        valueLabel = "${(selectedBtn.opacity * 100).toInt()}%",
                        description = "Per-button overlay visibility.",
                        value = selectedBtn.opacity,
                        range = 0.25f..1.0f
                    ) { v ->
                        buttons = buttons.map { if (it.id == selectedBtn.id) it.copy(opacity = v) else it }
                    }

                    SettingChoiceRow(
                        title = "Button Shape",
                        description = "Visual icon silhouette.",
                        options = listOf("Circle", "Rounded", "Square"),
                        selected = selectedBtn.shape,
                        onSelect = { shape ->
                            buttons = buttons.map { if (it.id == selectedBtn.id) it.copy(shape = shape) else it }
                        }
                    )
                }
            }
        }

        // Global Touch Spacing & Opacity
        item {
            SettingSectionCard(title = "Global Touch Layout Options") {
                SettingSliderRow(
                    title = "Global Touch Opacity",
                    valueLabel = "${(cfg.touchGlobalOpacity * 100).toInt()}%",
                    description = "Master opacity multiplier applied across all HUD buttons.",
                    value = cfg.touchGlobalOpacity,
                    range = 0.25f..1.0f
                ) { v -> vm.updateAdvancedConfig { it.copy(touchGlobalOpacity = v) } }

                SettingSliderRow(
                    title = "Button Spacing Grid",
                    valueLabel = "${cfg.touchButtonSpacingDp} dp",
                    description = "Default spacing between generated touch cluster buttons.",
                    value = cfg.touchButtonSpacingDp.toFloat(),
                    range = 0f..24f
                ) { v -> vm.updateAdvancedConfig { it.copy(touchButtonSpacingDp = v.toInt()) } }
            }
        }
    }

    if (showNewProfileDialog) {
        AlertDialog(
            onDismissRequest = { showNewProfileDialog = false },
            title = { Text("Create Touch Control Profile") },
            text = {
                OutlinedTextField(
                    value = newProfileName,
                    onValueChange = { newProfileName = it.take(28) },
                    label = { Text("Profile Name (e.g. Bedwars 4-Finger)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.createTouchProfile(newProfileName, presetName, buttons)
                    newProfileName = ""
                    showNewProfileDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewProfileDialog = false }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// 10. AUDIO SETTINGS (VOLUMES, UI SOUNDS, REAL ANDROID AUDIO OUTPUTS)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AudioSettingsPanel(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val cfg by vm.advancedConfig.collectAsState()
    val outputs by vm.audioOutputs.collectAsState()
    val view = LocalView.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            SettingSectionCard(
                title = "Volume Mixer",
                subtitle = "Synced directly to Minecraft options.txt sound categories when launching."
            ) {
                SettingToggleRow(
                    title = "Mute Launcher & Game Master Audio",
                    description = "Silences launcher feedback and sets Minecraft master volume to 0%.",
                    checked = cfg.muteLauncherAudio
                ) { v -> vm.updateAdvancedConfig { it.copy(muteLauncherAudio = v) } }

                SettingSliderRow(
                    title = "Master Volume",
                    valueLabel = "${(cfg.masterVolume * 100).toInt()}%",
                    description = "Overall Minecraft & launcher volume.",
                    value = cfg.masterVolume,
                    range = 0f..1f,
                    onReset = { vm.updateAdvancedConfig { it.copy(masterVolume = 0.85f) } }
                ) { v -> vm.updateAdvancedConfig { it.copy(masterVolume = v) } }

                SettingSliderRow(
                    title = "Music Volume",
                    valueLabel = "${(cfg.musicVolume * 100).toInt()}%",
                    description = "In-game soundtrack and ambient music level.",
                    value = cfg.musicVolume,
                    range = 0f..1f,
                    onReset = { vm.updateAdvancedConfig { it.copy(musicVolume = 0.55f) } }
                ) { v -> vm.updateAdvancedConfig { it.copy(musicVolume = v) } }

                SettingSliderRow(
                    title = "Sound Effects (SFX) Volume",
                    valueLabel = "${(cfg.sfxVolume * 100).toInt()}%",
                    description = "Blocks, combat, mobs, and UI clicks.",
                    value = cfg.sfxVolume,
                    range = 0f..1f,
                    onReset = { vm.updateAdvancedConfig { it.copy(sfxVolume = 0.85f) } }
                ) { v -> vm.updateAdvancedConfig { it.copy(sfxVolume = v) } }

                SettingToggleRow(
                    title = "Launcher UI Sounds",
                    description = "Play Android haptic/click sound cues when interacting with launcher controls.",
                    checked = cfg.uiSoundsEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(uiSoundsEnabled = v) } }

                SettingToggleRow(
                    title = "Ambient Background Music Preference",
                    description = "Store preference for launcher ambient soundtrack (respects Mute setting).",
                    checked = cfg.backgroundMusicEnabled
                ) { v -> vm.updateAdvancedConfig { it.copy(backgroundMusicEnabled = v) } }

                OutlinedButton(
                    onClick = {
                        if (!cfg.muteLauncherAudio && cfg.uiSoundsEnabled) {
                            view.playSoundEffect(SoundEffectConstants.CLICK)
                            vm.showToast("Played Android UI audio cue")
                        } else {
                            vm.showToast("Audio is currently muted or UI sounds are disabled")
                        }
                    }
                ) {
                    Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test UI Audio Cue")
                }
            }
        }

        item {
            SettingSectionCard(
                title = "Detected Android Audio Output Devices",
                subtitle = "Live hardware routing devices queried from Android AudioManager."
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = { vm.refreshAudioOutputs() }) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Refresh Outputs")
                    }
                }
                outputs.forEach { dev ->
                    val sel = cfg.audioOutputPreference == dev.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) style.primary.copy(alpha = 0.2f) else style.cardBase.copy(alpha = 0.5f))
                            .border(1.dp, if (sel) style.primary else style.subtleStrokeColor, RoundedCornerShape(10.dp))
                            .clickable { vm.updateAdvancedConfig { it.copy(audioOutputPreference = dev.id) } }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(dev.label, style = MaterialTheme.typography.bodyMedium, color = style.text)
                            Text("Route type: ${dev.typeName}", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                        }
                        StatusPill(if (sel) "SELECTED" else "CONNECTED", if (sel) style.primary else Color(0xFF34D399))
                    }
                }
            }
        }
    }
}
