package com.example.draevx.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.engine.minecraft.DraevxFpsBoostEngine
import com.example.draevx.ui.components.DraevxGlassCard
import com.example.draevx.ui.components.MetricGaugeBar
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.theme.LocalDraevxStyle

@Composable
fun PerformanceAndFpsBoostScreen(vm: DraevxViewModel) {
    val style = LocalDraevxStyle.current
    val telemetry by vm.telemetry.snapshot.collectAsState()
    val storage by vm.storageSummary.collectAsState()
    val instances by vm.instances.collectAsState()
    val settings by vm.settings.collectAsState()
    val matches by vm.fpsBoostMatches.collectAsState()
    val isCheckingMods by vm.isCheckingFpsMods.collectAsState()

    val activeInstance = instances.find { it.id == settings.selectedInstanceId } ?: instances.firstOrNull()

    LaunchedEffect(activeInstance?.id, activeInstance?.mcVersion, activeInstance?.loaderType) {
        activeInstance?.let { vm.checkCompatibleOptimizationMods(it) }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =====================================================================
        // LEFT COLUMN: MEASURED DEVICE TELEMETRY + PERFORMANCE PROFILES
        // =====================================================================
        Column(
            modifier = Modifier
                .weight(0.52f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Card 1: Measured Device Hardware Info
            DraevxGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Memory, contentDescription = null, tint = style.primary)
                        Column {
                            Text("Measured Hardware Telemetry", style = MaterialTheme.typography.titleLarge, color = style.text)
                            Text(
                                "${telemetry.deviceModel} • ${telemetry.androidVersion}",
                                style = MaterialTheme.typography.bodySmall,
                                color = style.mutedText
                            )
                        }
                    }
                    StatusPill("LIVE DEVICE DATA", Color(0xFF34D399))
                }

                Spacer(Modifier.height(14.dp))

                val usedRam = (telemetry.totalRamMb - telemetry.availableRamMb).coerceAtLeast(0L)
                MetricGaugeBar(
                    label = "Memory (RAM)",
                    valueText = "$usedRam / ${telemetry.totalRamMb} MB (Free: ${telemetry.availableRamMb} MB)",
                    progress = usedRam.toFloat() / telemetry.totalRamMb.coerceAtLeast(1L).toFloat(),
                    color = style.primary
                )

                Spacer(Modifier.height(12.dp))

                val freeGb = telemetry.freeStorageBytes / (1024f * 1024f * 1024f)
                val totalGb = (telemetry.totalStorageBytes / (1024f * 1024f * 1024f)).coerceAtLeast(1f)
                MetricGaugeBar(
                    label = "Available Storage",
                    valueText = "${"%.1f".format(freeGb)} GB free of ${"%.1f".format(totalGb)} GB",
                    progress = 1f - (freeGb / totalGb).coerceIn(0f, 1f),
                    color = style.secondary
                )

                Spacer(Modifier.height(14.dp))

                // Real Hardware Info Badges Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HardwareStatTile(
                        label = "CPU & ABI",
                        value = "${telemetry.cpuCores} Cores • ${telemetry.primaryAbi}",
                        modifier = Modifier.weight(1f)
                    )
                    HardwareStatTile(
                        label = "Graphics API",
                        value = "GL ES ${telemetry.openGlEsVersion} • ${if (telemetry.vulkanSupported) "Vulkan OK" else "No Vulkan"}",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HardwareStatTile(
                        label = "Thermal Status",
                        value = telemetry.thermalStatusLabel,
                        valueColor = if (telemetry.isThermallyThrottled) Color(0xFFFB7185) else Color(0xFF34D399),
                        modifier = Modifier.weight(1f)
                    )
                    HardwareStatTile(
                        label = "Battery",
                        value = buildString {
                            append(if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "Unavailable")
                            if (telemetry.isCharging) append(" (Charging)")
                            else if (telemetry.isBatterySaverOn) append(" (Saver)")
                        },
                        valueColor = if (telemetry.batteryPercent in 0..20 && !telemetry.isCharging) Color(0xFFFB7185) else style.text,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Card 2: Configurable Minecraft Performance Profile & Tuners
            DraevxGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = style.secondary)
                        Column {
                            Text("Instance Performance Tuning", style = MaterialTheme.typography.titleLarge, color = style.text)
                            Text(
                                text = "Target: ${activeInstance?.name ?: "None"} (MC ${activeInstance?.mcVersion ?: "-"} • ${activeInstance?.loaderType ?: "-"})",
                                style = MaterialTheme.typography.bodySmall,
                                color = style.secondary
                            )
                        }
                    }
                    if (activeInstance?.fpsBoostEnabled == true) {
                        OutlinedButton(
                            onClick = { vm.disableAndRestoreFpsBoost(activeInstance) },
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("restore_fps_boost_button")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restore")
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 5 Profiles Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DraevxFpsBoostEngine.PROFILES.forEach { prof ->
                        val isSelected = activeInstance?.fpsBoostProfile == prof.id && activeInstance.fpsBoostEnabled
                        FilterChip(
                            selected = isSelected,
                            onClick = { activeInstance?.let { vm.applyFpsBoostProfile(it, prof.id) } },
                            label = { Text(prof.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = style.primary.copy(alpha = 0.28f),
                                selectedLabelColor = style.text
                            ),
                            modifier = Modifier.testTag("fps_profile_${prof.id}")
                        )
                    }
                }

                if (activeInstance != null) {
                    var renderDist by remember(activeInstance.id, activeInstance.renderDistance) { mutableFloatStateOf(activeInstance.renderDistance.toFloat()) }
                    var simDist by remember(activeInstance.id, activeInstance.simulationDistance) { mutableFloatStateOf(activeInstance.simulationDistance.toFloat()) }
                    var entityDist by remember(activeInstance.id, activeInstance.entityDistance) { mutableFloatStateOf(activeInstance.entityDistance.toFloat()) }
                    var ramVal by remember(activeInstance.id, activeInstance.ramMb) { mutableFloatStateOf(activeInstance.ramMb.toFloat()) }
                    var graphicsMode by remember(activeInstance.id, activeInstance.graphicsQuality) { mutableStateOf(activeInstance.graphicsQuality) }
                    var particles by remember(activeInstance.id, activeInstance.particles) { mutableStateOf(activeInstance.particles) }
                    var jvmArgs by remember(activeInstance.id, activeInstance.jvmArgs) { mutableStateOf(activeInstance.jvmArgs) }

                    Spacer(Modifier.height(12.dp))

                    SliderControlRow("Render Distance (${renderDist.toInt()} chunks)", renderDist, 2f..20f) { renderDist = it }
                    SliderControlRow("Simulation Distance (${simDist.toInt()} chunks)", simDist, 2f..16f) { simDist = it }
                    SliderControlRow("Entity Distance (${entityDist.toInt()}%)", entityDist, 50f..125f) { entityDist = it }
                    SliderControlRow(
                        "Allocated RAM (${ramVal.toInt()} MB • Rec: ${telemetry.recommendedRamMb} MB)",
                        ramVal,
                        512f..telemetry.totalRamMb.coerceAtMost(8192L).coerceAtLeast(1024L).toFloat()
                    ) { ramVal = it }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Graphics Quality", style = MaterialTheme.typography.labelLarge, color = style.mutedText)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Fast", "Fancy", "Fabulous").forEach { mode ->
                                    FilterChip(
                                        selected = graphicsMode == mode,
                                        onClick = { graphicsMode = mode },
                                        label = { Text(mode) }
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Particles", style = MaterialTheme.typography.labelLarge, color = style.mutedText)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Minimal", "Decreased", "All").forEach { p ->
                                    FilterChip(
                                        selected = particles == p,
                                        onClick = { particles = p },
                                        label = { Text(p) }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = jvmArgs,
                        onValueChange = { jvmArgs = it },
                        label = { Text("JVM Arguments") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Writes directly to options.txt for ${activeInstance.name}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = style.mutedText
                        )
                        Button(
                            onClick = {
                                vm.updateInstance(
                                    activeInstance.copy(
                                        renderDistance = renderDist.toInt(),
                                        simulationDistance = simDist.toInt(),
                                        entityDistance = entityDist.toInt(),
                                        ramMb = ramVal.toInt(),
                                        graphicsQuality = graphicsMode,
                                        particles = particles,
                                        jvmArgs = jvmArgs,
                                        fpsBoostEnabled = true,
                                        fpsBoostProfile = "Custom"
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = style.button),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("save_custom_perf_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Apply Custom Tuning")
                        }
                    }
                }
            }
        }

        // =====================================================================
        // RIGHT COLUMN: ESTIMATED OPTIMIZATION RECOMMENDATIONS (MODRINTH)
        // =====================================================================
        DraevxGlassCard(
            modifier = Modifier
                .weight(0.48f)
                .fillMaxHeight()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = style.primary)
                    Column {
                        Text("Recommended Optimization Mods", style = MaterialTheme.typography.titleLarge, color = style.text)
                        Text(
                            "Verified Modrinth builds — actual frame rates vary by device and world.",
                            style = MaterialTheme.typography.bodySmall,
                            color = style.mutedText
                        )
                    }
                }
                OutlinedButton(
                    onClick = { activeInstance?.let { vm.checkCompatibleOptimizationMods(it) } },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Check")
                }
            }

            Spacer(Modifier.height(10.dp))

            // Honest Hardware Guidance Banner (clearly distinguished from measured telemetry)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = style.primary.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, style.primary.copy(alpha = 0.30f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Speed, contentDescription = null, tint = style.secondary, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Estimated Guidance: Based on your ${telemetry.totalRamMb} MB RAM and ${telemetry.cpuCores}-core CPU, allocating ${telemetry.recommendedRamMb} MB RAM with Sodium & Lithium typically improves frame pacing without promising a fixed FPS.",
                        style = MaterialTheme.typography.bodySmall,
                        color = style.text
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (isCheckingMods) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = style.primary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(matches, key = { it.slug }) { m ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = style.background.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, style.subtleStrokeColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = style.text)
                                    Text(m.purpose, style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = m.statusNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (m.compatible) Color(0xFF34D399) else Color(0xFFFBBF24)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                when {
                                    m.alreadyInstalled -> {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(18.dp))
                                            Text("Installed", style = MaterialTheme.typography.labelMedium, color = Color(0xFF34D399))
                                        }
                                    }
                                    m.compatible && activeInstance != null -> {
                                        Button(
                                            onClick = { vm.installOptimizationMod(activeInstance, m) },
                                            colors = ButtonDefaults.buttonColors(containerColor = style.button),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.heightIn(min = 44.dp)
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Install")
                                        }
                                    }
                                    else -> {
                                        StatusPill("Unavailable", style.mutedText)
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

@Composable
private fun HardwareStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color? = null
) {
    val style = LocalDraevxStyle.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(style.background.copy(alpha = 0.45f))
            .border(1.dp, style.subtleStrokeColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = style.mutedText)
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor ?: style.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
