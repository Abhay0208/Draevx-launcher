package com.example.draevx.core.preferences

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Complete typed configuration schema for the DRAEVX Advanced Settings Center.
 * Cleanly separated into:
 * - Global launcher settings (General, Minecraft, Downloads, Network, ModLoaders, Advanced, Privacy)
 * - Device-specific settings (Java Runtime, Memory & Performance, Video & Renderer, Audio)
 * - Input & Control settings (Controls, Keyboard & Mouse, Touch profile refs)
 * - UI Customization settings (Appearance theme, animation intensity, scaling, wallpaper)
 *
 * Per-instance overrides live independently in Room (`MinecraftInstanceEntity`) and are NEVER
 * overwritten when global settings change.
 */

enum class SettingsCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: List<String>
) {
    GENERAL(
        "general", "General", "Language, defaults, startup & behavior",
        listOf("language", "default", "instance", "version", "loader", "update", "confirm", "launch", "delete", "background", "startup", "skip", "notification", "progress", "remember")
    ),
    APPEARANCE(
        "appearance", "Appearance", "Themes, colors, transparency, blur & anime art",
        listOf("theme", "light", "dark", "midnight", "anime", "sakura", "cyberpunk", "fantasy", "minimal", "accent", "background", "sidebar", "transparency", "blur", "radius", "font", "scale", "animation", "motion", "wallpaper", "character", "brightness", "overlay")
    ),
    MINECRAFT(
        "minecraft", "Minecraft", "Game directory, isolation, versions & logs",
        listOf("directory", "game dir", "isolation", "shared", "libraries", "snapshot", "old", "alpha", "beta", "experimental", "assets", "verify", "logs", "output", "close", "open")
    ),
    JAVA_RUNTIME(
        "java_runtime", "Java Runtime", "Android OpenJDK 8 / 17 / 21 / 25 management",
        listOf("java", "jre", "jdk", "runtime", "executable", "download", "architecture", "abi", "vendor", "path", "java 8", "java 17", "java 21", "java 25", "compatibility")
    ),
    MEMORY_PERFORMANCE(
        "memory_performance", "Memory & Performance", "RAM allocation, GC, profiles & JVM tuning",
        listOf("ram", "memory", "heap", "xmx", "xms", "slider", "battery", "balanced", "performance", "extreme", "garbage collector", "g1gc", "zgc", "shenandoah", "jvm", "threads", "preset", "debug")
    ),
    VIDEO_RENDERER(
        "video_renderer", "Video & Renderer", "GL4ES, ANGLE, Zink, Vulkan & graphics options",
        listOf("video", "renderer", "gl4es", "angle", "zink", "virgl", "vulkan", "resolution", "fullscreen", "vsync", "fps", "limit", "framebuffer", "graphics", "render distance", "simulation", "mipmap", "anti-aliasing", "anisotropic")
    ),
    CONTROLS_INPUT(
        "controls_input", "Controls & Input", "Touch, keyboard, mouse & gamepad behavior",
        listOf("controls", "input", "touch", "keyboard", "mouse", "controller", "gamepad", "sensitivity", "invert", "button", "mapping", "profile", "import", "export")
    ),
    KEYBOARD_MOUSE(
        "keyboard_mouse", "Keyboard & Mouse", "Keybindings, cursor, scroll & acceleration",
        listOf("keyboard", "mouse", "cursor", "keybind", "key mapping", "sensitivity", "invert", "acceleration", "scroll", "virtual mouse", "wasd", "sprint", "sneak")
    ),
    TOUCH_CONTROLS(
        "touch_controls", "Touch Controls", "Visual Touch Controls Studio & layout profiles",
        listOf("touch", "controls", "studio", "editor", "button", "move", "resize", "opacity", "spacing", "icon", "classic", "compact", "pvp", "survival", "custom", "test mode", "layout")
    ),
    AUDIO(
        "audio", "Audio", "Volumes, UI sounds, music & output devices",
        listOf("audio", "volume", "master", "music", "sfx", "sound", "ui", "mute", "output", "speaker", "bluetooth", "headset")
    ),
    DOWNLOADS(
        "downloads", "Downloads", "Concurrency, retries, queue & integrity checks",
        listOf("download", "source", "mirror", "concurrency", "retry", "timeout", "notification", "pause", "resume", "queue", "verify", "sha1", "wifi", "speed")
    ),
    STORAGE(
        "storage", "Storage", "Directories, cache, backups & safe cleanup",
        listOf("storage", "directory", "cache", "assets", "libraries", "shaders", "resource pack", "temp", "clean", "backup", "restore", "export", "space")
    ),
    NETWORK(
        "network", "Network", "Connectivity test, proxy, timeouts & TLS",
        listOf("network", "connection", "test", "latency", "ping", "timeout", "retry", "proxy", "http", "https", "tls", "certificate", "diagnostics")
    ),
    ACCOUNTS(
        "accounts", "Accounts", "Local offline profiles & Microsoft OAuth",
        listOf("account", "microsoft", "oauth", "local", "offline", "username", "uuid", "profile", "active", "refresh", "sign out", "login", "token")
    ),
    MOD_LOADERS(
        "mod_loaders", "Mod Loaders", "Vanilla, Fabric, Forge, NeoForge & Quilt",
        listOf("mod loader", "vanilla", "fabric", "forge", "neoforge", "quilt", "version", "compatibility", "metadata", "install")
    ),
    ADVANCED(
        "advanced", "Advanced", "Custom JVM, env vars, crash reports & backups",
        listOf("advanced", "jvm", "environment", "env", "debug", "verbose", "crash", "experimental", "native", "asset", "launch args", "backup", "restore")
    ),
    DEVELOPER(
        "developer", "Developer", "Logs, crash reports & hardware diagnostics",
        listOf("developer", "logs", "minecraft logs", "crash", "java", "graphics", "network", "diagnostics", "system info", "debug report", "verbose", "copy")
    ),
    PRIVACY_SECURITY(
        "privacy_security", "Privacy & Security", "Keystore vault, TLS, permissions & data wipe",
        listOf("privacy", "security", "keystore", "token", "clear", "metadata", "telemetry", "certificate", "tls", "update", "permissions")
    ),
    ABOUT(
        "about", "About DRAEVX", "Version, device architecture, credits & licenses",
        listOf("about", "draevx", "version", "build", "android", "architecture", "java", "credits", "license", "update", "github", "bug")
    )
}

data class DraevxAdvancedConfig(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,

    // --- 2. General ---
    val languageCode: String = "en", // en, ja, es, fr, de, pt, ko, zh
    val defaultMcVersion: String = "1.21.4",
    val defaultModLoader: String = "Fabric", // Vanilla, Fabric, Forge, NeoForge, Quilt
    val autoCheckUpdates: Boolean = true,
    val autoDownloadUpdates: Boolean = false,
    val confirmBeforeLaunch: Boolean = false,
    val confirmBeforeDeleteInstance: Boolean = true,
    val autoLaunchAfterInstall: Boolean = false,
    val keepLauncherInBackground: Boolean = true,
    val skipStartupAnimation: Boolean = false,
    val startInLastSection: Boolean = false,
    val lastOpenedRoute: String = "home",
    val showNotifications: Boolean = true,
    val showInstallProgress: Boolean = true,
    val rememberLastSelectedInstance: Boolean = true,
    val useDraevxLoadingScreen: Boolean = false,

    // --- 3. Appearance Extensions (synced with GuiStudioConfig) ---
    val appearanceThemeId: String = "anime_blue", // light, dark, midnight, anime_blue, anime_pink, sakura, cyberpunk, dark_fantasy, minimal, custom
    val uiScalePercent: Int = 100, // 85..120
    val animationIntensity: String = "Normal", // Off, Subtle, Normal, Vivid
    val dynamicBackgroundsEnabled: Boolean = true,
    val sidebarStyle: String = "Glass Rail", // Glass Rail, Compact Icons, Wide Labels, Right Dock

    // --- 4. Minecraft ---
    val defaultGameDir: String = "",
    val versionIsolation: Boolean = true,
    val sharedLibrariesEnabled: Boolean = true,
    val enableSnapshots: Boolean = false,
    val showOldMinecraftVersions: Boolean = false,
    val allowExperimentalVersions: Boolean = false,
    val autoInstallRequiredAssets: Boolean = true,
    val keepLauncherLogs: Boolean = true,
    val showGameOutputOnLaunch: Boolean = false,
    val autoCloseAfterGameStarts: Boolean = false,
    val keepLauncherOpenWhilePlaying: Boolean = true,

    // --- 5. Java Runtime ---
    val autoSelectJavaRuntime: Boolean = true,
    val manualJavaExecutablePath: String = "",
    val globalDefaultJavaRuntimeId: String = "jre21_android",

    // --- 6. Memory & Performance ---
    val minMemoryMb: Int = 512,
    val maxMemoryMb: Int = 2048,
    val performanceProfile: String = "Balanced", // Battery Saver, Balanced, Performance, Extreme, Custom
    val garbageCollector: String = "G1GC", // G1GC, SerialGC, ParallelGC, ZGC (Java 21+)
    val globalJvmArgs: String = "-XX:+UseG1GC -XX:+UnlockExperimentalVMOptions -XX:G1NewSizePercent=20",
    val gcThreads: Int = 2, // 1..8
    val memoryOptimizationPreset: String = "Mobile Balanced", // Mobile Balanced, Low-RAM Compact, High-Throughput Modded, Minimal Pause
    val debugGcLogging: Boolean = false,

    // --- 7. Video & Renderer Extensions ---
    val customResWidth: Int = 0,
    val customResHeight: Int = 0,
    val framebufferMode: String = "Auto (RGBA8888)", // Auto (RGBA8888), RGB565 (Low Bandwidth), HDR/FP16 (Vulkan)
    val defaultRenderDistance: Int = 8,
    val defaultSimulationDistance: Int = 6,
    val mipmapLevels: Int = 2, // 0..4
    val antiAliasingMode: String = "Off", // Off, FXAA, MSAA 2x (Zink/ANGLE), MSAA 4x (Vulkan)
    val anisotropicFiltering: Int = 0, // 0, 2, 4, 8, 16

    // --- 8. Controls, Keyboard & Mouse ---
    val touchControlsEnabled: Boolean = true,
    val keyboardEnabled: Boolean = true,
    val mouseEnabled: Boolean = true,
    val controllerEnabled: Boolean = true,
    val invertMouseY: Boolean = false,
    val mouseAccelerationEnabled: Boolean = false,
    val controllerSensitivity: Float = 1.0f,
    val keyMappings: Map<String, String> = DEFAULT_KEY_MAPPINGS,
    val controllerButtonMappings: Map<String, String> = DEFAULT_CONTROLLER_MAPPINGS,

    // --- 9. Touch Controls Global Defaults ---
    val touchButtonSpacingDp: Int = 8,
    val touchGlobalOpacity: Float = 0.78f,
    val activeTouchProfileId: String = "layout_pojav_default",
    val instanceControlProfileMap: Map<String, String> = emptyMap(),

    // --- 10. Audio ---
    val masterVolume: Float = 0.85f,
    val musicVolume: Float = 0.55f,
    val sfxVolume: Float = 0.85f,
    val uiSoundsEnabled: Boolean = true,
    val backgroundMusicEnabled: Boolean = false,
    val muteLauncherAudio: Boolean = false,
    val audioOutputPreference: String = "System Default",

    // --- 11. Downloads Extensions ---
    val downloadSource: String = "Official Mojang / Modrinth", // Official Mojang / Modrinth
    val downloadRetryCount: Int = 3, // 0..6
    val downloadTimeoutSec: Int = 25, // 10..90
    val autoRetryDownloads: Boolean = true,
    val downloadNotificationsEnabled: Boolean = true,

    // --- 13. Network ---
    val networkTimeoutSec: Int = 20, // 5..90
    val networkRetryCount: Int = 2, // 0..5
    val proxyEnabled: Boolean = false,
    val proxyType: String = "HTTP", // HTTP, SOCKS
    val proxyHost: String = "",
    val proxyPort: Int = 8080,
    val httpKeepAlive: Boolean = true,
    val enforceTlsCertValidation: Boolean = true,

    // --- 15. Mod Loaders ---
    val loaderAutoFetchMetadata: Boolean = true,
    val loaderVerifyChecksums: Boolean = true,
    val preferredFabricVersion: String = "Latest Stable",
    val preferredForgeVersion: String = "Latest Recommended",
    val preferredNeoForgeVersion: String = "Latest Stable",
    val preferredQuiltVersion: String = "Latest Stable",

    // --- 16. Advanced ---
    val customEnvVariables: String = "",
    val debugModeEnabled: Boolean = false,
    val verboseLoggingEnabled: Boolean = false,
    val crashReportGenerationEnabled: Boolean = true,
    val experimentalFeaturesEnabled: Boolean = false,
    val verifyAssetsOnLaunch: Boolean = true,
    val extraLaunchArgs: String = "",

    // --- 18. Privacy & Security ---
    val telemetryOptIn: Boolean = false,
    val secureUpdateVerification: Boolean = true
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2

        val SUPPORTED_LANGUAGES: List<Pair<String, String>> = listOf(
            "en" to "English (US)",
            "ja" to "日本語 (Japanese)",
            "es" to "Español",
            "fr" to "Français",
            "de" to "Deutsch",
            "pt" to "Português",
            "ko" to "한국어",
            "zh" to "简体中文"
        )

        val DEFAULT_KEY_MAPPINGS: Map<String, String> = linkedMapOf(
            "Move Forward" to "KEY_W",
            "Move Backward" to "KEY_S",
            "Strafe Left" to "KEY_A",
            "Strafe Right" to "KEY_D",
            "Jump" to "KEY_SPACE",
            "Sneak" to "KEY_LSHIFT",
            "Sprint" to "KEY_LCTRL",
            "Inventory" to "KEY_E",
            "Drop Item" to "KEY_Q",
            "Chat" to "KEY_T",
            "Swap Offhand" to "KEY_F",
            "Debug Screen" to "KEY_F3",
            "Toggle Perspective" to "KEY_F5",
            "Pause / Menu" to "KEY_ESC"
        )

        val DEFAULT_CONTROLLER_MAPPINGS: Map<String, String> = linkedMapOf(
            "Jump" to "BUTTON_A",
            "Sneak" to "BUTTON_B",
            "Inventory" to "BUTTON_Y",
            "Drop Item" to "BUTTON_X",
            "Attack / Mine" to "TRIGGER_R2",
            "Use / Place" to "TRIGGER_L2",
            "Hotbar Left" to "BUMPER_L1",
            "Hotbar Right" to "BUMPER_R1",
            "Pause Menu" to "BUTTON_START"
        )

        fun defaultForCategoryReset(
            current: DraevxAdvancedConfig,
            category: SettingsCategory,
            safeRecommendedRamMb: Int = 2048
        ): DraevxAdvancedConfig {
            val d = DraevxAdvancedConfig(maxMemoryMb = safeRecommendedRamMb.coerceIn(512, 8192))
            return when (category) {
                SettingsCategory.GENERAL -> current.copy(
                    languageCode = d.languageCode,
                    defaultMcVersion = d.defaultMcVersion,
                    defaultModLoader = d.defaultModLoader,
                    autoCheckUpdates = d.autoCheckUpdates,
                    autoDownloadUpdates = d.autoDownloadUpdates,
                    confirmBeforeLaunch = d.confirmBeforeLaunch,
                    confirmBeforeDeleteInstance = d.confirmBeforeDeleteInstance,
                    autoLaunchAfterInstall = d.autoLaunchAfterInstall,
                    keepLauncherInBackground = d.keepLauncherInBackground,
                    skipStartupAnimation = d.skipStartupAnimation,
                    startInLastSection = d.startInLastSection,
                    showNotifications = d.showNotifications,
                    showInstallProgress = d.showInstallProgress,
                    rememberLastSelectedInstance = d.rememberLastSelectedInstance,
                    useDraevxLoadingScreen = d.useDraevxLoadingScreen
                )
                SettingsCategory.APPEARANCE -> current.copy(
                    appearanceThemeId = d.appearanceThemeId,
                    uiScalePercent = d.uiScalePercent,
                    animationIntensity = d.animationIntensity,
                    dynamicBackgroundsEnabled = d.dynamicBackgroundsEnabled,
                    sidebarStyle = d.sidebarStyle
                )
                SettingsCategory.MINECRAFT -> current.copy(
                    defaultGameDir = d.defaultGameDir,
                    versionIsolation = d.versionIsolation,
                    sharedLibrariesEnabled = d.sharedLibrariesEnabled,
                    enableSnapshots = d.enableSnapshots,
                    showOldMinecraftVersions = d.showOldMinecraftVersions,
                    allowExperimentalVersions = d.allowExperimentalVersions,
                    autoInstallRequiredAssets = d.autoInstallRequiredAssets,
                    keepLauncherLogs = d.keepLauncherLogs,
                    showGameOutputOnLaunch = d.showGameOutputOnLaunch,
                    autoCloseAfterGameStarts = d.autoCloseAfterGameStarts,
                    keepLauncherOpenWhilePlaying = d.keepLauncherOpenWhilePlaying
                )
                SettingsCategory.JAVA_RUNTIME -> current.copy(
                    autoSelectJavaRuntime = d.autoSelectJavaRuntime,
                    manualJavaExecutablePath = d.manualJavaExecutablePath,
                    globalDefaultJavaRuntimeId = d.globalDefaultJavaRuntimeId
                )
                SettingsCategory.MEMORY_PERFORMANCE -> current.copy(
                    minMemoryMb = d.minMemoryMb,
                    maxMemoryMb = d.maxMemoryMb,
                    performanceProfile = d.performanceProfile,
                    garbageCollector = d.garbageCollector,
                    globalJvmArgs = d.globalJvmArgs,
                    gcThreads = d.gcThreads,
                    memoryOptimizationPreset = d.memoryOptimizationPreset,
                    debugGcLogging = d.debugGcLogging
                )
                SettingsCategory.VIDEO_RENDERER -> current.copy(
                    customResWidth = d.customResWidth,
                    customResHeight = d.customResHeight,
                    framebufferMode = d.framebufferMode,
                    defaultRenderDistance = d.defaultRenderDistance,
                    defaultSimulationDistance = d.defaultSimulationDistance,
                    mipmapLevels = d.mipmapLevels,
                    antiAliasingMode = d.antiAliasingMode,
                    anisotropicFiltering = d.anisotropicFiltering
                )
                SettingsCategory.CONTROLS_INPUT -> current.copy(
                    touchControlsEnabled = d.touchControlsEnabled,
                    keyboardEnabled = d.keyboardEnabled,
                    mouseEnabled = d.mouseEnabled,
                    controllerEnabled = d.controllerEnabled,
                    invertMouseY = d.invertMouseY,
                    mouseAccelerationEnabled = d.mouseAccelerationEnabled,
                    controllerSensitivity = d.controllerSensitivity,
                    controllerButtonMappings = d.controllerButtonMappings
                )
                SettingsCategory.KEYBOARD_MOUSE -> current.copy(
                    keyboardEnabled = d.keyboardEnabled,
                    mouseEnabled = d.mouseEnabled,
                    invertMouseY = d.invertMouseY,
                    mouseAccelerationEnabled = d.mouseAccelerationEnabled,
                    keyMappings = d.keyMappings
                )
                SettingsCategory.TOUCH_CONTROLS -> current.copy(
                    touchControlsEnabled = d.touchControlsEnabled,
                    touchButtonSpacingDp = d.touchButtonSpacingDp,
                    touchGlobalOpacity = d.touchGlobalOpacity
                )
                SettingsCategory.AUDIO -> current.copy(
                    masterVolume = d.masterVolume,
                    musicVolume = d.musicVolume,
                    sfxVolume = d.sfxVolume,
                    uiSoundsEnabled = d.uiSoundsEnabled,
                    backgroundMusicEnabled = d.backgroundMusicEnabled,
                    muteLauncherAudio = d.muteLauncherAudio,
                    audioOutputPreference = d.audioOutputPreference
                )
                SettingsCategory.DOWNLOADS -> current.copy(
                    downloadSource = d.downloadSource,
                    downloadRetryCount = d.downloadRetryCount,
                    downloadTimeoutSec = d.downloadTimeoutSec,
                    autoRetryDownloads = d.autoRetryDownloads,
                    downloadNotificationsEnabled = d.downloadNotificationsEnabled
                )
                SettingsCategory.NETWORK -> current.copy(
                    networkTimeoutSec = d.networkTimeoutSec,
                    networkRetryCount = d.networkRetryCount,
                    proxyEnabled = d.proxyEnabled,
                    proxyType = d.proxyType,
                    proxyHost = d.proxyHost,
                    proxyPort = d.proxyPort,
                    httpKeepAlive = d.httpKeepAlive,
                    enforceTlsCertValidation = true
                )
                SettingsCategory.MOD_LOADERS -> current.copy(
                    defaultModLoader = d.defaultModLoader,
                    loaderAutoFetchMetadata = d.loaderAutoFetchMetadata,
                    loaderVerifyChecksums = d.loaderVerifyChecksums,
                    preferredFabricVersion = d.preferredFabricVersion,
                    preferredForgeVersion = d.preferredForgeVersion,
                    preferredNeoForgeVersion = d.preferredNeoForgeVersion,
                    preferredQuiltVersion = d.preferredQuiltVersion
                )
                SettingsCategory.ADVANCED -> current.copy(
                    customEnvVariables = d.customEnvVariables,
                    debugModeEnabled = d.debugModeEnabled,
                    verboseLoggingEnabled = d.verboseLoggingEnabled,
                    crashReportGenerationEnabled = d.crashReportGenerationEnabled,
                    experimentalFeaturesEnabled = d.experimentalFeaturesEnabled,
                    verifyAssetsOnLaunch = d.verifyAssetsOnLaunch,
                    extraLaunchArgs = d.extraLaunchArgs
                )
                SettingsCategory.DEVELOPER -> current.copy(
                    debugModeEnabled = d.debugModeEnabled,
                    verboseLoggingEnabled = d.verboseLoggingEnabled,
                    crashReportGenerationEnabled = d.crashReportGenerationEnabled
                )
                SettingsCategory.PRIVACY_SECURITY -> current.copy(
                    telemetryOptIn = false,
                    enforceTlsCertValidation = true,
                    secureUpdateVerification = true
                )
                else -> current
            }
        }
    }
}

/**
 * Pure Kotlin validation, sanitization, and safe-memory bounds calculator.
 * Zero Android dependencies so it can be thoroughly unit-tested on the JVM.
 */
object SettingsValidator {

    private val UNSAFE_SHELL_PATTERNS = listOf(";", "|", "&&", "`", "$(", "\n", "\r")
    private val SENSITIVE_KEY_WORDS = listOf("token", "password", "secret", "bearer", "cookie", "authorization", "xuid", "refresh")
    private val VALID_LOADERS = setOf("Vanilla", "Fabric", "Forge", "NeoForge", "Quilt")
    private val VALID_GC = setOf("G1GC", "SerialGC", "ParallelGC", "ZGC")

    /**
     * Computes the maximum safe JVM heap for the device (never exceeding ~65% of total RAM
     * and leaving at least 1024 MB for Android OS + GPU driver unless device has <= 2 GB total).
     */
    fun computeSafeMaxRamMb(totalDeviceRamMb: Long): Int {
        if (totalDeviceRamMb <= 0L) return 4096
        val reserve = if (totalDeviceRamMb <= 2500L) 768L else 1280L
        val byReserve = (totalDeviceRamMb - reserve).coerceAtLeast(512L)
        val byPercent = (totalDeviceRamMb * 0.65).toLong().coerceAtLeast(512L)
        val safeMax = minOf(byReserve, byPercent).coerceIn(512L, 8192L)
        return ((safeMax / 128L) * 128L).toInt().coerceAtLeast(512)
    }

    fun validateJvmArgs(rawArgs: String): List<String> {
        if (rawArgs.isBlank()) return emptyList()
        val warnings = mutableListOf<String>()
        val tokens = rawArgs.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        for (token in tokens) {
            if (UNSAFE_SHELL_PATTERNS.any { token.contains(it) }) {
                warnings.add("Blocked unsafe shell metacharacter in argument: $token")
            } else if (!token.startsWith("-")) {
                warnings.add("JVM flag must start with '-': $token")
            } else if (token.startsWith("-Xmx") || token.startsWith("-Xms")) {
                warnings.add("Remove $token from custom JVM args; heap size is controlled by the RAM sliders.")
            } else if (token.startsWith("-javaagent:") || token.startsWith("-agentlib:")) {
                warnings.add("Agent flags ($token) are blocked on Android for runtime safety.")
            }
        }
        return warnings
    }

    fun sanitizeJvmArgs(rawArgs: String): String {
        return rawArgs.trim()
            .split(Regex("\\s+"))
            .filter { token ->
                token.startsWith("-") &&
                    !token.startsWith("-Xmx") &&
                    !token.startsWith("-Xms") &&
                    !token.startsWith("-javaagent:") &&
                    !token.startsWith("-agentlib:") &&
                    UNSAFE_SHELL_PATTERNS.none { token.contains(it) }
            }
            .joinToString(" ")
    }

    fun validateProxy(enabled: Boolean, host: String, port: Int): String? {
        if (!enabled) return null
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) return "Proxy host cannot be empty when proxy is enabled."
        if (cleanHost.contains("://") || cleanHost.contains("/") || cleanHost.any { it.isWhitespace() }) {
            return "Enter only the proxy hostname or IP address (without scheme or path)."
        }
        if (port !in 1..65535) return "Proxy port must be between 1 and 65535."
        return null
    }

    fun validateEnvVars(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val issues = mutableListOf<String>()
        raw.lines().forEachIndexed { idx, line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEachIndexed
            val eq = trimmed.indexOf('=')
            if (eq <= 0) {
                issues.add("Line ${idx + 1}: Expected KEY=VALUE format.")
            } else {
                val key = trimmed.substring(0, eq).trim()
                if (!key.matches(Regex("^[A-Za-z_][A-Za-z0-9_]*$"))) {
                    issues.add("Line ${idx + 1}: Invalid variable name '$key'.")
                }
            }
        }
        return issues
    }

    fun validateAndClamp(config: DraevxAdvancedConfig, totalDeviceRamMb: Long = 0L): DraevxAdvancedConfig {
        val safeMax = if (totalDeviceRamMb > 0L) computeSafeMaxRamMb(totalDeviceRamMb) else 8192
        val clampedMax = config.maxMemoryMb.coerceIn(512, safeMax)
        val clampedMin = config.minMemoryMb.coerceIn(256, clampedMax)
        val validLoader = if (config.defaultModLoader in VALID_LOADERS) config.defaultModLoader else "Fabric"
        val validGc = if (config.garbageCollector in VALID_GC) config.garbageCollector else "G1GC"
        val cleanHost = config.proxyHost.trim().substringBefore('/').substringBefore(' ')
        val validProxyPort = config.proxyPort.coerceIn(1, 65535)
        val validProxyEnabled = config.proxyEnabled && cleanHost.isNotBlank()

        return config.copy(
            schemaVersion = DraevxAdvancedConfig.CURRENT_SCHEMA_VERSION,
            defaultModLoader = validLoader,
            uiScalePercent = config.uiScalePercent.coerceIn(85, 120),
            minMemoryMb = clampedMin,
            maxMemoryMb = clampedMax,
            garbageCollector = validGc,
            gcThreads = config.gcThreads.coerceIn(1, 8),
            customResWidth = config.customResWidth.coerceIn(0, 3840),
            customResHeight = config.customResHeight.coerceIn(0, 2160),
            defaultRenderDistance = config.defaultRenderDistance.coerceIn(2, 32),
            defaultSimulationDistance = config.defaultSimulationDistance.coerceIn(2, 16),
            mipmapLevels = config.mipmapLevels.coerceIn(0, 4),
            anisotropicFiltering = config.anisotropicFiltering.let { v -> if (v in listOf(0, 2, 4, 8, 16)) v else 0 },
            controllerSensitivity = config.controllerSensitivity.coerceIn(0.25f, 3.0f),
            touchButtonSpacingDp = config.touchButtonSpacingDp.coerceIn(0, 24),
            touchGlobalOpacity = config.touchGlobalOpacity.coerceIn(0.25f, 1.0f),
            masterVolume = config.masterVolume.coerceIn(0f, 1f),
            musicVolume = config.musicVolume.coerceIn(0f, 1f),
            sfxVolume = config.sfxVolume.coerceIn(0f, 1f),
            downloadRetryCount = config.downloadRetryCount.coerceIn(0, 6),
            downloadTimeoutSec = config.downloadTimeoutSec.coerceIn(10, 90),
            networkTimeoutSec = config.networkTimeoutSec.coerceIn(5, 90),
            networkRetryCount = config.networkRetryCount.coerceIn(0, 5),
            proxyEnabled = validProxyEnabled,
            proxyHost = cleanHost,
            proxyPort = validProxyPort
        )
    }

    /**
     * Strips any token / credential / password patterns from text before log or config export.
     */
    fun redactSensitiveText(raw: String): String {
        var result = raw
        result = result.replace(Regex("(?i)(access[_-]?token|refresh[_-]?token|bearer|password|secret|authorization)\\s*[:=]\\s*[^\\s,\"';]+"), "$1=<REDACTED>")
        result = result.replace(Regex("eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}"), "<REDACTED_JWT>")
        return result
    }

    fun isSensitiveKey(key: String): Boolean {
        val lower = key.lowercase()
        return SENSITIVE_KEY_WORDS.any { lower.contains(it) }
    }
}

/**
 * Pure Kotlin JSON codec for DraevxAdvancedConfig (no android org.json dependency so it runs identically
 * on Android devices and JVM unit tests). Supports schema migration and safe recovery from malformed input.
 */
object DraevxConfigCodec {

    fun encode(config: DraevxAdvancedConfig): String {
        val sb = StringBuilder(2048)
        sb.append("{\n")
        val fields = mutableListOf<String>()

        fun addInt(k: String, v: Int) = fields.add("  \"$k\": $v")
        fun addFloat(k: String, v: Float) = fields.add("  \"$k\": ${"%.3f".format(java.util.Locale.US, v)}")
        fun addBool(k: String, v: Boolean) = fields.add("  \"$k\": $v")
        fun addStr(k: String, v: String) = fields.add("  \"$k\": \"${escapeJson(v)}\"")
        fun addMap(k: String, m: Map<String, String>) {
            val entries = m.entries
                .filterNot { SettingsValidator.isSensitiveKey(it.key) }
                .joinToString(", ") { "\"${escapeJson(it.key)}\": \"${escapeJson(it.value)}\"" }
            fields.add("  \"$k\": { $entries }")
        }

        addInt("schemaVersion", config.schemaVersion)
        // General
        addStr("languageCode", config.languageCode)
        addStr("defaultMcVersion", config.defaultMcVersion)
        addStr("defaultModLoader", config.defaultModLoader)
        addBool("autoCheckUpdates", config.autoCheckUpdates)
        addBool("autoDownloadUpdates", config.autoDownloadUpdates)
        addBool("confirmBeforeLaunch", config.confirmBeforeLaunch)
        addBool("confirmBeforeDeleteInstance", config.confirmBeforeDeleteInstance)
        addBool("autoLaunchAfterInstall", config.autoLaunchAfterInstall)
        addBool("keepLauncherInBackground", config.keepLauncherInBackground)
        addBool("skipStartupAnimation", config.skipStartupAnimation)
        addBool("startInLastSection", config.startInLastSection)
        addStr("lastOpenedRoute", config.lastOpenedRoute)
        addBool("showNotifications", config.showNotifications)
        addBool("showInstallProgress", config.showInstallProgress)
        addBool("rememberLastSelectedInstance", config.rememberLastSelectedInstance)
        addBool("useDraevxLoadingScreen", config.useDraevxLoadingScreen)
        // Appearance
        addStr("appearanceThemeId", config.appearanceThemeId)
        addInt("uiScalePercent", config.uiScalePercent)
        addStr("animationIntensity", config.animationIntensity)
        addBool("dynamicBackgroundsEnabled", config.dynamicBackgroundsEnabled)
        addStr("sidebarStyle", config.sidebarStyle)
        // Minecraft
        addStr("defaultGameDir", config.defaultGameDir)
        addBool("versionIsolation", config.versionIsolation)
        addBool("sharedLibrariesEnabled", config.sharedLibrariesEnabled)
        addBool("enableSnapshots", config.enableSnapshots)
        addBool("showOldMinecraftVersions", config.showOldMinecraftVersions)
        addBool("allowExperimentalVersions", config.allowExperimentalVersions)
        addBool("autoInstallRequiredAssets", config.autoInstallRequiredAssets)
        addBool("keepLauncherLogs", config.keepLauncherLogs)
        addBool("showGameOutputOnLaunch", config.showGameOutputOnLaunch)
        addBool("autoCloseAfterGameStarts", config.autoCloseAfterGameStarts)
        addBool("keepLauncherOpenWhilePlaying", config.keepLauncherOpenWhilePlaying)
        // Java
        addBool("autoSelectJavaRuntime", config.autoSelectJavaRuntime)
        addStr("manualJavaExecutablePath", config.manualJavaExecutablePath)
        addStr("globalDefaultJavaRuntimeId", config.globalDefaultJavaRuntimeId)
        // Memory & Performance
        addInt("minMemoryMb", config.minMemoryMb)
        addInt("maxMemoryMb", config.maxMemoryMb)
        addStr("performanceProfile", config.performanceProfile)
        addStr("garbageCollector", config.garbageCollector)
        addStr("globalJvmArgs", config.globalJvmArgs)
        addInt("gcThreads", config.gcThreads)
        addStr("memoryOptimizationPreset", config.memoryOptimizationPreset)
        addBool("debugGcLogging", config.debugGcLogging)
        // Video
        addInt("customResWidth", config.customResWidth)
        addInt("customResHeight", config.customResHeight)
        addStr("framebufferMode", config.framebufferMode)
        addInt("defaultRenderDistance", config.defaultRenderDistance)
        addInt("defaultSimulationDistance", config.defaultSimulationDistance)
        addInt("mipmapLevels", config.mipmapLevels)
        addStr("antiAliasingMode", config.antiAliasingMode)
        addInt("anisotropicFiltering", config.anisotropicFiltering)
        // Controls
        addBool("touchControlsEnabled", config.touchControlsEnabled)
        addBool("keyboardEnabled", config.keyboardEnabled)
        addBool("mouseEnabled", config.mouseEnabled)
        addBool("controllerEnabled", config.controllerEnabled)
        addBool("invertMouseY", config.invertMouseY)
        addBool("mouseAccelerationEnabled", config.mouseAccelerationEnabled)
        addFloat("controllerSensitivity", config.controllerSensitivity)
        addMap("keyMappings", config.keyMappings)
        addMap("controllerButtonMappings", config.controllerButtonMappings)
        // Touch
        addInt("touchButtonSpacingDp", config.touchButtonSpacingDp)
        addFloat("touchGlobalOpacity", config.touchGlobalOpacity)
        addStr("activeTouchProfileId", config.activeTouchProfileId)
        addMap("instanceControlProfileMap", config.instanceControlProfileMap)
        // Audio
        addFloat("masterVolume", config.masterVolume)
        addFloat("musicVolume", config.musicVolume)
        addFloat("sfxVolume", config.sfxVolume)
        addBool("uiSoundsEnabled", config.uiSoundsEnabled)
        addBool("backgroundMusicEnabled", config.backgroundMusicEnabled)
        addBool("muteLauncherAudio", config.muteLauncherAudio)
        addStr("audioOutputPreference", config.audioOutputPreference)
        // Downloads
        addStr("downloadSource", config.downloadSource)
        addInt("downloadRetryCount", config.downloadRetryCount)
        addInt("downloadTimeoutSec", config.downloadTimeoutSec)
        addBool("autoRetryDownloads", config.autoRetryDownloads)
        addBool("downloadNotificationsEnabled", config.downloadNotificationsEnabled)
        // Network
        addInt("networkTimeoutSec", config.networkTimeoutSec)
        addInt("networkRetryCount", config.networkRetryCount)
        addBool("proxyEnabled", config.proxyEnabled)
        addStr("proxyType", config.proxyType)
        addStr("proxyHost", config.proxyHost)
        addInt("proxyPort", config.proxyPort)
        addBool("httpKeepAlive", config.httpKeepAlive)
        addBool("enforceTlsCertValidation", config.enforceTlsCertValidation)
        // Mod Loaders
        addBool("loaderAutoFetchMetadata", config.loaderAutoFetchMetadata)
        addBool("loaderVerifyChecksums", config.loaderVerifyChecksums)
        addStr("preferredFabricVersion", config.preferredFabricVersion)
        addStr("preferredForgeVersion", config.preferredForgeVersion)
        addStr("preferredNeoForgeVersion", config.preferredNeoForgeVersion)
        addStr("preferredQuiltVersion", config.preferredQuiltVersion)
        // Advanced
        addStr("customEnvVariables", SettingsValidator.redactSensitiveText(config.customEnvVariables))
        addBool("debugModeEnabled", config.debugModeEnabled)
        addBool("verboseLoggingEnabled", config.verboseLoggingEnabled)
        addBool("crashReportGenerationEnabled", config.crashReportGenerationEnabled)
        addBool("experimentalFeaturesEnabled", config.experimentalFeaturesEnabled)
        addBool("verifyAssetsOnLaunch", config.verifyAssetsOnLaunch)
        addStr("extraLaunchArgs", config.extraLaunchArgs)
        // Privacy
        addBool("telemetryOptIn", config.telemetryOptIn)
        addBool("secureUpdateVerification", config.secureUpdateVerification)

        sb.append(fields.joinToString(",\n"))
        sb.append("\n}")
        return sb.toString()
    }

    /**
     * Parses JSON safely into DraevxAdvancedConfig. Returns Pair(config, recoveredFromError).
     */
    fun decodeSafe(rawJson: String, totalDeviceRamMb: Long = 0L): Pair<DraevxAdvancedConfig, Boolean> {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            return SettingsValidator.validateAndClamp(DraevxAdvancedConfig(), totalDeviceRamMb) to true
        }
        return runCatching {
            val parsed = parseFlatJsonObject(trimmed)
            if (parsed.isEmpty()) {
                return SettingsValidator.validateAndClamp(DraevxAdvancedConfig(), totalDeviceRamMb) to true
            }
            val d = DraevxAdvancedConfig()
            fun str(k: String, def: String) = (parsed[k] as? String) ?: def
            fun bool(k: String, def: Boolean) = (parsed[k] as? Boolean) ?: def
            fun int(k: String, def: Int) = (parsed[k] as? Number)?.toInt() ?: def
            fun flt(k: String, def: Float) = (parsed[k] as? Number)?.toFloat() ?: def
            @Suppress("UNCHECKED_CAST")
            fun map(k: String, def: Map<String, String>): Map<String, String> {
                val m = parsed[k] as? Map<String, String> ?: return def
                return if (m.isEmpty()) def else LinkedHashMap(def).apply { putAll(m) }
            }

            // Schema v1 -> v2 migration hook
            val sourceVersion = int("schemaVersion", 1)
            val migratedTls = if (sourceVersion < 2) true else bool("enforceTlsCertValidation", d.enforceTlsCertValidation)

            val cfg = DraevxAdvancedConfig(
                schemaVersion = DraevxAdvancedConfig.CURRENT_SCHEMA_VERSION,
                languageCode = str("languageCode", d.languageCode),
                defaultMcVersion = str("defaultMcVersion", d.defaultMcVersion),
                defaultModLoader = str("defaultModLoader", d.defaultModLoader),
                autoCheckUpdates = bool("autoCheckUpdates", d.autoCheckUpdates),
                autoDownloadUpdates = bool("autoDownloadUpdates", d.autoDownloadUpdates),
                confirmBeforeLaunch = bool("confirmBeforeLaunch", d.confirmBeforeLaunch),
                confirmBeforeDeleteInstance = bool("confirmBeforeDeleteInstance", d.confirmBeforeDeleteInstance),
                autoLaunchAfterInstall = bool("autoLaunchAfterInstall", d.autoLaunchAfterInstall),
                keepLauncherInBackground = bool("keepLauncherInBackground", d.keepLauncherInBackground),
                skipStartupAnimation = bool("skipStartupAnimation", d.skipStartupAnimation),
                startInLastSection = bool("startInLastSection", d.startInLastSection),
                lastOpenedRoute = str("lastOpenedRoute", d.lastOpenedRoute),
                showNotifications = bool("showNotifications", d.showNotifications),
                showInstallProgress = bool("showInstallProgress", d.showInstallProgress),
                rememberLastSelectedInstance = bool("rememberLastSelectedInstance", d.rememberLastSelectedInstance),
                useDraevxLoadingScreen = bool("useDraevxLoadingScreen", d.useDraevxLoadingScreen),
                appearanceThemeId = str("appearanceThemeId", d.appearanceThemeId),
                uiScalePercent = int("uiScalePercent", d.uiScalePercent),
                animationIntensity = str("animationIntensity", d.animationIntensity),
                dynamicBackgroundsEnabled = bool("dynamicBackgroundsEnabled", d.dynamicBackgroundsEnabled),
                sidebarStyle = str("sidebarStyle", d.sidebarStyle),
                defaultGameDir = str("defaultGameDir", d.defaultGameDir),
                versionIsolation = bool("versionIsolation", d.versionIsolation),
                sharedLibrariesEnabled = bool("sharedLibrariesEnabled", d.sharedLibrariesEnabled),
                enableSnapshots = bool("enableSnapshots", d.enableSnapshots),
                showOldMinecraftVersions = bool("showOldMinecraftVersions", d.showOldMinecraftVersions),
                allowExperimentalVersions = bool("allowExperimentalVersions", d.allowExperimentalVersions),
                autoInstallRequiredAssets = bool("autoInstallRequiredAssets", d.autoInstallRequiredAssets),
                keepLauncherLogs = bool("keepLauncherLogs", d.keepLauncherLogs),
                showGameOutputOnLaunch = bool("showGameOutputOnLaunch", d.showGameOutputOnLaunch),
                autoCloseAfterGameStarts = bool("autoCloseAfterGameStarts", d.autoCloseAfterGameStarts),
                keepLauncherOpenWhilePlaying = bool("keepLauncherOpenWhilePlaying", d.keepLauncherOpenWhilePlaying),
                autoSelectJavaRuntime = bool("autoSelectJavaRuntime", d.autoSelectJavaRuntime),
                manualJavaExecutablePath = str("manualJavaExecutablePath", d.manualJavaExecutablePath),
                globalDefaultJavaRuntimeId = str("globalDefaultJavaRuntimeId", d.globalDefaultJavaRuntimeId),
                minMemoryMb = int("minMemoryMb", d.minMemoryMb),
                maxMemoryMb = int("maxMemoryMb", d.maxMemoryMb),
                performanceProfile = str("performanceProfile", d.performanceProfile),
                garbageCollector = str("garbageCollector", d.garbageCollector),
                globalJvmArgs = str("globalJvmArgs", d.globalJvmArgs),
                gcThreads = int("gcThreads", d.gcThreads),
                memoryOptimizationPreset = str("memoryOptimizationPreset", d.memoryOptimizationPreset),
                debugGcLogging = bool("debugGcLogging", d.debugGcLogging),
                customResWidth = int("customResWidth", d.customResWidth),
                customResHeight = int("customResHeight", d.customResHeight),
                framebufferMode = str("framebufferMode", d.framebufferMode),
                defaultRenderDistance = int("defaultRenderDistance", d.defaultRenderDistance),
                defaultSimulationDistance = int("defaultSimulationDistance", d.defaultSimulationDistance),
                mipmapLevels = int("mipmapLevels", d.mipmapLevels),
                antiAliasingMode = str("antiAliasingMode", d.antiAliasingMode),
                anisotropicFiltering = int("anisotropicFiltering", d.anisotropicFiltering),
                touchControlsEnabled = bool("touchControlsEnabled", d.touchControlsEnabled),
                keyboardEnabled = bool("keyboardEnabled", d.keyboardEnabled),
                mouseEnabled = bool("mouseEnabled", d.mouseEnabled),
                controllerEnabled = bool("controllerEnabled", d.controllerEnabled),
                invertMouseY = bool("invertMouseY", d.invertMouseY),
                mouseAccelerationEnabled = bool("mouseAccelerationEnabled", d.mouseAccelerationEnabled),
                controllerSensitivity = flt("controllerSensitivity", d.controllerSensitivity),
                keyMappings = map("keyMappings", d.keyMappings),
                controllerButtonMappings = map("controllerButtonMappings", d.controllerButtonMappings),
                touchButtonSpacingDp = int("touchButtonSpacingDp", d.touchButtonSpacingDp),
                touchGlobalOpacity = flt("touchGlobalOpacity", d.touchGlobalOpacity),
                activeTouchProfileId = str("activeTouchProfileId", d.activeTouchProfileId),
                instanceControlProfileMap = map("instanceControlProfileMap", d.instanceControlProfileMap),
                masterVolume = flt("masterVolume", d.masterVolume),
                musicVolume = flt("musicVolume", d.musicVolume),
                sfxVolume = flt("sfxVolume", d.sfxVolume),
                uiSoundsEnabled = bool("uiSoundsEnabled", d.uiSoundsEnabled),
                backgroundMusicEnabled = bool("backgroundMusicEnabled", d.backgroundMusicEnabled),
                muteLauncherAudio = bool("muteLauncherAudio", d.muteLauncherAudio),
                audioOutputPreference = str("audioOutputPreference", d.audioOutputPreference),
                downloadSource = str("downloadSource", d.downloadSource),
                downloadRetryCount = int("downloadRetryCount", d.downloadRetryCount),
                downloadTimeoutSec = int("downloadTimeoutSec", d.downloadTimeoutSec),
                autoRetryDownloads = bool("autoRetryDownloads", d.autoRetryDownloads),
                downloadNotificationsEnabled = bool("downloadNotificationsEnabled", d.downloadNotificationsEnabled),
                networkTimeoutSec = int("networkTimeoutSec", d.networkTimeoutSec),
                networkRetryCount = int("networkRetryCount", d.networkRetryCount),
                proxyEnabled = bool("proxyEnabled", d.proxyEnabled),
                proxyType = str("proxyType", d.proxyType),
                proxyHost = str("proxyHost", d.proxyHost),
                proxyPort = int("proxyPort", d.proxyPort),
                httpKeepAlive = bool("httpKeepAlive", d.httpKeepAlive),
                enforceTlsCertValidation = migratedTls,
                loaderAutoFetchMetadata = bool("loaderAutoFetchMetadata", d.loaderAutoFetchMetadata),
                loaderVerifyChecksums = bool("loaderVerifyChecksums", d.loaderVerifyChecksums),
                preferredFabricVersion = str("preferredFabricVersion", d.preferredFabricVersion),
                preferredForgeVersion = str("preferredForgeVersion", d.preferredForgeVersion),
                preferredNeoForgeVersion = str("preferredNeoForgeVersion", d.preferredNeoForgeVersion),
                preferredQuiltVersion = str("preferredQuiltVersion", d.preferredQuiltVersion),
                customEnvVariables = SettingsValidator.redactSensitiveText(str("customEnvVariables", d.customEnvVariables)),
                debugModeEnabled = bool("debugModeEnabled", d.debugModeEnabled),
                verboseLoggingEnabled = bool("verboseLoggingEnabled", d.verboseLoggingEnabled),
                crashReportGenerationEnabled = bool("crashReportGenerationEnabled", d.crashReportGenerationEnabled),
                experimentalFeaturesEnabled = bool("experimentalFeaturesEnabled", d.experimentalFeaturesEnabled),
                verifyAssetsOnLaunch = bool("verifyAssetsOnLaunch", d.verifyAssetsOnLaunch),
                extraLaunchArgs = str("extraLaunchArgs", d.extraLaunchArgs),
                telemetryOptIn = bool("telemetryOptIn", d.telemetryOptIn),
                secureUpdateVerification = bool("secureUpdateVerification", d.secureUpdateVerification)
            )
            SettingsValidator.validateAndClamp(cfg, totalDeviceRamMb) to false
        }.getOrElse {
            SettingsValidator.validateAndClamp(DraevxAdvancedConfig(), totalDeviceRamMb) to true
        }
    }

    private fun escapeJson(raw: String): String {
        val sb = StringBuilder(raw.length + 8)
        for (ch in raw) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) sb.append(String.format("\\u%04x", ch.code)) else sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Minimal, strict recursive-descent JSON object parser supporting strings, numbers, booleans,
     * and one-level nested string maps (for keyMappings / controllerButtonMappings).
     */
    private fun parseFlatJsonObject(input: String): Map<String, Any> {
        var idx = 0
        val n = input.length

        fun skipWs() {
            while (idx < n && input[idx].isWhitespace()) idx++
        }

        fun parseString(): String {
            if (idx >= n || input[idx] != '"') error("Expected '\"' at $idx")
            idx++
            val sb = StringBuilder()
            while (idx < n) {
                val c = input[idx++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (idx >= n) error("Unterminated escape")
                        when (val esc = input[idx++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = input.substring(idx, (idx + 4).coerceAtMost(n))
                                sb.append(hex.toInt(16).toChar())
                                idx += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            error("Unterminated string")
        }

        fun parseNestedStringMap(): Map<String, String> {
            val map = linkedMapOf<String, String>()
            if (idx >= n || input[idx] != '{') error("Expected '{'")
            idx++
            skipWs()
            if (idx < n && input[idx] == '}') {
                idx++
                return map
            }
            while (idx < n) {
                skipWs()
                val k = parseString()
                skipWs()
                if (idx >= n || input[idx] != ':') error("Expected ':'")
                idx++
                skipWs()
                val v = parseString()
                if (!SettingsValidator.isSensitiveKey(k)) {
                    map[k] = v
                }
                skipWs()
                if (idx < n && input[idx] == ',') {
                    idx++
                } else if (idx < n && input[idx] == '}') {
                    idx++
                    return map
                } else {
                    error("Expected ',' or '}' in map at $idx")
                }
            }
            error("Unterminated map")
        }

        fun parsePrimitiveOrMap(): Any {
            skipWs()
            if (idx >= n) error("Unexpected EOF")
            return when (val c = input[idx]) {
                '"' -> parseString()
                '{' -> parseNestedStringMap()
                't' -> {
                    if (input.startsWith("true", idx)) { idx += 4; true } else error("Invalid literal")
                }
                'f' -> {
                    if (input.startsWith("false", idx)) { idx += 5; false } else error("Invalid literal")
                }
                'n' -> {
                    if (input.startsWith("null", idx)) { idx += 4; "" } else error("Invalid literal")
                }
                else -> {
                    val start = idx
                    if (c == '-') idx++
                    while (idx < n && (input[idx].isDigit() || input[idx] == '.' || input[idx] == 'e' || input[idx] == 'E' || input[idx] == '+' || input[idx] == '-')) {
                        idx++
                    }
                    val token = input.substring(start, idx)
                    if (token.contains('.') || token.contains('e', true)) token.toDouble() else token.toLong()
                }
            }
        }

        val result = linkedMapOf<String, Any>()
        skipWs()
        if (idx >= n || input[idx] != '{') error("Expected root '{'")
        idx++
        skipWs()
        if (idx < n && input[idx] == '}') return result
        while (idx < n) {
            skipWs()
            val key = parseString()
            skipWs()
            if (idx >= n || input[idx] != ':') error("Expected ':' after $key")
            idx++
            val value = parsePrimitiveOrMap()
            if (!SettingsValidator.isSensitiveKey(key)) {
                result[key] = value
            }
            skipWs()
            if (idx < n && input[idx] == ',') {
                idx++
            } else if (idx < n && input[idx] == '}') {
                idx++
                return result
            } else {
                error("Malformed JSON near index $idx")
            }
        }
        return result
    }
}

/**
 * Atomic, corruption-resilient persistent local file store for DraevxAdvancedConfig.
 * Writes to `.tmp` -> syncs -> rotates previous `.bak` -> atomically renames to primary `.json`.
 */
class AtomicSettingsStore(
    private val configDir: File,
    private val totalDeviceRamMbProvider: () -> Long = { 0L }
) {
    private val primaryFile: File get() = File(configDir, "draevx_settings_v2.json")
    private val backupFile: File get() = File(configDir, "draevx_settings_v2.json.bak")
    private val tempFile: File get() = File(configDir, "draevx_settings_v2.json.tmp")

    var lastRecoveryNote: String? = null
        private set

    val recoveredFromCorruption: Boolean
        get() = lastRecoveryNote != null

    private val _config = MutableStateFlow(loadSync().first)
    val config: StateFlow<DraevxAdvancedConfig> = _config.asStateFlow()

    fun loadSync(): Pair<DraevxAdvancedConfig, Boolean> {
        configDir.mkdirs()
        val ramMb = totalDeviceRamMbProvider()
        if (primaryFile.exists()) {
            val raw = runCatching { primaryFile.readText(Charsets.UTF_8) }.getOrDefault("")
            val (decoded, corrupted) = DraevxConfigCodec.decodeSafe(raw, ramMb)
            if (!corrupted) {
                return decoded to false
            }
            // Attempt backup recovery without overwriting backup with the corrupted primary
            if (backupFile.exists()) {
                val bakRaw = runCatching { backupFile.readText(Charsets.UTF_8) }.getOrDefault("")
                val (bakDecoded, bakCorrupted) = DraevxConfigCodec.decodeSafe(bakRaw, ramMb)
                if (!bakCorrupted) {
                    lastRecoveryNote = "Recovered settings from backup after detecting corrupted primary file."
                    val recovered = writeAtomicToDisk(bakDecoded, rotateBackup = false)
                    return recovered to true
                }
            }
            lastRecoveryNote = "Configuration file was corrupted; restored safe defaults."
            val defaults = writeAtomicToDisk(DraevxAdvancedConfig(), rotateBackup = false)
            return defaults to true
        }
        val defaults = SettingsValidator.validateAndClamp(DraevxAdvancedConfig(), ramMb)
        return defaults to false
    }

    private fun writeAtomicToDisk(
        config: DraevxAdvancedConfig,
        rotateBackup: Boolean = true
    ): DraevxAdvancedConfig {
        configDir.mkdirs()
        val validated = SettingsValidator.validateAndClamp(config, totalDeviceRamMbProvider())
        val json = DraevxConfigCodec.encode(validated)
        // Rotate backup first if primary exists and is valid
        if (rotateBackup && primaryFile.exists()) {
            runCatching { primaryFile.copyTo(backupFile, overwrite = true) }
        }
        FileOutputStream(tempFile).use { fos ->
            fos.write(json.toByteArray(Charsets.UTF_8))
            fos.flush()
            runCatching { fos.fd.sync() }
        }
        if (!tempFile.renameTo(primaryFile)) {
            tempFile.copyTo(primaryFile, overwrite = true)
            tempFile.delete()
        }
        return validated
    }

    fun writeAtomicSync(config: DraevxAdvancedConfig): DraevxAdvancedConfig {
        val validated = writeAtomicToDisk(config, rotateBackup = true)
        _config.value = validated
        return validated
    }

    suspend fun update(transform: (DraevxAdvancedConfig) -> DraevxAdvancedConfig): DraevxAdvancedConfig =
        withContext(Dispatchers.IO) {
            writeAtomicSync(transform(_config.value))
        }

    suspend fun resetCategory(category: SettingsCategory, recommendedRamMb: Int): DraevxAdvancedConfig =
        withContext(Dispatchers.IO) {
            val next = DraevxAdvancedConfig.defaultForCategoryReset(_config.value, category, recommendedRamMb)
            writeAtomicSync(next)
        }

    suspend fun resetAll(recommendedRamMb: Int): DraevxAdvancedConfig =
        withContext(Dispatchers.IO) {
            val defaults = DraevxAdvancedConfig(maxMemoryMb = recommendedRamMb.coerceIn(512, 8192))
            writeAtomicSync(defaults)
        }

    fun exportSanitizedJson(): String = DraevxConfigCodec.encode(_config.value)

    suspend fun importSanitizedJson(rawJson: String): Result<DraevxAdvancedConfig> =
        withContext(Dispatchers.IO) {
            val (decoded, hadError) = DraevxConfigCodec.decodeSafe(rawJson, totalDeviceRamMbProvider())
            if (hadError) {
                Result.failure(IllegalArgumentException("Invalid or corrupted DRAEVX configuration JSON."))
            } else {
                Result.success(writeAtomicSync(decoded))
            }
        }

    companion object {
        fun forContext(context: Context, totalRamMbProvider: () -> Long): AtomicSettingsStore {
            return AtomicSettingsStore(File(context.filesDir, "config"), totalRamMbProvider)
        }
    }
}
