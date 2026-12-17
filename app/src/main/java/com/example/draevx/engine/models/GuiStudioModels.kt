package com.example.draevx.engine.models

import com.example.R
import org.json.JSONArray
import org.json.JSONObject

data class HeroCharacterPreset(
    val key: String,
    val label: String,
    val subtitle: String,
    val drawableRes: Int?,
    val recommendedThemeName: String
)

object AnimeHeroCatalog {
    val PRESETS: List<HeroCharacterPreset> = listOf(
        HeroCharacterPreset(
            key = "anime_girl",
            label = "Azure Valkyrie",
            subtitle = "Sky-Island Twilight Heroine",
            drawableRes = R.drawable.img_hero_azure_valkyrie_1797359420550,
            recommendedThemeName = "Azure Twilight"
        ),
        HeroCharacterPreset(
            key = "anime_boy",
            label = "Starlit Swordsman",
            subtitle = "Aurora Valley Explorer",
            drawableRes = R.drawable.img_hero_starlit_swordsman_1797359423189,
            recommendedThemeName = "Midnight Anime"
        ),
        HeroCharacterPreset(
            key = "cyber_fantasy",
            label = "Cyber Shibuya",
            subtitle = "Rainlit Neon Tokyo Runner",
            drawableRes = R.drawable.img_hero_cyber_shibuya_1797359425690,
            recommendedThemeName = "Cyber Tokyo"
        ),
        HeroCharacterPreset(
            key = "sakura_school",
            label = "Sakura Twilight",
            subtitle = "Golden Hour Rooftop Petals",
            drawableRes = R.drawable.img_hero_sakura_twilight_1797359425170,
            recommendedThemeName = "Sakura Dusk"
        ),
        HeroCharacterPreset(
            key = "dark_fantasy",
            label = "Moonlit Citadel",
            subtitle = "Crescent Moon Knight-Mage",
            drawableRes = R.drawable.img_hero_moonlit_citadel_1797359425254,
            recommendedThemeName = "Dark Fantasy"
        ),
        HeroCharacterPreset(
            key = "custom",
            label = "Custom Art",
            subtitle = "Your Uploaded or Downloaded Image",
            drawableRes = null,
            recommendedThemeName = "Azure Twilight"
        )
    )

    fun drawableForKey(key: String): Int =
        PRESETS.find { it.key == key }?.drawableRes ?: R.drawable.img_hero_azure_valkyrie_1797359420550
}

// =========================================================================
// CUSTOM ANIME GUI STUDIO DATA MODELS & SAFE JSON SERIALIZER
// =========================================================================

data class ThemeColorsConfig(
    val presetName: String = "Azure Twilight",
    val primaryHex: String = "#60A5FA",
    val secondaryHex: String = "#38BDF8",
    val accentHex: String = "#F472B6",
    val backgroundHex: String = "#0D1321",
    val cardHex: String = "#162036",
    val textHex: String = "#F8FAFC",
    val mutedTextHex: String = "#94A3B8",
    val buttonHex: String = "#3B82F6",
    val borderHex: String = "#283754",
    val cardTransparency: Float = 0.80f,
    val cornerRadiusDp: Int = 18,
    val cardSpacingDp: Int = 16,
    val cardPaddingDp: Int = 18,
    val borderWidthDp: Float = 1.0f,
    val fontFamilyKey: String = "Plus Jakarta Sans",
    val fontScale: Float = 1.0f,
    val fontWeightKey: String = "Medium",
    val iconStyle: String = "Filled"
)

data class DashboardWidgetConfig(
    val id: String,
    val type: String, // HERO_PLAY, INSTANCE_SUMMARY, STORAGE_DOWNLOADS, PERFORMANCE_STATUS, QUICK_ACTIONS, CHARACTER_PANEL, CUSTOM_BANNER
    val label: String,
    val visible: Boolean = true,
    val order: Int = 0,
    val widthUnits: Int = 1,
    val heightDp: Int = 175,
    val customOpacity: Float? = null,
    val customBgHex: String? = null
)

data class ArtworkSlotConfig(
    val slotKey: String,
    val label: String,
    val imageUri: String = "",
    val scaleMode: String = "Crop", // Fit, Fill, Crop
    val scale: Float = 1.0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val opacity: Float = 0.85f
)

data class NavigationConfig(
    val sidebarPosition: String = "Left", // Left, Right
    val sidebarWidthDp: Int = 92,
    val iconOnlyMode: Boolean = false,
    val itemOrder: List<String> = listOf(
        "home", "instances", "modhub", "fps_boost", "gui_studio", "anime_gallery", "characters_3d", "downloads", "settings"
    ),
    val disabledOptionalItems: Set<String> = emptySet()
)

data class EffectsConfig(
    val neonGlowEnabled: Boolean = false,
    val animatedGridEnabled: Boolean = false,
    val smoothTransitionsEnabled: Boolean = true,
    val animatedWallpaperEnabled: Boolean = true,
    val glassBlurStrength: Float = 0.45f,
    val characterSide: String = "Right", // Left, Right, Hidden
    val characterScale: Float = 1.0f,
    val characterOffsetX: Float = 0f,
    val characterOffsetY: Float = 0f
)

data class GuiStudioConfig(
    val profileName: String = "Azure Twilight",
    val theme: ThemeColorsConfig = ThemeColorsConfig(),
    val widgets: List<DashboardWidgetConfig> = defaultWidgets(),
    val artworkSlots: List<ArtworkSlotConfig> = defaultArtworkSlots(),
    val navigation: NavigationConfig = NavigationConfig(),
    val effects: EffectsConfig = EffectsConfig()
) {
    companion object {
        val ESSENTIAL_NAV_IDS = setOf("home", "settings")

        val FONT_FAMILIES = listOf(
            "Plus Jakarta Sans",
            "Space Grotesk",
            "Quicksand",
            "JetBrains Mono",
            "Cinzel",
            "Orbitron"
        )

        val THEME_PRESETS: List<ThemeColorsConfig> = listOf(
            ThemeColorsConfig(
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
                fontFamilyKey = "Plus Jakarta Sans"
            ),
            ThemeColorsConfig(
                presetName = "Midnight Anime",
                primaryHex = "#818CF8",
                secondaryHex = "#22D3EE",
                accentHex = "#FB7185",
                backgroundHex = "#0B1120",
                cardHex = "#151F34",
                textHex = "#F1F5F9",
                mutedTextHex = "#94A3B8",
                buttonHex = "#4F46E5",
                borderHex = "#263452",
                fontFamilyKey = "Space Grotesk"
            ),
            ThemeColorsConfig(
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
                cornerRadiusDp = 22,
                fontFamilyKey = "Quicksand"
            ),
            ThemeColorsConfig(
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
                cornerRadiusDp = 14,
                fontFamilyKey = "Space Grotesk"
            ),
            ThemeColorsConfig(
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
                cornerRadiusDp = 16,
                fontFamilyKey = "Cinzel"
            ),
            ThemeColorsConfig(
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
                cornerRadiusDp = 14,
                fontFamilyKey = "Plus Jakarta Sans"
            ),
            ThemeColorsConfig(
                presetName = "Soft Lavender",
                primaryHex = "#A78BFA",
                secondaryHex = "#38BDF8",
                accentHex = "#F472B6",
                backgroundHex = "#121324",
                cardHex = "#1C1E36",
                textHex = "#F8FAFC",
                mutedTextHex = "#A3A8C3",
                buttonHex = "#7C3AED",
                borderHex = "#31355C",
                fontFamilyKey = "Plus Jakarta Sans"
            )
        )

        fun defaultWidgets(): List<DashboardWidgetConfig> = listOf(
            DashboardWidgetConfig("w_instance", "INSTANCE_SUMMARY", "Active Instance", true, 0, 1, 152),
            DashboardWidgetConfig("w_storage", "STORAGE_DOWNLOADS", "Downloads & Storage", true, 1, 1, 152),
            DashboardWidgetConfig("w_perf", "PERFORMANCE_STATUS", "Device Performance", true, 2, 1, 152)
        )

        fun defaultArtworkSlots(): List<ArtworkSlotConfig> = listOf(
            ArtworkSlotConfig("main_wallpaper", "Home Hero Wallpaper", opacity = 0.90f),
            ArtworkSlotConfig("startup_screen", "Startup Screen Background", opacity = 0.92f),
            ArtworkSlotConfig("anime_girl", "Anime Girl Artwork", opacity = 0.92f),
            ArtworkSlotConfig("anime_boy", "Anime Boy Artwork", opacity = 0.92f),
            ArtworkSlotConfig("character_panel", "Character Panel", opacity = 0.95f),
            ArtworkSlotConfig("sidebar_bg", "Sidebar Background", opacity = 0.35f),
            ArtworkSlotConfig("nav_bg", "Navigation Background", opacity = 0.30f),
            ArtworkSlotConfig("card_artwork", "Card Artwork Overlay", opacity = 0.25f),
            ArtworkSlotConfig("loading_screen", "Loading Screen Artwork", opacity = 0.50f),
            ArtworkSlotConfig("profile_art", "Profile Artwork", opacity = 0.85f),
            ArtworkSlotConfig("section_banner", "Custom Section Banner", opacity = 0.55f)
        )

        fun toJson(config: GuiStudioConfig): String {
            val root = JSONObject()
            root.put("schemaVersion", 2)
            root.put("profileName", config.profileName)

            val t = config.theme
            root.put("theme", JSONObject().apply {
                put("presetName", t.presetName)
                put("primaryHex", t.primaryHex)
                put("secondaryHex", t.secondaryHex)
                put("accentHex", t.accentHex)
                put("backgroundHex", t.backgroundHex)
                put("cardHex", t.cardHex)
                put("textHex", t.textHex)
                put("mutedTextHex", t.mutedTextHex)
                put("buttonHex", t.buttonHex)
                put("borderHex", t.borderHex)
                put("cardTransparency", t.cardTransparency.toDouble())
                put("cornerRadiusDp", t.cornerRadiusDp)
                put("cardSpacingDp", t.cardSpacingDp)
                put("cardPaddingDp", t.cardPaddingDp)
                put("borderWidthDp", t.borderWidthDp.toDouble())
                put("fontFamilyKey", t.fontFamilyKey)
                put("fontScale", t.fontScale.toDouble())
                put("fontWeightKey", t.fontWeightKey)
                put("iconStyle", t.iconStyle)
            })

            root.put("widgets", JSONArray().apply {
                config.widgets.sortedBy { it.order }.forEach { w ->
                    put(JSONObject().apply {
                        put("id", w.id)
                        put("type", w.type)
                        put("label", w.label)
                        put("visible", w.visible)
                        put("order", w.order)
                        put("widthUnits", w.widthUnits)
                        put("heightDp", w.heightDp)
                        w.customOpacity?.let { put("customOpacity", it.toDouble()) }
                        w.customBgHex?.let { put("customBgHex", it) }
                    })
                }
            })

            root.put("artworkSlots", JSONArray().apply {
                config.artworkSlots.forEach { a ->
                    put(JSONObject().apply {
                        put("slotKey", a.slotKey)
                        put("label", a.label)
                        put("imageUri", a.imageUri)
                        put("scaleMode", a.scaleMode)
                        put("scale", a.scale.toDouble())
                        put("offsetX", a.offsetX.toDouble())
                        put("offsetY", a.offsetY.toDouble())
                        put("opacity", a.opacity.toDouble())
                    })
                }
            })

            val n = config.navigation
            root.put("navigation", JSONObject().apply {
                put("sidebarPosition", n.sidebarPosition)
                put("sidebarWidthDp", n.sidebarWidthDp)
                put("iconOnlyMode", n.iconOnlyMode)
                put("itemOrder", JSONArray().apply { n.itemOrder.forEach { put(it) } })
                put("disabledOptionalItems", JSONArray().apply {
                    n.disabledOptionalItems.filterNot { it in ESSENTIAL_NAV_IDS }.forEach { put(it) }
                })
            })

            val e = config.effects
            root.put("effects", JSONObject().apply {
                put("neonGlowEnabled", e.neonGlowEnabled)
                put("animatedGridEnabled", e.animatedGridEnabled)
                put("smoothTransitionsEnabled", e.smoothTransitionsEnabled)
                put("animatedWallpaperEnabled", e.animatedWallpaperEnabled)
                put("glassBlurStrength", e.glassBlurStrength.toDouble())
                put("characterSide", e.characterSide)
                put("characterScale", e.characterScale.toDouble())
                put("characterOffsetX", e.characterOffsetX.toDouble())
                put("characterOffsetY", e.characterOffsetY.toDouble())
            })

            return root.toString(2)
        }

        fun fromJsonSafe(raw: String?): GuiStudioConfig {
            if (raw.isNullOrBlank()) return GuiStudioConfig()
            return runCatching {
                val root = JSONObject(raw)
                val tObj = root.optJSONObject("theme")
                val theme = if (tObj != null) {
                    ThemeColorsConfig(
                        presetName = tObj.optString("presetName", "Azure Twilight"),
                        primaryHex = sanitizeHex(tObj.optString("primaryHex"), "#60A5FA"),
                        secondaryHex = sanitizeHex(tObj.optString("secondaryHex"), "#38BDF8"),
                        accentHex = sanitizeHex(tObj.optString("accentHex"), "#F472B6"),
                        backgroundHex = sanitizeHex(tObj.optString("backgroundHex"), "#0D1321"),
                        cardHex = sanitizeHex(tObj.optString("cardHex"), "#162036"),
                        textHex = sanitizeHex(tObj.optString("textHex"), "#F8FAFC"),
                        mutedTextHex = sanitizeHex(tObj.optString("mutedTextHex"), "#94A3B8"),
                        buttonHex = sanitizeHex(tObj.optString("buttonHex"), "#3B82F6"),
                        borderHex = sanitizeHex(tObj.optString("borderHex"), "#283754"),
                        cardTransparency = tObj.optDouble("cardTransparency", 0.80).toFloat().coerceIn(0.25f, 1.0f),
                        cornerRadiusDp = tObj.optInt("cornerRadiusDp", 18).coerceIn(0, 32),
                        cardSpacingDp = tObj.optInt("cardSpacingDp", 16).coerceIn(6, 28),
                        cardPaddingDp = tObj.optInt("cardPaddingDp", 18).coerceIn(10, 28),
                        borderWidthDp = tObj.optDouble("borderWidthDp", 1.0).toFloat().coerceIn(0f, 3f),
                        fontFamilyKey = tObj.optString("fontFamilyKey", "Plus Jakarta Sans").takeIf { it in FONT_FAMILIES } ?: "Plus Jakarta Sans",
                        fontScale = tObj.optDouble("fontScale", 1.0).toFloat().coerceIn(0.85f, 1.30f),
                        fontWeightKey = tObj.optString("fontWeightKey", "Medium"),
                        iconStyle = tObj.optString("iconStyle", "Filled")
                    )
                } else ThemeColorsConfig()

                val wArr = root.optJSONArray("widgets")
                val widgets = if (wArr != null && wArr.length() > 0) {
                    buildList {
                        for (i in 0 until wArr.length()) {
                            val w = wArr.getJSONObject(i)
                            add(
                                DashboardWidgetConfig(
                                    id = w.optString("id", "w_$i"),
                                    type = w.optString("type", "CUSTOM_BANNER"),
                                    label = w.optString("label", "Panel").replace("Neural Core", "Minecraft"),
                                    visible = w.optBoolean("visible", true),
                                    order = w.optInt("order", i),
                                    widthUnits = w.optInt("widthUnits", 1).coerceIn(1, 3),
                                    heightDp = w.optInt("heightDp", 152).coerceIn(115, 280),
                                    customOpacity = if (w.has("customOpacity")) w.optDouble("customOpacity").toFloat().coerceIn(0.2f, 1f) else null,
                                    customBgHex = w.optString("customBgHex").takeIf { it.startsWith("#") }
                                )
                            )
                        }
                    }
                } else defaultWidgets()

                val aArr = root.optJSONArray("artworkSlots")
                val defaultsMap = defaultArtworkSlots().associateBy { it.slotKey }.toMutableMap()
                if (aArr != null) {
                    for (i in 0 until aArr.length()) {
                        val a = aArr.getJSONObject(i)
                        val key = a.optString("slotKey")
                        if (key.isNotBlank()) {
                            defaultsMap[key] = ArtworkSlotConfig(
                                slotKey = key,
                                label = a.optString("label", defaultsMap[key]?.label ?: key),
                                imageUri = a.optString("imageUri", ""),
                                scaleMode = a.optString("scaleMode", "Crop"),
                                scale = a.optDouble("scale", 1.0).toFloat().coerceIn(0.5f, 2.5f),
                                offsetX = a.optDouble("offsetX", 0.0).toFloat().coerceIn(-1f, 1f),
                                offsetY = a.optDouble("offsetY", 0.0).toFloat().coerceIn(-1f, 1f),
                                opacity = a.optDouble("opacity", 0.85).toFloat().coerceIn(0.05f, 1.0f)
                            )
                        }
                    }
                }

                val nObj = root.optJSONObject("navigation")
                val nav = if (nObj != null) {
                    val orderArr = nObj.optJSONArray("itemOrder")
                    val parsedOrder = buildList {
                        if (orderArr != null) {
                            for (i in 0 until orderArr.length()) add(orderArr.optString(i))
                        }
                    }.ifEmpty { NavigationConfig().itemOrder }.toMutableList()
                    ESSENTIAL_NAV_IDS.forEach { if (it !in parsedOrder) parsedOrder.add(it) }

                    val disArr = nObj.optJSONArray("disabledOptionalItems")
                    val disabled = buildSet {
                        if (disArr != null) {
                            for (i in 0 until disArr.length()) {
                                val id = disArr.optString(i)
                                if (id !in ESSENTIAL_NAV_IDS) add(id)
                            }
                        }
                    }
                    NavigationConfig(
                        sidebarPosition = if (nObj.optString("sidebarPosition") == "Right") "Right" else "Left",
                        sidebarWidthDp = nObj.optInt("sidebarWidthDp", 92).coerceIn(72, 196),
                        iconOnlyMode = nObj.optBoolean("iconOnlyMode", false),
                        itemOrder = parsedOrder,
                        disabledOptionalItems = disabled
                    )
                } else NavigationConfig()

                val eObj = root.optJSONObject("effects")
                val effects = if (eObj != null) {
                    EffectsConfig(
                        neonGlowEnabled = eObj.optBoolean("neonGlowEnabled", false),
                        animatedGridEnabled = eObj.optBoolean("animatedGridEnabled", false),
                        smoothTransitionsEnabled = eObj.optBoolean("smoothTransitionsEnabled", true),
                        animatedWallpaperEnabled = eObj.optBoolean("animatedWallpaperEnabled", true),
                        glassBlurStrength = eObj.optDouble("glassBlurStrength", 0.45).toFloat().coerceIn(0f, 1f),
                        characterSide = eObj.optString("characterSide", "Right"),
                        characterScale = eObj.optDouble("characterScale", 1.0).toFloat().coerceIn(0.5f, 1.8f),
                        characterOffsetX = eObj.optDouble("characterOffsetX", 0.0).toFloat().coerceIn(-1f, 1f),
                        characterOffsetY = eObj.optDouble("characterOffsetY", 0.0).toFloat().coerceIn(-1f, 1f)
                    )
                } else EffectsConfig()

                GuiStudioConfig(
                    profileName = root.optString("profileName", "Azure Twilight").replace("DRAEVX Violet Core", "Azure Twilight"),
                    theme = theme,
                    widgets = widgets,
                    artworkSlots = defaultsMap.values.toList(),
                    navigation = nav,
                    effects = effects
                )
            }.getOrElse { GuiStudioConfig() }
        }

        private fun sanitizeHex(raw: String?, fallback: String): String {
            if (raw.isNullOrBlank()) return fallback
            val clean = raw.trim()
            return if (Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$").matches(clean)) clean else fallback
        }
    }
}

// =========================================================================
// TOUCH CONTROL EDITOR MODELS & 5 PRESETS
// =========================================================================

data class TouchButtonConfig(
    val id: String,
    val label: String,
    val keyBinding: String,
    val xFraction: Float,
    val yFraction: Float,
    val widthDp: Int = 56,
    val heightDp: Int = 56,
    val opacity: Float = 0.72f,
    val shape: String = "Rounded"
)

object TouchControlPresets {
    fun buttonsForPreset(preset: String): List<TouchButtonConfig> = when (preset) {
        "Minimal" -> listOf(
            TouchButtonConfig("b_w", "W", "KEY_W", 0.12f, 0.56f),
            TouchButtonConfig("b_a", "A", "KEY_A", 0.05f, 0.72f),
            TouchButtonConfig("b_s", "S", "KEY_S", 0.12f, 0.72f),
            TouchButtonConfig("b_d", "D", "KEY_D", 0.19f, 0.72f),
            TouchButtonConfig("b_jump", "JMP", "KEY_SPACE", 0.86f, 0.68f, 68, 68, shape = "Circle"),
            TouchButtonConfig("b_atk", "ATK", "MOUSE_LEFT", 0.76f, 0.56f, 60, 60, shape = "Circle"),
            TouchButtonConfig("b_use", "USE", "MOUSE_RIGHT", 0.86f, 0.48f, 60, 60, shape = "Circle")
        )
        "Compact" -> listOf(
            TouchButtonConfig("b_w", "W", "KEY_W", 0.10f, 0.54f, 48, 48),
            TouchButtonConfig("b_a", "A", "KEY_A", 0.04f, 0.70f, 48, 48),
            TouchButtonConfig("b_s", "S", "KEY_S", 0.10f, 0.70f, 48, 48),
            TouchButtonConfig("b_d", "D", "KEY_D", 0.16f, 0.70f, 48, 48),
            TouchButtonConfig("b_snk", "SNK", "KEY_LSHIFT", 0.16f, 0.54f, 48, 48),
            TouchButtonConfig("b_inv", "INV", "KEY_E", 0.72f, 0.74f, 48, 48),
            TouchButtonConfig("b_jump", "JMP", "KEY_SPACE", 0.88f, 0.70f, 58, 58, shape = "Circle"),
            TouchButtonConfig("b_atk", "PRI", "MOUSE_LEFT", 0.78f, 0.55f, 54, 54, shape = "Circle"),
            TouchButtonConfig("b_use", "SEC", "MOUSE_RIGHT", 0.88f, 0.50f, 54, 54, shape = "Circle")
        )
        "PvP" -> listOf(
            TouchButtonConfig("b_esc", "ESC", "KEY_ESC", 0.03f, 0.08f, 48, 40),
            TouchButtonConfig("b_f5", "F5", "KEY_F5", 0.10f, 0.08f, 46, 40),
            TouchButtonConfig("b_tab", "TAB", "KEY_TAB", 0.17f, 0.08f, 50, 40),
            TouchButtonConfig("b_w", "▲", "KEY_W", 0.12f, 0.48f, 58, 58),
            TouchButtonConfig("b_a", "◀", "KEY_A", 0.05f, 0.66f, 58, 58),
            TouchButtonConfig("b_s", "▼", "KEY_S", 0.12f, 0.66f, 58, 58),
            TouchButtonConfig("b_d", "▶", "KEY_D", 0.19f, 0.66f, 58, 58),
            TouchButtonConfig("b_spr", "SPR", "KEY_LCTRL", 0.19f, 0.48f, 54, 54, shape = "Circle"),
            TouchButtonConfig("b_snk", "SNK", "KEY_LSHIFT", 0.05f, 0.48f, 54, 54),
            TouchButtonConfig("b_atk", "HIT", "MOUSE_LEFT", 0.74f, 0.46f, 72, 72, shape = "Circle"),
            TouchButtonConfig("b_blk", "USE", "MOUSE_RIGHT", 0.87f, 0.42f, 66, 66, shape = "Circle"),
            TouchButtonConfig("b_jmp", "JMP", "KEY_SPACE", 0.86f, 0.68f, 70, 70, shape = "Circle"),
            TouchButtonConfig("b_off", "OFF", "KEY_F", 0.74f, 0.72f, 54, 50),
            TouchButtonConfig("b_drop", "Q", "KEY_Q", 0.66f, 0.72f, 48, 50)
        )
        "Survival" -> listOf(
            TouchButtonConfig("b_esc", "MENU", "KEY_ESC", 0.04f, 0.10f, 58, 42),
            TouchButtonConfig("b_chat", "CHAT", "KEY_T", 0.80f, 0.10f, 60, 42),
            TouchButtonConfig("b_f3", "F3", "KEY_F3", 0.90f, 0.10f, 48, 42),
            TouchButtonConfig("b_w", "▲", "KEY_W", 0.12f, 0.50f, 56, 56),
            TouchButtonConfig("b_a", "◀", "KEY_A", 0.05f, 0.68f, 56, 56),
            TouchButtonConfig("b_s", "▼", "KEY_S", 0.12f, 0.68f, 56, 56),
            TouchButtonConfig("b_d", "▶", "KEY_D", 0.19f, 0.68f, 56, 56),
            TouchButtonConfig("b_snk", "SNK", "KEY_LSHIFT", 0.12f, 0.84f, 56, 44),
            TouchButtonConfig("b_inv", "BAG", "KEY_E", 0.70f, 0.74f, 56, 50),
            TouchButtonConfig("b_off", "OFF", "KEY_F", 0.78f, 0.74f, 52, 50),
            TouchButtonConfig("b_mine", "MINE", "MOUSE_LEFT", 0.76f, 0.50f, 64, 64, shape = "Circle"),
            TouchButtonConfig("b_use", "USE", "MOUSE_RIGHT", 0.87f, 0.44f, 64, 64, shape = "Circle"),
            TouchButtonConfig("b_jmp", "JMP", "KEY_SPACE", 0.87f, 0.69f, 68, 68, shape = "Circle")
        )
        "Full Keyboard" -> listOf(
            TouchButtonConfig("b_esc", "ESC", "KEY_ESC", 0.04f, 0.10f, 54, 42),
            TouchButtonConfig("b_f3", "F3", "KEY_F3", 0.12f, 0.10f, 48, 42),
            TouchButtonConfig("b_f5", "F5", "KEY_F5", 0.19f, 0.10f, 48, 42),
            TouchButtonConfig("b_tab", "TAB", "KEY_TAB", 0.26f, 0.10f, 54, 42),
            TouchButtonConfig("b_chat", "CHAT", "KEY_T", 0.82f, 0.10f, 62, 42),
            TouchButtonConfig("b_kbd", "KBD", "VIRTUAL_KBD", 0.90f, 0.10f, 56, 42),
            TouchButtonConfig("b_w", "W", "KEY_W", 0.12f, 0.50f),
            TouchButtonConfig("b_a", "A", "KEY_A", 0.05f, 0.68f),
            TouchButtonConfig("b_s", "S", "KEY_S", 0.12f, 0.68f),
            TouchButtonConfig("b_d", "D", "KEY_D", 0.19f, 0.68f),
            TouchButtonConfig("b_shift", "SHF", "KEY_LSHIFT", 0.05f, 0.50f),
            TouchButtonConfig("b_ctrl", "SPR", "KEY_LCTRL", 0.19f, 0.50f),
            TouchButtonConfig("b_q", "Q", "KEY_Q", 0.70f, 0.74f, 48, 48),
            TouchButtonConfig("b_e", "E", "KEY_E", 0.77f, 0.74f, 48, 48),
            TouchButtonConfig("b_jump", "SPC", "KEY_SPACE", 0.88f, 0.68f, 66, 66, shape = "Circle"),
            TouchButtonConfig("b_atk", "LMB", "MOUSE_LEFT", 0.78f, 0.48f, 60, 60, shape = "Circle"),
            TouchButtonConfig("b_use", "RMB", "MOUSE_RIGHT", 0.88f, 0.44f, 60, 60, shape = "Circle")
        )
        else -> listOf( // "Classic" & "Pojav-style"
            TouchButtonConfig("b_esc", "GUI", "KEY_ESC", 0.04f, 0.12f, 56, 44),
            TouchButtonConfig("b_dbg", "F3", "KEY_F3", 0.12f, 0.12f, 48, 44),
            TouchButtonConfig("b_chat", "CHAT", "KEY_T", 0.82f, 0.12f, 62, 44),
            TouchButtonConfig("b_mouse", "MSE", "VIRTUAL_MOUSE", 0.90f, 0.12f, 58, 44),
            TouchButtonConfig("b_w", "▲", "KEY_W", 0.12f, 0.52f, 56, 56),
            TouchButtonConfig("b_a", "◀", "KEY_A", 0.05f, 0.69f, 56, 56),
            TouchButtonConfig("b_s", "▼", "KEY_S", 0.12f, 0.69f, 56, 56),
            TouchButtonConfig("b_d", "▶", "KEY_D", 0.19f, 0.69f, 56, 56),
            TouchButtonConfig("b_snk", "SNK", "KEY_LSHIFT", 0.12f, 0.84f, 56, 42),
            TouchButtonConfig("b_pri", "PRI", "MOUSE_LEFT", 0.76f, 0.52f, 64, 64, shape = "Circle"),
            TouchButtonConfig("b_sec", "SEC", "MOUSE_RIGHT", 0.87f, 0.44f, 64, 64, shape = "Circle"),
            TouchButtonConfig("b_inv", "INV", "KEY_E", 0.75f, 0.74f, 54, 48),
            TouchButtonConfig("b_jmp", "JMP", "KEY_SPACE", 0.87f, 0.69f, 68, 68, shape = "Circle")
        )
    }

    fun toJson(buttons: List<TouchButtonConfig>): String {
        val arr = JSONArray()
        buttons.forEach { b ->
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("label", b.label)
                put("keyBinding", b.keyBinding)
                put("x", b.xFraction.toDouble())
                put("y", b.yFraction.toDouble())
                put("w", b.widthDp)
                put("h", b.heightDp)
                put("opacity", b.opacity.toDouble())
                put("shape", b.shape)
            })
        }
        return arr.toString()
    }

    fun fromJson(raw: String): List<TouchButtonConfig> = runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    TouchButtonConfig(
                        id = o.optString("id", "b_$i"),
                        label = o.optString("label", "BTN"),
                        keyBinding = o.optString("keyBinding", "KEY_SPACE"),
                        xFraction = o.optDouble("x", 0.5).toFloat().coerceIn(0.02f, 0.94f),
                        yFraction = o.optDouble("y", 0.5).toFloat().coerceIn(0.05f, 0.90f),
                        widthDp = o.optInt("w", 56).coerceIn(36, 120),
                        heightDp = o.optInt("h", 56).coerceIn(36, 120),
                        opacity = o.optDouble("opacity", 0.72).toFloat().coerceIn(0.2f, 1.0f),
                        shape = o.optString("shape", "Rounded")
                    )
                )
            }
        }
    }.getOrElse { buttonsForPreset("Pojav-style") }

    fun fromJsonSafe(raw: String?): List<TouchButtonConfig> {
        if (raw.isNullOrBlank()) return buttonsForPreset("Pojav-style")
        return fromJson(raw)
    }
}
