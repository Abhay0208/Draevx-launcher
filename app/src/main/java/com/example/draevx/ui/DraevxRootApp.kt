package com.example.draevx.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.engine.minecraft.LaunchPhase
import com.example.draevx.engine.models.GuiStudioConfig
import com.example.draevx.ui.components.MinecraftGameHostScreen
import com.example.draevx.ui.components.AnimeStartupScreen
import com.example.draevx.ui.components.DraevxBackdrop
import com.example.draevx.ui.components.MinecraftBlockEmblem
import com.example.draevx.ui.components.draevxPressBounce
import com.example.draevx.ui.screens.AnimeGalleryScreen
import com.example.draevx.ui.screens.Character3DScreen
import com.example.draevx.ui.screens.CreateInstanceScreen
import com.example.draevx.ui.screens.CustomControlsEditorScreen
import com.example.draevx.ui.screens.DashboardScreen
import com.example.draevx.ui.screens.DownloadsStorageScreen
import com.example.draevx.ui.screens.GameDirectoryScreen
import com.example.draevx.ui.screens.GuiStudioScreen
import com.example.draevx.ui.screens.InstancesScreen
import com.example.draevx.ui.screens.ModHubScreen
import com.example.draevx.ui.screens.PerformanceAndFpsBoostScreen
import com.example.draevx.ui.screens.SettingsScreen
import com.example.draevx.ui.theme.DraevxDynamicTheme
import com.example.draevx.ui.theme.LocalDraevxStyle
import kotlinx.coroutines.delay

private data class NavDestination(
    val id: String,
    val label: String,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector
)

private val ALL_NAV_DESTINATIONS = mapOf(
    "home" to NavDestination("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    "instances" to NavDestination("instances", "Instances", Icons.Filled.Layers, Icons.Outlined.Layers),
    "modhub" to NavDestination("modhub", "Mod Hub", Icons.Filled.Extension, Icons.Outlined.Extension),
    "fps_boost" to NavDestination("fps_boost", "FPS Boost", Icons.Filled.Bolt, Icons.Outlined.Bolt),
    "gui_studio" to NavDestination("gui_studio", "GUI Studio", Icons.Filled.Brush, Icons.Outlined.Brush),
    "anime_gallery" to NavDestination("anime_gallery", "Art Studio", Icons.Filled.Collections, Icons.Outlined.Collections),
    "characters_3d" to NavDestination("characters_3d", "3D Studio", Icons.Filled.ViewInAr, Icons.Outlined.ViewInAr),
    "downloads" to NavDestination("downloads", "Downloads", Icons.Filled.Download, Icons.Outlined.Download),
    "settings" to NavDestination("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun DraevxRootApp(vm: DraevxViewModel) {
    val activeGuiConfig by vm.activeGuiConfig.collectAsState()
    val selectedRoute by vm.selectedRoute.collectAsState()
    val settings by vm.settings.collectAsState()
    val advancedConfig by vm.advancedConfig.collectAsState()
    val pendingLaunchConfirm by vm.pendingLaunchConfirmInstance.collectAsState()
    val telemetry by vm.telemetry.snapshot.collectAsState()
    val toastMsg by vm.toastMessage.collectAsState()
    val launchSession by vm.launchEngine.session.collectAsState()
    val allTouchLayouts by vm.touchLayouts.collectAsState()
    val activeTouchLayout by vm.activeTouchLayout.collectAsState()
    val controlsEditorTargetInstanceId by vm.controlsEditorTargetInstanceId.collectAsState()
    val realmsStatus by vm.realmsStatus.collectAsState()
    val isCheckingRealms by vm.isCheckingRealms.collectAsState()
    val instances by vm.instances.collectAsState()
    val allMods by vm.allInstalledMods.collectAsState()
    var showInGameControlsEditor by remember { mutableStateOf(false) }

    // Non-blocking cinematic anime startup screen (plays once per app session if enabled)
    var startupOverlayVisible by rememberSaveable { mutableStateOf(true) }
    var hasSyncedInitialStartupPref by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(settings.startupAnimationEnabled, advancedConfig.skipStartupAnimation) {
        if (!hasSyncedInitialStartupPref) {
            hasSyncedInitialStartupPref = true
            if (!settings.startupAnimationEnabled || advancedConfig.skipStartupAnimation) {
                startupOverlayVisible = false
            }
        }
    }

    // Hardware back returns cleanly from subscreens or back to Home
    BackHandler(enabled = selectedRoute != "home") {
        when (selectedRoute) {
            "create_instance" -> vm.navigateTo("instances")
            "game_directory", "controls_editor" -> vm.closeSubscreen()
            else -> vm.navigateTo("home")
        }
    }

    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(3500)
            vm.clearToast()
        }
    }

    val pauseHeavyEffects = settings.reducedMotionEnabled ||
        advancedConfig.animationIntensity == "Off" ||
        !advancedConfig.dynamicBackgroundsEnabled ||
        (settings.pauseAnimationsOnThermal && telemetry.isThermallyThrottled) ||
        (settings.pauseAnimationsOnLowBattery && telemetry.isBatterySaverOn) ||
        telemetry.lowMemory

    val transitionDurationMs = when {
        settings.reducedMotionEnabled || !activeGuiConfig.effects.smoothTransitionsEnabled || advancedConfig.animationIntensity == "Off" -> 0
        advancedConfig.animationIntensity == "Subtle" -> 140
        advancedConfig.animationIntensity == "Vivid" -> 300
        else -> 220
    }

    DraevxDynamicTheme(guiConfig = activeGuiConfig) {
        val style = LocalDraevxStyle.current
        val navConfig = activeGuiConfig.navigation
        val activeNavItems = navConfig.itemOrder
            .filter { it !in navConfig.disabledOptionalItems || it in GuiStudioConfig.ESSENTIAL_NAV_IDS }
            .mapNotNull { ALL_NAV_DESTINATIONS[it] }

        Box(modifier = Modifier.fillMaxSize()) {
            // Atmospheric full-bleed anime launcher backdrop
            DraevxBackdrop(
                guiConfig = activeGuiConfig,
                settings = settings,
                pauseHeavyEffects = pauseHeavyEffects
            )

            // Landscape Safe Area Root (Display Cutouts + Navigation Bars respected)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                val sidebarSelectedId = when (selectedRoute) {
                    "create_instance", "game_directory" -> "instances"
                    "controls_editor" -> "settings"
                    else -> selectedRoute
                }

                if (navConfig.sidebarPosition == "Left") {
                    DraevxNavigationSidebar(
                        items = activeNavItems,
                        selectedId = sidebarSelectedId,
                        widthDp = navConfig.sidebarWidthDp,
                        iconOnly = navConfig.iconOnlyMode,
                        useOutlinedIcons = style.iconStyle == "Outlined",
                        reducedMotion = pauseHeavyEffects,
                        onSelect = { vm.navigateTo(it) }
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AnimatedContent(
                        targetState = selectedRoute,
                        transitionSpec = {
                            if (transitionDurationMs == 0) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                val enteringSubScreen = targetState == "create_instance"
                                val slideEnter = if (enteringSubScreen) {
                                    slideInHorizontally(tween(transitionDurationMs + 40, easing = FastOutSlowInEasing)) { it / 14 }
                                } else {
                                    slideInVertically(tween(transitionDurationMs + 30, easing = FastOutSlowInEasing)) { it / 28 }
                                }
                                val slideExit = if (initialState == "create_instance") {
                                    slideOutHorizontally(tween(transitionDurationMs, easing = FastOutSlowInEasing)) { it / 16 }
                                } else {
                                    slideOutVertically(tween(transitionDurationMs, easing = FastOutSlowInEasing)) { -it / 36 }
                                }
                                (fadeIn(tween(transitionDurationMs, easing = FastOutSlowInEasing)) +
                                    scaleIn(initialScale = 0.985f, animationSpec = tween(transitionDurationMs + 20, easing = FastOutSlowInEasing)) +
                                    slideEnter)
                                    .togetherWith(
                                        fadeOut(tween((transitionDurationMs * 0.72f).toInt(), easing = FastOutSlowInEasing)) +
                                            scaleOut(targetScale = 0.99f, animationSpec = tween(transitionDurationMs)) +
                                            slideExit
                                    )
                            }
                        },
                        label = "draevx_screen_transition"
                    ) { route ->
                        when (route) {
                            "home" -> DashboardScreen(vm)
                            "instances" -> InstancesScreen(vm)
                            "create_instance" -> CreateInstanceScreen(
                                vm = vm,
                                onBack = { vm.navigateTo("instances") }
                            )
                            "game_directory" -> GameDirectoryScreen(
                                vm = vm,
                                onBack = { vm.closeSubscreen() }
                            )
                            "controls_editor" -> CustomControlsEditorScreen(
                                vm = vm,
                                targetInstanceId = controlsEditorTargetInstanceId,
                                onClose = { vm.closeSubscreen() }
                            )
                            "modhub" -> ModHubScreen(vm)
                            "fps_boost" -> PerformanceAndFpsBoostScreen(vm)
                            "gui_studio" -> GuiStudioScreen(vm, onReplayStartup = { startupOverlayVisible = true })
                            "anime_gallery" -> AnimeGalleryScreen(vm)
                            "characters_3d" -> Character3DScreen(vm)
                            "downloads" -> DownloadsStorageScreen(vm)
                            "settings" -> SettingsScreen(vm, onReplayStartup = { startupOverlayVisible = true })
                            else -> DashboardScreen(vm)
                        }
                    }
                }

                if (navConfig.sidebarPosition == "Right") {
                    DraevxNavigationSidebar(
                        items = activeNavItems,
                        selectedId = sidebarSelectedId,
                        widthDp = navConfig.sidebarWidthDp,
                        iconOnly = navConfig.iconOnlyMode,
                        useOutlinedIcons = style.iconStyle == "Outlined",
                        reducedMotion = pauseHeavyEffects,
                        onSelect = { vm.navigateTo(it) }
                    )
                }
            }

            // Spring-animated Toast Notification Banner
            var lastToastText by remember { mutableStateOf("") }
            if (toastMsg != null) {
                lastToastText = toastMsg!!
            }
            AnimatedVisibility(
                visible = toastMsg != null,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium)
                ) { it + 48 } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it + 48 } + fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(18.dp)
            ) {
                Snackbar(
                    containerColor = style.cardBase,
                    contentColor = style.text,
                    action = {
                        TextButton(onClick = { vm.clearToast() }) { Text("OK", color = style.secondary) }
                    }
                ) {
                    Text(lastToastText)
                }
            }

            // Full-Screen Authentic Minecraft Loading Experience, Native SurfaceView Host & Crash Viewer
            AnimatedVisibility(
                visible = launchSession.phase != LaunchPhase.IDLE,
                enter = fadeIn(tween(if (settings.reducedMotionEnabled) 80 else 260, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(if (settings.reducedMotionEnabled) 80 else 200, easing = FastOutSlowInEasing))
            ) {
                val activeInst = instances.find { it.id == launchSession.instanceId }
                    ?: instances.find { it.id == settings.selectedInstanceId }
                    ?: instances.firstOrNull()
                val assignedLayoutId = activeInst?.id?.let { advancedConfig.instanceControlProfileMap[it] }
                val effectiveTouchLayout = allTouchLayouts.find { it.id == assignedLayoutId }
                    ?: activeTouchLayout
                    ?: allTouchLayouts.firstOrNull()
                Box(modifier = Modifier.fillMaxSize()) {
                    MinecraftGameHostScreen(
                        session = launchSession,
                        activeInstance = activeInst,
                        settings = settings,
                        advancedConfig = advancedConfig,
                        guiConfig = activeGuiConfig,
                        activeTouchLayout = effectiveTouchLayout,
                        inputBridge = vm.launchEngine.inputBridge,
                        realmsStatus = realmsStatus,
                        isCheckingRealms = isCheckingRealms,
                        onToggleLoadingTheme = { useDraevx ->
                            vm.updateAdvancedConfig { it.copy(useDraevxLoadingScreen = useDraevx) }
                        },
                        onCheckRealms = { vm.checkRealmsAvailability() },
                        onRetryLaunch = { vm.launchSelectedInstance(skipConfirm = true) },
                        onForceStopRunningGame = {
                            showInGameControlsEditor = false
                            vm.launchEngine.stopRunningGameProcess()
                        },
                        onOpenJavaSettings = { vm.navigateTo("settings") },
                        onOpenControlsEditor = { showInGameControlsEditor = true },
                        onDismiss = {
                            showInGameControlsEditor = false
                            vm.launchEngine.dismissSession()
                        }
                    )
                    // In-Game Custom Controls Editor overlay (edits live without killing Minecraft)
                    if (showInGameControlsEditor) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(style.background.copy(alpha = 0.96f))
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            CustomControlsEditorScreen(
                                vm = vm,
                                targetInstanceId = activeInst?.id,
                                onClose = { showInGameControlsEditor = false }
                            )
                        }
                    }
                }
            }

            // Cinematic Anime Startup Experience (Non-blocking, skippable, remembers theme)
            AnimeStartupScreen(
                visible = startupOverlayVisible,
                settings = settings,
                guiConfig = activeGuiConfig,
                onFinished = { startupOverlayVisible = false }
            )

            // Confirm Before Launching Dialog (honors General -> Confirm before launching)
            pendingLaunchConfirm?.let { instToLaunch ->
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { vm.cancelPendingLaunch() },
                    title = { Text("Launch Minecraft?") },
                    text = {
                        Text(
                            "Start '${instToLaunch.name}' (Minecraft ${instToLaunch.mcVersion} • ${instToLaunch.loaderType}) with ${instToLaunch.ramMb} MB RAM and ${instToLaunch.renderer} renderer?"
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { vm.confirmPendingLaunch() }) {
                            Text("Launch Now")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { vm.cancelPendingLaunch() }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DraevxNavigationSidebar(
    items: List<NavDestination>,
    selectedId: String,
    widthDp: Int,
    iconOnly: Boolean,
    useOutlinedIcons: Boolean,
    reducedMotion: Boolean,
    onSelect: (String) -> Unit
) {
    val style = LocalDraevxStyle.current
    val effectiveWidth by animateDpAsState(
        targetValue = if (iconOnly) 74.dp else widthDp.coerceIn(88, 196).dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "sidebar_width"
    )

    val logoGlowAlpha = if (!reducedMotion) {
        val logoTransition = rememberInfiniteTransition(label = "sidebar_logo_glow")
        val glow by logoTransition.animateFloat(
            initialValue = 0.28f,
            targetValue = 0.72f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "logo_border_glow"
        )
        glow
    } else {
        0.42f
    }

    Column(
        modifier = Modifier
            .width(effectiveWidth)
            .fillMaxHeight()
            .background(style.background.copy(alpha = 0.86f))
            .border(0.75.dp, style.subtleStrokeColor)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // DRAEVX Brand Logo + Minecraft Voxel Emblem with subtle breathing border glow
        val logoInteraction = remember { MutableInteractionSource() }
        Column(
            modifier = Modifier
                .draevxPressBounce(logoInteraction, enabled = !reducedMotion)
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                    interactionSource = logoInteraction,
                    indication = androidx.compose.material3.ripple()
                ) { onSelect("home") }
                .padding(vertical = 6.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(style.cardBase.copy(alpha = 0.90f))
                    .border(1.2.dp, style.primary.copy(alpha = logoGlowAlpha), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                MinecraftBlockEmblem(size = 26.dp)
            }
            if (!iconOnly) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "DRAEVX",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                        fontSize = 11.sp
                    ),
                    color = style.text
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items(items, key = { it.id }) { item ->
                val isSelected = item.id == selectedId
                val icon = if (useOutlinedIcons && !isSelected) item.outlinedIcon else item.filledIcon
                val navInteraction = remember { MutableInteractionSource() }

                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) style.primary.copy(alpha = 0.22f) else Color.Transparent,
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    label = "nav_bg"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) style.primary.copy(alpha = 0.58f) else Color.Transparent,
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    label = "nav_border"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (isSelected) style.primary else style.mutedText,
                    animationSpec = tween(200),
                    label = "nav_icon_tint"
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) style.text else style.mutedText,
                    animationSpec = tween(200),
                    label = "nav_text_color"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected && !reducedMotion) 1.13f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "nav_icon_scale"
                )
                val indicatorHeight by animateDpAsState(
                    targetValue = if (isSelected) 24.dp else 0.dp,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "nav_indicator_h"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .draevxPressBounce(navInteraction, enabled = !reducedMotion, pressedScale = 0.94f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgColor)
                        .border(
                            width = 1.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable(
                            interactionSource = navInteraction,
                            indication = androidx.compose.material3.ripple()
                        ) { onSelect(item.id) }
                        .padding(vertical = 8.dp, horizontal = 6.dp)
                        .testTag("nav_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    // Spring-animated active indicator accent bar on left edge
                    if (indicatorHeight > 1.dp) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .width(3.5.dp)
                                .height(indicatorHeight)
                                .clip(RoundedCornerShape(50))
                                .background(style.secondary)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = item.label,
                            tint = iconTint,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer(scaleX = iconScale, scaleY = iconScale)
                        )
                        if (!iconOnly) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
