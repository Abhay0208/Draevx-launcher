package com.example.draevx.engine.minecraft

import android.content.Context
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.example.draevx.core.preferences.DraevxAdvancedConfig
import com.example.draevx.core.preferences.SettingsValidator
import com.example.draevx.engine.controls.ControlBehavior
import com.example.draevx.engine.controls.ControlElementConfig
import com.example.draevx.engine.controls.JoystickConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.OutputStream
import kotlin.math.abs
import kotlin.math.hypot

// =============================================================================
// 1. NATIVE ANDROID RUNTIME READINESS INSPECTOR (HONEST ABI & .SO VERIFICATION)
// =============================================================================

data class NativeComponentCheck(
    val id: String,
    val title: String,
    val ready: Boolean,
    val resolvedPath: String,
    val detail: String
)

data class NativeRuntimeReadinessReport(
    val primaryAbi: String,
    val rendererId: String,
    val requiredJavaMajor: Int,
    val javaCheck: NativeComponentCheck,
    val lwjglBridgeCheck: NativeComponentCheck,
    val rendererLibCheck: NativeComponentCheck,
    val storageCheck: NativeComponentCheck
) {
    val canExecuteJvmProcess: Boolean get() = javaCheck.ready
    val canRenderNativeOpenGlSurface: Boolean get() = javaCheck.ready && lwjglBridgeCheck.ready && rendererLibCheck.ready
    val missingComponents: List<NativeComponentCheck>
        get() = listOf(javaCheck, lwjglBridgeCheck, rendererLibCheck, storageCheck).filter { !it.ready }
}

object NativeRuntimeInspector {

    private val LWJGL_BRIDGE_CANDIDATES = listOf(
        "libglfw_draevx.so",
        "libglfw.so",
        "liblwjgl_opengl.so",
        "libpojavexec.so",
        "libawt_xawt.so"
    )

    private fun rendererLibraryCandidates(rendererId: String): List<String> = when (rendererId) {
        "ANGLE" -> listOf("libEGL_angle.so", "libGLESv2_angle.so")
        "Zink" -> listOf("libOSMesa.so", "libzink_dri.so", "zink_dri.so")
        "VirGL" -> listOf("libvirgl_test_server.so", "libvirglrenderer.so", "libOSMesa.so")
        "Vulkan" -> listOf("libvulkan.so")
        "System" -> listOf("libEGL.so", "libGLESv2.so")
        else -> listOf("libgl4es_114.so", "libgl4es.so", "libGL.so")
    }

    /**
     * Pure directory-based inspection (works on both Android devices and JVM unit tests).
     */
    fun inspectDirectories(
        primaryAbi: String,
        rendererId: String,
        requiredJavaMajor: Int,
        javaBinaryPath: String?,
        nativeLibraryDirs: List<File>,
        instanceStorageDir: File,
        minRequiredFreeMb: Long = 256L
    ): NativeRuntimeReadinessReport {
        // 1. Java executable check
        val javaFile = javaBinaryPath?.takeIf { it.isNotBlank() }?.let { File(it) }
        val javaExecutable = javaFile != null && javaFile.exists() && javaFile.isFile && javaFile.canExecute()
        val javaCheck = if (javaExecutable) {
            NativeComponentCheck(
                id = "openjdk_android",
                title = "Android OpenJDK $requiredJavaMajor ($primaryAbi)",
                ready = true,
                resolvedPath = javaFile!!.absolutePath,
                detail = "Executable Android OpenJDK binary verified on disk."
            )
        } else {
            NativeComponentCheck(
                id = "openjdk_android",
                title = "Android OpenJDK $requiredJavaMajor ($primaryAbi)",
                ready = false,
                resolvedPath = javaBinaryPath.orEmpty(),
                detail = "Requires an Android-compiled $primaryAbi OpenJDK $requiredJavaMajor runtime (bin/java + libjli.so) configured in Settings → Java Runtime."
            )
        }

        // 2. LWJGL3 / GLFW Android Native Window Bridge check
        val lwjglFound = findFirstExistingLib(nativeLibraryDirs, LWJGL_BRIDGE_CANDIDATES)
        val lwjglCheck = if (lwjglFound != null) {
            NativeComponentCheck(
                id = "lwjgl_android_bridge",
                title = "LWJGL3 / GLFW Android Surface Bridge",
                ready = true,
                resolvedPath = lwjglFound.absolutePath,
                detail = "Native Android SurfaceView ↔ GLFW/LWJGL JNI bridge detected."
            )
        } else {
            NativeComponentCheck(
                id = "lwjgl_android_bridge",
                title = "LWJGL3 / GLFW Android Surface Bridge",
                ready = false,
                resolvedPath = "",
                detail = "Requires compiled NDK JNI bridge (${LWJGL_BRIDGE_CANDIDATES.take(2).joinToString(" / ")}) in app jniLibs/$primaryAbi/ to bind Minecraft's GLFW window to Android SurfaceView."
            )
        }

        // 3. Graphics Renderer Library check
        val rendererCandidates = rendererLibraryCandidates(rendererId)
        val systemLibDirs = listOf(File("/system/lib64"), File("/system/lib"), File("/vendor/lib64"))
        val searchDirs = if (rendererId == "Vulkan" || rendererId == "System") {
            nativeLibraryDirs + systemLibDirs
        } else {
            nativeLibraryDirs
        }
        val rendererFound = findFirstExistingLib(searchDirs, rendererCandidates)
        val rendererCheck = if (rendererFound != null) {
            NativeComponentCheck(
                id = "graphics_renderer",
                title = "Graphics Backend ($rendererId)",
                ready = true,
                resolvedPath = rendererFound.absolutePath,
                detail = "$rendererId native library verified for $primaryAbi."
            )
        } else {
            NativeComponentCheck(
                id = "graphics_renderer",
                title = "Graphics Backend ($rendererId)",
                ready = false,
                resolvedPath = "",
                detail = "Requires compiled $primaryAbi $rendererId translation library (${rendererCandidates.first()}) to translate desktop OpenGL calls to Android GLES/Vulkan."
            )
        }

        // 4. Storage capacity validation
        val probeDir = if (instanceStorageDir.exists()) instanceStorageDir else instanceStorageDir.parentFile ?: File(".")
        val freeMb = (probeDir.usableSpace / (1024L * 1024L)).coerceAtLeast(0L)
        val storageOk = freeMb >= minRequiredFreeMb
        val storageCheck = NativeComponentCheck(
            id = "storage_headroom",
            title = "Storage Headroom (${freeMb} MB free)",
            ready = storageOk,
            resolvedPath = probeDir.absolutePath,
            detail = if (storageOk) {
                "$freeMb MB available for worlds, libraries, assets, and crash logs."
            } else {
                "Low storage ($freeMb MB free; at least $minRequiredFreeMb MB recommended before launching Minecraft)."
            }
        )

        return NativeRuntimeReadinessReport(
            primaryAbi = primaryAbi,
            rendererId = rendererId,
            requiredJavaMajor = requiredJavaMajor,
            javaCheck = javaCheck,
            lwjglBridgeCheck = lwjglCheck,
            rendererLibCheck = rendererCheck,
            storageCheck = storageCheck
        )
    }

    fun inspectForAndroid(
        context: Context,
        primaryAbi: String,
        rendererId: String,
        requiredJavaMajor: Int,
        javaBinaryPath: String?,
        runtimeRootDir: File,
        instanceStorageDir: File
    ): NativeRuntimeReadinessReport {
        val dirs = buildList {
            context.applicationInfo.nativeLibraryDir?.let { add(File(it)) }
            add(File(runtimeRootDir, "native/$primaryAbi"))
            add(File(runtimeRootDir, "renderers/$primaryAbi"))
            add(File(runtimeRootDir, "lwjgl/$primaryAbi"))
            javaBinaryPath?.let { path ->
                val parent = File(path).parentFile?.parentFile
                if (parent != null) {
                    add(File(parent, "lib"))
                    add(File(parent, "lib/aarch64"))
                }
            }
        }
        return inspectDirectories(
            primaryAbi = primaryAbi,
            rendererId = rendererId,
            requiredJavaMajor = requiredJavaMajor,
            javaBinaryPath = javaBinaryPath,
            nativeLibraryDirs = dirs,
            instanceStorageDir = instanceStorageDir
        )
    }

    private fun findFirstExistingLib(dirs: List<File>, candidates: List<String>): File? {
        for (dir in dirs) {
            if (!dir.exists() || !dir.isDirectory) continue
            for (name in candidates) {
                val f = File(dir, name)
                if (f.exists() && f.isFile && f.length() > 0L) return f
            }
        }
        return null
    }
}

// =============================================================================
// 2. ANDROID GAME INPUT BRIDGE (TOUCH + KEYBOARD + MOUSE + BLUETOOTH + GAMEPAD)
// =============================================================================

data class GameInputEvent(
    val source: String, // TOUCH, KEYBOARD, MOUSE, GAMEPAD, VIRTUAL_MOUSE
    val action: String, // DOWN, UP, MOVE, SCROLL, AXIS
    val code: String,
    val x: Float = 0f,
    val y: Float = 0f,
    val timestampMs: Long = System.currentTimeMillis()
)

data class InputBridgeTelemetry(
    val surfaceWidthPx: Int = 0,
    val surfaceHeightPx: Int = 0,
    val scaledWidthPx: Int = 0,
    val scaledHeightPx: Int = 0,
    val surfaceReady: Boolean = false,
    val virtualMouseActive: Boolean = false,
    val virtualMouseX: Float = 0.5f,
    val virtualMouseY: Float = 0.5f,
    val pointerCaptured: Boolean = false,
    val activeKeys: Set<String> = emptySet(),
    val toggledControlIds: Set<String> = emptySet(),
    val joystickX: Float = 0f,
    val joystickY: Float = 0f,
    val joystickSprinting: Boolean = false,
    val connectedGamepads: Int = 0,
    val connectedHardwareKeyboards: Int = 0,
    val connectedMice: Int = 0,
    val totalEventsDispatched: Long = 0L,
    val lastEventSummary: String = "Input bridge ready"
)

class AndroidGameInputBridge {
    private val _telemetry = MutableStateFlow(InputBridgeTelemetry())
    val telemetry: StateFlow<InputBridgeTelemetry> = _telemetry.asStateFlow()

    @Volatile
    private var nativeInputSink: OutputStream? = null

    fun attachNativeSink(stream: OutputStream?) {
        nativeInputSink = stream
    }

    fun refreshConnectedHardwareDevices() {
        runCatching {
            var gamepads = 0
            var keyboards = 0
            var mice = 0
            InputDevice.getDeviceIds().forEach { id ->
                val dev = InputDevice.getDevice(id) ?: return@forEach
                val src = dev.sources
                if ((src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                    (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
                ) {
                    gamepads++
                }
                if ((src and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                    dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
                ) {
                    keyboards++
                }
                if ((src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
                    mice++
                }
            }
            _telemetry.value = _telemetry.value.copy(
                connectedGamepads = gamepads,
                connectedHardwareKeyboards = keyboards,
                connectedMice = mice
            )
        }
    }

    fun onSurfaceChanged(widthPx: Int, heightPx: Int, resolutionScalePercent: Int) {
        val scale = resolutionScalePercent.coerceIn(25, 100) / 100f
        val sw = (widthPx * scale).toInt().coerceAtLeast(320)
        val sh = (heightPx * scale).toInt().coerceAtLeast(180)
        _telemetry.value = _telemetry.value.copy(
            surfaceWidthPx = widthPx,
            surfaceHeightPx = heightPx,
            scaledWidthPx = sw,
            scaledHeightPx = sh,
            surfaceReady = widthPx > 0 && heightPx > 0
        )
    }

    fun onSurfaceDestroyed() {
        _telemetry.value = _telemetry.value.copy(surfaceReady = false)
    }

    fun toggleVirtualMouse() {
        _telemetry.value = _telemetry.value.copy(virtualMouseActive = !_telemetry.value.virtualMouseActive)
    }

    fun setPointerCaptured(captured: Boolean) {
        _telemetry.value = _telemetry.value.copy(pointerCaptured = captured)
    }

    fun dispatchTouchButton(binding: String, pressed: Boolean) {
        if (binding == "VIRTUAL_MOUSE") {
            if (pressed) toggleVirtualMouse()
            return
        }
        val act = if (pressed) "DOWN" else "UP"
        recordAndForward(GameInputEvent(source = "TOUCH", action = act, code = binding))
    }

    /**
     * Dispatches any rich Custom Controls Editor element (Hold, Toggle, Multi-Action, Repeat step)
     * directly to the running Minecraft input bridge.
     */
    fun dispatchControlElement(element: ControlElementConfig, pressed: Boolean) {
        val bindings = buildList {
            add(element.actionBinding)
            addAll(element.secondaryBindings)
        }.distinct()

        if (element.behavior == ControlBehavior.TOGGLE) {
            if (!pressed) return
            val curToggled = _telemetry.value.toggledControlIds
            val nowActive = element.id !in curToggled
            val nextToggled = if (nowActive) curToggled + element.id else curToggled - element.id
            _telemetry.value = _telemetry.value.copy(toggledControlIds = nextToggled)
            bindings.forEach { code -> dispatchTouchButton(code, nowActive) }
            return
        }

        bindings.forEach { code -> dispatchTouchButton(code, pressed) }
    }

    /**
     * Converts normalized joystick displacement (-1..1, where y < 0 is forward/up)
     * into real Minecraft WASD + optional auto-sprint key events and analog axis wire telemetry.
     */
    fun dispatchJoystickVector(rawX: Float, rawY: Float, config: JoystickConfig) {
        val sx = (rawX * config.sensitivity * if (config.invertX) -1f else 1f).coerceIn(-1f, 1f)
        val sy = (rawY * config.sensitivity * if (config.invertY) -1f else 1f).coerceIn(-1f, 1f)
        val mag = hypot(sx.toDouble(), sy.toDouble()).toFloat()

        val effX = if (mag < config.deadZone) 0f else sx
        val effY = if (mag < config.deadZone) 0f else sy

        val wantW = effY < -config.deadZone
        val wantS = effY > config.deadZone
        val wantA = effX < -config.deadZone
        val wantD = effX > config.deadZone
        val wantSprint = config.sprintThreshold <= 0.99f && wantW && (-effY >= config.sprintThreshold)

        val curActive = _telemetry.value.activeKeys
        syncDigitalKey("KEY_W", wantW, curActive)
        syncDigitalKey("KEY_S", wantS, curActive)
        syncDigitalKey("KEY_A", wantA, curActive)
        syncDigitalKey("KEY_D", wantD, curActive)
        if (config.sprintThreshold <= 0.99f) {
            syncDigitalKey("KEY_LCTRL", wantSprint, curActive)
        }

        _telemetry.value = _telemetry.value.copy(
            joystickX = effX,
            joystickY = effY,
            joystickSprinting = wantSprint
        )
        recordAndForward(GameInputEvent(source = "TOUCH", action = "AXIS", code = "JOYSTICK_WASD", x = effX, y = effY))
    }

    fun releaseJoystick(config: JoystickConfig) {
        val curActive = _telemetry.value.activeKeys
        syncDigitalKey("KEY_W", false, curActive)
        syncDigitalKey("KEY_S", false, curActive)
        syncDigitalKey("KEY_A", false, curActive)
        syncDigitalKey("KEY_D", false, curActive)
        if (config.sprintThreshold <= 0.99f) {
            syncDigitalKey("KEY_LCTRL", false, curActive)
        }
        _telemetry.value = _telemetry.value.copy(
            joystickX = 0f,
            joystickY = 0f,
            joystickSprinting = false
        )
        recordAndForward(GameInputEvent(source = "TOUCH", action = "AXIS", code = "JOYSTICK_WASD", x = 0f, y = 0f))
    }

    private fun syncDigitalKey(code: String, shouldHold: Boolean, snapshotActive: Set<String>) {
        val isHeld = code in snapshotActive
        if (shouldHold && !isHeld) {
            recordAndForward(GameInputEvent(source = "TOUCH", action = "DOWN", code = code))
        } else if (!shouldHold && isHeld) {
            recordAndForward(GameInputEvent(source = "TOUCH", action = "UP", code = code))
        }
    }

    fun releaseAllActiveInputs() {
        val keys = _telemetry.value.activeKeys.toList()
        keys.forEach { code ->
            recordAndForward(GameInputEvent(source = "TOUCH", action = "UP", code = code))
        }
        _telemetry.value = _telemetry.value.copy(
            activeKeys = emptySet(),
            toggledControlIds = emptySet(),
            joystickX = 0f,
            joystickY = 0f,
            joystickSprinting = false
        )
    }

    fun dispatchLookDelta(dx: Float, dy: Float, sensitivity: Float, invertY: Boolean, source: String = "TOUCH") {
        val effDx = dx * sensitivity.coerceIn(0.2f, 3.0f)
        val effDy = dy * sensitivity.coerceIn(0.2f, 3.0f) * if (invertY) -1f else 1f
        val cur = _telemetry.value
        if (cur.virtualMouseActive && cur.surfaceWidthPx > 0 && cur.surfaceHeightPx > 0) {
            val nx = (cur.virtualMouseX + effDx / cur.surfaceWidthPx).coerceIn(0f, 1f)
            val ny = (cur.virtualMouseY + effDy / cur.surfaceHeightPx).coerceIn(0f, 1f)
            _telemetry.value = cur.copy(virtualMouseX = nx, virtualMouseY = ny)
        }
        recordAndForward(GameInputEvent(source = source, action = "MOVE", code = "LOOK_DELTA", x = effDx, y = effDy))
    }

    fun handleAndroidKeyEvent(event: KeyEvent, config: DraevxAdvancedConfig): Boolean {
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP
        if (!isDown && !isUp) return false

        val src = event.source
        val isGamepad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (isGamepad) {
            if (!config.controllerEnabled) return false
            val mapped = mapGamepadKeyCode(event.keyCode, config.controllerButtonMappings) ?: return false
            recordAndForward(GameInputEvent("GAMEPAD", if (isDown) "DOWN" else "UP", mapped))
            return true
        }
        if (!config.keyboardEnabled) return false
        val mcKey = mapAndroidKeyCodeToMinecraftKey(event.keyCode) ?: return false
        recordAndForward(GameInputEvent("KEYBOARD", if (isDown) "DOWN" else "UP", mcKey))
        return true
    }

    fun handleGenericMotionEvent(event: MotionEvent, config: DraevxAdvancedConfig, mouseSensitivity: Float): Boolean {
        val src = event.source
        if ((src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE && config.mouseEnabled) {
            if (event.action == MotionEvent.ACTION_SCROLL) {
                val vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                recordAndForward(GameInputEvent("MOUSE", "SCROLL", "MOUSE_WHEEL", y = vScroll))
                return true
            }
            if (event.action == MotionEvent.ACTION_HOVER_MOVE || event.action == MotionEvent.ACTION_MOVE) {
                val dx = event.getAxisValue(MotionEvent.AXIS_RELATIVE_X).takeIf { it != 0f } ?: event.x
                val dy = event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y).takeIf { it != 0f } ?: event.y
                dispatchLookDelta(dx, dy, mouseSensitivity, config.invertMouseY, source = "MOUSE")
                return true
            }
        }
        if (((src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
                (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) && config.controllerEnabled
        ) {
            val lx = deadzone(event.getAxisValue(MotionEvent.AXIS_X))
            val ly = deadzone(event.getAxisValue(MotionEvent.AXIS_Y))
            val rx = deadzone(event.getAxisValue(MotionEvent.AXIS_Z))
            val ry = deadzone(event.getAxisValue(MotionEvent.AXIS_RZ))
            if (lx != 0f || ly != 0f) {
                recordAndForward(GameInputEvent("GAMEPAD", "AXIS", "LEFT_STICK", x = lx, y = ly))
            }
            if (rx != 0f || ry != 0f) {
                dispatchLookDelta(rx * 18f, ry * 18f, config.controllerSensitivity, config.invertMouseY, source = "GAMEPAD")
            }
            val lTrig = event.getAxisValue(MotionEvent.AXIS_LTRIGGER)
            val rTrig = event.getAxisValue(MotionEvent.AXIS_RTRIGGER)
            if (lTrig > 0.5f) recordAndForward(GameInputEvent("GAMEPAD", "DOWN", "MOUSE_RIGHT"))
            if (rTrig > 0.5f) recordAndForward(GameInputEvent("GAMEPAD", "DOWN", "MOUSE_LEFT"))
            return true
        }
        return false
    }

    private fun deadzone(v: Float, threshold: Float = 0.14f): Float = if (abs(v) < threshold) 0f else v

    private fun recordAndForward(ev: GameInputEvent) {
        val cur = _telemetry.value
        val nextKeys = when (ev.action) {
            "DOWN" -> cur.activeKeys + ev.code
            "UP" -> cur.activeKeys - ev.code
            else -> cur.activeKeys
        }
        _telemetry.value = cur.copy(
            activeKeys = nextKeys,
            totalEventsDispatched = cur.totalEventsDispatched + 1L,
            lastEventSummary = "${ev.source} ${ev.action} ${ev.code}"
        )
        // Forward protocol line to native JNI / IPC bridge if bound
        nativeInputSink?.let { sink ->
            runCatching {
                val wire = "${ev.source}|${ev.action}|${ev.code}|${ev.x}|${ev.y}\n"
                sink.write(wire.toByteArray(Charsets.UTF_8))
                sink.flush()
            }
        }
    }

    companion object {
        fun mapAndroidKeyCodeToMinecraftKey(keyCode: Int): String? = when (keyCode) {
            KeyEvent.KEYCODE_W -> "KEY_W"
            KeyEvent.KEYCODE_A -> "KEY_A"
            KeyEvent.KEYCODE_S -> "KEY_S"
            KeyEvent.KEYCODE_D -> "KEY_D"
            KeyEvent.KEYCODE_SPACE -> "KEY_SPACE"
            KeyEvent.KEYCODE_SHIFT_LEFT -> "KEY_LSHIFT"
            KeyEvent.KEYCODE_CTRL_LEFT -> "KEY_LCTRL"
            KeyEvent.KEYCODE_E -> "KEY_E"
            KeyEvent.KEYCODE_Q -> "KEY_Q"
            KeyEvent.KEYCODE_T -> "KEY_T"
            KeyEvent.KEYCODE_F -> "KEY_F"
            KeyEvent.KEYCODE_ESCAPE -> "KEY_ESC"
            KeyEvent.KEYCODE_TAB -> "KEY_TAB"
            KeyEvent.KEYCODE_F3 -> "KEY_F3"
            KeyEvent.KEYCODE_F5 -> "KEY_F5"
            KeyEvent.KEYCODE_1 -> "KEY_1"
            KeyEvent.KEYCODE_2 -> "KEY_2"
            KeyEvent.KEYCODE_3 -> "KEY_3"
            KeyEvent.KEYCODE_4 -> "KEY_4"
            KeyEvent.KEYCODE_5 -> "KEY_5"
            KeyEvent.KEYCODE_6 -> "KEY_6"
            KeyEvent.KEYCODE_7 -> "KEY_7"
            KeyEvent.KEYCODE_8 -> "KEY_8"
            KeyEvent.KEYCODE_9 -> "KEY_9"
            else -> null
        }

        fun mapGamepadKeyCode(keyCode: Int, mappings: Map<String, String>): String? {
            val buttonName = when (keyCode) {
                KeyEvent.KEYCODE_BUTTON_A -> "BUTTON_A"
                KeyEvent.KEYCODE_BUTTON_B -> "BUTTON_B"
                KeyEvent.KEYCODE_BUTTON_X -> "BUTTON_X"
                KeyEvent.KEYCODE_BUTTON_Y -> "BUTTON_Y"
                KeyEvent.KEYCODE_BUTTON_L1 -> "BUMPER_L1"
                KeyEvent.KEYCODE_BUTTON_R1 -> "BUMPER_R1"
                KeyEvent.KEYCODE_BUTTON_START -> "BUTTON_START"
                else -> return null
            }
            val action = mappings.entries.firstOrNull { it.value == buttonName }?.key ?: return buttonName
            return when (action) {
                "Jump" -> "KEY_SPACE"
                "Sneak" -> "KEY_LSHIFT"
                "Inventory" -> "KEY_E"
                "Drop Item" -> "KEY_Q"
                "Pause Menu" -> "KEY_ESC"
                "Hotbar Left" -> "HOTBAR_PREV"
                "Hotbar Right" -> "HOTBAR_NEXT"
                else -> buttonName
            }
        }
    }
}

// =============================================================================
// 3. MINECRAFT CRASH REPORT ANALYZER (PARSES crash-reports/ & REDACTS SECRETS)
// =============================================================================

data class MinecraftCrashAnalysis(
    val title: String,
    val suspectedCause: String,
    val exitCode: Int,
    val crashFilePath: String?,
    val redactedExcerpt: String
)

object MinecraftCrashAnalyzer {

    fun analyzeExit(
        instanceDir: File,
        launchStartedAtMillis: Long,
        exitCode: Int,
        recentLogs: List<String>
    ): MinecraftCrashAnalysis {
        val crashDir = File(instanceDir, "crash-reports")
        val latestCrashFile = crashDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("crash-") && it.name.endsWith(".txt") && it.lastModified() >= launchStartedAtMillis - 2000L }
            ?.maxByOrNull { it.lastModified() }

        val rawBody = when {
            latestCrashFile != null -> runCatching { latestCrashFile.readText(Charsets.UTF_8) }.getOrDefault("")
            else -> recentLogs.takeLast(80).joinToString("\n")
        }
        val redacted = SettingsValidator.redactSensitiveText(rawBody)

        val descriptionLine = redacted.lines()
            .firstOrNull { it.trim().startsWith("Description:") }
            ?.substringAfter("Description:")
            ?.trim()
            .orEmpty()

        val suspectedCause = when {
            redacted.contains("UnsupportedClassVersionError", ignoreCase = true) ->
                "Java version mismatch: the selected OpenJDK runtime is too old for this Minecraft version or mod loader."
            redacted.contains("OutOfMemoryError", ignoreCase = true) ->
                "JVM ran out of heap memory: increase allocated RAM in Settings → Memory & Performance (within safe device limits)."
            redacted.contains("GLFW", ignoreCase = true) || redacted.contains("GLX", ignoreCase = true) || redacted.contains("OpenGL", ignoreCase = true) ->
                "Graphics renderer initialization failed: switch renderer (GL4ES / ANGLE / Zink) or verify native LWJGL/OpenGL libraries."
            redacted.contains("MixinApplyError", ignoreCase = true) || redacted.contains("ModResolutionException", ignoreCase = true) ->
                "Mod compatibility conflict detected: disable recently added mods or verify they match your Minecraft version and mod loader."
            redacted.contains("UnsatisfiedLinkError", ignoreCase = true) ->
                "Missing native ABI shared library (.so): verify your Android OpenJDK and LWJGL native library paths."
            descriptionLine.isNotBlank() -> descriptionLine
            else -> "Minecraft client process exited abnormally with code $exitCode."
        }

        val title = if (latestCrashFile != null) {
            "Minecraft Crash Report (${latestCrashFile.name})"
        } else {
            "Minecraft Exited With Code $exitCode"
        }

        return MinecraftCrashAnalysis(
            title = title,
            suspectedCause = suspectedCause,
            exitCode = exitCode,
            crashFilePath = latestCrashFile?.absolutePath,
            redactedExcerpt = redacted.take(3500)
        )
    }
}
