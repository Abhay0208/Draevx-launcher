package com.example.draevx.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.core.database.isLocalAccount
import com.example.draevx.engine.models.AnimeHeroCatalog
import com.example.draevx.engine.models.InstanceIconSelection
import com.example.draevx.ui.components.AmbientAnimeParticles
import com.example.draevx.ui.components.DraevxGlassCard
import com.example.draevx.ui.components.InstanceIconAvatar
import com.example.draevx.ui.components.MetricGaugeBar
import com.example.draevx.ui.components.MinecraftBlockEmblem
import com.example.draevx.ui.components.ModLoaderLogo
import com.example.draevx.ui.components.PulsingStatusDot
import com.example.draevx.ui.components.ShimmerSweepOverlay
import com.example.draevx.ui.components.StaggeredEntrance
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.components.draevxPressBounce
import com.example.draevx.ui.components.toIconSelection
import com.example.draevx.ui.theme.LocalDraevxStyle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val guiConfig by vm.activeGuiConfig.collectAsState()
    val settings by vm.settings.collectAsState()
    val instances by vm.instances.collectAsState()
    val telemetry by vm.telemetry.snapshot.collectAsState()
    val storage by vm.storageSummary.collectAsState()
    val downloads by vm.downloadTasks.collectAsState()
    val account by vm.activeAccount.collectAsState()
    val allAccounts by vm.microsoftAccounts.collectAsState()
    val allMods by vm.allInstalledMods.collectAsState()
    val mojangVersions by vm.mojangVersions.collectAsState()
    val installedVersions by vm.installedVersions.collectAsState()
    val latestRelease by vm.latestReleaseId.collectAsState()
    val latestSnapshot by vm.latestSnapshotId.collectAsState()
    val isLoadingManifest by vm.isLoadingManifest.collectAsState()

    val selectedInstance = instances.find { it.id == settings.selectedInstanceId } ?: instances.firstOrNull()
    val activeInstanceMods = remember(allMods, selectedInstance?.id) {
        allMods.count { it.instanceId == selectedInstance?.id && it.enabled }
    }
    val activeDownloads = remember(downloads) {
        downloads.count { it.status == "DOWNLOADING" || it.status == "QUEUED" }
    }
    val customWallpaperUri = guiConfig.artworkSlots.find { it.slotKey == "main_wallpaper" }?.imageUri.orEmpty()
    val useCustomHero = settings.heroCharacterKey == "custom" && customWallpaperUri.isNotBlank()
    var instanceMenuExpanded by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showVersionPicker by remember { mutableStateOf(false) }
    var showCustomImageConfig by remember { mutableStateOf(false) }

    val quickUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            vm.importPhotoFromPicker("main_wallpaper", uri)
        }
    }

    val startupUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            vm.importPhotoFromPicker("startup_screen", uri)
        }
    }

    val lastPlayedText = remember(selectedInstance?.lastPlayedAt) {
        val ts = selectedInstance?.lastPlayedAt ?: 0L
        if (ts <= 0L) "Ready to play" else SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(ts))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(style.cardSpacing)
    ) {
        val motionEnabled = !settings.reducedMotionEnabled && !telemetry.isThermallyThrottled
        val heroAmbientActive = motionEnabled && guiConfig.effects.animatedWallpaperEnabled
        val heroBreathScale = if (heroAmbientActive) {
            val heroTransition = rememberInfiniteTransition(label = "hero_ken_burns")
            val zoom by heroTransition.animateFloat(
                initialValue = 1.0f,
                targetValue = 1.045f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 14000, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "hero_zoom"
            )
            zoom
        } else {
            1.0f
        }

        // =====================================================================
        // HERO SECTION — INTEGRATED ANIME ARTWORK + MINECRAFT JAVA EDITION PLAY
        // =====================================================================
        StaggeredEntrance(
            index = 0,
            enabled = motionEnabled,
            modifier = Modifier.fillMaxWidth()
        ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 290.dp, max = 350.dp)
                .clip(RoundedCornerShape((style.cornerRadius.value + 4f).dp))
                .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape((style.cornerRadius.value + 4f).dp))
                .background(style.cardBase)
                .testTag("home_hero_section")
        ) {
            // Full-bleed integrated anime character illustration with smooth switch crossfade & subtle breathing zoom
            val combinedScale = guiConfig.effects.characterScale.coerceIn(0.95f, 1.35f) * heroBreathScale
            val heroArtModifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = combinedScale,
                    scaleY = combinedScale,
                    translationX = guiConfig.effects.characterOffsetX * 80f,
                    translationY = guiConfig.effects.characterOffsetY * 60f
                )

            AnimatedContent(
                targetState = Pair(settings.heroCharacterKey, if (useCustomHero) customWallpaperUri else ""),
                transitionSpec = {
                    if (settings.reducedMotionEnabled) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (fadeIn(tween(420, easing = FastOutSlowInEasing)) +
                            scaleIn(initialScale = 1.03f, animationSpec = tween(420, easing = FastOutSlowInEasing)))
                            .togetherWith(fadeOut(tween(300, easing = FastOutSlowInEasing)))
                    }
                },
                label = "hero_character_crossfade",
                modifier = Modifier.fillMaxSize()
            ) { (charKey, customUri) ->
                if (charKey == "custom" && customUri.isNotBlank()) {
                    val model: Any = if (customUri.startsWith("/")) File(customUri) else customUri
                    AsyncImage(
                        model = model,
                        contentDescription = "Custom anime hero illustration",
                        contentScale = ContentScale.Crop,
                        modifier = heroArtModifier
                    )
                } else {
                    Image(
                        painter = painterResource(id = AnimeHeroCatalog.drawableForKey(charKey)),
                        contentDescription = "Anime hero character illustration",
                        contentScale = ContentScale.Crop,
                        modifier = heroArtModifier
                    )
                }
            }

            // Editorial horizontal gradient scrim: clean legibility on left, full vivid anime artwork on right
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to style.background.copy(alpha = 0.94f),
                            0.42f to style.background.copy(alpha = 0.78f),
                            0.72f to style.background.copy(alpha = 0.24f),
                            1.0f to style.background.copy(alpha = 0.08f)
                        )
                    )
            )
            // Subtle bottom gradient for character preset pills
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.68f to Color.Transparent,
                            1.0f to style.background.copy(alpha = 0.72f)
                        )
                    )
            )

            // Subtle ambient floating motes inside hero when motion enabled
            if (!settings.reducedMotionEnabled && guiConfig.effects.animatedWallpaperEnabled && !telemetry.isThermallyThrottled) {
                AmbientAnimeParticles(
                    primaryColor = style.primary,
                    secondaryColor = style.secondary,
                    accentColor = style.accent,
                    particleCount = 10
                )
            }

            // Top-right Upload Custom UI Image, Theme & Account Quick Bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { showCustomImageConfig = true }
                        .testTag("hero_upload_image_btn"),
                    color = style.background.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, style.secondary.copy(alpha = 0.40f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = style.secondary, modifier = Modifier.size(18.dp))
                        Text("Custom UI", style = MaterialTheme.typography.labelMedium, color = style.text)
                    }
                }

                Surface(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { vm.navigateTo("anime_gallery") }
                        .testTag("hero_wallpaper_studio_btn"),
                    color = style.background.copy(alpha = 0.68f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = style.primary, modifier = Modifier.size(18.dp))
                        Text("Art Studio", style = MaterialTheme.typography.labelMedium, color = style.text)
                    }
                }

                Surface(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { showAccountDialog = true }
                        .testTag("hero_account_chip"),
                    color = style.background.copy(alpha = 0.76f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (account != null) Color(0xFF34D399).copy(alpha = 0.45f) else style.primary.copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            Icons.Default.AccountCircle,
                            contentDescription = "Player account selector",
                            tint = if (account != null) Color(0xFF34D399) else style.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = when {
                                account == null -> "Local / Sign In"
                                account!!.isLocalAccount -> "${account!!.username} (Local)"
                                else -> account!!.username
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = style.text
                        )
                    }
                }
            }

            // Left Hero Branding, Official Minecraft Java Edition Info, and Play Actions
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(0.62f)
                    .padding(horizontal = 26.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Brand & Official Minecraft Java Edition Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MinecraftBlockEmblem(size = 30.dp)
                    Column {
                        Text(
                            text = "DRAEVX",
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.6.sp),
                            color = style.secondary
                        )
                        Text(
                            text = stringResource(R.string.minecraft_java_edition),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.80f)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Active Instance Selector Title with Custom Instance Icon
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { instanceMenuExpanded = true }
                            .padding(vertical = 4.dp)
                            .testTag("hero_instance_selector"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        InstanceIconAvatar(
                            icon = selectedInstance?.toIconSelection() ?: InstanceIconSelection(),
                            size = 44.dp,
                            cornerRadius = 12.dp
                        )
                        Text(
                            text = selectedInstance?.name ?: "Minecraft 1.21.4",
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            Icons.Default.ArrowDropDown,
                            contentDescription = "Switch Minecraft instance",
                            tint = style.secondary,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = instanceMenuExpanded,
                        onDismissRequest = { instanceMenuExpanded = false }
                    ) {
                        instances.forEach { inst ->
                            DropdownMenuItem(
                                text = {
                                    Text("${inst.name}  •  ${inst.mcVersion} (${inst.loaderType})")
                                },
                                leadingIcon = {
                                    InstanceIconAvatar(
                                        icon = inst.toIconSelection(),
                                        size = 26.dp,
                                        cornerRadius = 7.dp
                                    )
                                },
                                onClick = {
                                    vm.selectInstance(inst.id)
                                    instanceMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Official Version (Clickable Old->Latest Picker), Mod Loader & FPS Boost Badges
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = "MC ${selectedInstance?.mcVersion ?: "1.21.4"} ▾",
                        color = style.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { if (selectedInstance != null) showVersionPicker = true }
                            .testTag("hero_version_picker_pill")
                    )
                    StatusPill(
                        text = selectedInstance?.loaderType ?: "Fabric",
                        color = style.secondary
                    )
                    if (selectedInstance?.fpsBoostEnabled == true) {
                        StatusPill(
                            text = "FPS Boost: ${selectedInstance.fpsBoostProfile}",
                            color = Color(0xFF34D399)
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Primary Launch CTA & Manage Instance Action Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val playInteraction = remember { MutableInteractionSource() }
                    val manageInteraction = remember { MutableInteractionSource() }

                    Button(
                        onClick = { vm.launchSelectedInstance() },
                        interactionSource = playInteraction,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .draevxPressBounce(playInteraction, enabled = motionEnabled, pressedScale = 0.955f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(style.button, style.primary)
                                )
                            )
                            .testTag("launch_play_button")
                    ) {
                        Box(
                            modifier = Modifier.fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            ShimmerSweepOverlay(
                                enabled = motionEnabled,
                                tint = Color.White,
                                modifier = Modifier.matchParentSize()
                            )
                            Row(
                                modifier = Modifier.padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = "Play Minecraft",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = stringResource(R.string.play_minecraft),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { vm.navigateTo("instances") },
                        interactionSource = manageInteraction,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = style.background.copy(alpha = 0.56f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .height(54.dp)
                            .draevxPressBounce(manageInteraction, enabled = motionEnabled)
                            .testTag("manage_instance_button")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.manage_instance),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Bottom-Right Quick Hero Character Switcher Pills
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimeHeroCatalog.PRESETS.forEach { preset ->
                    val isSelected = settings.heroCharacterKey == preset.key
                    val pillInteraction = remember { MutableInteractionSource() }
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) style.primary.copy(alpha = 0.88f) else style.background.copy(alpha = 0.68f),
                        animationSpec = tween(220),
                        label = "hero_pill_bg"
                    )
                    val pillBorder by animateColorAsState(
                        targetValue = if (isSelected) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f),
                        animationSpec = tween(220),
                        label = "hero_pill_border"
                    )
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .draevxPressBounce(pillInteraction, enabled = motionEnabled, pressedScale = 0.94f)
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                interactionSource = pillInteraction,
                                indication = androidx.compose.material3.ripple()
                            ) {
                                if (preset.key == "custom" && customWallpaperUri.isBlank()) {
                                    quickUploadLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                } else {
                                    vm.selectHeroCharacterPreset(preset.key, applyRecommendedTheme = false)
                                }
                            }
                            .testTag("hero_preset_${preset.key}"),
                        color = pillColor,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, pillBorder)
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
        }

        // =====================================================================
        // BALANCED INFORMATION GRID — 3 CLEAN, READABLE CARDS
        // =====================================================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(style.cardSpacing)
        ) {
            // Card 1: Recently Played Instance & Mods Summary
            val card1Interaction = remember { MutableInteractionSource() }
            StaggeredEntrance(
                index = 1,
                enabled = motionEnabled,
                modifier = Modifier.weight(1f)
            ) {
            DraevxGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 176.dp)
                    .draevxPressBounce(card1Interaction, enabled = motionEnabled, pressedScale = 0.975f)
                    .clickable(
                        interactionSource = card1Interaction,
                        indication = androidx.compose.material3.ripple()
                    ) { vm.navigateTo("instances") }
                    .testTag("info_card_instance")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Layers, contentDescription = null, tint = style.primary, modifier = Modifier.size(20.dp))
                        Text("Active Instance", style = MaterialTheme.typography.titleMedium, color = style.text)
                    }
                    StatusPill("${activeInstanceMods} Mods", style.secondary)
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InstanceIconAvatar(
                        icon = selectedInstance?.toIconSelection() ?: InstanceIconSelection(),
                        size = 44.dp,
                        cornerRadius = 12.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedInstance?.name ?: "Minecraft 1.21.4",
                            style = MaterialTheme.typography.titleLarge,
                            color = style.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ModLoaderLogo(
                                loaderType = selectedInstance?.loaderType ?: "Fabric",
                                size = 14.dp
                            )
                            Text(
                                text = "MC ${selectedInstance?.mcVersion ?: "1.21.4"}  •  ${selectedInstance?.loaderType ?: "Fabric"}  •  ${selectedInstance?.ramMb ?: 2048} MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = style.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Last played: $lastPlayedText",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.mutedText
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.navigateTo("modhub") }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Extension, contentDescription = null, tint = style.primary, modifier = Modifier.size(16.dp))
                        Text("Mod Hub", style = MaterialTheme.typography.labelMedium, color = style.primary)
                    }
                }
            }
            }

            // Card 2: Downloads Queue & Available Storage
            val card2Interaction = remember { MutableInteractionSource() }
            StaggeredEntrance(
                index = 2,
                enabled = motionEnabled,
                modifier = Modifier.weight(1f)
            ) {
            DraevxGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 176.dp)
                    .draevxPressBounce(card2Interaction, enabled = motionEnabled, pressedScale = 0.975f)
                    .clickable(
                        interactionSource = card2Interaction,
                        indication = androidx.compose.material3.ripple()
                    ) { vm.navigateTo("downloads") }
                    .testTag("info_card_storage")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = style.secondary, modifier = Modifier.size(20.dp))
                        Text("Storage & Queue", style = MaterialTheme.typography.titleMedium, color = style.text)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PulsingStatusDot(
                            color = if (activeDownloads > 0) style.secondary else Color(0xFF34D399),
                            animated = motionEnabled && activeDownloads > 0,
                            size = 6.dp
                        )
                        StatusPill(
                            text = if (activeDownloads > 0) "$activeDownloads Active" else "Idle",
                            color = if (activeDownloads > 0) style.secondary else Color(0xFF34D399)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                val freeGb = telemetry.freeStorageBytes / (1024f * 1024f * 1024f)
                val totalGb = (telemetry.totalStorageBytes / (1024f * 1024f * 1024f)).coerceAtLeast(1f)
                val usedFraction = 1f - (freeGb / totalGb).coerceIn(0f, 1f)

                MetricGaugeBar(
                    label = "Available Storage",
                    valueText = "${"%.1f".format(freeGb)} GB free",
                    progress = usedFraction,
                    color = style.secondary
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Launcher data: ${"%.1f".format(storage.totalLauncherBytes / (1024f * 1024f))} MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.mutedText
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = style.secondary, modifier = Modifier.size(16.dp))
                        Text("${downloads.size} tasks", style = MaterialTheme.typography.labelMedium, color = style.secondary)
                    }
                }
            }
            }

            // Card 3: Real Device Performance & Hardware Info
            val card3Interaction = remember { MutableInteractionSource() }
            StaggeredEntrance(
                index = 3,
                enabled = motionEnabled,
                modifier = Modifier.weight(1f)
            ) {
            DraevxGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 176.dp)
                    .draevxPressBounce(card3Interaction, enabled = motionEnabled, pressedScale = 0.975f)
                    .clickable(
                        interactionSource = card3Interaction,
                        indication = androidx.compose.material3.ripple()
                    ) { vm.navigateTo("fps_boost") }
                    .testTag("info_card_performance")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = style.accent, modifier = Modifier.size(20.dp))
                        Text("Device Hardware", style = MaterialTheme.typography.titleMedium, color = style.text)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (telemetry.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                            contentDescription = "Battery level",
                            tint = if (telemetry.batteryPercent in 0..20) Color(0xFFFB7185) else Color(0xFF34D399),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "--%",
                            style = MaterialTheme.typography.labelMedium,
                            color = style.text
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                val usedRam = (telemetry.totalRamMb - telemetry.availableRamMb).coerceAtLeast(0L)
                MetricGaugeBar(
                    label = "Device RAM",
                    valueText = "$usedRam / ${telemetry.totalRamMb} MB",
                    progress = usedRam.toFloat() / telemetry.totalRamMb.coerceAtLeast(1L).toFloat(),
                    color = style.primary
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${telemetry.cpuCores} cores • ${telemetry.primaryAbi} • ${telemetry.thermalStatusLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = style.primary, modifier = Modifier.size(16.dp))
                }
            }
            }
        }

        // Unobtrusive independent launcher legal attribution
        Text(
            text = "DRAEVX Launcher for Minecraft: Java Edition — Independent community launcher, not affiliated with Mojang AB or Microsoft.",
            style = MaterialTheme.typography.bodySmall,
            color = style.mutedText.copy(alpha = 0.72f),
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }

    // Direct Old-to-Latest Version Picker from Home Hero
    if (showVersionPicker && selectedInstance != null) {
        MojangVersionPickerDialog(
            versions = mojangVersions,
            latestReleaseId = latestRelease,
            latestSnapshotId = latestSnapshot,
            installedVersionIds = installedVersions.map { it.versionId }.toSet(),
            currentVersionId = selectedInstance.mcVersion,
            isLoading = isLoadingManifest,
            onRefresh = { vm.fetchMojangManifest() },
            onDismiss = { showVersionPicker = false },
            onSelectVersion = { ver ->
                vm.changeInstanceVersion(selectedInstance, ver)
                showVersionPicker = false
            }
        )
    }

    // Quick Local Offline Account & Account Switcher Dialog
    if (showAccountDialog) {
        var localName by remember { mutableStateOf("") }
        var localErr by remember { mutableStateOf<String?>(null) }

        Dialog(
            onDismissRequest = { showAccountDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            DraevxGlassCard(
                modifier = Modifier
                    .fillMaxWidth(0.66f)
                    .testTag("quick_account_dialog"),
                accentBorder = true,
                customAlpha = 0.97f,
                contentPadding = 20.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Player Accounts", style = MaterialTheme.typography.headlineSmall, color = style.text)
                        Text(
                            "Play instantly with a Local Offline Account (no login needed) or use Microsoft OAuth.",
                            style = MaterialTheme.typography.bodySmall,
                            color = style.mutedText
                        )
                    }
                    IconButton(onClick = { showAccountDialog = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close accounts", tint = style.text)
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = localName,
                        onValueChange = { localName = it; localErr = null },
                        label = { Text("Create Local Offline Username") },
                        placeholder = { Text("e.g. Kirito, Steve, Sakura") },
                        singleLine = true,
                        isError = localErr != null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_local_username_input")
                    )
                    Button(
                        onClick = {
                            vm.createLocalAccount(localName) { err ->
                                if (err == null) {
                                    localName = ""
                                    showAccountDialog = false
                                } else {
                                    localErr = err
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("home_create_local_account_btn")
                    ) {
                        Text("Play Local")
                    }
                }
                localErr?.let { err ->
                    Spacer(Modifier.height(4.dp))
                    Text(err, style = MaterialTheme.typography.bodySmall, color = Color(0xFFFB7185))
                }

                if (allAccounts.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text("Saved Profiles", style = MaterialTheme.typography.titleMedium, color = style.secondary)
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        allAccounts.forEach { acct ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (acct.isActive) style.primary.copy(alpha = 0.16f) else style.background.copy(alpha = 0.55f))
                                    .border(1.dp, if (acct.isActive) style.primary else style.subtleStrokeColor, RoundedCornerShape(12.dp))
                                    .clickable {
                                        vm.switchActiveAccount(acct)
                                        showAccountDialog = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(acct.username, style = MaterialTheme.typography.titleMedium, color = style.text)
                                    StatusPill(
                                        if (acct.isLocalAccount) "Local Offline" else "Microsoft",
                                        if (acct.isLocalAccount) Color(0xFF34D399) else style.secondary
                                    )
                                    if (acct.isActive) StatusPill("Active", style.primary)
                                }
                                IconButton(onClick = { vm.signOutAccount(acct) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove account", tint = Color(0xFFFB7185))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            showAccountDialog = false
                            vm.navigateTo("settings")
                        }
                    ) {
                        Text("Microsoft Sign-In (Settings)")
                    }
                    Button(
                        onClick = { showAccountDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }

    // Upload Custom Images & Configure UI Atmosphere Modal
    if (showCustomImageConfig) {
        Dialog(
            onDismissRequest = { showCustomImageConfig = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            DraevxGlassCard(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .testTag("custom_ui_image_dialog"),
                accentBorder = true,
                customAlpha = 0.97f,
                contentPadding = 20.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Custom UI & Image Configurator", style = MaterialTheme.typography.headlineSmall, color = style.text)
                        Text(
                            "Upload your own anime images for the Home screen, Startup & Launch splash, and tune backdrop lighting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = style.mutedText
                        )
                    }
                    IconButton(onClick = { showCustomImageConfig = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close configurator", tint = style.text)
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            quickUploadLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("upload_home_hero_image_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Upload Home Image")
                    }
                    OutlinedButton(
                        onClick = {
                            startupUploadLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("upload_startup_image_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Upload Launch Splash")
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text("Backdrop Blur: ${settings.wallpaperBlurDp.toInt()} dp", style = MaterialTheme.typography.labelLarge, color = style.text)
                Slider(
                    value = settings.wallpaperBlurDp,
                    onValueChange = { v -> vm.updateLauncherSettings { it.copy(wallpaperBlurDp = v) } },
                    valueRange = 0f..20f
                )

                Text("Image Brightness: ${(settings.wallpaperBrightness * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = style.text)
                Slider(
                    value = settings.wallpaperBrightness,
                    onValueChange = { v -> vm.updateLauncherSettings { it.copy(wallpaperBrightness = v) } },
                    valueRange = 0.50f..1.30f
                )

                Text("UI Overlay Dimming: ${(settings.wallpaperOverlayOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = style.text)
                Slider(
                    value = settings.wallpaperOverlayOpacity,
                    onValueChange = { v -> vm.updateLauncherSettings { it.copy(wallpaperOverlayOpacity = v) } },
                    valueRange = 0.18f..0.85f
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            showCustomImageConfig = false
                            vm.navigateTo("gui_studio")
                        }
                    ) {
                        Text("Open Full GUI Studio (All 11 Slots)")
                    }
                    Button(
                        onClick = { showCustomImageConfig = false },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }
}
