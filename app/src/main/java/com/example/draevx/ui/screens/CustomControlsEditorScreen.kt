package com.example.draevx.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.engine.controls.ControlBehavior
import com.example.draevx.engine.controls.ControlElementConfig
import com.example.draevx.engine.controls.ControlElementType
import com.example.draevx.engine.controls.ControlLayoutValidator
import com.example.draevx.engine.controls.CustomControlProfileCatalog
import com.example.draevx.engine.controls.CustomControlsCodec
import com.example.draevx.engine.controls.JoystickConfig
import com.example.draevx.engine.controls.MinecraftActionCatalog
import com.example.draevx.engine.minecraft.AndroidGameInputBridge
import com.example.draevx.ui.components.DraevxGlassCard
import com.example.draevx.ui.components.MinecraftMultiTouchOverlay
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.components.controlIconForKey
import com.example.draevx.ui.components.controlShapeForName
import com.example.draevx.ui.theme.LocalDraevxStyle
import com.example.draevx.ui.theme.parseHexColor
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private enum class AspectRatioPreview(val label: String, val ratio: Float?) {
    NATIVE("Device", null),
    PHONE_WIDE("19.5:9", 19.5f / 9f),
    STANDARD_HD("16:9", 16f / 9f),
    TABLET_WIDE("16:10", 16f / 10f),
    TABLET_CLASSIC("4:3", 4f / 3f)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomControlsEditorScreen(
    vm: DraevxViewModel,
    targetInstanceId: String? = null,
    onClose: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val profiles by vm.touchLayouts.collectAsState()
    val activeProfile by vm.activeTouchLayout.collectAsState()
    val advancedConfig by vm.advancedConfig.collectAsState()
    val settings by vm.settings.collectAsState()
    val instances by vm.instances.collectAsState()

    val targetInstance = remember(targetInstanceId, instances) {
        targetInstanceId?.let { id -> instances.find { it.id == id } }
    }
    val initialProfile = remember(targetInstanceId, profiles, activeProfile, advancedConfig.instanceControlProfileMap) {
        val assignedId = targetInstanceId?.let { advancedConfig.instanceControlProfileMap[it] }
        profiles.find { it.id == assignedId } ?: activeProfile ?: profiles.firstOrNull()
    }

    var editingProfileId by remember(initialProfile?.id) { mutableStateOf(initialProfile?.id) }
    var editingProfileName by remember(initialProfile?.id) { mutableStateOf(initialProfile?.name ?: "Classic Minecraft") }
    var editingPresetType by remember(initialProfile?.id) { mutableStateOf(initialProfile?.presetType ?: "Classic Minecraft") }
    var controls by remember(initialProfile?.id) {
        mutableStateOf(CustomControlsCodec.decodeSafe(initialProfile?.buttonsJson, initialProfile?.presetType ?: "Classic Minecraft"))
    }
    var selectedControlId by remember { mutableStateOf<String?>(null) }
    var testMode by remember { mutableStateOf(false) }
    var gridSnap by remember { mutableStateOf(false) }
    var aspectPreview by remember { mutableStateOf(AspectRatioPreview.NATIVE) }
    var testFeedback by remember { mutableStateOf("Touch buttons, drag the joystick, and swipe open space simultaneously to test multi-touch.") }

    var showAddControlDialog by remember { mutableStateOf(false) }
    var showProfilesDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    // Undo / Redo history stacks
    val undoStack = remember { mutableStateListOf<List<ControlElementConfig>>() }
    val redoStack = remember { mutableStateListOf<List<ControlElementConfig>>() }

    fun pushUndoSnapshot() {
        undoStack.add(controls)
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun applyControls(next: List<ControlElementConfig>, recordUndo: Boolean = true) {
        if (recordUndo) pushUndoSnapshot()
        controls = next
        editingPresetType = "Custom"
    }

    fun updateControl(id: String, recordUndo: Boolean = false, transform: (ControlElementConfig) -> ControlElementConfig) {
        if (recordUndo) pushUndoSnapshot()
        controls = controls.map { if (it.id == id) transform(it) else it }
        editingPresetType = "Custom"
    }

    // Dedicated Test Mode Input Bridge (real multi-touch testing without launching Minecraft)
    val testInputBridge = remember { AndroidGameInputBridge() }
    val testTelemetry by testInputBridge.telemetry.collectAsState()

    val validationWarnings = remember(controls) { ControlLayoutValidator.validate(controls) }
    val selectedControl = controls.find { it.id == selectedControlId }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(CustomControlsCodec.encode(controls, editingProfileName).toByteArray(Charsets.UTF_8))
                }
                vm.showToast("Exported control profile '$editingProfileName'")
            }.onFailure { vm.showToast("Export failed: ${it.message}") }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val decoded = CustomControlsCodec.decodeSafe(raw)
                applyControls(decoded, recordUndo = true)
                vm.showToast("Loaded ${decoded.size} controls from JSON (tap Save to persist)")
            }.onFailure { vm.showToast("Import failed: ${it.message}") }
        }
    }

    BackHandler {
        if (testMode) testMode = false else onClose()
    }

    LaunchedEffect(testMode) {
        if (!testMode) testInputBridge.releaseAllActiveInputs()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(style.background)
            .padding(10.dp)
            .testTag("custom_controls_editor_screen"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // =====================================================================
        // TOP EDITOR TOOLBAR (PROFILES, ASPECT RATIO, UNDO/REDO, ADD, TEST, SAVE)
        // =====================================================================
        Surface(
            color = style.cardBase.copy(alpha = 0.92f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, style.subtleStrokeColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(38.dp).testTag("controls_editor_cancel_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel", tint = style.text)
                }

                Column(modifier = Modifier.padding(end = 6.dp)) {
                    Text(
                        text = if (targetInstance != null) "Controls • ${targetInstance.name}" else "Custom Controls Editor",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = style.text
                    )
                    Text(
                        text = "Profile: $editingProfileName (${controls.size} controls)",
                        style = MaterialTheme.typography.labelSmall,
                        color = style.secondary
                    )
                }

                OutlinedButton(
                    onClick = { showProfilesDialog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("controls_profiles_btn")
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Profiles", style = MaterialTheme.typography.labelSmall)
                }

                if (!testMode) {
                    Button(
                        onClick = { showAddControlDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = style.primary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("controls_add_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Control", style = MaterialTheme.typography.labelSmall)
                    }

                    IconButton(
                        onClick = {
                            if (undoStack.isNotEmpty()) {
                                redoStack.add(controls)
                                controls = undoStack.removeAt(undoStack.lastIndex)
                            }
                        },
                        enabled = undoStack.isNotEmpty(),
                        modifier = Modifier.size(36.dp).testTag("controls_undo_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (undoStack.isNotEmpty()) style.text else style.mutedText.copy(alpha = 0.4f))
                    }

                    IconButton(
                        onClick = {
                            if (redoStack.isNotEmpty()) {
                                undoStack.add(controls)
                                controls = redoStack.removeAt(redoStack.lastIndex)
                            }
                        },
                        enabled = redoStack.isNotEmpty(),
                        modifier = Modifier.size(36.dp).testTag("controls_redo_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (redoStack.isNotEmpty()) style.text else style.mutedText.copy(alpha = 0.4f))
                    }

                    FilterChip(
                        selected = gridSnap,
                        onClick = { gridSnap = !gridSnap },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Default.GridOn, null, modifier = Modifier.size(13.dp))
                                Text("Snap", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    )
                }

                // Aspect Ratio Preview Switcher
                AspectRatioPreview.entries.forEach { ar ->
                    FilterChip(
                        selected = aspectPreview == ar,
                        onClick = { aspectPreview = ar },
                        label = { Text(ar.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }

                Button(
                    onClick = { testMode = !testMode },
                    colors = ButtonDefaults.buttonColors(containerColor = if (testMode) Color(0xFF10B981) else style.secondary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("controls_test_mode_btn")
                ) {
                    Icon(if (testMode) Icons.Default.Stop else Icons.Default.PlayArrow, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (testMode) "Stop Test" else "Test Mode", style = MaterialTheme.typography.labelSmall)
                }

                OutlinedButton(
                    onClick = { showResetConfirm = true },
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Reset", style = MaterialTheme.typography.labelSmall)
                }

                Button(
                    onClick = {
                        vm.saveCustomControlsProfile(
                            profileId = editingProfileId,
                            profileName = editingProfileName,
                            presetType = editingPresetType,
                            controls = controls,
                            assignToInstanceId = targetInstanceId
                        )
                        onClose()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("controls_save_btn")
                ) {
                    Icon(Icons.Default.Save, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // =====================================================================
        // MAIN WORKSPACE: LIVE GAMEPLAY PREVIEW CANVAS + INSPECTOR SIDEBAR
        // =====================================================================
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // LEFT/CENTER: LIVE MINECRAFT-STYLE GAMEPLAY PREVIEW VIEWPORT
            Box(
                modifier = Modifier
                    .weight(if (testMode) 1f else 0.67f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF070B14))
                    .border(
                        width = 1.5.dp,
                        color = if (testMode) Color(0xFF34D399) else style.primary.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                val frameModifier = if (aspectPreview.ratio != null) {
                    Modifier
                        .fillMaxHeight()
                        .aspectRatio(aspectPreview.ratio!!, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                } else {
                    Modifier.fillMaxSize()
                }

                BoxWithConstraints(
                    modifier = frameModifier.testTag("controls_editor_canvas")
                ) {
                    val density = LocalDensity.current
                    val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

                    // Live Stylized Minecraft Landscape Gameplay Backdrop (Horizon + Crosshair + Hotbar)
                    MinecraftPreviewSceneCanvas(showGrid = gridSnap && !testMode)

                    if (testMode) {
                        // REAL MULTI-TOUCH OVERLAY IN TEST MODE
                        MinecraftMultiTouchOverlay(
                            controls = controls,
                            inputBridge = testInputBridge,
                            globalOpacity = advancedConfig.touchGlobalOpacity,
                            mouseSensitivity = settings.mouseSensitivity,
                            invertMouseY = advancedConfig.invertMouseY,
                            controlsVisible = true,
                            onRequestSoftKeyboard = { testFeedback = "Triggered On-Screen Keyboard (VIRTUAL_KBD)" },
                            onActionFeedback = { msg -> testFeedback = msg }
                        )

                        // Live Multi-Touch Telemetry HUD in Test Mode
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp),
                            color = Color(0xFF0B1120).copy(alpha = 0.84f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("LIVE MULTI-TOUCH TEST", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF34D399))
                                Text(
                                    "Active: ${if (testTelemetry.activeKeys.isEmpty()) "None" else testTelemetry.activeKeys.joinToString("+")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                                Text(
                                    "Stick: (${String.format(Locale.US, "%.1f", testTelemetry.joystickX)}, ${String.format(Locale.US, "%.1f", testTelemetry.joystickY)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = style.secondary
                                )
                                Text(
                                    "Events: ${testTelemetry.totalEventsDispatched}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = style.mutedText
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp),
                            color = Color(0xFF0B1120).copy(alpha = 0.78f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = testFeedback,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE2E8F0),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        // VISUAL EDIT MODE: DRAG, RESIZE HANDLE, ROTATION, LOCK, WARNING BADGE
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { selectedControlId = null }
                        )

                        controls.forEach { ctrl ->
                            val isSelected = ctrl.id == selectedControlId
                            val hasWarn = validationWarnings.any { it.controlId == ctrl.id }
                            val effAlpha = (ctrl.opacity * advancedConfig.touchGlobalOpacity).coerceIn(0.20f, 0.98f)
                            val baseColor = parseHexColor(ctrl.colorHex, Color(0xFF1E293B))
                            val accentColor = parseHexColor(ctrl.accentColorHex, style.primary)

                            val wDp = if (ctrl.elementType == ControlElementType.JOYSTICK) (ctrl.joystickConfig?.sizeDp ?: ctrl.widthDp) else ctrl.widthDp
                            val hDp = if (ctrl.elementType == ControlElementType.JOYSTICK) (ctrl.joystickConfig?.sizeDp ?: ctrl.heightDp) else ctrl.heightDp
                            val wPx = with(density) { wDp.dp.toPx() }
                            val hPx = with(density) { hDp.dp.toPx() }
                            val leftPx = (ctrl.xFraction * canvasW - wPx / 2f).coerceIn(0f, (canvasW - wPx).coerceAtLeast(0f))
                            val topPx = (ctrl.yFraction * canvasH - hPx / 2f).coerceIn(0f, (canvasH - hPx).coerceAtLeast(0f))
                            val shape = if (ctrl.elementType == ControlElementType.JOYSTICK) CircleShape else controlShapeForName(ctrl.shape)
                            val iconVec = controlIconForKey(ctrl.iconKey)

                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                                    .size(width = wDp.dp, height = hDp.dp)
                                    .graphicsLayer { rotationZ = ctrl.rotationDeg }
                                    .clip(shape)
                                    .background(baseColor.copy(alpha = effAlpha))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.2.dp,
                                        color = when {
                                            hasWarn -> Color(0xFFFBBF24)
                                            isSelected -> style.secondary
                                            ctrl.locked -> Color(0xFF94A3B8)
                                            else -> Color.White.copy(alpha = 0.45f)
                                        },
                                        shape = shape
                                    )
                                    .clickable { selectedControlId = ctrl.id }
                                    .pointerInput(ctrl.id, ctrl.locked, gridSnap, canvasW, canvasH) {
                                        detectDragGestures(
                                            onDragStart = {
                                                selectedControlId = ctrl.id
                                                if (!ctrl.locked) pushUndoSnapshot()
                                            }
                                        ) { change, dragAmount ->
                                            change.consume()
                                            if (ctrl.locked) return@detectDragGestures
                                            updateControl(ctrl.id, recordUndo = false) { item ->
                                                var nx = (item.xFraction + dragAmount.x / canvasW).coerceIn(0.03f, 0.97f)
                                                var ny = (item.yFraction + dragAmount.y / canvasH).coerceIn(0.06f, 0.94f)
                                                if (gridSnap) {
                                                    nx = (nx * 20f).roundToInt() / 20f
                                                    ny = (ny * 12f).roundToInt() / 12f
                                                }
                                                item.copy(xFraction = nx, yFraction = ny)
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (ctrl.elementType == ControlElementType.JOYSTICK) {
                                    val jCfg = ctrl.joystickConfig ?: JoystickConfig()
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val r = size.minDimension / 2f
                                        drawCircle(accentColor.copy(alpha = 0.35f), radius = r * 0.36f)
                                        drawCircle(Color.White.copy(alpha = 0.7f), radius = r * 0.36f, style = Stroke(1.5.dp.toPx()))
                                        drawCircle(Color.White.copy(alpha = 0.2f), radius = r * jCfg.deadZone, style = Stroke(1.dp.toPx()))
                                    }
                                    Text(
                                        text = if (jCfg.dynamicPosition) "DYN" else "JOY",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        if (iconVec != null) {
                                            Icon(iconVec, contentDescription = ctrl.name, tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                        Text(
                                            text = ctrl.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }

                                if (ctrl.locked) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = "Locked",
                                        tint = Color(0xFFFBBF24),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(12.dp)
                                    )
                                }
                            }

                            // Direct Corner Resize Handle on the Selected Unlocked Control
                            if (isSelected && !ctrl.locked) {
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                (leftPx + wPx - with(density) { 10.dp.toPx() }).roundToInt(),
                                                (topPx + hPx - with(density) { 10.dp.toPx() }).roundToInt()
                                            )
                                        }
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(style.secondary)
                                        .border(1.5.dp, Color.White, CircleShape)
                                        .pointerInput(ctrl.id) {
                                            detectDragGestures(
                                                onDragStart = { pushUndoSnapshot() }
                                            ) { change, drag ->
                                                change.consume()
                                                val dW = (drag.x / density.density).roundToInt()
                                                val dH = (drag.y / density.density).roundToInt()
                                                updateControl(ctrl.id, recordUndo = false) { item ->
                                                    if (item.elementType == ControlElementType.JOYSTICK) {
                                                        val curJoy = item.joystickConfig ?: JoystickConfig()
                                                        val nextSz = (curJoy.sizeDp + ((dW + dH) / 2)).coerceIn(90, 200)
                                                        item.copy(widthDp = nextSz, heightDp = nextSz, joystickConfig = curJoy.copy(sizeDp = nextSz))
                                                    } else {
                                                        item.copy(
                                                            widthDp = (item.widthDp + dW).coerceIn(36, 160),
                                                            heightDp = (item.heightDp + dH).coerceIn(36, 160)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                )
                            }
                        }
                    }
                }
            }

            // RIGHT: VISUAL INSPECTOR SIDEBAR (HIDDEN IN FULLSCREEN TEST MODE)
            if (!testMode) {
                DraevxGlassCard(
                    modifier = Modifier
                        .weight(0.33f)
                        .fillMaxHeight()
                ) {
                    if (selectedControl != null) {
                        ControlElementInspector(
                            ctrl = selectedControl,
                            onUpdate = { transform -> updateControl(selectedControl.id, recordUndo = false, transform = transform) },
                            onUpdateWithUndo = { transform -> updateControl(selectedControl.id, recordUndo = true, transform = transform) },
                            onDuplicate = {
                                val dup = selectedControl.copy(
                                    id = "ctrl_${UUID.randomUUID().toString().take(6)}",
                                    name = "${selectedControl.name} Copy",
                                    xFraction = (selectedControl.xFraction + 0.06f).coerceAtMost(0.94f),
                                    yFraction = (selectedControl.yFraction + 0.06f).coerceAtMost(0.90f),
                                    locked = false
                                )
                                applyControls(controls + dup)
                                selectedControlId = dup.id
                            },
                            onDelete = {
                                applyControls(controls.filterNot { it.id == selectedControl.id })
                                selectedControlId = null
                            }
                        )
                    } else {
                        // Layout Overview & Quick Profile/Alignment Summary
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Layout Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = style.text)
                            Text(
                                "Tap any control on the canvas to customize size, rotation, color, icon, joystick settings, or bindings. Drag to move; drag the cyan corner dot to resize.",
                                style = MaterialTheme.typography.bodySmall,
                                color = style.mutedText
                            )

                            // Global Opacity & Spacing
                            Text("Global Opacity: ${(advancedConfig.touchGlobalOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = style.text)
                            Slider(
                                value = advancedConfig.touchGlobalOpacity,
                                onValueChange = { v -> vm.updateAdvancedConfig { it.copy(touchGlobalOpacity = v) } },
                                valueRange = 0.25f..1.0f
                            )

                            Text("Quick Preset Templates", style = MaterialTheme.typography.labelLarge, color = style.text)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                CustomControlProfileCatalog.BUILT_IN_PROFILE_NAMES.filter { it != "Custom" }.forEach { preset ->
                                    FilterChip(
                                        selected = editingPresetType == preset,
                                        onClick = {
                                            pushUndoSnapshot()
                                            editingPresetType = preset
                                            controls = CustomControlProfileCatalog.controlsForProfile(preset)
                                            selectedControlId = null
                                        },
                                        label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/*")) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.FileUpload, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Import", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = { exportJsonLauncher.launch("draevx_controls_${editingProfileName.lowercase().replace(' ', '_')}.json") },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.FileDownload, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Export", style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            if (validationWarnings.isNotEmpty()) {
                                Surface(
                                    color = Color(0xFFFBBF24).copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.5f))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.Warning, null, tint = Color(0xFFFBBF24), modifier = Modifier.size(16.dp))
                                            Text("Binding Warnings (${validationWarnings.size})", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFBBF24))
                                        }
                                        validationWarnings.forEach { w ->
                                            Text("• ${w.message}", style = MaterialTheme.typography.labelSmall, color = style.text)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // DIALOGS: ADD CONTROL, PROFILES MANAGER, RESET CONFIRM
    // =========================================================================

    if (showAddControlDialog) {
        AddControlLibraryDialog(
            onDismiss = { showAddControlDialog = false },
            onAddControl = { newCtrl ->
                applyControls(controls + newCtrl, recordUndo = true)
                selectedControlId = newCtrl.id
                showAddControlDialog = false
            }
        )
    }

    if (showProfilesDialog) {
        ControlProfilesManagerDialog(
            profiles = profiles,
            currentProfileId = editingProfileId,
            targetInstanceName = targetInstance?.name,
            onSelectProfile = { profile ->
                pushUndoSnapshot()
                editingProfileId = profile.id
                editingProfileName = profile.name
                editingPresetType = profile.presetType
                controls = CustomControlsCodec.decodeSafe(profile.buttonsJson, profile.presetType)
                selectedControlId = null
                showProfilesDialog = false
            },
            onCreateNew = { name, basePreset ->
                val list = CustomControlProfileCatalog.controlsForProfile(basePreset)
                vm.createCustomControlProfile(name, basePreset, list, assignToInstanceId = targetInstanceId)
                editingProfileName = name
                editingPresetType = basePreset
                controls = list
                showProfilesDialog = false
            },
            onRename = { profile, newName ->
                vm.renameTouchProfile(profile, newName)
                if (profile.id == editingProfileId) editingProfileName = newName
            },
            onDuplicate = { profile -> vm.duplicateTouchProfile(profile) },
            onDelete = { profile -> vm.deleteTouchProfile(profile) },
            onSetGlobalDefault = { profile -> vm.switchTouchProfile(profile) },
            onAssignToInstance = { profile ->
                if (targetInstanceId != null) {
                    vm.assignTouchProfileToInstance(targetInstanceId, profile.id)
                }
            },
            onDismiss = { showProfilesDialog = false }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Control Layout?") },
            text = { Text("Restore the default 'Classic Minecraft' control layout? You can undo before saving.") },
            confirmButton = {
                Button(onClick = {
                    pushUndoSnapshot()
                    editingPresetType = "Classic Minecraft"
                    controls = CustomControlProfileCatalog.controlsForProfile("Classic Minecraft")
                    selectedControlId = null
                    showResetConfirm = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } }
        )
    }
}

// =============================================================================
// MINECRAFT-STYLE PREVIEW GAMEPLAY BACKDROP CANVAS
// =============================================================================

@Composable
private fun MinecraftPreviewSceneCanvas(showGrid: Boolean) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        // Sky gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF1E3A5F), Color(0xFF3B6E9C), Color(0xFF2D4B38), Color(0xFF1A291F))
            )
        )
        // Subtle blocky terrain horizon
        val horizonY = size.height * 0.56f
        drawRect(
            color = Color(0xFF2E5A36).copy(alpha = 0.65f),
            topLeft = Offset(0f, horizonY),
            size = androidx.compose.ui.geometry.Size(size.width, size.height - horizonY)
        )
        // Optional alignment grid
        if (showGrid) {
            val cols = 20
            val rows = 12
            for (c in 1 until cols) {
                val x = size.width * c / cols
                drawLine(Color.White.copy(alpha = 0.08f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }
            for (r in 1 until rows) {
                val y = size.height * r / rows
                drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
        }
        // Center Minecraft crosshair
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawLine(Color.White.copy(alpha = 0.85f), Offset(cx - 10f, cy), Offset(cx + 10f, cy), strokeWidth = 2.5f)
        drawLine(Color.White.copy(alpha = 0.85f), Offset(cx, cy - 10f), Offset(cx, cy + 10f), strokeWidth = 2.5f)

        // Bottom 9-slot Minecraft hotbar guide
        val slotSize = (size.width * 0.042f).coerceIn(24f, 44f)
        val hotbarW = slotSize * 9f
        val startX = (size.width - hotbarW) / 2f
        val startY = size.height - slotSize - 10f
        drawRect(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(startX, startY),
            size = androidx.compose.ui.geometry.Size(hotbarW, slotSize)
        )
        for (i in 0 until 9) {
            drawRect(
                color = if (i == 0) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f),
                topLeft = Offset(startX + i * slotSize, startY),
                size = androidx.compose.ui.geometry.Size(slotSize, slotSize),
                style = Stroke(width = if (i == 0) 2.5f else 1.2f)
            )
        }
    }
}

// =============================================================================
// SELECTED CONTROL INSPECTOR (BUTTON & ADVANCED JOYSTICK EDITOR)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlElementInspector(
    ctrl: ControlElementConfig,
    onUpdate: ((ControlElementConfig) -> ControlElementConfig) -> Unit,
    onUpdateWithUndo: ((ControlElementConfig) -> ControlElementConfig) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val style = LocalDraevxStyle.current
    var showBindingPicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (ctrl.elementType == ControlElementType.JOYSTICK) "Joystick Editor" else "Control Inspector",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = style.text
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = { onUpdateWithUndo { it.copy(locked = !it.locked) } },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        if (ctrl.locked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = "Lock control",
                        tint = if (ctrl.locked) Color(0xFFFBBF24) else style.mutedText,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = style.secondary, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFB7185), modifier = Modifier.size(18.dp))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = ctrl.name,
                onValueChange = { v -> onUpdate { it.copy(name = v.take(20)) } },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.weight(1.3f)
            )
            OutlinedTextField(
                value = ctrl.label,
                onValueChange = { v -> onUpdate { it.copy(label = v.take(6)) } },
                label = { Text("Label") },
                singleLine = true,
                modifier = Modifier.weight(0.9f)
            )
        }

        if (ctrl.elementType == ControlElementType.JOYSTICK) {
            // ADVANCED JOYSTICK EDITOR
            val jCfg = ctrl.joystickConfig ?: JoystickConfig()
            Text("Joystick Size: ${jCfg.sizeDp} dp", style = MaterialTheme.typography.labelMedium, color = style.text)
            Slider(
                value = jCfg.sizeDp.toFloat(),
                onValueChange = { v ->
                    val sz = v.roundToInt()
                    onUpdate { it.copy(widthDp = sz, heightDp = sz, joystickConfig = jCfg.copy(sizeDp = sz)) }
                },
                valueRange = 90f..200f
            )

            Text("Movement Area: ${(jCfg.movementAreaScale * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = style.text)
            Slider(
                value = jCfg.movementAreaScale,
                onValueChange = { v -> onUpdate { it.copy(joystickConfig = jCfg.copy(movementAreaScale = v)) } },
                valueRange = 1.0f..2.2f
            )

            Text("Dead Zone: ${(jCfg.deadZone * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = style.text)
            Slider(
                value = jCfg.deadZone,
                onValueChange = { v -> onUpdate { it.copy(joystickConfig = jCfg.copy(deadZone = v)) } },
                valueRange = 0.05f..0.45f
            )

            Text("Sensitivity: ${String.format(Locale.US, "%.2f", jCfg.sensitivity)}x", style = MaterialTheme.typography.labelMedium, color = style.text)
            Slider(
                value = jCfg.sensitivity,
                onValueChange = { v -> onUpdate { it.copy(joystickConfig = jCfg.copy(sensitivity = v)) } },
                valueRange = 0.4f..2.5f
            )

            Text(
                "Sprint Threshold: ${if (jCfg.sprintThreshold > 0.99f) "Off" else "${(jCfg.sprintThreshold * 100).toInt()}%"}",
                style = MaterialTheme.typography.labelMedium,
                color = style.text
            )
            Slider(
                value = jCfg.sprintThreshold,
                onValueChange = { v -> onUpdate { it.copy(joystickConfig = jCfg.copy(sprintThreshold = v)) } },
                valueRange = 0.65f..1.0f
            )

            InspectorToggleRow("Dynamic Position (follows thumb)", jCfg.dynamicPosition) { v ->
                onUpdateWithUndo { it.copy(joystickConfig = jCfg.copy(dynamicPosition = v)) }
            }
            InspectorToggleRow("Auto-Center on Release", jCfg.autoCenter) { v ->
                onUpdateWithUndo { it.copy(joystickConfig = jCfg.copy(autoCenter = v)) }
            }
            InspectorToggleRow("Invert X Axis", jCfg.invertX) { v ->
                onUpdateWithUndo { it.copy(joystickConfig = jCfg.copy(invertX = v)) }
            }
            InspectorToggleRow("Invert Y Axis", jCfg.invertY) { v ->
                onUpdateWithUndo { it.copy(joystickConfig = jCfg.copy(invertY = v)) }
            }
        } else {
            // BUTTON BINDING, BEHAVIOR, SIZE, ROTATION, SHAPE
            val spec = MinecraftActionCatalog.byCode(ctrl.actionBinding)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showBindingPicker = true },
                color = style.primary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, style.primary.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Action Binding", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                        Text(
                            "${spec?.displayName ?: ctrl.actionBinding} (${ctrl.actionBinding})",
                            style = MaterialTheme.typography.labelLarge,
                            color = style.text
                        )
                        if (ctrl.secondaryBindings.isNotEmpty()) {
                            Text("Multi: + ${ctrl.secondaryBindings.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = style.secondary)
                        }
                    }
                    Text("Change", style = MaterialTheme.typography.labelMedium, color = style.primary)
                }
            }

            // Behavior: Hold / Toggle / Repeat
            Text("Trigger Behavior", style = MaterialTheme.typography.labelMedium, color = style.text)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ControlBehavior.entries.forEach { beh ->
                    FilterChip(
                        selected = ctrl.behavior == beh,
                        onClick = { onUpdateWithUndo { it.copy(behavior = beh) } },
                        label = { Text(beh.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            if (ctrl.behavior == ControlBehavior.REPEAT) {
                Text("Repeat Interval: ${ctrl.repeatIntervalMs} ms", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                Slider(
                    value = ctrl.repeatIntervalMs.toFloat(),
                    onValueChange = { v -> onUpdate { it.copy(repeatIntervalMs = v.roundToInt()) } },
                    valueRange = 60f..500f
                )
            }

            Text("Width: ${ctrl.widthDp} dp  •  Height: ${ctrl.heightDp} dp", style = MaterialTheme.typography.labelMedium, color = style.text)
            Slider(
                value = ctrl.widthDp.toFloat(),
                onValueChange = { v -> onUpdate { it.copy(widthDp = v.roundToInt()) } },
                valueRange = 36f..150f
            )
            Slider(
                value = ctrl.heightDp.toFloat(),
                onValueChange = { v -> onUpdate { it.copy(heightDp = v.roundToInt()) } },
                valueRange = 36f..150f
            )

            Text("Rotation: ${ctrl.rotationDeg.roundToInt()}°", style = MaterialTheme.typography.labelMedium, color = style.text)
            Slider(
                value = ctrl.rotationDeg,
                onValueChange = { v -> onUpdate { it.copy(rotationDeg = v) } },
                valueRange = -180f..180f
            )

            Text("Shape", style = MaterialTheme.typography.labelMedium, color = style.text)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Circle", "Rounded", "Square", "Pill").forEach { sh ->
                    FilterChip(
                        selected = ctrl.shape == sh,
                        onClick = { onUpdateWithUndo { it.copy(shape = sh) } },
                        label = { Text(sh, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Icon Picker
            Text("Icon", style = MaterialTheme.typography.labelMedium, color = style.text)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CustomControlProfileCatalog.ICON_KEYS.forEach { (key, label) ->
                    val ico = controlIconForKey(key)
                    FilterChip(
                        selected = ctrl.iconKey == key,
                        onClick = { onUpdateWithUndo { it.copy(iconKey = key) } },
                        label = {
                            if (ico != null) Icon(ico, contentDescription = label, modifier = Modifier.size(15.dp))
                            else Text("Txt", style = MaterialTheme.typography.labelSmall)
                        }
                    )
                }
            }
        }

        // Common: Opacity, Colors, Quick Alignment
        Text("Opacity: ${(ctrl.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = style.text)
        Slider(
            value = ctrl.opacity,
            onValueChange = { v -> onUpdate { it.copy(opacity = v) } },
            valueRange = 0.20f..1.0f
        )

        Text("Color Theme", style = MaterialTheme.typography.labelMedium, color = style.text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CustomControlProfileCatalog.COLOR_SWATCHES.forEach { (name, hex) ->
                val c = parseHexColor(hex, Color(0xFF1E293B))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (ctrl.colorHex.equals(hex, true)) 2.5.dp else 1.dp, Color.White, CircleShape)
                        .clickable { onUpdateWithUndo { it.copy(colorHex = hex) } }
                )
            }
        }

        Text("Quick Alignment", style = MaterialTheme.typography.labelMedium, color = style.text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(
                "Left" to { c: ControlElementConfig -> c.copy(xFraction = 0.08f) },
                "Center X" to { c: ControlElementConfig -> c.copy(xFraction = 0.50f) },
                "Right" to { c: ControlElementConfig -> c.copy(xFraction = 0.92f) },
                "Top" to { c: ControlElementConfig -> c.copy(yFraction = 0.12f) },
                "Middle Y" to { c: ControlElementConfig -> c.copy(yFraction = 0.50f) },
                "Bottom" to { c: ControlElementConfig -> c.copy(yFraction = 0.86f) }
            ).forEach { (lbl, fn) ->
                OutlinedButton(
                    onClick = { if (!ctrl.locked) onUpdateWithUndo(fn) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) { Text(lbl, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }

    if (showBindingPicker) {
        ActionBindingPickerDialog(
            currentPrimary = ctrl.actionBinding,
            currentSecondary = ctrl.secondaryBindings,
            onDismiss = { showBindingPicker = false },
            onSelect = { primary, secondaries ->
                onUpdateWithUndo {
                    it.copy(
                        actionBinding = primary,
                        secondaryBindings = secondaries,
                        elementType = if (secondaries.isNotEmpty()) ControlElementType.MULTI_ACTION_BUTTON else it.elementType
                    )
                }
                showBindingPicker = false
            }
        )
    }
}

@Composable
private fun InspectorToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val style = LocalDraevxStyle.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = style.text, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// =============================================================================
// ADD CONTROL LIBRARY DIALOG (MOVEMENT / COMBAT / INTERACTION / CUSTOM)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddControlLibraryDialog(
    onDismiss: () -> Unit,
    onAddControl: (ControlElementConfig) -> Unit
) {
    val style = LocalDraevxStyle.current
    var selectedCategory by remember { mutableStateOf("Movement") }
    var customName by remember { mutableStateOf("Custom Action") }
    var customLabel by remember { mutableStateOf("ACT") }
    var customAction by remember { mutableStateOf("KEY_SPACE") }
    var customSecondary by remember { mutableStateOf("") }
    var customBehavior by remember { mutableStateOf(ControlBehavior.HOLD) }
    var customShape by remember { mutableStateOf("Rounded") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Control Element") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (MinecraftActionCatalog.CATEGORIES + "Custom").forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (selectedCategory == "Custom") {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onAddControl(
                                        ControlElementConfig(
                                            name = "Custom Joystick",
                                            label = "JOY",
                                            iconKey = "joystick",
                                            elementType = ControlElementType.JOYSTICK,
                                            shape = "Circle",
                                            xFraction = 0.16f,
                                            yFraction = 0.68f,
                                            widthDp = 136,
                                            heightDp = 136,
                                            actionBinding = "JOYSTICK_WASD",
                                            joystickConfig = JoystickConfig()
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("+ Custom Joystick", style = MaterialTheme.typography.labelSmall) }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = customName,
                                onValueChange = { customName = it.take(20) },
                                label = { Text("Control Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = customLabel,
                                onValueChange = { customLabel = it.take(6) },
                                label = { Text("Label") },
                                singleLine = true,
                                modifier = Modifier.weight(0.8f)
                            )
                        }

                        Text("Primary Minecraft Action:", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MinecraftActionCatalog.ALL_ACTIONS.filter { it.code != "JOYSTICK_WASD" }.take(14).forEach { act ->
                                FilterChip(
                                    selected = customAction == act.code,
                                    onClick = {
                                        customAction = act.code
                                        customLabel = act.shortLabel
                                    },
                                    label = { Text(act.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Text("Optional Multi-Action Secondary Key:", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("" to "None", "KEY_LCTRL" to "+ Sprint", "MOUSE_LEFT" to "+ Attack", "KEY_SPACE" to "+ Jump").forEach { (code, lbl) ->
                                FilterChip(
                                    selected = customSecondary == code,
                                    onClick = { customSecondary = code },
                                    label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ControlBehavior.entries.forEach { beh ->
                                FilterChip(
                                    selected = customBehavior == beh,
                                    onClick = { customBehavior = beh },
                                    label = { Text(beh.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val secList = listOfNotNull(customSecondary.takeIf { it.isNotBlank() && it != customAction })
                                val elemType = when {
                                    secList.isNotEmpty() -> ControlElementType.MULTI_ACTION_BUTTON
                                    customBehavior == ControlBehavior.TOGGLE -> ControlElementType.TOGGLE_BUTTON
                                    else -> ControlElementType.HOLD_BUTTON
                                }
                                onAddControl(
                                    ControlElementConfig(
                                        name = customName.ifBlank { "Custom" },
                                        label = customLabel.ifBlank { "ACT" },
                                        iconKey = MinecraftActionCatalog.byCode(customAction)?.defaultIconKey ?: "none",
                                        elementType = elemType,
                                        shape = customShape,
                                        xFraction = 0.50f,
                                        yFraction = 0.50f,
                                        widthDp = 60,
                                        heightDp = 54,
                                        actionBinding = customAction,
                                        secondaryBindings = secList,
                                        behavior = customBehavior
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Add Custom Control") }
                    }
                } else {
                    val actions = MinecraftActionCatalog.ALL_ACTIONS.filter { it.category == selectedCategory }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(actions, key = { it.code }) { spec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(style.background.copy(alpha = 0.5f))
                                    .clickable {
                                        val isJoy = spec.code == "JOYSTICK_WASD"
                                        onAddControl(
                                            ControlElementConfig(
                                                name = spec.displayName,
                                                label = spec.shortLabel,
                                                iconKey = spec.defaultIconKey,
                                                elementType = if (isJoy) ControlElementType.JOYSTICK else ControlElementType.HOLD_BUTTON,
                                                shape = if (isJoy) "Circle" else "Rounded",
                                                xFraction = if (isJoy) 0.14f else 0.50f,
                                                yFraction = if (isJoy) 0.70f else 0.48f,
                                                widthDp = if (isJoy) 136 else 58,
                                                heightDp = if (isJoy) 136 else 54,
                                                actionBinding = spec.code,
                                                joystickConfig = if (isJoy) JoystickConfig() else null
                                            )
                                        )
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    controlIconForKey(spec.defaultIconKey)?.let { ico ->
                                        Icon(ico, contentDescription = null, tint = style.secondary, modifier = Modifier.size(18.dp))
                                    }
                                    Column {
                                        Text(spec.displayName, style = MaterialTheme.typography.bodyMedium, color = style.text)
                                        Text("Binding: ${spec.code}", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                                    }
                                }
                                StatusPill("+ Add", style.primary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// =============================================================================
// ACTION BINDING PICKER DIALOG (PRIMARY + MULTI-ACTION SECONDARY)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionBindingPickerDialog(
    currentPrimary: String,
    currentSecondary: List<String>,
    onDismiss: () -> Unit,
    onSelect: (String, List<String>) -> Unit
) {
    val style = LocalDraevxStyle.current
    var primary by remember { mutableStateOf(currentPrimary) }
    var secondaries by remember { mutableStateOf(currentSecondary.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bind Supported Minecraft Action") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Primary Action (executable by Minecraft input bridge):", style = MaterialTheme.typography.labelMedium, color = style.text)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MinecraftActionCatalog.ALL_ACTIONS.filter { it.code != "JOYSTICK_WASD" }.forEach { spec ->
                        FilterChip(
                            selected = primary == spec.code,
                            onClick = {
                                primary = spec.code
                                secondaries = secondaries - spec.code
                            },
                            label = { Text("${spec.displayName} (${spec.shortLabel})", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Multi-Action Combo (optional simultaneous actions):", style = MaterialTheme.typography.labelMedium, color = style.secondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MinecraftActionCatalog.ALL_ACTIONS
                        .filter { it.code != "JOYSTICK_WASD" && it.code != primary }
                        .take(12)
                        .forEach { spec ->
                            val sel = spec.code in secondaries
                            FilterChip(
                                selected = sel,
                                onClick = {
                                    secondaries = if (sel) secondaries - spec.code else secondaries + spec.code
                                },
                                label = { Text("+ ${spec.displayName}", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSelect(primary, secondaries.toList()) }) { Text("Apply Binding") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// =============================================================================
// CONTROL PROFILES MANAGER DIALOG
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlProfilesManagerDialog(
    profiles: List<com.example.draevx.core.database.TouchControlLayoutEntity>,
    currentProfileId: String?,
    targetInstanceName: String?,
    onSelectProfile: (com.example.draevx.core.database.TouchControlLayoutEntity) -> Unit,
    onCreateNew: (String, String) -> Unit,
    onRename: (com.example.draevx.core.database.TouchControlLayoutEntity, String) -> Unit,
    onDuplicate: (com.example.draevx.core.database.TouchControlLayoutEntity) -> Unit,
    onDelete: (com.example.draevx.core.database.TouchControlLayoutEntity) -> Unit,
    onSetGlobalDefault: (com.example.draevx.core.database.TouchControlLayoutEntity) -> Unit,
    onAssignToInstance: (com.example.draevx.core.database.TouchControlLayoutEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val style = LocalDraevxStyle.current
    var newName by remember { mutableStateOf("") }
    var basePreset by remember { mutableStateOf("Classic Minecraft") }
    var renamingProfile by remember { mutableStateOf<com.example.draevx.core.database.TouchControlLayoutEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Control Profiles") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Saved Profiles
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(profiles, key = { it.id }) { prof ->
                        Surface(
                            color = if (prof.id == currentProfileId) style.primary.copy(alpha = 0.16f) else style.background.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (prof.id == currentProfileId) style.primary else style.subtleStrokeColor)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(prof.name, style = MaterialTheme.typography.titleSmall, color = style.text)
                                            if (prof.isActive) StatusPill("DEFAULT", Color(0xFF34D399))
                                        }
                                        Text("Preset: ${prof.presetType}", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                                    }
                                    Button(onClick = { onSelectProfile(prof) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                                        Text("Edit", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (!prof.isActive) {
                                        TextButton(onClick = { onSetGlobalDefault(prof) }) { Text("Set Default", style = MaterialTheme.typography.labelSmall) }
                                    }
                                    if (targetInstanceName != null) {
                                        TextButton(onClick = { onAssignToInstance(prof) }) { Text("Use for $targetInstanceName", style = MaterialTheme.typography.labelSmall) }
                                    }
                                    TextButton(onClick = {
                                        renamingProfile = prof
                                        renameText = prof.name
                                    }) { Text("Rename", style = MaterialTheme.typography.labelSmall) }
                                    TextButton(onClick = { onDuplicate(prof) }) { Text("Duplicate", style = MaterialTheme.typography.labelSmall) }
                                    if (profiles.size > 1) {
                                        TextButton(onClick = { onDelete(prof) }) { Text("Delete", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFB7185)) }
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick Create New Profile
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(28) },
                    label = { Text("New Profile Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CustomControlProfileCatalog.BUILT_IN_PROFILE_NAMES.filter { it != "Custom" }.forEach { preset ->
                        FilterChip(
                            selected = basePreset == preset,
                            onClick = { basePreset = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Button(
                    onClick = {
                        onCreateNew(newName.ifBlank { "$basePreset Custom" }, basePreset)
                        newName = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Create Profile From '$basePreset'") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )

    renamingProfile?.let { prof ->
        AlertDialog(
            onDismissRequest = { renamingProfile = null },
            title = { Text("Rename Profile") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(28) },
                    label = { Text("Profile Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (renameText.isNotBlank()) {
                        onRename(prof, renameText.trim())
                        renamingProfile = null
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renamingProfile = null }) { Text("Cancel") } }
        )
    }
}
