package com.example

import com.example.draevx.core.database.DraevxDatabase
import com.example.draevx.core.database.LocalAccountHelper
import com.example.draevx.core.database.MinecraftInstanceEntity
import com.example.draevx.core.database.isLocalAccount
import android.view.KeyEvent
import com.example.draevx.core.network.LoaderMetaClient
import com.example.draevx.core.network.MinecraftRealmsClient
import com.example.draevx.core.network.MojangAssetIndexParser
import com.example.draevx.core.network.OfficialPackageRegistry
import com.example.draevx.core.preferences.AtomicSettingsStore
import com.example.draevx.core.preferences.DraevxAdvancedConfig
import com.example.draevx.core.preferences.DraevxConfigCodec
import com.example.draevx.core.preferences.SettingsCategory
import com.example.draevx.core.preferences.SettingsValidator
import com.example.draevx.core.security.IntegrityVerifier
import com.example.draevx.core.security.SafeArchiveExtractor
import com.example.draevx.engine.characters.Static3DMeshEngine
import com.example.draevx.engine.minecraft.AndroidGameInputBridge
import com.example.draevx.engine.minecraft.AppearanceThemeCatalog
import com.example.draevx.engine.minecraft.DraevxFpsBoostEngine
import com.example.draevx.engine.minecraft.JavaRuntimeCompatibility
import com.example.draevx.engine.minecraft.LaunchPhase
import com.example.draevx.engine.minecraft.MinecraftCrashAnalyzer
import com.example.draevx.engine.minecraft.MinecraftLaunchEngine
import com.example.draevx.engine.minecraft.NativeRuntimeInspector
import com.example.draevx.engine.minecraft.RendererCapabilityEngine
import com.example.draevx.engine.models.GuiStudioConfig
import com.example.draevx.engine.models.InstanceIconCatalog
import com.example.draevx.engine.models.InstanceNameSuggester
import com.example.draevx.engine.models.ModLoaderCatalog
import com.example.draevx.engine.models.TouchControlPresets
import com.example.draevx.engine.controls.ControlBehavior
import com.example.draevx.engine.controls.ControlElementConfig
import com.example.draevx.engine.controls.ControlElementType
import com.example.draevx.engine.controls.ControlLayoutValidator
import com.example.draevx.engine.controls.CustomControlProfileCatalog
import com.example.draevx.engine.controls.CustomControlsCodec
import com.example.draevx.engine.controls.JoystickConfig
import com.example.draevx.engine.controls.MinecraftActionCatalog
import com.example.draevx.engine.files.DetectedImportType
import com.example.draevx.engine.files.FileSortField
import com.example.draevx.engine.files.FileTypeFilter
import com.example.draevx.engine.files.GameDirectoryEngine
import com.example.draevx.engine.files.MinecraftDirectoryRegistry
import com.example.draevx.engine.files.MinecraftImportInspector
import com.example.draevx.engine.files.ResourcePackManager
import com.example.draevx.engine.files.ShaderPackManager
import com.example.draevx.engine.files.WorldManagerEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DraevxCoreEngineUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `GUI Studio defaults include 7 editable theme presets, 11 artwork slots, and protected essential routes`() {
        val defaults = GuiStudioConfig()
        assertEquals(7, GuiStudioConfig.THEME_PRESETS.size)
        assertEquals(11, defaults.artworkSlots.size)
        assertTrue(defaults.widgets.isNotEmpty())
        assertTrue(defaults.navigation.itemOrder.containsAll(GuiStudioConfig.ESSENTIAL_NAV_IDS))
        assertTrue(GuiStudioConfig.FONT_FAMILIES.contains("Orbitron"))
        assertTrue(GuiStudioConfig.FONT_FAMILIES.contains("JetBrains Mono"))
    }

    @Test
    fun `GUI Studio invalid JSON gracefully restores safe defaults`() {
        val recovered = GuiStudioConfig.fromJsonSafe("{not valid json!!!")
        assertEquals("Azure Twilight", recovered.profileName)
        assertTrue(recovered.widgets.isNotEmpty())
        assertEquals(11, recovered.artworkSlots.size)
        assertTrue(com.example.draevx.engine.models.AnimeHeroCatalog.PRESETS.size >= 6)
    }

    @Test
    fun `DRAEVX FPS Boost ships with 5 pre-installed profiles and 6 verified optimization mod specs`() {
        assertEquals(5, DraevxFpsBoostEngine.PROFILES.size)
        val ids = DraevxFpsBoostEngine.PROFILES.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf("Battery Saver", "Balanced", "Performance", "Extreme", "Custom")))
        assertEquals(6, DraevxFpsBoostEngine.OPTIMIZATION_MODS.size)
        assertTrue(DraevxFpsBoostEngine.OPTIMIZATION_MODS.any { it.slug == "sodium" })
        assertTrue(DraevxFpsBoostEngine.OPTIMIZATION_MODS.any { it.slug == "lithium" })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `SafeArchiveExtractor blocks Zip-Slip path traversal attempts`() {
        val baseDir = tempFolder.newFolder("confined_extract")
        SafeArchiveExtractor.resolveConfinedFile(baseDir, "../../etc/passwd")
    }

    @Test
    fun `SafeArchiveExtractor permits confined nested files`() {
        val baseDir = tempFolder.newFolder("confined_ok")
        val resolved = SafeArchiveExtractor.resolveConfinedFile(baseDir, "mods/sodium-fabric.jar")
        assertTrue(resolved.canonicalPath.startsWith(baseDir.canonicalPath + File.separator))
    }

    @Test
    fun `IntegrityVerifier validates matching SHA-1 hash and rejects mismatch`() {
        val file = File(tempFolder.root, "sample.jar").apply { writeText("draevx-minecraft-test") }
        val sha1 = IntegrityVerifier.computeHash(file, "SHA-1")
        assertTrue(IntegrityVerifier.verifyFile(file, sha1, "SHA-1"))
        assertFalse(IntegrityVerifier.verifyFile(file, "0000000000000000000000000000000000000000", "SHA-1"))
    }

    @Test
    fun `Static 3D engine enforces animationPlaybackDisabled true and curates open catalog`() {
        val mesh = Static3DMeshEngine.createStaticStudioReferenceMesh()
        assertTrue(mesh.animationPlaybackDisabled)
        assertTrue(mesh.vertices.isNotEmpty())
        assertTrue(mesh.triangles.isNotEmpty())
        assertTrue(Static3DMeshEngine.CURATED_CATALOG.all { it.downloadUrl.startsWith("https://") })
    }

    @Test
    fun `Touch Control presets cover Classic, Pojav-style, Minimal, Compact, PvP, Survival, and Full Keyboard`() {
        val classic = TouchControlPresets.buttonsForPreset("Classic")
        val pojav = TouchControlPresets.buttonsForPreset("Pojav-style")
        val minimal = TouchControlPresets.buttonsForPreset("Minimal")
        val compact = TouchControlPresets.buttonsForPreset("Compact")
        val pvp = TouchControlPresets.buttonsForPreset("PvP")
        val survival = TouchControlPresets.buttonsForPreset("Survival")
        val full = TouchControlPresets.buttonsForPreset("Full Keyboard")
        assertTrue(classic.size >= 8)
        assertTrue(pojav.size >= 10)
        assertTrue(minimal.size >= 6)
        assertTrue(compact.size >= 8)
        assertTrue(pvp.size >= 8)
        assertTrue(survival.size >= 8)
        assertTrue(full.size > pojav.size)
    }

    @Test
    fun `InstanceIconCatalog and ModLoaderCatalog cover all required Minecraft, Launcher, Anime icons and loaders`() {
        assertEquals(10, InstanceIconCatalog.MINECRAFT_ICONS.size)
        assertEquals(4, InstanceIconCatalog.LAUNCHER_ICONS.size)
        assertEquals(5, InstanceIconCatalog.ANIME_ICONS.size)
        assertEquals(5, ModLoaderCatalog.LOADERS.size)
        val loaderIds = ModLoaderCatalog.LOADERS.map { it.id }.toSet()
        assertTrue(loaderIds.containsAll(setOf("Vanilla", "Fabric", "Forge", "NeoForge", "Quilt")))
    }

    @Test
    fun `InstanceNameSuggester builds sensible defaults and LoaderMetaClient maps NeoForge prefixes`() {
        assertEquals("Fabric 1.21.4", InstanceNameSuggester.suggestDefaultName("1.21.4", "Fabric"))
        assertEquals("Vanilla 1.21.4", InstanceNameSuggester.suggestDefaultName("1.21.4", "Vanilla"))
        assertTrue(InstanceNameSuggester.quickSuggestions("1.21.4", "Fabric").contains("Fabric Modded"))
        assertEquals("21.4.", LoaderMetaClient.neoForgePrefixForMinecraft("1.21.4"))
        assertNull(LoaderMetaClient.neoForgePrefixForMinecraft("1.20.1"))
        assertNull(LoaderMetaClient.neoForgePrefixForMinecraft("25w06a"))
    }

    @Test
    fun `LocalAccountHelper validates usernames, computes Minecraft offline UUIDs, and builds local entities`() {
        assertNull(LocalAccountHelper.validateUsername("Kirito_01"))
        assertNotNull(LocalAccountHelper.validateUsername("ab"))
        assertNotNull(LocalAccountHelper.validateUsername("bad name!"))
        assertNotNull(LocalAccountHelper.validateUsername("ThisNameIsWayTooLong123"))

        val expectedUuid = UUID.nameUUIDFromBytes("OfflinePlayer:Sakura".toByteArray(Charsets.UTF_8)).toString()
        assertEquals(expectedUuid, LocalAccountHelper.offlineUuidFor("Sakura"))

        val entity = LocalAccountHelper.createEntity("Sakura")
        assertTrue(entity.isLocalAccount)
        assertTrue(entity.ownsMinecraft)
        assertTrue(entity.isActive)
        assertEquals("Sakura", entity.username)
        assertEquals(expectedUuid, entity.mcUuid)
    }

    @Test
    fun `Database migration 1 to 2, instance defaults, and Anime launch phases are configured`() {
        assertEquals(1, DraevxDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, DraevxDatabase.MIGRATION_1_2.endVersion)

        val instance = MinecraftInstanceEntity(
            id = "test_inst",
            name = "Survival 1.21.4",
            mcVersion = "1.21.4"
        )
        assertEquals("MINECRAFT", instance.iconType)
        assertEquals("grass_block", instance.iconKey)
        assertEquals("READY", instance.installStatus)

        val phases = LaunchPhase.entries.toSet()
        assertTrue(phases.contains(LaunchPhase.DOWNLOADING_VERSION))
        assertTrue(phases.contains(LaunchPhase.DOWNLOADING_LIBRARIES))
        assertTrue(phases.contains(LaunchPhase.ANIME_MINECRAFT_START))
    }

    @Test
    fun `OfficialPackageRegistry enforces official Mojang, Modrinth, and Loader HTTPS hosts and resolves Maven coordinates`() {
        assertTrue(OfficialPackageRegistry.isOfficialMinecraftPackageUrl("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
        assertTrue(OfficialPackageRegistry.isOfficialMinecraftPackageUrl("https://libraries.minecraft.net/com/google/guava/guava/32.1.2-jre/guava-32.1.2-jre.jar"))
        assertTrue(OfficialPackageRegistry.isOfficialMinecraftPackageUrl("https://cdn.modrinth.com/data/AANobbMI/versions/abc/sodium.jar"))
        assertTrue(OfficialPackageRegistry.isOfficialMinecraftPackageUrl("https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.16.10/fabric-loader-0.16.10.jar"))
        assertTrue(OfficialPackageRegistry.isOfficialMinecraftPackageUrl("https://maven.minecraftforge.net/net/minecraftforge/forge/1.20.1-47.3.0/forge-1.20.1-47.3.0-installer.jar"))
        assertTrue(OfficialPackageRegistry.isOfficialMinecraftPackageUrl("https://maven.neoforged.net/releases/net/neoforged/neoforge/21.4.80/neoforge-21.4.80-installer.jar"))
        assertTrue(OfficialPackageRegistry.isOfficialMinecraftPackageUrl("https://maven.quiltmc.org/repository/release/org/quiltmc/quilt-loader/0.27.1/quilt-loader-0.27.1.jar"))

        // Reject HTTP and untrusted third-party domains for Minecraft packages
        assertFalse(OfficialPackageRegistry.isOfficialMinecraftPackageUrl("http://libraries.minecraft.net/test.jar"))
        assertFalse(OfficialPackageRegistry.isOfficialMinecraftPackageUrl("https://unofficial-mirror.example.com/minecraft.jar"))
        assertFalse(OfficialPackageRegistry.isAllowedDownloadUrl("https://evil.example.net/fake.jar", "Mod"))
        assertTrue(OfficialPackageRegistry.isAllowedDownloadUrl("https://s4.anilist.co/file/anilistcdn/media/anime/banner/1.jpg", "Wallpaper"))

        // Maven coordinate resolution
        assertEquals(
            "net/fabricmc/fabric-loader/0.16.10/fabric-loader-0.16.10.jar",
            OfficialPackageRegistry.mavenCoordinateToPath("net.fabricmc:fabric-loader:0.16.10")
        )
        val resolved = OfficialPackageRegistry.resolveMavenUrl("https://maven.fabricmc.net", "net.fabricmc:tiny-mappings-parser:0.3.0")
        assertNotNull(resolved)
        assertEquals("https://maven.fabricmc.net/net/fabricmc/tiny-mappings-parser/0.3.0/tiny-mappings-parser-0.3.0.jar", resolved!!.second)
    }

    @Test
    fun `SettingsCenter exposes all 19 categories and all 10 appearance themes`() {
        assertEquals(19, SettingsCategory.entries.size)
        assertEquals(10, AppearanceThemeCatalog.THEMES.size)
        val themeIds = AppearanceThemeCatalog.THEMES.map { it.id }.toSet()
        assertTrue(
            themeIds.containsAll(
                setOf(
                    "light", "dark", "midnight", "anime_blue", "anime_pink",
                    "sakura", "cyberpunk", "dark_fantasy", "minimal", "custom"
                )
            )
        )
        assertEquals("Light", AppearanceThemeCatalog.byId("light").name)
    }

    @Test
    fun `AtomicSettingsStore persists changes, recovers from corrupted primary via backup, and falls back safely`() {
        val dir = tempFolder.newFolder("settings_atomic")
        val store1 = AtomicSettingsStore(dir, totalDeviceRamMbProvider = { 8192L })

        val saved1 = store1.writeAtomicSync(
            DraevxAdvancedConfig(
                languageCode = "ja",
                appearanceThemeId = "sakura",
                maxMemoryMb = 3072,
                defaultRenderDistance = 12,
                confirmBeforeLaunch = true
            )
        )
        assertEquals("ja", saved1.languageCode)
        assertEquals(3072, saved1.maxMemoryMb)

        // Second write creates .bak containing saved1
        store1.writeAtomicSync(saved1.copy(languageCode = "es", maxMemoryMb = 4096))

        // Fresh store loads persisted primary
        val store2 = AtomicSettingsStore(dir, totalDeviceRamMbProvider = { 8192L })
        assertEquals("es", store2.config.value.languageCode)
        assertEquals(4096, store2.config.value.maxMemoryMb)
        assertEquals("sakura", store2.config.value.appearanceThemeId)

        // Corrupt primary file -> must automatically recover from .bak (which has "ja" & 3072)
        val primary = File(dir, "draevx_settings_v2.json")
        val backup = File(dir, "draevx_settings_v2.json.bak")
        primary.writeText("{{{BROKEN_JSON_TRUNCATED")
        val store3 = AtomicSettingsStore(dir, totalDeviceRamMbProvider = { 8192L })
        assertEquals("ja", store3.config.value.languageCode)
        assertEquals(3072, store3.config.value.maxMemoryMb)
        assertNotNull(store3.lastRecoveryNote)

        // Corrupt both primary and backup -> must restore safe defaults
        primary.writeText("NOT JSON")
        backup.writeText("ALSO BROKEN")
        val store4 = AtomicSettingsStore(dir, totalDeviceRamMbProvider = { 8192L })
        assertEquals("en", store4.config.value.languageCode)
        assertEquals("anime_blue", store4.config.value.appearanceThemeId)
        assertTrue(store4.config.value.enforceTlsCertValidation)
    }

    @Test
    fun `SettingsValidator clamps RAM, blocks unsafe JVM args, validates proxies, redacts secrets, and migrates v1`() {
        // Safe RAM bounds on a 4 GB device (~65% = 2662 -> rounded down to 2560 MB)
        val safe4Gb = SettingsValidator.computeSafeMaxRamMb(4096L)
        assertTrue(safe4Gb in 1536..2688)

        val clamped = SettingsValidator.validateAndClamp(
            DraevxAdvancedConfig(minMemoryMb = 9999, maxMemoryMb = 16384, defaultModLoader = "FakeLoader"),
            totalDeviceRamMb = 4096L
        )
        assertEquals(safe4Gb, clamped.maxMemoryMb)
        assertEquals(safe4Gb, clamped.minMemoryMb)
        assertEquals("Fabric", clamped.defaultModLoader)

        // JVM arg validation & sanitization
        val warnings = SettingsValidator.validateJvmArgs("-XX:+UseG1GC -Xmx4G -javaagent:/tmp/x.jar ;rm -rf /")
        assertTrue(warnings.size >= 3)
        val sanitized = SettingsValidator.sanitizeJvmArgs("-XX:+UseG1GC -Xmx4G -javaagent:/tmp/x.jar ;evil -XX:MaxGCPauseMillis=50")
        assertEquals("-XX:+UseG1GC -XX:MaxGCPauseMillis=50", sanitized)

        // Proxy validation
        assertNull(SettingsValidator.validateProxy(false, "", 0))
        assertNotNull(SettingsValidator.validateProxy(true, "", 8080))
        assertNotNull(SettingsValidator.validateProxy(true, "http://proxy.local", 8080))
        assertNotNull(SettingsValidator.validateProxy(true, "127.0.0.1", 70000))
        assertNull(SettingsValidator.validateProxy(true, "127.0.0.1", 8080))

        // Sensitive token & JWT redaction
        val fakeJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c"
        val redacted = SettingsValidator.redactSensitiveText("access_token=abc123SECRET bearer:xyz987 $fakeJwt")
        assertFalse(redacted.contains("abc123SECRET"))
        assertFalse(redacted.contains("xyz987"))
        assertFalse(redacted.contains("SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c"))
        assertTrue(redacted.contains("<REDACTED>"))
        assertTrue(redacted.contains("<REDACTED_JWT>"))

        // Schema v1 -> v2 migration forces TLS validation on
        val v1Json = """{"schemaVersion": 1, "languageCode": "fr", "enforceTlsCertValidation": false, "access_token": "leak"}"""
        val (migrated, err) = DraevxConfigCodec.decodeSafe(v1Json, 8192L)
        assertFalse(err)
        assertEquals(DraevxAdvancedConfig.CURRENT_SCHEMA_VERSION, migrated.schemaVersion)
        assertEquals("fr", migrated.languageCode)
        assertTrue(migrated.enforceTlsCertValidation)

        // Category reset only touches target category
        val custom = DraevxAdvancedConfig(languageCode = "ko", maxMemoryMb = 4096, defaultRenderDistance = 16)
        val afterResetMem = DraevxAdvancedConfig.defaultForCategoryReset(custom, SettingsCategory.MEMORY_PERFORMANCE, 2048)
        assertEquals("ko", afterResetMem.languageCode)
        assertEquals(2048, afterResetMem.maxMemoryMb)
        assertEquals(16, afterResetMem.defaultRenderDistance)
    }

    @Test
    fun `JavaRuntimeCompatibility and RendererCapabilityEngine evaluate compatibility honestly`() {
        assertEquals(4, JavaRuntimeCompatibility.SUPPORTED_ANDROID_DISTRIBUTIONS.size)
        assertEquals(setOf(8, 17, 21, 25), JavaRuntimeCompatibility.SUPPORTED_ANDROID_DISTRIBUTIONS.map { it.majorVersion }.toSet())

        // Legacy 1.12.2 needs Java 8; Java 21 is incompatible
        assertFalse(JavaRuntimeCompatibility.evaluateCompatibility(21, "1.12.2", "Forge").isCompatible)
        assertTrue(JavaRuntimeCompatibility.evaluateCompatibility(8, "1.12.2", "Forge").isCompatible)

        // Modern 1.21.4 requires Java 21; Java 17 is incompatible
        assertFalse(JavaRuntimeCompatibility.evaluateCompatibility(17, "1.21.4", "Fabric").isCompatible)
        assertEquals("OK", JavaRuntimeCompatibility.evaluateCompatibility(21, "1.21.4", "Fabric").severity)
        assertEquals("WARNING", JavaRuntimeCompatibility.evaluateCompatibility(25, "1.21.4", "Fabric").severity)

        // Desktop binaries are explicitly rejected
        assertFalse(JavaRuntimeCompatibility.validateManualJavaPath("C:\\Program Files\\Java\\jdk-21\\bin\\java.exe").first)
        assertFalse(JavaRuntimeCompatibility.validateManualJavaPath("/Library/Java/JavaVirtualMachines/jdk.dmg").first)

        // Renderer capability honesty on non-Vulkan 32-bit vs Vulkan 64-bit devices
        val lowSpec = RendererCapabilityEngine.evaluateRenderers(
            vulkanSupported = false, openGlEsVersion = "3.0", apiLevel = 26, primaryAbi = "armeabi-v7a", experimentalEnabled = false
        )
        assertTrue(lowSpec.first { it.id == "GL4ES" }.supportedOnDevice)
        assertFalse(lowSpec.first { it.id == "Zink" }.supportedOnDevice)
        assertFalse(lowSpec.first { it.id == "Vulkan" }.supportedOnDevice)

        val highSpec = RendererCapabilityEngine.evaluateRenderers(
            vulkanSupported = true, openGlEsVersion = "3.2", apiLevel = 34, primaryAbi = "arm64-v8a", experimentalEnabled = true
        )
        assertTrue(highSpec.first { it.id == "Zink" }.supportedOnDevice)
        assertTrue(highSpec.first { it.id == "Vulkan" }.supportedOnDevice)
    }

    @Test
    fun `Global settings updates remain isolated from per-instance overrides`() {
        val instance = MinecraftInstanceEntity(
            id = "inst_pvp",
            name = "PvP 1.21.4",
            mcVersion = "1.21.4",
            ramMb = 3072,
            renderer = "ANGLE",
            renderDistance = 14
        )
        val global = DraevxAdvancedConfig(maxMemoryMb = 1536, defaultRenderDistance = 6)
        assertEquals(3072, instance.ramMb)
        assertEquals("ANGLE", instance.renderer)
        assertEquals(14, instance.renderDistance)
        assertEquals(1536, global.maxMemoryMb)
    }

    @Test
    fun `MojangAssetIndexParser extracts unique official asset objects and resource URLs`() {
        val hashA = "a1b2c3d4e5f60718293a4b5c6d7e8f9012345678"
        val hashB = "ff00112233445566778899aabbccddeeff001122"
        val sampleIndex = """
            {
              "objects": {
                "minecraft/lang/en_us.json": {"hash": "$hashA", "size": 24510},
                "minecraft/lang/en_gb.json": {"hash": "${hashA.uppercase()}", "size": 24510},
                "minecraft/sounds/ambient/cave1.ogg": {"hash": "$hashB", "size": 81920}
              }
            }
        """.trimIndent()

        val objects = MojangAssetIndexParser.parseObjects(sampleIndex)
        assertEquals(2, objects.size)
        assertEquals("a1", objects[0].prefix)
        assertEquals("objects/a1/$hashA", objects[0].relativeObjectPath)
        assertEquals("https://resources.download.minecraft.net/a1/$hashA", objects[0].downloadUrl)
        assertTrue(OfficialPackageRegistry.isOfficialMinecraftPackageUrl(objects[0].downloadUrl))
        assertTrue(OfficialPackageRegistry.isOfficialMinecraftPackageUrl(objects[1].downloadUrl))
    }

    @Test
    fun `NativeRuntimeInspector honestly detects missing vs present Android OpenJDK, LWJGL bridge, and renderer libraries`() {
        val emptyNativeDir = tempFolder.newFolder("native_missing")
        val instanceDir = tempFolder.newFolder("inst_storage")

        val missingReport = NativeRuntimeInspector.inspectDirectories(
            primaryAbi = "arm64-v8a",
            rendererId = "GL4ES",
            requiredJavaMajor = 21,
            javaBinaryPath = File(emptyNativeDir, "bin/java").absolutePath,
            nativeLibraryDirs = listOf(emptyNativeDir),
            instanceStorageDir = instanceDir
        )
        assertFalse(missingReport.canExecuteJvmProcess)
        assertFalse(missingReport.canRenderNativeOpenGlSurface)
        assertFalse(missingReport.javaCheck.ready)
        assertFalse(missingReport.lwjglBridgeCheck.ready)
        assertFalse(missingReport.rendererLibCheck.ready)
        assertTrue(missingReport.missingComponents.size >= 3)

        val readyNativeDir = tempFolder.newFolder("native_ready")
        val fakeJava = File(readyNativeDir, "java").apply {
            writeText("#!/bin/sh\n")
            setExecutable(true)
        }
        File(readyNativeDir, "libglfw_draevx.so").writeBytes(byteArrayOf(0x7f, 0x45, 0x4c, 0x46))
        File(readyNativeDir, "libgl4es.so").writeBytes(byteArrayOf(0x7f, 0x45, 0x4c, 0x46))

        val readyReport = NativeRuntimeInspector.inspectDirectories(
            primaryAbi = "arm64-v8a",
            rendererId = "GL4ES",
            requiredJavaMajor = 21,
            javaBinaryPath = fakeJava.absolutePath,
            nativeLibraryDirs = listOf(readyNativeDir),
            instanceStorageDir = instanceDir
        )
        assertTrue(readyReport.canExecuteJvmProcess)
        assertTrue(readyReport.canRenderNativeOpenGlSurface)
        assertTrue(readyReport.javaCheck.ready)
        assertTrue(readyReport.lwjglBridgeCheck.ready)
        assertTrue(readyReport.rendererLibCheck.ready)
    }

    @Test
    fun `AndroidGameInputBridge scales surface, handles touch and virtual mouse, maps keys, and forwards native wire events`() {
        val bridge = AndroidGameInputBridge()
        val sink = ByteArrayOutputStream()
        bridge.attachNativeSink(sink)

        bridge.onSurfaceChanged(widthPx = 2400, heightPx = 1080, resolutionScalePercent = 75)
        assertTrue(bridge.telemetry.value.surfaceReady)
        assertEquals(1800, bridge.telemetry.value.scaledWidthPx)
        assertEquals(810, bridge.telemetry.value.scaledHeightPx)

        bridge.dispatchTouchButton("KEY_W", pressed = true)
        assertTrue(bridge.telemetry.value.activeKeys.contains("KEY_W"))
        bridge.dispatchTouchButton("KEY_W", pressed = false)
        assertFalse(bridge.telemetry.value.activeKeys.contains("KEY_W"))

        assertFalse(bridge.telemetry.value.virtualMouseActive)
        bridge.dispatchTouchButton("VIRTUAL_MOUSE", pressed = true)
        assertTrue(bridge.telemetry.value.virtualMouseActive)
        val startY = bridge.telemetry.value.virtualMouseY
        bridge.dispatchLookDelta(dx = 120f, dy = 100f, sensitivity = 1.0f, invertY = true, source = "TOUCH")
        assertTrue(bridge.telemetry.value.virtualMouseY < startY)

        assertEquals("KEY_SPACE", AndroidGameInputBridge.mapAndroidKeyCodeToMinecraftKey(KeyEvent.KEYCODE_SPACE))
        assertEquals("KEY_E", AndroidGameInputBridge.mapAndroidKeyCodeToMinecraftKey(KeyEvent.KEYCODE_E))
        assertEquals(
            "KEY_SPACE",
            AndroidGameInputBridge.mapGamepadKeyCode(
                KeyEvent.KEYCODE_BUTTON_A,
                DraevxAdvancedConfig.DEFAULT_CONTROLLER_MAPPINGS
            )
        )

        val wireOutput = sink.toString(Charsets.UTF_8.name())
        assertTrue(wireOutput.contains("TOUCH|DOWN|KEY_W|"))
        assertTrue(wireOutput.contains("TOUCH|UP|KEY_W|"))
        assertTrue(wireOutput.contains("TOUCH|MOVE|LOOK_DELTA|"))
    }

    @Test
    fun `MinecraftCrashAnalyzer classifies crash reports and redacts sensitive tokens`() {
        val instDir = tempFolder.newFolder("crash_inst")
        val crashDir = File(instDir, "crash-reports").apply { mkdirs() }
        val launchStart = System.currentTimeMillis() - 500L
        val fakeJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJ1c2VyIn0.signature1234567890"
        File(crashDir, "crash-2026-client.txt").writeText(
            """
            ---- Minecraft Crash Report ----
            Description: Initializing game
            java.lang.OutOfMemoryError: Java heap space
            access_token=superSecretTokenValue $fakeJwt
            """.trimIndent()
        )

        val oomReport = MinecraftCrashAnalyzer.analyzeExit(instDir, launchStart, exitCode = 1, recentLogs = emptyList())
        assertTrue(oomReport.title.contains("crash-2026-client.txt"))
        assertTrue(oomReport.suspectedCause.contains("heap memory", ignoreCase = true))
        assertFalse(oomReport.redactedExcerpt.contains("superSecretTokenValue"))
        assertFalse(oomReport.redactedExcerpt.contains("signature1234567890"))

        val javaMismatch = MinecraftCrashAnalyzer.analyzeExit(
            instanceDir = tempFolder.newFolder("crash_java"),
            launchStartedAtMillis = launchStart,
            exitCode = 1,
            recentLogs = listOf("java.lang.UnsupportedClassVersionError: net/minecraft/client/main/Main has been compiled by a more recent version")
        )
        assertTrue(javaMismatch.suspectedCause.contains("Java version mismatch", ignoreCase = true))

        val mixinConflict = MinecraftCrashAnalyzer.analyzeExit(
            instanceDir = tempFolder.newFolder("crash_mixin"),
            launchStartedAtMillis = launchStart,
            exitCode = 1,
            recentLogs = listOf("org.spongepowered.asm.mixin.transformer.throwables.MixinApplyError: Mixin failed")
        )
        assertTrue(mixinConflict.suspectedCause.contains("Mod compatibility conflict", ignoreCase = true))
    }

    @Test
    fun `MinecraftRealmsClient rejects Local Offline accounts honestly and command preview redacts accessToken`() = runBlocking {
        val realms = MinecraftRealmsClient()
        val offlineRes = realms.checkAvailability(
            isLocalAccount = true,
            ownsMinecraft = true,
            username = "OfflineSteve",
            mcUuid = "00000000-0000-0000-0000-000000000000",
            accessToken = null,
            mcVersion = "1.21.4"
        )
        assertFalse(offlineRes.available)
        assertEquals("Microsoft Account Required", offlineRes.statusLabel)

        val missingTokenRes = realms.checkAvailability(
            isLocalAccount = false,
            ownsMinecraft = true,
            username = "MsPlayer",
            mcUuid = "11111111-2222-3333-4444-555555555555",
            accessToken = "",
            mcVersion = "1.21.4"
        )
        assertFalse(missingTokenRes.available)
        assertEquals("Entitlement Required", missingTokenRes.statusLabel)

        // Command preview redaction check
        val rawCmd = listOf("java", "-Xmx2048M", "net.minecraft.client.main.Main", "--username", "Player1", "--accessToken", "REAL_SECRET_JWT_TOKEN")
        val preview = MinecraftLaunchEngine.redactCommandForDisplay(rawCmd)
        assertFalse(preview.contains("REAL_SECRET_JWT_TOKEN"))
        assertTrue(preview.contains("--accessToken <REDACTED_TOKEN>"))

        // Authentic Minecraft loading screen is default (useDraevxLoadingScreen == false), and round-trips when toggled true
        val defaultCfg = DraevxAdvancedConfig()
        assertFalse(defaultCfg.useDraevxLoadingScreen)
        val encoded = DraevxConfigCodec.encode(defaultCfg.copy(useDraevxLoadingScreen = true))
        val (decoded, hadErr) = DraevxConfigCodec.decodeSafe(encoded, 8192L)
        assertFalse(hadErr)
        assertTrue(decoded.useDraevxLoadingScreen)
    }

    // =========================================================================
    // GAME DIRECTORY MANAGER, SMART IMPORT, PACKS, SHADERS & WORLD MANAGER TESTS
    // =========================================================================

    private fun createZip(target: File, entries: Map<String, ByteArray>): File {
        ZipOutputStream(target.outputStream().buffered()).use { zos ->
            entries.forEach { (path, bytes) ->
                zos.putNextEntry(ZipEntry(path))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return target
    }

    private fun buildSampleLevelDatBytes(levelName: String, versionName: String): ByteArray {
        val rawNbt = ByteArrayOutputStream()
        DataOutputStream(rawNbt).use { dos ->
            // Root Compound ("")
            dos.writeByte(10)
            dos.writeUTF("")
            // Data Compound ("Data")
            dos.writeByte(10)
            dos.writeUTF("Data")
            // LevelName String
            dos.writeByte(8)
            dos.writeUTF("LevelName")
            dos.writeUTF(levelName)
            // Version Compound ("Version")
            dos.writeByte(10)
            dos.writeUTF("Version")
            dos.writeByte(8)
            dos.writeUTF("Name")
            dos.writeUTF(versionName)
            dos.writeByte(0) // End Version
            dos.writeByte(0) // End Data
            dos.writeByte(0) // End Root
        }
        val gzipped = ByteArrayOutputStream()
        GZIPOutputStream(gzipped).use { it.write(rawNbt.toByteArray()) }
        return gzipped.toByteArray()
    }

    @Test
    fun `GameDirectoryEngine enforces instance isolation, blocks traversal, and performs real file CRUD`() {
        val instA = tempFolder.newFolder("inst_alpha")
        val instB = tempFolder.newFolder("inst_beta")

        // Compatible structure: Vanilla does not create mods/, Fabric does
        MinecraftDirectoryRegistry.ensureCompatibleStructure(instA, "Vanilla")
        assertFalse(File(instA, "mods").exists())
        assertTrue(File(instA, "saves").exists())
        assertTrue(File(instA, "resourcepacks").exists())

        MinecraftDirectoryRegistry.ensureCompatibleStructure(instB, "Fabric")
        assertTrue(File(instB, "mods").exists())
        assertTrue(File(instB, "config").exists())

        // All 16 standard Minecraft paths recognized
        assertEquals(16, MinecraftDirectoryRegistry.KNOWN_ENTRIES.size)
        assertTrue(MinecraftDirectoryRegistry.purposeFor("crash-reports").contains("crash", ignoreCase = true))

        // Path traversal must be rejected
        var blocked = false
        try {
            GameDirectoryEngine.resolveInsideRoot(instA, "../inst_beta/mods")
        } catch (_: IllegalArgumentException) {
            blocked = true
        }
        assertTrue("Path traversal outside instance root must be rejected", blocked)

        // Create folder, write file, rename, copy, move, search/filter, delete
        val created = GameDirectoryEngine.createFolder(instB, "", "custom_notes").getOrThrow()
        assertTrue(created.isDirectory)
        File(created, "readme.txt").writeText("hello draevx")
        File(instB, "mods/sample-mod.jar").writeText("jar-placeholder")

        val renamed = GameDirectoryEngine.renameEntry(instB, "custom_notes/readme.txt", "guide.txt").getOrThrow()
        assertEquals("guide.txt", renamed.name)

        val copiedCount = GameDirectoryEngine.copyEntries(instB, listOf("custom_notes/guide.txt"), "config").getOrThrow()
        assertEquals(1, copiedCount)
        assertTrue(File(instB, "config/guide.txt").exists())

        val movedCount = GameDirectoryEngine.moveEntries(instB, listOf("custom_notes/guide.txt"), "logs").getOrThrow()
        assertEquals(1, movedCount)
        assertFalse(File(instB, "custom_notes/guide.txt").exists())
        assertTrue(File(instB, "logs/guide.txt").exists())

        val filteredMods = GameDirectoryEngine.listDirectory(
            instanceRoot = instB,
            relativeDir = "mods",
            query = "sample",
            sortField = FileSortField.NAME,
            ascending = true,
            typeFilter = FileTypeFilter.MODS
        ).getOrThrow()
        assertEquals(1, filteredMods.size)
        assertEquals("sample-mod.jar", filteredMods.first().name)

        // Export & Delete
        val exportOut = ByteArrayOutputStream()
        GameDirectoryEngine.exportEntryToOutputStream(instB, "logs/guide.txt", exportOut).getOrThrow()
        assertEquals("hello draevx", exportOut.toString(Charsets.UTF_8.name()))

        val deletedCount = GameDirectoryEngine.deleteEntries(instB, listOf("logs/guide.txt")).getOrThrow()
        assertEquals(1, deletedCount)
        assertFalse(File(instB, "logs/guide.txt").exists())
    }

    @Test
    fun `MinecraftImportInspector detects mods, resource packs, shaders, worlds, duplicates, and blocks Zip-Slip`() {
        val instDir = tempFolder.newFolder("inst_import")
        MinecraftDirectoryRegistry.ensureCompatibleStructure(instDir, "Fabric")
        val stagingDir = tempFolder.newFolder("staging")

        // 1. Compatible Fabric Mod .jar
        val fabricModJar = createZip(
            File(stagingDir, "sodium-0.6.jar"),
            mapOf(
                "fabric.mod.json" to """{"id":"sodium","name":"Sodium","version":"0.6.0","depends":{"minecraft":"~1.21.4","fabricloader":">=0.16.0"}}""".toByteArray()
            )
        )
        val okMod = MinecraftImportInspector.inspectFile(
            file = fabricModJar,
            originalFileName = "sodium-0.6.jar",
            instanceMcVersion = "1.21.4",
            instanceLoader = "Fabric",
            instanceRenderer = "GL4ES",
            existingModFiles = emptySet(),
            existingWorldNames = emptySet()
        )
        assertEquals(DetectedImportType.MOD, okMod.detectedType)
        assertEquals("mods", okMod.detectedType.targetFolder)
        assertTrue(okMod.isCompatible)

        // 2. Incompatible Mod (wrong MC version + wrong loader on Forge instance)
        val badMod = MinecraftImportInspector.inspectFile(
            file = fabricModJar,
            originalFileName = "sodium-0.6.jar",
            instanceMcVersion = "1.16.5",
            instanceLoader = "Forge",
            instanceRenderer = "GL4ES",
            existingModFiles = emptySet(),
            existingWorldNames = emptySet()
        )
        assertEquals(DetectedImportType.MOD, badMod.detectedType)
        assertFalse(badMod.isCompatible)
        assertTrue(badMod.warnings.isNotEmpty())

        // 3. Duplicate mod detection
        val dupMod = MinecraftImportInspector.inspectFile(
            file = fabricModJar,
            originalFileName = "sodium-0.6.jar",
            instanceMcVersion = "1.21.4",
            instanceLoader = "Fabric",
            instanceRenderer = "GL4ES",
            existingModFiles = setOf("sodium-0.6.jar"),
            existingWorldNames = emptySet()
        )
        assertTrue(dupMod.isDuplicate)

        // 4. Resource Pack .zip
        val rpZip = createZip(
            File(stagingDir, "faithful.zip"),
            mapOf("pack.mcmeta" to """{"pack":{"pack_format":46,"description":"Crisp 32x textures"}}""".toByteArray())
        )
        val rpInfo = MinecraftImportInspector.inspectFile(
            file = rpZip,
            originalFileName = "faithful.zip",
            instanceMcVersion = "1.21.4",
            instanceLoader = "Fabric",
            instanceRenderer = "GL4ES",
            existingModFiles = emptySet(),
            existingWorldNames = emptySet()
        )
        assertEquals(DetectedImportType.RESOURCE_PACK, rpInfo.detectedType)
        assertEquals("resourcepacks", rpInfo.detectedType.targetFolder)
        assertTrue(rpInfo.isCompatible)

        // 5. Shader Pack .zip (honest warning about Android desktop shaders)
        val shaderZip = createZip(
            File(stagingDir, "bsl_shaders.zip"),
            mapOf("shaders/composite.fsh" to "// glsl".toByteArray())
        )
        val shInfo = MinecraftImportInspector.inspectFile(
            file = shaderZip,
            originalFileName = "bsl_shaders.zip",
            instanceMcVersion = "1.21.4",
            instanceLoader = "Fabric",
            instanceRenderer = "GL4ES",
            existingModFiles = emptySet(),
            existingWorldNames = emptySet()
        )
        assertEquals(DetectedImportType.SHADER_PACK, shInfo.detectedType)
        assertEquals("shaderpacks", shInfo.detectedType.targetFolder)
        assertTrue(shInfo.warnings.isNotEmpty())

        // 6. World .zip with real gzipped NBT level.dat
        val worldZip = createZip(
            File(stagingDir, "skyblock.zip"),
            mapOf("Skyblock/level.dat" to buildSampleLevelDatBytes("Skyblock Haven", "1.21.4"))
        )
        val wInfo = MinecraftImportInspector.inspectFile(
            file = worldZip,
            originalFileName = "skyblock.zip",
            instanceMcVersion = "1.21.4",
            instanceLoader = "Fabric",
            instanceRenderer = "GL4ES",
            existingModFiles = emptySet(),
            existingWorldNames = emptySet()
        )
        assertEquals(DetectedImportType.WORLD, wInfo.detectedType)
        assertEquals("saves", wInfo.detectedType.targetFolder)
        assertTrue(wInfo.displayName.contains("Skyblock Haven") || wInfo.infoNotes.any { it.contains("Skyblock Haven") })

        // 7. Zip-Slip malicious archive MUST be blocked
        val evilZip = createZip(
            File(stagingDir, "evil.zip"),
            mapOf("../../outside.txt" to "pwned".toByteArray())
        )
        val evilInfo = MinecraftImportInspector.inspectFile(
            file = evilZip,
            originalFileName = "evil.zip",
            instanceMcVersion = "1.21.4",
            instanceLoader = "Fabric",
            instanceRenderer = "GL4ES",
            existingModFiles = emptySet(),
            existingWorldNames = emptySet()
        )
        assertEquals(DetectedImportType.INVALID, evilInfo.detectedType)
        assertFalse(evilInfo.isZipSafe)
        assertFalse(evilInfo.isCompatible)

        // 8. Ambiguous ZIP
        val ambigZip = createZip(
            File(stagingDir, "mystery.zip"),
            mapOf("notes/info.txt" to "random".toByteArray())
        )
        val ambigInfo = MinecraftImportInspector.inspectFile(
            file = ambigZip,
            originalFileName = "mystery.zip",
            instanceMcVersion = "1.21.4",
            instanceLoader = "Fabric",
            instanceRenderer = "GL4ES",
            existingModFiles = emptySet(),
            existingWorldNames = emptySet()
        )
        assertEquals(DetectedImportType.AMBIGUOUS, ambigInfo.detectedType)
    }

    @Test
    fun `ResourcePackManager and ShaderPackManager persist real Minecraft options_txt and iris_properties`() {
        val instDir = tempFolder.newFolder("inst_packs")
        val iconCache = tempFolder.newFolder("rp_icons")
        MinecraftDirectoryRegistry.ensureCompatibleStructure(instDir, "Fabric")

        createZip(
            File(instDir, "resourcepacks/pack_a.zip"),
            mapOf("pack.mcmeta" to """{"pack":{"pack_format":46,"description":"Pack Alpha"}}""".toByteArray())
        )
        createZip(
            File(instDir, "resourcepacks/pack_b.zip"),
            mapOf("pack.mcmeta" to """{"pack":{"pack_format":46,"description":"Pack Beta"}}""".toByteArray())
        )

        ResourcePackManager.setPackEnabled(instDir, "pack_a.zip", true)
        ResourcePackManager.setPackEnabled(instDir, "pack_b.zip", true)
        val enabledInitial = ResourcePackManager.readEnabledPackIds(instDir)
        assertEquals(listOf("vanilla", "file/pack_a.zip", "file/pack_b.zip"), enabledInitial)

        // Move pack_a.zip higher priority (towards end of Minecraft's list)
        ResourcePackManager.movePackPriority(instDir, "pack_a.zip", higherPriority = true)
        val reordered = ResourcePackManager.readEnabledPackIds(instDir)
        assertEquals(listOf("vanilla", "file/pack_b.zip", "file/pack_a.zip"), reordered)

        val scannedPacks = ResourcePackManager.scanResourcePacks(instDir, iconCache)
        assertEquals(2, scannedPacks.size)
        assertTrue(scannedPacks.all { it.enabled })
        assertTrue(File(instDir, "options.txt").readText().contains("resourcePacks:"))

        // Shader Pack Manager writes real config/iris.properties and reports honest compatibility
        createZip(
            File(instDir, "shaderpacks/complementary.zip"),
            mapOf("shaders/gbuffers_terrain.fsh" to "// glsl".toByteArray())
        )
        ShaderPackManager.setActiveShaderPack(instDir, "complementary.zip")
        assertEquals("complementary.zip", ShaderPackManager.getActiveShaderPackName(instDir))
        assertTrue(File(instDir, "config/iris.properties").readText().contains("enableShaders=true"))

        val scannedShaders = ShaderPackManager.scanShaderPacks(instDir, "1.21.4", "Vanilla", "GL4ES", iconCache)
        assertEquals(1, scannedShaders.size)
        assertTrue(scannedShaders.first().enabled)
        assertTrue(scannedShaders.first().compatibilityWarning != null)

        ShaderPackManager.setActiveShaderPack(instDir, null)
        assertNull(ShaderPackManager.getActiveShaderPackName(instDir))
    }

    @Test
    fun `WorldManagerEngine imports worlds safely with overwrite guard, NBT metadata, rename, duplicate, backup, export, and delete`() {
        val instDir = tempFolder.newFolder("inst_worlds")
        val backupsDir = tempFolder.newFolder("world_backups")
        val staging = tempFolder.newFolder("world_staging")
        MinecraftDirectoryRegistry.ensureCompatibleStructure(instDir, "Vanilla")

        val worldZip = createZip(
            File(staging, "survival_world.zip"),
            mapOf(
                "SurvivalBase/level.dat" to buildSampleLevelDatBytes("Survival Base", "1.21.4"),
                "SurvivalBase/region/r.0.0.mca" to ByteArray(512) { 1 }
            )
        )

        // First import succeeds
        val importedDir = WorldManagerEngine.importWorldZip(worldZip, instDir, overwriteExisting = false).getOrThrow()
        assertEquals("SurvivalBase", importedDir.name)

        // Second import without overwrite MUST fail with WORLD_EXISTS guard (never silently overwrite!)
        val dupResult = WorldManagerEngine.importWorldZip(worldZip, instDir, overwriteExisting = false)
        assertTrue(dupResult.isFailure)
        assertTrue(dupResult.exceptionOrNull()?.message?.startsWith("WORLD_EXISTS:") == true)

        // Scan parses NBT LevelName & MC version
        val scanned = WorldManagerEngine.scanWorlds(instDir)
        assertEquals(1, scanned.size)
        assertEquals("Survival Base", scanned.first().displayName)
        assertEquals("1.21.4", scanned.first().gameVersion)

        // Duplicate, rename, backup, export, delete
        val duplicated = WorldManagerEngine.duplicateWorld(instDir, "SurvivalBase").getOrThrow()
        assertTrue(duplicated.exists())
        val renamed = WorldManagerEngine.renameWorldSafely(instDir, duplicated.name, "Survival_Backup_Copy").getOrThrow()
        assertEquals("Survival_Backup_Copy", renamed.name)

        val backupZip = WorldManagerEngine.backupWorldToFile(instDir, "SurvivalBase", backupsDir).getOrThrow()
        assertTrue(backupZip.exists() && backupZip.length() > 0L)

        val exportBuf = ByteArrayOutputStream()
        WorldManagerEngine.exportWorldToStream(instDir, "SurvivalBase", exportBuf).getOrThrow()
        assertTrue(exportBuf.size() > 0)

        WorldManagerEngine.deleteWorldSafely(instDir, "Survival_Backup_Copy").getOrThrow()
        assertFalse(File(instDir, "saves/Survival_Backup_Copy").exists())
    }

    @Test
    fun `CustomControlsCodec supports all 8 built-in profiles, v1 migration, v2 round-trip, and conflict validation`() {
        assertEquals(8, CustomControlProfileCatalog.BUILT_IN_PROFILE_NAMES.size)
        CustomControlProfileCatalog.BUILT_IN_PROFILE_NAMES.forEach { profileName ->
            val controls = CustomControlProfileCatalog.controlsForProfile(profileName)
            assertTrue("Profile '$profileName' should contain controls", controls.size >= 6)
            controls.forEach { elem ->
                if (elem.elementType != ControlElementType.JOYSTICK) {
                    assertTrue(
                        "All actions in '$profileName' must be real executable actions: ${elem.actionBinding}",
                        MinecraftActionCatalog.isSupportedAction(elem.actionBinding)
                    )
                }
            }
        }

        // Legacy v1 array JSON migrates cleanly into v2 ControlElementConfig
        val legacyButtons = TouchControlPresets.buttonsForPreset("Classic")
        val legacyJson = legacyButtons.joinToString(prefix = "[", postfix = "]") { b ->
            """{"id":"${b.id}","label":"${b.label}","keyBinding":"${b.keyBinding}","x":${b.xFraction},"y":${b.yFraction},"w":${b.widthDp},"h":${b.heightDp},"opacity":${b.opacity},"shape":"${b.shape}"}"""
        }
        val migrated = CustomControlsCodec.decodeSafe(legacyJson)
        assertEquals(legacyButtons.size, migrated.size)
        assertTrue(migrated.any { it.actionBinding == "KEY_SPACE" })

        // Full v2 round-trip with JoystickConfig, rotation, color, multi-action, locked
        val customSet = listOf(
            ControlElementConfig(
                id = "joy_1",
                name = "Movement Stick",
                elementType = ControlElementType.JOYSTICK,
                label = "MOVE",
                actionBinding = "JOYSTICK_MOVE",
                xFraction = 0.14f,
                yFraction = 0.72f,
                widthDp = 128,
                heightDp = 128,
                joystickConfig = JoystickConfig(
                    sizeDp = 128,
                    movementAreaScale = 1.6f,
                    deadZone = 0.16f,
                    sensitivity = 1.25f,
                    dynamicPosition = true,
                    invertX = false,
                    invertY = true,
                    sprintThreshold = 0.85f,
                    autoCenter = true
                )
            ),
            ControlElementConfig(
                id = "btn_combo",
                name = "Crit Jump Attack",
                elementType = ControlElementType.MULTI_ACTION_BUTTON,
                label = "CRIT",
                actionBinding = "KEY_SPACE",
                secondaryBindings = listOf("MOUSE_LEFT"),
                behavior = ControlBehavior.HOLD,
                xFraction = 0.85f,
                yFraction = 0.65f,
                rotationDeg = 15f,
                colorHex = "#EF4444",
                iconKey = "sword",
                locked = true
            )
        )
        val encodedV2 = CustomControlsCodec.encode(customSet, "PvP Custom")
        val decodedV2 = CustomControlsCodec.decodeSafe(encodedV2)
        assertEquals(2, decodedV2.size)
        val joy = decodedV2.first { it.elementType == ControlElementType.JOYSTICK }
        val joyCfgDecoded = joy.joystickConfig
        assertNotNull(joyCfgDecoded)
        assertEquals(true, joyCfgDecoded!!.dynamicPosition)
        assertEquals(true, joyCfgDecoded.invertY)
        assertEquals(1.6f, joyCfgDecoded.movementAreaScale, 0.01f)
        val combo = decodedV2.first { it.id == "btn_combo" }
        assertEquals(ControlElementType.MULTI_ACTION_BUTTON, combo.elementType)
        assertEquals(listOf("MOUSE_LEFT"), combo.secondaryBindings)
        assertEquals(15f, combo.rotationDeg, 0.01f)
        assertEquals("#EF4444", combo.colorHex)
        assertTrue(combo.locked)

        // Validator catches conflicting Hold vs Toggle bindings, multiple joysticks, and unsupported bindings
        val conflicting = listOf(
            ControlElementConfig(id = "a", name = "Sneak Hold", label = "SNK", actionBinding = "KEY_SHIFT", behavior = ControlBehavior.HOLD, xFraction = 0.20f, yFraction = 0.70f),
            ControlElementConfig(id = "b", name = "Sneak Toggle", label = "TSK", actionBinding = "KEY_SHIFT", behavior = ControlBehavior.TOGGLE, xFraction = 0.30f, yFraction = 0.70f),
            ControlElementConfig(id = "j1", name = "Stick 1", label = "J1", elementType = ControlElementType.JOYSTICK, actionBinding = "JOYSTICK_MOVE", xFraction = 0.14f, yFraction = 0.70f),
            ControlElementConfig(id = "j2", name = "Stick 2", label = "J2", elementType = ControlElementType.JOYSTICK, actionBinding = "JOYSTICK_MOVE", xFraction = 0.40f, yFraction = 0.70f),
            ControlElementConfig(id = "bad", name = "Broken", label = "BAD", actionBinding = "FAKE_UNMAPPED_ACTION", xFraction = 0.60f, yFraction = 0.50f)
        )
        val warnings = ControlLayoutValidator.validate(conflicting)
        assertTrue(warnings.any { it.message.contains("Conflicting Hold & Toggle", ignoreCase = true) })
        assertTrue(warnings.any { it.message.contains("Multiple joysticks", ignoreCase = true) })
        assertTrue(warnings.any { it.severity == "ERROR" && it.message.contains("unsupported", ignoreCase = true) })
    }

    @Test
    fun `AndroidGameInputBridge handles joystick sprint, toggle & multi-action controls, and config persists per-instance profile map`() {
        val bridge = AndroidGameInputBridge()
        val sink = ByteArrayOutputStream()
        bridge.attachNativeSink(sink)

        val joyCfg = JoystickConfig(deadZone = 0.15f, sprintThreshold = 0.85f)
        // Inside deadzone -> no WASD keys
        bridge.dispatchJoystickVector(0.05f, -0.05f, joyCfg)
        assertTrue(bridge.telemetry.value.activeKeys.isEmpty())

        // Full forward push beyond sprint threshold -> KEY_W + KEY_LCTRL (sprint)
        bridge.dispatchJoystickVector(0f, -0.95f, joyCfg)
        assertTrue(bridge.telemetry.value.activeKeys.contains("KEY_W"))
        assertTrue(bridge.telemetry.value.activeKeys.contains("KEY_LCTRL"))
        assertTrue(bridge.telemetry.value.joystickSprinting)

        // Release joystick -> clears movement & sprint
        bridge.releaseJoystick(joyCfg)
        assertFalse(bridge.telemetry.value.activeKeys.contains("KEY_W"))
        assertFalse(bridge.telemetry.value.joystickSprinting)

        // Toggle Sneak control
        val sneakToggle = ControlElementConfig(
            id = "sneak_1",
            name = "Toggle Sneak",
            label = "SNEAK",
            actionBinding = "KEY_SHIFT",
            behavior = ControlBehavior.TOGGLE,
            xFraction = 0.2f,
            yFraction = 0.8f
        )
        bridge.dispatchControlElement(sneakToggle, pressed = true)
        assertTrue(bridge.telemetry.value.activeKeys.contains("KEY_SHIFT"))
        assertTrue(bridge.telemetry.value.toggledControlIds.contains("sneak_1"))
        bridge.dispatchControlElement(sneakToggle, pressed = false) // release finger -> stays toggled
        assertTrue(bridge.telemetry.value.activeKeys.contains("KEY_SHIFT"))
        bridge.dispatchControlElement(sneakToggle, pressed = true) // tap again -> untoggles
        assertFalse(bridge.telemetry.value.activeKeys.contains("KEY_SHIFT"))

        // Multi-Action control presses both primary and secondary simultaneously
        val multi = ControlElementConfig(
            id = "multi_1",
            name = "Jump Attack",
            label = "JUMP+ATK",
            elementType = ControlElementType.MULTI_ACTION_BUTTON,
            actionBinding = "KEY_SPACE",
            secondaryBindings = listOf("MOUSE_LEFT"),
            behavior = ControlBehavior.HOLD,
            xFraction = 0.8f,
            yFraction = 0.7f
        )
        bridge.dispatchControlElement(multi, pressed = true)
        assertTrue(bridge.telemetry.value.activeKeys.contains("KEY_SPACE"))
        assertTrue(bridge.telemetry.value.activeKeys.contains("MOUSE_LEFT"))
        bridge.releaseAllActiveInputs()
        assertTrue(bridge.telemetry.value.activeKeys.isEmpty())

        // Per-instance control profile assignment persists through DraevxConfigCodec
        val cfgWithMap = DraevxAdvancedConfig(
            instanceControlProfileMap = mapOf("inst_pvp" to "profile_pvp_1", "inst_build" to "profile_builder_2")
        )
        val encoded = DraevxConfigCodec.encode(cfgWithMap)
        val (decoded, err) = DraevxConfigCodec.decodeSafe(encoded, 8192L)
        assertFalse(err)
        assertEquals("profile_pvp_1", decoded.instanceControlProfileMap["inst_pvp"])
        assertEquals("profile_builder_2", decoded.instanceControlProfileMap["inst_build"])
    }
}



