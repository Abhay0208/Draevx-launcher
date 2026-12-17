package com.example.draevx.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.South
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.draevx.engine.controls.ControlBehavior
import com.example.draevx.engine.controls.ControlElementConfig
import com.example.draevx.engine.controls.ControlElementType
import com.example.draevx.engine.controls.JoystickConfig
import com.example.draevx.engine.minecraft.AndroidGameInputBridge
import com.example.draevx.ui.theme.parseHexColor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

fun controlIconForKey(key: String): ImageVector? = when (key) {
    "arrow_up" -> Icons.Default.ArrowUpward
    "arrow_down" -> Icons.Default.ArrowDownward
    "arrow_left" -> Icons.AutoMirrored.Filled.ArrowBack
    "arrow_right" -> Icons.AutoMirrored.Filled.ArrowForward
    "joystick" -> Icons.Default.Gamepad
    "sword" -> Icons.Default.Gavel
    "shield" -> Icons.Default.Shield
    "jump" -> Icons.Default.ArrowUpward
    "sneak" -> Icons.Default.South
    "sprint" -> Icons.Default.DirectionsRun
    "bag" -> Icons.Default.Backpack
    "chat" -> Icons.AutoMirrored.Filled.Chat
    "menu" -> Icons.Default.Menu
    "camera" -> Icons.Default.CameraAlt
    "swap" -> Icons.Default.CompareArrows
    "drop" -> Icons.Default.DeleteOutline
    "pick" -> Icons.Default.Colorize
    "mouse" -> Icons.Default.Mouse
    "keyboard" -> Icons.Default.Keyboard
    "debug" -> Icons.Default.BugReport
    "list" -> Icons.Default.People
    "hotbar_prev" -> Icons.AutoMirrored.Filled.ArrowBack
    "hotbar_next" -> Icons.AutoMirrored.Filled.ArrowForward
    "slot" -> Icons.Default.Bolt
    else -> null
}

fun controlShapeForName(shape: String): Shape = when (shape) {
    "Circle" -> CircleShape
    "Square" -> RoundedCornerShape(4.dp)
    "Pill" -> RoundedCornerShape(50)
    else -> RoundedCornerShape(14.dp)
}

private sealed class PointerAssignment {
    data class ButtonHold(val control: ControlElementConfig) : PointerAssignment()
    data class JoystickDrag(val control: ControlElementConfig, val anchorCenterPx: Offset) : PointerAssignment()
    data object CameraLook : PointerAssignment()
}

/**
 * True multi-touch Minecraft gameplay overlay shared by:
 * 1. The live NativeMinecraftSurfaceHost (dispatches straight to AndroidGameInputBridge -> Minecraft JVM).
 * 2. The Custom Controls Editor Test Mode (tests simultaneous movement, camera, joystick & buttons).
 */
@Composable
fun MinecraftMultiTouchOverlay(
    controls: List<ControlElementConfig>,
    inputBridge: AndroidGameInputBridge,
    globalOpacity: Float,
    mouseSensitivity: Float,
    invertMouseY: Boolean,
    controlsVisible: Boolean,
    onRequestSoftKeyboard: () -> Unit,
    onActionFeedback: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val telemetry by inputBridge.telemetry.collectAsState()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val activeButtonIds = remember { mutableStateMapOf<String, Int>() }
    val joystickKnobOffsets = remember { mutableStateMapOf<String, Offset>() }
    val joystickDynamicCenters = remember { mutableStateMapOf<String, Offset>() }
    val repeatJobs = remember { mutableMapOf<String, Job>() }

    DisposableEffect(Unit) {
        onDispose {
            repeatJobs.values.forEach { it.cancel() }
            repeatJobs.clear()
            inputBridge.releaseAllActiveInputs()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val fullH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // Single unified multi-touch pointer dispatcher: simultaneously tracks independent fingers
        // across joystick, multiple buttons, and camera drag without touch stealing!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(controls, controlsVisible, mouseSensitivity, invertMouseY) {
                    val pointerMap = mutableMapOf<PointerId, PointerAssignment>()
                    val lastPosMap = mutableMapOf<PointerId, Offset>()

                    fun controlRectCenterAndSize(ctrl: ControlElementConfig): Triple<Offset, Float, Float> {
                        val wPx = with(density) {
                            (if (ctrl.elementType == ControlElementType.JOYSTICK) (ctrl.joystickConfig?.sizeDp ?: ctrl.widthDp) else ctrl.widthDp).dp.toPx()
                        }
                        val hPx = with(density) {
                            (if (ctrl.elementType == ControlElementType.JOYSTICK) (ctrl.joystickConfig?.sizeDp ?: ctrl.heightDp) else ctrl.heightDp).dp.toPx()
                        }
                        val cx = (ctrl.xFraction * fullW).coerceIn(wPx / 2f, (fullW - wPx / 2f).coerceAtLeast(wPx / 2f))
                        val cy = (ctrl.yFraction * fullH).coerceIn(hPx / 2f, (fullH - hPx / 2f).coerceAtLeast(hPx / 2f))
                        return Triple(Offset(cx, cy), wPx, hPx)
                    }

                    fun findHitControl(pos: Offset): Pair<ControlElementConfig, Offset>? {
                        if (!controlsVisible) return null
                        // Hit-test buttons first (smaller targets on top), then joysticks
                        val buttons = controls.filter { it.elementType != ControlElementType.JOYSTICK }
                        for (btn in buttons.asReversed()) {
                            val (center, wPx, hPx) = controlRectCenterAndSize(btn)
                            val halfW = wPx / 2f + 6f
                            val halfH = hPx / 2f + 6f
                            if (pos.x in (center.x - halfW)..(center.x + halfW) &&
                                pos.y in (center.y - halfH)..(center.y + halfH)
                            ) {
                                return btn to center
                            }
                        }
                        val joysticks = controls.filter { it.elementType == ControlElementType.JOYSTICK }
                        for (joy in joysticks.asReversed()) {
                            val jCfg = joy.joystickConfig ?: JoystickConfig()
                            val (center, wPx, _) = controlRectCenterAndSize(joy)
                            val hitRadius = (wPx / 2f) * jCfg.movementAreaScale.coerceIn(1.0f, 2.2f)
                            val dist = hypot((pos.x - center.x).toDouble(), (pos.y - center.y).toDouble()).toFloat()
                            if (dist <= hitRadius) {
                                val anchor = if (jCfg.dynamicPosition) pos else center
                                return joy to anchor
                            }
                        }
                        return null
                    }

                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            for (change in event.changes) {
                                val pid = change.id
                                if (change.pressed && !change.previousPressed) {
                                    // NEW FINGER DOWN
                                    val hit = findHitControl(change.position)
                                    if (hit != null) {
                                        val (ctrl, anchor) = hit
                                        if (ctrl.elementType == ControlElementType.JOYSTICK) {
                                            pointerMap[pid] = PointerAssignment.JoystickDrag(ctrl, anchor)
                                            if (ctrl.joystickConfig?.dynamicPosition == true) {
                                                joystickDynamicCenters[ctrl.id] = anchor
                                            }
                                            joystickKnobOffsets[ctrl.id] = Offset.Zero
                                            onActionFeedback?.invoke("Joystick active (${ctrl.name})")
                                        } else {
                                            pointerMap[pid] = PointerAssignment.ButtonHold(ctrl)
                                            activeButtonIds[ctrl.id] = (activeButtonIds[ctrl.id] ?: 0) + 1
                                            if (ctrl.actionBinding == "VIRTUAL_KBD") {
                                                onRequestSoftKeyboard()
                                                onActionFeedback?.invoke("Opened on-screen keyboard")
                                            } else {
                                                inputBridge.dispatchControlElement(ctrl, pressed = true)
                                                val desc = buildString {
                                                    append(ctrl.name)
                                                    append(" → ")
                                                    append(ctrl.actionBinding)
                                                    if (ctrl.secondaryBindings.isNotEmpty()) {
                                                        append(" + ")
                                                        append(ctrl.secondaryBindings.joinToString("+"))
                                                    }
                                                }
                                                onActionFeedback?.invoke(desc)
                                                if (ctrl.behavior == ControlBehavior.REPEAT) {
                                                    repeatJobs[ctrl.id]?.cancel()
                                                    repeatJobs[ctrl.id] = scope.launch {
                                                        while (isActive) {
                                                            delay(ctrl.repeatIntervalMs.coerceIn(50, 1000).toLong())
                                                            inputBridge.dispatchControlElement(ctrl, pressed = false)
                                                            inputBridge.dispatchControlElement(ctrl, pressed = true)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        // Unoccupied screen area -> smooth camera look / virtual mouse drag
                                        pointerMap[pid] = PointerAssignment.CameraLook
                                    }
                                    lastPosMap[pid] = change.position
                                    change.consume()
                                } else if (change.pressed && change.previousPressed) {
                                    // FINGER MOVE
                                    val prev = lastPosMap[pid] ?: change.position
                                    val delta = change.position - prev
                                    lastPosMap[pid] = change.position
                                    when (val assign = pointerMap[pid]) {
                                        is PointerAssignment.JoystickDrag -> {
                                            val jCfg = assign.control.joystickConfig ?: JoystickConfig()
                                            val maxRadiusPx = with(density) { (jCfg.sizeDp.dp.toPx() * 0.44f).coerceAtLeast(24f) }
                                            val dx = change.position.x - assign.anchorCenterPx.x
                                            val dy = change.position.y - assign.anchorCenterPx.y
                                            val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                                            val clamped = if (dist > maxRadiusPx && dist > 0f) {
                                                Offset(dx / dist * maxRadiusPx, dy / dist * maxRadiusPx)
                                            } else {
                                                Offset(dx, dy)
                                            }
                                            joystickKnobOffsets[assign.control.id] = clamped
                                            val normX = (clamped.x / maxRadiusPx).coerceIn(-1f, 1f)
                                            val normY = (clamped.y / maxRadiusPx).coerceIn(-1f, 1f)
                                            inputBridge.dispatchJoystickVector(normX, normY, jCfg)
                                            change.consume()
                                        }
                                        is PointerAssignment.CameraLook -> {
                                            if (delta.x != 0f || delta.y != 0f) {
                                                inputBridge.dispatchLookDelta(
                                                    dx = delta.x,
                                                    dy = delta.y,
                                                    sensitivity = mouseSensitivity,
                                                    invertY = invertMouseY,
                                                    source = "TOUCH"
                                                )
                                                change.consume()
                                            }
                                        }
                                        is PointerAssignment.ButtonHold -> change.consume()
                                        null -> Unit
                                    }
                                } else if (!change.pressed && change.previousPressed) {
                                    // FINGER UP / CANCEL
                                    when (val assign = pointerMap.remove(pid)) {
                                        is PointerAssignment.JoystickDrag -> {
                                            val jCfg = assign.control.joystickConfig ?: JoystickConfig()
                                            if (jCfg.autoCenter) {
                                                joystickKnobOffsets.remove(assign.control.id)
                                                joystickDynamicCenters.remove(assign.control.id)
                                                inputBridge.releaseJoystick(jCfg)
                                            }
                                        }
                                        is PointerAssignment.ButtonHold -> {
                                            val ctrl = assign.control
                                            val rem = ((activeButtonIds[ctrl.id] ?: 1) - 1).coerceAtLeast(0)
                                            if (rem == 0) {
                                                activeButtonIds.remove(ctrl.id)
                                                repeatJobs.remove(ctrl.id)?.cancel()
                                                if (ctrl.actionBinding != "VIRTUAL_KBD" && ctrl.behavior != ControlBehavior.TOGGLE) {
                                                    inputBridge.dispatchControlElement(ctrl, pressed = false)
                                                }
                                            } else {
                                                activeButtonIds[ctrl.id] = rem
                                            }
                                        }
                                        else -> Unit
                                    }
                                    lastPosMap.remove(pid)
                                    change.consume()
                                }
                            }
                        }
                    }
                }
        )

        // Render visible touch controls over the transparent input plane
        if (controlsVisible) {
            controls.forEach { ctrl ->
                val effAlpha = (ctrl.opacity * globalOpacity).coerceIn(0.15f, 0.98f)
                val baseColor = parseHexColor(ctrl.colorHex, Color(0xFF1E293B))
                val accentColor = parseHexColor(ctrl.accentColorHex, Color(0xFF60A5FA))

                if (ctrl.elementType == ControlElementType.JOYSTICK) {
                    val jCfg = ctrl.joystickConfig ?: JoystickConfig()
                    val sizeDp = jCfg.sizeDp.dp
                    val sizePx = with(density) { sizeDp.toPx() }
                    val defaultCx = (ctrl.xFraction * fullW).coerceIn(sizePx / 2f, (fullW - sizePx / 2f).coerceAtLeast(sizePx / 2f))
                    val defaultCy = (ctrl.yFraction * fullH).coerceIn(sizePx / 2f, (fullH - sizePx / 2f).coerceAtLeast(sizePx / 2f))
                    val center = joystickDynamicCenters[ctrl.id] ?: Offset(defaultCx, defaultCy)
                    val knob = joystickKnobOffsets[ctrl.id] ?: Offset.Zero
                    val sprinting = telemetry.joystickSprinting

                    Box(
                        modifier = Modifier
                            .offset { IntOffset((center.x - sizePx / 2f).roundToInt(), (center.y - sizePx / 2f).roundToInt()) }
                            .size(sizeDp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            // Base pad
                            drawCircle(
                                color = baseColor.copy(alpha = effAlpha * 0.65f),
                                radius = r
                            )
                            // Outer ring + sprint threshold guide
                            drawCircle(
                                color = (if (sprinting) Color(0xFF34D399) else accentColor).copy(alpha = (effAlpha + 0.15f).coerceAtMost(1f)),
                                radius = r - 2.dp.toPx(),
                                style = Stroke(width = if (sprinting) 3.dp.toPx() else 1.8.dp.toPx())
                            )
                            // Dead zone guide ring
                            drawCircle(
                                color = Color.White.copy(alpha = 0.16f),
                                radius = r * jCfg.deadZone.coerceIn(0.05f, 0.45f),
                                style = Stroke(width = 1.dp.toPx())
                            )
                            // Thumb knob
                            val knobCenter = Offset(size.width / 2f + knob.x, size.height / 2f + knob.y)
                            drawCircle(
                                color = (if (sprinting) Color(0xFF34D399) else accentColor).copy(alpha = (effAlpha + 0.2f).coerceAtMost(1f)),
                                radius = r * 0.36f,
                                center = knobCenter
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.85f),
                                radius = r * 0.36f,
                                center = knobCenter,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                        if (sprinting) {
                            Text(
                                text = "SPRINT",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = Color(0xFF34D399),
                                modifier = Modifier.align(Alignment.TopCenter)
                            )
                        }
                    }
                } else {
                    val wPx = with(density) { ctrl.widthDp.dp.toPx() }
                    val hPx = with(density) { ctrl.heightDp.dp.toPx() }
                    val cx = (ctrl.xFraction * fullW).coerceIn(wPx / 2f, (fullW - wPx / 2f).coerceAtLeast(wPx / 2f))
                    val cy = (ctrl.yFraction * fullH).coerceIn(hPx / 2f, (fullH - hPx / 2f).coerceAtLeast(hPx / 2f))
                    val isHeld = (activeButtonIds[ctrl.id] ?: 0) > 0
                    val isToggledOn = ctrl.id in telemetry.toggledControlIds
                    val isLit = isHeld || isToggledOn
                    val shape = controlShapeForName(ctrl.shape)
                    val iconVec = controlIconForKey(ctrl.iconKey)

                    Box(
                        modifier = Modifier
                            .offset { IntOffset((cx - wPx / 2f).roundToInt(), (cy - hPx / 2f).roundToInt()) }
                            .size(width = ctrl.widthDp.dp, height = ctrl.heightDp.dp)
                            .graphicsLayer {
                                rotationZ = ctrl.rotationDeg
                                val sc = if (isHeld) 0.93f else 1.0f
                                scaleX = sc
                                scaleY = sc
                            }
                            .clip(shape)
                            .background(
                                if (isLit) accentColor.copy(alpha = (effAlpha + 0.2f).coerceAtMost(1f))
                                else baseColor.copy(alpha = effAlpha)
                            )
                            .border(
                                width = if (isLit) 2.dp else 1.2.dp,
                                color = if (isLit) Color.White else Color.White.copy(alpha = 0.42f),
                                shape = shape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (iconVec != null) {
                                Icon(
                                    imageVector = iconVec,
                                    contentDescription = ctrl.name,
                                    tint = Color.White,
                                    modifier = Modifier.size((minOf(ctrl.widthDp, ctrl.heightDp) * 0.42f).coerceIn(14f, 26f).dp)
                                )
                            }
                            if (iconVec == null || ctrl.heightDp >= 44) {
                                Text(
                                    text = ctrl.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = if (iconVec != null) 9.sp else 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
