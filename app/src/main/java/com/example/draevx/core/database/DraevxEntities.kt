package com.example.draevx.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "minecraft_instances")
data class MinecraftInstanceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val mcVersion: String,
    val loaderType: String = "Vanilla", // Vanilla, Fabric, Forge, NeoForge, Quilt
    val loaderVersion: String = "",
    val javaRuntimeId: String = "bundled_jre17",
    val ramMb: Int = 2048,
    val jvmArgs: String = "-XX:+UseG1GC -XX:+UnlockExperimentalVMOptions -XX:G1NewSizePercent=20",
    val renderer: String = "GL4ES", // GL4ES, ANGLE, Zink, Vulkan
    val resolutionScale: Int = 80, // 25..100
    val renderDistance: Int = 8,
    val simulationDistance: Int = 6,
    val graphicsQuality: String = "Fancy", // Fast, Fancy, Fabulous
    val particles: String = "Decreased", // All, Decreased, Minimal
    val clouds: String = "Fast", // Off, Fast, Fancy
    val entityDistance: Int = 100,
    val mipmapLevels: Int = 2,
    val fpsCap: Int = 60,
    val vsync: Boolean = false,
    val fpsBoostEnabled: Boolean = false,
    val fpsBoostProfile: String = "Balanced", // Battery Saver, Balanced, Performance, Extreme, Custom
    val fpsBoostBackupJson: String? = null,
    val modCount: Int = 0,
    val storageBytes: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val accentColorHex: String = "#60A5FA",
    val modpackSource: String? = null,
    val iconType: String = "MINECRAFT", // MINECRAFT, LAUNCHER, ANIME, CUSTOM
    val iconKey: String = "grass_block",
    val customIconPath: String = "",
    val iconCropScale: Float = 1.0f,
    val iconCropOffsetX: Float = 0f,
    val iconCropOffsetY: Float = 0f,
    val customGameDir: String = "",
    val customResolutionWidth: Int = 0,
    val customResolutionHeight: Int = 0,
    val envVariables: String = "",
    val installStatus: String = "READY", // NOT_INSTALLED, INSTALLING, READY, FAILED
    val installError: String = ""
)

@Entity(tableName = "installed_versions")
data class InstalledVersionEntity(
    @PrimaryKey val versionId: String,
    val displayName: String,
    val versionType: String, // release, snapshot, old_beta, old_alpha
    val releaseTime: String,
    val manifestUrl: String,
    val clientJarPath: String,
    val clientJarSha1: String,
    val assetIndexId: String,
    val mainClass: String,
    val requiredJavaVersion: Int,
    val totalSizeBytes: Long,
    val verified: Boolean,
    val installedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "installed_mods")
data class InstalledModEntity(
    @PrimaryKey val id: String,
    val instanceId: String,
    val projectId: String,
    val slug: String,
    val name: String,
    val versionNumber: String,
    val fileName: String,
    val localPath: String,
    val mcVersion: String,
    val loader: String,
    val author: String = "",
    val description: String = "",
    val enabled: Boolean = true,
    val isOptimizationMod: Boolean = false,
    val dependenciesCsv: String = "",
    val fileSizeBytes: Long = 0L,
    val installedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "gui_profiles")
data class GuiProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isActive: Boolean = false,
    val presetBase: String = "DRAEVX Violet",
    val configJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloaded_artworks")
data class DownloadedArtworkEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val creator: String,
    val source: String, // AniList, Jikan, Device Photo Picker
    val license: String,
    val remoteUrl: String,
    val localPath: String,
    val thumbnailPath: String,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val isFavorite: Boolean = false,
    val downloadedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "download_tasks")
data class DownloadTaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String, // Minecraft, Java, Mod, Modpack, Wallpaper, 3D Model
    val url: String,
    val targetPath: String,
    val expectedSha1: String? = null,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: String = "QUEUED", // QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, VERIFIED, CANCELLED
    val priority: Int = 5,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "java_runtimes")
data class JavaRuntimeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val majorVersion: Int,
    val vendor: String,
    val architecture: String,
    val installPath: String,
    val binaryExists: Boolean,
    val isDefault: Boolean = false,
    val sizeBytes: Long = 0L,
    val installedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "touch_control_layouts")
data class TouchControlLayoutEntity(
    @PrimaryKey val id: String,
    val name: String,
    val presetType: String, // Pojav-style, Minimal, Compact, Full Keyboard, Custom
    val buttonsJson: String,
    val mouseSensitivity: Float = 1.0f,
    val scrollSensitivity: Float = 1.0f,
    val virtualMouseEnabled: Boolean = true,
    val controllerSupportEnabled: Boolean = true,
    val isActive: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "character_models")
data class CharacterModelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String, // Anime Girls, Anime Boys
    val creator: String,
    val source: String,
    val license: String,
    val format: String, // GLB, glTF, VRM
    val remoteUrl: String,
    val localPath: String,
    val previewImageUrl: String,
    val fileSizeBytes: Long,
    val compatibilityNote: String,
    val isFavorite: Boolean = false,
    val isApplied: Boolean = false,
    val downloadedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "microsoft_accounts")
data class MicrosoftAccountEntity(
    @PrimaryKey val id: String,
    val xuid: String,
    val mcUuid: String,
    val username: String,
    val skinUrl: String,
    val ownsMinecraft: Boolean,
    val isActive: Boolean,
    val expiresAtMillis: Long,
    val updatedAt: Long = System.currentTimeMillis()
)

val MicrosoftAccountEntity.isLocalAccount: Boolean
    get() = id.startsWith("local_") || xuid == LocalAccountHelper.LOCAL_XUID

object LocalAccountHelper {
    const val LOCAL_XUID = "LOCAL_OFFLINE"
    private val USERNAME_REGEX = Regex("^[A-Za-z0-9_]{3,16}$")

    fun validateUsername(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            trimmed.length < 3 -> "Username must be at least 3 characters."
            trimmed.length > 16 -> "Username cannot exceed 16 characters."
            !USERNAME_REGEX.matches(trimmed) -> "Use only letters, numbers, and underscores (_)."
            else -> null
        }
    }

    /**
     * Generates the authentic Minecraft Java Edition offline-mode v3 UUID:
     * UUID.nameUUIDFromBytes("OfflinePlayer:<username>".toByteArray(UTF_8))
     */
    fun offlineUuidFor(username: String): String {
        return java.util.UUID
            .nameUUIDFromBytes("OfflinePlayer:${username.trim()}".toByteArray(Charsets.UTF_8))
            .toString()
    }

    fun createEntity(username: String, isActive: Boolean = true): MicrosoftAccountEntity {
        val clean = username.trim()
        return MicrosoftAccountEntity(
            id = "local_${clean.lowercase(java.util.Locale.US)}",
            xuid = LOCAL_XUID,
            mcUuid = offlineUuidFor(clean),
            username = clean,
            skinUrl = "",
            ownsMinecraft = true,
            isActive = isActive,
            expiresAtMillis = Long.MAX_VALUE
        )
    }
}

