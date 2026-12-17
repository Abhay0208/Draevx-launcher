package com.example.draevx.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.core.network.MojangVersionSummary
import com.example.draevx.engine.models.CreateInstanceRequest
import com.example.draevx.engine.models.CreationStage
import com.example.draevx.engine.models.InstanceCreationState
import com.example.draevx.engine.models.InstanceIconSelection
import com.example.draevx.engine.models.InstanceNameSuggester
import com.example.draevx.engine.models.ModLoaderCatalog
import com.example.draevx.ui.components.DraevxGlassCard
import com.example.draevx.ui.components.InstanceIconAvatar
import com.example.draevx.ui.components.InstanceIconPickerDialog
import com.example.draevx.ui.components.ModLoaderLogo
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.components.draevxPressBounce
import com.example.draevx.ui.theme.LocalDraevxStyle
import com.example.draevx.ui.theme.parseHexColor

@Composable
fun CreateInstanceScreen(
    vm: DraevxViewModel,
    onBack: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val mojangVersions by vm.mojangVersions.collectAsState()
    val latestRelease by vm.latestReleaseId.collectAsState()
    val latestSnapshot by vm.latestSnapshotId.collectAsState()
    val isLoadingManifest by vm.isLoadingManifest.collectAsState()
    val installedVersions by vm.installedVersions.collectAsState()
    val loaderCompatibility by vm.loaderCompatibility.collectAsState()
    val javaRuntimes by vm.javaRuntimes.collectAsState()
    val telemetry by vm.telemetry.snapshot.collectAsState()
    val settings by vm.settings.collectAsState()
    val creationState by vm.instanceCreationState.collectAsState()

    BackHandler(enabled = !creationState.isActive) { onBack() }

    // Form State
    var selectedVersion by remember(latestRelease) { mutableStateOf(latestRelease.ifBlank { "1.21.4" }) }
    var selectedLoader by remember { mutableStateOf("Vanilla") }
    var selectedLoaderVersion by remember { mutableStateOf("Built-in") }
    var instanceName by remember { mutableStateOf(InstanceNameSuggester.suggestDefaultName(selectedVersion, "Vanilla")) }
    var userEditedName by remember { mutableStateOf(false) }
    var selectedIcon by remember { mutableStateOf(InstanceIconSelection()) }

    // Performance State
    var ramMb by remember { mutableFloatStateOf(telemetry.recommendedRamMb.toFloat().coerceIn(1024f, 6144f)) }
    var selectedJavaId by remember { mutableStateOf("jre21_android") }
    var selectedRenderer by remember { mutableStateOf(settings.selectedRenderer.ifBlank { "GL4ES" }) }
    var jvmArgs by remember { mutableStateOf("-XX:+UseG1GC -XX:+UnlockExperimentalVMOptions -XX:G1NewSizePercent=20") }

    // Advanced Expandable State
    var advancedExpanded by remember { mutableStateOf(false) }
    var customGameDir by remember { mutableStateOf("") }
    var customResWidth by remember { mutableStateOf("") }
    var customResHeight by remember { mutableStateOf("") }
    var envVariables by remember { mutableStateOf("") }

    // Modals
    var showIconPicker by remember { mutableStateOf(false) }
    var showVersionPicker by remember { mutableStateOf(false) }

    // Ensure manifest & real loader compatibility are loaded for the chosen version
    LaunchedEffect(Unit) {
        if (mojangVersions.isEmpty()) vm.fetchMojangManifest()
    }

    LaunchedEffect(selectedVersion) {
        vm.refreshLoaderCompatibility(selectedVersion)
        // Auto-select appropriate Java major version
        selectedJavaId = when {
            selectedVersion.startsWith("1.21") || selectedVersion.startsWith("1.20.5") || selectedVersion.startsWith("1.20.6") -> "jre21_android"
            selectedVersion.startsWith("1.18") || selectedVersion.startsWith("1.19") || selectedVersion.startsWith("1.20") -> "jre17_android"
            else -> "jre8_android"
        }
        if (!userEditedName) {
            instanceName = InstanceNameSuggester.suggestDefaultName(selectedVersion, selectedLoader)
        }
    }

    // Keep loader version synchronized with real fetched compatibility data
    LaunchedEffect(loaderCompatibility, selectedLoader) {
        if (selectedLoader == "Vanilla") {
            selectedLoaderVersion = "Built-in"
        } else {
            val comp = loaderCompatibility[selectedLoader]
            if (comp != null && !comp.isLoading) {
                if (comp.isCompatible && comp.versions.isNotEmpty()) {
                    if (selectedLoaderVersion !in comp.versions) {
                        selectedLoaderVersion = comp.versions.first()
                    }
                } else {
                    selectedLoaderVersion = ""
                }
            }
        }
    }

    val currentLoaderComp = loaderCompatibility[selectedLoader]
    val canCreate = instanceName.isNotBlank() &&
        selectedVersion.isNotBlank() &&
        (selectedLoader == "Vanilla" || (currentLoaderComp?.isCompatible == true && selectedLoaderVersion.isNotBlank()))

    val versionSummary = remember(mojangVersions, selectedVersion) {
        mojangVersions.find { it.id == selectedVersion }
    }
    val isSelectedVersionInstalled = remember(installedVersions, selectedVersion) {
        installedVersions.any { it.versionId == selectedVersion && it.verified }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("create_instance_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // =====================================================================
        // TOP IDENTITY HERO HEADER (ICON + LIVE NAME + EDIT/CHOOSE ICON)
        // =====================================================================
        DraevxGlassCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorder = true,
            contentPadding = 16.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(style.background.copy(alpha = 0.6f))
                            .testTag("create_instance_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Instances", tint = style.text)
                    }

                    // Large Clickable Instance Icon with spring pop on change & corner edit badge
                    val iconPopScale = remember { Animatable(1f) }
                    LaunchedEffect(selectedIcon) {
                        if (!settings.reducedMotionEnabled) {
                            iconPopScale.snapTo(0.84f)
                            iconPopScale.animateTo(
                                1f,
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                    }
                    val heroIconInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .graphicsLayer(scaleX = iconPopScale.value, scaleY = iconPopScale.value)
                            .draevxPressBounce(heroIconInteraction, enabled = !settings.reducedMotionEnabled, pressedScale = 0.94f)
                            .clickable(
                                interactionSource = heroIconInteraction,
                                indication = null
                            ) { showIconPicker = true }
                            .testTag("create_instance_hero_icon")
                    ) {
                        InstanceIconAvatar(
                            icon = selectedIcon,
                            size = 80.dp,
                            cornerRadius = 20.dp
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(style.primary)
                                .border(2.dp, style.cardBase, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit icon", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CREATE MINECRAFT INSTANCE",
                            style = MaterialTheme.typography.labelMedium,
                            color = style.secondary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = instanceName.ifBlank { "Untitled Instance" },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = style.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill("MC $selectedVersion", style.primary)
                            StatusPill(
                                if (selectedLoader == "Vanilla") "Vanilla" else "$selectedLoader $selectedLoaderVersion".trim(),
                                style.secondary
                            )
                            StatusPill("${ramMb.toInt()} MB RAM", style.mutedText)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showIconPicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("edit_icon_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Icon")
                    }
                    Button(
                        onClick = { showIconPicker = true },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("choose_icon_button")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Choose Icon")
                    }
                }
            }
        }

        // =====================================================================
        // ORGANIZED 2-COLUMN LANDSCAPE CONFIGURATION BODY
        // =====================================================================
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // -----------------------------------------------------------------
            // LEFT COLUMN: BASIC (NAME, MOJANG VERSION PICKER, MOD LOADER CARDS)
            // -----------------------------------------------------------------
            Column(
                modifier = Modifier
                    .weight(0.56f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // BASIC SECTION CARD
                DraevxGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Basic Identity & Game Version", style = MaterialTheme.typography.titleLarge, color = style.text)
                    Spacer(Modifier.height(12.dp))

                    // Instance Name Input
                    OutlinedTextField(
                        value = instanceName,
                        onValueChange = {
                            instanceName = it
                            userEditedName = true
                        },
                        label = { Text("Instance Name") },
                        placeholder = { Text("e.g., Survival 1.21.4, Fabric Modded, PvP Performance") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("instance_name_input")
                    )

                    Spacer(Modifier.height(8.dp))

                    // Quick Auto-Suggestion Name Chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InstanceNameSuggester.quickSuggestions(selectedVersion, selectedLoader).forEach { suggestion ->
                            FilterChip(
                                selected = instanceName == suggestion,
                                onClick = {
                                    instanceName = suggestion
                                    userEditedName = true
                                },
                                label = { Text(suggestion, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Official Mojang Version Selector Card (Replaces Plain Text Input!)
                    Text("Minecraft Version (Official Mojang Manifest)", style = MaterialTheme.typography.titleMedium, color = style.text)
                    Spacer(Modifier.height(8.dp))

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showVersionPicker = true }
                            .testTag("open_version_picker_card"),
                        color = style.background.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, style.primary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Minecraft $selectedVersion",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = style.text
                                    )
                                    val typeLabel = when (versionSummary?.type) {
                                        "snapshot" -> "Snapshot"
                                        "old_beta", "old_alpha" -> "Classic"
                                        else -> "Release"
                                    }
                                    StatusPill(typeLabel, style.primary)
                                    if (isSelectedVersionInstalled) {
                                        StatusPill("Installed", Color(0xFF34D399))
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (versionSummary != null) {
                                        "Released ${versionSummary.releaseTime.take(10)} • Official Mojang build"
                                    } else if (isLoadingManifest) {
                                        "Fetching official Mojang version manifest…"
                                    } else {
                                        "Tap to browse official releases & snapshots"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = style.mutedText
                                )
                            }

                            Button(
                                onClick = { showVersionPicker = true },
                                colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .testTag("change_version_button")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Select")
                            }
                        }
                    }
                }

                // MOD LOADER SELECTION CARDS
                DraevxGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Mod Loader", style = MaterialTheme.typography.titleLarge, color = style.text)
                            Text(
                                "Live compatibility checked for Minecraft $selectedVersion",
                                style = MaterialTheme.typography.bodySmall,
                                color = style.mutedText
                            )
                        }
                        IconButton(onClick = { vm.refreshLoaderCompatibility(selectedVersion) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh loader compatibility", tint = style.secondary)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModLoaderCatalog.LOADERS.forEach { spec ->
                            val comp = loaderCompatibility[spec.id]
                            val isVanilla = spec.id == "Vanilla"
                            val isChecking = !isVanilla && (comp == null || comp.isLoading)
                            val isCompatible = isVanilla || (comp?.isCompatible == true)
                            val isSelected = selectedLoader == spec.id
                            val accentColor = parseHexColor(spec.accentHex, style.primary)

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .alpha(if (isCompatible || isChecking) 1f else 0.52f)
                                    .clickable(enabled = isCompatible) {
                                        selectedLoader = spec.id
                                        if (!userEditedName) {
                                            instanceName = InstanceNameSuggester.suggestDefaultName(selectedVersion, spec.id)
                                        }
                                        selectedLoaderVersion = if (spec.id == "Vanilla") {
                                            "Built-in"
                                        } else {
                                            comp?.versions?.firstOrNull().orEmpty()
                                        }
                                    }
                                    .testTag("loader_card_${spec.id.lowercase()}"),
                                color = if (isSelected) accentColor.copy(alpha = 0.18f) else style.background.copy(alpha = 0.48f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) accentColor else Color.White.copy(alpha = 0.09f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(accentColor.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ModLoaderLogo(loaderType = spec.id, size = 28.dp)
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = spec.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = style.text
                                            )
                                            StatusPill(
                                                text = when {
                                                    isVanilla -> "Always Compatible"
                                                    isChecking -> "Checking…"
                                                    isCompatible -> comp?.statusText ?: "Compatible"
                                                    else -> "Incompatible"
                                                },
                                                color = when {
                                                    isVanilla || isCompatible -> Color(0xFF34D399)
                                                    isChecking -> style.secondary
                                                    else -> Color(0xFFFB7185)
                                                }
                                            )
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = if (!isCompatible && !isChecking) {
                                                comp?.statusText ?: "No compatible build for MC $selectedVersion"
                                            } else {
                                                spec.description
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = style.mutedText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (isChecking) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = style.secondary
                                        )
                                    } else if (isSelected) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = accentColor)
                                    }
                                }
                            }
                        }
                    }

                    // Compatible Loader Version Selector (shown for Fabric, Forge, NeoForge, Quilt)
                    if (selectedLoader != "Vanilla") {
                        val availableVersions = currentLoaderComp?.versions.orEmpty()
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Compatible $selectedLoader Versions (for MC $selectedVersion)",
                            style = MaterialTheme.typography.labelLarge,
                            color = style.secondary
                        )
                        Spacer(Modifier.height(6.dp))
                        if (availableVersions.isEmpty()) {
                            Text(
                                text = currentLoaderComp?.statusText ?: "No compatible builds found for this Minecraft version.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFB7185)
                            )
                        } else {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                availableVersions.forEachIndexed { idx, ver ->
                                    FilterChip(
                                        selected = selectedLoaderVersion == ver,
                                        onClick = { selectedLoaderVersion = ver },
                                        label = {
                                            Text(if (idx == 0) "$ver (Latest)" else ver)
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = style.primary.copy(alpha = 0.28f),
                                            selectedLabelColor = style.text
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // -----------------------------------------------------------------
            // RIGHT COLUMN: PERFORMANCE & EXPANDABLE ADVANCED SETTINGS
            // -----------------------------------------------------------------
            Column(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // PERFORMANCE CARD
                DraevxGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = style.primary)
                        Text("Performance", style = MaterialTheme.typography.titleLarge, color = style.text)
                    }
                    Spacer(Modifier.height(12.dp))

                    // RAM Allocation
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("RAM Allocation", style = MaterialTheme.typography.titleMedium, color = style.text)
                        Text(
                            "${ramMb.toInt()} MB (Rec: ${telemetry.recommendedRamMb} MB)",
                            style = MaterialTheme.typography.labelLarge,
                            color = style.primary
                        )
                    }
                    Slider(
                        value = ramMb,
                        onValueChange = { ramMb = (it.toInt() / 128 * 128).toFloat().coerceAtLeast(512f) },
                        valueRange = 512f..telemetry.totalRamMb.coerceAtMost(8192L).coerceAtLeast(1024L).toFloat()
                    )

                    Spacer(Modifier.height(8.dp))

                    // Java Runtime Selector
                    Text("Java Runtime", style = MaterialTheme.typography.titleMedium, color = style.text)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        javaRuntimes.forEach { rt ->
                            FilterChip(
                                selected = selectedJavaId == rt.id,
                                onClick = { selectedJavaId = rt.id },
                                label = { Text("Java ${rt.majorVersion}") }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Graphics Renderer Selector
                    Text(
                        "Graphics Renderer (Vulkan: ${if (telemetry.vulkanSupported) "Supported" else "Unavailable"})",
                        style = MaterialTheme.typography.titleMedium,
                        color = style.text
                    )
                    Spacer(Modifier.height(6.dp))
                    val renderers = buildList {
                        add("GL4ES")
                        add("ANGLE")
                        if (telemetry.vulkanSupported || settings.experimentalZinkVulkan) {
                            add("Zink")
                            add("Vulkan")
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        renderers.forEach { r ->
                            FilterChip(
                                selected = selectedRenderer == r,
                                onClick = { selectedRenderer = r },
                                label = { Text(r) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = jvmArgs,
                        onValueChange = { jvmArgs = it },
                        label = { Text("JVM Arguments") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // EXPANDABLE ADVANCED SECTION CARD
                DraevxGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { advancedExpanded = !advancedExpanded }
                            .padding(vertical = 4.dp)
                            .testTag("toggle_advanced_settings"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = style.secondary)
                            Column {
                                Text("Advanced Settings", style = MaterialTheme.typography.titleLarge, color = style.text)
                                Text(
                                    "Game directory, custom resolution & environment variables",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = style.mutedText
                                )
                            }
                        }
                        Icon(
                            imageVector = if (advancedExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Expand advanced settings",
                            tint = style.secondary
                        )
                    }

                    AnimatedVisibility(visible = advancedExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = customGameDir,
                                onValueChange = { customGameDir = it },
                                label = { Text("Custom Game Directory (Optional)") },
                                placeholder = { Text("Leave blank for isolated instances/<id>") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text("Custom Window Resolution", style = MaterialTheme.typography.labelLarge, color = style.text)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Triple("Auto", "", ""),
                                    Triple("1280×720", "1280", "720"),
                                    Triple("1600×900", "1600", "900"),
                                    Triple("1920×1080", "1920", "1080")
                                ).forEach { (lbl, w, h) ->
                                    FilterChip(
                                        selected = customResWidth == w && customResHeight == h,
                                        onClick = { customResWidth = w; customResHeight = h },
                                        label = { Text(lbl) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = customResWidth,
                                    onValueChange = { if (it.all(Char::isDigit)) customResWidth = it },
                                    label = { Text("Width (px)") },
                                    placeholder = { Text("Auto") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = customResHeight,
                                    onValueChange = { if (it.all(Char::isDigit)) customResHeight = it },
                                    label = { Text("Height (px)") },
                                    placeholder = { Text("Auto") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = envVariables,
                                onValueChange = { envVariables = it },
                                label = { Text("Environment Variables (KEY=VALUE per line)") },
                                placeholder = { Text("MESA_GL_VERSION_OVERRIDE=4.5") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // =====================================================================
        // STICKY BOTTOM ACTION BAR (CANCEL & CREATE INSTANCE)
        // =====================================================================
        DraevxGlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 14.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        instanceName.isBlank() -> "Enter an instance name to continue."
                        selectedLoader != "Vanilla" && currentLoaderComp?.isLoading == true -> "Checking compatible $selectedLoader builds for MC $selectedVersion…"
                        selectedLoader != "Vanilla" && currentLoaderComp?.isCompatible != true -> "Select a compatible mod loader or switch to Vanilla."
                        else -> "Will create directory, download & verify Minecraft $selectedVersion, and configure $selectedLoader."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (canCreate) style.mutedText else Color(0xFFFBBF24),
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.width(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = onBack,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("cancel_create_instance_button")
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            vm.createAndInstallInstance(
                                CreateInstanceRequest(
                                    name = instanceName,
                                    mcVersion = selectedVersion,
                                    loaderType = selectedLoader,
                                    loaderVersion = selectedLoaderVersion,
                                    icon = selectedIcon,
                                    ramMb = ramMb.toInt(),
                                    javaRuntimeId = selectedJavaId,
                                    jvmArgs = jvmArgs,
                                    renderer = selectedRenderer,
                                    customGameDir = customGameDir,
                                    customResolutionWidth = customResWidth.toIntOrNull() ?: 0,
                                    customResolutionHeight = customResHeight.toIntOrNull() ?: 0,
                                    envVariables = envVariables
                                )
                            )
                        },
                        enabled = canCreate && !creationState.isActive,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues(0.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (canCreate) Brush.horizontalGradient(listOf(style.button, style.primary))
                                else Brush.horizontalGradient(listOf(style.border, style.border))
                            )
                            .testTag("confirm_create_instance_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Text(
                                "Create Instance",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    // Visual Icon Selection Gallery Modal
    if (showIconPicker) {
        InstanceIconPickerDialog(
            initialSelection = selectedIcon,
            onImportCustomImage = { uri, onSaved -> vm.importCustomInstanceIcon(uri, onSaved) },
            onDismiss = { showIconPicker = false },
            onConfirm = { chosen ->
                selectedIcon = chosen
                showIconPicker = false
            }
        )
    }

    // Official Searchable Mojang Version Picker Modal
    if (showVersionPicker) {
        MojangVersionPickerDialog(
            versions = mojangVersions,
            latestReleaseId = latestRelease,
            latestSnapshotId = latestSnapshot,
            installedVersionIds = installedVersions.filter { it.verified }.map { it.versionId }.toSet(),
            currentVersionId = selectedVersion,
            isLoading = isLoadingManifest,
            onRefresh = { vm.fetchMojangManifest() },
            onDismiss = { showVersionPicker = false },
            onSelectVersion = { ver ->
                selectedVersion = ver.id
                showVersionPicker = false
            }
        )
    }

    // Real Live Installation Progress Modal
    if (creationState.isActive) {
        InstanceCreationProgressDialog(
            state = creationState,
            onDismissError = { vm.resetCreationState() },
            onOpenInstance = {
                vm.resetCreationState()
                onBack()
            }
        )
    }
}

// =============================================================================
// SEARCHABLE MOJANG VERSION PICKER MODAL (5 OFFICIAL CATEGORIES)
// =============================================================================

@Composable
fun MojangVersionPickerDialog(
    versions: List<MojangVersionSummary>,
    latestReleaseId: String,
    latestSnapshotId: String,
    installedVersionIds: Set<String>,
    currentVersionId: String,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    onSelectVersion: (MojangVersionSummary) -> Unit
) {
    val style = LocalDraevxStyle.current
    var search by remember { mutableStateOf("") }
    // Complete Mojang official catalog: oldest Alpha/Beta to Latest Release & Snapshot
    var category by remember { mutableStateOf("All Releases") }
    val categories = listOf(
        "All Versions",
        "Latest Release",
        "Latest Snapshot",
        "All Releases",
        "Old Releases",
        "Snapshots",
        "Old Beta & Alpha"
    )

    val filtered = remember(versions, category, search, latestReleaseId, latestSnapshotId) {
        val base = when (category) {
            "All Versions" -> versions
            "Latest Release" -> versions.filter { it.id == latestReleaseId }
            "Latest Snapshot" -> versions.filter { it.id == latestSnapshotId }
            "All Releases" -> versions.filter { it.type == "release" }
            "Old Releases" -> versions.filter { v ->
                if (v.type == "release") {
                    val minor = v.id.split(".").getOrNull(1)?.toIntOrNull() ?: 99
                    minor <= 16
                } else false
            }
            "Snapshots" -> versions.filter { it.type == "snapshot" }
            "Old Beta & Alpha" -> versions.filter { it.type == "old_beta" || it.type == "old_alpha" }
            else -> versions
        }
        val q = search.trim()
        if (q.isBlank()) base else base.filter {
            it.id.contains(q, ignoreCase = true) ||
                it.releaseTime.contains(q, ignoreCase = true) ||
                it.type.contains(q, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        DraevxGlassCard(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .fillMaxHeight(0.86f)
                .testTag("mojang_version_picker_dialog"),
            accentBorder = true,
            customAlpha = 0.97f,
            contentPadding = 18.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Select Official Minecraft Version", style = MaterialTheme.typography.headlineSmall, color = style.text)
                    Text(
                        "Live manifest from piston-meta.mojang.com (${versions.size} official versions)",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.mutedText
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Mojang manifest", tint = style.secondary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close version picker", tint = style.text)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search version number or date (e.g. 1.21.4, 1.20.1, 2024)…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("version_picker_search")
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (isLoading && versions.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = style.primary)
                }
            } else if (filtered.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("No official Minecraft versions match this filter.", color = style.mutedText)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { ver ->
                        val isSelected = ver.id == currentVersionId
                        val isInstalled = ver.id in installedVersionIds
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectVersion(ver) }
                                .testTag("pick_version_${ver.id}"),
                            color = if (isSelected) style.primary.copy(alpha = 0.22f) else style.background.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) style.primary else Color.White.copy(alpha = 0.08f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Minecraft ${ver.id}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = style.text
                                        )
                                        if (ver.id == latestReleaseId) StatusPill("Latest Release", Color(0xFF34D399))
                                        if (ver.id == latestSnapshotId) StatusPill("Latest Snapshot", style.accent)
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Released ${ver.releaseTime.take(10)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = style.mutedText
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = when (ver.type) {
                                            "release" -> "Release"
                                            "snapshot" -> "Snapshot"
                                            "old_beta" -> "Beta"
                                            "old_alpha" -> "Alpha"
                                            else -> ver.type
                                        },
                                        color = if (ver.type == "release") style.primary else style.secondary
                                    )
                                    if (isInstalled) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.Verified, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(16.dp))
                                            Text("Installed", style = MaterialTheme.typography.labelMedium, color = Color(0xFF34D399))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// REAL INSTALLATION PROGRESS DIALOG
// =============================================================================

@Composable
private fun InstanceCreationProgressDialog(
    state: InstanceCreationState,
    onDismissError: () -> Unit,
    onOpenInstance: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val stages = listOf(
        CreationStage.VALIDATING,
        CreationStage.CREATING_DIRECTORY,
        CreationStage.SAVING_METADATA,
        CreationStage.DOWNLOADING_GAME,
        CreationStage.INSTALLING_LOADER
    )

    Dialog(
        onDismissRequest = {
            if (state.stage == CreationStage.FAILED) onDismissError()
            else if (state.stage == CreationStage.COMPLETED) onOpenInstance()
        },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        DraevxGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("instance_install_progress_dialog"),
            accentBorder = true,
            customAlpha = 0.98f,
            contentPadding = 22.dp
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                when (state.stage) {
                    CreationStage.COMPLETED -> Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(28.dp))
                    CreationStage.FAILED -> Icon(Icons.Default.Error, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(28.dp))
                    else -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp, color = style.primary)
                }
                Column {
                    Text(
                        text = state.instanceName.ifBlank { "Installing Instance" },
                        style = MaterialTheme.typography.headlineSmall,
                        color = style.text
                    )
                    Text(
                        text = state.stage.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = when (state.stage) {
                            CreationStage.COMPLETED -> Color(0xFF34D399)
                            CreationStage.FAILED -> Color(0xFFFB7185)
                            else -> style.secondary
                        }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (state.stage != CreationStage.FAILED) {
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (state.stage == CreationStage.COMPLETED) Color(0xFF34D399) else style.primary,
                    trackColor = Color.White.copy(alpha = 0.12f)
                )
                Spacer(Modifier.height(8.dp))
            }

            Text(
                text = state.detailMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = style.mutedText
            )

            Spacer(Modifier.height(14.dp))

            // Pipeline Steps Checklist
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val activeOrdinal = stages.indexOf(state.stage)
                stages.forEachIndexed { idx, step ->
                    val done = state.stage == CreationStage.COMPLETED || (activeOrdinal > idx)
                    val current = state.stage == step
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = when {
                                done -> Color(0xFF34D399)
                                current -> style.primary
                                else -> style.mutedText.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = step.label.removeSuffix("…"),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (done || current) style.text else style.mutedText.copy(alpha = 0.55f)
                        )
                    }
                }
            }

            // Clear Error Callout on Failure
            state.errorMessage?.let { err ->
                Spacer(Modifier.height(14.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFFFB7185).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.5f))
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFE4E6),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                when (state.stage) {
                    CreationStage.FAILED -> {
                        Button(
                            onClick = onDismissError,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Close") }
                    }
                    CreationStage.COMPLETED -> {
                        Button(
                            onClick = onOpenInstance,
                            colors = ButtonDefaults.buttonColors(containerColor = style.button),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_created_instance_button")
                        ) { Text("Open Instance Library") }
                    }
                    else -> {
                        Text("Installing… please wait", style = MaterialTheme.typography.labelMedium, color = style.mutedText)
                    }
                }
            }
        }
    }
}
