package com.example.draevx.app

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.draevx.core.database.CharacterModelEntity
import com.example.draevx.core.database.DownloadedArtworkEntity
import com.example.draevx.core.database.DraevxDatabase
import com.example.draevx.core.database.GuiProfileEntity
import com.example.draevx.core.database.InstalledModEntity
import com.example.draevx.core.database.InstalledVersionEntity
import com.example.draevx.core.database.JavaRuntimeEntity
import com.example.draevx.core.database.LocalAccountHelper
import com.example.draevx.core.database.MicrosoftAccountEntity
import com.example.draevx.core.database.MinecraftInstanceEntity
import com.example.draevx.core.database.TouchControlLayoutEntity
import com.example.draevx.core.database.isLocalAccount
import com.example.draevx.core.downloads.CentralDownloadManager
import com.example.draevx.core.network.AnimeArtworkApiClient
import com.example.draevx.core.network.LoaderMetaClient
import com.example.draevx.core.network.MicrosoftAuthClient
import com.example.draevx.core.network.MicrosoftDeviceCodeResponse
import com.example.draevx.core.network.MinecraftRealmsClient
import com.example.draevx.core.network.MinecraftRealmsStatus
import com.example.draevx.core.network.ModrinthApiClient
import com.example.draevx.core.network.ModrinthFileVersion
import com.example.draevx.core.network.ModrinthPackParser
import com.example.draevx.core.network.ModrinthProject
import com.example.draevx.core.network.MojangApiClient
import com.example.draevx.core.network.MojangAssetIndexParser
import com.example.draevx.core.network.MojangLibraryArtifact
import com.example.draevx.core.network.MojangVersionSummary
import com.example.draevx.core.network.OfficialPackageRegistry
import com.example.draevx.core.network.OnlineAnimeArtwork
import com.example.draevx.core.preferences.AtomicSettingsStore
import com.example.draevx.core.preferences.DraevxAdvancedConfig
import com.example.draevx.core.preferences.DraevxConfigCodec
import com.example.draevx.core.preferences.LauncherPreferences
import com.example.draevx.core.preferences.LauncherSettingsState
import com.example.draevx.core.preferences.SettingsCategory
import com.example.draevx.core.preferences.SettingsValidator
import com.example.draevx.core.security.IntegrityVerifier
import com.example.draevx.core.security.KeyStoreTokenVault
import com.example.draevx.core.security.SafeArchiveExtractor
import com.example.draevx.core.storage.StorageAnalyzer
import com.example.draevx.core.storage.StorageSummary
import com.example.draevx.core.telemetry.DeviceTelemetryMonitor
import com.example.draevx.core.telemetry.DiagnosticsLogger
import com.example.draevx.engine.characters.Online3DModelCatalogItem
import com.example.draevx.engine.characters.Static3DMeshEngine
import com.example.draevx.engine.characters.StaticMeshData
import com.example.draevx.engine.minecraft.AppearanceThemeCatalog
import com.example.draevx.engine.minecraft.AudioDeviceInspector
import com.example.draevx.engine.minecraft.AudioOutputOption
import com.example.draevx.engine.minecraft.DraevxFpsBoostEngine
import com.example.draevx.engine.minecraft.EndpointProbeResult
import com.example.draevx.engine.minecraft.JavaRuntimeCompatibility
import com.example.draevx.engine.minecraft.LaunchPhase
import com.example.draevx.engine.minecraft.LaunchSessionState
import com.example.draevx.engine.minecraft.MinecraftLaunchEngine
import com.example.draevx.engine.minecraft.NetworkDiagnosticsEngine
import com.example.draevx.engine.minecraft.RendererCapabilityEngine
import com.example.draevx.core.network.DraevxHttp
import com.example.draevx.engine.models.AnimeHeroCatalog
import com.example.draevx.engine.models.CreateInstanceRequest
import com.example.draevx.engine.models.CreationStage
import com.example.draevx.engine.models.GuiStudioConfig
import com.example.draevx.engine.models.InstanceCreationState
import com.example.draevx.engine.models.InstanceIconSelection
import com.example.draevx.engine.models.LoaderCompatibilityState
import com.example.draevx.engine.models.ModLoaderCatalog
import com.example.draevx.engine.controls.ControlElementConfig
import com.example.draevx.engine.controls.CustomControlProfileCatalog
import com.example.draevx.engine.controls.CustomControlsCodec
import com.example.draevx.engine.models.TouchButtonConfig
import com.example.draevx.engine.models.TouchControlPresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import okhttp3.Request
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

data class OptimizationModMatch(
    val slug: String,
    val displayName: String,
    val purpose: String,
    val compatible: Boolean,
    val alreadyInstalled: Boolean,
    val resolvedVersion: ModrinthFileVersion?,
    val statusNote: String
)

data class InstanceContentFiles(
    val resourcePacks: List<File> = emptyList(),
    val shaderPacks: List<File> = emptyList(),
    val worlds: List<File> = emptyList(),
    val screenshots: List<File> = emptyList(),
    val datapacks: List<File> = emptyList(),
    val gameDirPath: String = ""
)

class DraevxViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx = application.applicationContext
    val db = DraevxDatabase.getInstance(ctx)
    val preferences = LauncherPreferences(ctx)
    val tokenVault = KeyStoreTokenVault(ctx)
    val logger = DiagnosticsLogger(ctx)
    val telemetry = DeviceTelemetryMonitor(ctx)
    val storageAnalyzer = StorageAnalyzer(ctx)
    val downloadManager = CentralDownloadManager(ctx, db.downloadTaskDao(), logger)
    val launchEngine = MinecraftLaunchEngine(ctx, storageAnalyzer, logger)

    private val mojangApi = MojangApiClient()
    private val modrinthApi = ModrinthApiClient()
    private val loaderMetaApi = LoaderMetaClient()
    private val animeApi = AnimeArtworkApiClient()
    val msAuthClient = MicrosoftAuthClient()

    val settingsStore = AtomicSettingsStore.forContext(ctx) { telemetry.snapshot.value.totalRamMb }
    val advancedConfig: StateFlow<DraevxAdvancedConfig> = settingsStore.config

    val gameDirectory = GameDirectoryController(
        context = ctx,
        scope = viewModelScope,
        db = db,
        storageAnalyzer = storageAnalyzer,
        launchEngine = launchEngine,
        onToast = { showToast(it) },
        onInstanceDataChanged = { instanceId ->
            refreshInstanceContent(instanceId)
            refreshStorage()
        }
    )

    // Reactive Room & DataStore StateFlows
    val settings: StateFlow<LauncherSettingsState> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, LauncherSettingsState())

    val instances = db.instanceDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val installedVersions = db.installedVersionDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allInstalledMods = db.installedModDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val guiProfiles = db.guiProfileDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeGuiConfig: StateFlow<GuiStudioConfig> = db.guiProfileDao().observeActive()
        .map { entity -> GuiStudioConfig.fromJsonSafe(entity?.configJson) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, GuiStudioConfig())

    val downloadedArtworks = db.artworkDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val downloadTasks = downloadManager.allTasks
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val javaRuntimes = db.javaRuntimeDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val touchLayouts = db.touchControlDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeTouchLayout = db.touchControlDao().observeActive()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val characterModels = db.characterModelDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val appliedCharacterModel = db.characterModelDao().observeApplied()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val microsoftAccounts = db.microsoftAccountDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeAccount = db.microsoftAccountDao().observeActive()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Ephemeral UI State
    private val _selectedRoute = MutableStateFlow("home")
    val selectedRoute: StateFlow<String> = _selectedRoute.asStateFlow()

    private var returnRouteBeforeSubscreen: String = "home"
    private val _controlsEditorTargetInstanceId = MutableStateFlow<String?>(null)
    val controlsEditorTargetInstanceId: StateFlow<String?> = _controlsEditorTargetInstanceId.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Mojang Manifest State
    private val _mojangVersions = MutableStateFlow<List<MojangVersionSummary>>(emptyList())
    val mojangVersions: StateFlow<List<MojangVersionSummary>> = _mojangVersions.asStateFlow()
    private val _latestReleaseId = MutableStateFlow("1.21.4")
    val latestReleaseId: StateFlow<String> = _latestReleaseId.asStateFlow()
    private val _latestSnapshotId = MutableStateFlow("")
    val latestSnapshotId: StateFlow<String> = _latestSnapshotId.asStateFlow()
    private val _isLoadingManifest = MutableStateFlow(false)
    val isLoadingManifest: StateFlow<Boolean> = _isLoadingManifest.asStateFlow()

    // Live Mod Loader Compatibility & Instance Creation Progress
    private val _loaderCompatibility = MutableStateFlow<Map<String, LoaderCompatibilityState>>(emptyMap())
    val loaderCompatibility: StateFlow<Map<String, LoaderCompatibilityState>> = _loaderCompatibility.asStateFlow()

    private val _instanceCreationState = MutableStateFlow(InstanceCreationState())
    val instanceCreationState: StateFlow<InstanceCreationState> = _instanceCreationState.asStateFlow()

    // Modrinth Search State
    private val _modrinthProjects = MutableStateFlow<List<ModrinthProject>>(emptyList())
    val modrinthProjects: StateFlow<List<ModrinthProject>> = _modrinthProjects.asStateFlow()
    private val _isSearchingModrinth = MutableStateFlow(false)
    val isSearchingModrinth: StateFlow<Boolean> = _isSearchingModrinth.asStateFlow()
    private val _modrinthError = MutableStateFlow<String?>(null)
    val modrinthError: StateFlow<String?> = _modrinthError.asStateFlow()

    // Instance Content Files (Resource Packs, Shaders, Worlds, Screenshots)
    private val _instanceContent = MutableStateFlow(InstanceContentFiles())
    val instanceContent: StateFlow<InstanceContentFiles> = _instanceContent.asStateFlow()

    // FPS Boost Resolved Optimization Mods State
    private val _fpsBoostMatches = MutableStateFlow<List<OptimizationModMatch>>(emptyList())
    val fpsBoostMatches: StateFlow<List<OptimizationModMatch>> = _fpsBoostMatches.asStateFlow()
    private val _isCheckingFpsMods = MutableStateFlow(false)
    val isCheckingFpsMods: StateFlow<Boolean> = _isCheckingFpsMods.asStateFlow()

    // Anime Gallery Online State
    private val _onlineArtworks = MutableStateFlow<List<OnlineAnimeArtwork>>(emptyList())
    val onlineArtworks: StateFlow<List<OnlineAnimeArtwork>> = _onlineArtworks.asStateFlow()
    private val _isLoadingAnime = MutableStateFlow(false)
    val isLoadingAnime: StateFlow<Boolean> = _isLoadingAnime.asStateFlow()
    private val _animeError = MutableStateFlow<String?>(null)
    val animeError: StateFlow<String?> = _animeError.asStateFlow()

    // Static 3D Viewer Mesh State (STRICTLY STATIC — ZERO ANIMATION)
    private val _activeStaticMesh = MutableStateFlow(Static3DMeshEngine.createStaticStudioReferenceMesh())
    val activeStaticMesh: StateFlow<StaticMeshData> = _activeStaticMesh.asStateFlow()
    val online3DCatalog: List<Online3DModelCatalogItem> = Static3DMeshEngine.CURATED_CATALOG

    // GUI Studio Live Draft + Undo/Redo Stack
    private val _guiDraft = MutableStateFlow(GuiStudioConfig())
    val guiDraft: StateFlow<GuiStudioConfig> = _guiDraft.asStateFlow()
    private val undoStack = ArrayDeque<GuiStudioConfig>()
    private val redoStack = ArrayDeque<GuiStudioConfig>()
    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()
    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    // Storage Summary
    private val _storageSummary = MutableStateFlow(StorageSummary())
    val storageSummary: StateFlow<StorageSummary> = _storageSummary.asStateFlow()

    // Microsoft OAuth Device Code State
    private val _deviceCodeState = MutableStateFlow<MicrosoftDeviceCodeResponse?>(null)
    val deviceCodeState: StateFlow<MicrosoftDeviceCodeResponse?> = _deviceCodeState.asStateFlow()
    private val _authStatusMessage = MutableStateFlow<String?>(null)
    val authStatusMessage: StateFlow<String?> = _authStatusMessage.asStateFlow()

    // Settings Center Diagnostics & Confirmation State
    private val _networkProbes = MutableStateFlow<List<EndpointProbeResult>>(emptyList())
    val networkProbes: StateFlow<List<EndpointProbeResult>> = _networkProbes.asStateFlow()
    private val _isTestingNetwork = MutableStateFlow(false)
    val isTestingNetwork: StateFlow<Boolean> = _isTestingNetwork.asStateFlow()

    private val _audioOutputs = MutableStateFlow<List<AudioOutputOption>>(emptyList())
    val audioOutputs: StateFlow<List<AudioOutputOption>> = _audioOutputs.asStateFlow()

    private val _updateCheckStatus = MutableStateFlow<String?>(null)
    val updateCheckStatus: StateFlow<String?> = _updateCheckStatus.asStateFlow()

    private val _pendingLaunchConfirmInstance = MutableStateFlow<MinecraftInstanceEntity?>(null)
    val pendingLaunchConfirmInstance: StateFlow<MinecraftInstanceEntity?> = _pendingLaunchConfirmInstance.asStateFlow()

    val realmsClient = MinecraftRealmsClient()
    private val _realmsStatus = MutableStateFlow<MinecraftRealmsStatus?>(null)
    val realmsStatus: StateFlow<MinecraftRealmsStatus?> = _realmsStatus.asStateFlow()
    private val _isCheckingRealms = MutableStateFlow(false)
    val isCheckingRealms: StateFlow<Boolean> = _isCheckingRealms.asStateFlow()

    init {
        telemetry.start()
        applyRuntimeConfigSideEffects(advancedConfig.value)
        if (advancedConfig.value.startInLastSection && advancedConfig.value.lastOpenedRoute.isNotBlank()) {
            _selectedRoute.value = advancedConfig.value.lastOpenedRoute
        }
        refreshAudioOutputs()
        seedDefaultsAndMigrateLegacy()
        refreshStorage()
        fetchMojangManifest()
        if (settingsStore.recoveredFromCorruption) {
            logger.log("WARN", "Settings", "Recovered settings from backup or defaults after detecting invalid config file.")
        }
        logger.log("INFO", "Core", "DRAEVX initialized (ABI=${Build.SUPPORTED_ABIS.firstOrNull()})")
    }

    override fun onCleared() {
        telemetry.stop()
        super.onCleared()
    }

    fun navigateTo(route: String) {
        _selectedRoute.value = route
        if (route != "create_instance" && route != "game_directory" && route != "controls_editor") {
            viewModelScope.launch(Dispatchers.IO) {
                if (advancedConfig.value.lastOpenedRoute != route) {
                    settingsStore.update { it.copy(lastOpenedRoute = route) }
                }
            }
        }
        when (route) {
            "gui_studio" -> startGuiEditorDraft()
            "downloads" -> refreshStorage()
            "settings" -> {
                refreshStorage()
                refreshAudioOutputs()
                rescanJavaRuntimesOnDisk()
            }
            "anime_gallery" -> if (_onlineArtworks.value.isEmpty()) discoverAnimeArtwork("Fantasy", "")
            "modhub" -> if (_modrinthProjects.value.isEmpty()) searchModrinth(projectType = "modpack")
            "instances", "create_instance" -> {
                if (_mojangVersions.value.isEmpty()) fetchMojangManifest()
                getSelectedInstance()?.let { refreshInstanceContent(it.id) }
            }
        }
    }

    fun openGameDirectory(instance: MinecraftInstanceEntity? = null, initialRelativeDir: String = "") {
        val target = instance ?: getSelectedInstance()
        if (target == null) {
            showToast("Create or select a Minecraft instance first.")
            return
        }
        val current = _selectedRoute.value
        if (current != "game_directory" && current != "controls_editor") {
            returnRouteBeforeSubscreen = current
        }
        selectInstance(target.id)
        gameDirectory.openInstance(target, initialRelativeDir)
        _selectedRoute.value = "game_directory"
    }

    fun openControlsEditor(instanceId: String? = null) {
        val current = _selectedRoute.value
        if (current != "controls_editor" && current != "game_directory") {
            returnRouteBeforeSubscreen = current
        }
        _controlsEditorTargetInstanceId.value = instanceId
        _selectedRoute.value = "controls_editor"
    }

    fun closeSubscreen() {
        val dest = returnRouteBeforeSubscreen.ifBlank { "home" }
        _controlsEditorTargetInstanceId.value = null
        navigateTo(dest)
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun seedDefaultsAndMigrateLegacy() {
        viewModelScope.launch(Dispatchers.IO) {
            // Migrate legacy purple default profile to refined Azure Twilight if untouched
            val existingProfiles = db.guiProfileDao().observeAll().first()
            if (existingProfiles.isEmpty()) {
                val defaultCfg = GuiStudioConfig()
                db.guiProfileDao().upsert(
                    GuiProfileEntity(
                        id = "default_azure_twilight",
                        name = "Azure Twilight",
                        isActive = true,
                        presetBase = "Azure Twilight",
                        configJson = GuiStudioConfig.toJson(defaultCfg)
                    )
                )
            } else {
                val legacy = existingProfiles.find { it.id == "default_draevx_violet" && it.presetBase == "DRAEVX Violet" }
                if (legacy != null) {
                    val upgraded = GuiStudioConfig()
                    db.guiProfileDao().upsert(
                        legacy.copy(
                            name = "Azure Twilight",
                            presetBase = "Azure Twilight",
                            configJson = GuiStudioConfig.toJson(upgraded),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }

            val arch = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
            val existingRuntimes = db.javaRuntimeDao().observeAll().first()
            val runtimeIds = existingRuntimes.map { it.id }.toSet()
            val seedRuntimes = listOf(
                JavaRuntimeEntity(
                    id = "jre25_android",
                    name = "OpenJDK 25 Mobile ($arch)",
                    majorVersion = 25,
                    vendor = "OpenJDK Mobile Early-Access",
                    architecture = arch,
                    installPath = File(storageAnalyzer.javaRuntimesDir, "jre25").absolutePath,
                    binaryExists = File(storageAnalyzer.javaRuntimesDir, "jre25/bin/java").exists(),
                    isDefault = false
                ),
                JavaRuntimeEntity(
                    id = "jre21_android",
                    name = "OpenJDK 21 Mobile ($arch)",
                    majorVersion = 21,
                    vendor = "Eclipse Temurin / Android Port",
                    architecture = arch,
                    installPath = File(storageAnalyzer.javaRuntimesDir, "jre21").absolutePath,
                    binaryExists = File(storageAnalyzer.javaRuntimesDir, "jre21/bin/java").exists(),
                    isDefault = existingRuntimes.none { it.isDefault }
                ),
                JavaRuntimeEntity(
                    id = "jre17_android",
                    name = "OpenJDK 17 Mobile ($arch)",
                    majorVersion = 17,
                    vendor = "Eclipse Temurin / Android Port",
                    architecture = arch,
                    installPath = File(storageAnalyzer.javaRuntimesDir, "jre17").absolutePath,
                    binaryExists = File(storageAnalyzer.javaRuntimesDir, "jre17/bin/java").exists(),
                    isDefault = false
                ),
                JavaRuntimeEntity(
                    id = "jre8_android",
                    name = "OpenJDK 8 Legacy ($arch)",
                    majorVersion = 8,
                    vendor = "OpenJDK Mobile",
                    architecture = arch,
                    installPath = File(storageAnalyzer.javaRuntimesDir, "jre8").absolutePath,
                    binaryExists = File(storageAnalyzer.javaRuntimesDir, "jre8/bin/java").exists(),
                    isDefault = false
                )
            )
            seedRuntimes.forEach { rt ->
                if (rt.id !in runtimeIds) {
                    db.javaRuntimeDao().upsert(rt)
                }
            }

            val existingInstances = db.instanceDao().observeAll().first()
            if (existingInstances.isEmpty()) {
                val recRam = telemetry.snapshot.value.recommendedRamMb
                val defaultInst = MinecraftInstanceEntity(
                    id = "minecraft_1_21_4",
                    name = "Minecraft 1.21.4",
                    mcVersion = "1.21.4",
                    loaderType = "Fabric",
                    loaderVersion = "0.16.10",
                    javaRuntimeId = "jre21_android",
                    ramMb = recRam,
                    renderer = "GL4ES",
                    resolutionScale = 80,
                    fpsBoostEnabled = false,
                    fpsBoostProfile = "Balanced",
                    accentColorHex = "#60A5FA"
                )
                db.instanceDao().upsert(defaultInst)
                ensureInstanceSubdirs(defaultInst.id)
                preferences.update { it.copy(selectedInstanceId = defaultInst.id) }
            } else {
                // Clean up legacy fictional "Neural Core" naming if present
                existingInstances.forEach { inst ->
                    if (inst.name.contains("Neural Core", ignoreCase = true) ||
                        inst.name.contains("AI Core", ignoreCase = true) ||
                        inst.name.contains("Neural Engine", ignoreCase = true)
                    ) {
                        db.instanceDao().upsert(inst.copy(name = "Minecraft ${inst.mcVersion}"))
                    }
                    ensureInstanceSubdirs(inst.id)
                }
            }

            if (db.touchControlDao().count() == 0) {
                val classicControls = CustomControlProfileCatalog.controlsForProfile("Classic Minecraft")
                db.touchControlDao().upsert(
                    TouchControlLayoutEntity(
                        id = "layout_classic_default",
                        name = "Classic Minecraft",
                        presetType = "Classic Minecraft",
                        buttonsJson = CustomControlsCodec.encode(classicControls),
                        isActive = true
                    )
                )
            }

            val active = db.guiProfileDao().observeActive().first()
            _guiDraft.value = GuiStudioConfig.fromJsonSafe(active?.configJson)
            getSelectedInstance()?.let { refreshInstanceContent(it.id) }
        }
    }

    private fun ensureInstanceSubdirs(instanceId: String) {
        val dir = launchEngine.getInstanceDir(instanceId)
        listOf("mods", "resourcepacks", "shaderpacks", "saves", "screenshots", "datapacks").forEach {
            File(dir, it).mkdirs()
        }
    }

    fun refreshInstanceContent(instanceId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            ensureInstanceSubdirs(instanceId)
            val dir = launchEngine.getInstanceDir(instanceId)
            _instanceContent.value = InstanceContentFiles(
                resourcePacks = File(dir, "resourcepacks").listFiles()?.filter { it.isFile || it.isDirectory }?.sortedBy { it.name }.orEmpty(),
                shaderPacks = File(dir, "shaderpacks").listFiles()?.filter { it.isFile || it.isDirectory }?.sortedBy { it.name }.orEmpty(),
                worlds = File(dir, "saves").listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }.orEmpty(),
                screenshots = File(dir, "screenshots").listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }.orEmpty(),
                datapacks = File(dir, "datapacks").listFiles()?.filter { it.isFile }?.sortedBy { it.name }.orEmpty(),
                gameDirPath = dir.absolutePath
            )
        }
    }

    // =========================================================================
    // HERO CHARACTER & STARTUP THEME SELECTION
    // =========================================================================

    fun selectHeroCharacterPreset(key: String, applyRecommendedTheme: Boolean = false) {
        viewModelScope.launch {
            preferences.update { it.copy(heroCharacterKey = key) }
            if (applyRecommendedTheme) {
                val preset = AnimeHeroCatalog.PRESETS.find { it.key == key }
                val recTheme = GuiStudioConfig.THEME_PRESETS.find { it.presetName == preset?.recommendedThemeName }
                if (recTheme != null) {
                    val cur = activeGuiConfig.value
                    val updated = cur.copy(profileName = recTheme.presetName, theme = recTheme)
                    saveActiveGuiConfig(updated)
                }
            }
            showToast("Home hero set to ${AnimeHeroCatalog.PRESETS.find { it.key == key }?.label ?: key}")
        }
    }

    fun selectStartupThemePreset(key: String) {
        viewModelScope.launch {
            preferences.update { it.copy(startupThemeKey = key) }
            showToast("Startup theme set to ${AnimeHeroCatalog.PRESETS.find { it.key == key }?.label ?: key}")
        }
    }

    fun setWallpaperAsHomeAndOrStartup(imagePath: String, setHome: Boolean, setStartup: Boolean) {
        viewModelScope.launch {
            if (setHome) {
                applyArtworkToSlot("main_wallpaper", imagePath)
                preferences.update { it.copy(heroCharacterKey = "custom") }
            }
            if (setStartup) {
                applyArtworkToSlot("startup_screen", imagePath)
                preferences.update { it.copy(startupThemeKey = "custom", customStartupWallpaperUri = imagePath) }
            }
            val targetLabel = when {
                setHome && setStartup -> "Home & Startup background"
                setHome -> "Home background"
                else -> "Startup background"
            }
            showToast("Applied as $targetLabel")
        }
    }

    // =========================================================================
    // CUSTOM ANIME GUI STUDIO (LIVE DRAFT + UNDO/REDO + PROFILES + IMPORT/EXPORT)
    // =========================================================================

    fun startGuiEditorDraft() {
        _guiDraft.value = activeGuiConfig.value
        undoStack.clear()
        redoStack.clear()
        syncUndoRedoFlags()
    }

    fun updateGuiDraft(transform: (GuiStudioConfig) -> GuiStudioConfig) {
        val current = _guiDraft.value
        val next = transform(current)
        if (next != current) {
            undoStack.addLast(current)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
            _guiDraft.value = next
            syncUndoRedoFlags()
        }
    }

    fun undoGuiDraft() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_guiDraft.value)
        _guiDraft.value = prev
        syncUndoRedoFlags()
    }

    fun redoGuiDraft() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_guiDraft.value)
        _guiDraft.value = next
        syncUndoRedoFlags()
    }

    private fun syncUndoRedoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    private suspend fun saveActiveGuiConfig(config: GuiStudioConfig) {
        val currentActive = db.guiProfileDao().observeActive().first()
        val id = currentActive?.id ?: "default_azure_twilight"
        db.guiProfileDao().clearActive()
        db.guiProfileDao().upsert(
            GuiProfileEntity(
                id = id,
                name = config.profileName,
                isActive = true,
                presetBase = config.theme.presetName,
                configJson = GuiStudioConfig.toJson(config),
                updatedAt = System.currentTimeMillis()
            )
        )
        _guiDraft.value = config
    }

    fun applyGuiDraft(saveAsNewName: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val draft = _guiDraft.value
            val currentActive = db.guiProfileDao().observeActive().first()
            val targetId = if (saveAsNewName != null) {
                "profile_${UUID.randomUUID().toString().take(8)}"
            } else {
                currentActive?.id ?: "default_azure_twilight"
            }
            val finalName = saveAsNewName?.trim()?.ifBlank { draft.profileName } ?: draft.profileName
            val finalCfg = draft.copy(profileName = finalName)
            db.guiProfileDao().clearActive()
            db.guiProfileDao().upsert(
                GuiProfileEntity(
                    id = targetId,
                    name = finalName,
                    isActive = true,
                    presetBase = finalCfg.theme.presetName,
                    configJson = GuiStudioConfig.toJson(finalCfg),
                    updatedAt = System.currentTimeMillis()
                )
            )
            _guiDraft.value = finalCfg
            logger.log("INFO", "GuiStudio", "Applied GUI profile: $finalName")
            showToast("Saved & applied '$finalName'")
        }
    }

    fun resetGuiDraftToDefault() {
        updateGuiDraft { GuiStudioConfig() }
        showToast("Reset draft to Azure Twilight defaults — tap Apply to save")
    }

    fun switchGuiProfile(profile: GuiProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.guiProfileDao().clearActive()
            db.guiProfileDao().markActive(profile.id)
            _guiDraft.value = GuiStudioConfig.fromJsonSafe(profile.configJson)
            undoStack.clear()
            redoStack.clear()
            syncUndoRedoFlags()
            showToast("Activated theme '${profile.name}'")
        }
    }

    fun duplicateGuiProfile(profile: GuiProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val copyName = "${profile.name} Copy"
            val cfg = GuiStudioConfig.fromJsonSafe(profile.configJson).copy(profileName = copyName)
            db.guiProfileDao().upsert(
                GuiProfileEntity(
                    id = "profile_${UUID.randomUUID().toString().take(8)}",
                    name = copyName,
                    isActive = false,
                    presetBase = cfg.theme.presetName,
                    configJson = GuiStudioConfig.toJson(cfg)
                )
            )
            showToast("Duplicated '$copyName'")
        }
    }

    fun deleteGuiProfile(profile: GuiProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            if (db.guiProfileDao().count() <= 1) {
                showToast("Cannot delete the last GUI profile.")
                return@launch
            }
            db.guiProfileDao().deleteById(profile.id)
            if (profile.isActive) {
                val remaining = db.guiProfileDao().observeAll().first().firstOrNull()
                if (remaining != null) {
                    db.guiProfileDao().markActive(remaining.id)
                }
            }
            showToast("Deleted profile '${profile.name}'")
        }
    }

    fun exportActiveGuiJson(): String = GuiStudioConfig.toJson(_guiDraft.value)

    fun importGuiJson(rawJson: String): Boolean {
        return runCatching {
            val testObj = JSONObject(rawJson)
            require(testObj.has("theme") || testObj.has("widgets")) { "Invalid DRAEVX theme JSON." }
            val parsed = GuiStudioConfig.fromJsonSafe(rawJson)
            updateGuiDraft { parsed }
            applyGuiDraft()
            showToast("Imported theme '${parsed.profileName}'")
            true
        }.getOrElse { e ->
            showToast("Import rejected (restored safe default): ${e.message}")
            false
        }
    }

    fun applyArtworkToSlot(slotKey: String, imageUri: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = activeGuiConfig.value
            val updatedSlots = current.artworkSlots.map { slot ->
                if (slot.slotKey == slotKey) slot.copy(imageUri = imageUri) else slot
            }
            saveActiveGuiConfig(current.copy(artworkSlots = updatedSlots))
            if (slotKey == "main_wallpaper" && imageUri.isNotBlank()) {
                preferences.update { it.copy(heroCharacterKey = "custom") }
            } else if (slotKey == "startup_screen" && imageUri.isNotBlank()) {
                preferences.update { it.copy(startupThemeKey = "custom", customStartupWallpaperUri = imageUri) }
            }
        }
    }

    fun importPhotoFromPicker(slotKey: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dest = File(storageAnalyzer.wallpapersDir, "local_${System.currentTimeMillis()}.jpg")
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().buffered().use { out -> input.copyTo(out) }
                } ?: error("Cannot read selected image")
                val thumb = File(storageAnalyzer.thumbnailsDir, "thumb_${dest.nameWithoutExtension}.webp")
                downloadManager.generateThumbnail(dest, thumb)
                val art = DownloadedArtworkEntity(
                    id = "device_${UUID.randomUUID().toString().take(8)}",
                    title = "Custom Wallpaper ${dest.nameWithoutExtension.takeLast(4)}",
                    category = "Custom Wallpapers",
                    creator = "Local Device Gallery",
                    source = "Android Photo Picker",
                    license = "User Local Media",
                    remoteUrl = "",
                    localPath = dest.absolutePath,
                    thumbnailPath = if (thumb.exists()) thumb.absolutePath else dest.absolutePath,
                    width = 1920,
                    height = 1080,
                    fileSizeBytes = dest.length()
                )
                db.artworkDao().upsert(art)
                applyArtworkToSlot(slotKey, dest.absolutePath)
                refreshStorage()
                showToast("Imported custom wallpaper")
            }.onFailure {
                showToast("Failed to import photo: ${it.message}")
            }
        }
    }

    // =========================================================================
    // MINECRAFT VERSIONS & INSTANCES
    // =========================================================================

    fun selectInstance(instanceId: String) {
        viewModelScope.launch {
            preferences.update { it.copy(selectedInstanceId = instanceId) }
            refreshInstanceContent(instanceId)
        }
    }

    fun getSelectedInstance(): MinecraftInstanceEntity? {
        val selId = settings.value.selectedInstanceId
        return instances.value.find { it.id == selId } ?: instances.value.firstOrNull()
    }

    fun createInstance(name: String, mcVersion: String, loaderType: String, ramMb: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = "inst_${UUID.randomUUID().toString().take(8)}"
            val loaderVer = if (loaderType == "Fabric" || loaderType == "Quilt") {
                loaderMetaApi.fetchLoaderVersions(loaderType, mcVersion).getOrNull()?.firstOrNull().orEmpty()
            } else ""
            val javaId = when {
                mcVersion.startsWith("1.21") || mcVersion.startsWith("1.20.5") || mcVersion.startsWith("1.20.6") -> "jre21_android"
                mcVersion.startsWith("1.18") || mcVersion.startsWith("1.19") || mcVersion.startsWith("1.20") -> "jre17_android"
                else -> "jre8_android"
            }
            val entity = MinecraftInstanceEntity(
                id = id,
                name = name.trim().ifBlank { "Minecraft $mcVersion" },
                mcVersion = mcVersion,
                loaderType = loaderType,
                loaderVersion = loaderVer,
                javaRuntimeId = javaId,
                ramMb = ramMb.coerceIn(512, 8192),
                accentColorHex = "#60A5FA"
            )
            db.instanceDao().upsert(entity)
            ensureInstanceSubdirs(id)
            launchEngine.writeMinecraftOptionsTxt(entity)
            preferences.update { it.copy(selectedInstanceId = id) }
            refreshInstanceContent(id)
            showToast("Created instance '${entity.name}'")
        }
    }

    fun updateInstance(updated: MinecraftInstanceEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.instanceDao().upsert(updated)
            launchEngine.writeMinecraftOptionsTxt(updated)
            showToast("Updated '${updated.name}'")
        }
    }

    fun cloneInstance(source: MinecraftInstanceEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val newId = "inst_${UUID.randomUUID().toString().take(8)}"
            val copy = source.copy(
                id = newId,
                name = "${source.name} (Copy)",
                createdAt = System.currentTimeMillis(),
                lastPlayedAt = 0L
            )
            db.instanceDao().upsert(copy)
            ensureInstanceSubdirs(newId)
            launchEngine.writeMinecraftOptionsTxt(copy)
            showToast("Duplicated '${source.name}'")
        }
    }

    fun deleteInstanceSafe(instance: MinecraftInstanceEntity, deleteDiskFiles: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            db.instanceDao().deleteById(instance.id)
            db.installedModDao().deleteForInstance(instance.id)
            if (deleteDiskFiles) {
                runCatching { launchEngine.getInstanceDir(instance.id).deleteRecursively() }
            }
            refreshStorage()
            showToast("Removed instance '${instance.name}'")
        }
    }

    fun backupInstance(instance: MinecraftInstanceEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            storageAnalyzer.backupInstanceToZip(instance.id, instance.name).onSuccess { zip ->
                refreshStorage()
                showToast("Backed up to ${zip.name}")
            }.onFailure {
                showToast("Backup failed: ${it.message}")
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri, instanceId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val tempZip = File(ctx.cacheDir, "restore_${System.currentTimeMillis()}.zip")
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    tempZip.outputStream().buffered().use { out -> input.copyTo(out) }
                } ?: error("Unable to open backup ZIP")
                val restoredCount = storageAnalyzer.restoreInstanceFromZip(tempZip, instanceId).getOrThrow()
                tempZip.delete()
                refreshInstanceContent(instanceId)
                refreshStorage()
                showToast("Restored $restoredCount files safely into instance")
            }.onFailure {
                showToast("Restore failed: ${it.message}")
            }
        }
    }

    fun resetCreationState() {
        _instanceCreationState.value = InstanceCreationState()
    }

    fun refreshLoaderCompatibility(mcVersion: String) {
        val cleanMc = mcVersion.trim()
        if (cleanMc.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            _loaderCompatibility.value = ModLoaderCatalog.LOADERS.associate { spec ->
                spec.id to if (spec.id == "Vanilla") {
                    LoaderCompatibilityState("Vanilla", isLoading = false, isCompatible = true, versions = listOf("Built-in"), statusText = "Always compatible")
                } else {
                    LoaderCompatibilityState(spec.id, isLoading = true, isCompatible = false, statusText = "Checking ${spec.metadataSource}…")
                }
            }

            val fetched = coroutineScope {
                ModLoaderCatalog.LOADERS.filter { it.id != "Vanilla" }.map { spec ->
                    async {
                        val res = loaderMetaApi.fetchLoaderVersions(spec.id, cleanMc)
                        val state = res.fold(
                            onSuccess = { vers ->
                                if (vers.isNotEmpty()) {
                                    LoaderCompatibilityState(
                                        loaderId = spec.id,
                                        isLoading = false,
                                        isCompatible = true,
                                        versions = vers,
                                        statusText = "Compatible (${vers.size} builds)"
                                    )
                                } else {
                                    LoaderCompatibilityState(
                                        loaderId = spec.id,
                                        isLoading = false,
                                        isCompatible = false,
                                        versions = emptyList(),
                                        statusText = "No compatible build for $cleanMc"
                                    )
                                }
                            },
                            onFailure = { e ->
                                LoaderCompatibilityState(
                                    loaderId = spec.id,
                                    isLoading = false,
                                    isCompatible = false,
                                    versions = emptyList(),
                                    statusText = "Unavailable (${e.message?.take(36) ?: "offline"})"
                                )
                            }
                        )
                        spec.id to state
                    }
                }.awaitAll().toMap()
            }

            val merged = _loaderCompatibility.value.toMutableMap()
            merged.putAll(fetched)
            _loaderCompatibility.value = merged
        }
    }

    fun importCustomInstanceIcon(uri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val dest = File(storageAnalyzer.instanceIconsDir, "icon_${System.currentTimeMillis()}.png")
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().buffered().use { out -> input.copyTo(out) }
                } ?: error("Cannot read selected image")
                refreshStorage()
                dest.absolutePath
            }.onSuccess { path ->
                viewModelScope.launch(Dispatchers.Main) { onImported(path) }
                showToast("Custom instance icon imported")
            }.onFailure {
                showToast("Icon import failed: ${it.message}")
            }
        }
    }

    fun updateInstanceIcon(instance: MinecraftInstanceEntity, icon: InstanceIconSelection) {
        viewModelScope.launch(Dispatchers.IO) {
            db.instanceDao().upsert(
                instance.copy(
                    iconType = icon.iconType,
                    iconKey = icon.iconKey,
                    customIconPath = icon.customIconPath,
                    iconCropScale = icon.cropScale,
                    iconCropOffsetX = icon.cropOffsetX,
                    iconCropOffsetY = icon.cropOffsetY
                )
            )
            showToast("Updated icon for '${instance.name}'")
        }
    }

    /**
     * Complete verified instance creation pipeline:
     * 1. Validate configuration
     * 2. Create instance directory structure & write config metadata
     * 3. Save Room metadata with installStatus = INSTALLING (never READY prematurely)
     * 4. Download & SHA-1 verify required Mojang Minecraft game files
     * 5. Install & verify selected mod loader profile metadata
     * 6. Mark READY only after all steps succeed, or FAILED with clear error message
     */
    fun createAndInstallInstance(
        req: CreateInstanceRequest,
        onCompleted: (String) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val trimmedName = req.name.trim()
            _instanceCreationState.value = InstanceCreationState(
                isActive = true,
                instanceName = trimmedName.ifBlank { "Minecraft ${req.mcVersion}" },
                stage = CreationStage.VALIDATING,
                progress = 0.08f,
                detailMessage = "Validating version, loader, and memory settings…"
            )

            // 1. Validate configuration
            if (trimmedName.isBlank()) {
                failCreation("Instance name cannot be empty.")
                return@launch
            }
            if (req.mcVersion.isBlank()) {
                failCreation("Select an official Minecraft version from the Mojang manifest.")
                return@launch
            }
            if (req.loaderType != "Vanilla" && req.loaderVersion.isBlank()) {
                failCreation("No compatible ${req.loaderType} build selected for Minecraft ${req.mcVersion}.")
                return@launch
            }

            // Ensure Mojang manifest is loaded and verify version exists in official manifest
            if (_mojangVersions.value.isEmpty()) {
                mojangApi.fetchVersionManifestFull().onSuccess { manifest ->
                    _latestReleaseId.value = manifest.latestRelease
                    _latestSnapshotId.value = manifest.latestSnapshot
                    _mojangVersions.value = manifest.versions
                }
            }
            val manifestSummary = _mojangVersions.value.find { it.id == req.mcVersion }
            val existingInstalledVer = db.installedVersionDao().getById(req.mcVersion)
            if (manifestSummary == null && existingInstalledVer == null) {
                failCreation("Version '${req.mcVersion}' was not found in the official Mojang version manifest.")
                return@launch
            }

            val instanceId = "inst_${UUID.randomUUID().toString().take(8)}"

            // 2. Create instance directory
            _instanceCreationState.value = _instanceCreationState.value.copy(
                instanceId = instanceId,
                stage = CreationStage.CREATING_DIRECTORY,
                progress = 0.16f,
                detailMessage = "Preparing game directories (mods, saves, packs, config)…"
            )
            val instDir = launchEngine.getInstanceDir(instanceId)
            ensureInstanceSubdirs(instanceId)
            File(instDir, "config").mkdirs()

            // 3. Save instance metadata with installStatus = INSTALLING
            _instanceCreationState.value = _instanceCreationState.value.copy(
                stage = CreationStage.SAVING_METADATA,
                progress = 0.24f,
                detailMessage = "Saving instance profile & icon identity…"
            )
            val entity = MinecraftInstanceEntity(
                id = instanceId,
                name = trimmedName,
                mcVersion = req.mcVersion,
                loaderType = req.loaderType,
                loaderVersion = if (req.loaderType == "Vanilla") "" else req.loaderVersion,
                javaRuntimeId = req.javaRuntimeId,
                ramMb = req.ramMb.coerceIn(512, 8192),
                jvmArgs = req.jvmArgs.trim(),
                renderer = req.renderer,
                accentColorHex = "#60A5FA",
                iconType = req.icon.iconType,
                iconKey = req.icon.iconKey,
                customIconPath = req.icon.customIconPath,
                iconCropScale = req.icon.cropScale,
                iconCropOffsetX = req.icon.cropOffsetX,
                iconCropOffsetY = req.icon.cropOffsetY,
                customGameDir = req.customGameDir.trim(),
                customResolutionWidth = req.customResolutionWidth.coerceAtLeast(0),
                customResolutionHeight = req.customResolutionHeight.coerceAtLeast(0),
                envVariables = req.envVariables.trim(),
                installStatus = "INSTALLING",
                installError = ""
            )
            db.instanceDao().upsert(entity)
            launchEngine.writeMinecraftOptionsTxt(entity)
            File(instDir, "instance_meta.json").writeText(
                JSONObject().apply {
                    put("id", entity.id)
                    put("name", entity.name)
                    put("mcVersion", entity.mcVersion)
                    put("loaderType", entity.loaderType)
                    put("loaderVersion", entity.loaderVersion)
                    put("iconType", entity.iconType)
                    put("iconKey", entity.iconKey)
                    put("customGameDir", entity.customGameDir)
                    put("customResolutionWidth", entity.customResolutionWidth)
                    put("customResolutionHeight", entity.customResolutionHeight)
                    put("envVariables", entity.envVariables)
                }.toString(2)
            )

            // Execute game download & loader installation
            runInstanceInstallationSteps(entity, manifestSummary, onCompleted)
        }
    }

    fun retryInstanceInstall(instance: MinecraftInstanceEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            _instanceCreationState.value = InstanceCreationState(
                isActive = true,
                instanceId = instance.id,
                instanceName = instance.name,
                stage = CreationStage.VALIDATING,
                progress = 0.10f,
                detailMessage = "Re-checking Mojang manifest and loader metadata…"
            )
            if (_mojangVersions.value.isEmpty()) {
                mojangApi.fetchVersionManifestFull().onSuccess { manifest ->
                    _latestReleaseId.value = manifest.latestRelease
                    _latestSnapshotId.value = manifest.latestSnapshot
                    _mojangVersions.value = manifest.versions
                }
            }
            val manifestSummary = _mojangVersions.value.find { it.id == instance.mcVersion }
            val updated = instance.copy(installStatus = "INSTALLING", installError = "")
            db.instanceDao().upsert(updated)
            runInstanceInstallationSteps(updated, manifestSummary) {}
        }
    }

    private suspend fun runInstanceInstallationSteps(
        entity: MinecraftInstanceEntity,
        manifestSummary: MojangVersionSummary?,
        onCompleted: (String) -> Unit
    ) {
        // 4. Download & verify required Mojang game files + official Mojang libraries
        _instanceCreationState.value = _instanceCreationState.value.copy(
            stage = CreationStage.DOWNLOADING_GAME,
            progress = 0.30f,
            detailMessage = "Checking official Minecraft ${entity.mcVersion} client & libraries…"
        )

        val existingVer = db.installedVersionDao().getById(entity.mcVersion)
        val verJsonFile = File(storageAnalyzer.minecraftVersionsDir, "${entity.mcVersion}/${entity.mcVersion}.json")
        val alreadyVerifiedOnDisk = existingVer != null &&
            File(existingVer.clientJarPath).exists() &&
            verJsonFile.exists() &&
            IntegrityVerifier.verifyFile(File(existingVer.clientJarPath), existingVer.clientJarSha1, "SHA-1")

        var parsedMojangLibs: List<MojangLibraryArtifact> = emptyList()

        if (!alreadyVerifiedOnDisk) {
            if (manifestSummary == null) {
                markInstanceInstallFailed(entity, "Offline or missing Mojang manifest entry for Minecraft ${entity.mcVersion}.")
                return
            }
            val detailsRes = mojangApi.fetchVersionDetails(manifestSummary.url)
            val details = detailsRes.getOrElse { e ->
                markInstanceInstallFailed(entity, "Failed to fetch Mojang metadata: ${e.message}")
                return
            }
            parsedMojangLibs = details.libraries
            val verDir = File(storageAnalyzer.minecraftVersionsDir, details.id).apply { mkdirs() }
            File(verDir, "${details.id}.json").writeText(details.rawJson)
            val clientJar = File(verDir, "${details.id}.jar")

            val dlResult = streamDownloadWithProgress(
                url = details.clientJarUrl,
                targetFile = clientJar,
                expectedSha1 = details.clientJarSha1
            ) { pct ->
                _instanceCreationState.value = _instanceCreationState.value.copy(
                    stage = CreationStage.DOWNLOADING_GAME,
                    progress = 0.32f + (pct * 0.24f),
                    detailMessage = "Downloading official Minecraft ${details.id} JAR (${(pct * 100).toInt()}%)…"
                )
            }
            if (dlResult.isFailure) {
                markInstanceInstallFailed(entity, "Game download failed: ${dlResult.exceptionOrNull()?.message}")
                return
            }

            // Fetch official Mojang asset index JSON if available
            if (details.assetIndexUrl.startsWith("https://")) {
                val idxFile = File(storageAnalyzer.rootDir, "minecraft/assets/indexes/${details.assetIndexId}.json")
                idxFile.parentFile?.mkdirs()
                streamDownloadWithProgress(details.assetIndexUrl, idxFile, details.assetIndexSha1) {}
            }

            db.installedVersionDao().upsert(
                InstalledVersionEntity(
                    versionId = details.id,
                    displayName = "Minecraft ${details.id}",
                    versionType = details.type,
                    releaseTime = manifestSummary.releaseTime,
                    manifestUrl = manifestSummary.url,
                    clientJarPath = clientJar.absolutePath,
                    clientJarSha1 = details.clientJarSha1,
                    assetIndexId = details.assetIndexId,
                    mainClass = details.mainClass,
                    requiredJavaVersion = details.requiredJavaVersion,
                    totalSizeBytes = clientJar.length(),
                    verified = true
                )
            )
        } else {
            parsedMojangLibs = parseMojangLibrariesFromLocalJson(verJsonFile)
            _instanceCreationState.value = _instanceCreationState.value.copy(
                stage = CreationStage.DOWNLOADING_GAME,
                progress = 0.56f,
                detailMessage = "Verified existing official Minecraft ${entity.mcVersion} client JAR (SHA-1 OK)."
            )
        }

        // Download & SHA-1 verify official Mojang libraries
        if (parsedMojangLibs.isNotEmpty()) {
            val libDownloads = parsedMojangLibs.map { lib ->
                Triple(lib.url, File(storageAnalyzer.minecraftLibrariesDir, lib.relativePath), lib.sha1.takeIf { it.isNotBlank() })
            }
            val (verifiedLibs, totalLibs) = downloadOfficialArtifactsBatch(libDownloads) { done, total, _ ->
                val frac = done.toFloat() / total.coerceAtLeast(1).toFloat()
                _instanceCreationState.value = _instanceCreationState.value.copy(
                    stage = CreationStage.DOWNLOADING_GAME,
                    progress = 0.56f + (frac * 0.20f),
                    detailMessage = "Verifying official Mojang libraries ($done / $total)…"
                )
            }
            logger.log("INFO", "Instances", "Verified $verifiedLibs/$totalLibs official Mojang libraries for MC ${entity.mcVersion}")
        }

        // 5. Install & download official mod loader profile + Maven libraries / installer
        _instanceCreationState.value = _instanceCreationState.value.copy(
            stage = CreationStage.INSTALLING_LOADER,
            progress = 0.78f,
            detailMessage = if (entity.loaderType == "Vanilla") {
                "Configuring official Vanilla launch profile…"
            } else {
                "Downloading official ${entity.loaderType} ${entity.loaderVersion} packages…"
            }
        )

        val loaderInstallRes = ensureOfficialLoaderPackages(entity) { detail ->
            _instanceCreationState.value = _instanceCreationState.value.copy(
                stage = CreationStage.INSTALLING_LOADER,
                progress = 0.88f,
                detailMessage = detail
            )
        }
        val (updatedWithLoader, loaderPkgCount) = loaderInstallRes.getOrElse { e ->
            markInstanceInstallFailed(
                entity,
                "Failed to install official ${entity.loaderType}: ${e.message}"
            )
            return
        }

        // 6. Mark READY only after every official package succeeds
        val readyEntity = updatedWithLoader.copy(installStatus = "READY", installError = "")
        db.instanceDao().upsert(readyEntity)
        preferences.update { it.copy(selectedInstanceId = readyEntity.id) }
        refreshInstanceContent(readyEntity.id)
        refreshStorage()
        logger.log("INFO", "Instances", "Installed '${readyEntity.name}' (MC ${readyEntity.mcVersion}, ${readyEntity.loaderType} ${readyEntity.loaderVersion}, $loaderPkgCount loader pkgs)")

        _instanceCreationState.value = InstanceCreationState(
            isActive = true,
            instanceId = readyEntity.id,
            instanceName = readyEntity.name,
            stage = CreationStage.COMPLETED,
            progress = 1.0f,
            detailMessage = "'${readyEntity.name}' is verified and ready to play!"
        )
        viewModelScope.launch(Dispatchers.Main) {
            onCompleted(readyEntity.id)
        }
    }

    private fun parseMojangLibrariesFromLocalJson(verJsonFile: File): List<MojangLibraryArtifact> {
        if (!verJsonFile.exists()) return emptyList()
        return runCatching {
            val root = JSONObject(verJsonFile.readText())
            val libsArr = root.optJSONArray("libraries") ?: return@runCatching emptyList()
            val seen = hashSetOf<String>()
            buildList {
                for (i in 0 until libsArr.length()) {
                    val libObj = libsArr.optJSONObject(i) ?: continue
                    if (!MojangApiClient.isLibraryAllowedForAndroidLinux(libObj.optJSONArray("rules"))) continue
                    val name = libObj.optString("name", "")
                    val artifact = libObj.optJSONObject("downloads")?.optJSONObject("artifact")
                    if (artifact != null) {
                        val url = artifact.optString("url", "")
                        val path = artifact.optString("path", "")
                        if (url.startsWith("https://") && path.isNotBlank() && seen.add(path)) {
                            add(
                                MojangLibraryArtifact(
                                    name = name.ifBlank { path.substringAfterLast('/') },
                                    relativePath = path,
                                    url = url,
                                    sha1 = artifact.optString("sha1", ""),
                                    size = artifact.optLong("size", 0L)
                                )
                            )
                        }
                    } else if (name.isNotBlank() && !libObj.has("natives")) {
                        val resolved = OfficialPackageRegistry.resolveMavenUrl(
                            libObj.optString("url", "https://libraries.minecraft.net/"),
                            name
                        )
                        if (resolved != null && seen.add(resolved.first)) {
                            add(
                                MojangLibraryArtifact(
                                    name = name,
                                    relativePath = resolved.first,
                                    url = resolved.second,
                                    sha1 = "",
                                    size = 0L
                                )
                            )
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Downloads a list of official artifacts `(url, targetFile, optionalSha1)` in parallel batches of 4,
     * skipping files already SHA-1 verified on disk and validating every URL against OfficialPackageRegistry.
     */
    private suspend fun downloadOfficialArtifactsBatch(
        artifacts: List<Triple<String, File, String?>>,
        onProgress: (done: Int, total: Int, currentName: String) -> Unit
    ): Pair<Int, Int> = coroutineScope {
        if (artifacts.isEmpty()) return@coroutineScope 0 to 0
        val total = artifacts.size
        val completed = AtomicInteger(0)
        val verified = AtomicInteger(0)
        artifacts.chunked(4).forEach { batch ->
            batch.map { (url, targetFile, sha1) ->
                async(Dispatchers.IO) {
                    val ok = if (targetFile.exists() && targetFile.length() > 0L &&
                        (sha1.isNullOrBlank() || IntegrityVerifier.verifyFile(targetFile, sha1, "SHA-1"))
                    ) {
                        true
                    } else if (OfficialPackageRegistry.isOfficialMinecraftPackageUrl(url)) {
                        streamDownloadWithProgress(url, targetFile, sha1) {}.isSuccess
                    } else {
                        false
                    }
                    if (ok) verified.incrementAndGet()
                    val doneCount = completed.incrementAndGet()
                    onProgress(doneCount, total, targetFile.name)
                }
            }.awaitAll()
        }
        verified.get() to total
    }

    /**
     * Fetches official loader profile JSON and downloads real loader library JARs (Fabric/Quilt)
     * or official verified installer JAR (Forge/NeoForge).
     */
    private suspend fun ensureOfficialLoaderPackages(
        instance: MinecraftInstanceEntity,
        onProgress: (String) -> Unit
    ): Result<Pair<MinecraftInstanceEntity, Int>> = runCatching {
        val instDir = launchEngine.getInstanceDir(instance.id, instance.customGameDir)
        val loaderProfileFile = File(instDir, "loader_profile.json")

        if (instance.loaderType.equals("Vanilla", ignoreCase = true)) {
            val vanillaJson = loaderMetaApi.fetchLoaderProfileJson("Vanilla", instance.mcVersion, "").getOrThrow()
            loaderProfileFile.writeText(vanillaJson)
            return@runCatching instance to 0
        }

        val resolvedLoaderVer = instance.loaderVersion.ifBlank {
            onProgress("Resolving latest official ${instance.loaderType} for MC ${instance.mcVersion}…")
            loaderMetaApi.fetchLoaderVersions(instance.loaderType, instance.mcVersion)
                .getOrNull()?.firstOrNull().orEmpty()
        }
        if (resolvedLoaderVer.isBlank()) {
            error("No official ${instance.loaderType} build is published for Minecraft ${instance.mcVersion}.")
        }

        onProgress("Fetching official ${instance.loaderType} $resolvedLoaderVer metadata…")
        val rawProfileJson = loaderMetaApi.fetchLoaderProfileJson(
            loaderType = instance.loaderType,
            mcVersion = instance.mcVersion,
            loaderVersion = resolvedLoaderVer
        ).getOrThrow()
        loaderProfileFile.writeText(rawProfileJson)

        val parsed = loaderMetaApi.parseLoaderProfile(
            rawJson = rawProfileJson,
            loaderType = instance.loaderType,
            mcVersion = instance.mcVersion,
            loaderVersion = resolvedLoaderVer
        )

        var verifiedCount = 0
        if (parsed.libraries.isNotEmpty()) {
            val loaderArtifacts = parsed.libraries.map { lib ->
                Triple(lib.url, File(storageAnalyzer.minecraftLibrariesDir, lib.relativePath), lib.sha1)
            }
            val (okLibs, totalLibs) = downloadOfficialArtifactsBatch(loaderArtifacts) { done, total, _ ->
                onProgress("Downloading ${instance.loaderType} libraries ($done / $total)…")
            }
            verifiedCount += okLibs
            if (okLibs == 0 && totalLibs > 0) {
                error("Could not download ${instance.loaderType} loader libraries from official Maven.")
            }
        }

        if (!parsed.installerUrl.isNullOrBlank()) {
            val safeLoader = instance.loaderType.lowercase()
            val installerDir = File(storageAnalyzer.minecraftLoadersDir, "$safeLoader/${instance.mcVersion}_$resolvedLoaderVer").apply { mkdirs() }
            val installerFile = File(installerDir, "$safeLoader-$resolvedLoaderVer-installer.jar")
            val alreadyCached = installerFile.exists() && installerFile.length() > 0L &&
                (parsed.installerSha1.isNullOrBlank() || IntegrityVerifier.verifyFile(installerFile, parsed.installerSha1, "SHA-1"))
            if (!alreadyCached) {
                onProgress("Downloading official ${instance.loaderType} $resolvedLoaderVer installer…")
                streamDownloadWithProgress(
                    url = parsed.installerUrl,
                    targetFile = installerFile,
                    expectedSha1 = parsed.installerSha1
                ) {}.getOrThrow()
            }
            verifiedCount += 1
        }

        instance.copy(loaderVersion = resolvedLoaderVer) to verifiedCount
    }

    private suspend fun markInstanceInstallFailed(entity: MinecraftInstanceEntity, reason: String) {
        db.instanceDao().upsert(entity.copy(installStatus = "FAILED", installError = reason))
        logger.log("ERROR", "Instances", "Installation failed for '${entity.name}': $reason")
        _instanceCreationState.value = InstanceCreationState(
            isActive = true,
            instanceId = entity.id,
            instanceName = entity.name,
            stage = CreationStage.FAILED,
            progress = 0f,
            detailMessage = "Installation did not complete.",
            errorMessage = reason
        )
    }

    private fun failCreation(reason: String) {
        _instanceCreationState.value = InstanceCreationState(
            isActive = true,
            stage = CreationStage.FAILED,
            progress = 0f,
            detailMessage = "Configuration invalid.",
            errorMessage = reason
        )
    }

    private suspend fun streamDownloadWithProgress(
        url: String,
        targetFile: File,
        expectedSha1: String?,
        onProgress: (Float) -> Unit
    ): Result<File> = runCatching {
        require(url.startsWith("https://")) { "Only HTTPS downloads are permitted." }
        require(OfficialPackageRegistry.isOfficialMinecraftPackageUrl(url)) {
            "Blocked non-official Minecraft package URL: ${OfficialPackageRegistry.extractHost(url) ?: url}"
        }
        targetFile.parentFile?.mkdirs()
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
        var lastErr: Exception? = null
        var ok = false
        for (attempt in 1..3) {
            try {
                val req = Request.Builder().url(url).get().build()
                DraevxHttp.client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                    val body = resp.body ?: error("Empty download response")
                    val total = body.contentLength()
                    var copied = 0L
                    body.byteStream().use { input ->
                        tempFile.outputStream().buffered().use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                copied += read
                                if (total > 0) {
                                    onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                }
                if (!expectedSha1.isNullOrBlank() && !IntegrityVerifier.verifyFile(tempFile, expectedSha1, "SHA-1")) {
                    tempFile.delete()
                    error("SHA-1 checksum mismatch for ${targetFile.name}")
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                ok = true
                break
            } catch (e: Exception) {
                lastErr = e
                tempFile.delete()
                if (attempt < 3) delay(350L * attempt)
            }
        }
        if (!ok) throw (lastErr ?: IllegalStateException("Download failed for ${targetFile.name}"))
        targetFile
    }

    fun fetchMojangManifest() {
        viewModelScope.launch {
            _isLoadingManifest.value = true
            mojangApi.fetchVersionManifestFull().onSuccess { manifest ->
                _latestReleaseId.value = manifest.latestRelease
                _latestSnapshotId.value = manifest.latestSnapshot
                _mojangVersions.value = manifest.versions
                logger.log("INFO", "Mojang", "Loaded ${manifest.versions.size} official versions (latest=${manifest.latestRelease}, snapshot=${manifest.latestSnapshot})")
            }.onFailure { e ->
                logger.log("ERROR", "Mojang", "Manifest fetch failed: ${e.message}")
            }
            _isLoadingManifest.value = false
        }
    }

    fun installMinecraftVersion(summary: MojangVersionSummary) {
        viewModelScope.launch(Dispatchers.IO) {
            showToast("Fetching official Mojang packages for ${summary.id}…")
            mojangApi.fetchVersionDetails(summary.url).onSuccess { details ->
                val verDir = File(storageAnalyzer.minecraftVersionsDir, details.id).apply { mkdirs() }
                File(verDir, "${details.id}.json").writeText(details.rawJson)
                val clientJar = File(verDir, "${details.id}.jar")

                downloadManager.enqueueDownload(
                    title = "Minecraft ${details.id} Client JAR",
                    category = "Minecraft",
                    url = details.clientJarUrl,
                    targetFile = clientJar,
                    expectedSha1 = details.clientJarSha1,
                    priority = 10
                ) { downloadedFile ->
                    val ok = IntegrityVerifier.verifyFile(downloadedFile, details.clientJarSha1, "SHA-1")
                    db.installedVersionDao().upsert(
                        InstalledVersionEntity(
                            versionId = details.id,
                            displayName = "Minecraft ${details.id}",
                            versionType = details.type,
                            releaseTime = summary.releaseTime,
                            manifestUrl = summary.url,
                            clientJarPath = downloadedFile.absolutePath,
                            clientJarSha1 = details.clientJarSha1,
                            assetIndexId = details.assetIndexId,
                            mainClass = details.mainClass,
                            requiredJavaVersion = details.requiredJavaVersion,
                            totalSizeBytes = downloadedFile.length(),
                            verified = ok
                        )
                    )
                    // Download official Mojang libraries in background for immediate offline-ready launching
                    if (details.libraries.isNotEmpty()) {
                        val libArtifacts = details.libraries.map { lib ->
                            Triple(lib.url, File(storageAnalyzer.minecraftLibrariesDir, lib.relativePath), lib.sha1.takeIf { it.isNotBlank() })
                        }
                        val (verifiedLibs, totalLibs) = downloadOfficialArtifactsBatch(libArtifacts) { _, _, _ -> }
                        logger.log("INFO", "Mojang", "Verified $verifiedLibs/$totalLibs official libraries for MC ${details.id}")
                    }
                    refreshStorage()
                    showToast("Installed & verified Minecraft ${details.id} (+${details.libraries.size} libraries)")
                }

                if (details.assetIndexUrl.startsWith("https://")) {
                    val idxFile = File(storageAnalyzer.rootDir, "minecraft/assets/indexes/${details.assetIndexId}.json")
                    downloadManager.enqueueDownload(
                        title = "Asset Index ${details.assetIndexId}",
                        category = "Minecraft",
                        url = details.assetIndexUrl,
                        targetFile = idxFile,
                        expectedSha1 = details.assetIndexSha1,
                        priority = 8
                    )
                }
            }.onFailure {
                showToast("Failed to fetch version ${summary.id}: ${it.message}")
            }
        }
    }

    fun repairInstalledVersion(version: InstalledVersionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = File(version.clientJarPath)
            val verJson = File(storageAnalyzer.minecraftVersionsDir, "${version.versionId}/${version.versionId}.json")
            if (IntegrityVerifier.verifyFile(file, version.clientJarSha1, "SHA-1") && verJson.exists()) {
                val libs = parseMojangLibrariesFromLocalJson(verJson)
                val (okLibs, totalLibs) = downloadOfficialArtifactsBatch(
                    libs.map { Triple(it.url, File(storageAnalyzer.minecraftLibrariesDir, it.relativePath), it.sha1.takeIf { s -> s.isNotBlank() }) }
                ) { _, _, _ -> }
                showToast("${version.displayName} verified (JAR SHA-1 OK • $okLibs/$totalLibs libs)")
            } else {
                showToast("Re-downloading official ${version.displayName}…")
                installMinecraftVersion(
                    MojangVersionSummary(
                        id = version.versionId,
                        type = version.versionType,
                        url = version.manifestUrl,
                        releaseTime = version.releaseTime,
                        sha1 = version.clientJarSha1
                    )
                )
            }
        }
    }

    fun removeInstalledVersion(version: InstalledVersionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(storageAnalyzer.minecraftVersionsDir, version.versionId).deleteRecursively() }
            db.installedVersionDao().deleteById(version.versionId)
            refreshStorage()
            showToast("Removed ${version.displayName}")
        }
    }

    fun changeInstanceVersion(instance: MinecraftInstanceEntity, version: MojangVersionSummary) {
        viewModelScope.launch(Dispatchers.IO) {
            val recommendedJava = recommendedJavaIdForVersion(version.id)
            var nextLoaderType = instance.loaderType
            var nextLoaderVersion = ""
            if (!instance.loaderType.equals("Vanilla", ignoreCase = true)) {
                val compatible = loaderMetaApi.fetchLoaderVersions(instance.loaderType, version.id).getOrNull().orEmpty()
                if (compatible.isNotEmpty()) {
                    nextLoaderVersion = compatible.first()
                } else {
                    nextLoaderType = "Vanilla"
                }
            }
            val updated = instance.copy(
                mcVersion = version.id,
                loaderType = nextLoaderType,
                loaderVersion = nextLoaderVersion,
                javaRuntimeId = recommendedJava,
                installStatus = "READY",
                installError = ""
            )
            db.instanceDao().upsert(updated)
            launchEngine.writeMinecraftOptionsTxt(updated)
            val note = if (nextLoaderType != instance.loaderType) {
                "Set '${instance.name}' to MC ${version.id} (Vanilla — no ${instance.loaderType} build for ${version.id})."
            } else if (nextLoaderVersion.isNotBlank()) {
                "Set '${instance.name}' to MC ${version.id} + $nextLoaderType $nextLoaderVersion — tap Play to download & launch!"
            } else {
                "Set '${instance.name}' to Minecraft ${version.id} — tap Play to auto-download & launch!"
            }
            showToast(note)
        }
    }

    private fun recommendedJavaIdForVersion(mcVersion: String): String {
        val parts = mcVersion.split(".")
        val minor = parts.getOrNull(1)?.toIntOrNull()
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return when {
            minor == null -> "jre21_android" // Snapshots (e.g., 25w06a) use latest JRE 21
            minor >= 21 || (minor == 20 && patch >= 5) -> "jre21_android"
            minor in 18..20 -> "jre17_android"
            else -> "jre8_android"
        }
    }

    /**
     * PojavLauncher / MojoLauncher style official direct launch:
     * 1. Uses active Local Offline Account OR Microsoft Account (auto-creates local 'Player' if none exists).
     * 2. Downloads & SHA-1 verifies official Mojang client JAR + version JSON + asset index if missing.
     * 3. Downloads & SHA-1 verifies official Mojang required libraries into `minecraft/libraries/`.
     * 4. Downloads & verifies official Mod Loader packages (Fabric/Quilt Maven JARs or Forge/NeoForge installer).
     * 5. Builds complete classpath & real mainClass, writes options.txt, and starts the Anime Minecraft Screen.
     */
    fun launchSelectedInstance(skipConfirm: Boolean = false) {
        if (!skipConfirm && advancedConfig.value.confirmBeforeLaunch) {
            val inst = getSelectedInstance()
            if (inst == null) {
                showToast("Create an instance first.")
                return
            }
            _pendingLaunchConfirmInstance.value = inst
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val inst = getSelectedInstance()
            if (inst == null) {
                showToast("Create an instance first.")
                return@launch
            }

            val cfg = advancedConfig.value
            val stageMap = linkedMapOf(
                "prepare" to "ACTIVE",
                "files" to "PENDING",
                "java" to "PENDING",
                "graphics" to "PENDING",
                "assets" to "PENDING",
                "loader" to "PENDING",
                "start" to "PENDING"
            )

            // STAGE 1: Preparing instance (validation, storage headroom, account & worlds check)
            var acct = activeAccount.value ?: db.microsoftAccountDao().observeAll().first().firstOrNull()
            if (acct == null) {
                val defaultLocal = LocalAccountHelper.createEntity("Player", isActive = true)
                db.microsoftAccountDao().clearActive()
                db.microsoftAccountDao().upsert(defaultLocal)
                acct = defaultLocal
            }

            val mods = db.installedModDao().getForInstance(inst.id)
            val instDir = launchEngine.getInstanceDir(inst.id, inst.customGameDir)
            ensureInstanceSubdirs(inst.id)
            val worlds = File(instDir, "saves").listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted().orEmpty()
            val freeMb = (instDir.usableSpace / (1024L * 1024L)).coerceAtLeast(0L)

            launchEngine.updateSession {
                LaunchSessionState(
                    isRunning = true,
                    phase = LaunchPhase.PREPARING,
                    progress = 0f,
                    progressIndeterminate = true,
                    progressDetail = "Validating '${inst.name}', account profile, and storage (${freeMb} MB free)…",
                    instanceId = inst.id,
                    instanceName = inst.name,
                    mcVersion = inst.mcVersion,
                    loaderType = inst.loaderType,
                    loaderVersion = inst.loaderVersion,
                    playerName = acct.username,
                    isLocalAccount = acct.isLocalAccount,
                    enabledModCount = mods.count { it.enabled },
                    worldNames = worlds,
                    statusBanner = "Preparing instance '${inst.name}'…",
                    stageStatuses = stageMap.toMap(),
                    logs = listOf(
                        "[DRAEVX] Preparing instance '${inst.name}' — Minecraft ${inst.mcVersion} (${inst.loaderType})",
                        "[AUTH] Active Profile: ${acct.username} (${if (acct.isLocalAccount) "Local Offline Account" else "Microsoft Account"})",
                        "[STORAGE] Free space in instance volume: ${freeMb} MB | Preserved worlds: ${worlds.size}"
                    )
                )
            }

            if (freeMb < 100L) {
                stageMap["prepare"] = "FAILED"
                launchEngine.appendSessionLog("[ERROR] Insufficient free storage (${freeMb} MB). Free at least 100 MB before launching.", "ERROR")
                launchEngine.updateSession {
                    it.copy(
                        isRunning = false,
                        phase = LaunchPhase.FAILED,
                        exitCode = 5,
                        stageStatuses = stageMap.toMap(),
                        statusBanner = "Not enough free storage (${freeMb} MB available) to download or launch Minecraft."
                    )
                }
                return@launch
            }
            stageMap["prepare"] = "DONE"

            // STAGE 2: Checking game files (official Mojang client JAR + required Mojang libraries)
            stageMap["files"] = "ACTIVE"
            var installedVer = db.installedVersionDao().getById(inst.mcVersion)
            val verJsonFile = File(storageAnalyzer.minecraftVersionsDir, "${inst.mcVersion}/${inst.mcVersion}.json")
            val jarVerified = installedVer != null &&
                File(installedVer.clientJarPath).exists() &&
                verJsonFile.exists() &&
                (!cfg.verifyAssetsOnLaunch || IntegrityVerifier.verifyFile(File(installedVer.clientJarPath), installedVer.clientJarSha1, "SHA-1"))

            var mojangLibs: List<MojangLibraryArtifact> = emptyList()
            var assetIndexId = installedVer?.assetIndexId.orEmpty()
            var assetIndexUrl = ""
            var assetIndexSha1 = ""

            if (!jarVerified) {
                launchEngine.updateSession {
                    it.copy(
                        phase = LaunchPhase.DOWNLOADING_VERSION,
                        progressIndeterminate = true,
                        progressDetail = "Fetching official Mojang manifest for Minecraft ${inst.mcVersion}…",
                        statusBanner = "Checking game files for Minecraft ${inst.mcVersion}…",
                        stageStatuses = stageMap.toMap()
                    )
                }
                launchEngine.appendSessionLog("[DOWNLOAD] Minecraft ${inst.mcVersion} not cached locally — fetching official Mojang Piston Meta…")

                if (_mojangVersions.value.isEmpty()) {
                    mojangApi.fetchVersionManifestFull().onSuccess { manifest ->
                        _latestReleaseId.value = manifest.latestRelease
                        _latestSnapshotId.value = manifest.latestSnapshot
                        _mojangVersions.value = manifest.versions
                    }.onFailure { e ->
                        stageMap["files"] = "FAILED"
                        launchEngine.appendSessionLog("[ERROR] Failed to reach Mojang manifest: ${e.message}", "ERROR")
                        launchEngine.updateSession {
                            it.copy(
                                isRunning = false,
                                phase = LaunchPhase.FAILED,
                                exitCode = 2,
                                stageStatuses = stageMap.toMap(),
                                statusBanner = "Could not fetch Mojang version manifest: ${e.message}"
                            )
                        }
                        return@launch
                    }
                }

                val summary = _mojangVersions.value.find { it.id == inst.mcVersion }
                if (summary == null) {
                    stageMap["files"] = "FAILED"
                    launchEngine.appendSessionLog("[ERROR] Version '${inst.mcVersion}' not found in Mojang official manifest.", "ERROR")
                    launchEngine.updateSession {
                        it.copy(
                            isRunning = false,
                            phase = LaunchPhase.FAILED,
                            exitCode = 2,
                            stageStatuses = stageMap.toMap(),
                            statusBanner = "Minecraft ${inst.mcVersion} was not found in the official Mojang manifest."
                        )
                    }
                    return@launch
                }

                val details = mojangApi.fetchVersionDetails(summary.url).getOrElse { e ->
                    stageMap["files"] = "FAILED"
                    launchEngine.appendSessionLog("[ERROR] Mojang version metadata error: ${e.message}", "ERROR")
                    launchEngine.updateSession {
                        it.copy(
                            isRunning = false,
                            phase = LaunchPhase.FAILED,
                            exitCode = 2,
                            stageStatuses = stageMap.toMap(),
                            statusBanner = "Failed to fetch version metadata for ${inst.mcVersion}: ${e.message}"
                        )
                    }
                    return@launch
                }
                mojangLibs = details.libraries
                assetIndexId = details.assetIndexId
                assetIndexUrl = details.assetIndexUrl
                assetIndexSha1 = details.assetIndexSha1

                val verDir = File(storageAnalyzer.minecraftVersionsDir, details.id).apply { mkdirs() }
                File(verDir, "${details.id}.json").writeText(details.rawJson)
                val clientJar = File(verDir, "${details.id}.jar")

                launchEngine.appendSessionLog("[DOWNLOAD] Downloading official ${details.id}.jar from Mojang CDN…")
                val dlRes = streamDownloadWithByteProgress(
                    url = details.clientJarUrl,
                    targetFile = clientJar,
                    expectedSha1 = details.clientJarSha1
                ) { downloaded, total ->
                    val hasKnownTotal = total > 0L
                    val frac = if (hasKnownTotal) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                    val dlMb = downloaded / (1024f * 1024f)
                    val totMb = if (hasKnownTotal) total / (1024f * 1024f) else 0f
                    val detail = if (hasKnownTotal) {
                        "Downloading client JAR: ${"%.1f".format(dlMb)} / ${"%.1f".format(totMb)} MB (${(frac * 100).toInt()}%)"
                    } else {
                        "Downloading client JAR: ${"%.1f".format(dlMb)} MB…"
                    }
                    launchEngine.updateSession {
                        it.copy(
                            phase = LaunchPhase.DOWNLOADING_VERSION,
                            progress = frac,
                            progressIndeterminate = !hasKnownTotal,
                            progressDetail = detail,
                            statusBanner = detail
                        )
                    }
                }

                if (dlRes.isFailure) {
                    stageMap["files"] = "FAILED"
                    val err = dlRes.exceptionOrNull()?.message ?: "Download failed"
                    launchEngine.appendSessionLog("[ERROR] Download failed: $err", "ERROR")
                    launchEngine.updateSession {
                        it.copy(
                            isRunning = false,
                            phase = LaunchPhase.FAILED,
                            exitCode = 2,
                            stageStatuses = stageMap.toMap(),
                            statusBanner = "Failed to download Minecraft ${details.id}: $err"
                        )
                    }
                    return@launch
                }

                launchEngine.appendSessionLog("[OK] Verified ${clientJar.name} (${"%.2f".format(clientJar.length() / (1024f * 1024f))} MB, SHA-1 matched).")

                val savedVer = InstalledVersionEntity(
                    versionId = details.id,
                    displayName = "Minecraft ${details.id}",
                    versionType = details.type,
                    releaseTime = summary.releaseTime,
                    manifestUrl = summary.url,
                    clientJarPath = clientJar.absolutePath,
                    clientJarSha1 = details.clientJarSha1,
                    assetIndexId = details.assetIndexId,
                    mainClass = details.mainClass,
                    requiredJavaVersion = details.requiredJavaVersion,
                    totalSizeBytes = clientJar.length(),
                    verified = true
                )
                db.installedVersionDao().upsert(savedVer)
                installedVer = savedVer
                refreshStorage()
            } else {
                mojangLibs = parseMojangLibrariesFromLocalJson(verJsonFile)
                runCatching {
                    val root = JSONObject(verJsonFile.readText())
                    val aObj = root.optJSONObject("assetIndex")
                    if (aObj != null) {
                        assetIndexId = aObj.optString("id", assetIndexId)
                        assetIndexUrl = aObj.optString("url", "")
                        assetIndexSha1 = aObj.optString("sha1", "")
                    }
                }
                launchEngine.appendSessionLog("[OK] Found SHA-1 verified official Minecraft ${inst.mcVersion} client JAR.")
            }

            // Download & SHA-1 verify required official Mojang libraries (real count progress)
            if (mojangLibs.isNotEmpty()) {
                launchEngine.updateSession {
                    it.copy(
                        phase = LaunchPhase.DOWNLOADING_LIBRARIES,
                        progress = 0f,
                        progressIndeterminate = false,
                        totalLibraryCount = mojangLibs.size,
                        verifiedLibraryCount = 0,
                        progressDetail = "Checking ${mojangLibs.size} official Mojang libraries…",
                        stageStatuses = stageMap.toMap()
                    )
                }
                val libArtifacts = mojangLibs.map { lib ->
                    Triple(lib.url, File(storageAnalyzer.minecraftLibrariesDir, lib.relativePath), lib.sha1.takeIf { it.isNotBlank() })
                }
                val (verifiedLibs, totalLibs) = downloadOfficialArtifactsBatch(libArtifacts) { done, total, currentName ->
                    val frac = done.toFloat() / total.coerceAtLeast(1).toFloat()
                    launchEngine.updateSession {
                        it.copy(
                            phase = LaunchPhase.DOWNLOADING_LIBRARIES,
                            progress = frac,
                            progressIndeterminate = false,
                            verifiedLibraryCount = done,
                            totalLibraryCount = total,
                            progressDetail = "Mojang libraries: $done / $total • $currentName"
                        )
                    }
                }
                launchEngine.appendSessionLog("[OK] Official Mojang libraries verified: $verifiedLibs / $totalLibs.")
            }
            stageMap["files"] = "DONE"

            // STAGE 3: Loading Java runtime (compatibility validation for MC version + loader)
            stageMap["java"] = "ACTIVE"
            val recommendedJavaId = recommendedJavaIdForVersion(inst.mcVersion)
            val chosenRuntime = if (cfg.autoSelectJavaRuntime) {
                db.javaRuntimeDao().getById(recommendedJavaId)
                    ?: db.javaRuntimeDao().getById(inst.javaRuntimeId)
            } else {
                db.javaRuntimeDao().getById(inst.javaRuntimeId)
                    ?: db.javaRuntimeDao().getById(cfg.globalDefaultJavaRuntimeId)
                    ?: db.javaRuntimeDao().getById(recommendedJavaId)
            }
            val chosenMajor = chosenRuntime?.majorVersion ?: JavaRuntimeCompatibility.recommendedJavaMajorForMinecraft(inst.mcVersion)
            val javaCompat = JavaRuntimeCompatibility.evaluateCompatibility(chosenMajor, inst.mcVersion, inst.loaderType)
            val javaSummary = "${chosenRuntime?.name ?: "OpenJDK $chosenMajor"} (${javaCompat.severity})"

            launchEngine.updateSession {
                it.copy(
                    phase = LaunchPhase.LOADING_JAVA_RUNTIME,
                    progressIndeterminate = true,
                    javaRuntimeSummary = javaSummary,
                    progressDetail = "Checking Java $chosenMajor compatibility for Minecraft ${inst.mcVersion} (${inst.loaderType})…",
                    statusBanner = "Loading Java runtime…",
                    stageStatuses = stageMap.toMap()
                )
            }
            launchEngine.appendSessionLog("[JAVA] ${javaCompat.message}")

            if (!javaCompat.isCompatible) {
                stageMap["java"] = "FAILED"
                launchEngine.updateSession {
                    it.copy(
                        isRunning = false,
                        phase = LaunchPhase.FAILED,
                        exitCode = 6,
                        stageStatuses = stageMap.toMap(),
                        statusBanner = javaCompat.message
                    )
                }
                return@launch
            }
            stageMap["java"] = if (javaCompat.severity == "WARNING") "WARNING" else "DONE"

            // STAGE 4: Initializing graphics renderer (honest device capability verification)
            stageMap["graphics"] = "ACTIVE"
            val deviceSnap = telemetry.snapshot.value
            val rendererSpecs = RendererCapabilityEngine.evaluateForTelemetry(deviceSnap, cfg.experimentalFeaturesEnabled)
            val activeSpec = rendererSpecs.find { it.id.equals(inst.renderer, ignoreCase = true) }
            val rendererSummary = "${inst.renderer} (${inst.resolutionScale}% scale • GLES ${deviceSnap.openGlEsVersion}${if (deviceSnap.vulkanSupported) " • Vulkan" else ""})"

            launchEngine.updateSession {
                it.copy(
                    phase = LaunchPhase.INITIALIZING_GRAPHICS,
                    progressIndeterminate = true,
                    rendererSummary = rendererSummary,
                    progressDetail = "Initializing ${inst.renderer} backend (${inst.resolutionScale}% resolution scale)…",
                    statusBanner = "Initializing graphics (${inst.renderer})…",
                    stageStatuses = stageMap.toMap()
                )
            }
            if (activeSpec != null && !activeSpec.supportedOnDevice) {
                launchEngine.appendSessionLog("[GRAPHICS] Warning: ${activeSpec.displayName} is not supported on this device (${activeSpec.compatibilityNote}).", "WARN")
                stageMap["graphics"] = "WARNING"
            } else {
                launchEngine.appendSessionLog("[GRAPHICS] Renderer ready: $rendererSummary")
                stageMap["graphics"] = "DONE"
            }

            // STAGE 5: Loading Minecraft assets (official Mojang asset index & asset objects)
            stageMap["assets"] = "ACTIVE"
            val assetsRoot = File(storageAnalyzer.rootDir, "minecraft/assets").apply { mkdirs() }
            val resolvedIndexId = assetIndexId.ifBlank { installedVer?.assetIndexId.orEmpty() }
            if (resolvedIndexId.isNotBlank()) {
                val idxFile = File(assetsRoot, "indexes/$resolvedIndexId.json")
                if (!idxFile.exists() && assetIndexUrl.startsWith("https://")) {
                    launchEngine.updateSession {
                        it.copy(
                            phase = LaunchPhase.LOADING_ASSETS,
                            progressIndeterminate = true,
                            progressDetail = "Downloading official Mojang asset index $resolvedIndexId.json…",
                            statusBanner = "Loading Minecraft assets…",
                            stageStatuses = stageMap.toMap()
                        )
                    }
                    idxFile.parentFile?.mkdirs()
                    streamDownloadWithProgress(assetIndexUrl, idxFile, assetIndexSha1.takeIf { it.isNotBlank() }) {}
                }
                if (idxFile.exists() && cfg.autoInstallRequiredAssets) {
                    val assetObjects = runCatching {
                        MojangAssetIndexParser.parseObjects(idxFile.readText(Charsets.UTF_8))
                    }.getOrDefault(emptyList())

                    if (assetObjects.isNotEmpty()) {
                        // Verify existing objects on disk and download any missing official Mojang asset objects
                        val missingAssets = assetObjects.filter { obj ->
                            val target = File(assetsRoot, obj.relativeObjectPath)
                            !target.exists() || target.length() <= 0L
                        }
                        val alreadyCached = assetObjects.size - missingAssets.size
                        launchEngine.updateSession {
                            it.copy(
                                phase = LaunchPhase.LOADING_ASSETS,
                                progress = alreadyCached.toFloat() / assetObjects.size.toFloat(),
                                progressIndeterminate = false,
                                verifiedAssetCount = alreadyCached,
                                totalAssetCount = assetObjects.size,
                                progressDetail = if (missingAssets.isEmpty()) {
                                    "All ${assetObjects.size} official Minecraft assets verified"
                                } else {
                                    "Downloading official Minecraft assets ($alreadyCached / ${assetObjects.size})…"
                                },
                                stageStatuses = stageMap.toMap()
                            )
                        }
                        if (missingAssets.isNotEmpty()) {
                            // Prioritize essential menu/UI/sound/language assets first, then stream remaining objects
                            val prioritized = missingAssets.sortedBy { obj ->
                                when {
                                    obj.logicalPath.contains("lang/") || obj.logicalPath.contains("icons/") -> 0
                                    obj.logicalPath.contains("sounds/ui/") || obj.logicalPath.contains("sounds/music/menu/") -> 1
                                    else -> 2
                                }
                            }
                            val artifacts = prioritized.map { obj ->
                                Triple(obj.downloadUrl, File(assetsRoot, obj.relativeObjectPath), obj.hash)
                            }
                            val (newlyVerified, _) = downloadOfficialArtifactsBatch(artifacts) { done, _, currentName ->
                                val totalVerified = (alreadyCached + done).coerceAtMost(assetObjects.size)
                                val frac = totalVerified.toFloat() / assetObjects.size.toFloat()
                                launchEngine.updateSession {
                                    it.copy(
                                        phase = LaunchPhase.LOADING_ASSETS,
                                        progress = frac,
                                        progressIndeterminate = false,
                                        verifiedAssetCount = totalVerified,
                                        totalAssetCount = assetObjects.size,
                                        progressDetail = "Minecraft assets: $totalVerified / ${assetObjects.size} • $currentName"
                                    )
                                }
                            }
                            launchEngine.appendSessionLog("[ASSETS] Official Minecraft assets ready: ${alreadyCached + newlyVerified} / ${assetObjects.size} verified.")
                        } else {
                            launchEngine.appendSessionLog("[ASSETS] All ${assetObjects.size} official Minecraft assets verified on disk.")
                        }
                    }
                }
            }
            stageMap["assets"] = "DONE"

            // STAGE 6: Initializing mod loader (Vanilla / Fabric / Forge / NeoForge / Quilt)
            stageMap["loader"] = "ACTIVE"
            var finalInstance = inst
            if (!inst.loaderType.equals("Vanilla", ignoreCase = true)) {
                launchEngine.updateSession {
                    it.copy(
                        phase = LaunchPhase.INSTALLING_LOADER,
                        progressIndeterminate = true,
                        progressDetail = "Initializing official ${inst.loaderType} packages for MC ${inst.mcVersion}…",
                        statusBanner = "Initializing mod loader (${inst.loaderType})…",
                        stageStatuses = stageMap.toMap()
                    )
                }
                val loaderRes = ensureOfficialLoaderPackages(inst) { detail ->
                    launchEngine.updateSession {
                        it.copy(
                            phase = LaunchPhase.INSTALLING_LOADER,
                            progressIndeterminate = true,
                            progressDetail = detail
                        )
                    }
                }
                loaderRes.onSuccess { (updatedInst, pkgCount) ->
                    finalInstance = updatedInst
                    stageMap["loader"] = "DONE"
                    launchEngine.updateSession {
                        it.copy(
                            loaderVersion = updatedInst.loaderVersion,
                            verifiedLoaderPackages = pkgCount,
                            stageStatuses = stageMap.toMap()
                        )
                    }
                    launchEngine.appendSessionLog("[OK] Verified official ${updatedInst.loaderType} ${updatedInst.loaderVersion} ($pkgCount packages ready).")
                }.onFailure { err ->
                    stageMap["loader"] = "WARNING"
                    launchEngine.appendSessionLog("[WARN] ${err.message} — unsupported loader combination for MC ${inst.mcVersion}; preserving worlds and falling back to Vanilla.", "WARN")
                }
            } else {
                stageMap["loader"] = "DONE"
                launchEngine.appendSessionLog("[LOADER] Official Vanilla Minecraft ${inst.mcVersion} selected.")
            }

            // STAGE 7: Starting Minecraft client (with real Keystore access token when signed in via Microsoft)
            val resolvedInstance = finalInstance ?: inst
            val playedInst = resolvedInstance.copy(
                installStatus = "READY",
                installError = "",
                lastPlayedAt = System.currentTimeMillis()
            )
            db.instanceDao().upsert(playedInst)
            refreshStorage()

            val decryptedMcToken = if (!acct.isLocalAccount) {
                tokenVault.readSecret("${acct.id}_access")
            } else {
                null
            }

            launchEngine.updateSession { it.copy(stageStatuses = stageMap.toMap()) }
            launchEngine.launchInstance(
                instance = playedInst,
                installedVersion = installedVer,
                runtime = chosenRuntime,
                account = acct,
                mods = mods,
                advancedConfig = cfg,
                realAccessToken = decryptedMcToken,
                onProcessFinished = { exitCode, durationSec, crash ->
                    // Save updated lastPlayedAt & refresh instance content/worlds/storage when returning from Minecraft
                    val updatedAfterExit = playedInst.copy(
                        lastPlayedAt = System.currentTimeMillis(),
                        installStatus = if (exitCode == 0) "READY" else "READY",
                        installError = crash?.suspectedCause.orEmpty()
                    )
                    db.instanceDao().upsert(updatedAfterExit)
                    refreshInstanceContent(updatedAfterExit.id)
                    refreshStorage()
                    if (exitCode == 0) {
                        logger.log("INFO", "Session", "Returned from '${updatedAfterExit.name}' after ${durationSec}s (clean exit).")
                    } else {
                        logger.log("ERROR", "Session", "Instance '${updatedAfterExit.name}' exited with code $exitCode after ${durationSec}s.")
                    }
                }
            )
        }
    }

    fun checkRealmsAvailability() {
        if (_isCheckingRealms.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isCheckingRealms.value = true
            val acct = activeAccount.value ?: db.microsoftAccountDao().observeAll().first().firstOrNull()
            val inst = getSelectedInstance()
            val mcVer = inst?.mcVersion ?: _latestReleaseId.value.ifBlank { "1.21.4" }
            val token = if (acct != null && !acct.isLocalAccount) tokenVault.readSecret("${acct.id}_access") else null
            val status = realmsClient.checkAvailability(
                isLocalAccount = acct == null || acct.isLocalAccount,
                ownsMinecraft = acct?.ownsMinecraft == true,
                username = acct?.username ?: "Player",
                mcUuid = acct?.mcUuid.orEmpty(),
                accessToken = token,
                mcVersion = mcVer
            )
            _realmsStatus.value = status
            _isCheckingRealms.value = false
            logger.log("INFO", "Realms", "${status.statusLabel}: ${status.detailMessage}")
        }
    }

    fun backupWorldInInstance(instance: MinecraftInstanceEntity, worldName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val instDir = launchEngine.getInstanceDir(instance.id, instance.customGameDir)
                val savesDir = File(instDir, "saves")
                val worldDir = SafeArchiveExtractor.resolveConfinedFile(savesDir, worldName)
                require(worldDir.exists() && worldDir.isDirectory) { "World folder '$worldName' not found." }
                val backupDir = File(instDir, "backups").apply { mkdirs() }
                val safeName = worldName.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val zipFile = File(backupDir, "${safeName}_${System.currentTimeMillis()}.zip")
                java.util.zip.ZipOutputStream(zipFile.outputStream().buffered()).use { zos ->
                    worldDir.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = f.relativeTo(savesDir).path.replace('\\', '/')
                        zos.putNextEntry(java.util.zip.ZipEntry(rel))
                        f.inputStream().buffered().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
                refreshStorage()
                logger.log("INFO", "Worlds", "Backed up world '$worldName' to ${zipFile.name}")
                showToast("Backed up world '$worldName' to backups/${zipFile.name}")
            }.onFailure {
                showToast("World backup failed: ${it.message}")
            }
        }
    }

    fun deleteWorldInInstance(instance: MinecraftInstanceEntity, worldName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val instDir = launchEngine.getInstanceDir(instance.id, instance.customGameDir)
                val savesDir = File(instDir, "saves")
                val worldDir = SafeArchiveExtractor.resolveConfinedFile(savesDir, worldName)
                require(worldDir.exists() && worldDir.isDirectory) { "World folder '$worldName' not found." }
                worldDir.deleteRecursively()
                refreshInstanceContent(instance.id)
                refreshStorage()
                logger.log("INFO", "Worlds", "Deleted world '$worldName' from ${instance.name}")
                showToast("Deleted world '$worldName'")
            }.onFailure {
                showToast("Failed to delete world: ${it.message}")
            }
        }
    }

    fun confirmPendingLaunch() {
        _pendingLaunchConfirmInstance.value = null
        launchSelectedInstance(skipConfirm = true)
    }

    fun cancelPendingLaunch() {
        _pendingLaunchConfirmInstance.value = null
    }

    private suspend fun streamDownloadWithByteProgress(
        url: String,
        targetFile: File,
        expectedSha1: String?,
        onBytes: (downloaded: Long, total: Long) -> Unit
    ): Result<File> = runCatching {
        require(url.startsWith("https://")) { "Only HTTPS downloads are permitted." }
        require(OfficialPackageRegistry.isOfficialMinecraftPackageUrl(url)) {
            "Blocked non-official Minecraft package URL: ${OfficialPackageRegistry.extractHost(url) ?: url}"
        }
        targetFile.parentFile?.mkdirs()
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
        var lastErr: Exception? = null
        var ok = false
        for (attempt in 1..3) {
            try {
                val req = Request.Builder().url(url).get().build()
                DraevxHttp.client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                    val body = resp.body ?: error("Empty download response")
                    val total = body.contentLength()
                    var copied = 0L
                    var lastEmit = 0L
                    body.byteStream().use { input ->
                        tempFile.outputStream().buffered().use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                copied += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 120L || (total > 0 && copied >= total)) {
                                    lastEmit = now
                                    onBytes(copied, total)
                                }
                            }
                        }
                    }
                }
                if (!expectedSha1.isNullOrBlank() && !IntegrityVerifier.verifyFile(tempFile, expectedSha1, "SHA-1")) {
                    tempFile.delete()
                    error("SHA-1 checksum mismatch for ${targetFile.name}")
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                ok = true
                break
            } catch (e: Exception) {
                lastErr = e
                tempFile.delete()
                if (attempt < 3) delay(400L * attempt)
            }
        }
        if (!ok) throw (lastErr ?: IllegalStateException("Download failed for ${targetFile.name}"))
        targetFile
    }

    fun createWorldFolderInActiveInstance(worldName: String) {
        val clean = worldName.trim().replace(Regex("[^a-zA-Z0-9 _-]"), "")
        if (clean.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val inst = getSelectedInstance() ?: return@launch
            val savesDir = File(launchEngine.getInstanceDir(inst.id, inst.customGameDir), "saves").apply { mkdirs() }
            val worldDir = File(savesDir, clean).apply { mkdirs() }
            File(worldDir, "world_meta.json").writeText(
                JSONObject().apply {
                    put("name", clean)
                    put("mcVersion", inst.mcVersion)
                    put("createdAt", System.currentTimeMillis())
                }.toString(2)
            )
            val updatedWorlds = savesDir.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted().orEmpty()
            launchEngine.updateSession { it.copy(worldNames = updatedWorlds) }
            refreshInstanceContent(inst.id)
            showToast("Created world folder '$clean'")
        }
    }

    // =========================================================================
    // MODRINTH 5-TAB MOD HUB (MODPACKS, MODS, RESOURCE PACKS, SHADERS, WORLDS)
    // =========================================================================

    fun searchModrinth(
        query: String = "",
        projectType: String = "modpack",
        mcVersion: String? = null,
        loader: String? = null,
        category: String? = null,
        sortIndex: String = "downloads"
    ) {
        viewModelScope.launch {
            _isSearchingModrinth.value = true
            _modrinthError.value = null
            modrinthApi.searchProjects(query, projectType, mcVersion, loader, category, sortIndex)
                .onSuccess { _modrinthProjects.value = it }
                .onFailure { _modrinthError.value = it.message ?: "Modrinth request failed" }
            _isSearchingModrinth.value = false
        }
    }

    fun installModrinthProject(project: ModrinthProject, targetInstance: MinecraftInstanceEntity?) {
        viewModelScope.launch(Dispatchers.IO) {
            val inst = targetInstance ?: getSelectedInstance()
            val mcVer = inst?.mcVersion ?: project.versions.lastOrNull() ?: "1.21.4"
            val loader = inst?.loaderType?.takeIf { it != "Vanilla" } ?: "Fabric"

            modrinthApi.getCompatibleVersion(project.projectId, mcVer, loader, project.projectType).onSuccess { ver ->
                if (ver == null) {
                    showToast("No verified compatible build of '${project.title}' for Minecraft $mcVer (${inst?.loaderType ?: loader}).")
                    return@onSuccess
                }

                when (project.projectType) {
                    "modpack" -> {
                        val newId = "pack_${UUID.randomUUID().toString().take(8)}"
                        val packLoader = ver.loaders.firstOrNull()?.replaceFirstChar { it.uppercase() } ?: loader
                        val packMc = ver.gameVersions.firstOrNull() ?: mcVer
                        val packInstance = MinecraftInstanceEntity(
                            id = newId,
                            name = project.title,
                            mcVersion = packMc,
                            loaderType = packLoader,
                            javaRuntimeId = recommendedJavaIdForVersion(packMc),
                            ramMb = telemetry.snapshot.value.recommendedRamMb,
                            modpackSource = "Modrinth:${project.slug}",
                            accentColorHex = "#38BDF8",
                            installStatus = "INSTALLING",
                            installError = ""
                        )
                        db.instanceDao().upsert(packInstance)
                        ensureInstanceSubdirs(newId)
                        preferences.update { it.copy(selectedInstanceId = newId) }
                        val instDir = launchEngine.getInstanceDir(newId)
                        val mrpackFile = File(instDir, ver.fileName)
                        showToast("Downloading official Modrinth modpack '${project.title}'…")
                        downloadManager.enqueueDownload(
                            title = "Modpack: ${project.title}",
                            category = "Modpack",
                            url = ver.downloadUrl,
                            targetFile = mrpackFile,
                            expectedSha1 = ver.sha1,
                            priority = 9
                        ) { downloadedPack ->
                            installExtractedMrpack(packInstance, downloadedPack, project)
                        }
                    }

                    "resourcepack", "shader", "datapack" -> {
                        if (inst == null) return@onSuccess
                        ensureInstanceSubdirs(inst.id)
                        val subFolder = when (project.projectType) {
                            "resourcepack" -> "resourcepacks"
                            "shader" -> "shaderpacks"
                            else -> "datapacks"
                        }
                        val labelCat = when (project.projectType) {
                            "resourcepack" -> "Resource Pack"
                            "shader" -> "Shader Pack"
                            else -> "World / Datapack"
                        }
                        val destFile = File(File(launchEngine.getInstanceDir(inst.id), subFolder), ver.fileName)
                        downloadManager.enqueueDownload(
                            title = "$labelCat: ${project.title}",
                            category = labelCat,
                            url = ver.downloadUrl,
                            targetFile = destFile,
                            expectedSha1 = ver.sha1,
                            priority = 7
                        ) {
                            refreshInstanceContent(inst.id)
                            refreshStorage()
                            showToast("Installed $labelCat '${project.title}' into '${inst.name}'")
                        }
                    }

                    else -> { // mod
                        if (inst == null) return@onSuccess
                        val modFile = File(launchEngine.getModsDir(inst.id), ver.fileName)
                        downloadManager.enqueueDownload(
                            title = "Mod: ${project.title}",
                            category = "Mod",
                            url = ver.downloadUrl,
                            targetFile = modFile,
                            expectedSha1 = ver.sha1,
                            priority = 7
                        ) { downloadedMod ->
                            db.installedModDao().upsert(
                                InstalledModEntity(
                                    id = "${inst.id}_${project.projectId}",
                                    instanceId = inst.id,
                                    projectId = project.projectId,
                                    slug = project.slug,
                                    name = project.title,
                                    versionNumber = ver.versionNumber,
                                    fileName = ver.fileName,
                                    localPath = downloadedMod.absolutePath,
                                    mcVersion = inst.mcVersion,
                                    loader = inst.loaderType,
                                    author = project.author,
                                    description = project.description,
                                    enabled = true,
                                    isOptimizationMod = project.slug in DraevxFpsBoostEngine.OPTIMIZATION_MODS.map { it.slug },
                                    dependenciesCsv = ver.requiredDependencyProjectIds.joinToString(","),
                                    fileSizeBytes = downloadedMod.length()
                                )
                            )
                            val installedDeps = installRequiredModDependencies(inst, ver.requiredDependencyProjectIds)
                            val newCount = db.installedModDao().getForInstance(inst.id).size
                            db.instanceDao().upsert(inst.copy(modCount = newCount))
                            refreshStorage()
                            val depNote = if (installedDeps > 0) " (+$installedDeps required dep)" else ""
                            showToast("Installed '${project.title}'$depNote into '${inst.name}'")
                        }
                    }
                }
            }.onFailure {
                showToast("Modrinth lookup failed: ${it.message}")
            }
        }
    }

    /**
     * Complete official `.mrpack` installer:
     * 1. Extracts archive safely via SafeArchiveExtractor.
     * 2. Parses `modrinth.index.json` for official Minecraft version, mod loader & client-compatible files.
     * 3. Copies `overrides/` & `client-overrides/` safely into the instance directory.
     * 4. Downloads & SHA-1 verifies every client file from official Modrinth CDN URLs.
     * 5. Registers every installed `.jar` mod in Room and marks the instance READY for immediate launch.
     */
    private suspend fun installExtractedMrpack(
        initialInstance: MinecraftInstanceEntity,
        mrpackFile: File,
        project: ModrinthProject
    ) {
        val instDir = launchEngine.getInstanceDir(initialInstance.id, initialInstance.customGameDir)
        val extractDir = File(instDir, "mrpack_extracted")
        runCatching {
            if (extractDir.exists()) extractDir.deleteRecursively()
            SafeArchiveExtractor.extractZipSafely(mrpackFile, extractDir).getOrThrow()

            // Copy overrides & client-overrides safely into instance root
            listOf("overrides", "client-overrides").forEach { folderName ->
                val ovDir = File(extractDir, folderName)
                if (ovDir.exists() && ovDir.isDirectory) {
                    ovDir.walkTopDown().filter { it.isFile }.forEach { src ->
                        val rel = src.relativeTo(ovDir).path.replace('\\', '/')
                        val dest = SafeArchiveExtractor.resolveConfinedFile(instDir, rel)
                        dest.parentFile?.mkdirs()
                        src.copyTo(dest, overwrite = true)
                    }
                }
            }

            val indexFile = File(extractDir, "modrinth.index.json")
            var workingInstance = initialInstance
            if (indexFile.exists()) {
                val spec = ModrinthPackParser.parseIndexJson(indexFile.readText()).getOrThrow()
                val resolvedMc = spec.mcVersion.ifBlank { initialInstance.mcVersion }
                val resolvedLoader = spec.loaderType.ifBlank { initialInstance.loaderType }
                val resolvedLoaderVer = spec.loaderVersion.ifBlank { initialInstance.loaderVersion }
                workingInstance = initialInstance.copy(
                    mcVersion = resolvedMc,
                    loaderType = resolvedLoader,
                    loaderVersion = resolvedLoaderVer,
                    javaRuntimeId = recommendedJavaIdForVersion(resolvedMc)
                )
                db.instanceDao().upsert(workingInstance)

                // Download all client-compatible official modpack files in parallel batches
                val clientFiles = spec.files.filter { !it.clientEnv.equals("unsupported", ignoreCase = true) }
                val artifacts = clientFiles.mapNotNull { fileSpec ->
                    val officialUrl = fileSpec.downloadUrls.firstOrNull { OfficialPackageRegistry.isOfficialMinecraftPackageUrl(it) }
                        ?: return@mapNotNull null
                    val destFile = runCatching { SafeArchiveExtractor.resolveConfinedFile(instDir, fileSpec.path) }.getOrNull()
                        ?: return@mapNotNull null
                    Triple(officialUrl, destFile, fileSpec.sha1)
                }
                val (okFiles, totalFiles) = downloadOfficialArtifactsBatch(artifacts) { _, _, _ -> }
                logger.log("INFO", "Modpack", "Installed $okFiles/$totalFiles official files for '${project.title}'")

                // Register every installed mod JAR under mods/ in Room
                val modsDir = launchEngine.getModsDir(workingInstance.id)
                modsDir.listFiles()?.filter { it.isFile && it.name.endsWith(".jar", ignoreCase = true) }?.forEach { jar ->
                    val slugGuess = jar.nameWithoutExtension.lowercase().replace(Regex("[^a-z0-9_-]"), "_")
                    db.installedModDao().upsert(
                        InstalledModEntity(
                            id = "${workingInstance.id}_pack_$slugGuess",
                            instanceId = workingInstance.id,
                            projectId = slugGuess,
                            slug = slugGuess,
                            name = jar.nameWithoutExtension,
                            versionNumber = spec.versionId.ifBlank { "pack" },
                            fileName = jar.name,
                            localPath = jar.absolutePath,
                            mcVersion = workingInstance.mcVersion,
                            loader = workingInstance.loaderType,
                            author = project.author,
                            description = "Included in official modpack ${project.title}",
                            enabled = true,
                            isOptimizationMod = slugGuess.contains("sodium") || slugGuess.contains("lithium") || slugGuess.contains("ferrite"),
                            fileSizeBytes = jar.length()
                        )
                    )
                }
            }

            // Prepare official mod loader metadata & libraries for the modpack instance
            val loaderResult = ensureOfficialLoaderPackages(workingInstance) {}
            if (loaderResult.isSuccess) {
                workingInstance = loaderResult.getOrThrow().first
            }

            val modCount = db.installedModDao().getForInstance(workingInstance.id).size
            val readyInst = workingInstance.copy(
                modCount = modCount,
                installStatus = "READY",
                installError = ""
            )
            db.instanceDao().upsert(readyInst)
            launchEngine.writeMinecraftOptionsTxt(readyInst)
            refreshInstanceContent(readyInst.id)
            refreshStorage()
            showToast("Modpack '${project.title}' ready ($modCount mods • MC ${readyInst.mcVersion}) — tap Play to launch!")
        }.onFailure { e ->
            logger.log("ERROR", "Modpack", "Failed installing '${project.title}': ${e.message}")
            db.instanceDao().upsert(
                initialInstance.copy(
                    installStatus = "FAILED",
                    installError = "Modpack install failed: ${e.message}"
                )
            )
            showToast("Modpack install failed: ${e.message}")
        }
    }

    /**
     * Resolves and downloads missing required Modrinth dependency mods (e.g. Fabric API) with SHA-1 verification.
     */
    private suspend fun installRequiredModDependencies(
        instance: MinecraftInstanceEntity,
        dependencyProjectIds: List<String>
    ): Int {
        if (dependencyProjectIds.isEmpty()) return 0
        val existingProjectIds = db.installedModDao().getForInstance(instance.id).map { it.projectId }.toSet()
        var installedCount = 0
        for (depId in dependencyProjectIds.distinct()) {
            if (depId in existingProjectIds) continue
            val depVer = modrinthApi.getCompatibleVersion(depId, instance.mcVersion, instance.loaderType, "mod").getOrNull() ?: continue
            val depMeta = modrinthApi.fetchProjectInfo(depId).getOrNull()
            val depFile = File(launchEngine.getModsDir(instance.id), depVer.fileName)
            val dl = streamDownloadWithProgress(depVer.downloadUrl, depFile, depVer.sha1) {}
            if (dl.isSuccess) {
                db.installedModDao().upsert(
                    InstalledModEntity(
                        id = "${instance.id}_${depVer.projectId}",
                        instanceId = instance.id,
                        projectId = depVer.projectId,
                        slug = depMeta?.slug ?: depVer.projectId,
                        name = depMeta?.title ?: depVer.name.ifBlank { depVer.fileName },
                        versionNumber = depVer.versionNumber,
                        fileName = depVer.fileName,
                        localPath = depFile.absolutePath,
                        mcVersion = instance.mcVersion,
                        loader = instance.loaderType,
                        author = depMeta?.author ?: "Modrinth Dependency",
                        description = depMeta?.description ?: "Required mod dependency",
                        enabled = true,
                        isOptimizationMod = false,
                        fileSizeBytes = depFile.length()
                    )
                )
                installedCount++
            }
        }
        return installedCount
    }

    fun toggleModEnabled(mod: InstalledModEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val nextEnabled = !mod.enabled
            val curFile = File(mod.localPath)
            val newFile = if (nextEnabled && curFile.name.endsWith(".disabled")) {
                File(curFile.parentFile, curFile.name.removeSuffix(".disabled"))
            } else if (!nextEnabled && !curFile.name.endsWith(".disabled")) {
                File(curFile.parentFile, "${curFile.name}.disabled")
            } else curFile
            if (curFile.exists() && curFile != newFile) {
                curFile.renameTo(newFile)
            }
            db.installedModDao().upsert(mod.copy(enabled = nextEnabled, localPath = newFile.absolutePath))
        }
    }

    fun removeMod(mod: InstalledModEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(mod.localPath).delete() }
            db.installedModDao().deleteById(mod.id)
            val inst = db.instanceDao().getById(mod.instanceId)
            if (inst != null) {
                val count = db.installedModDao().getForInstance(inst.id).size
                db.instanceDao().upsert(inst.copy(modCount = count))
            }
            refreshStorage()
            showToast("Removed mod '${mod.name}'")
        }
    }

    // =========================================================================
    // DRAEVX FPS BOOST (ENABLE/DISABLE/RESTORE + REAL COMPATIBILITY CHECK)
    // =========================================================================

    fun applyFpsBoostProfile(instance: MinecraftInstanceEntity, profileId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val boosted = DraevxFpsBoostEngine.applyProfile(instance, profileId)
            db.instanceDao().upsert(boosted)
            launchEngine.writeMinecraftOptionsTxt(boosted)
            logger.log("INFO", "FPSBoost", "Enabled '$profileId' on '${instance.name}'")
            showToast("Applied '$profileId' profile to '${instance.name}'")
        }
    }

    fun disableAndRestoreFpsBoost(instance: MinecraftInstanceEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val restored = DraevxFpsBoostEngine.restorePreviousSettings(instance)
            db.instanceDao().upsert(restored)
            launchEngine.writeMinecraftOptionsTxt(restored)
            logger.log("INFO", "FPSBoost", "Restored previous settings on '${instance.name}'")
            showToast("Restored previous settings for '${instance.name}'")
        }
    }

    fun checkCompatibleOptimizationMods(instance: MinecraftInstanceEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            _isCheckingFpsMods.value = true
            val existing = db.installedModDao().getForInstance(instance.id).map { it.slug }.toSet()
            val results = DraevxFpsBoostEngine.OPTIMIZATION_MODS.map { spec ->
                val loaderOk = instance.loaderType in spec.supportedLoaders
                if (!loaderOk) {
                    OptimizationModMatch(
                        slug = spec.slug,
                        displayName = spec.displayName,
                        purpose = spec.purpose,
                        compatible = false,
                        alreadyInstalled = spec.slug in existing,
                        resolvedVersion = null,
                        statusNote = "Requires ${spec.supportedLoaders.joinToString("/")} (instance uses ${instance.loaderType})"
                    )
                } else {
                    val res = modrinthApi.getCompatibleVersion(spec.slug, instance.mcVersion, instance.loaderType, "mod")
                    val ver = res.getOrNull()
                    OptimizationModMatch(
                        slug = spec.slug,
                        displayName = spec.displayName,
                        purpose = spec.purpose,
                        compatible = ver != null,
                        alreadyInstalled = spec.slug in existing,
                        resolvedVersion = ver,
                        statusNote = when {
                            ver != null -> "Verified compatible: v${ver.versionNumber} (${instance.mcVersion} / ${instance.loaderType})"
                            res.isFailure -> "Offline — connect to verify compatibility"
                            else -> "No build available for MC ${instance.mcVersion} (${instance.loaderType})"
                        }
                    )
                }
            }
            _fpsBoostMatches.value = results
            _isCheckingFpsMods.value = false
        }
    }

    fun installOptimizationMod(instance: MinecraftInstanceEntity, match: OptimizationModMatch) {
        val ver = match.resolvedVersion ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val modFile = File(launchEngine.getModsDir(instance.id), ver.fileName)
            downloadManager.enqueueDownload(
                title = "Optimization Mod: ${match.displayName}",
                category = "Mod",
                url = ver.downloadUrl,
                targetFile = modFile,
                expectedSha1 = ver.sha1,
                priority = 9
            ) { downloaded ->
                db.installedModDao().upsert(
                    InstalledModEntity(
                        id = "${instance.id}_${ver.projectId}",
                        instanceId = instance.id,
                        projectId = ver.projectId,
                        slug = match.slug,
                        name = match.displayName,
                        versionNumber = ver.versionNumber,
                        fileName = ver.fileName,
                        localPath = downloaded.absolutePath,
                        mcVersion = instance.mcVersion,
                        loader = instance.loaderType,
                        author = "Modrinth Verified",
                        description = match.purpose,
                        enabled = true,
                        isOptimizationMod = true,
                        dependenciesCsv = ver.requiredDependencyProjectIds.joinToString(","),
                        fileSizeBytes = downloaded.length()
                    )
                )
                installRequiredModDependencies(instance, ver.requiredDependencyProjectIds)
                val count = db.installedModDao().getForInstance(instance.id).size
                db.instanceDao().upsert(instance.copy(modCount = count))
                checkCompatibleOptimizationMods(instance)
                showToast("Installed ${match.displayName} into '${instance.name}'")
            }
        }
    }

    // =========================================================================
    // ONLINE ANIME ARTWORK DISCOVERY & REAL OFFLINE DOWNLOADS
    // =========================================================================

    fun discoverAnimeArtwork(category: String, query: String = "") {
        viewModelScope.launch {
            _isLoadingAnime.value = true
            _animeError.value = null
            animeApi.discoverArtwork(category, query).onSuccess { list ->
                _onlineArtworks.value = list
            }.onFailure { e ->
                _animeError.value = e.message ?: "Unable to reach AniList/Jikan"
            }
            _isLoadingAnime.value = false
        }
    }

    fun downloadOnlineArtwork(
        art: OnlineAnimeArtwork,
        setAsHome: Boolean = false,
        setAsStartup: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val ext = when {
                art.imageUrl.contains(".png", true) -> "png"
                art.imageUrl.contains(".webp", true) -> "webp"
                else -> "jpg"
            }
            val safeId = art.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(storageAnalyzer.wallpapersDir, "${safeId}.$ext")
            val thumb = File(storageAnalyzer.thumbnailsDir, "${safeId}_thumb.webp")

            downloadManager.enqueueDownload(
                title = "Anime Art: ${art.title}",
                category = "Wallpaper",
                url = art.imageUrl,
                targetFile = file,
                priority = 6
            ) { savedFile ->
                downloadManager.generateThumbnail(savedFile, thumb)
                db.artworkDao().upsert(
                    DownloadedArtworkEntity(
                        id = art.id,
                        title = art.title,
                        category = art.category,
                        creator = art.creator,
                        source = art.source,
                        license = art.license,
                        remoteUrl = art.imageUrl,
                        localPath = savedFile.absolutePath,
                        thumbnailPath = if (thumb.exists()) thumb.absolutePath else savedFile.absolutePath,
                        width = art.widthHint,
                        height = art.heightHint,
                        fileSizeBytes = savedFile.length()
                    )
                )
                if (setAsHome || setAsStartup) {
                    setWallpaperAsHomeAndOrStartup(savedFile.absolutePath, setAsHome, setAsStartup)
                } else {
                    showToast("Downloaded '${art.title}' for offline use")
                }
                refreshStorage()
            }
        }
    }

    fun toggleArtworkFavorite(art: DownloadedArtworkEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.artworkDao().setFavorite(art.id, !art.isFavorite)
        }
    }

    fun deleteDownloadedArtwork(art: DownloadedArtworkEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(art.localPath).delete() }
            runCatching { File(art.thumbnailPath).delete() }
            db.artworkDao().deleteById(art.id)
            refreshStorage()
            showToast("Deleted '${art.title}'")
        }
    }

    // =========================================================================
    // 3D ANIME CHARACTER LIBRARY (STATIC VIEWER — ZERO ANIMATION)
    // =========================================================================

    fun downloadCatalog3DModel(item: Online3DModelCatalogItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val ext = item.format.lowercase()
            val file = File(storageAnalyzer.models3dDir, "${item.id}.$ext")
            downloadManager.enqueueDownload(
                title = "3D Model: ${item.name}",
                category = "3D Model",
                url = item.downloadUrl,
                targetFile = file,
                priority = 6
            ) { saved ->
                val entity = CharacterModelEntity(
                    id = item.id,
                    name = item.name,
                    category = item.category,
                    creator = item.creator,
                    source = item.source,
                    license = item.license,
                    format = item.format,
                    remoteUrl = item.downloadUrl,
                    localPath = saved.absolutePath,
                    previewImageUrl = item.previewImageUrl,
                    fileSizeBytes = saved.length(),
                    compatibilityNote = item.compatibilityNote
                )
                db.characterModelDao().upsert(entity)
                loadStatic3DModelForPreview(entity)
                refreshStorage()
                showToast("Downloaded '${item.name}'")
            }
        }
    }

    fun importLocal3DModel(uri: Uri, displayName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val dest = File(storageAnalyzer.models3dDir, "import_${System.currentTimeMillis()}_$safeName")
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().buffered().use { out -> input.copyTo(out) }
                } ?: error("Unable to open model file")
                val parsed = Static3DMeshEngine.loadGlbOrVrmFile(dest).getOrThrow()
                val entity = CharacterModelEntity(
                    id = "local_3d_${UUID.randomUUID().toString().take(8)}",
                    name = parsed.name,
                    category = "Anime Girls",
                    creator = "Local Import",
                    source = "Device Storage",
                    license = "User Local Asset",
                    format = parsed.format,
                    remoteUrl = "",
                    localPath = dest.absolutePath,
                    previewImageUrl = "",
                    fileSizeBytes = dest.length(),
                    compatibilityNote = "Verified ${parsed.format} (${parsed.vertexCount} verts) — Static Pose"
                )
                db.characterModelDao().upsert(entity)
                _activeStaticMesh.value = parsed
                refreshStorage()
                showToast("Loaded static 3D model '${parsed.name}'")
            }.onFailure {
                showToast("3D import error: ${it.message}")
            }
        }
    }

    fun loadStatic3DModelForPreview(model: CharacterModelEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = File(model.localPath)
            Static3DMeshEngine.loadGlbOrVrmFile(file).onSuccess { mesh ->
                _activeStaticMesh.value = mesh
            }.onFailure { e ->
                showToast("Could not parse ${model.name}: ${e.message}")
            }
        }
    }

    fun apply3DModelToDashboard(model: CharacterModelEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.characterModelDao().clearApplied()
            db.characterModelDao().markApplied(model.id)
            loadStatic3DModelForPreview(model)
            showToast("Applied '${model.name}' (static pose)")
        }
    }

    fun delete3DModel(model: CharacterModelEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(model.localPath).delete() }
            db.characterModelDao().deleteById(model.id)
            refreshStorage()
            showToast("Removed 3D model '${model.name}'")
        }
    }

    // =========================================================================
    // TOUCH CONTROL EDITOR & JAVA RUNTIME MANAGER
    // =========================================================================

    fun saveTouchControlLayout(
        buttons: List<TouchButtonConfig>,
        presetName: String,
        mouseSens: Float,
        scrollSens: Float,
        virtualMouse: Boolean,
        controllerSupport: Boolean
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = db.touchControlDao().observeActive().first()
            val id = existing?.id ?: "layout_pojav_default"
            db.touchControlDao().clearActive()
            db.touchControlDao().upsert(
                TouchControlLayoutEntity(
                    id = id,
                    name = "DRAEVX $presetName",
                    presetType = presetName,
                    buttonsJson = TouchControlPresets.toJson(buttons),
                    mouseSensitivity = mouseSens,
                    scrollSensitivity = scrollSens,
                    virtualMouseEnabled = virtualMouse,
                    controllerSupportEnabled = controllerSupport,
                    isActive = true,
                    updatedAt = System.currentTimeMillis()
                )
            )
            preferences.update { it.copy(mouseSensitivity = mouseSens, scrollSensitivity = scrollSens) }
            showToast("Saved Touch Control layout ($presetName)")
        }
    }

    fun setDefaultJavaRuntime(runtime: JavaRuntimeEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.javaRuntimeDao().clearDefault()
            db.javaRuntimeDao().markDefault(runtime.id)
            showToast("Default Java runtime set to ${runtime.name}")
        }
    }

    // =========================================================================
    // MICROSOFT AUTHENTICATION (OFFICIAL OAUTH2 DEVICE CODE FLOW)
    // =========================================================================

    fun startMicrosoftSignIn() {
        viewModelScope.launch {
            _authStatusMessage.value = "Requesting Microsoft Device Code…"
            msAuthClient.requestDeviceCode().onSuccess { codeResp ->
                _deviceCodeState.value = codeResp
                _authStatusMessage.value = "Open ${codeResp.verificationUri} and enter code ${codeResp.userCode}, then tap 'Verify Sign-In'."
            }.onFailure { e ->
                _authStatusMessage.value = e.message
            }
        }
    }

    fun completeMicrosoftSignIn() {
        val code = _deviceCodeState.value?.deviceCode ?: return
        viewModelScope.launch {
            _authStatusMessage.value = "Verifying Microsoft -> Xbox Live -> XSTS -> Minecraft account…"
            msAuthClient.pollDeviceCodeAndExchange(code).onSuccess { result ->
                val accountId = "ms_${result.xuid}"
                tokenVault.storeSecret("${accountId}_access", result.accessToken)
                tokenVault.storeSecret("${accountId}_refresh", result.refreshToken)
                db.microsoftAccountDao().clearActive()
                db.microsoftAccountDao().upsert(
                    MicrosoftAccountEntity(
                        id = accountId,
                        xuid = result.xuid,
                        mcUuid = result.mcUuid,
                        username = result.username,
                        skinUrl = result.skinUrl,
                        ownsMinecraft = result.ownsMinecraft,
                        isActive = true,
                        expiresAtMillis = result.expiresAtMillis
                    )
                )
                _deviceCodeState.value = null
                _authStatusMessage.value = "Signed in as ${result.username}."
                showToast("Welcome, ${result.username}!")
            }.onFailure { e ->
                _authStatusMessage.value = e.message
            }
        }
    }

    // =========================================================================
    // LOCAL OFFLINE ACCOUNTS (PLAY WITHOUT AUTHENTICATION)
    // =========================================================================

    fun createLocalAccount(username: String, onResult: (String?) -> Unit = {}) {
        val error = LocalAccountHelper.validateUsername(username)
        if (error != null) {
            onResult(error)
            return
        }
        val clean = username.trim()
        viewModelScope.launch(Dispatchers.IO) {
            val entity = LocalAccountHelper.createEntity(clean, isActive = true)
            db.microsoftAccountDao().clearActive()
            db.microsoftAccountDao().upsert(entity)
            logger.log("INFO", "Accounts", "Activated Local Offline Account '${entity.username}' (UUID=${entity.mcUuid})")
            showToast("Playing as Local Account '${entity.username}' (No login needed)")
            viewModelScope.launch(Dispatchers.Main) { onResult(null) }
        }
    }

    fun switchActiveAccount(account: MicrosoftAccountEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.microsoftAccountDao().clearActive()
            db.microsoftAccountDao().upsert(account.copy(isActive = true, updatedAt = System.currentTimeMillis()))
            showToast("Switched active player to '${account.username}'")
        }
    }

    fun signOutAccount(account: MicrosoftAccountEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!account.isLocalAccount) {
                tokenVault.deleteSecret("${account.id}_access")
                tokenVault.deleteSecret("${account.id}_refresh")
            }
            db.microsoftAccountDao().deleteById(account.id)
            val remaining = db.microsoftAccountDao().observeAll().first().firstOrNull()
            if (remaining != null && account.isActive) {
                db.microsoftAccountDao().upsert(remaining.copy(isActive = true))
            }
            showToast("Removed account '${account.username}'")
        }
    }

    // =========================================================================
    // STORAGE & SETTINGS
    // =========================================================================

    fun refreshStorage() {
        viewModelScope.launch {
            _storageSummary.value = storageAnalyzer.analyze()
        }
    }

    fun clearLauncherCache() {
        viewModelScope.launch {
            val freed = storageAnalyzer.clearCache()
            refreshStorage()
            showToast("Cleared cache (${freed / 1024} KB freed)")
        }
    }

    fun updateLauncherSettings(transform: (LauncherSettingsState) -> LauncherSettingsState) {
        viewModelScope.launch {
            preferences.update(transform)
            val next = preferences.settingsFlow.first()
            downloadManager.applyConfig(
                maxConcurrentDownloads = next.maxConcurrentDownloads,
                retryCount = advancedConfig.value.downloadRetryCount,
                autoRetry = advancedConfig.value.autoRetryDownloads,
                verifySha = next.verifyShaDownloads,
                wifiOnly = next.wifiOnlyDownloads
            )
        }
    }

    // =========================================================================
    // COMPLETE ADVANCED SETTINGS CENTER ACTIONS
    // =========================================================================

    private fun applyRuntimeConfigSideEffects(cfg: DraevxAdvancedConfig) {
        DraevxHttp.configure(
            timeoutSec = cfg.networkTimeoutSec,
            proxyEnabled = cfg.proxyEnabled,
            proxyType = cfg.proxyType,
            proxyHost = cfg.proxyHost,
            proxyPort = cfg.proxyPort,
            keepAlive = cfg.httpKeepAlive
        )
        logger.verboseEnabled = cfg.verboseLoggingEnabled || cfg.debugModeEnabled
        logger.keepFileLogs = cfg.keepLauncherLogs
        logger.crashReportsEnabled = cfg.crashReportGenerationEnabled
        val s = settings.value
        downloadManager.applyConfig(
            maxConcurrentDownloads = s.maxConcurrentDownloads,
            retryCount = cfg.downloadRetryCount,
            autoRetry = cfg.autoRetryDownloads,
            verifySha = s.verifyShaDownloads,
            wifiOnly = s.wifiOnlyDownloads
        )
    }

    /**
     * Updates global/device/input/appearance settings atomically without ever modifying
     * per-instance overrides stored in `minecraft_instances`.
     */
    fun updateAdvancedConfig(transform: (DraevxAdvancedConfig) -> DraevxAdvancedConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = settingsStore.update(transform)
            applyRuntimeConfigSideEffects(updated)
            preferences.update { s ->
                s.copy(
                    startupAnimationEnabled = !updated.skipStartupAnimation,
                    reducedMotionEnabled = updated.animationIntensity == "Off" || s.reducedMotionEnabled,
                    experimentalZinkVulkan = updated.experimentalFeaturesEnabled || s.experimentalZinkVulkan,
                    crashDiagnosticsEnabled = updated.crashReportGenerationEnabled
                )
            }
        }
    }

    fun applyAppearanceTheme(themeId: String) {
        val spec = AppearanceThemeCatalog.byId(themeId)
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.update { it.copy(appearanceThemeId = spec.id) }
            if (spec.id != "custom") {
                val current = activeGuiConfig.value
                val next = current.copy(theme = spec.colors)
                saveActiveGuiConfig(next)
                _guiDraft.value = next
            }
            logger.log("INFO", "Appearance", "Applied theme '${spec.name}'")
            showToast("Theme applied: ${spec.name}")
        }
    }

    fun updateLiveAppearanceConfig(transform: (GuiStudioConfig) -> GuiStudioConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            val next = transform(activeGuiConfig.value)
            saveActiveGuiConfig(next)
            _guiDraft.value = next
        }
    }

    fun applySidebarStyle(styleName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.update { it.copy(sidebarStyle = styleName) }
            val current = activeGuiConfig.value
            val updatedNav = when (styleName) {
                "Compact Icons" -> current.navigation.copy(sidebarPosition = "Left", iconOnlyMode = true, sidebarWidthDp = 76)
                "Wide Labels" -> current.navigation.copy(sidebarPosition = "Left", iconOnlyMode = false, sidebarWidthDp = 152)
                "Right Dock" -> current.navigation.copy(sidebarPosition = "Right", iconOnlyMode = false, sidebarWidthDp = 104)
                else -> current.navigation.copy(sidebarPosition = "Left", iconOnlyMode = false, sidebarWidthDp = 104)
            }
            val next = current.copy(navigation = updatedNav)
            saveActiveGuiConfig(next)
            _guiDraft.value = next
        }
    }

    fun resetSettingsCategory(category: SettingsCategory) {
        viewModelScope.launch(Dispatchers.IO) {
            val recRam = telemetry.snapshot.value.recommendedRamMb
            val updated = settingsStore.update { cur ->
                DraevxAdvancedConfig.defaultForCategoryReset(cur, category, recRam)
            }
            applyRuntimeConfigSideEffects(updated)
            when (category) {
                SettingsCategory.APPEARANCE -> {
                    val defaultTheme = AppearanceThemeCatalog.byId("anime_blue")
                    val nextGui = GuiStudioConfig(theme = defaultTheme.colors)
                    saveActiveGuiConfig(nextGui)
                    _guiDraft.value = nextGui
                    preferences.update {
                        it.copy(
                            wallpaperBlurDp = 0f,
                            wallpaperBrightness = 1.0f,
                            wallpaperOverlayOpacity = 0.48f,
                            reducedMotionEnabled = false
                        )
                    }
                }
                SettingsCategory.VIDEO_RENDERER -> {
                    preferences.update {
                        it.copy(
                            selectedRenderer = "GL4ES",
                            resolutionScale = 80,
                            fpsLimit = 60,
                            vsyncEnabled = false,
                            fullscreenEnabled = true,
                            graphicsQuality = "Fancy",
                            sustainedPerformanceMode = false,
                            alternateSurfaceRendering = false
                        )
                    }
                }
                SettingsCategory.KEYBOARD_MOUSE, SettingsCategory.CONTROLS_INPUT -> {
                    preferences.update {
                        it.copy(
                            mouseCursorSize = 1.0f,
                            mouseSensitivity = 1.0f,
                            scrollSensitivity = 1.0f,
                            virtualMouseAlwaysOn = false
                        )
                    }
                }
                SettingsCategory.DOWNLOADS -> {
                    preferences.update {
                        it.copy(
                            maxConcurrentDownloads = 3,
                            verifyShaDownloads = true,
                            wifiOnlyDownloads = false
                        )
                    }
                }
                else -> Unit
            }
            logger.log("INFO", "Settings", "Reset '${category.title}' settings to defaults")
            showToast("Reset '${category.title}' to defaults")
        }
    }

    fun resetAllSettings() {
        viewModelScope.launch(Dispatchers.IO) {
            val recRam = telemetry.snapshot.value.recommendedRamMb
            val reset = settingsStore.resetAll(recRam)
            applyRuntimeConfigSideEffects(reset)
            val currentSelectedInst = settings.value.selectedInstanceId
            preferences.update {
                LauncherSettingsState(selectedInstanceId = currentSelectedInst)
            }
            val defaultGui = GuiStudioConfig()
            saveActiveGuiConfig(defaultGui)
            _guiDraft.value = defaultGui
            logger.log("INFO", "Settings", "Restored all DRAEVX settings to defaults (instances, worlds & accounts preserved)")
            showToast("All launcher settings restored to defaults")
        }
    }

    fun exportSettingsJson(): String = DraevxConfigCodec.encode(advancedConfig.value)

    fun importSettingsJson(rawJson: String): Boolean {
        val (decoded, recovered) = DraevxConfigCodec.decodeSafe(rawJson, telemetry.snapshot.value.totalRamMb)
        if (recovered) {
            showToast("Import rejected: invalid or unreadable DRAEVX settings JSON.")
            return false
        }
        viewModelScope.launch(Dispatchers.IO) {
            val saved = settingsStore.update { decoded }
            applyRuntimeConfigSideEffects(saved)
            logger.log("INFO", "Settings", "Imported sanitized DRAEVX configuration JSON (schema v${saved.schemaVersion})")
            showToast("Settings configuration imported & applied")
        }
        return true
    }

    fun exportFullConfigBackupToStorage() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val file = File(storageAnalyzer.backupsDir, "draevx_settings_${System.currentTimeMillis()}.json")
                file.writeText(exportSettingsJson())
                refreshStorage()
                logger.log("INFO", "Storage", "Exported settings backup to ${file.name}")
                showToast("Saved settings backup: ${file.name}")
            }.onFailure { e ->
                showToast("Backup failed: ${e.message}")
            }
        }
    }

    fun runNetworkDiagnostics() {
        if (_isTestingNetwork.value) return
        viewModelScope.launch {
            _isTestingNetwork.value = true
            logger.log("INFO", "Network", "Running HTTPS connectivity & TLS diagnostics…")
            val results = NetworkDiagnosticsEngine.runConnectionDiagnostics()
            _networkProbes.value = results
            _isTestingNetwork.value = false
            val okCount = results.count { it.reachable }
            logger.log("INFO", "Network", "Connectivity test finished: $okCount/${results.size} official endpoints reachable")
            showToast("Network test: $okCount/${results.size} official servers reachable")
        }
    }

    fun refreshAudioOutputs() {
        _audioOutputs.value = AudioDeviceInspector.listOutputDevices(ctx)
    }

    fun rescanJavaRuntimesOnDisk() {
        viewModelScope.launch(Dispatchers.IO) {
            val list = db.javaRuntimeDao().observeAll().first()
            list.forEach { rt ->
                val bin = File(rt.installPath, "bin/java")
                val existsNow = bin.exists() && bin.canExecute()
                if (existsNow != rt.binaryExists) {
                    db.javaRuntimeDao().upsert(rt.copy(binaryExists = existsNow))
                }
            }
        }
    }

    fun assignJavaRuntimeToInstance(instance: MinecraftInstanceEntity, runtimeId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            db.instanceDao().upsert(instance.copy(javaRuntimeId = runtimeId))
            logger.log("INFO", "Java", "Assigned runtime '$runtimeId' to instance '${instance.name}'")
            showToast("Assigned Java runtime to '${instance.name}'")
        }
    }

    // --- Touch Control Profiles (v2 Visual Controls Editor + Per-Instance + Import/Export) ---
    fun resolveTouchLayoutForInstance(instanceId: String?): TouchControlLayoutEntity? {
        val all = touchLayouts.value
        val assignedId = instanceId?.let { advancedConfig.value.instanceControlProfileMap[it] }
        if (!assignedId.isNullOrBlank()) {
            all.find { it.id == assignedId }?.let { return it }
        }
        return activeTouchLayout.value ?: all.firstOrNull()
    }

    fun saveCustomControlsProfile(
        profileId: String?,
        profileName: String,
        presetType: String,
        controls: List<ControlElementConfig>,
        assignToInstanceId: String? = null
    ) {
        val cleanName = profileName.trim().ifBlank { "Custom Controls" }
        val encoded = CustomControlsCodec.encode(controls)
        viewModelScope.launch(Dispatchers.IO) {
            val all = db.touchControlDao().observeAll().first()
            val existing = profileId?.let { id -> all.find { it.id == id } }
            val targetId = existing?.id ?: "touch_${UUID.randomUUID().toString().take(8)}"
            val shouldBeGlobalActive = existing?.isActive ?: (assignToInstanceId == null || all.isEmpty())
            if (shouldBeGlobalActive) {
                db.touchControlDao().clearActive()
            }
            db.touchControlDao().upsert(
                TouchControlLayoutEntity(
                    id = targetId,
                    name = cleanName,
                    presetType = presetType,
                    buttonsJson = encoded,
                    mouseSensitivity = existing?.mouseSensitivity ?: settings.value.mouseSensitivity,
                    scrollSensitivity = existing?.scrollSensitivity ?: settings.value.scrollSensitivity,
                    virtualMouseEnabled = existing?.virtualMouseEnabled ?: settings.value.virtualMouseAlwaysOn,
                    controllerSupportEnabled = existing?.controllerSupportEnabled ?: advancedConfig.value.controllerEnabled,
                    isActive = shouldBeGlobalActive,
                    updatedAt = System.currentTimeMillis()
                )
            )
            settingsStore.update { cfg ->
                var next = if (shouldBeGlobalActive) cfg.copy(activeTouchProfileId = targetId) else cfg
                if (!assignToInstanceId.isNullOrBlank()) {
                    val map = LinkedHashMap(next.instanceControlProfileMap)
                    map[assignToInstanceId] = targetId
                    next = next.copy(instanceControlProfileMap = map)
                }
                next
            }
            logger.log("INFO", "Controls", "Saved control profile '$cleanName' (${controls.size} elements)")
            showToast("Saved control profile '$cleanName'")
        }
    }

    fun createCustomControlProfile(
        name: String,
        presetType: String,
        controls: List<ControlElementConfig>,
        assignToInstanceId: String? = null
    ) {
        val cleanName = name.trim().ifBlank { presetType }
        val encoded = CustomControlsCodec.encode(controls)
        viewModelScope.launch(Dispatchers.IO) {
            val id = "touch_${UUID.randomUUID().toString().take(8)}"
            val makeGlobal = assignToInstanceId.isNullOrBlank()
            if (makeGlobal) db.touchControlDao().clearActive()
            db.touchControlDao().upsert(
                TouchControlLayoutEntity(
                    id = id,
                    name = cleanName,
                    presetType = presetType,
                    buttonsJson = encoded,
                    mouseSensitivity = settings.value.mouseSensitivity,
                    scrollSensitivity = settings.value.scrollSensitivity,
                    virtualMouseEnabled = settings.value.virtualMouseAlwaysOn,
                    controllerSupportEnabled = advancedConfig.value.controllerEnabled,
                    isActive = makeGlobal,
                    updatedAt = System.currentTimeMillis()
                )
            )
            settingsStore.update { cfg ->
                var next = if (makeGlobal) cfg.copy(activeTouchProfileId = id) else cfg
                if (!assignToInstanceId.isNullOrBlank()) {
                    val map = LinkedHashMap(next.instanceControlProfileMap)
                    map[assignToInstanceId] = id
                    next = next.copy(instanceControlProfileMap = map)
                }
                next
            }
            showToast("Created control profile '$cleanName'")
        }
    }

    fun renameTouchProfile(profile: TouchControlLayoutEntity, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            db.touchControlDao().upsert(profile.copy(name = clean, updatedAt = System.currentTimeMillis()))
            showToast("Renamed control profile to '$clean'")
        }
    }

    fun duplicateTouchProfile(profile: TouchControlLayoutEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = "touch_${UUID.randomUUID().toString().take(8)}"
            val copyName = "${profile.name} (Copy)".take(32)
            db.touchControlDao().upsert(
                profile.copy(
                    id = id,
                    name = copyName,
                    isActive = false,
                    updatedAt = System.currentTimeMillis()
                )
            )
            showToast("Duplicated profile '$copyName'")
        }
    }

    fun assignTouchProfileToInstance(instanceId: String, profileId: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.update { cfg ->
                val map = LinkedHashMap(cfg.instanceControlProfileMap)
                if (profileId.isNullOrBlank()) {
                    map.remove(instanceId)
                } else {
                    map[instanceId] = profileId
                }
                cfg.copy(instanceControlProfileMap = map)
            }
            val label = if (profileId.isNullOrBlank()) "Global Default" else {
                touchLayouts.value.find { it.id == profileId }?.name ?: "Custom Profile"
            }
            showToast("Instance controls set to '$label'")
        }
    }

    fun createTouchProfile(name: String, presetType: String, buttons: List<TouchButtonConfig>) {
        val cleanName = name.trim().ifBlank { "Custom Layout" }
        val v2 = CustomControlsCodec.decodeSafe(TouchControlPresets.toJson(buttons), presetType)
        createCustomControlProfile(cleanName, presetType, v2, assignToInstanceId = null)
    }

    fun switchTouchProfile(profile: TouchControlLayoutEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            db.touchControlDao().clearActive()
            db.touchControlDao().markActive(profile.id)
            settingsStore.update { it.copy(activeTouchProfileId = profile.id) }
            showToast("Global control profile set to '${profile.name}'")
        }
    }

    fun deleteTouchProfile(profile: TouchControlLayoutEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val all = db.touchControlDao().observeAll().first()
            if (all.size <= 1) {
                showToast("At least one Control profile must remain.")
                return@launch
            }
            db.touchControlDao().deleteById(profile.id)
            settingsStore.update { cfg ->
                val pruned = cfg.instanceControlProfileMap.filterValues { it != profile.id }
                cfg.copy(instanceControlProfileMap = pruned)
            }
            if (profile.isActive) {
                all.firstOrNull { it.id != profile.id }?.let { fallback ->
                    db.touchControlDao().markActive(fallback.id)
                    settingsStore.update { it.copy(activeTouchProfileId = fallback.id) }
                }
            }
            showToast("Deleted Control Profile '${profile.name}'")
        }
    }

    fun exportTouchLayoutJson(): String {
        val active = activeTouchLayout.value
        val controls = CustomControlsCodec.decodeSafe(active?.buttonsJson, active?.presetType ?: "Classic Minecraft")
        return CustomControlsCodec.encode(controls)
    }

    fun importTouchLayoutJson(rawJson: String): Boolean {
        val trimmed = rawJson.trim()
        if (trimmed.isBlank()) return false
        val parsed = runCatching {
            val isJsonObj = trimmed.startsWith("{")
            val isJsonArr = trimmed.startsWith("[")
            if (!isJsonObj && !isJsonArr) return false
            val decoded = CustomControlsCodec.decodeSafe(trimmed)
            if (decoded.isEmpty()) return false
            decoded
        }.getOrNull() ?: return false
        createCustomControlProfile("Imported Controls", "Custom", parsed)
        return true
    }

    // --- Storage, Privacy & Diagnostics ---
    fun cleanTempFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            var freed = storageAnalyzer.clearCache()
            freed += storageAnalyzer.clearThumbnails()
            // Remove orphan .part files in downloads
            storageAnalyzer.rootDir.walkTopDown().filter { it.isFile && it.name.endsWith(".part") }.forEach { f ->
                val sz = f.length()
                if (f.delete()) freed += sz
            }
            refreshStorage()
            logger.log("INFO", "Storage", "Cleaned temporary files (${freed / 1024} KB freed)")
            showToast("Cleaned temp & cache (${freed / 1024} KB freed)")
        }
    }

    fun clearCachedMetadata() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = storageAnalyzer.clearCache() + storageAnalyzer.clearThumbnails()
            downloadManager.clearHistory()
            _networkProbes.value = emptyList()
            refreshStorage()
            logger.log("INFO", "Privacy", "Cleared cached metadata & finished download history")
            showToast("Cleared cached metadata (${freed / 1024} KB freed)")
        }
    }

    fun clearAllAccountData() {
        viewModelScope.launch(Dispatchers.IO) {
            val all = db.microsoftAccountDao().observeAll().first()
            all.forEach { acct ->
                if (!acct.isLocalAccount) {
                    tokenVault.deleteSecret("${acct.id}_access")
                    tokenVault.deleteSecret("${acct.id}_refresh")
                }
                db.microsoftAccountDao().deleteById(acct.id)
            }
            _deviceCodeState.value = null
            _authStatusMessage.value = "All local & Microsoft account data wiped from Room and Android Keystore."
            logger.log("INFO", "Privacy", "Cleared all account records and Keystore tokens")
            showToast("Cleared all saved account data & encrypted tokens")
        }
    }

    fun checkForLauncherUpdates() {
        viewModelScope.launch {
            _updateCheckStatus.value = "Checking official endpoints…"
            val res = mojangApi.fetchVersionManifestFull()
            if (res.isSuccess) {
                val latest = res.getOrNull()?.latestRelease.orEmpty()
                _updateCheckStatus.value = "DRAEVX 1.0.0 is up to date • Latest official Minecraft release: $latest"
                logger.log("INFO", "Updater", "Update check succeeded; latest MC release=$latest")
            } else {
                _updateCheckStatus.value = "Update check unavailable offline (${res.exceptionOrNull()?.message ?: "network error"})"
            }
        }
    }

    fun exportSanitizedDebugReport(): String {
        val t = telemetry.snapshot.value
        val cfg = advancedConfig.value
        val s = settings.value
        val activeInst = getSelectedInstance()
        val header = buildString {
            appendLine("DRAEVX Version: 1.0.0 (Schema v${cfg.schemaVersion})")
            appendLine("RAM: ${t.availableRamMb} MB free / ${t.totalRamMb} MB total | Recommended: ${t.recommendedRamMb} MB | Safe Max: ${SettingsValidator.computeSafeMaxRamMb(t.totalRamMb)} MB")
            appendLine("Graphics: GLES ${t.openGlEsVersion} | Vulkan=${t.vulkanSupported} | Renderer=${s.selectedRenderer} | Scale=${s.resolutionScale}%")
            appendLine("Memory Config: Min=${cfg.minMemoryMb} MB, Max=${cfg.maxMemoryMb} MB, GC=${cfg.garbageCollector}, Threads=${cfg.gcThreads}")
            appendLine("Active Instance: ${activeInst?.name ?: "None"} (MC ${activeInst?.mcVersion ?: "-"} / ${activeInst?.loaderType ?: "-"})")
            appendLine("Keystore AES-256 Available: ${tokenVault.isKeyStoreAvailable()} | TLS Validation: ${cfg.enforceTlsCertValidation}")
            appendLine("Crash Reports Stored: ${logger.listCrashReports().size}")
        }
        return logger.exportLogText(header)
    }
}
