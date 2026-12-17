package com.example.draevx.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.shape.CircleShape
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.core.database.MinecraftInstanceEntity
import com.example.draevx.ui.components.DraevxGlassCard
import com.example.draevx.ui.components.InstanceIconAvatar
import com.example.draevx.ui.components.InstanceIconPickerDialog
import com.example.draevx.ui.components.MinecraftBlockEmblem
import com.example.draevx.ui.components.ModLoaderLogo
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.components.draevxPressBounce
import com.example.draevx.ui.components.toIconSelection
import com.example.draevx.ui.theme.LocalDraevxStyle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// =============================================================================
// INSTANCES & OFFICIAL MOJANG VERSION MANAGER
// =============================================================================

@Composable
fun InstancesScreen(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val instances by vm.instances.collectAsState()
    val settings by vm.settings.collectAsState()
    val allMods by vm.allInstalledMods.collectAsState()
    val instanceContent by vm.instanceContent.collectAsState()
    val mojangVersions by vm.mojangVersions.collectAsState()
    val installedVersions by vm.installedVersions.collectAsState()
    val isLoadingManifest by vm.isLoadingManifest.collectAsState()
    val javaRuntimes by vm.javaRuntimes.collectAsState()
    val telemetry by vm.telemetry.snapshot.collectAsState()
    val touchLayouts by vm.touchLayouts.collectAsState()
    val activeTouchLayout by vm.activeTouchLayout.collectAsState()
    val advancedConfig by vm.advancedConfig.collectAsState()

    val selected = instances.find { it.id == settings.selectedInstanceId } ?: instances.firstOrNull()
    val latestRelease by vm.latestReleaseId.collectAsState()
    val latestSnapshot by vm.latestSnapshotId.collectAsState()
    var rightTab by remember { mutableIntStateOf(0) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showVersionPicker by remember { mutableStateOf(false) }
    var iconEditTarget by remember { mutableStateOf<MinecraftInstanceEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<MinecraftInstanceEntity?>(null) }
    val creationState by vm.instanceCreationState.collectAsState()

    val restoreZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && selected != null) {
            vm.restoreBackupFromUri(uri, selected.id)
        }
    }

    LaunchedEffect(selected?.id) {
        selected?.let { vm.refreshInstanceContent(it.id) }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =====================================================================
        // LEFT PANE: REDESIGNED MINECRAFT INSTANCE LIBRARY CARDS
        // =====================================================================
        DraevxGlassCard(
            modifier = Modifier
                .weight(0.41f)
                .fillMaxHeight()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Instances", style = MaterialTheme.typography.headlineSmall, color = style.text)
                    Text(
                        "${instances.size} Minecraft profiles",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.mutedText
                    )
                }
                Button(
                    onClick = {
                        vm.resetCreationState()
                        vm.navigateTo("create_instance")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("create_instance_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Instance")
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(instances, key = { it.id }) { inst ->
                    val isSel = inst.id == selected?.id
                    val modCount = allMods.count { it.instanceId == inst.id }
                    val versionInstalled = installedVersions.any { it.versionId == inst.mcVersion }
                    val statusInfo = when (inst.installStatus) {
                        "INSTALLING" -> Triple("Installing…", Color(0xFF38BDF8), false)
                        "FAILED" -> Triple("Failed", Color(0xFFFB7185), false)
                        "READY" -> if (versionInstalled || inst.installStatus == "READY") {
                            Triple("Ready", Color(0xFF34D399), true)
                        } else {
                            Triple("Needs Files", Color(0xFFFBBF24), false)
                        }
                        else -> Triple("Ready", Color(0xFF34D399), true)
                    }
                    val lastPlayedLabel = remember(inst.lastPlayedAt) {
                        if (inst.lastPlayedAt <= 0L) "Never played"
                        else SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(inst.lastPlayedAt))
                    }

                    val cardInteraction = remember(inst.id) { MutableInteractionSource() }
                    val cardBg by animateColorAsState(
                        targetValue = if (isSel) style.primary.copy(alpha = 0.16f) else style.background.copy(alpha = 0.48f),
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "inst_card_bg"
                    )
                    val cardBorder by animateColorAsState(
                        targetValue = if (isSel) style.primary.copy(alpha = 0.68f) else Color.White.copy(alpha = 0.09f),
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "inst_card_border"
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .draevxPressBounce(cardInteraction, enabled = !settings.reducedMotionEnabled, pressedScale = 0.975f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = cardInteraction,
                                indication = androidx.compose.material3.ripple()
                            ) { vm.selectInstance(inst.id) }
                            .testTag("instance_card_${inst.id}"),
                        color = cardBg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(13.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                InstanceIconAvatar(
                                    icon = inst.toIconSelection(),
                                    size = 50.dp,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier
                                        .clickable {
                                            vm.selectInstance(inst.id)
                                            iconEditTarget = inst
                                        }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = inst.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = style.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        StatusPill(statusInfo.first, statusInfo.second)
                                    }

                                    Spacer(Modifier.height(5.dp))

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(inst.mcVersion, style.primary)
                                        Surface(
                                            color = style.secondary.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, style.secondary.copy(alpha = 0.40f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                ModLoaderLogo(loaderType = inst.loaderType, size = 13.dp)
                                                Text(
                                                    text = inst.loaderType,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = style.secondary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(5.dp))

                                    Text(
                                        text = "$modCount mods  •  $lastPlayedLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = style.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (inst.installStatus == "INSTALLING") {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = style.secondary,
                                    trackColor = Color.White.copy(alpha = 0.10f)
                                )
                            } else if (inst.installStatus == "FAILED" && inst.installError.isNotBlank()) {
                                Text(
                                    text = inst.installError,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFB7185),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Card Quick Actions Bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (inst.installStatus == "FAILED") {
                                    Button(
                                        onClick = {
                                            vm.selectInstance(inst.id)
                                            vm.retryInstanceInstall(inst)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFB7185)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .testTag("card_retry_${inst.id}")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Retry", style = MaterialTheme.typography.labelMedium)
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            vm.selectInstance(inst.id)
                                            vm.launchSelectedInstance()
                                        },
                                        enabled = inst.installStatus != "INSTALLING",
                                        colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .testTag("card_play_${inst.id}")
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Play", style = MaterialTheme.typography.labelMedium)
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { vm.openGameDirectory(inst) },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("card_open_dir_${inst.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.FolderOpen,
                                            contentDescription = "Open Game Directory",
                                            tint = style.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            vm.selectInstance(inst.id)
                                            iconEditTarget = inst
                                        },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("card_edit_icon_${inst.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Palette,
                                            contentDescription = "Change icon",
                                            tint = style.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { vm.cloneInstance(inst) },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("card_duplicate_${inst.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = "Duplicate instance",
                                            tint = style.mutedText,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { vm.backupInstance(inst) },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("card_backup_${inst.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Archive,
                                            contentDescription = "Backup instance",
                                            tint = style.secondary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deleteCandidate = inst },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .testTag("card_delete_${inst.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete instance",
                                            tint = Color(0xFFFB7185),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // =====================================================================
        // RIGHT PANE: SELECTED INSTANCE WORKSPACE
        // =====================================================================
        DraevxGlassCard(
            modifier = Modifier
                .weight(0.59f)
                .fillMaxHeight()
        ) {
            if (selected == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Create a Minecraft instance to get started.", color = style.mutedText)
                        Button(
                            onClick = {
                                vm.resetCreationState()
                                vm.navigateTo("create_instance")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = style.button)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Create Instance")
                        }
                    }
                }
            } else {
                // Header with Clickable Custom Icon & Quick Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clickable { iconEditTarget = selected }
                                .testTag("selected_instance_icon_btn")
                        ) {
                            InstanceIconAvatar(
                                icon = selected.toIconSelection(),
                                size = 56.dp,
                                cornerRadius = 16.dp
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(style.primary)
                                    .border(1.5.dp, style.cardBase, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Change instance icon",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = selected.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = style.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                IconButton(
                                    onClick = { showRenameDialog = true },
                                    modifier = Modifier.testTag("rename_instance_button")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Rename instance", tint = style.mutedText, modifier = Modifier.size(18.dp))
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ModLoaderLogo(loaderType = selected.loaderType, size = 16.dp)
                                Text(
                                    text = "Minecraft ${selected.mcVersion}  •  ${selected.loaderType} ${selected.loaderVersion}".trim(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = style.secondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { showVersionPicker = true }
                                        .testTag("header_change_version_btn"),
                                    color = style.primary.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, style.primary.copy(alpha = 0.50f))
                                ) {
                                    Text(
                                        text = "Change Version",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = style.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { vm.openGameDirectory(selected) },
                            shape = RoundedCornerShape(11.dp),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("header_open_game_dir_btn")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp), tint = style.secondary)
                            Spacer(Modifier.width(5.dp))
                            Text("Game Dir", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { iconEditTarget = selected },
                            shape = RoundedCornerShape(11.dp),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("change_icon_button")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Icon", style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(
                            onClick = { restoreZipLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                            modifier = Modifier.testTag("restore_instance_button")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = "Restore instance from ZIP", tint = style.primary)
                        }
                        Button(
                            onClick = { vm.launchSelectedInstance() },
                            enabled = selected.installStatus != "INSTALLING",
                            colors = ButtonDefaults.buttonColors(containerColor = style.button),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("instance_launch_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Play")
                        }
                    }
                }

                // Live install status / failure retry banner for selected instance
                if (selected.installStatus == "FAILED") {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = Color(0xFFFB7185).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Error, contentDescription = null, tint = Color(0xFFFB7185))
                                Column {
                                    Text("Installation incomplete", style = MaterialTheme.typography.labelLarge, color = style.text)
                                    Text(
                                        selected.installError.ifBlank { "Download or loader setup did not finish." },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = style.mutedText
                                    )
                                }
                            }
                            Button(
                                onClick = { vm.retryInstanceInstall(selected) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFB7185)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("retry_selected_install_btn")
                            ) {
                                Text("Retry Install")
                            }
                        }
                    }
                } else if (selected.installStatus == "INSTALLING") {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = style.secondary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, style.secondary.copy(alpha = 0.42f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = creationState.detailMessage.ifBlank { "Installing Minecraft ${selected.mcVersion} & ${selected.loaderType}..." },
                                style = MaterialTheme.typography.labelMedium,
                                color = style.text
                            )
                            LinearProgressIndicator(
                                progress = { creationState.progress.coerceIn(0.05f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = style.secondary,
                                trackColor = Color.White.copy(alpha = 0.12f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Workspace Tabs
                val tabs = listOf("Settings", "Mods", "Resource Packs", "Shaders", "Worlds & Media", "Mojang Versions")
                ScrollableTabRow(
                    selectedTabIndex = rightTab,
                    containerColor = Color.Transparent,
                    contentColor = style.primary,
                    edgePadding = 0.dp
                ) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = rightTab == idx,
                            onClick = { rightTab = idx },
                            text = {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (rightTab == idx) style.primary else style.mutedText
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                AnimatedContent(
                    targetState = rightTab,
                    transitionSpec = {
                        if (settings.reducedMotionEnabled) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            val dir = if (targetState >= initialState) 1 else -1
                            (fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { dir * it / 16 })
                                .togetherWith(
                                    fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                                        slideOutHorizontally(tween(160)) { -dir * it / 20 }
                                )
                        }
                    },
                    label = "instance_workspace_tabs",
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) { activeTab ->
                Column(modifier = Modifier.fillMaxSize()) {
                when (activeTab) {
                    // TAB 0: INSTANCE SETTINGS
                    0 -> {
                        var ramVal by remember(selected.id, selected.ramMb) { mutableFloatStateOf(selected.ramMb.toFloat()) }
                        var resVal by remember(selected.id, selected.resolutionScale) { mutableFloatStateOf(selected.resolutionScale.toFloat()) }
                        var jvmArgs by remember(selected.id, selected.jvmArgs) { mutableStateOf(selected.jvmArgs) }
                        var chosenJava by remember(selected.id, selected.javaRuntimeId) { mutableStateOf(selected.javaRuntimeId) }
                        var customGameDir by remember(selected.id, selected.customGameDir) { mutableStateOf(selected.customGameDir) }
                        var customWidth by remember(selected.id, selected.customResolutionWidth) {
                            mutableStateOf(if (selected.customResolutionWidth > 0) selected.customResolutionWidth.toString() else "")
                        }
                        var customHeight by remember(selected.id, selected.customResolutionHeight) {
                            mutableStateOf(if (selected.customResolutionHeight > 0) selected.customResolutionHeight.toString() else "")
                        }
                        var envVars by remember(selected.id, selected.envVariables) { mutableStateOf(selected.envVariables) }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Minecraft Version Selector Card (Old Alpha/Beta -> Latest Release & Snapshot)
                            val isVersionCached = installedVersions.any { it.versionId == selected.mcVersion }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(style.primary.copy(alpha = 0.12f))
                                    .border(1.dp, style.primary.copy(alpha = 0.40f), RoundedCornerShape(14.dp))
                                    .clickable { showVersionPicker = true }
                                    .padding(14.dp)
                                    .testTag("settings_version_selector_card"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    MinecraftBlockEmblem(size = 28.dp)
                                    Column {
                                        Text("Minecraft Version", style = MaterialTheme.typography.labelMedium, color = style.mutedText)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                "Minecraft ${selected.mcVersion}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = style.text
                                            )
                                            StatusPill(
                                                text = if (isVersionCached) "Installed" else "Auto-Downloads on Play",
                                                color = if (isVersionCached) Color(0xFF34D399) else style.secondary
                                            )
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = { showVersionPicker = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 42.dp)
                                ) {
                                    Text("Select Version")
                                }
                            }

                            // Game directory path box + Open Game Directory button
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(style.background.copy(alpha = 0.50f))
                                    .border(1.dp, style.subtleStrokeColor, RoundedCornerShape(12.dp))
                                    .clickable { vm.openGameDirectory(selected) }
                                    .padding(12.dp)
                                    .testTag("instance_settings_game_dir_card"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = style.secondary, modifier = Modifier.size(20.dp))
                                    Column {
                                        Text("Active Game Directory", style = MaterialTheme.typography.labelMedium, color = style.mutedText)
                                        Text(
                                            text = customGameDir.ifBlank { instanceContent.gameDirPath.ifBlank { "instances/${selected.id}" } },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = style.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { vm.openGameDirectory(selected) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .testTag("instance_settings_open_game_dir_btn")
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open Game Directory")
                                }
                            }

                            // Per-Instance Custom Controls Profile + Customize Controls Button
                            val assignedProfileId = advancedConfig.instanceControlProfileMap[selected.id]
                            val effectiveProfile = touchLayouts.find { it.id == assignedProfileId }
                                ?: activeTouchLayout
                                ?: touchLayouts.firstOrNull()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(style.primary.copy(alpha = 0.10f))
                                    .border(1.dp, style.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Gameplay Controls Profile", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = style.text)
                                        Text(
                                            text = if (assignedProfileId != null) {
                                                "Instance override: ${effectiveProfile?.name ?: "Custom"}"
                                            } else {
                                                "Using Global Default: ${effectiveProfile?.name ?: "Classic Minecraft"}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = style.mutedText
                                        )
                                    }
                                    Button(
                                        onClick = { vm.openControlsEditor(selected.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .testTag("instance_customize_controls_btn")
                                    ) {
                                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Customize Controls")
                                    }
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = assignedProfileId == null,
                                        onClick = { vm.assignTouchProfileToInstance(selected.id, null) },
                                        label = { Text("Global Default") }
                                    )
                                    touchLayouts.forEach { profile ->
                                        FilterChip(
                                            selected = assignedProfileId == profile.id,
                                            onClick = { vm.assignTouchProfileToInstance(selected.id, profile.id) },
                                            label = { Text(profile.name) }
                                        )
                                    }
                                }
                            }

                            // RAM Slider
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Memory Allocation (RAM)", style = MaterialTheme.typography.titleMedium, color = style.text)
                                    Text(
                                        "${ramVal.toInt()} MB  (Recommended: ${telemetry.recommendedRamMb} MB)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = style.primary
                                    )
                                }
                                Slider(
                                    value = ramVal,
                                    onValueChange = { ramVal = it },
                                    valueRange = 512f..telemetry.totalRamMb.coerceAtMost(8192L).coerceAtLeast(1024L).toFloat()
                                )
                            }

                            // Resolution Scale Slider
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Render Resolution Scale", style = MaterialTheme.typography.titleMedium, color = style.text)
                                    Text("${resVal.toInt()}%", style = MaterialTheme.typography.labelLarge, color = style.secondary)
                                }
                                Slider(
                                    value = resVal,
                                    onValueChange = { resVal = it },
                                    valueRange = 50f..100f
                                )
                            }

                            // Java Runtime Selector
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Java Runtime", style = MaterialTheme.typography.titleMedium, color = style.text)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    javaRuntimes.forEach { rt ->
                                        FilterChip(
                                            selected = chosenJava == rt.id,
                                            onClick = { chosenJava = rt.id },
                                            label = { Text("Java ${rt.majorVersion} (${rt.architecture})") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = style.primary.copy(alpha = 0.25f),
                                                selectedLabelColor = style.text
                                            )
                                        )
                                    }
                                }
                            }

                            // JVM Arguments
                            OutlinedTextField(
                                value = jvmArgs,
                                onValueChange = { jvmArgs = it },
                                label = { Text("JVM Launch Arguments") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )

                            // Advanced Instance Overrides
                            OutlinedTextField(
                                value = customGameDir,
                                onValueChange = { customGameDir = it },
                                label = { Text("Custom Game Directory Override (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = customWidth,
                                    onValueChange = { customWidth = it.filter(Char::isDigit).take(4) },
                                    label = { Text("Custom Width (px)") },
                                    placeholder = { Text("Auto") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = customHeight,
                                    onValueChange = { customHeight = it.filter(Char::isDigit).take(4) },
                                    label = { Text("Custom Height (px)") },
                                    placeholder = { Text("Auto") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = envVars,
                                onValueChange = { envVars = it },
                                label = { Text("Environment Variables (KEY=VALUE per line)") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Button(
                                    onClick = {
                                        vm.updateInstance(
                                            selected.copy(
                                                ramMb = ramVal.toInt(),
                                                resolutionScale = resVal.toInt(),
                                                javaRuntimeId = chosenJava,
                                                jvmArgs = jvmArgs,
                                                customGameDir = customGameDir.trim(),
                                                customResolutionWidth = customWidth.toIntOrNull() ?: 0,
                                                customResolutionHeight = customHeight.toIntOrNull() ?: 0,
                                                envVariables = envVars.trim()
                                            )
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("save_instance_settings_button")
                                ) {
                                    Text("Save Instance Settings")
                                }
                            }
                        }
                    }

                    // TAB 1: INSTALLED MODS
                    1 -> {
                        val instMods = allMods.filter { it.instanceId == selected.id }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${instMods.size} Installed Mods", style = MaterialTheme.typography.titleMedium, color = style.text)
                            OutlinedButton(
                                onClick = { vm.navigateTo("modhub") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Browse Mod Hub")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        if (instMods.isEmpty()) {
                            EmptyFolderHint("No mods installed in this instance yet. Open Mod Hub to install verified Modrinth mods.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(instMods, key = { it.id }) { mod ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(style.background.copy(alpha = 0.45f))
                                            .border(1.dp, style.subtleStrokeColor, RoundedCornerShape(12.dp))
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(mod.name, style = MaterialTheme.typography.titleMedium, color = style.text)
                                            Text(
                                                "v${mod.versionNumber}  •  ${mod.loader} ${mod.mcVersion}  •  ${mod.fileName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = style.mutedText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Switch(checked = mod.enabled, onCheckedChange = { vm.toggleModEnabled(mod) })
                                            IconButton(onClick = { vm.removeMod(mod) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Remove mod", tint = Color(0xFFFB7185))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // TAB 2: RESOURCE PACKS
                    2 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = { vm.openGameDirectory(selected, "resourcepacks") },
                                modifier = Modifier.testTag("open_resourcepacks_manager_btn")
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Manage & Reorder Packs")
                            }
                        }
                        InstanceFileListSection(
                            title = "Resource Packs (${instanceContent.resourcePacks.size})",
                            emptyMessage = "No resource packs in resourcepacks/ yet. Import ZIP packs via Game Directory or install from Mod Hub.",
                            files = instanceContent.resourcePacks,
                            browseButtonLabel = "Browse Resource Packs",
                            onBrowse = { vm.navigateTo("modhub") },
                            onRefresh = { vm.refreshInstanceContent(selected.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // TAB 3: SHADER PACKS
                    3 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = { vm.openGameDirectory(selected, "shaderpacks") },
                                modifier = Modifier.testTag("open_shaderpacks_manager_btn")
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Manage Shaders")
                            }
                        }
                        InstanceFileListSection(
                            title = "Shader Packs (${instanceContent.shaderPacks.size})",
                            emptyMessage = "No shader packs in shaderpacks/ yet. Import shader ZIPs via Game Directory or install from Mod Hub.",
                            files = instanceContent.shaderPacks,
                            browseButtonLabel = "Browse Shaders",
                            onBrowse = { vm.navigateTo("modhub") },
                            onRefresh = { vm.refreshInstanceContent(selected.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // TAB 4: WORLDS, DATAPACKS & SCREENSHOTS
                    4 -> {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Worlds & Datapacks", style = MaterialTheme.typography.titleMedium, color = style.text)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        onClick = { vm.openGameDirectory(selected, "saves") },
                                        modifier = Modifier.testTag("open_worlds_manager_btn")
                                    ) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("World Manager")
                                    }
                                    IconButton(onClick = { vm.refreshInstanceContent(selected.id) }) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Refresh folders", tint = style.secondary)
                                    }
                                }
                            }

                            if (instanceContent.worlds.isEmpty() && instanceContent.datapacks.isEmpty()) {
                                EmptyFolderHint("No saved worlds or datapacks detected yet. Worlds created in Minecraft appear in saves/ and are preserved when changing mod loaders.")
                            } else {
                                var worldPendingDelete by remember { mutableStateOf<String?>(null) }
                                instanceContent.worlds.forEach { w ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(style.background.copy(alpha = 0.55f))
                                            .border(1.dp, style.subtleStrokeColor, RoundedCornerShape(10.dp))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(w.name, style = MaterialTheme.typography.titleSmall, color = style.text)
                                            Text("World Save • saves/${w.name}", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(onClick = { vm.backupWorldInInstance(selected, w.name) }) {
                                                Text("Backup", style = MaterialTheme.typography.labelSmall)
                                            }
                                            OutlinedButton(onClick = { worldPendingDelete = w.name }) {
                                                Text("Delete", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFB7185))
                                            }
                                        }
                                    }
                                }
                                worldPendingDelete?.let { wName ->
                                    AlertDialog(
                                        onDismissRequest = { worldPendingDelete = null },
                                        title = { Text("Delete World '$wName'?") },
                                        text = { Text("This permanently deletes saves/$wName from '${selected.name}'. Create a backup first if you want to keep it.") },
                                        confirmButton = {
                                            TextButton(onClick = {
                                                vm.deleteWorldInInstance(selected, wName)
                                                worldPendingDelete = null
                                            }) {
                                                Text("Delete World", color = Color(0xFFEF4444))
                                            }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { worldPendingDelete = null }) { Text("Cancel") }
                                        }
                                    )
                                }
                                instanceContent.datapacks.forEach { dp ->
                                    FileItemRow(dp, "Datapack")
                                }
                            }

                            Spacer(Modifier.height(4.dp))
                            Text("Screenshots (${instanceContent.screenshots.size})", style = MaterialTheme.typography.titleMedium, color = style.text)
                            if (instanceContent.screenshots.isEmpty()) {
                                EmptyFolderHint("Screenshots captured in Minecraft appear in screenshots/.")
                            } else {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    instanceContent.screenshots.forEach { shot ->
                                        Column(
                                            modifier = Modifier
                                                .width(160.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(style.background.copy(alpha = 0.5f))
                                                .border(1.dp, style.subtleStrokeColor, RoundedCornerShape(12.dp))
                                                .padding(8.dp)
                                        ) {
                                            AsyncImage(
                                                model = shot,
                                                contentDescription = shot.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(92.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(shot.name, style = MaterialTheme.typography.labelSmall, color = style.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // TAB 5: OFFICIAL MOJANG VERSION MANIFEST (ALL VERSIONS: OLD ALPHA/BETA TO LATEST)
                    5 -> {
                        var versionFilter by remember { mutableStateOf("All Releases") }
                        var versionSearch by remember { mutableStateOf("") }
                        val filterOptions = listOf("All Versions", "All Releases", "Old Releases", "Snapshots", "Old Beta & Alpha")
                        val filtered = remember(mojangVersions, versionFilter, versionSearch) {
                            val base = when (versionFilter) {
                                "All Versions" -> mojangVersions
                                "All Releases" -> mojangVersions.filter { it.type == "release" }
                                "Old Releases" -> mojangVersions.filter { v ->
                                    if (v.type == "release") {
                                        val minor = v.id.split(".").getOrNull(1)?.toIntOrNull() ?: 99
                                        minor <= 16
                                    } else false
                                }
                                "Snapshots" -> mojangVersions.filter { it.type == "snapshot" }
                                "Old Beta & Alpha" -> mojangVersions.filter { it.type == "old_beta" || it.type == "old_alpha" }
                                else -> mojangVersions
                            }
                            val q = versionSearch.trim()
                            if (q.isBlank()) base else base.filter {
                                it.id.contains(q, ignoreCase = true) ||
                                    it.releaseTime.contains(q, ignoreCase = true) ||
                                    it.type.contains(q, ignoreCase = true)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = versionSearch,
                                onValueChange = { versionSearch = it },
                                placeholder = { Text("Search any version (1.21.4, 1.12.2, 1.8.9, b1.7.3, a1.2.6)…") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("versions_tab_search")
                            )
                            IconButton(onClick = { vm.fetchMojangManifest() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh Mojang manifest", tint = style.secondary)
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            filterOptions.forEach { opt ->
                                FilterChip(
                                    selected = versionFilter == opt,
                                    onClick = { versionFilter = opt },
                                    label = { Text(opt) }
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        if (isLoadingManifest && mojangVersions.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = style.primary)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filtered, key = { it.id }) { ver ->
                                    val installed = installedVersions.find { it.versionId == ver.id }
                                    val isCurrentVersion = selected.mcVersion == ver.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isCurrentVersion) style.primary.copy(alpha = 0.16f)
                                                else style.background.copy(alpha = 0.45f)
                                            )
                                            .border(
                                                1.dp,
                                                if (isCurrentVersion) style.primary.copy(alpha = 0.65f) else style.subtleStrokeColor,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            MinecraftBlockEmblem(size = 24.dp)
                                            Column {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text("Minecraft ${ver.id}", style = MaterialTheme.typography.titleMedium, color = style.text)
                                                    if (isCurrentVersion) StatusPill("Selected", style.primary)
                                                }
                                                Text(
                                                    "${ver.type.replace('_', ' ').replaceFirstChar { it.uppercase() }}  •  ${ver.releaseTime.take(10)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = style.mutedText
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            OutlinedButton(
                                                onClick = { vm.changeInstanceVersion(selected, ver) },
                                                modifier = Modifier.heightIn(min = 42.dp)
                                            ) {
                                                Text(if (isCurrentVersion) "Active" else "Use")
                                            }
                                            if (installed != null) {
                                                StatusPill("Installed", Color(0xFF34D399))
                                                IconButton(onClick = { vm.removeInstalledVersion(installed) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete version", tint = Color(0xFFFB7185))
                                                }
                                            } else {
                                                Button(
                                                    onClick = { vm.installMinecraftVersion(ver) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                                    modifier = Modifier.heightIn(min = 42.dp)
                                                ) {
                                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Install")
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
            }
        }
    }

    // Searchable Full Old-to-Latest Minecraft Version Picker Modal for Selected Instance
    if (showVersionPicker && selected != null) {
        MojangVersionPickerDialog(
            versions = mojangVersions,
            latestReleaseId = latestRelease,
            latestSnapshotId = latestSnapshot,
            installedVersionIds = installedVersions.map { it.versionId }.toSet(),
            currentVersionId = selected.mcVersion,
            isLoading = isLoadingManifest,
            onRefresh = { vm.fetchMojangManifest() },
            onDismiss = { showVersionPicker = false },
            onSelectVersion = { ver ->
                vm.changeInstanceVersion(selected, ver)
                showVersionPicker = false
            }
        )
    }

    // Change Existing Instance Icon Gallery & Custom Cropper Dialog
    iconEditTarget?.let { target ->
        InstanceIconPickerDialog(
            initialSelection = target.toIconSelection(),
            onDismiss = { iconEditTarget = null },
            onImportCustomImage = { uri, onReady -> vm.importCustomInstanceIcon(uri, onReady) },
            onConfirm = { newSelection ->
                vm.updateInstanceIcon(target, newSelection)
                iconEditTarget = null
            }
        )
    }

    // Rename Instance Dialog
    if (showRenameDialog && selected != null) {
        var renameText by remember(selected.id) { mutableStateOf(selected.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = style.cardBase,
            title = { Text("Rename Instance", color = style.text) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New Instance Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = renameText.trim()
                        if (trimmed.isNotBlank()) vm.updateInstance(selected.copy(name = trimmed))
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = style.button)
                ) { Text("Save Name") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Safe Delete Dialog
    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = style.cardBase,
            title = { Text("Delete '${target.name}'?", color = style.text) },
            text = {
                Text(
                    "Remove this instance from DRAEVX? You can keep or permanently erase its mods, worlds, and files on disk.",
                    color = style.mutedText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.deleteInstanceSafe(target, deleteDiskFiles = true)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) { Text("Delete Including Files") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        vm.deleteInstanceSafe(target, deleteDiskFiles = false)
                        deleteCandidate = null
                    }) { Text("Unregister Only") }
                    TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
                }
            }
        )
    }
}

@Composable
private fun InstanceFileListSection(
    title: String,
    emptyMessage: String,
    files: List<File>,
    browseButtonLabel: String,
    onBrowse: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalDraevxStyle.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = style.text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh list", tint = style.secondary)
                }
                OutlinedButton(onClick = onBrowse, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text(browseButtonLabel)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (files.isEmpty()) {
            EmptyFolderHint(emptyMessage)
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(files, key = { it.absolutePath }) { f ->
                    FileItemRow(f, if (f.isDirectory) "Folder" else "${(f.length() / 1024).coerceAtLeast(1)} KB")
                }
            }
        }
    }
}

@Composable
private fun FileItemRow(file: File, meta: String) {
    val style = LocalDraevxStyle.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(style.background.copy(alpha = 0.45f))
            .border(1.dp, style.subtleStrokeColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(file.name, style = MaterialTheme.typography.titleMedium, color = style.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        StatusPill(meta, style.secondary)
    }
}

@Composable
private fun EmptyFolderHint(message: String) {
    val style = LocalDraevxStyle.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(style.background.copy(alpha = 0.36f))
            .border(1.dp, style.subtleStrokeColor, RoundedCornerShape(14.dp))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = style.mutedText)
    }
}

// =============================================================================
// 5-TAB MODRINTH MOD HUB (MODPACKS, MODS, RESOURCE PACKS, SHADERS, WORLDS)
// =============================================================================

@Composable
fun ModHubScreen(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val projects by vm.modrinthProjects.collectAsState()
    val isLoading by vm.isSearchingModrinth.collectAsState()
    val errorMsg by vm.modrinthError.collectAsState()
    val instances by vm.instances.collectAsState()
    val settings by vm.settings.collectAsState()

    val activeInstance = instances.find { it.id == settings.selectedInstanceId } ?: instances.firstOrNull()

    val tabSpecs = listOf(
        Triple("Modpacks", "modpack", Icons.Default.Archive),
        Triple("Mods", "mod", Icons.Default.Extension),
        Triple("Resource Packs", "resourcepack", Icons.Default.Image),
        Triple("Shaders", "shader", Icons.Default.WbSunny),
        Triple("Worlds", "datapack", Icons.Default.Public)
    )

    var selectedTabIdx by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var sortIndex by remember { mutableStateOf("downloads") } // downloads (Popular), follows (Trending), updated
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var filterByInstance by remember { mutableStateOf(true) }

    val currentProjectType = tabSpecs[selectedTabIdx].second

    fun runSearch() {
        vm.searchModrinth(
            query = searchQuery,
            projectType = currentProjectType,
            mcVersion = if (filterByInstance) activeInstance?.mcVersion else null,
            loader = if (filterByInstance && (currentProjectType == "mod" || currentProjectType == "modpack")) {
                activeInstance?.loaderType?.takeIf { it != "Vanilla" }
            } else null,
            category = selectedCategory,
            sortIndex = sortIndex
        )
    }

    LaunchedEffect(selectedTabIdx, sortIndex, selectedCategory, filterByInstance, activeInstance?.id) {
        runSearch()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & Target Instance Pill
        DraevxGlassCard(contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Mod Hub — Modrinth", style = MaterialTheme.typography.headlineSmall, color = style.text)
                    Text(
                        text = "Installing into: ${activeInstance?.name ?: "No Instance"} (MC ${activeInstance?.mcVersion ?: "1.21.4"} • ${activeInstance?.loaderType ?: "Fabric"})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = style.secondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = filterByInstance,
                        onClick = { filterByInstance = !filterByInstance },
                        label = { Text("Match Active Version") },
                        leadingIcon = if (filterByInstance) {
                            { Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // 5 Content Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabSpecs.forEachIndexed { idx, (label, type, icon) ->
                    val active = selectedTabIdx == idx
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedTabIdx = idx }
                            .testTag("modhub_tab_$type"),
                        color = if (active) style.primary.copy(alpha = 0.24f) else style.background.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (active) style.primary else Color.White.copy(alpha = 0.09f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = if (active) style.primary else style.mutedText, modifier = Modifier.size(18.dp))
                            Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) style.text else style.mutedText)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Search + Sort + Category Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search ${tabSpecs[selectedTabIdx].first.lowercase()} on Modrinth…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("modhub_search_input")
                )

                Button(
                    onClick = { runSearch() },
                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("modhub_search_button")
                ) {
                    Text("Search")
                }

                listOf("downloads" to "Popular", "follows" to "Trending", "updated" to "Updated").forEach { (key, label) ->
                    FilterChip(
                        selected = sortIndex == key,
                        onClick = { sortIndex = key },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Category Filter Strip
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val categories = listOf(
                    null to "All Categories",
                    "optimization" to "Optimization",
                    "adventure" to "Adventure",
                    "technology" to "Technology",
                    "magic" to "Magic",
                    "decoration" to "Decoration",
                    "utility" to "Utility"
                )
                categories.forEach { (catKey, label) ->
                    FilterChip(
                        selected = selectedCategory == catKey,
                        onClick = { selectedCategory = catKey },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Results Grid
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = style.primary)
                    }
                }
                errorMsg != null -> {
                    DraevxGlassCard(modifier = Modifier.align(Alignment.Center)) {
                        Text("Unable to load Modrinth results", style = MaterialTheme.typography.titleMedium, color = Color(0xFFFB7185))
                        Spacer(Modifier.height(4.dp))
                        Text(errorMsg ?: "", style = MaterialTheme.typography.bodyMedium, color = style.mutedText)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { runSearch() }) { Text("Retry") }
                    }
                }
                projects.isEmpty() -> {
                    DraevxGlassCard(modifier = Modifier.align(Alignment.Center)) {
                        Text(
                            "No matching ${tabSpecs[selectedTabIdx].first.lowercase()} found for this filter. Try turning off 'Match Active Version' or clearing the search query.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = style.mutedText
                        )
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 320.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(projects, key = { it.projectId }) { proj ->
                            DraevxGlassCard(contentPadding = 14.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    AsyncImage(
                                        model = proj.iconUrl,
                                        contentDescription = proj.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(style.background)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = proj.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = style.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "by ${proj.author}  •  ${formatCompactDownloads(proj.downloads)} downloads",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = style.secondary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = proj.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = style.mutedText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        val latestVer = proj.versions.lastOrNull()
                                        if (latestVer != null) {
                                            StatusPill("MC $latestVer", style.primary)
                                        }
                                        val primaryCat = proj.categories.firstOrNull { it in listOf("fabric", "forge", "neoforge", "quilt", "iris", "optifine") }
                                        if (primaryCat != null) {
                                            StatusPill(primaryCat.replaceFirstChar { it.uppercase() }, style.secondary)
                                        }
                                    }

                                    Button(
                                        onClick = { vm.installModrinthProject(proj, activeInstance) },
                                        colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .testTag("install_modrinth_${proj.slug}")
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (proj.projectType == "modpack") "Install Pack" else "Install")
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

private fun formatCompactDownloads(count: Long): String = when {
    count >= 1_000_000 -> "${"%.1f".format(count / 1_000_000f)}M"
    count >= 1_000 -> "${"%.1f".format(count / 1_000f)}K"
    else -> count.toString()
}
