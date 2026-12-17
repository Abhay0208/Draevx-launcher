package com.example.draevx.ui.components

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.example.draevx.core.database.MinecraftInstanceEntity
import com.example.draevx.core.database.TouchControlLayoutEntity
import com.example.draevx.core.network.MinecraftRealmsStatus
import com.example.draevx.core.preferences.DraevxAdvancedConfig
import com.example.draevx.core.preferences.LauncherSettingsState
import com.example.draevx.engine.controls.CustomControlsCodec
import com.example.draevx.engine.minecraft.AndroidGameInputBridge
import com.example.draevx.engine.minecraft.LaunchPhase
import com.example.draevx.engine.minecraft.LaunchSessionState
import com.example.draevx.engine.models.AnimeHeroCatalog
import com.example.draevx.engine.models.GuiStudioConfig
import com.example.draevx.engine.models.InstanceIconSelection
import com.example.draevx.ui.theme.LocalDraevxStyle
import java.io.File
import kotlin.math.roundToInt

private val MINECRAFT_LOADING_STAGES: List<Pair<String, String>> = listOf(
    "prepare" to "Preparing instance",
    "files" to "Checking game files",
    "java" to "Loading Java runtime",
    "graphics" to "Initializing graphics",
    "assets" to "Loading Minecraft assets",
    "loader" to "Initializing mod loader",
    "start" to "Starting Minecraft client"
)

/**
 * Full-screen Minecraft Game Launch, Authentic Loading Screen, Native SurfaceView Game Host
 * (with Touch Controls Studio overlay, keyboard/mouse/gamepad input bridge), Honest Native Runtime
 * Readiness Report, and Crash Report Viewer.
 *
 * Strictly does NOT simulate or fake the Minecraft Java Edition main menu.
 */
@Composable
fun MinecraftGameHostScreen(
    session: LaunchSessionState,
    activeInstance: MinecraftInstanceEntity?,
    settings: LauncherSettingsState,
    advancedConfig: DraevxAdvancedConfig,
    guiConfig: GuiStudioConfig,
    activeTouchLayout: TouchControlLayoutEntity?,
    inputBridge: AndroidGameInputBridge,
    realmsStatus: MinecraftRealmsStatus?,
    isCheckingRealms: Boolean,
    onToggleLoadingTheme: (Boolean) -> Unit,
    onCheckRealms: () -> Unit,
    onRetryLaunch: () -> Unit,
    onForceStopRunningGame: () -> Unit,
    onOpenJavaSettings: () -> Unit,
    onOpenControlsEditor: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val view = LocalView.current
    var showConsoleDrawer by remember { mutableStateOf(false) }
    var showForceStopConfirm by remember { mutableStateOf(false) }
    var showTouchOverlay by remember { mutableStateOf(advancedConfig.touchControlsEnabled) }

    val isGameRunning = session.phase == LaunchPhase.GAME_RUNNING && session.nativeProcessRunning

    // Immersive fullscreen while the real Minecraft client surface is active
    DisposableEffect(isGameRunning) {
        val window = (context as? Activity)?.window
        if (window != null && isGameRunning) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            val w = (context as? Activity)?.window
            if (w != null) {
                WindowCompat.getInsetsController(w, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Never terminate a running Minecraft process unexpectedly when Back is pressed
    BackHandler(enabled = session.phase != LaunchPhase.IDLE) {
        if (isGameRunning) {
            showForceStopConfirm = true
        } else if (!session.isRunning) {
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (advancedConfig.useDraevxLoadingScreen) style.background else Color(0xFF141519))
            .testTag("minecraft_game_host_screen")
    ) {
        val screenState = when (session.phase) {
            LaunchPhase.GAME_RUNNING -> 1
            LaunchPhase.NATIVE_BRIDGE_REQUIRED, LaunchPhase.ANIME_MINECRAFT_START -> 2
            LaunchPhase.CRASHED, LaunchPhase.FAILED -> 3
            LaunchPhase.EXITED_CLEANLY -> 4
            LaunchPhase.IDLE -> 5
            else -> 0 // 7-stage Loading Screen
        }

        AnimatedContent(
            targetState = screenState,
            transitionSpec = {
                if (settings.reducedMotionEnabled) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    fadeIn(tween(240, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(180, easing = FastOutSlowInEasing))
                }
            },
            label = "mc_host_state",
            modifier = Modifier.fillMaxSize()
        ) { mode ->
            when (mode) {
                0 -> AuthenticMinecraftLoadingView(
                    session = session,
                    activeInstance = activeInstance,
                    settings = settings,
                    advancedConfig = advancedConfig,
                    guiConfig = guiConfig,
                    useDraevxTheme = advancedConfig.useDraevxLoadingScreen,
                    onToggleTheme = onToggleLoadingTheme,
                    onToggleConsole = { showConsoleDrawer = !showConsoleDrawer }
                )

                1 -> NativeMinecraftSurfaceHost(
                    session = session,
                    activeInstance = activeInstance,
                    advancedConfig = advancedConfig,
                    activeTouchLayout = activeTouchLayout,
                    inputBridge = inputBridge,
                    showTouchOverlay = showTouchOverlay,
                    onToggleTouchOverlay = { showTouchOverlay = !showTouchOverlay },
                    onOpenControlsEditor = onOpenControlsEditor,
                    onToggleConsole = { showConsoleDrawer = !showConsoleDrawer },
                    onRequestReturn = { showForceStopConfirm = true }
                )

                2 -> NativeRuntimeReadinessView(
                    session = session,
                    activeInstance = activeInstance,
                    realmsStatus = realmsStatus,
                    isCheckingRealms = isCheckingRealms,
                    onCheckRealms = onCheckRealms,
                    onToggleConsole = { showConsoleDrawer = !showConsoleDrawer },
                    onOpenJavaSettings = { onDismiss(); onOpenJavaSettings() },
                    onRetryLaunch = onRetryLaunch,
                    onDismiss = onDismiss
                )

                3 -> CrashAndErrorReportView(
                    session = session,
                    onToggleConsole = { showConsoleDrawer = !showConsoleDrawer },
                    onOpenSettings = { onDismiss(); onOpenJavaSettings() },
                    onRetryLaunch = onRetryLaunch,
                    onDismiss = onDismiss
                )

                4 -> CleanExitSummaryView(
                    session = session,
                    onToggleConsole = { showConsoleDrawer = !showConsoleDrawer },
                    onRelaunch = onRetryLaunch,
                    onReturnToLauncher = onDismiss
                )

                else -> Unit
            }
        }

        // Toggleable Live Console Drawer (redacted output)
        AnimatedVisibility(
            visible = showConsoleDrawer,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
            ) { it / 2 } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        ) {
            DraevxGlassCard(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .fillMaxHeight(0.48f),
                accentBorder = true,
                customAlpha = 0.96f,
                contentPadding = 14.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Live Minecraft Client Console — ${session.mcVersion} (${session.logs.size} lines)",
                        style = MaterialTheme.typography.titleMedium,
                        color = style.secondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = {
                            copyToClipboard(context, "DRAEVX Launch Logs", session.logs.joinToString("\n"))
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy logs", tint = style.text)
                        }
                        IconButton(onClick = { showConsoleDrawer = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Hide console", tint = style.text)
                        }
                    }
                }
                if (session.commandPreview.isNotBlank()) {
                    Text(
                        text = "CMD: ${session.commandPreview}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = style.mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF070B14))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(session.logs.takeLast(200)) { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            ),
                            color = when {
                                line.contains("[ERROR]") || line.contains("[CRASH]") -> Color(0xFFFB7185)
                                line.contains("[WARN]") -> Color(0xFFFBBF24)
                                line.contains("[OK]") -> Color(0xFF34D399)
                                else -> Color(0xFFE2E8F0)
                            }
                        )
                    }
                }
            }
        }

        // Safe Exit Guard when native Minecraft JVM is actively running
        if (showForceStopConfirm) {
            AlertDialog(
                onDismissRequest = { showForceStopConfirm = false },
                title = { Text("Minecraft Is Still Running") },
                text = {
                    Text(
                        "To protect your worlds, please use Minecraft's own 'Save and Quit to Title' menu first. Only force stop if the game is unresponsive."
                    )
                },
                confirmButton = {
                    TextButton(onClick = { showForceStopConfirm = false }) {
                        Text("Keep Playing")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showForceStopConfirm = false
                            onForceStopRunningGame()
                        }
                    ) {
                        Text("Force Stop Client", color = Color(0xFFEF4444))
                    }
                }
            )
        }
    }
}

// =============================================================================
// A. AUTHENTIC MINECRAFT-STYLE LOADING EXPERIENCE (WITH OPTIONAL DRAEVX THEME)
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthenticMinecraftLoadingView(
    session: LaunchSessionState,
    activeInstance: MinecraftInstanceEntity?,
    settings: LauncherSettingsState,
    advancedConfig: DraevxAdvancedConfig,
    guiConfig: GuiStudioConfig,
    useDraevxTheme: Boolean,
    onToggleTheme: (Boolean) -> Unit,
    onToggleConsole: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val mojangCrimson = Color(0xFFEF323D)
    val accent = if (useDraevxTheme) style.primary else mojangCrimson

    Box(modifier = Modifier.fillMaxSize()) {
        if (useDraevxTheme) {
            val customPath = settings.customStartupWallpaperUri.ifBlank {
                guiConfig.artworkSlots.find { it.slotKey == "startup_screen" }?.imageUri.orEmpty()
            }
            if ((settings.startupThemeKey == "custom" || settings.heroCharacterKey == "custom") && customPath.isNotBlank()) {
                val model: Any = if (customPath.startsWith("/")) File(customPath) else customPath
                AsyncImage(
                    model = model,
                    contentDescription = "DRAEVX loading artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = AnimeHeroCatalog.drawableForKey(settings.heroCharacterKey)),
                    contentDescription = "DRAEVX loading artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                style.background.copy(alpha = 0.65f),
                                style.background.copy(alpha = 0.88f)
                            )
                        )
                    )
            )
        } else {
            // Authentic Official Mojang-inspired crisp crimson-bar & matte charcoal loading canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF1A1216), Color(0xFF121318), Color(0xFF0E1015))
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(mojangCrimson)
                    .align(Alignment.TopCenter)
            )
        }

        // Top Bar: Style Switch + Live Console
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InstanceIconAvatar(
                    icon = activeInstance?.toIconSelection() ?: InstanceIconSelection(),
                    size = 38.dp,
                    cornerRadius = 10.dp
                )
                Column {
                    Text(
                        text = session.instanceName.ifBlank { activeInstance?.name ?: "Minecraft" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Minecraft ${session.mcVersion}  •  ${session.loaderType}  •  ${session.playerName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = !useDraevxTheme,
                    onClick = { onToggleTheme(false) },
                    label = { Text("Minecraft Style", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("loading_style_minecraft")
                )
                FilterChip(
                    selected = useDraevxTheme,
                    onClick = { onToggleTheme(true) },
                    label = { Text("DRAEVX Theme", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("loading_style_draevx")
                )
                OutlinedButton(
                    onClick = onToggleConsole,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier.testTag("toggle_launch_console_btn")
                ) {
                    Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("Console", color = Color.White)
                }
            }
        }

        // Center Loading Core
        Surface(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.76f)
                .testTag("minecraft_loading_card"),
            color = if (useDraevxTheme) style.cardBase.copy(alpha = 0.88f) else Color(0xFF1B1C22).copy(alpha = 0.96f),
            shape = RoundedCornerShape(if (useDraevxTheme) 20.dp else 10.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Authentic Minecraft Typographic Wordmark + Voxel Emblem
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MinecraftBlockEmblem(size = 44.dp)
                    Column {
                        Text(
                            text = "MINECRAFT",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 4.sp,
                                fontSize = 32.sp
                            ),
                            color = Color.White
                        )
                        Text(
                            text = "JAVA EDITION  •  ${session.mcVersion} (${session.loaderType})",
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                            color = if (useDraevxTheme) style.secondary else Color(0xFFE2E8F0)
                        )
                    }
                }

                // Current Real Stage Title & Detail (Never invented percentages)
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stageTitleForPhase(session.phase),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        if (!session.progressIndeterminate) {
                            Text(
                                text = "${(session.progress.coerceIn(0f, 1f) * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        } else {
                            Text(
                                text = "Working…",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }

                    if (session.progressIndeterminate) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = accent,
                            trackColor = Color.White.copy(alpha = 0.14f)
                        )
                    } else {
                        val animatedProgress by animateFloatAsState(
                            targetValue = session.progress.coerceIn(0f, 1f),
                            animationSpec = tween(240),
                            label = "real_mc_loading_progress"
                        )
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = accent,
                            trackColor = Color.White.copy(alpha = 0.14f)
                        )
                    }

                    Text(
                        text = session.progressDetail.ifBlank { session.statusBanner },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 7 Real Pipeline Stages Checklist
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MINECRAFT_LOADING_STAGES.forEach { (key, label) ->
                        val st = session.stageStatuses[key] ?: "PENDING"
                        val tint = when (st) {
                            "DONE" -> Color(0xFF34D399)
                            "ACTIVE" -> accent
                            "WARNING" -> Color(0xFFFBBF24)
                            "FAILED" -> Color(0xFFFB7185)
                            else -> Color(0xFF64748B)
                        }
                        Surface(
                            color = tint.copy(alpha = if (st == "PENDING") 0.08f else 0.18f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, tint.copy(alpha = if (st == "PENDING") 0.22f else 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                when (st) {
                                    "DONE" -> Icon(Icons.Default.CheckCircle, null, tint = tint, modifier = Modifier.size(14.dp))
                                    "ACTIVE" -> CircularProgressIndicator(color = tint, strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
                                    "WARNING" -> Icon(Icons.Default.Warning, null, tint = tint, modifier = Modifier.size(14.dp))
                                    "FAILED" -> Icon(Icons.Default.Error, null, tint = tint, modifier = Modifier.size(14.dp))
                                    else -> Box(Modifier.size(8.dp).clip(CircleShape).background(tint))
                                }
                                Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun stageTitleForPhase(phase: LaunchPhase): String = when (phase) {
    LaunchPhase.PREPARING -> "Preparing instance"
    LaunchPhase.DOWNLOADING_VERSION, LaunchPhase.DOWNLOADING_LIBRARIES, LaunchPhase.VERIFYING_FILES -> "Checking game files"
    LaunchPhase.LOADING_JAVA_RUNTIME -> "Loading Java runtime"
    LaunchPhase.INITIALIZING_GRAPHICS -> "Initializing graphics"
    LaunchPhase.LOADING_ASSETS -> "Loading Minecraft assets"
    LaunchPhase.INSTALLING_LOADER -> "Initializing mod loader"
    LaunchPhase.LAUNCHING_GAME -> "Starting Minecraft client"
    else -> "Preparing Minecraft"
}

// =============================================================================
// B. FULLSCREEN NATIVE SURFACE HOST + TOUCH CONTROLS STUDIO + HARDWARE INPUTS
// =============================================================================

@Composable
private fun NativeMinecraftSurfaceHost(
    session: LaunchSessionState,
    activeInstance: MinecraftInstanceEntity?,
    advancedConfig: DraevxAdvancedConfig,
    activeTouchLayout: TouchControlLayoutEntity?,
    inputBridge: AndroidGameInputBridge,
    showTouchOverlay: Boolean,
    onToggleTouchOverlay: () -> Unit,
    onOpenControlsEditor: () -> Unit,
    onToggleConsole: () -> Unit,
    onRequestReturn: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val inputTelemetry by inputBridge.telemetry.collectAsState()
    val controlElements = remember(activeTouchLayout?.id, activeTouchLayout?.buttonsJson, activeTouchLayout?.presetType) {
        CustomControlsCodec.decodeSafe(
            activeTouchLayout?.buttonsJson,
            activeTouchLayout?.presetType ?: "Classic Minecraft"
        )
    }
    val mouseSensitivity = activeTouchLayout?.mouseSensitivity ?: 1.0f
    val resolutionScale = activeInstance?.resolutionScale ?: 80

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("native_minecraft_surface_host")
    ) {
        val fullW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val fullH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // 1. Real Android SurfaceView wired to SurfaceHolder + Physical Keyboard/Mouse/Gamepad events
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                object : SurfaceView(ctx) {
                    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
                        if (inputBridge.handleAndroidKeyEvent(event, advancedConfig)) return true
                        return super.onKeyDown(keyCode, event)
                    }

                    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean {
                        if (inputBridge.handleAndroidKeyEvent(event, advancedConfig)) return true
                        return super.onKeyUp(keyCode, event)
                    }

                    override fun onGenericMotionEvent(event: android.view.MotionEvent): Boolean {
                        if (inputBridge.handleGenericMotionEvent(event, advancedConfig, mouseSensitivity)) return true
                        return super.onGenericMotionEvent(event)
                    }
                }.apply {
                    isFocusable = true
                    isFocusableInTouchMode = true
                    keepScreenOn = true
                    requestFocus()
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            inputBridge.onSurfaceChanged(width, height, resolutionScale)
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            inputBridge.onSurfaceChanged(width, height, resolutionScale)
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            inputBridge.onSurfaceDestroyed()
                        }
                    })
                }
            }
        )

        // 2. Real Multi-Touch Custom Controls Overlay (Simultaneous Joystick + Buttons + Camera Look)
        MinecraftMultiTouchOverlay(
            controls = controlElements,
            inputBridge = inputBridge,
            globalOpacity = advancedConfig.touchGlobalOpacity,
            mouseSensitivity = mouseSensitivity,
            invertMouseY = advancedConfig.invertMouseY,
            controlsVisible = showTouchOverlay && advancedConfig.touchControlsEnabled,
            onRequestSoftKeyboard = { toggleSoftKeyboard(context) },
            modifier = Modifier.fillMaxSize()
        )

        // 3. Virtual Mouse Cursor Reticle (when enabled via Touch Controls or HUD)
        if (inputTelemetry.virtualMouseActive) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (inputTelemetry.virtualMouseX * fullW).roundToInt(),
                            (inputTelemetry.virtualMouseY * fullH).roundToInt()
                        )
                    }
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.85f))
                    .border(2.dp, style.primary, CircleShape)
            )
        }

        // 4. Compact Non-Intrusive Top HUD Pill (Touch Toggle + Customize Controls + Mouse + Keyboard + Console + Safe Return)
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp),
            color = Color(0xFF0B1120).copy(alpha = 0.72f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "MC ${session.mcVersion} • ${inputTelemetry.scaledWidthPx}×${inputTelemetry.scaledHeightPx}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE2E8F0)
                )
                IconButton(
                    onClick = onToggleTouchOverlay,
                    modifier = Modifier.size(36.dp).testTag("ingame_toggle_touch_btn")
                ) {
                    Icon(
                        Icons.Default.TouchApp,
                        contentDescription = "Toggle touch controls",
                        tint = if (showTouchOverlay) style.secondary else Color(0xFF94A3B8),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onOpenControlsEditor,
                    modifier = Modifier.size(36.dp).testTag("ingame_customize_controls_btn")
                ) {
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = "Customize Controls",
                        tint = style.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = { inputBridge.toggleVirtualMouse() }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.Mouse,
                        contentDescription = "Toggle virtual mouse",
                        tint = if (inputTelemetry.virtualMouseActive) style.secondary else Color(0xFF94A3B8),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = { toggleSoftKeyboard(context) }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.Keyboard,
                        contentDescription = "Toggle virtual keyboard",
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (inputTelemetry.connectedGamepads > 0) {
                    Icon(Icons.Default.Gamepad, contentDescription = "Gamepad connected", tint = Color(0xFF34D399), modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onToggleConsole, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Terminal, contentDescription = "Console", tint = Color(0xFFE2E8F0), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRequestReturn, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.ExitToApp, contentDescription = "Return to launcher", tint = Color(0xFFFB7185), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

// =============================================================================
// C. HONEST NATIVE RUNTIME READINESS VIEW (NO FAKE MINECRAFT MENU!)
// =============================================================================

@Composable
private fun NativeRuntimeReadinessView(
    session: LaunchSessionState,
    activeInstance: MinecraftInstanceEntity?,
    realmsStatus: MinecraftRealmsStatus?,
    isCheckingRealms: Boolean,
    onCheckRealms: () -> Unit,
    onToggleConsole: () -> Unit,
    onOpenJavaSettings: () -> Unit,
    onRetryLaunch: () -> Unit,
    onDismiss: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val readiness = session.nativeReadiness

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF101522), Color(0xFF0A0E17)))
            )
            .padding(20.dp)
            .testTag("native_runtime_readiness_view"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InstanceIconAvatar(
                    icon = activeInstance?.toIconSelection() ?: InstanceIconSelection(),
                    size = 44.dp,
                    cornerRadius = 12.dp
                )
                Column {
                    Text(
                        text = "${session.instanceName} — Native Android Runtime Required",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Minecraft ${session.mcVersion} (${session.loaderType}) • Official Mojang files verified on disk",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.secondary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onToggleConsole) {
                    Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Console (${session.logs.size})")
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                    modifier = Modifier.testTag("return_to_draevx_btn")
                ) {
                    Text("Back to DRAEVX")
                }
            }
        }

        // Two-Column Honest Breakdown: Left = Verified Official Game Files, Right = Required Native ABI Runtime Stack
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // LEFT: Verified Official Minecraft Package Summary
            DraevxGlassCard(
                modifier = Modifier.weight(0.48f).fillMaxHeight(),
                accentBorder = true,
                customAlpha = 0.88f,
                contentPadding = 16.dp
            ) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Verified, null, tint = Color(0xFF34D399))
                            Text("Verified Official Game Installation", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "DRAEVX does not simulate Minecraft with a fake menu. All official Mojang files below are verified and ready for the real client:",
                            style = MaterialTheme.typography.bodySmall,
                            color = style.mutedText
                        )
                    }
                    item { OptionSummaryRow("Client JAR (SHA-1 OK)", "${session.mcVersion}.jar (${"%.2f".format(session.verifiedJarSizeMb)} MB)") }
                    item { OptionSummaryRow("Mojang Libraries", "${session.verifiedLibraryCount} official JARs verified") }
                    item {
                        OptionSummaryRow(
                            "Minecraft Assets",
                            if (session.totalAssetCount > 0) "${session.verifiedAssetCount} / ${session.totalAssetCount} objects" else "Index verified"
                        )
                    }
                    item { OptionSummaryRow("Mod Loader & Entry", "${session.loaderType} → ${session.resolvedMainClass.substringAfterLast('.')}") }
                    item { OptionSummaryRow("Player Profile", "${session.playerName} (${if (session.isLocalAccount) "Local Offline" else "Microsoft OAuth"})") }
                    item { OptionSummaryRow("Preserved Worlds", "${session.worldNames.size} world(s) in saves/") }
                    item { OptionSummaryRow("Java / Renderer", "${session.javaRuntimeSummary.ifBlank { "OpenJDK" }} • ${activeInstance?.renderer ?: "GL4ES"}") }

                    // Real Minecraft Realms Availability Check (never simulated)
                    item {
                        Surface(
                            color = style.background.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, style.subtleStrokeColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Public, null, tint = style.secondary, modifier = Modifier.size(16.dp))
                                        Text("Minecraft Realms Status", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    }
                                    TextButton(onClick = onCheckRealms, enabled = !isCheckingRealms) {
                                        Text(if (isCheckingRealms) "Checking…" else "Check Realms")
                                    }
                                }
                                if (realmsStatus != null) {
                                    Text(
                                        realmsStatus.statusLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (realmsStatus.available) Color(0xFF34D399) else Color(0xFFFBBF24)
                                    )
                                    Text(realmsStatus.detailMessage, style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                                } else {
                                    Text(
                                        if (session.isLocalAccount) {
                                            "Local Offline accounts cannot access Realms. Sign in with Microsoft in Settings → Accounts."
                                        } else {
                                            "Tap 'Check Realms' to verify real Mojang Realms compatibility over HTTPS."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = style.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // RIGHT: Honest Native Android Runtime Stack Checklist
            DraevxGlassCard(
                modifier = Modifier.weight(0.52f).fillMaxHeight(),
                accentBorder = true,
                customAlpha = 0.88f,
                contentPadding = 16.dp
            ) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Warning, null, tint = Color(0xFFFBBF24))
                            Text(
                                "Native Android Runtime Bridge (${readiness?.primaryAbi ?: Build.SUPPORTED_ABIS.firstOrNull()})",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "To render the authentic Minecraft: Java Edition OpenGL/Vulkan window and native main menu on Android, the compiled native ABI libraries below must be present:",
                            style = MaterialTheme.typography.bodySmall,
                            color = style.mutedText
                        )
                    }

                    val checks = listOfNotNull(
                        readiness?.javaCheck,
                        readiness?.lwjglBridgeCheck,
                        readiness?.rendererLibCheck,
                        readiness?.storageCheck
                    )
                    items(checks, key = { it.id }) { check ->
                        val col = if (check.ready) Color(0xFF34D399) else Color(0xFFFBBF24)
                        Surface(
                            color = col.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, col.copy(alpha = 0.42f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(check.title, style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    StatusPill(if (check.ready) "READY" else "REQUIRED", col)
                                }
                                Text(check.detail, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenJavaSettings,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Settings, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Configure Runtime")
                            }
                            OutlinedButton(
                                onClick = {
                                    copyToClipboard(context, "DRAEVX Redacted Command", session.commandPreview)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Launch Cmd")
                            }
                            Button(
                                onClick = onRetryLaunch,
                                colors = ButtonDefaults.buttonColors(containerColor = style.button)
                            ) {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// D. CRASH REPORT & LAUNCH FAILURE VIEW + CLEAN EXIT SUMMARY VIEW
// =============================================================================

@Composable
private fun CrashAndErrorReportView(
    session: LaunchSessionState,
    onToggleConsole: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryLaunch: () -> Unit,
    onDismiss: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val context = LocalContext.current
    val crash = session.crashAnalysis

    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        DraevxGlassCard(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .fillMaxHeight(0.82f)
                .testTag("minecraft_crash_report_card"),
            accentBorder = true,
            customAlpha = 0.95f,
            contentPadding = 22.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.Error, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(34.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = crash?.title ?: "Minecraft Launch Interrupted",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = crash?.suspectedCause ?: session.statusBanner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFFCDD2)
                    )
                }
                session.exitCode?.let { code ->
                    StatusPill("Exit $code", Color(0xFFFB7185))
                }
            }

            if (crash?.crashFilePath != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Saved Crash Report: ${crash.crashFilePath}",
                    style = MaterialTheme.typography.labelSmall,
                    color = style.secondary
                )
            }

            Spacer(Modifier.height(12.dp))

            val excerpt = crash?.redactedExcerpt?.ifBlank { session.logs.takeLast(35).joinToString("\n") }
                ?: session.logs.takeLast(35).joinToString("\n")
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF070B14))
                    .padding(12.dp)
            ) {
                item {
                    Text(
                        text = excerpt.ifBlank { "No additional console output was captured." },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        ),
                        color = Color(0xFFE2E8F0)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                OutlinedButton(onClick = { copyToClipboard(context, "DRAEVX Crash Report", excerpt) }) {
                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Report")
                }
                OutlinedButton(onClick = onToggleConsole) { Text("Full Console") }
                OutlinedButton(onClick = onOpenSettings) { Text("Settings") }
                OutlinedButton(onClick = onDismiss) { Text("Return to DRAEVX") }
                Button(
                    onClick = onRetryLaunch,
                    colors = ButtonDefaults.buttonColors(containerColor = style.button)
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry Launch")
                }
            }
        }
    }
}

@Composable
private fun CleanExitSummaryView(
    session: LaunchSessionState,
    onToggleConsole: () -> Unit,
    onRelaunch: () -> Unit,
    onReturnToLauncher: () -> Unit
) {
    val style = LocalDraevxStyle.current
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        DraevxGlassCard(
            modifier = Modifier.fillMaxWidth(0.56f),
            accentBorder = true,
            customAlpha = 0.94f,
            contentPadding = 24.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF34D399), modifier = Modifier.size(34.dp))
                Column {
                    Text("Minecraft Exited Cleanly", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text(
                        "${session.instanceName} (MC ${session.mcVersion}) • Session duration: ${session.sessionDurationSec}s",
                        style = MaterialTheme.typography.bodyMedium,
                        color = style.secondary
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Instance activity, last-played timestamp, and saved worlds have been refreshed.",
                style = MaterialTheme.typography.bodySmall,
                color = style.mutedText
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
            ) {
                OutlinedButton(onClick = onToggleConsole) { Text("View Logs") }
                OutlinedButton(onClick = onRelaunch) { Text("Play Again") }
                Button(
                    onClick = onReturnToLauncher,
                    colors = ButtonDefaults.buttonColors(containerColor = style.button)
                ) {
                    Text("Return to DRAEVX")
                }
            }
        }
    }
}

@Composable
private fun OptionSummaryRow(label: String, value: String) {
    val style = LocalDraevxStyle.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(style.background.copy(alpha = 0.50f))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = style.mutedText)
        Text(value, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun toggleSoftKeyboard(context: Context) {
    runCatching {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
        val act = context as? Activity
        val token = act?.currentFocus?.windowToken ?: act?.window?.decorView?.windowToken
        if (token != null) {
            imm.toggleSoftInputFromWindow(token, InputMethodManager.SHOW_FORCED, 0)
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}
