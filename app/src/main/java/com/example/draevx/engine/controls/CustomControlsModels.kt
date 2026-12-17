package com.example.draevx.engine.controls

import java.util.Locale
import java.util.UUID

// =============================================================================
// 1. REAL MINECRAFT INPUT ACTION CATALOG (ONLY EXECUTABLE ACTIONS)
// =============================================================================

data class MinecraftActionSpec(
    val code: String,
    val displayName: String,
    val shortLabel: String,
    val category: String, // Movement, Combat, Interaction, Utility
    val defaultIconKey: String,
    val supportsHold: Boolean = true,
    val supportsToggle: Boolean = true,
    val supportsRepeat: Boolean = false
)

object MinecraftActionCatalog {
    val ALL_ACTIONS: List<MinecraftActionSpec> = listOf(
        // Movement
        MinecraftActionSpec("KEY_W", "Move Forward", "W", "Movement", "arrow_up"),
        MinecraftActionSpec("KEY_S", "Move Backward", "S", "Movement", "arrow_down"),
        MinecraftActionSpec("KEY_A", "Strafe Left", "A", "Movement", "arrow_left"),
        MinecraftActionSpec("KEY_D", "Strafe Right", "D", "Movement", "arrow_right"),
        MinecraftActionSpec("JOYSTICK_WASD", "Movement Joystick", "JOY", "Movement", "joystick", supportsToggle = false),
        MinecraftActionSpec("KEY_LCTRL", "Sprint", "SPR", "Movement", "sprint"),

        // Combat
        MinecraftActionSpec("MOUSE_LEFT", "Attack / Break", "ATK", "Combat", "sword", supportsRepeat = true),
        MinecraftActionSpec("MOUSE_RIGHT", "Use Item / Block", "USE", "Combat", "shield", supportsRepeat = true),
        MinecraftActionSpec("KEY_F", "Swap Hands (Offhand)", "OFF", "Combat", "swap"),
        MinecraftActionSpec("KEY_Q", "Drop Item", "Q", "Combat", "drop", supportsRepeat = true),
        MinecraftActionSpec("HOTBAR_PREV", "Hotbar Previous", "◀H", "Combat", "hotbar_prev", supportsToggle = false),
        MinecraftActionSpec("HOTBAR_NEXT", "Hotbar Next", "H▶", "Combat", "hotbar_next", supportsToggle = false),
        MinecraftActionSpec("KEY_1", "Hotbar Slot 1", "1", "Combat", "slot", supportsToggle = false),
        MinecraftActionSpec("KEY_2", "Hotbar Slot 2", "2", "Combat", "slot", supportsToggle = false),
        MinecraftActionSpec("KEY_3", "Hotbar Slot 3", "3", "Combat", "slot", supportsToggle = false),
        MinecraftActionSpec("KEY_4", "Hotbar Slot 4", "4", "Combat", "slot", supportsToggle = false),
        MinecraftActionSpec("KEY_5", "Hotbar Slot 5", "5", "Combat", "slot", supportsToggle = false),
        MinecraftActionSpec("KEY_6", "Hotbar Slot 6", "6", "Combat", "slot", supportsToggle = false),
        MinecraftActionSpec("KEY_7", "Hotbar Slot 7", "7", "Combat", "slot", supportsToggle = false),
        MinecraftActionSpec("KEY_8", "Hotbar Slot 8", "8", "Combat", "slot", supportsToggle = false),
        MinecraftActionSpec("KEY_9", "Hotbar Slot 9", "9", "Combat", "slot", supportsToggle = false),

        // Interaction
        MinecraftActionSpec("KEY_SPACE", "Jump / Fly Up", "JMP", "Interaction", "jump", supportsRepeat = true),
        MinecraftActionSpec("KEY_LSHIFT", "Sneak / Crouch", "SNK", "Interaction", "sneak"),
        MinecraftActionSpec("KEY_E", "Inventory", "INV", "Interaction", "bag", supportsToggle = false),
        MinecraftActionSpec("KEY_T", "Chat", "CHAT", "Interaction", "chat", supportsToggle = false),
        MinecraftActionSpec("KEY_ESC", "Pause Menu", "ESC", "Interaction", "menu", supportsToggle = false),
        MinecraftActionSpec("KEY_F5", "Camera Perspective", "F5", "Interaction", "camera", supportsToggle = false),
        MinecraftActionSpec("MOUSE_MIDDLE", "Pick Block", "PICK", "Interaction", "pick", supportsToggle = false),

        // Utility
        MinecraftActionSpec("KEY_F3", "Debug Overlay (F3)", "F3", "Utility", "debug", supportsToggle = false),
        MinecraftActionSpec("KEY_TAB", "Player List (Tab)", "TAB", "Utility", "list"),
        MinecraftActionSpec("VIRTUAL_MOUSE", "Virtual Mouse Cursor", "MSE", "Utility", "mouse", supportsToggle = false),
        MinecraftActionSpec("VIRTUAL_KBD", "On-Screen Keyboard", "KBD", "Utility", "keyboard", supportsToggle = false)
    )

    val VALID_ACTION_CODES: Set<String> = ALL_ACTIONS.map { it.code }.toSet()
    val CATEGORIES: List<String> = listOf("Movement", "Combat", "Interaction", "Utility")

    fun byCode(code: String): MinecraftActionSpec? =
        ALL_ACTIONS.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }

    fun isSupportedAction(code: String): Boolean =
        code.trim().uppercase(Locale.US) in VALID_ACTION_CODES
}

// =============================================================================
// 2. RICH CONTROL ELEMENT & ADVANCED JOYSTICK DATA MODELS
// =============================================================================

enum class ControlElementType(val label: String) {
    BUTTON("Button"),
    JOYSTICK("Joystick"),
    TOGGLE_BUTTON("Toggle Button"),
    HOLD_BUTTON("Hold Button"),
    MULTI_ACTION_BUTTON("Multi-Action")
}

enum class ControlBehavior(val label: String) {
    HOLD("Hold"),
    TOGGLE("Toggle"),
    REPEAT("Repeat")
}

data class JoystickConfig(
    val sizeDp: Int = 136,
    val movementAreaScale: Float = 1.45f, // 1.0..2.2 outer touch zone multiplier
    val deadZone: Float = 0.14f,          // 0.05..0.45
    val sensitivity: Float = 1.0f,        // 0.4..2.5
    val dynamicPosition: Boolean = false, // dynamic follows thumb in left zone; fixed stays anchored
    val invertX: Boolean = false,
    val invertY: Boolean = false,
    val sprintThreshold: Float = 0.86f,   // 0.65..1.0; >0.99 disables auto-sprint
    val autoCenter: Boolean = true
)

data class ControlElementConfig(
    val id: String = "ctrl_${UUID.randomUUID().toString().take(6)}",
    val name: String,
    val label: String,
    val iconKey: String = "none",
    val elementType: ControlElementType = ControlElementType.BUTTON,
    val shape: String = "Rounded", // Circle, Rounded, Square, Pill
    val xFraction: Float,          // 0.02..0.96
    val yFraction: Float,          // 0.05..0.94
    val widthDp: Int = 56,         // 36..180
    val heightDp: Int = 56,        // 36..180
    val rotationDeg: Float = 0f,   // -180..180
    val opacity: Float = 0.78f,    // 0.15..1.0
    val colorHex: String = "#1E293B",
    val accentColorHex: String = "#60A5FA",
    val locked: Boolean = false,
    val actionBinding: String,
    val secondaryBindings: List<String> = emptyList(),
    val behavior: ControlBehavior = ControlBehavior.HOLD,
    val repeatIntervalMs: Int = 120,
    val joystickConfig: JoystickConfig? = null
)

data class ControlValidationWarning(
    val controlId: String,
    val severity: String, // WARNING, ERROR
    val message: String
)

object ControlLayoutValidator {
    fun validate(controls: List<ControlElementConfig>): List<ControlValidationWarning> {
        val warnings = mutableListOf<ControlValidationWarning>()
        val joysticks = controls.filter { it.elementType == ControlElementType.JOYSTICK }
        if (joysticks.size > 1) {
            joysticks.drop(1).forEach { j ->
                warnings.add(
                    ControlValidationWarning(
                        controlId = j.id,
                        severity = "WARNING",
                        message = "Multiple joysticks present ('${j.name}') — simultaneous stick vectors may conflict."
                    )
                )
            }
        }

        // Check unsupported bindings
        controls.forEach { ctrl ->
            if (!MinecraftActionCatalog.isSupportedAction(ctrl.actionBinding)) {
                warnings.add(
                    ControlValidationWarning(
                        controlId = ctrl.id,
                        severity = "ERROR",
                        message = "'${ctrl.name}' uses unsupported binding '${ctrl.actionBinding}'."
                    )
                )
            }
            ctrl.secondaryBindings.forEach { sec ->
                if (!MinecraftActionCatalog.isSupportedAction(sec)) {
                    warnings.add(
                        ControlValidationWarning(
                            controlId = ctrl.id,
                            severity = "ERROR",
                            message = "'${ctrl.name}' has unsupported secondary action '$sec'."
                        )
                    )
                }
            }
        }

        // Flag conflicting Hold vs Toggle on the exact same key (allow valid duplicates of same behavior!)
        val byBinding = controls.filter { it.elementType != ControlElementType.JOYSTICK }.groupBy { it.actionBinding }
        byBinding.forEach { (binding, list) ->
            if (list.size > 1) {
                val behaviors = list.map { it.behavior }.toSet()
                if (ControlBehavior.TOGGLE in behaviors && ControlBehavior.HOLD in behaviors) {
                    list.forEach { c ->
                        warnings.add(
                            ControlValidationWarning(
                                controlId = c.id,
                                severity = "WARNING",
                                message = "Conflicting Hold & Toggle buttons both bound to $binding ('${c.name}')."
                            )
                        )
                    }
                }
            }
        }

        return warnings
    }
}

// =============================================================================
// 3. 8 BUILT-IN CONTROL PROFILES (INCLUDING ADVANCED JOYSTICK & SPECIALIZED)
// =============================================================================

object CustomControlProfileCatalog {

    val BUILT_IN_PROFILE_NAMES: List<String> = listOf(
        "Classic Minecraft",
        "Compact",
        "Survival",
        "PvP",
        "Builder",
        "Exploration",
        "Controller-inspired",
        "Custom"
    )

    val COLOR_SWATCHES: List<Pair<String, String>> = listOf(
        "Slate" to "#1E293B",
        "Azure" to "#1D4ED8",
        "Cyan" to "#0E7490",
        "Sakura" to "#BE185D",
        "Emerald" to "#047857",
        "Amber" to "#B45309",
        "Crimson" to "#B91C1C",
        "Obsidian" to "#0F172A"
    )

    val ICON_KEYS: List<Pair<String, String>> = listOf(
        "none" to "Text Only",
        "arrow_up" to "Up",
        "arrow_down" to "Down",
        "arrow_left" to "Left",
        "arrow_right" to "Right",
        "joystick" to "Joystick",
        "sword" to "Attack",
        "shield" to "Use/Block",
        "jump" to "Jump",
        "sneak" to "Sneak",
        "sprint" to "Sprint",
        "bag" to "Inventory",
        "chat" to "Chat",
        "menu" to "Pause",
        "camera" to "Perspective",
        "swap" to "Swap Hands",
        "drop" to "Drop",
        "pick" to "Pick Block",
        "mouse" to "Mouse",
        "keyboard" to "Keyboard",
        "debug" to "Debug"
    )

    fun controlsForProfile(profileName: String): List<ControlElementConfig> = when (profileName) {
        "Compact" -> listOf(
            ControlElementConfig("c_joy", "Move Stick", "JOY", "joystick", ControlElementType.JOYSTICK, "Circle", 0.12f, 0.72f, 118, 118, opacity = 0.74f, actionBinding = "JOYSTICK_WASD", joystickConfig = JoystickConfig(sizeDp = 118, deadZone = 0.15f, sprintThreshold = 0.85f)),
            ControlElementConfig("c_snk", "Sneak", "SNK", "sneak", ControlElementType.TOGGLE_BUTTON, "Rounded", 0.24f, 0.82f, 48, 48, opacity = 0.72f, actionBinding = "KEY_LSHIFT", behavior = ControlBehavior.TOGGLE),
            ControlElementConfig("c_esc", "Pause", "ESC", "menu", ControlElementType.BUTTON, "Rounded", 0.04f, 0.10f, 48, 38, opacity = 0.68f, actionBinding = "KEY_ESC"),
            ControlElementConfig("c_inv", "Inventory", "INV", "bag", ControlElementType.BUTTON, "Rounded", 0.74f, 0.80f, 48, 46, opacity = 0.72f, actionBinding = "KEY_E"),
            ControlElementConfig("c_atk", "Attack", "ATK", "sword", ControlElementType.HOLD_BUTTON, "Circle", 0.79f, 0.56f, 56, 56, opacity = 0.78f, colorHex = "#991B1B", actionBinding = "MOUSE_LEFT"),
            ControlElementConfig("c_use", "Use", "USE", "shield", ControlElementType.HOLD_BUTTON, "Circle", 0.89f, 0.48f, 56, 56, opacity = 0.78f, colorHex = "#1D4ED8", actionBinding = "MOUSE_RIGHT"),
            ControlElementConfig("c_jmp", "Jump", "JMP", "jump", ControlElementType.HOLD_BUTTON, "Circle", 0.88f, 0.74f, 62, 62, opacity = 0.80f, colorHex = "#047857", actionBinding = "KEY_SPACE")
        )
        "Survival" -> listOf(
            ControlElementConfig("s_esc", "Pause", "MENU", "menu", ControlElementType.BUTTON, "Rounded", 0.05f, 0.10f, 56, 40, opacity = 0.70f, actionBinding = "KEY_ESC"),
            ControlElementConfig("s_chat", "Chat", "CHAT", "chat", ControlElementType.BUTTON, "Rounded", 0.80f, 0.10f, 58, 40, opacity = 0.70f, actionBinding = "KEY_T"),
            ControlElementConfig("s_f3", "Debug", "F3", "debug", ControlElementType.BUTTON, "Rounded", 0.90f, 0.10f, 48, 40, opacity = 0.68f, actionBinding = "KEY_F3"),
            ControlElementConfig("s_joy", "Movement Stick", "JOY", "joystick", ControlElementType.JOYSTICK, "Circle", 0.13f, 0.70f, 136, 136, opacity = 0.76f, actionBinding = "JOYSTICK_WASD", joystickConfig = JoystickConfig(sizeDp = 136, dynamicPosition = false, sprintThreshold = 0.86f)),
            ControlElementConfig("s_snk", "Sneak Toggle", "SNK", "sneak", ControlElementType.TOGGLE_BUTTON, "Rounded", 0.25f, 0.80f, 54, 48, opacity = 0.74f, actionBinding = "KEY_LSHIFT", behavior = ControlBehavior.TOGGLE),
            ControlElementConfig("s_inv", "Inventory", "BAG", "bag", ControlElementType.BUTTON, "Rounded", 0.68f, 0.80f, 54, 48, opacity = 0.74f, actionBinding = "KEY_E"),
            ControlElementConfig("s_off", "Swap Hands", "OFF", "swap", ControlElementType.BUTTON, "Rounded", 0.76f, 0.80f, 52, 48, opacity = 0.74f, actionBinding = "KEY_F"),
            ControlElementConfig("s_atk", "Mine / Attack", "MINE", "sword", ControlElementType.HOLD_BUTTON, "Circle", 0.77f, 0.54f, 64, 64, opacity = 0.80f, colorHex = "#991B1B", actionBinding = "MOUSE_LEFT"),
            ControlElementConfig("s_use", "Use / Place", "USE", "shield", ControlElementType.HOLD_BUTTON, "Circle", 0.89f, 0.46f, 64, 64, opacity = 0.80f, colorHex = "#1D4ED8", actionBinding = "MOUSE_RIGHT"),
            ControlElementConfig("s_jmp", "Jump", "JMP", "jump", ControlElementType.HOLD_BUTTON, "Circle", 0.88f, 0.72f, 68, 68, opacity = 0.82f, colorHex = "#047857", actionBinding = "KEY_SPACE")
        )
        "PvP" -> listOf(
            ControlElementConfig("p_esc", "Pause", "ESC", "menu", ControlElementType.BUTTON, "Rounded", 0.04f, 0.09f, 48, 38, opacity = 0.68f, actionBinding = "KEY_ESC"),
            ControlElementConfig("p_f5", "Perspective", "F5", "camera", ControlElementType.BUTTON, "Rounded", 0.11f, 0.09f, 48, 38, opacity = 0.72f, actionBinding = "KEY_F5"),
            ControlElementConfig("p_tab", "Player List", "TAB", "list", ControlElementType.HOLD_BUTTON, "Rounded", 0.18f, 0.09f, 52, 38, opacity = 0.70f, actionBinding = "KEY_TAB"),
            ControlElementConfig("p_w", "Forward", "▲", "arrow_up", ControlElementType.HOLD_BUTTON, "Rounded", 0.13f, 0.50f, 58, 58, opacity = 0.78f, actionBinding = "KEY_W"),
            ControlElementConfig("p_a", "Left", "◀", "arrow_left", ControlElementType.HOLD_BUTTON, "Rounded", 0.06f, 0.68f, 58, 58, opacity = 0.78f, actionBinding = "KEY_A"),
            ControlElementConfig("p_s", "Backward", "▼", "arrow_down", ControlElementType.HOLD_BUTTON, "Rounded", 0.13f, 0.68f, 58, 58, opacity = 0.78f, actionBinding = "KEY_S"),
            ControlElementConfig("p_d", "Right", "▶", "arrow_right", ControlElementType.HOLD_BUTTON, "Rounded", 0.20f, 0.68f, 58, 58, opacity = 0.78f, actionBinding = "KEY_D"),
            ControlElementConfig("p_spr", "Sprint Toggle", "SPR", "sprint", ControlElementType.TOGGLE_BUTTON, "Circle", 0.20f, 0.50f, 54, 54, opacity = 0.80f, colorHex = "#0E7490", actionBinding = "KEY_LCTRL", behavior = ControlBehavior.TOGGLE),
            ControlElementConfig("p_snk", "Sneak", "SNK", "sneak", ControlElementType.HOLD_BUTTON, "Rounded", 0.06f, 0.50f, 54, 54, opacity = 0.76f, actionBinding = "KEY_LSHIFT"),
            ControlElementConfig("p_atk", "Attack", "HIT", "sword", ControlElementType.HOLD_BUTTON, "Circle", 0.75f, 0.48f, 74, 74, opacity = 0.85f, colorHex = "#B91C1C", actionBinding = "MOUSE_LEFT", behavior = ControlBehavior.REPEAT, repeatIntervalMs = 90),
            ControlElementConfig("p_use", "Shield / Use", "BLK", "shield", ControlElementType.HOLD_BUTTON, "Circle", 0.88f, 0.42f, 68, 68, opacity = 0.82f, colorHex = "#1D4ED8", actionBinding = "MOUSE_RIGHT"),
            ControlElementConfig("p_jmp", "Jump", "JMP", "jump", ControlElementType.HOLD_BUTTON, "Circle", 0.87f, 0.70f, 70, 70, opacity = 0.84f, colorHex = "#047857", actionBinding = "KEY_SPACE"),
            ControlElementConfig("p_crit", "Jump-Crit", "CRIT", "sword", ControlElementType.MULTI_ACTION_BUTTON, "Pill", 0.74f, 0.74f, 64, 46, opacity = 0.80f, colorHex = "#BE185D", actionBinding = "KEY_SPACE", secondaryBindings = listOf("MOUSE_LEFT")),
            ControlElementConfig("p_off", "Swap Hands", "OFF", "swap", ControlElementType.BUTTON, "Rounded", 0.65f, 0.74f, 52, 46, opacity = 0.74f, actionBinding = "KEY_F"),
            ControlElementConfig("p_drop", "Drop", "Q", "drop", ControlElementType.BUTTON, "Rounded", 0.57f, 0.74f, 46, 46, opacity = 0.70f, actionBinding = "KEY_Q")
        )
        "Builder" -> listOf(
            ControlElementConfig("b_esc", "Pause", "MENU", "menu", ControlElementType.BUTTON, "Rounded", 0.05f, 0.10f, 54, 40, opacity = 0.70f, actionBinding = "KEY_ESC"),
            ControlElementConfig("b_f5", "Camera", "F5", "camera", ControlElementType.BUTTON, "Rounded", 0.13f, 0.10f, 48, 40, opacity = 0.72f, actionBinding = "KEY_F5"),
            ControlElementConfig("b_mse", "Virtual Mouse", "MSE", "mouse", ControlElementType.BUTTON, "Rounded", 0.89f, 0.10f, 56, 40, opacity = 0.75f, actionBinding = "VIRTUAL_MOUSE"),
            ControlElementConfig("b_joy", "Precision Stick", "JOY", "joystick", ControlElementType.JOYSTICK, "Circle", 0.12f, 0.70f, 132, 132, opacity = 0.75f, actionBinding = "JOYSTICK_WASD", joystickConfig = JoystickConfig(sizeDp = 132, sensitivity = 0.85f, sprintThreshold = 0.96f)),
            ControlElementConfig("b_snk", "Edge Sneak", "SNK", "sneak", ControlElementType.TOGGLE_BUTTON, "Rounded", 0.25f, 0.78f, 56, 52, opacity = 0.80f, colorHex = "#B45309", actionBinding = "KEY_LSHIFT", behavior = ControlBehavior.TOGGLE),
            ControlElementConfig("b_pick", "Pick Block", "PICK", "pick", ControlElementType.BUTTON, "Circle", 0.75f, 0.76f, 58, 58, opacity = 0.82f, colorHex = "#0E7490", actionBinding = "MOUSE_MIDDLE"),
            ControlElementConfig("b_inv", "Blocks / Inv", "INV", "bag", ControlElementType.BUTTON, "Rounded", 0.65f, 0.78f, 54, 50, opacity = 0.76f, actionBinding = "KEY_E"),
            ControlElementConfig("b_place", "Place Block", "PLC", "shield", ControlElementType.HOLD_BUTTON, "Circle", 0.88f, 0.44f, 68, 68, opacity = 0.84f, colorHex = "#1D4ED8", actionBinding = "MOUSE_RIGHT", behavior = ControlBehavior.REPEAT, repeatIntervalMs = 110),
            ControlElementConfig("b_break", "Break Block", "BRK", "sword", ControlElementType.HOLD_BUTTON, "Circle", 0.76f, 0.50f, 64, 64, opacity = 0.80f, colorHex = "#991B1B", actionBinding = "MOUSE_LEFT"),
            ControlElementConfig("b_jmp", "Fly / Jump", "UP", "jump", ControlElementType.HOLD_BUTTON, "Circle", 0.88f, 0.72f, 68, 68, opacity = 0.84f, colorHex = "#047857", actionBinding = "KEY_SPACE"),
            ControlElementConfig("b_hprev", "Hotbar Prev", "◀H", "hotbar_prev", ControlElementType.BUTTON, "Rounded", 0.42f, 0.86f, 48, 38, opacity = 0.70f, actionBinding = "HOTBAR_PREV"),
            ControlElementConfig("b_hnext", "Hotbar Next", "H▶", "hotbar_next", ControlElementType.BUTTON, "Rounded", 0.58f, 0.86f, 48, 38, opacity = 0.70f, actionBinding = "HOTBAR_NEXT")
        )
        "Exploration" -> listOf(
            ControlElementConfig("e_esc", "Pause", "ESC", "menu", ControlElementType.BUTTON, "Rounded", 0.05f, 0.10f, 50, 40, opacity = 0.68f, actionBinding = "KEY_ESC"),
            ControlElementConfig("e_f3", "Coords (F3)", "F3", "debug", ControlElementType.BUTTON, "Rounded", 0.12f, 0.10f, 50, 40, opacity = 0.74f, actionBinding = "KEY_F3"),
            ControlElementConfig("e_f5", "View (F5)", "F5", "camera", ControlElementType.BUTTON, "Rounded", 0.19f, 0.10f, 50, 40, opacity = 0.74f, actionBinding = "KEY_F5"),
            ControlElementConfig("e_chat", "Chat", "CHAT", "chat", ControlElementType.BUTTON, "Rounded", 0.88f, 0.10f, 58, 40, opacity = 0.70f, actionBinding = "KEY_T"),
            ControlElementConfig("e_joy", "Dynamic Stick", "JOY", "joystick", ControlElementType.JOYSTICK, "Circle", 0.13f, 0.72f, 140, 140, opacity = 0.72f, actionBinding = "JOYSTICK_WASD", joystickConfig = JoystickConfig(sizeDp = 140, dynamicPosition = true, sprintThreshold = 0.80f)),
            ControlElementConfig("e_run", "Auto Sprint", "RUN", "sprint", ControlElementType.MULTI_ACTION_BUTTON, "Pill", 0.27f, 0.78f, 64, 46, opacity = 0.78f, colorHex = "#0E7490", actionBinding = "KEY_W", secondaryBindings = listOf("KEY_LCTRL"), behavior = ControlBehavior.TOGGLE),
            ControlElementConfig("e_inv", "Inventory", "BAG", "bag", ControlElementType.BUTTON, "Rounded", 0.72f, 0.78f, 54, 48, opacity = 0.74f, actionBinding = "KEY_E"),
            ControlElementConfig("e_atk", "Attack", "ATK", "sword", ControlElementType.HOLD_BUTTON, "Circle", 0.77f, 0.54f, 60, 60, opacity = 0.78f, colorHex = "#991B1B", actionBinding = "MOUSE_LEFT"),
            ControlElementConfig("e_use", "Interact", "USE", "shield", ControlElementType.HOLD_BUTTON, "Circle", 0.88f, 0.46f, 62, 62, opacity = 0.80f, colorHex = "#1D4ED8", actionBinding = "MOUSE_RIGHT"),
            ControlElementConfig("e_jmp", "Jump", "JMP", "jump", ControlElementType.HOLD_BUTTON, "Circle", 0.88f, 0.72f, 68, 68, opacity = 0.82f, colorHex = "#047857", actionBinding = "KEY_SPACE")
        )
        "Controller-inspired" -> listOf(
            ControlElementConfig("g_l1", "Hotbar Prev", "L1", "hotbar_prev", ControlElementType.BUTTON, "Pill", 0.08f, 0.12f, 64, 38, opacity = 0.76f, actionBinding = "HOTBAR_PREV"),
            ControlElementConfig("g_r1", "Hotbar Next", "R1", "hotbar_next", ControlElementType.BUTTON, "Pill", 0.92f, 0.12f, 64, 38, opacity = 0.76f, actionBinding = "HOTBAR_NEXT"),
            ControlElementConfig("g_l2", "Use / L2", "L2", "shield", ControlElementType.HOLD_BUTTON, "Pill", 0.08f, 0.26f, 66, 44, opacity = 0.80f, colorHex = "#1D4ED8", actionBinding = "MOUSE_RIGHT"),
            ControlElementConfig("g_r2", "Attack / R2", "R2", "sword", ControlElementType.HOLD_BUTTON, "Pill", 0.92f, 0.26f, 66, 44, opacity = 0.80f, colorHex = "#B91C1C", actionBinding = "MOUSE_LEFT"),
            ControlElementConfig("g_start", "Start", "OPT", "menu", ControlElementType.BUTTON, "Pill", 0.56f, 0.10f, 52, 34, opacity = 0.68f, actionBinding = "KEY_ESC"),
            ControlElementConfig("g_sel", "View", "F5", "camera", ControlElementType.BUTTON, "Pill", 0.44f, 0.10f, 52, 34, opacity = 0.68f, actionBinding = "KEY_F5"),
            ControlElementConfig("g_joy", "Left Stick", "L-STK", "joystick", ControlElementType.JOYSTICK, "Circle", 0.14f, 0.70f, 144, 144, opacity = 0.78f, actionBinding = "JOYSTICK_WASD", joystickConfig = JoystickConfig(sizeDp = 144, deadZone = 0.14f, sprintThreshold = 0.86f)),
            ControlElementConfig("g_a", "A (Jump)", "A", "jump", ControlElementType.HOLD_BUTTON, "Circle", 0.84f, 0.80f, 56, 56, opacity = 0.84f, colorHex = "#047857", actionBinding = "KEY_SPACE"),
            ControlElementConfig("g_b", "B (Sneak)", "B", "sneak", ControlElementType.TOGGLE_BUTTON, "Circle", 0.92f, 0.66f, 56, 56, opacity = 0.82f, colorHex = "#B91C1C", actionBinding = "KEY_LSHIFT", behavior = ControlBehavior.TOGGLE),
            ControlElementConfig("g_x", "X (Drop)", "X", "drop", ControlElementType.BUTTON, "Circle", 0.76f, 0.66f, 56, 56, opacity = 0.82f, colorHex = "#1D4ED8", actionBinding = "KEY_Q"),
            ControlElementConfig("g_y", "Y (Inventory)", "Y", "bag", ControlElementType.BUTTON, "Circle", 0.84f, 0.52f, 56, 56, opacity = 0.82f, colorHex = "#B45309", actionBinding = "KEY_E")
        )
        else -> listOf( // "Classic Minecraft" & default
            ControlElementConfig("cl_esc", "Pause", "GUI", "menu", ControlElementType.BUTTON, "Rounded", 0.05f, 0.11f, 56, 42, opacity = 0.74f, actionBinding = "KEY_ESC"),
            ControlElementConfig("cl_f3", "Debug", "F3", "debug", ControlElementType.BUTTON, "Rounded", 0.13f, 0.11f, 48, 42, opacity = 0.72f, actionBinding = "KEY_F3"),
            ControlElementConfig("cl_chat", "Chat", "CHAT", "chat", ControlElementType.BUTTON, "Rounded", 0.81f, 0.11f, 60, 42, opacity = 0.74f, actionBinding = "KEY_T"),
            ControlElementConfig("cl_mse", "Mouse", "MSE", "mouse", ControlElementType.BUTTON, "Rounded", 0.90f, 0.11f, 56, 42, opacity = 0.74f, actionBinding = "VIRTUAL_MOUSE"),
            ControlElementConfig("cl_w", "Forward", "▲", "arrow_up", ControlElementType.HOLD_BUTTON, "Rounded", 0.13f, 0.52f, 56, 56, opacity = 0.76f, actionBinding = "KEY_W"),
            ControlElementConfig("cl_a", "Left", "◀", "arrow_left", ControlElementType.HOLD_BUTTON, "Rounded", 0.06f, 0.69f, 56, 56, opacity = 0.76f, actionBinding = "KEY_A"),
            ControlElementConfig("cl_s", "Backward", "▼", "arrow_down", ControlElementType.HOLD_BUTTON, "Rounded", 0.13f, 0.69f, 56, 56, opacity = 0.76f, actionBinding = "KEY_S"),
            ControlElementConfig("cl_d", "Right", "▶", "arrow_right", ControlElementType.HOLD_BUTTON, "Rounded", 0.20f, 0.69f, 56, 56, opacity = 0.76f, actionBinding = "KEY_D"),
            ControlElementConfig("cl_snk", "Sneak", "SNK", "sneak", ControlElementType.TOGGLE_BUTTON, "Rounded", 0.13f, 0.85f, 56, 42, opacity = 0.76f, actionBinding = "KEY_LSHIFT", behavior = ControlBehavior.TOGGLE),
            ControlElementConfig("cl_atk", "Attack", "ATK", "sword", ControlElementType.HOLD_BUTTON, "Circle", 0.76f, 0.52f, 64, 64, opacity = 0.80f, colorHex = "#991B1B", actionBinding = "MOUSE_LEFT"),
            ControlElementConfig("cl_use", "Use Item", "USE", "shield", ControlElementType.HOLD_BUTTON, "Circle", 0.88f, 0.44f, 64, 64, opacity = 0.80f, colorHex = "#1D4ED8", actionBinding = "MOUSE_RIGHT"),
            ControlElementConfig("cl_inv", "Inventory", "INV", "bag", ControlElementType.BUTTON, "Rounded", 0.75f, 0.76f, 54, 48, opacity = 0.76f, actionBinding = "KEY_E"),
            ControlElementConfig("cl_jmp", "Jump", "JMP", "jump", ControlElementType.HOLD_BUTTON, "Circle", 0.88f, 0.70f, 68, 68, opacity = 0.82f, colorHex = "#047857", actionBinding = "KEY_SPACE")
        )
    }
}

// =============================================================================
// 4. PURE-KOTLIN JSON CODEC WITH AUTOMATIC V1 -> V2 MIGRATION
// =============================================================================

object CustomControlsCodec {

    const val SCHEMA_VERSION = 2

    fun encode(controls: List<ControlElementConfig>, profileName: String = "Custom"): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"schemaVersion\": $SCHEMA_VERSION,\n")
        sb.append("  \"profileName\": \"${esc(profileName)}\",\n")
        sb.append("  \"controls\": [\n")
        controls.forEachIndexed { idx, c ->
            sb.append("    {\n")
            sb.append("      \"id\": \"${esc(c.id)}\",\n")
            sb.append("      \"name\": \"${esc(c.name)}\",\n")
            sb.append("      \"label\": \"${esc(c.label)}\",\n")
            sb.append("      \"iconKey\": \"${esc(c.iconKey)}\",\n")
            sb.append("      \"elementType\": \"${c.elementType.name}\",\n")
            sb.append("      \"shape\": \"${esc(c.shape)}\",\n")
            sb.append("      \"x\": ${fmt(c.xFraction)},\n")
            sb.append("      \"y\": ${fmt(c.yFraction)},\n")
            sb.append("      \"w\": ${c.widthDp},\n")
            sb.append("      \"h\": ${c.heightDp},\n")
            sb.append("      \"rotationDeg\": ${fmt(c.rotationDeg)},\n")
            sb.append("      \"opacity\": ${fmt(c.opacity)},\n")
            sb.append("      \"colorHex\": \"${esc(c.colorHex)}\",\n")
            sb.append("      \"accentColorHex\": \"${esc(c.accentColorHex)}\",\n")
            sb.append("      \"locked\": ${c.locked},\n")
            sb.append("      \"keyBinding\": \"${esc(c.actionBinding)}\",\n")
            sb.append("      \"secondaryBindings\": [${c.secondaryBindings.joinToString(",") { "\"${esc(it)}\"" }}],\n")
            sb.append("      \"behavior\": \"${c.behavior.name}\",\n")
            sb.append("      \"repeatIntervalMs\": ${c.repeatIntervalMs}")
            if (c.joystickConfig != null) {
                val j = c.joystickConfig
                sb.append(",\n      \"joystick\": {")
                sb.append("\"sizeDp\": ${j.sizeDp}, ")
                sb.append("\"movementAreaScale\": ${fmt(j.movementAreaScale)}, ")
                sb.append("\"deadZone\": ${fmt(j.deadZone)}, ")
                sb.append("\"sensitivity\": ${fmt(j.sensitivity)}, ")
                sb.append("\"dynamicPosition\": ${j.dynamicPosition}, ")
                sb.append("\"invertX\": ${j.invertX}, ")
                sb.append("\"invertY\": ${j.invertY}, ")
                sb.append("\"sprintThreshold\": ${fmt(j.sprintThreshold)}, ")
                sb.append("\"autoCenter\": ${j.autoCenter}")
                sb.append("}\n")
            } else {
                sb.append("\n")
            }
            sb.append(if (idx == controls.lastIndex) "    }\n" else "    },\n")
        }
        sb.append("  ]\n")
        sb.append("}")
        return sb.toString()
    }

    /**
     * Decodes both v2 object JSON (`{"schemaVersion":2,"controls":[...]}`) and legacy v1
     * TouchControlPresets array JSON (`[{"id":...,"label":...,"keyBinding":...}]`),
     * migrating v1 items cleanly with zero data loss.
     */
    fun decodeSafe(raw: String?, fallbackProfile: String = "Classic Minecraft"): List<ControlElementConfig> {
        if (raw.isNullOrBlank()) return CustomControlProfileCatalog.controlsForProfile(fallbackProfile)
        val trimmed = raw.trim()
        val arraySection = when {
            trimmed.startsWith("[") -> trimmed
            trimmed.startsWith("{") -> {
                val keyIdx = trimmed.indexOf("\"controls\"")
                if (keyIdx < 0) return CustomControlProfileCatalog.controlsForProfile(fallbackProfile)
                val openBracket = trimmed.indexOf('[', keyIdx)
                if (openBracket < 0) return CustomControlProfileCatalog.controlsForProfile(fallbackProfile)
                extractBalanced(trimmed, openBracket, '[', ']')
            }
            else -> return CustomControlProfileCatalog.controlsForProfile(fallbackProfile)
        }

        val itemBlocks = splitTopLevelObjects(arraySection)
        if (itemBlocks.isEmpty()) return CustomControlProfileCatalog.controlsForProfile(fallbackProfile)

        return itemBlocks.mapIndexedNotNull { idx, obj ->
            runCatching {
                val id = strField(obj, "id").ifBlank { "ctrl_$idx" }
                val label = strField(obj, "label").ifBlank { "BTN" }
                val name = strField(obj, "name").ifBlank { label }
                val binding = strField(obj, "keyBinding").ifBlank { strField(obj, "actionBinding") }.ifBlank { "KEY_SPACE" }
                val typeRaw = strField(obj, "elementType")
                val elemType = ControlElementType.entries.firstOrNull { it.name == typeRaw }
                    ?: if (binding == "JOYSTICK_WASD") ControlElementType.JOYSTICK else ControlElementType.BUTTON
                val behaviorRaw = strField(obj, "behavior")
                val behavior = ControlBehavior.entries.firstOrNull { it.name == behaviorRaw }
                    ?: if (elemType == ControlElementType.TOGGLE_BUTTON) ControlBehavior.TOGGLE else ControlBehavior.HOLD
                val w = intField(obj, "w", if (elemType == ControlElementType.JOYSTICK) 136 else 56).coerceIn(36, 180)
                val h = intField(obj, "h", if (elemType == ControlElementType.JOYSTICK) 136 else 56).coerceIn(36, 180)

                val joyBlock = objectField(obj, "joystick")
                val joyCfg = if (elemType == ControlElementType.JOYSTICK || joyBlock.isNotBlank()) {
                    JoystickConfig(
                        sizeDp = intField(joyBlock, "sizeDp", w).coerceIn(90, 200),
                        movementAreaScale = floatField(joyBlock, "movementAreaScale", 1.45f).coerceIn(1.0f, 2.2f),
                        deadZone = floatField(joyBlock, "deadZone", 0.14f).coerceIn(0.05f, 0.45f),
                        sensitivity = floatField(joyBlock, "sensitivity", 1.0f).coerceIn(0.4f, 2.5f),
                        dynamicPosition = boolField(joyBlock, "dynamicPosition", false),
                        invertX = boolField(joyBlock, "invertX", false),
                        invertY = boolField(joyBlock, "invertY", false),
                        sprintThreshold = floatField(joyBlock, "sprintThreshold", 0.86f).coerceIn(0.65f, 1.0f),
                        autoCenter = boolField(joyBlock, "autoCenter", true)
                    )
                } else null

                ControlElementConfig(
                    id = id,
                    name = name,
                    label = label,
                    iconKey = strField(obj, "iconKey").ifBlank { MinecraftActionCatalog.byCode(binding)?.defaultIconKey ?: "none" },
                    elementType = elemType,
                    shape = strField(obj, "shape").ifBlank { if (elemType == ControlElementType.JOYSTICK) "Circle" else "Rounded" },
                    xFraction = floatField(obj, "x", 0.5f).coerceIn(0.02f, 0.96f),
                    yFraction = floatField(obj, "y", 0.5f).coerceIn(0.05f, 0.94f),
                    widthDp = w,
                    heightDp = h,
                    rotationDeg = floatField(obj, "rotationDeg", 0f).coerceIn(-180f, 180f),
                    opacity = floatField(obj, "opacity", 0.76f).coerceIn(0.15f, 1.0f),
                    colorHex = sanitizeHex(strField(obj, "colorHex"), "#1E293B"),
                    accentColorHex = sanitizeHex(strField(obj, "accentColorHex"), "#60A5FA"),
                    locked = boolField(obj, "locked", false),
                    actionBinding = binding,
                    secondaryBindings = stringListField(obj, "secondaryBindings"),
                    behavior = behavior,
                    repeatIntervalMs = intField(obj, "repeatIntervalMs", 120).coerceIn(50, 1000),
                    joystickConfig = joyCfg
                )
            }.getOrNull()
        }.ifEmpty { CustomControlProfileCatalog.controlsForProfile(fallbackProfile) }
    }

    private fun esc(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ")

    private fun fmt(v: Float): String = String.format(Locale.US, "%.4f", v)

    private fun sanitizeHex(raw: String, fallback: String): String =
        if (Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$").matches(raw.trim())) raw.trim() else fallback

    private fun extractBalanced(text: String, startIndex: Int, openCh: Char, closeCh: Char): String {
        var depth = 0
        var inStr = false
        var escaped = false
        for (i in startIndex until text.length) {
            val ch = text[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inStr) {
                escaped = true
                continue
            }
            if (ch == '"') inStr = !inStr
            if (!inStr) {
                if (ch == openCh) depth++
                else if (ch == closeCh) {
                    depth--
                    if (depth == 0) return text.substring(startIndex, i + 1)
                }
            }
        }
        return text.substring(startIndex)
    }

    private fun splitTopLevelObjects(arrText: String): List<String> {
        val result = mutableListOf<String>()
        var i = 0
        var inStr = false
        var escaped = false
        while (i < arrText.length) {
            val ch = arrText[i]
            if (escaped) {
                escaped = false
                i++
                continue
            }
            if (ch == '\\' && inStr) {
                escaped = true
                i++
                continue
            }
            if (ch == '"') inStr = !inStr
            if (!inStr && ch == '{') {
                val block = extractBalanced(arrText, i, '{', '}')
                result.add(block)
                i += block.length
                continue
            }
            i++
        }
        return result
    }

    private fun strField(obj: String, key: String): String {
        val m = Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"").find(obj)
        return m?.groupValues?.get(1)?.replace("\\\"", "\"")?.replace("\\\\", "\\").orEmpty()
    }

    private fun floatField(obj: String, key: String, def: Float): Float {
        val m = Regex("\"$key\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").find(obj)
        return m?.groupValues?.get(1)?.toFloatOrNull() ?: def
    }

    private fun intField(obj: String, key: String, def: Int): Int {
        val m = Regex("\"$key\"\\s*:\\s*(-?\\d+)").find(obj)
        return m?.groupValues?.get(1)?.toIntOrNull() ?: def
    }

    private fun boolField(obj: String, key: String, def: Boolean): Boolean {
        val m = Regex("\"$key\"\\s*:\\s*(true|false)").find(obj)
        return m?.groupValues?.get(1)?.toBooleanStrictOrNull() ?: def
    }

    private fun objectField(obj: String, key: String): String {
        val idx = obj.indexOf("\"$key\"")
        if (idx < 0) return ""
        val brace = obj.indexOf('{', idx)
        if (brace < 0) return ""
        return extractBalanced(obj, brace, '{', '}')
    }

    private fun stringListField(obj: String, key: String): List<String> {
        val idx = obj.indexOf("\"$key\"")
        if (idx < 0) return emptyList()
        val bracket = obj.indexOf('[', idx)
        if (bracket < 0) return emptyList()
        val raw = extractBalanced(obj, bracket, '[', ']')
        return Regex("\"([^\"]+)\"").findAll(raw).map { it.groupValues[1] }.toList()
    }
}
