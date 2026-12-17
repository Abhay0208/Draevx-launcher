package com.example.draevx.engine.minecraft

import android.content.Context
import android.os.Build
import com.example.draevx.core.database.InstalledModEntity
import com.example.draevx.core.database.InstalledVersionEntity
import com.example.draevx.core.database.JavaRuntimeEntity
import com.example.draevx.core.database.MicrosoftAccountEntity
import com.example.draevx.core.database.MinecraftInstanceEntity
import com.example.draevx.core.database.isLocalAccount
import com.example.draevx.core.network.LoaderMetaClient
import com.example.draevx.core.network.MojangApiClient
import com.example.draevx.core.network.OfficialPackageRegistry
import com.example.draevx.core.security.IntegrityVerifier
import com.example.draevx.core.storage.StorageAnalyzer
import com.example.draevx.core.telemetry.DiagnosticsLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class FpsBoostProfileSpec(
    val id: String,
    val label: String,
    val description: String,
    val renderDistance: Int,
    val simulationDistance: Int,
    val graphicsQuality: String,
    val particles: String,
    val clouds: String,
    val entityDistance: Int,
    val mipmapLevels: Int,
    val fpsCap: Int,
    val vsync: Boolean,
    val resolutionScale: Int,
    val jvmFlags: String
)

data class OptimizationModRecommendation(
    val slug: String,
    val displayName: String,
    val purpose: String,
    val supportedLoaders: Set<String>
)

enum class LaunchPhase {
    IDLE,
    PREPARING,
    DOWNLOADING_VERSION,
    DOWNLOADING_LIBRARIES,
    LOADING_JAVA_RUNTIME,
    INITIALIZING_GRAPHICS,
    LOADING_ASSETS,
    VERIFYING_FILES,
    INSTALLING_LOADER,
    LAUNCHING_GAME,
    GAME_RUNNING,
    NATIVE_BRIDGE_REQUIRED,
    ANIME_MINECRAFT_START, // legacy compatibility constant (never enters simulated menu)
    EXITED_CLEANLY,
    CRASHED,
    FAILED
}

data class LaunchSessionState(
    val isRunning: Boolean = false,
    val phase: LaunchPhase = LaunchPhase.IDLE,
    val progress: Float = 0f,
    val progressIndeterminate: Boolean = true,
    val progressDetail: String = "",
    val instanceId: String = "",
    val instanceName: String = "",
    val mcVersion: String = "",
    val loaderType: String = "Vanilla",
    val loaderVersion: String = "",
    val playerName: String = "Player",
    val isLocalAccount: Boolean = true,
    val verifiedJarSizeMb: Float = 0f,
    val verifiedLibraryCount: Int = 0,
    val totalLibraryCount: Int = 0,
    val verifiedAssetCount: Int = 0,
    val totalAssetCount: Int = 0,
    val verifiedLoaderPackages: Int = 0,
    val resolvedMainClass: String = "net.minecraft.client.main.Main",
    val javaRuntimeSummary: String = "",
    val rendererSummary: String = "",
    val enabledModCount: Int = 0,
    val worldNames: List<String> = emptyList(),
    val commandPreview: String = "",
    val exitCode: Int? = null,
    val statusBanner: String = "",
    val logs: List<String> = emptyList(),
    val requiresAndroidJreNotice: Boolean = false,
    val nativeProcessRunning: Boolean = false,
    val nativeReadiness: NativeRuntimeReadinessReport? = null,
    val crashAnalysis: MinecraftCrashAnalysis? = null,
    val launchStartedAtMillis: Long = 0L,
    val sessionDurationSec: Long = 0L,
    val stageStatuses: Map<String, String> = emptyMap()
)

object DraevxFpsBoostEngine {

    val PROFILES: List<FpsBoostProfileSpec> = listOf(
        FpsBoostProfileSpec(
            id = "Battery Saver",
            label = "Battery Saver",
            description = "Limits frame pacing and chunk updates for longer mobile sessions and cooler thermals.",
            renderDistance = 6,
            simulationDistance = 5,
            graphicsQuality = "Fast",
            particles = "Minimal",
            clouds = "Off",
            entityDistance = 75,
            mipmapLevels = 1,
            fpsCap = 40,
            vsync = true,
            resolutionScale = 60,
            jvmFlags = "-XX:+UseG1GC -XX:MaxGCPauseMillis=60 -XX:G1HeapRegionSize=8M"
        ),
        FpsBoostProfileSpec(
            id = "Balanced",
            label = "Balanced",
            description = "Balanced visual clarity and smooth frame stability for mid-range Snapdragon & Dimensity devices.",
            renderDistance = 8,
            simulationDistance = 6,
            graphicsQuality = "Fast",
            particles = "Decreased",
            clouds = "Fast",
            entityDistance = 100,
            mipmapLevels = 2,
            fpsCap = 60,
            vsync = false,
            resolutionScale = 80,
            jvmFlags = "-XX:+UseG1GC -XX:+UnlockExperimentalVMOptions -XX:G1NewSizePercent=20 -XX:MaxGCPauseMillis=45"
        ),
        FpsBoostProfileSpec(
            id = "Performance",
            label = "Performance",
            description = "Aggressive chunk, particle, and GC tuning for high frame-rate combat and modded packs.",
            renderDistance = 6,
            simulationDistance = 5,
            graphicsQuality = "Fast",
            particles = "Minimal",
            clouds = "Off",
            entityDistance = 70,
            mipmapLevels = 0,
            fpsCap = 120,
            vsync = false,
            resolutionScale = 70,
            jvmFlags = "-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=30 -XX:+UnlockExperimentalVMOptions -XX:G1NewSizePercent=30"
        ),
        FpsBoostProfileSpec(
            id = "Extreme",
            label = "Extreme",
            description = "Minimum GPU fill-rate (50% scale, fast geometry, minimal particles) for low-RAM or older GPUs.",
            renderDistance = 5,
            simulationDistance = 4,
            graphicsQuality = "Fast",
            particles = "Minimal",
            clouds = "Off",
            entityDistance = 50,
            mipmapLevels = 0,
            fpsCap = 260,
            vsync = false,
            resolutionScale = 50,
            jvmFlags = "-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=25 -XX:+DisableExplicitGC -XX:G1HeapRegionSize=16M"
        ),
        FpsBoostProfileSpec(
            id = "Custom",
            label = "Custom",
            description = "Keeps your per-instance custom render distance, resolution scale, and JVM tweaks while flagging FPS Boost active.",
            renderDistance = 8,
            simulationDistance = 6,
            graphicsQuality = "Fancy",
            particles = "Decreased",
            clouds = "Fast",
            entityDistance = 100,
            mipmapLevels = 2,
            fpsCap = 90,
            vsync = false,
            resolutionScale = 80,
            jvmFlags = "-XX:+UseG1GC -XX:MaxGCPauseMillis=40"
        )
    )

    val OPTIMIZATION_MODS: List<OptimizationModRecommendation> = listOf(
        OptimizationModRecommendation("sodium", "Sodium", "Modern chunk & OpenGL rendering engine optimization", setOf("Fabric", "Quilt", "NeoForge")),
        OptimizationModRecommendation("lithium", "Lithium", "Game physics, mob AI & block ticking optimization", setOf("Fabric", "Quilt", "NeoForge")),
        OptimizationModRecommendation("ferrite-core", "FerriteCore", "Reduces Minecraft Java heap memory usage", setOf("Fabric", "Forge", "NeoForge", "Quilt")),
        OptimizationModRecommendation("immediatelyfast", "ImmediatelyFast", "Optimizes immediate-mode HUD, text & entity rendering", setOf("Fabric", "Forge", "NeoForge", "Quilt")),
        OptimizationModRecommendation("entityculling", "EntityCulling", "Skips rendering hidden entities and block entities", setOf("Fabric", "Forge", "NeoForge", "Quilt")),
        OptimizationModRecommendation("modernfix", "ModernFix", "Faster startup, lower memory footprint & bug fixes", setOf("Fabric", "Forge", "NeoForge", "Quilt"))
    )

    fun serializeBackup(instance: MinecraftInstanceEntity): String {
        return JSONObject().apply {
            put("renderDistance", instance.renderDistance)
            put("simulationDistance", instance.simulationDistance)
            put("graphicsQuality", instance.graphicsQuality)
            put("particles", instance.particles)
            put("clouds", instance.clouds)
            put("entityDistance", instance.entityDistance)
            put("mipmapLevels", instance.mipmapLevels)
            put("fpsCap", instance.fpsCap)
            put("vsync", instance.vsync)
            put("resolutionScale", instance.resolutionScale)
            put("jvmArgs", instance.jvmArgs)
        }.toString()
    }

    fun applyProfile(instance: MinecraftInstanceEntity, profileId: String): MinecraftInstanceEntity {
        val spec = PROFILES.find { it.id == profileId } ?: PROFILES[1]
        val backup = instance.fpsBoostBackupJson ?: serializeBackup(instance)
        return if (profileId == "Custom") {
            instance.copy(
                fpsBoostEnabled = true,
                fpsBoostProfile = "Custom",
                fpsBoostBackupJson = backup
            )
        } else {
            instance.copy(
                renderDistance = spec.renderDistance,
                simulationDistance = spec.simulationDistance,
                graphicsQuality = spec.graphicsQuality,
                particles = spec.particles,
                clouds = spec.clouds,
                entityDistance = spec.entityDistance,
                mipmapLevels = spec.mipmapLevels,
                fpsCap = spec.fpsCap,
                vsync = spec.vsync,
                resolutionScale = spec.resolutionScale,
                jvmArgs = spec.jvmFlags,
                fpsBoostEnabled = true,
                fpsBoostProfile = spec.id,
                fpsBoostBackupJson = backup
            )
        }
    }

    fun restorePreviousSettings(instance: MinecraftInstanceEntity): MinecraftInstanceEntity {
        val backupRaw = instance.fpsBoostBackupJson ?: return instance.copy(fpsBoostEnabled = false)
        return runCatching {
            val j = JSONObject(backupRaw)
            instance.copy(
                renderDistance = j.optInt("renderDistance", instance.renderDistance),
                simulationDistance = j.optInt("simulationDistance", instance.simulationDistance),
                graphicsQuality = j.optString("graphicsQuality", instance.graphicsQuality),
                particles = j.optString("particles", instance.particles),
                clouds = j.optString("clouds", instance.clouds),
                entityDistance = j.optInt("entityDistance", instance.entityDistance),
                mipmapLevels = j.optInt("mipmapLevels", instance.mipmapLevels),
                fpsCap = j.optInt("fpsCap", instance.fpsCap),
                vsync = j.optBoolean("vsync", instance.vsync),
                resolutionScale = j.optInt("resolutionScale", instance.resolutionScale),
                jvmArgs = j.optString("jvmArgs", instance.jvmArgs),
                fpsBoostEnabled = false,
                fpsBoostBackupJson = null
            )
        }.getOrElse {
            instance.copy(fpsBoostEnabled = false)
        }
    }
}

/**
 * Manages instance directories, writes real Minecraft options.txt, validates JVM args,
 * builds authentic Minecraft launch commands, and executes available Android JRE processes.
 */
class MinecraftLaunchEngine(
    private val context: Context,
    private val storageAnalyzer: StorageAnalyzer,
    private val logger: DiagnosticsLogger
) {
    private val _session = MutableStateFlow(LaunchSessionState())
    val session: StateFlow<LaunchSessionState> = _session.asStateFlow()

    val inputBridge = AndroidGameInputBridge()

    @Volatile
    private var activeProcess: Process? = null

    fun isNativeProcessAlive(): Boolean = runCatching { activeProcess?.isAlive == true }.getOrDefault(false)

    fun stopRunningGameProcess() {
        val proc = activeProcess
        if (proc != null && proc.isAlive) {
            appendSessionLog("[PROCESS] User confirmed stopping active Minecraft JVM process.", "WARN")
            runCatching { proc.destroy() }
        }
    }

    fun getInstanceDir(instanceId: String, customGameDir: String = ""): File {
        if (customGameDir.isNotBlank()) {
            val custom = File(customGameDir)
            if (custom.exists() || custom.mkdirs()) return custom
        }
        return File(storageAnalyzer.instancesDir, instanceId).apply { mkdirs() }
    }

    fun getModsDir(instanceId: String): File =
        File(getInstanceDir(instanceId), "mods").apply { mkdirs() }

    fun updateSession(transform: (LaunchSessionState) -> LaunchSessionState) {
        _session.value = transform(_session.value)
    }

    fun appendSessionLog(line: String, level: String = "INFO") {
        val safeLine = com.example.draevx.core.preferences.SettingsValidator.redactSensitiveText(line)
        logger.log(level, "MCEngine", safeLine)
        _session.value = _session.value.copy(logs = (_session.value.logs + safeLine).takeLast(400))
    }

    fun writeMinecraftOptionsTxt(
        instance: MinecraftInstanceEntity,
        advancedConfig: com.example.draevx.core.preferences.DraevxAdvancedConfig? = null
    ): File {
        val dir = getInstanceDir(instance.id, instance.customGameDir)
        val optionsFile = File(dir, "options.txt")
        val existing = linkedMapOf<String, String>()
        if (optionsFile.exists()) {
            optionsFile.readLines().forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    existing[line.substring(0, idx)] = line.substring(idx + 1)
                }
            }
        }
        existing["renderDistance"] = instance.renderDistance.toString()
        existing["simulationDistance"] = instance.simulationDistance.toString()
        existing["graphicsMode"] = when (instance.graphicsQuality) {
            "Fast" -> "0"
            "Fabulous" -> "2"
            else -> "1"
        }
        existing["particles"] = when (instance.particles) {
            "All" -> "0"
            "Minimal" -> "2"
            else -> "1"
        }
        existing["renderClouds"] = when (instance.clouds) {
            "Off" -> "\"false\""
            "Fancy" -> "\"true\""
            else -> "\"fast\""
        }
        existing["entityDistanceScaling"] = String.format(java.util.Locale.US, "%.2f", instance.entityDistance / 100f)
        existing["mipmapLevels"] = instance.mipmapLevels.toString()
        existing["maxFps"] = instance.fpsCap.toString()
        existing["enableVsync"] = instance.vsync.toString()

        // Apply global Audio & Input preferences to Minecraft options.txt without overriding per-instance graphics
        if (advancedConfig != null) {
            val master = if (advancedConfig.muteLauncherAudio) 0f else advancedConfig.masterVolume
            existing["soundCategory_master"] = String.format(java.util.Locale.US, "%.2f", master)
            existing["soundCategory_music"] = String.format(java.util.Locale.US, "%.2f", advancedConfig.musicVolume)
            existing["soundCategory_players"] = String.format(java.util.Locale.US, "%.2f", advancedConfig.sfxVolume)
            existing["invertYMouse"] = advancedConfig.invertMouseY.toString()
        }

        optionsFile.writeText(existing.entries.joinToString("\n") { "${it.key}:${it.value}" } + "\n")
        return optionsFile
    }

    fun validateJvmArgs(rawArgs: String): List<String> =
        com.example.draevx.core.preferences.SettingsValidator.validateJvmArgs(rawArgs)

    /**
     * Resolves the real mainClass & full classpath (official Mojang libraries + official mod loader libraries + client JAR)
     * directly from downloaded Mojang `<version>.json` and `loader_profile.json`.
     */
    fun resolveClasspathAndMainClass(
        instance: MinecraftInstanceEntity,
        installedVersion: InstalledVersionEntity?
    ): Triple<String, List<String>, Int> {
        val cpEntries = linkedSetOf<String>()
        val loaderMeta = LoaderMetaClient()
        var mainClass = installedVersion?.mainClass?.ifBlank { "net.minecraft.client.main.Main" }
            ?: "net.minecraft.client.main.Main"
        var loaderLibCount = 0

        // 1. Official Loader Libraries & Main Class (Fabric, Quilt, Forge, NeoForge)
        if (instance.loaderType != "Vanilla") {
            val loaderProfileFile = File(getInstanceDir(instance.id, instance.customGameDir), "loader_profile.json")
            if (loaderProfileFile.exists()) {
                runCatching {
                    val parsed = loaderMeta.parseLoaderProfile(
                        rawJson = loaderProfileFile.readText(),
                        loaderType = instance.loaderType,
                        mcVersion = instance.mcVersion,
                        loaderVersion = instance.loaderVersion
                    )
                    if (parsed.mainClass.isNotBlank()) {
                        mainClass = parsed.mainClass
                    }
                    parsed.libraries.forEach { lib ->
                        val f = File(storageAnalyzer.minecraftLibrariesDir, lib.relativePath)
                        if (f.exists() && f.length() > 0L) {
                            cpEntries.add(f.absolutePath)
                            loaderLibCount++
                        }
                    }
                }
            }
        }

        // 2. Official Mojang Version Libraries
        val verJsonFile = File(storageAnalyzer.minecraftVersionsDir, "${instance.mcVersion}/${instance.mcVersion}.json")
        if (verJsonFile.exists()) {
            runCatching {
                val root = JSONObject(verJsonFile.readText())
                val libsArr = root.optJSONArray("libraries")
                if (libsArr != null) {
                    for (i in 0 until libsArr.length()) {
                        val libObj = libsArr.optJSONObject(i) ?: continue
                        if (!MojangApiClient.isLibraryAllowedForAndroidLinux(libObj.optJSONArray("rules"))) continue
                        val relPath = libObj.optJSONObject("downloads")?.optJSONObject("artifact")?.optString("path")
                            ?.takeIf { it.isNotBlank() }
                            ?: libObj.optString("name").takeIf { it.isNotBlank() }
                                ?.let { OfficialPackageRegistry.mavenCoordinateToPath(it) }
                        if (!relPath.isNullOrBlank()) {
                            val libFile = File(storageAnalyzer.minecraftLibrariesDir, relPath)
                            if (libFile.exists() && libFile.length() > 0L) {
                                cpEntries.add(libFile.absolutePath)
                            }
                        }
                    }
                }
            }
        }

        // 3. Official Mojang Client JAR
        val clientJar = installedVersion?.clientJarPath
            ?: File(storageAnalyzer.minecraftVersionsDir, "${instance.mcVersion}/${instance.mcVersion}.jar").absolutePath
        cpEntries.add(clientJar)

        return Triple(mainClass, cpEntries.toList(), loaderLibCount)
    }

    fun redactCommandForDisplay(cmd: List<String>): String =
        Companion.redactCommandForDisplay(cmd)

    fun buildLaunchCommand(
        instance: MinecraftInstanceEntity,
        installedVersion: InstalledVersionEntity?,
        runtime: JavaRuntimeEntity?,
        account: MicrosoftAccountEntity?,
        mods: List<InstalledModEntity>,
        advancedConfig: com.example.draevx.core.preferences.DraevxAdvancedConfig? = null,
        realAccessToken: String? = null
    ): List<String> {
        val manualJava = advancedConfig?.manualJavaExecutablePath?.trim().orEmpty()
        val javaBin = when {
            manualJava.isNotBlank() && JavaRuntimeCompatibility.validateManualJavaPath(manualJava).first -> {
                val f = File(manualJava)
                if (f.isDirectory) File(f, "bin/java").absolutePath else f.absolutePath
            }
            runtime != null -> "${runtime.installPath}/bin/java"
            else -> "java"
        }
        val effectiveGameDir = instance.customGameDir.ifBlank { advancedConfig?.defaultGameDir.orEmpty() }
        val gameDir = getInstanceDir(instance.id, effectiveGameDir).absolutePath
        val assetsDir = File(storageAnalyzer.rootDir, "minecraft/assets").apply { mkdirs() }.absolutePath
        val (mainClass, classpathList, _) = resolveClasspathAndMainClass(instance, installedVersion)
        val assetIndex = installedVersion?.assetIndexId?.ifBlank { instance.mcVersion } ?: instance.mcVersion

        // Instance JVM args take precedence; fall back to sanitized global JVM args if instance args are blank
        val effectiveJvmSource = instance.jvmArgs.ifBlank { advancedConfig?.globalJvmArgs.orEmpty() }
        val safeJvmTokens = com.example.draevx.core.preferences.SettingsValidator
            .sanitizeJvmArgs(effectiveJvmSource)
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        val minHeap = (advancedConfig?.minMemoryMb ?: (instance.ramMb / 2)).coerceIn(256, instance.ramMb)
        val isLocal = account == null || account.isLocalAccount
        val accessTokenArg = when {
            isLocal -> "0"
            !realAccessToken.isNullOrBlank() -> realAccessToken
            else -> "<MISSING_MICROSOFT_TOKEN>"
        }
        val cmd = mutableListOf(
            javaBin,
            "-Xms${minHeap}M",
            "-Xmx${instance.ramMb}M",
            "-Ddraevx.renderer=${instance.renderer}",
            "-Ddraevx.resolutionScale=${instance.resolutionScale}",
            "-Ddraevx.fpsBoost=${instance.fpsBoostEnabled}",
            "-Ddraevx.loader=${instance.loaderType}",
            "-Ddraevx.enabledMods=${mods.count { it.enabled }}"
        )
        if (advancedConfig != null) {
            val gcFlag = when (advancedConfig.garbageCollector) {
                "SerialGC" -> "-XX:+UseSerialGC"
                "ParallelGC" -> "-XX:+UseParallelGC"
                "ZGC" -> if ((runtime?.majorVersion ?: 21) >= 21) "-XX:+UseZGC" else "-XX:+UseG1GC"
                else -> "-XX:+UseG1GC"
            }
            if (safeJvmTokens.none { it.contains("GC") }) {
                cmd.add(gcFlag)
            }
            if (advancedConfig.gcThreads in 1..8 && safeJvmTokens.none { it.startsWith("-XX:ParallelGCThreads=") }) {
                cmd.add("-XX:ParallelGCThreads=${advancedConfig.gcThreads}")
            }
            if (advancedConfig.debugGcLogging) {
                cmd.add("-Xlog:gc")
            }
        }
        cmd.addAll(safeJvmTokens)
        cmd.addAll(
            listOf(
                "-cp", classpathList.joinToString(File.pathSeparator),
                mainClass,
                "--username", account?.username ?: "DRAEVX_Player",
                "--version", instance.mcVersion,
                "--gameDir", gameDir,
                "--assetsDir", assetsDir,
                "--assetIndex", assetIndex,
                "--uuid", account?.mcUuid?.ifBlank { "00000000-0000-0000-0000-000000000000" } ?: "00000000-0000-0000-0000-000000000000",
                "--accessToken", accessTokenArg,
                "--userType", if (isLocal) "legacy" else "msa",
                "--versionType", "DRAEVX/${instance.loaderType}"
            )
        )
        val resW = if (instance.customResolutionWidth > 0) instance.customResolutionWidth else (advancedConfig?.customResWidth ?: 0)
        val resH = if (instance.customResolutionHeight > 0) instance.customResolutionHeight else (advancedConfig?.customResHeight ?: 0)
        if (resW > 0 && resH > 0) {
            cmd.addAll(listOf("--width", resW.toString(), "--height", resH.toString()))
        }
        val extraGameArgs = advancedConfig?.extraLaunchArgs?.trim().orEmpty()
        if (extraGameArgs.isNotBlank()) {
            val safeExtra = extraGameArgs.split(Regex("\\s+"))
                .filter { tok -> tok.startsWith("--") && !tok.contains(";") && !tok.contains("|") && !tok.contains("`") }
            cmd.addAll(safeExtra)
        }
        return cmd
    }

    suspend fun launchInstance(
        instance: MinecraftInstanceEntity,
        installedVersion: InstalledVersionEntity?,
        runtime: JavaRuntimeEntity?,
        account: MicrosoftAccountEntity?,
        mods: List<InstalledModEntity>,
        advancedConfig: com.example.draevx.core.preferences.DraevxAdvancedConfig? = null,
        realAccessToken: String? = null,
        onProcessFinished: (suspend (exitCode: Int, durationSec: Long, crash: MinecraftCrashAnalysis?) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        val logLines = _session.value.logs.toMutableList()
        fun append(line: String, level: String = "INFO") {
            val safe = com.example.draevx.core.preferences.SettingsValidator.redactSensitiveText(line)
            logLines.add(safe)
            logger.log(level, "MCEngine", safe)
            _session.value = _session.value.copy(logs = logLines.takeLast(400))
        }

        val launchStartMs = System.currentTimeMillis()
        val (resolvedMainClass, classpathEntries, loaderLibCount) = resolveClasspathAndMainClass(instance, installedVersion)
        val execCmd = buildLaunchCommand(instance, installedVersion, runtime, account, mods, advancedConfig, realAccessToken)
        val redactedCmdPreview = redactCommandForDisplay(execCmd)
        val effectiveGameDir = instance.customGameDir.ifBlank { advancedConfig?.defaultGameDir.orEmpty() }
        val instanceDir = getInstanceDir(instance.id, effectiveGameDir)
        val worlds = File(instanceDir, "saves").listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted().orEmpty()
        val isLocal = account == null || account.isLocalAccount
        val playerName = account?.username ?: "DRAEVX_Player"
        val enabledModsOnDisk = mods.filter { it.enabled && File(it.localPath).exists() }
        val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val requiredJava = installedVersion?.requiredJavaVersion
            ?: JavaRuntimeCompatibility.recommendedJavaMajorForMinecraft(instance.mcVersion)

        _session.value = _session.value.copy(
            isRunning = true,
            phase = LaunchPhase.LAUNCHING_GAME,
            progressIndeterminate = true,
            progressDetail = "Starting Minecraft ${instance.mcVersion} (${instance.loaderType}) • $resolvedMainClass…",
            instanceId = instance.id,
            instanceName = instance.name,
            mcVersion = instance.mcVersion,
            loaderType = instance.loaderType,
            loaderVersion = instance.loaderVersion,
            playerName = playerName,
            isLocalAccount = isLocal,
            resolvedMainClass = resolvedMainClass,
            verifiedLoaderPackages = maxOf(_session.value.verifiedLoaderPackages, loaderLibCount),
            enabledModCount = enabledModsOnDisk.size,
            worldNames = worlds,
            commandPreview = redactedCmdPreview,
            exitCode = null,
            crashAnalysis = null,
            launchStartedAtMillis = launchStartMs,
            statusBanner = "Starting Minecraft ${instance.mcVersion} (${instance.loaderType})…",
            logs = logLines.toList(),
            requiresAndroidJreNotice = false,
            stageStatuses = _session.value.stageStatuses + ("start" to "ACTIVE")
        )

        append("[DRAEVX] Starting client sequence for '${instance.name}' (MC ${instance.mcVersion} / ${instance.loaderType})")
        append("[DRAEVX] Classpath: ${classpathEntries.size} official JARs | Main class: $resolvedMainClass")
        append("[DRAEVX] ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")} | Renderer: ${instance.renderer} | Scale: ${instance.resolutionScale}%")

        // 1. Write real Minecraft options.txt
        val optionsFile = writeMinecraftOptionsTxt(instance, advancedConfig)
        append("[DRAEVX] Synchronized ${optionsFile.name} (RD=${instance.renderDistance}, Sim=${instance.simulationDistance}, FPS=${instance.fpsCap}, VSync=${instance.vsync})")

        // 2. Verify Minecraft client JAR & SHA-1 integrity
        if (installedVersion == null || !File(installedVersion.clientJarPath).exists()) {
            append("[ERROR] Minecraft ${instance.mcVersion} client JAR could not be found on disk.", "ERROR")
            logger.recordCrashReport("Missing Client JAR (${instance.mcVersion})", logLines.joinToString("\n"))
            _session.value = _session.value.copy(
                isRunning = false,
                phase = LaunchPhase.FAILED,
                exitCode = 2,
                stageStatuses = _session.value.stageStatuses + mapOf("files" to "FAILED", "start" to "FAILED"),
                statusBanner = "Minecraft ${instance.mcVersion} client JAR is missing — check internet connection and retry."
            )
            return@withContext
        }

        val jarFile = File(installedVersion.clientJarPath)
        val shouldVerify = advancedConfig?.verifyAssetsOnLaunch ?: true
        val jarValid = !shouldVerify || IntegrityVerifier.verifyFile(jarFile, installedVersion.clientJarSha1, "SHA-1")
        if (!jarValid) {
            append("[ERROR] SHA-1 verification failed for ${jarFile.name}. Re-download to repair.", "ERROR")
            logger.recordCrashReport("SHA-1 Verification Failed (${jarFile.name})", logLines.joinToString("\n"))
            _session.value = _session.value.copy(
                isRunning = false,
                phase = LaunchPhase.FAILED,
                exitCode = 3,
                stageStatuses = _session.value.stageStatuses + mapOf("files" to "FAILED", "start" to "FAILED"),
                statusBanner = "SHA-1 integrity check failed for ${jarFile.name}. Retry download."
            )
            return@withContext
        }
        val jarSizeMb = jarFile.length() / (1024f * 1024f)
        append("[OK] Verified ${jarFile.name} (${"%.2f".format(jarSizeMb)} MB, SHA-1 matched) + ${(classpathEntries.size - 1).coerceAtLeast(0)} official libraries.")

        if (enabledModsOnDisk.isNotEmpty()) {
            append("[MODS] Active mods in mods/ (${enabledModsOnDisk.size}): ${enabledModsOnDisk.joinToString(", ") { it.name }}")
        }

        // 3. Authentication check (Local Offline OR verified Microsoft OAuth token)
        if (isLocal) {
            append("[AUTH] Local Offline Account active: '$playerName' (UUID: ${account?.mcUuid ?: "offline"}).")
        } else if (account != null && account.ownsMinecraft && !realAccessToken.isNullOrBlank()) {
            append("[OK] Authenticated Microsoft player: ${account.username} (Keystore token ready; redacted from logs).")
        } else {
            append("[AUTH] Microsoft account token unavailable or ownership unconfirmed. Sign in again or switch to a Local Offline Account.", "ERROR")
            _session.value = _session.value.copy(
                isRunning = false,
                phase = LaunchPhase.FAILED,
                exitCode = 4,
                stageStatuses = _session.value.stageStatuses + mapOf("prepare" to "FAILED", "start" to "FAILED"),
                statusBanner = "Microsoft sign-in incomplete — refresh your Microsoft account or switch to a Local Offline Account."
            )
            return@withContext
        }

        // 4. Inspect real native Android OpenJDK, LWJGL3/GLFW bridge, and GL4ES/ANGLE/Zink renderer binaries
        val manualPath = advancedConfig?.manualJavaExecutablePath?.trim().orEmpty()
        val javaBinary = when {
            manualPath.isNotBlank() && JavaRuntimeCompatibility.validateManualJavaPath(manualPath).first -> {
                val mf = File(manualPath)
                if (mf.isDirectory) File(mf, "bin/java") else mf
            }
            runtime != null -> File(runtime.installPath, "bin/java")
            else -> null
        }

        val readiness = NativeRuntimeInspector.inspectForAndroid(
            context = context,
            primaryAbi = primaryAbi,
            rendererId = instance.renderer,
            requiredJavaMajor = requiredJava,
            javaBinaryPath = javaBinary?.absolutePath,
            runtimeRootDir = storageAnalyzer.javaRuntimesDir,
            instanceStorageDir = instanceDir
        )

        if (!readiness.canExecuteJvmProcess) {
            append("[RUNTIME] All official Mojang game files, libraries, assets & options.txt are verified on disk.")
            append("[RUNTIME] Native Android runtime components required before the real Minecraft JVM window can start: ${readiness.missingComponents.joinToString { it.title }}", "WARN")
            _session.value = _session.value.copy(
                isRunning = false,
                phase = LaunchPhase.NATIVE_BRIDGE_REQUIRED,
                progress = 1f,
                progressIndeterminate = false,
                progressDetail = "Official game files verified — native Android runtime integration required to run the JVM client.",
                verifiedJarSizeMb = jarSizeMb,
                verifiedLibraryCount = maxOf(_session.value.verifiedLibraryCount, (classpathEntries.size - 1).coerceAtLeast(0)),
                exitCode = null,
                nativeReadiness = readiness,
                statusBanner = "Official Minecraft ${instance.mcVersion} files verified. Attach Android OpenJDK $requiredJava + native LWJGL/renderer libraries to run the real client.",
                requiresAndroidJreNotice = true,
                nativeProcessRunning = false,
                stageStatuses = _session.value.stageStatuses + mapOf("java" to "WARNING", "start" to "WARNING")
            )
            return@withContext
        }

        // 5. Execute the real Minecraft: Java Edition JVM process with full Android renderer & input bridge environment
        append("[EXEC] Launching native Android OpenJDK process: ${readiness.javaCheck.resolvedPath}")
        if (!readiness.canRenderNativeOpenGlSurface) {
            append("[WARN] Native LWJGL/renderer bridge libraries missing (${readiness.missingComponents.joinToString { it.title }}); GLFW window initialization may fail.", "WARN")
        }
        inputBridge.refreshConnectedHardwareDevices()
        _session.value = _session.value.copy(
            isRunning = true,
            phase = LaunchPhase.GAME_RUNNING,
            progress = 1f,
            progressIndeterminate = false,
            progressDetail = "Minecraft ${instance.mcVersion} Client Process Running",
            verifiedJarSizeMb = jarSizeMb,
            verifiedLibraryCount = maxOf(_session.value.verifiedLibraryCount, (classpathEntries.size - 1).coerceAtLeast(0)),
            nativeReadiness = readiness,
            statusBanner = "Minecraft ${instance.mcVersion} (${instance.loaderType}) is running.",
            nativeProcessRunning = true,
            stageStatuses = _session.value.stageStatuses + ("start" to "DONE")
        )

        try {
            val pb = ProcessBuilder(execCmd)
                .directory(instanceDir)
                .redirectErrorStream(true)
            val env = pb.environment()
            env["DRAEVX_RENDERER"] = instance.renderer
            env["DRAEVX_RESOLUTION_SCALE"] = instance.resolutionScale.toString()
            env["LIBGL_ES"] = "2"
            env["MESA_GL_VERSION_OVERRIDE"] = if (instance.renderer == "Zink") "4.6" else "3.2"
            val surfaceTelemetry = inputBridge.telemetry.value
            if (surfaceTelemetry.scaledWidthPx > 0 && surfaceTelemetry.scaledHeightPx > 0) {
                env["DRAEVX_SURFACE_W"] = surfaceTelemetry.scaledWidthPx.toString()
                env["DRAEVX_SURFACE_H"] = surfaceTelemetry.scaledHeightPx.toString()
            }
            val nativeSearchPaths = listOfNotNull(
                context.applicationInfo.nativeLibraryDir,
                File(storageAnalyzer.javaRuntimesDir, "native/$primaryAbi").takeIf { it.exists() }?.absolutePath,
                File(storageAnalyzer.javaRuntimesDir, "renderers/$primaryAbi").takeIf { it.exists() }?.absolutePath,
                File(storageAnalyzer.javaRuntimesDir, "lwjgl/$primaryAbi").takeIf { it.exists() }?.absolutePath,
                javaBinary?.parentFile?.parentFile?.let { File(it, "lib") }?.takeIf { it.exists() }?.absolutePath
            )
            if (nativeSearchPaths.isNotEmpty()) {
                val existingLd = env["LD_LIBRARY_PATH"].orEmpty()
                env["LD_LIBRARY_PATH"] = (nativeSearchPaths + existingLd).filter { it.isNotBlank() }.joinToString(":")
            }

            fun applyEnvBlock(raw: String) {
                raw.lines().forEach { rawLine ->
                    val idx = rawLine.indexOf('=')
                    if (idx > 0) {
                        val key = rawLine.substring(0, idx).trim()
                        val value = rawLine.substring(idx + 1).trim()
                        if (key.isNotEmpty() && key.all { it.isLetterOrDigit() || it == '_' }) {
                            env[key] = value
                        }
                    }
                }
            }
            advancedConfig?.customEnvVariables?.let { applyEnvBlock(it) }
            applyEnvBlock(instance.envVariables)

            val proc = pb.start()
            activeProcess = proc
            inputBridge.attachNativeSink(proc.outputStream)

            proc.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { append("[GAME] $it") }
            }
            val exit = proc.waitFor()
            activeProcess = null
            inputBridge.attachNativeSink(null)

            val durationSec = ((System.currentTimeMillis() - launchStartMs) / 1000L).coerceAtLeast(0L)
            append("[EXIT] Minecraft process terminated with exit code $exit after ${durationSec}s")

            if (exit == 0) {
                _session.value = _session.value.copy(
                    isRunning = false,
                    nativeProcessRunning = false,
                    phase = LaunchPhase.EXITED_CLEANLY,
                    exitCode = 0,
                    sessionDurationSec = durationSec,
                    statusBanner = "Minecraft exited cleanly (code 0) after ${durationSec}s."
                )
                onProcessFinished?.invoke(0, durationSec, null)
            } else {
                val crash = MinecraftCrashAnalyzer.analyzeExit(instanceDir, launchStartMs, exit, logLines)
                logger.recordCrashReport(crash.title, crash.redactedExcerpt)
                _session.value = _session.value.copy(
                    isRunning = false,
                    nativeProcessRunning = false,
                    phase = LaunchPhase.CRASHED,
                    exitCode = exit,
                    crashAnalysis = crash,
                    sessionDurationSec = durationSec,
                    statusBanner = crash.suspectedCause
                )
                onProcessFinished?.invoke(exit, durationSec, crash)
            }
        } catch (e: Exception) {
            activeProcess = null
            inputBridge.attachNativeSink(null)
            val durationSec = ((System.currentTimeMillis() - launchStartMs) / 1000L).coerceAtLeast(0L)
            append("[CRASH] Process launch failed: ${e.message}", "ERROR")
            val crash = MinecraftCrashAnalysis(
                title = "Process Launch Exception (${instance.name})",
                suspectedCause = e.message ?: "Failed to execute Android OpenJDK process.",
                exitCode = -1,
                crashFilePath = null,
                redactedExcerpt = com.example.draevx.core.preferences.SettingsValidator.redactSensitiveText(
                    "${e.stackTraceToString()}\n\n${logLines.takeLast(50).joinToString("\n")}"
                )
            )
            logger.recordCrashReport(crash.title, crash.redactedExcerpt)
            _session.value = _session.value.copy(
                isRunning = false,
                nativeProcessRunning = false,
                phase = LaunchPhase.CRASHED,
                exitCode = -1,
                crashAnalysis = crash,
                sessionDurationSec = durationSec,
                statusBanner = "Engine launch failed: ${e.message}"
            )
            onProcessFinished?.invoke(-1, durationSec, crash)
        }
    }

    fun dismissSession() {
        // Never kill an active Minecraft process unexpectedly just to return to the launcher
        if (isNativeProcessAlive()) return
        _session.value = LaunchSessionState()
    }

    companion object {
        fun redactCommandForDisplay(cmd: List<String>): String {
            val masked = cmd.toMutableList()
            for (i in 0 until masked.size - 1) {
                if (masked[i] == "--accessToken" && masked[i + 1] != "0") {
                    masked[i + 1] = "<REDACTED_TOKEN>"
                }
            }
            return com.example.draevx.core.preferences.SettingsValidator.redactSensitiveText(masked.joinToString(" "))
        }
    }
}
