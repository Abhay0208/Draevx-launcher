package com.example.draevx.engine.models

import com.example.R

enum class InstanceIconCategory(val label: String) {
    MINECRAFT("Minecraft"),
    LAUNCHER("Launcher"),
    ANIME("Anime")
}

data class InstanceIconSpec(
    val key: String,
    val label: String,
    val category: InstanceIconCategory,
    val drawableRes: Int? = null,
    val accentHex: String = "#60A5FA"
)

data class InstanceIconSelection(
    val iconType: String = "MINECRAFT", // MINECRAFT, LAUNCHER, ANIME, CUSTOM
    val iconKey: String = "grass_block",
    val customIconPath: String = "",
    val cropScale: Float = 1.0f,
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f
)

object InstanceIconCatalog {
    val MINECRAFT_ICONS: List<InstanceIconSpec> = listOf(
        InstanceIconSpec("grass_block", "Grass Block", InstanceIconCategory.MINECRAFT, accentHex = "#59C173"),
        InstanceIconSpec("diamond_block", "Diamond Block", InstanceIconCategory.MINECRAFT, accentHex = "#38BDF8"),
        InstanceIconSpec("netherite_block", "Netherite Block", InstanceIconCategory.MINECRAFT, accentHex = "#64748B"),
        InstanceIconSpec("crafting_table", "Crafting Table", InstanceIconCategory.MINECRAFT, accentHex = "#C2854C"),
        InstanceIconSpec("ender_chest", "Ender Chest", InstanceIconCategory.MINECRAFT, accentHex = "#2DD4BF"),
        InstanceIconSpec("creeper", "Creeper", InstanceIconCategory.MINECRAFT, accentHex = "#4ADE80"),
        InstanceIconSpec("ender_dragon", "Ender Dragon", InstanceIconCategory.MINECRAFT, accentHex = "#A855F7"),
        InstanceIconSpec("nether_portal", "Nether Portal", InstanceIconCategory.MINECRAFT, accentHex = "#C084FC"),
        InstanceIconSpec("sword", "Diamond Sword", InstanceIconCategory.MINECRAFT, accentHex = "#38BDF8"),
        InstanceIconSpec("pickaxe", "Diamond Pickaxe", InstanceIconCategory.MINECRAFT, accentHex = "#22D3EE")
    )

    val LAUNCHER_ICONS: List<InstanceIconSpec> = listOf(
        InstanceIconSpec("minimal_mc", "Minimal Minecraft", InstanceIconCategory.LAUNCHER, accentHex = "#60A5FA"),
        InstanceIconSpec("draevx_logo", "DRAEVX Emblem", InstanceIconCategory.LAUNCHER, accentHex = "#38BDF8"),
        InstanceIconSpec("pixel_gamepad", "Pixel Controller", InstanceIconCategory.LAUNCHER, accentHex = "#818CF8"),
        InstanceIconSpec("pixel_star", "Pixel Star", InstanceIconCategory.LAUNCHER, accentHex = "#F472B6")
    )

    val ANIME_ICONS: List<InstanceIconSpec> = listOf(
        InstanceIconSpec("anime_girl", "Azure Valkyrie", InstanceIconCategory.ANIME, R.drawable.img_hero_azure_valkyrie_1797359420550, "#60A5FA"),
        InstanceIconSpec("anime_boy", "Starlit Swordsman", InstanceIconCategory.ANIME, R.drawable.img_hero_starlit_swordsman_1797359423189, "#38BDF8"),
        InstanceIconSpec("cyber_warrior", "Cyber Shibuya", InstanceIconCategory.ANIME, R.drawable.img_hero_cyber_shibuya_1797359425690, "#22D3EE"),
        InstanceIconSpec("sakura_school", "Sakura Twilight", InstanceIconCategory.ANIME, R.drawable.img_hero_sakura_twilight_1797359425170, "#F472B6"),
        InstanceIconSpec("dark_fantasy", "Moonlit Citadel", InstanceIconCategory.ANIME, R.drawable.img_hero_moonlit_citadel_1797359425254, "#A5B4FC")
    )

    val ALL_ICONS: List<InstanceIconSpec> = MINECRAFT_ICONS + LAUNCHER_ICONS + ANIME_ICONS

    fun byCategory(category: InstanceIconCategory): List<InstanceIconSpec> = when (category) {
        InstanceIconCategory.MINECRAFT -> MINECRAFT_ICONS
        InstanceIconCategory.LAUNCHER -> LAUNCHER_ICONS
        InstanceIconCategory.ANIME -> ANIME_ICONS
    }

    fun findByKey(key: String): InstanceIconSpec? = ALL_ICONS.find { it.key == key }
}

data class ModLoaderSpec(
    val id: String,
    val displayName: String,
    val description: String,
    val accentHex: String,
    val metadataSource: String
)

object ModLoaderCatalog {
    val LOADERS: List<ModLoaderSpec> = listOf(
        ModLoaderSpec(
            id = "Vanilla",
            displayName = "Vanilla",
            description = "Pure official Minecraft: Java Edition with zero mod loader overhead.",
            accentHex = "#59C173",
            metadataSource = "Mojang Piston Meta"
        ),
        ModLoaderSpec(
            id = "Fabric",
            displayName = "Fabric",
            description = "Lightweight, fast-updating toolchain ideal for Sodium, Lithium & modern mods.",
            accentHex = "#E5C185",
            metadataSource = "meta.fabricmc.net"
        ),
        ModLoaderSpec(
            id = "Forge",
            displayName = "Forge",
            description = "Classic modding ecosystem supporting large legacy and modern modpacks.",
            accentHex = "#60A5FA",
            metadataSource = "maven.minecraftforge.net"
        ),
        ModLoaderSpec(
            id = "NeoForge",
            displayName = "NeoForge",
            description = "Modern community-maintained fork of Forge for Minecraft 1.20.2+.",
            accentHex = "#FB923C",
            metadataSource = "maven.neoforged.net"
        ),
        ModLoaderSpec(
            id = "Quilt",
            displayName = "Quilt",
            description = "Community-driven Fabric-compatible loader with extended developer APIs.",
            accentHex = "#C084FC",
            metadataSource = "meta.quiltmc.org"
        )
    )
}

data class LoaderCompatibilityState(
    val loaderId: String,
    val isLoading: Boolean = false,
    val isCompatible: Boolean = false,
    val versions: List<String> = emptyList(),
    val statusText: String = "Checking…"
)

data class CreateInstanceRequest(
    val name: String,
    val mcVersion: String,
    val loaderType: String,
    val loaderVersion: String,
    val icon: InstanceIconSelection,
    val ramMb: Int,
    val javaRuntimeId: String,
    val jvmArgs: String,
    val renderer: String,
    val customGameDir: String = "",
    val customResolutionWidth: Int = 0,
    val customResolutionHeight: Int = 0,
    val envVariables: String = ""
)

enum class CreationStage(val label: String) {
    IDLE("Ready"),
    VALIDATING("Validating configuration…"),
    CREATING_DIRECTORY("Creating instance directory…"),
    SAVING_METADATA("Saving instance metadata…"),
    DOWNLOADING_GAME("Downloading Minecraft game files…"),
    INSTALLING_LOADER("Installing mod loader…"),
    COMPLETED("Instance ready!"),
    FAILED("Installation failed")
}

data class InstanceCreationState(
    val isActive: Boolean = false,
    val instanceId: String? = null,
    val instanceName: String = "",
    val stage: CreationStage = CreationStage.IDLE,
    val progress: Float = 0f,
    val detailMessage: String = "",
    val errorMessage: String? = null
)

object InstanceNameSuggester {
    fun suggestDefaultName(mcVersion: String, loaderType: String): String {
        val cleanVer = mcVersion.trim().ifBlank { "1.21.4" }
        return when (loaderType) {
            "Vanilla" -> "Vanilla $cleanVer"
            "Fabric" -> "Fabric $cleanVer"
            "Forge" -> "Forge $cleanVer"
            "NeoForge" -> "NeoForge $cleanVer"
            "Quilt" -> "Quilt $cleanVer"
            else -> "Minecraft $cleanVer"
        }
    }

    fun quickSuggestions(mcVersion: String, loaderType: String): List<String> {
        val ver = mcVersion.trim().ifBlank { "1.21.4" }
        return listOf(
            "Survival $ver",
            if (loaderType == "Vanilla") "Vanilla Survival" else "$loaderType Modded",
            "PvP Performance",
            "DRAEVX Ultimate"
        )
    }
}
