package com.example.draevx.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.draevxDataStore: DataStore<Preferences> by preferencesDataStore(name = "draevx_settings")

data class LauncherSettingsState(
    val onboardingCompleted: Boolean = true,
    val startupAnimationEnabled: Boolean = true,
    val startupThemeKey: String = "anime_girl", // anime_girl, anime_boy, cyber_fantasy, sakura_school, dark_fantasy, custom
    val heroCharacterKey: String = "anime_girl",
    val customStartupWallpaperUri: String = "",
    val reducedMotionEnabled: Boolean = false,
    val wallpaperBlurDp: Float = 0f,
    val wallpaperBrightness: Float = 1.0f,
    val wallpaperOverlayOpacity: Float = 0.48f,
    val selectedRenderer: String = "GL4ES",
    val resolutionScale: Int = 80,
    val vsyncEnabled: Boolean = false,
    val fpsLimit: Int = 60,
    val fullscreenEnabled: Boolean = true,
    val aspectRatio: String = "Auto (16:9 / Native)",
    val graphicsQuality: String = "Fancy",
    val sustainedPerformanceMode: Boolean = false,
    val alternateSurfaceRendering: Boolean = false,
    val mouseCursorSize: Float = 1.0f,
    val mouseSensitivity: Float = 1.0f,
    val scrollSensitivity: Float = 1.0f,
    val virtualMouseAlwaysOn: Boolean = false,
    val maxConcurrentDownloads: Int = 3,
    val verifyShaDownloads: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val pauseAnimationsOnThermal: Boolean = true,
    val pauseAnimationsOnLowBattery: Boolean = true,
    val crashDiagnosticsEnabled: Boolean = true,
    val experimentalZinkVulkan: Boolean = false,
    val selectedInstanceId: String = "minecraft_1_21_4"
)

class LauncherPreferences(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val STARTUP_ANIM = booleanPreferencesKey("startup_anim")
        val STARTUP_THEME = stringPreferencesKey("startup_theme")
        val HERO_CHARACTER = stringPreferencesKey("hero_character")
        val CUSTOM_STARTUP_URI = stringPreferencesKey("custom_startup_uri")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val WALLPAPER_BLUR = floatPreferencesKey("wallpaper_blur")
        val WALLPAPER_BRIGHTNESS = floatPreferencesKey("wallpaper_brightness")
        val WALLPAPER_OVERLAY = floatPreferencesKey("wallpaper_overlay")
        val RENDERER = stringPreferencesKey("renderer")
        val RESOLUTION_SCALE = intPreferencesKey("resolution_scale")
        val VSYNC = booleanPreferencesKey("vsync")
        val FPS_LIMIT = intPreferencesKey("fps_limit")
        val FULLSCREEN = booleanPreferencesKey("fullscreen")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
        val SUSTAINED_PERF = booleanPreferencesKey("sustained_perf")
        val ALT_SURFACE = booleanPreferencesKey("alt_surface")
        val CURSOR_SIZE = floatPreferencesKey("cursor_size")
        val MOUSE_SENS = floatPreferencesKey("mouse_sens")
        val SCROLL_SENS = floatPreferencesKey("scroll_sens")
        val VIRTUAL_MOUSE = booleanPreferencesKey("virtual_mouse")
        val MAX_DOWNLOADS = intPreferencesKey("max_downloads")
        val VERIFY_SHA = booleanPreferencesKey("verify_sha")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val PAUSE_THERMAL = booleanPreferencesKey("pause_thermal")
        val PAUSE_BATTERY = booleanPreferencesKey("pause_battery")
        val CRASH_DIAG = booleanPreferencesKey("crash_diag")
        val EXP_ZINK = booleanPreferencesKey("exp_zink")
        val SELECTED_INSTANCE = stringPreferencesKey("selected_instance")
    }

    private fun readState(prefs: Preferences): LauncherSettingsState = LauncherSettingsState(
        onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: true,
        startupAnimationEnabled = prefs[Keys.STARTUP_ANIM] ?: true,
        startupThemeKey = prefs[Keys.STARTUP_THEME] ?: "anime_girl",
        heroCharacterKey = prefs[Keys.HERO_CHARACTER] ?: "anime_girl",
        customStartupWallpaperUri = prefs[Keys.CUSTOM_STARTUP_URI] ?: "",
        reducedMotionEnabled = prefs[Keys.REDUCED_MOTION] ?: false,
        wallpaperBlurDp = prefs[Keys.WALLPAPER_BLUR] ?: 0f,
        wallpaperBrightness = prefs[Keys.WALLPAPER_BRIGHTNESS] ?: 1.0f,
        wallpaperOverlayOpacity = prefs[Keys.WALLPAPER_OVERLAY] ?: 0.48f,
        selectedRenderer = prefs[Keys.RENDERER] ?: "GL4ES",
        resolutionScale = prefs[Keys.RESOLUTION_SCALE] ?: 80,
        vsyncEnabled = prefs[Keys.VSYNC] ?: false,
        fpsLimit = prefs[Keys.FPS_LIMIT] ?: 60,
        fullscreenEnabled = prefs[Keys.FULLSCREEN] ?: true,
        aspectRatio = prefs[Keys.ASPECT_RATIO] ?: "Auto (16:9 / Native)",
        graphicsQuality = prefs[Keys.GRAPHICS_QUALITY] ?: "Fancy",
        sustainedPerformanceMode = prefs[Keys.SUSTAINED_PERF] ?: false,
        alternateSurfaceRendering = prefs[Keys.ALT_SURFACE] ?: false,
        mouseCursorSize = prefs[Keys.CURSOR_SIZE] ?: 1.0f,
        mouseSensitivity = prefs[Keys.MOUSE_SENS] ?: 1.0f,
        scrollSensitivity = prefs[Keys.SCROLL_SENS] ?: 1.0f,
        virtualMouseAlwaysOn = prefs[Keys.VIRTUAL_MOUSE] ?: false,
        maxConcurrentDownloads = prefs[Keys.MAX_DOWNLOADS] ?: 3,
        verifyShaDownloads = prefs[Keys.VERIFY_SHA] ?: true,
        wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: false,
        pauseAnimationsOnThermal = prefs[Keys.PAUSE_THERMAL] ?: true,
        pauseAnimationsOnLowBattery = prefs[Keys.PAUSE_BATTERY] ?: true,
        crashDiagnosticsEnabled = prefs[Keys.CRASH_DIAG] ?: true,
        experimentalZinkVulkan = prefs[Keys.EXP_ZINK] ?: false,
        selectedInstanceId = prefs[Keys.SELECTED_INSTANCE] ?: "minecraft_1_21_4"
    )

    val settingsFlow: Flow<LauncherSettingsState> = context.draevxDataStore.data.map { readState(it) }

    suspend fun update(transform: (LauncherSettingsState) -> LauncherSettingsState) {
        context.draevxDataStore.edit { prefs ->
            val next = transform(readState(prefs))
            prefs[Keys.ONBOARDING_COMPLETED] = next.onboardingCompleted
            prefs[Keys.STARTUP_ANIM] = next.startupAnimationEnabled
            prefs[Keys.STARTUP_THEME] = next.startupThemeKey
            prefs[Keys.HERO_CHARACTER] = next.heroCharacterKey
            prefs[Keys.CUSTOM_STARTUP_URI] = next.customStartupWallpaperUri
            prefs[Keys.REDUCED_MOTION] = next.reducedMotionEnabled
            prefs[Keys.WALLPAPER_BLUR] = next.wallpaperBlurDp
            prefs[Keys.WALLPAPER_BRIGHTNESS] = next.wallpaperBrightness
            prefs[Keys.WALLPAPER_OVERLAY] = next.wallpaperOverlayOpacity
            prefs[Keys.RENDERER] = next.selectedRenderer
            prefs[Keys.RESOLUTION_SCALE] = next.resolutionScale
            prefs[Keys.VSYNC] = next.vsyncEnabled
            prefs[Keys.FPS_LIMIT] = next.fpsLimit
            prefs[Keys.FULLSCREEN] = next.fullscreenEnabled
            prefs[Keys.ASPECT_RATIO] = next.aspectRatio
            prefs[Keys.GRAPHICS_QUALITY] = next.graphicsQuality
            prefs[Keys.SUSTAINED_PERF] = next.sustainedPerformanceMode
            prefs[Keys.ALT_SURFACE] = next.alternateSurfaceRendering
            prefs[Keys.CURSOR_SIZE] = next.mouseCursorSize
            prefs[Keys.MOUSE_SENS] = next.mouseSensitivity
            prefs[Keys.SCROLL_SENS] = next.scrollSensitivity
            prefs[Keys.VIRTUAL_MOUSE] = next.virtualMouseAlwaysOn
            prefs[Keys.MAX_DOWNLOADS] = next.maxConcurrentDownloads
            prefs[Keys.VERIFY_SHA] = next.verifyShaDownloads
            prefs[Keys.WIFI_ONLY] = next.wifiOnlyDownloads
            prefs[Keys.PAUSE_THERMAL] = next.pauseAnimationsOnThermal
            prefs[Keys.PAUSE_BATTERY] = next.pauseAnimationsOnLowBattery
            prefs[Keys.CRASH_DIAG] = next.crashDiagnosticsEnabled
            prefs[Keys.EXP_ZINK] = next.experimentalZinkVulkan
            prefs[Keys.SELECTED_INSTANCE] = next.selectedInstanceId
        }
    }
}
