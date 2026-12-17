package com.example.draevx.engine.minecraft

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.example.draevx.core.network.DraevxHttp
import com.example.draevx.core.telemetry.DeviceTelemetrySnapshot
import com.example.draevx.engine.models.ThemeColorsConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File

// =============================================================================
// 1. JAVA RUNTIME COMPATIBILITY & ANDROID DISTRIBUTION CATALOG (8, 17, 21, 25)
// =============================================================================

data class JavaCompatibilityResult(
    val isCompatible: Boolean,
    val severity: String, // OK, WARNING, INCOMPATIBLE
    val recommendedMajor: Int,
    val message: String
)

data class AndroidJavaDistribution(
    val id: String,
    val majorVersion: Int,
    val displayName: String,
    val vendor: String,
    val supportedAbis: Set<String>,
    val releaseNotes: String,
    val officialProjectUrl: String,
    val isExperimental: Boolean = false
)

object JavaRuntimeCompatibility {

    val SUPPORTED_ANDROID_DISTRIBUTIONS: List<AndroidJavaDistribution> = listOf(
        AndroidJavaDistribution(
            id = "jre8_android",
            majorVersion = 8,
            displayName = "OpenJDK 8 Mobile (Legacy)",
            vendor = "Pojav / OpenJDK Android Port",
            supportedAbis = setOf("arm64-v8a", "armeabi-v7a", "x86_64"),
            releaseNotes = "Required for Minecraft 1.16.5 and older (1.12.2 Forge, 1.8.9 PvP, Beta/Alpha).",
            officialProjectUrl = "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases"
        ),
        AndroidJavaDistribution(
            id = "jre17_android",
            majorVersion = 17,
            displayName = "OpenJDK 17 Mobile (LTS)",
            vendor = "Eclipse Temurin / Android Port",
            supportedAbis = setOf("arm64-v8a", "armeabi-v7a", "x86_64"),
            releaseNotes = "Required for Minecraft 1.18 – 1.20.4 and Forge/Fabric 1.18–1.20.4 packs.",
            officialProjectUrl = "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases"
        ),
        AndroidJavaDistribution(
            id = "jre21_android",
            majorVersion = 21,
            displayName = "OpenJDK 21 Mobile (LTS)",
            vendor = "Eclipse Temurin / Android Port",
            supportedAbis = setOf("arm64-v8a", "x86_64"),
            releaseNotes = "Recommended default for Minecraft 1.20.5+ and 1.21.x (Vanilla, Fabric, NeoForge, Quilt).",
            officialProjectUrl = "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases"
        ),
        AndroidJavaDistribution(
            id = "jre25_android",
            majorVersion = 25,
            displayName = "OpenJDK 25 Mobile (Next LTS)",
            vendor = "OpenJDK Mobile Early-Access",
            supportedAbis = setOf("arm64-v8a", "x86_64"),
            releaseNotes = "Forward-looking LTS runtime for modern Minecraft snapshots & JVM optimizations (experimental on older mod loaders).",
            officialProjectUrl = "https://jdk.java.net/25/",
            isExperimental = true
        )
    )

    /**
     * Determines the required minimum and recommended Java major version for a given Minecraft Java version.
     */
    fun recommendedJavaMajorForMinecraft(mcVersion: String): Int {
        val clean = mcVersion.trim().lowercase()
        // Modern snapshots (24w14a+, 25w*, 26w*) require Java 21
        val snapMatch = Regex("^(\\d{2})w(\\d{2})").find(clean)
        if (snapMatch != null) {
            val year = snapMatch.groupValues[1].toIntOrNull() ?: 24
            val week = snapMatch.groupValues[2].toIntOrNull() ?: 14
            return when {
                year > 24 || (year == 24 && week >= 14) -> 21
                year >= 21 -> 17
                else -> 8
            }
        }
        val parts = clean.substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
        val major = parts.getOrNull(0) ?: return 21
        val minor = parts.getOrNull(1) ?: return 21
        val patch = parts.getOrNull(2) ?: 0
        return when {
            major > 1 -> 21
            minor >= 21 -> 21
            minor == 20 && patch >= 5 -> 21
            minor >= 18 -> 17
            minor == 17 -> 17
            else -> 8
        }
    }

    /**
     * Checks compatibility of a chosen Java major version against both the Minecraft version and Mod Loader.
     */
    fun evaluateCompatibility(
        javaMajor: Int,
        mcVersion: String,
        loaderType: String
    ): JavaCompatibilityResult {
        val recommended = recommendedJavaMajorForMinecraft(mcVersion)
        val clean = mcVersion.trim()

        // Hard incompatibility: Java too old for Minecraft version
        if (javaMajor < recommended) {
            return JavaCompatibilityResult(
                isCompatible = false,
                severity = "INCOMPATIBLE",
                recommendedMajor = recommended,
                message = "Minecraft $clean requires Java $recommended or newer (selected Java $javaMajor will fail with UnsupportedClassVersionError)."
            )
        }

        // Legacy Minecraft (<= 1.16.5) with Java 17+ often breaks Forge/OptiFine/ASM bytecode hooks
        if (recommended == 8 && javaMajor >= 17) {
            return JavaCompatibilityResult(
                isCompatible = false,
                severity = "INCOMPATIBLE",
                recommendedMajor = 8,
                message = "Legacy Minecraft $clean ($loaderType) requires Java 8; Java $javaMajor breaks LaunchWrapper / legacy ASM."
            )
        }

        // Forge 1.18–1.20.4 with Java 21+ can fail module exports on older ModLauncher
        if (recommended == 17 && loaderType.equals("Forge", ignoreCase = true) && javaMajor >= 21) {
            return JavaCompatibilityResult(
                isCompatible = true,
                severity = "WARNING",
                recommendedMajor = 17,
                message = "Forge on Minecraft $clean works best on Java 17; Java $javaMajor may cause ModLauncher reflection issues."
            )
        }

        // Java 25 warning on modded loaders
        if (javaMajor >= 25 && !loaderType.equals("Vanilla", ignoreCase = true)) {
            return JavaCompatibilityResult(
                isCompatible = true,
                severity = "WARNING",
                recommendedMajor = recommended,
                message = "Java $javaMajor is experimental for $loaderType mods; Java $recommended is recommended for maximum stability."
            )
        }

        return JavaCompatibilityResult(
            isCompatible = true,
            severity = "OK",
            recommendedMajor = recommended,
            message = "Java $javaMajor is fully compatible with Minecraft $clean ($loaderType)."
        )
    }

    /**
     * Validates a manually chosen Java executable path on Android and explicitly rejects desktop binaries.
     */
    fun validateManualJavaPath(path: String): Pair<Boolean, String> {
        val clean = path.trim()
        if (clean.isEmpty()) return false to "No manual Java executable configured."
        val lower = clean.lowercase()
        if (lower.endsWith(".exe") || lower.endsWith(".dmg") || lower.contains("program files") || lower.contains("/library/java/")) {
            return false to "Desktop Java executables (Windows/macOS) cannot execute on Android. Use an Android-compiled AArch64 OpenJDK binary."
        }
        val file = File(clean)
        if (!file.exists()) {
            return false to "File does not exist at path: $clean"
        }
        if (file.isDirectory) {
            val nested = File(file, "bin/java")
            return if (nested.exists() && nested.canExecute()) {
                true to "Detected executable Android Java binary: ${nested.absolutePath}"
            } else {
                false to "Directory found, but executable bin/java is missing or not executable."
            }
        }
        return if (file.canExecute()) {
            true to "Executable Android Java binary verified on disk."
        } else {
            false to "Binary exists on disk, but lacks execute permission (Android W^X / app private exec required)."
        }
    }
}

// =============================================================================
// 2. VIDEO & RENDERER CAPABILITY MATRIX (HONEST DEVICE SUPPORT)
// =============================================================================

data class RendererSpec(
    val id: String,
    val displayName: String,
    val graphicsApi: String,
    val description: String,
    val supportedOnDevice: Boolean,
    val recommended: Boolean,
    val compatibilityNote: String,
    val supportsMsaa: Boolean,
    val supportsAnisotropic: Boolean,
    val supportsHdrFramebuffer: Boolean,
    val requiresExperimentalFlag: Boolean = false
)

object RendererCapabilityEngine {

    fun evaluateRenderers(
        vulkanSupported: Boolean,
        openGlEsVersion: String,
        apiLevel: Int,
        primaryAbi: String,
        experimentalEnabled: Boolean
    ): List<RendererSpec> {
        val glesNumeric = openGlEsVersion.take(3).toFloatOrNull() ?: 3.0f
        val is64Bit = primaryAbi.contains("64")
        val canUseAngle = glesNumeric >= 3.0f && apiLevel >= 26
        val canUseZink = vulkanSupported && is64Bit && apiLevel >= 28
        val canUseVirgl = glesNumeric >= 3.0f
        val canUseVulkan = vulkanSupported && is64Bit && apiLevel >= 29

        return listOf(
            RendererSpec(
                id = "GL4ES",
                displayName = "GL4ES (Holy GL4ES)",
                graphicsApi = "OpenGL 2.1/3.2 → OpenGL ES $openGlEsVersion",
                description = "Fastest universal OpenGL-to-GLES translator for Android. Ideal for Vanilla, Sodium-less, and legacy 1.8–1.21.",
                supportedOnDevice = true,
                recommended = !vulkanSupported || !experimentalEnabled,
                compatibilityNote = "Supported on all Android GPUs (Adreno, Mali, PowerVR). Some core-profile 1.21 shaders may need ANGLE/Zink.",
                supportsMsaa = false,
                supportsAnisotropic = true,
                supportsHdrFramebuffer = false
            ),
            RendererSpec(
                id = "ANGLE",
                displayName = "ANGLE (Google OpenGL ES)",
                graphicsApi = "OpenGL ES $openGlEsVersion / Vulkan",
                description = "Standards-compliant translation layer with strong Minecraft 1.17–1.21 compatibility and fewer driver artifacts.",
                supportedOnDevice = canUseAngle,
                recommended = false,
                compatibilityNote = if (canUseAngle) "Supported on API $apiLevel with GLES $openGlEsVersion." else "Requires Android 8.0+ and OpenGL ES 3.0+.",
                supportsMsaa = true,
                supportsAnisotropic = true,
                supportsHdrFramebuffer = false
            ),
            RendererSpec(
                id = "Zink",
                displayName = "Mesa Zink (OpenGL 4.6 over Vulkan)",
                graphicsApi = "OpenGL 4.6 → Vulkan 1.1+",
                description = "Full desktop OpenGL 4.6 compatibility via Vulkan for Sodium, Iris Shaders, and modern 1.21 modpacks.",
                supportedOnDevice = canUseZink,
                recommended = canUseZink && experimentalEnabled,
                compatibilityNote = if (canUseZink) {
                    "Device reports Vulkan support on $primaryAbi. Best for shader packs (higher battery usage)."
                } else {
                    "Unsupported on this device: requires 64-bit ABI, Android 9+, and hardware Vulkan support."
                },
                supportsMsaa = true,
                supportsAnisotropic = true,
                supportsHdrFramebuffer = true,
                requiresExperimentalFlag = true
            ),
            RendererSpec(
                id = "VirGL",
                displayName = "VirGL (Gallium VirtIO-GPU)",
                graphicsApi = "OpenGL 3.3 → GLES $openGlEsVersion",
                description = "Legacy Gallium desktop-GL compatibility backend for older modded shaders on non-Vulkan Mali/Adreno GPUs.",
                supportedOnDevice = canUseVirgl,
                recommended = false,
                compatibilityNote = if (canUseVirgl) "Available via GLES $openGlEsVersion; slower than GL4ES/ANGLE." else "Requires OpenGL ES 3.0+.",
                supportsMsaa = false,
                supportsAnisotropic = false,
                supportsHdrFramebuffer = false,
                requiresExperimentalFlag = true
            ),
            RendererSpec(
                id = "Vulkan",
                displayName = "VulkanMod / Direct Vulkan",
                graphicsApi = "Vulkan 1.1+ Native",
                description = "Direct Vulkan pipeline intended for VulkanMod instances on modern Adreno 6xx/7xx and Immortalis GPUs.",
                supportedOnDevice = canUseVulkan,
                recommended = false,
                compatibilityNote = if (canUseVulkan) {
                    "Vulkan hardware detected on $primaryAbi. Requires VulkanMod inside the instance."
                } else {
                    "Unsupported: hardware Vulkan 1.1+ on 64-bit Android 10+ was not detected."
                },
                supportsMsaa = true,
                supportsAnisotropic = true,
                supportsHdrFramebuffer = true,
                requiresExperimentalFlag = true
            ),
            RendererSpec(
                id = "System",
                displayName = "System / Default EGL",
                graphicsApi = "Android System GLES $openGlEsVersion",
                description = "Uses the device's default system EGL/GLES driver without custom shader translation overrides.",
                supportedOnDevice = true,
                recommended = false,
                compatibilityNote = "Fallback profile when troubleshooting graphics driver crashes.",
                supportsMsaa = false,
                supportsAnisotropic = false,
                supportsHdrFramebuffer = false
            )
        )
    }

    fun evaluateForTelemetry(telemetry: DeviceTelemetrySnapshot, experimentalEnabled: Boolean): List<RendererSpec> {
        return evaluateRenderers(
            vulkanSupported = telemetry.vulkanSupported,
            openGlEsVersion = telemetry.openGlEsVersion,
            apiLevel = Build.VERSION.SDK_INT,
            primaryAbi = telemetry.primaryAbi,
            experimentalEnabled = experimentalEnabled
        )
    }
}

// =============================================================================
// 3. NETWORK DIAGNOSTICS ENGINE (REAL HTTPS LATENCY & TLS CHECKS)
// =============================================================================

data class EndpointProbeResult(
    val name: String,
    val url: String,
    val reachable: Boolean,
    val httpCode: Int,
    val latencyMs: Long,
    val tlsInfo: String,
    val error: String? = null
)

object NetworkDiagnosticsEngine {

    private val OFFICIAL_ENDPOINTS = listOf(
        "Mojang Version Manifest" to "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json",
        "Modrinth API v2" to "https://api.modrinth.com/v2/tag/loader",
        "Fabric Meta API" to "https://meta.fabricmc.net/v2/versions/loader",
        "Forge Promotions API" to "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json"
    )

    suspend fun runConnectionDiagnostics(): List<EndpointProbeResult> = withContext(Dispatchers.IO) {
        OFFICIAL_ENDPOINTS.map { (name, url) ->
            val start = System.currentTimeMillis()
            runCatching {
                val req = Request.Builder().url(url).head().build()
                DraevxHttp.client.newCall(req).execute().use { resp ->
                    val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                    val handshake = resp.handshake
                    val tls = if (handshake != null) {
                        "${handshake.tlsVersion.javaName} (${handshake.cipherSuite.javaName.take(28)})"
                    } else {
                        "HTTPS Verified"
                    }
                    EndpointProbeResult(
                        name = name,
                        url = url,
                        reachable = resp.isSuccessful || resp.code == 405,
                        httpCode = resp.code,
                        latencyMs = elapsed,
                        tlsInfo = tls
                    )
                }
            }.getOrElse { ex ->
                EndpointProbeResult(
                    name = name,
                    url = url,
                    reachable = false,
                    httpCode = -1,
                    latencyMs = System.currentTimeMillis() - start,
                    tlsInfo = "Unavailable",
                    error = ex.message ?: "Connection failed"
                )
            }
        }
    }
}

// =============================================================================
// 4. REAL ANDROID AUDIO OUTPUT INSPECTOR
// =============================================================================

data class AudioOutputOption(
    val id: String,
    val label: String,
    val typeName: String,
    val connected: Boolean
)

object AudioDeviceInspector {

    fun listOutputDevices(context: Context): List<AudioOutputOption> {
        val result = mutableListOf(
            AudioOutputOption("System Default", "System Default (Automatic Routing)", "Auto", true)
        )
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return result
            val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val seen = mutableSetOf<String>()
            devices.forEach { dev ->
                val (typeLabel, include) = when (dev.type) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Device Speaker" to true
                    AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones" to true
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth Audio" to true
                    AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth LE Audio" to true
                    AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Audio" to true
                    AudioDeviceInfo.TYPE_HDMI -> "HDMI Output" to true
                    else -> "" to false
                }
                if (include) {
                    val name = dev.productName?.toString()?.trim().orEmpty().ifBlank { typeLabel }
                    val key = "$typeLabel:$name"
                    if (seen.add(key)) {
                        result.add(AudioOutputOption(id = key, label = "$name ($typeLabel)", typeName = typeLabel, connected = true))
                    }
                }
            }
        }
        return result
    }
}

// =============================================================================
// 5. APPEARANCE THEMES CATALOG (ALL 10 REQUESTED THEMES)
// =============================================================================

data class SettingsThemeSpec(
    val id: String,
    val name: String,
    val description: String,
    val colors: ThemeColorsConfig
)

object AppearanceThemeCatalog {

    val THEMES: List<SettingsThemeSpec> = listOf(
        SettingsThemeSpec(
            id = "light",
            name = "Light",
            description = "Bright frosted daylight anime canvas with crisp slate typography.",
            colors = ThemeColorsConfig(
                presetName = "Light",
                primaryHex = "#2563EB",
                secondaryHex = "#0284C7",
                accentHex = "#EC4899",
                backgroundHex = "#F1F5F9",
                cardHex = "#FFFFFF",
                textHex = "#0F172A",
                mutedTextHex = "#475569",
                buttonHex = "#2563EB",
                borderHex = "#CBD5E1",
                cardTransparency = 0.90f,
                cornerRadiusDp = 18,
                fontFamilyKey = "Plus Jakarta Sans"
            )
        ),
        SettingsThemeSpec(
            id = "dark",
            name = "Dark",
            description = "Balanced charcoal studio dark theme with soft blue accents.",
            colors = ThemeColorsConfig(
                presetName = "Dark",
                primaryHex = "#60A5FA",
                secondaryHex = "#38BDF8",
                accentHex = "#F472B6",
                backgroundHex = "#111318",
                cardHex = "#1B1F27",
                textHex = "#F8FAFC",
                mutedTextHex = "#94A3B8",
                buttonHex = "#3B82F6",
                borderHex = "#2D3442",
                cardTransparency = 0.86f,
                cornerRadiusDp = 16,
                fontFamilyKey = "Plus Jakarta Sans"
            )
        ),
        SettingsThemeSpec(
            id = "midnight",
            name = "Midnight",
            description = "Deep starlit navy night sky with indigo and cyan highlights.",
            colors = ThemeColorsConfig(
                presetName = "Midnight",
                primaryHex = "#818CF8",
                secondaryHex = "#22D3EE",
                accentHex = "#FB7185",
                backgroundHex = "#0B1120",
                cardHex = "#151F34",
                textHex = "#F1F5F9",
                mutedTextHex = "#94A3B8",
                buttonHex = "#4F46E5",
                borderHex = "#263452",
                cardTransparency = 0.82f,
                cornerRadiusDp = 18,
                fontFamilyKey = "Space Grotesk"
            )
        ),
        SettingsThemeSpec(
            id = "anime_blue",
            name = "Anime Blue",
            description = "Signature DRAEVX sky-island azure & crisp pastel cyan glass.",
            colors = ThemeColorsConfig(
                presetName = "Azure Twilight",
                primaryHex = "#60A5FA",
                secondaryHex = "#38BDF8",
                accentHex = "#F472B6",
                backgroundHex = "#0D1321",
                cardHex = "#162036",
                textHex = "#F8FAFC",
                mutedTextHex = "#94A3B8",
                buttonHex = "#3B82F6",
                borderHex = "#283754",
                cardTransparency = 0.80f,
                cornerRadiusDp = 18,
                fontFamilyKey = "Plus Jakarta Sans"
            )
        ),
        SettingsThemeSpec(
            id = "anime_pink",
            name = "Anime Pink",
            description = "Luminous rose-coral highlights over warm twilight indigo.",
            colors = ThemeColorsConfig(
                presetName = "Anime Pink",
                primaryHex = "#FB7185",
                secondaryHex = "#F472B6",
                accentHex = "#38BDF8",
                backgroundHex = "#171122",
                cardHex = "#241A33",
                textHex = "#FFF1F2",
                mutedTextHex = "#CBD5E1",
                buttonHex = "#E11D48",
                borderHex = "#422E54",
                cardTransparency = 0.82f,
                cornerRadiusDp = 20,
                fontFamilyKey = "Quicksand"
            )
        ),
        SettingsThemeSpec(
            id = "sakura",
            name = "Sakura",
            description = "Soft cherry-blossom petals & golden-hour lavender twilight.",
            colors = ThemeColorsConfig(
                presetName = "Sakura Dusk",
                primaryHex = "#F472B6",
                secondaryHex = "#93C5FD",
                accentHex = "#FDA4AF",
                backgroundHex = "#181424",
                cardHex = "#251E35",
                textHex = "#FFF1F2",
                mutedTextHex = "#CBD5E1",
                buttonHex = "#EC4899",
                borderHex = "#3E3256",
                cardTransparency = 0.80f,
                cornerRadiusDp = 22,
                fontFamilyKey = "Quicksand"
            )
        ),
        SettingsThemeSpec(
            id = "cyberpunk",
            name = "Cyberpunk",
            description = "Rainlit Neo-Tokyo electric cyan with crisp magenta sparks.",
            colors = ThemeColorsConfig(
                presetName = "Cyber Tokyo",
                primaryHex = "#22D3EE",
                secondaryHex = "#60A5FA",
                accentHex = "#F43F5E",
                backgroundHex = "#0A101D",
                cardHex = "#131D30",
                textHex = "#F8FAFC",
                mutedTextHex = "#94A3B8",
                buttonHex = "#0891B2",
                borderHex = "#203452",
                cardTransparency = 0.78f,
                cornerRadiusDp = 12,
                fontFamilyKey = "Space Grotesk"
            )
        ),
        SettingsThemeSpec(
            id = "dark_fantasy",
            name = "Dark Fantasy",
            description = "Moonlit obsidian citadel with silver-periwinkle & amber crests.",
            colors = ThemeColorsConfig(
                presetName = "Dark Fantasy",
                primaryHex = "#A5B4FC",
                secondaryHex = "#38BDF8",
                accentHex = "#F59E0B",
                backgroundHex = "#0F121D",
                cardHex = "#1A1F30",
                textHex = "#F8FAFC",
                mutedTextHex = "#9BA3B8",
                buttonHex = "#6366F1",
                borderHex = "#2E3652",
                cardTransparency = 0.84f,
                cornerRadiusDp = 16,
                fontFamilyKey = "Cinzel"
            )
        ),
        SettingsThemeSpec(
            id = "minimal",
            name = "Minimal",
            description = "Clean distraction-free slate with emerald accents.",
            colors = ThemeColorsConfig(
                presetName = "Minimal Slate",
                primaryHex = "#34D399",
                secondaryHex = "#60A5FA",
                accentHex = "#38BDF8",
                backgroundHex = "#0F141B",
                cardHex = "#18202B",
                textHex = "#F9FAFB",
                mutedTextHex = "#9CA3AF",
                buttonHex = "#10B981",
                borderHex = "#293545",
                cardTransparency = 0.88f,
                cornerRadiusDp = 12,
                fontFamilyKey = "Plus Jakarta Sans"
            )
        ),
        SettingsThemeSpec(
            id = "custom",
            name = "Custom",
            description = "Your own customized accent, background, radius, font, and blur values.",
            colors = ThemeColorsConfig(presetName = "Custom")
        )
    )

    fun byId(id: String): SettingsThemeSpec = THEMES.find { it.id == id } ?: THEMES[3]
}
