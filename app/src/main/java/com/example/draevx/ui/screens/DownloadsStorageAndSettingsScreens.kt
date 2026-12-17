package com.example.draevx.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.core.storage.formatBytes
import com.example.draevx.ui.components.DraevxGlassCard
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.screens.settings.SettingsCenterScreen
import com.example.draevx.ui.theme.LocalDraevxStyle

@Composable
fun DownloadsStorageScreen(
    vm: DraevxViewModel,
    modifier: Modifier = Modifier
) {
    val style = LocalDraevxStyle.current
    val tasks by vm.downloadTasks.collectAsState()
    val storage by vm.storageSummary.collectAsState()
    var tab by remember { mutableIntStateOf(0) } // 0 = Downloads, 1 = Storage Manager

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("CENTRAL DOWNLOAD & STORAGE MANAGER", style = MaterialTheme.typography.headlineMedium, color = style.text)
                Text("Shared verified downloader for Minecraft, Java, Mods, Modpacks, Anime Art & 3D Models", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Download Queue (${tasks.size})") })
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1; vm.refreshStorage() },
                    label = { Text("Storage (${formatBytes(storage.totalLauncherBytes)})") }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (tab == 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(onClick = { vm.downloadManager.clearHistory() }) {
                    Text("Clear Finished History")
                }
            }
            Spacer(Modifier.height(6.dp))
            if (tasks.isEmpty()) {
                DraevxGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Download queue is empty.", style = MaterialTheme.typography.titleMedium, color = style.text)
                    Text("Install a Minecraft version, Modrinth modpack, anime wallpaper, or 3D character to see live streaming progress here.", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tasks, key = { it.id }) { t ->
                        val frac = if (t.totalBytes > 0) (t.downloadedBytes.toFloat() / t.totalBytes).coerceIn(0f, 1f) else 0f
                        DraevxGlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(t.title, style = MaterialTheme.typography.titleMedium, color = style.text)
                                        StatusPill(t.category.uppercase(), style.secondary)
                                        StatusPill(
                                            t.status,
                                            when (t.status) {
                                                "VERIFIED", "COMPLETED" -> Color(0xFF34D399)
                                                "FAILED", "CANCELLED" -> Color(0xFFF43F5E)
                                                "PAUSED" -> Color(0xFFFBBF24)
                                                else -> style.primary
                                            }
                                        )
                                    }
                                    Text(
                                        "${formatBytes(t.downloadedBytes)} / ${formatBytes(t.totalBytes)}" +
                                            (if (t.speedBytesPerSec > 0) " • ${formatBytes(t.speedBytesPerSec)}/s" else "") +
                                            (t.errorMessage?.let { " • $it" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = style.mutedText
                                    )
                                }
                                Row {
                                    if (t.status == "DOWNLOADING" || t.status == "QUEUED") {
                                        IconButton(onClick = { vm.downloadManager.pauseTask(t.id) }) {
                                            Icon(Icons.Default.Pause, contentDescription = "Pause", tint = style.secondary)
                                        }
                                    }
                                    if (t.status == "PAUSED") {
                                        IconButton(onClick = { vm.downloadManager.resumeTask(t.id) }) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = Color(0xFF34D399))
                                        }
                                    }
                                    if (t.status == "FAILED" || t.status == "CANCELLED") {
                                        IconButton(onClick = { vm.downloadManager.retryTask(t.id) }) {
                                            Icon(Icons.Default.Refresh, contentDescription = "Retry", tint = style.primary)
                                        }
                                    }
                                    if (t.status == "DOWNLOADING" || t.status == "PAUSED" || t.status == "QUEUED") {
                                        IconButton(onClick = { vm.downloadManager.cancelTask(t.id) }) {
                                            Icon(Icons.Default.Cancel, contentDescription = "Cancel", tint = Color(0xFFF43F5E))
                                        }
                                    }
                                }
                            }
                            if (t.status == "DOWNLOADING" || t.status == "PAUSED") {
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                                    color = style.primary
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Storage Manager View
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DraevxGlassCard(modifier = Modifier.weight(1.1f).fillMaxHeight(), contentPadding = 12.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("STORAGE BREAKDOWN", style = MaterialTheme.typography.titleMedium, color = style.text)
                        OutlinedButton(onClick = { vm.clearLauncherCache() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                            Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear Cache", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(storage.categories, key = { it.key }) { cat ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(style.background.copy(alpha = 0.5f))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(cat.label, style = MaterialTheme.typography.bodyMedium, color = style.text)
                                    Text("${cat.fileCount} files", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                                }
                                StatusPill(formatBytes(cat.bytes), style.secondary)
                            }
                        }
                    }
                }

                DraevxGlassCard(modifier = Modifier.weight(0.9f).fillMaxHeight(), contentPadding = 12.dp) {
                    Text("LARGEST FILES (>= 512 KB)", style = MaterialTheme.typography.titleMedium, color = style.text)
                    Spacer(Modifier.height(8.dp))
                    if (storage.largeFiles.isEmpty()) {
                        Text("No large files stored yet.", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(storage.largeFiles, key = { it.absolutePath }) { lf ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(style.background.copy(alpha = 0.5f))
                                        .padding(8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(lf.name, style = MaterialTheme.typography.bodySmall, color = style.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(lf.category, style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                                    }
                                    Text(formatBytes(lf.bytes), style = MaterialTheme.typography.labelMedium, color = style.primary)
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
fun SettingsScreen(
    vm: DraevxViewModel,
    onReplayStartup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    SettingsCenterScreen(
        vm = vm,
        onReplayStartup = onReplayStartup,
        modifier = modifier
    )
}
