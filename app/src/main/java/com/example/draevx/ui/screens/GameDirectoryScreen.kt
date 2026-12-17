package com.example.draevx.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.draevx.app.ClipboardOperation
import com.example.draevx.app.DraevxViewModel
import com.example.draevx.app.GameDirectoryUiState
import com.example.draevx.engine.files.DetectedImportType
import com.example.draevx.engine.files.FileSortField
import com.example.draevx.engine.files.FileTypeFilter
import com.example.draevx.engine.files.GameFileEntry
import com.example.draevx.engine.files.InspectedImportItem
import com.example.draevx.engine.files.ManagedWorldItem
import com.example.draevx.engine.files.MinecraftDirectoryRegistry
import com.example.draevx.engine.files.ResourcePackItem
import com.example.draevx.engine.files.ShaderPackItem
import com.example.draevx.ui.components.DraevxGlassCard
import com.example.draevx.ui.components.StatusPill
import com.example.draevx.ui.theme.LocalDraevxStyle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameDirectoryScreen(
    vm: DraevxViewModel,
    onBack: () -> Unit
) {
    val style = LocalDraevxStyle.current
    val gd = vm.gameDirectory
    val state by gd.state.collectAsState()
    val instances by vm.instances.collectAsState()

    var activeTab by remember(state.instanceId, state.currentRelativeDir) {
        mutableIntStateOf(
            when (state.currentRelativeDir.lowercase()) {
                "resourcepacks" -> 1
                "shaderpacks" -> 2
                "saves" -> 3
                else -> 0
            }
        )
    } // 0=Files, 1=Resource Packs, 2=Shaders, 3=Worlds
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<Pair<String, String>?>(null) } // relPath to currentName
    var renameInput by remember { mutableStateOf("") }
    var deleteConfirmPaths by remember { mutableStateOf<List<String>?>(null) }
    var deletePackConfirm by remember { mutableStateOf<Pair<String, String>?>(null) } // type ("RP"/"SH"/"WORLD") to name
    var renameWorldTarget by remember { mutableStateOf<String?>(null) }
    var renameWorldInput by remember { mutableStateOf("") }

    var pendingExportRelPath by remember { mutableStateOf<String?>(null) }
    var pendingExportWorldName by remember { mutableStateOf<String?>(null) }

    BackHandler {
        if (activeTab == 0 && state.currentRelativeDir.isNotBlank()) {
            gd.navigateUp()
        } else {
            onBack()
        }
    }

    // SAF Launchers (Zero broad storage permissions — Google Play Policy compliant)
    val smartImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) gd.inspectImportUris(uris)
    }

    val importModsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) gd.inspectImportUris(uris, forcedType = null)
    }

    val importResourcePackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) gd.inspectImportUris(uris, forcedType = DetectedImportType.RESOURCE_PACK)
    }

    val importShaderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) gd.inspectImportUris(uris, forcedType = DetectedImportType.SHADER_PACK)
    }

    val importWorldZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) gd.restoreOrImportWorldZipUri(uri)
    }

    val importWorldFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) gd.importWorldFolderTreeUri(uri)
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val rel = pendingExportRelPath
        pendingExportRelPath = null
        if (uri != null && rel != null) {
            gd.exportEntryToUri(rel, uri)
        }
    }

    val exportWorldLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val worldName = pendingExportWorldName
        pendingExportWorldName = null
        if (uri != null && worldName != null) {
            gd.exportWorldToUri(worldName, uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("game_directory_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // =====================================================================
        // TOP HEADER: INSTANCE ISOLATION BAR + QUICK ACTIONS
        // =====================================================================
        DraevxGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("game_dir_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = style.text)
                    }
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = style.secondary, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Game Directory • ${state.instanceName.ifBlank { "Instance" }}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = style.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            StatusPill("MC ${state.mcVersion} • ${state.loaderType}", style.primary)
                        }
                        Text(
                            text = state.rootPath,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = style.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { gd.openInExternalFileManager(state.currentRelativeDir) },
                        modifier = Modifier.testTag("game_dir_external_btn")
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("External App")
                    }
                    Button(
                        onClick = { smartImportLauncher.launch(arrayOf("*/*")) },
                        colors = ButtonDefaults.buttonColors(containerColor = style.button),
                        modifier = Modifier.testTag("game_dir_smart_import_btn")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Smart Import")
                    }
                    IconButton(onClick = { gd.refreshAll() }, modifier = Modifier.testTag("game_dir_refresh_btn")) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = style.text)
                    }
                }
            }

            // Instance Isolation Switcher (verify which isolated instance directory you are modifying)
            if (instances.size > 1) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Isolated Instance:", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                    instances.forEach { inst ->
                        FilterChip(
                            selected = inst.id == state.instanceId,
                            onClick = {
                                vm.selectInstance(inst.id)
                                gd.openInstance(inst)
                            },
                            label = { Text("${inst.name} (${inst.mcVersion})", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // =====================================================================
        // MODE TABS: FILES / RESOURCE PACKS / SHADER PACKS / WORLDS
        // =====================================================================
        DraevxGlassCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val tabTitles = listOf(
                "Files (${state.entries.size})",
                "Resource Packs (${state.resourcePacks.size})",
                "Shaders (${state.shaderPacks.size})",
                "Worlds (${state.worlds.size})"
            )
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = Color.Transparent,
                contentColor = style.primary
            ) {
                tabTitles.forEachIndexed { idx, label ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        text = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (activeTab == idx) style.primary else style.mutedText
                            )
                        },
                        modifier = Modifier.testTag("game_dir_tab_$idx")
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (state.isBusy) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = style.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("Processing files safely…", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
                }
                Spacer(Modifier.height(6.dp))
            }

            when (activeTab) {
                // =============================================================
                // TAB 0: INTEGRATED FILE BROWSER
                // =============================================================
                0 -> IntegratedFileBrowserPane(
                    state = state,
                    onNavigateTo = { gd.navigateTo(it) },
                    onEnsureKnownFolder = { gd.ensureAndOpenKnownFolder(it) },
                    onSearchChange = { gd.setSearchQuery(it) },
                    onSortChange = { f, asc -> gd.setSort(f, asc) },
                    onFilterChange = { gd.setFilter(it) },
                    onToggleSelect = { gd.toggleSelection(it) },
                    onSelectAll = { gd.selectAllVisible() },
                    onClearSelection = { gd.clearSelection() },
                    onCopySelected = { gd.stageClipboard(ClipboardOperation.COPY) },
                    onMoveSelected = { gd.stageClipboard(ClipboardOperation.MOVE) },
                    onPasteClipboard = { gd.pasteClipboard(allowOverwrite = false) },
                    onClearClipboard = { gd.clearClipboard() },
                    onCreateFolderClick = {
                        newFolderName = ""
                        showCreateFolderDialog = true
                    },
                    onImportClick = { importModsLauncher.launch(arrayOf("*/*")) },
                    onRenameClick = { entry ->
                        renameTarget = entry.relativePath to entry.name
                        renameInput = entry.name
                    },
                    onExportClick = { entry ->
                        pendingExportRelPath = entry.relativePath
                        val outName = if (entry.isDirectory) "${entry.name}.zip" else entry.name
                        exportFileLauncher.launch(outName)
                    },
                    onDeleteClick = { paths -> deleteConfirmPaths = paths }
                )

                // =============================================================
                // TAB 1: RESOURCE PACK MANAGER
                // =============================================================
                1 -> ResourcePackManagerPane(
                    packs = state.resourcePacks,
                    onImportPack = { importResourcePackLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    onToggleEnabled = { name, en -> gd.setResourcePackEnabled(name, en) },
                    onMovePriority = { name, up -> gd.moveResourcePackPriority(name, up) },
                    onExportPack = { pack ->
                        pendingExportRelPath = "resourcepacks/${pack.fileName}"
                        exportFileLauncher.launch(if (pack.fileName.endsWith(".zip")) pack.fileName else "${pack.fileName}.zip")
                    },
                    onDeletePack = { pack -> deletePackConfirm = "RP" to pack.fileName }
                )

                // =============================================================
                // TAB 2: SHADER PACK MANAGER
                // =============================================================
                2 -> ShaderPackManagerPane(
                    state = state,
                    onImportShader = { importShaderLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    onToggleEnabled = { name, en -> gd.setShaderPackEnabled(name, en) },
                    onExportShader = { pack ->
                        pendingExportRelPath = "shaderpacks/${pack.fileName}"
                        exportFileLauncher.launch(if (pack.fileName.endsWith(".zip")) pack.fileName else "${pack.fileName}.zip")
                    },
                    onDeleteShader = { pack -> deletePackConfirm = "SH" to pack.fileName }
                )

                // =============================================================
                // TAB 3: WORLD MANAGER
                // =============================================================
                3 -> WorldManagerPane(
                    worlds = state.worlds,
                    onImportWorldZip = { importWorldZipLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                    onImportWorldFolder = { importWorldFolderLauncher.launch(null) },
                    onOpenWorldFolder = { w ->
                        gd.navigateTo("saves/${w.folderName}")
                        activeTab = 0
                    },
                    onRenameWorld = { w ->
                        renameWorldTarget = w.folderName
                        renameWorldInput = w.folderName
                    },
                    onDuplicateWorld = { w -> gd.duplicateWorld(w.folderName) },
                    onBackupWorld = { w -> gd.backupWorld(w.folderName) },
                    onExportWorld = { w ->
                        pendingExportWorldName = w.folderName
                        exportWorldLauncher.launch("${w.folderName}.zip")
                    },
                    onDeleteWorld = { w -> deletePackConfirm = "WORLD" to w.folderName }
                )
            }
        }
    }

    // =========================================================================
    // DIALOGS: SMART IMPORT SUMMARY, CREATE FOLDER, RENAME, DELETE, OVERWRITE
    // =========================================================================

    if (state.pendingImports.isNotEmpty()) {
        SmartImportReviewDialog(
            instanceName = state.instanceName,
            mcVersion = state.mcVersion,
            loaderType = state.loaderType,
            items = state.pendingImports,
            onChangeType = { path, type -> gd.updatePendingImportType(path, type) },
            onRemoveItem = { gd.removePendingImport(it) },
            onCancel = { gd.clearPendingImports() },
            onConfirm = { includeIncompat, overwrite ->
                gd.confirmPendingImports(includeIncompat, overwrite)
            }
        )
    }

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("Create New Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it.take(48) },
                    label = { Text("Folder Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newFolderName.isNotBlank()) {
                        gd.createFolder(newFolderName)
                        showCreateFolderDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { (relPath, oldName) ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename '$oldName'") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it.take(64) },
                    label = { Text("New Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (renameInput.isNotBlank()) {
                        gd.renameEntry(relPath, renameInput)
                        renameTarget = null
                    }
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    renameWorldTarget?.let { oldFolder ->
        AlertDialog(
            onDismissRequest = { renameWorldTarget = null },
            title = { Text("Rename World '$oldFolder'") },
            text = {
                OutlinedTextField(
                    value = renameWorldInput,
                    onValueChange = { renameWorldInput = it.take(48) },
                    label = { Text("New World Folder Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (renameWorldInput.isNotBlank()) {
                        gd.renameWorld(oldFolder, renameWorldInput)
                        renameWorldTarget = null
                    }
                }) { Text("Rename Safely") }
            },
            dismissButton = { TextButton(onClick = { renameWorldTarget = null }) { Text("Cancel") } }
        )
    }

    deleteConfirmPaths?.let { paths ->
        AlertDialog(
            onDismissRequest = { deleteConfirmPaths = null },
            title = { Text("Confirm Permanent Deletion") },
            text = {
                Text("Delete ${paths.size} selected item(s) from '${state.instanceName}'? This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        gd.deleteEntries(paths)
                        deleteConfirmPaths = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmPaths = null }) { Text("Cancel") } }
        )
    }

    deletePackConfirm?.let { (kind, name) ->
        val label = when (kind) {
            "RP" -> "resource pack"
            "SH" -> "shader pack"
            else -> "Minecraft world"
        }
        AlertDialog(
            onDismissRequest = { deletePackConfirm = null },
            title = { Text("Delete $label?") },
            text = { Text("Permanently remove '$name' from '${state.instanceName}'? Back up important worlds first.") },
            confirmButton = {
                Button(
                    onClick = {
                        when (kind) {
                            "RP" -> gd.deleteResourcePack(name)
                            "SH" -> gd.deleteShaderPack(name)
                            else -> gd.deleteWorld(name)
                        }
                        deletePackConfirm = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletePackConfirm = null }) { Text("Cancel") } }
        )
    }

    state.worldOverwritePrompt?.let { (_, existingName) ->
        AlertDialog(
            onDismissRequest = { gd.cancelWorldOverwritePrompt() },
            title = { Text("World '$existingName' Already Exists") },
            text = {
                Text("To protect your existing world data, DRAEVX never overwrites worlds silently. Choose whether to import as a separate copy or replace the existing world.")
            },
            confirmButton = {
                Button(onClick = { gd.resolveWorldOverwrite(overwriteExisting = false) }) {
                    Text("Keep Both (Safe Copy)")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { gd.cancelWorldOverwritePrompt() }) { Text("Cancel") }
                    TextButton(onClick = { gd.resolveWorldOverwrite(overwriteExisting = true) }) {
                        Text("Overwrite Existing", color = Color(0xFFEF4444))
                    }
                }
            }
        )
    }
}

// =============================================================================
// TAB 0: INTEGRATED FILE BROWSER PANE
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntegratedFileBrowserPane(
    state: GameDirectoryUiState,
    onNavigateTo: (String) -> Unit,
    onEnsureKnownFolder: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (FileSortField, Boolean) -> Unit,
    onFilterChange: (FileTypeFilter) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onCopySelected: () -> Unit,
    onMoveSelected: () -> Unit,
    onPasteClipboard: () -> Unit,
    onClearClipboard: () -> Unit,
    onCreateFolderClick: () -> Unit,
    onImportClick: () -> Unit,
    onRenameClick: (GameFileEntry) -> Unit,
    onExportClick: (GameFileEntry) -> Unit,
    onDeleteClick: (List<String>) -> Unit
) {
    val style = LocalDraevxStyle.current
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Breadcrumbs + Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onNavigateTo("") },
                    color = if (state.currentRelativeDir.isBlank()) style.primary.copy(alpha = 0.22f) else style.background.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = state.instanceName.ifBlank { "Root" },
                        style = MaterialTheme.typography.labelMedium,
                        color = style.text,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                val segments = state.currentRelativeDir.split('/').filter { it.isNotBlank() }
                segments.forEachIndexed { idx, seg ->
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = style.mutedText, modifier = Modifier.size(16.dp))
                    val targetRel = segments.take(idx + 1).joinToString("/")
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onNavigateTo(targetRel) },
                        color = if (idx == segments.lastIndex) style.primary.copy(alpha = 0.22f) else style.background.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = seg,
                            style = MaterialTheme.typography.labelMedium,
                            color = style.text,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onCreateFolderClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("game_dir_new_folder_btn")
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Folder", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onImportClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Known Minecraft Directory Quick-Jump Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val rootFile = remember(state.rootPath) { File(state.rootPath) }
            MinecraftDirectoryRegistry.KNOWN_ENTRIES
                .filter { it.isDirectory && !it.isSharedGlobal && it.name != "datapacks" }
                .forEach { spec ->
                    val exists = File(rootFile, spec.name).exists()
                    val isVanillaBlocked = spec.requiresModLoader && state.loaderType.equals("Vanilla", ignoreCase = true) && !exists
                    if (!isVanillaBlocked) {
                        FilterChip(
                            selected = state.currentRelativeDir == spec.name,
                            onClick = { onEnsureKnownFolder(spec.name) },
                            label = {
                                Text(
                                    text = if (exists) spec.name else "+ ${spec.name}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
        }

        // Search + Sort + Type Filters
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search files in folder…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("game_dir_search_input")
            )
            FileSortField.entries.forEach { field ->
                val active = state.sortField == field
                FilterChip(
                    selected = active,
                    onClick = {
                        if (active) onSortChange(field, !state.sortAscending) else onSortChange(field, true)
                    },
                    label = {
                        Text(
                            text = field.name.lowercase().replaceFirstChar { it.uppercase() } +
                                if (active) (if (state.sortAscending) " ↑" else " ↓") else "",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FileTypeFilter.entries.forEach { f ->
                FilterChip(
                    selected = state.typeFilter == f,
                    onClick = { onFilterChange(f) },
                    label = { Text(f.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // Multi-Select Action Bar OR Clipboard Paste Banner
        if (state.selectedRelativePaths.isNotEmpty()) {
            Surface(
                color = style.primary.copy(alpha = 0.18f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, style.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${state.selectedRelativePaths.size} selected", style = MaterialTheme.typography.labelLarge, color = style.text)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onSelectAll) { Text("All") }
                        TextButton(onClick = onCopySelected) {
                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                        TextButton(onClick = onMoveSelected) {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Move")
                        }
                        TextButton(onClick = { onDeleteClick(state.selectedRelativePaths.toList()) }) {
                            Icon(Icons.Default.Delete, null, tint = Color(0xFFFB7185), modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = Color(0xFFFB7185))
                        }
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Default.Close, contentDescription = "Clear selection", tint = style.mutedText)
                        }
                    }
                }
            }
        } else if (state.clipboardPaths.isNotEmpty() && state.clipboardOp != ClipboardOperation.NONE) {
            Surface(
                color = style.secondary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, style.secondary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${state.clipboardPaths.size} item(s) ready to ${if (state.clipboardOp == ClipboardOperation.COPY) "copy" else "move"} here",
                        style = MaterialTheme.typography.labelMedium,
                        color = style.text
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = onPasteClipboard, colors = ButtonDefaults.buttonColors(containerColor = style.secondary)) {
                            Icon(Icons.Default.ContentPaste, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Paste Here")
                        }
                        TextButton(onClick = onClearClipboard) { Text("Cancel") }
                    }
                }
            }
        }

        // File List
        if (state.entries.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (state.searchQuery.isNotBlank()) "No files matched '${state.searchQuery}'." else "This folder is empty. Use Smart Import or New Folder to add Minecraft content.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = style.mutedText
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(state.entries, key = { it.relativePath }) { entry ->
                    val isSel = entry.relativePath in state.selectedRelativePaths
                    val icon = when {
                        entry.isDirectory -> Icons.Default.Folder
                        entry.extension == "jar" -> Icons.Default.Extension
                        entry.extension in setOf("zip", "mrpack") -> Icons.Default.FolderZip
                        entry.extension in setOf("png", "jpg", "jpeg", "webp") -> Icons.Default.Image
                        else -> Icons.Default.Description
                    }
                    val iconTint = when {
                        entry.isDirectory -> style.secondary
                        entry.extension == "jar" -> Color(0xFF34D399)
                        entry.extension in setOf("zip", "mrpack") -> style.primary
                        else -> style.mutedText
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) style.primary.copy(alpha = 0.18f) else style.background.copy(alpha = 0.45f))
                            .border(1.dp, if (isSel) style.primary else style.subtleStrokeColor, RoundedCornerShape(12.dp))
                            .clickable {
                                if (state.selectedRelativePaths.isNotEmpty()) {
                                    onToggleSelect(entry.relativePath)
                                } else if (entry.isDirectory) {
                                    onNavigateTo(entry.relativePath)
                                } else {
                                    onToggleSelect(entry.relativePath)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(onClick = { onToggleSelect(entry.relativePath) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (isSel) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = "Select ${entry.name}",
                                tint = if (isSel) style.primary else style.mutedText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = style.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (entry.purposeHint.isNotBlank()) {
                                    StatusPill(entry.purposeHint, style.secondary)
                                }
                            }
                            Text(
                                text = buildString {
                                    if (entry.isDirectory) append("${entry.childCount} item(s)")
                                    else append(formatBytes(entry.sizeBytes))
                                    append("  •  ")
                                    append(dateFmt.format(Date(entry.lastModifiedMillis)))
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = style.mutedText
                            )
                        }
                        IconButton(onClick = { onRenameClick(entry) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename", tint = style.mutedText, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = { onExportClick(entry) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.FileDownload, contentDescription = "Export", tint = style.secondary, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = { onDeleteClick(listOf(entry.relativePath)) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFB7185), modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB 1: RESOURCE PACK MANAGER PANE
// =============================================================================

@Composable
private fun ResourcePackManagerPane(
    packs: List<ResourcePackItem>,
    onImportPack: () -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onMovePriority: (String, Boolean) -> Unit,
    onExportPack: (ResourcePackItem) -> Unit,
    onDeletePack: (ResourcePackItem) -> Unit
) {
    val style = LocalDraevxStyle.current
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Resource Packs (Synced with options.txt)", style = MaterialTheme.typography.titleMedium, color = style.text)
                Text("Toggle packs and adjust priority order. Original ZIP files are always preserved.", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
            }
            Button(
                onClick = onImportPack,
                colors = ButtonDefaults.buttonColors(containerColor = style.button),
                modifier = Modifier.testTag("import_resource_pack_btn")
            ) {
                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Import Pack (.zip)")
            }
        }

        if (packs.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No resource packs in resourcepacks/. Import a .zip resource pack to get started.", color = style.mutedText)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(packs, key = { it.fileName }) { pack ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (pack.enabled) style.primary.copy(alpha = 0.14f) else style.background.copy(alpha = 0.45f))
                            .border(1.dp, if (pack.enabled) style.primary.copy(alpha = 0.55f) else style.subtleStrokeColor, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(style.cardBase),
                            contentAlignment = Alignment.Center
                        ) {
                            if (pack.iconCachePath != null && File(pack.iconCachePath).exists()) {
                                AsyncImage(
                                    model = File(pack.iconCachePath),
                                    contentDescription = pack.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.FolderZip, contentDescription = null, tint = style.primary, modifier = Modifier.size(26.dp))
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(pack.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = style.text)
                                pack.packFormat?.let { StatusPill("Format $it", style.secondary) }
                                if (pack.enabled) StatusPill("Priority #${pack.priorityIndex}", Color(0xFF34D399))
                            }
                            Text(pack.description, style = MaterialTheme.typography.bodySmall, color = style.mutedText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${pack.fileName}  •  ${formatBytes(pack.sizeBytes)}", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                        }

                        if (pack.enabled) {
                            IconButton(onClick = { onMovePriority(pack.fileName, true) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = "Increase priority", tint = style.secondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onMovePriority(pack.fileName, false) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = "Decrease priority", tint = style.mutedText, modifier = Modifier.size(18.dp))
                            }
                        }
                        Switch(checked = pack.enabled, onCheckedChange = { onToggleEnabled(pack.fileName, it) })
                        IconButton(onClick = { onExportPack(pack) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.FileDownload, contentDescription = "Export pack", tint = style.secondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeletePack(pack) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove pack", tint = Color(0xFFFB7185), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB 2: SHADER PACK MANAGER PANE (HONEST ANDROID GLSL COMPATIBILITY)
// =============================================================================

@Composable
private fun ShaderPackManagerPane(
    state: GameDirectoryUiState,
    onImportShader: () -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onExportShader: (ShaderPackItem) -> Unit,
    onDeleteShader: (ShaderPackItem) -> Unit
) {
    val style = LocalDraevxStyle.current
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Shader Packs (config/iris.properties)", style = MaterialTheme.typography.titleMedium, color = style.text)
                Text(
                    "Instance: ${state.loaderType} ${state.mcVersion} • Renderer: ${state.renderer}",
                    style = MaterialTheme.typography.bodySmall,
                    color = style.secondary
                )
            }
            Button(
                onClick = onImportShader,
                colors = ButtonDefaults.buttonColors(containerColor = style.button),
                modifier = Modifier.testTag("import_shader_pack_btn")
            ) {
                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Import Shader (.zip)")
            }
        }

        // Honest Android Shader Reality Notice
        Surface(
            color = Color(0xFFFBBF24).copy(alpha = 0.12f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(18.dp))
                Text(
                    text = "Desktop Minecraft shaders require Iris (Fabric/Quilt) or Oculus (Forge/NeoForge) and desktop-class OpenGL/Vulkan translation (Zink/ANGLE). Many desktop shaders will not compile or run smoothly on Android mobile GPUs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = style.text
                )
            }
        }

        if (state.shaderPacks.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No shader packs installed in shaderpacks/.", color = style.mutedText)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.shaderPacks, key = { it.fileName }) { shader ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (shader.enabled) style.primary.copy(alpha = 0.14f) else style.background.copy(alpha = 0.45f))
                            .border(1.dp, if (shader.enabled) style.primary else style.subtleStrokeColor, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(style.cardBase),
                            contentAlignment = Alignment.Center
                        ) {
                            if (shader.previewCachePath != null && File(shader.previewCachePath).exists()) {
                                AsyncImage(
                                    model = File(shader.previewCachePath),
                                    contentDescription = shader.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.WbSunny, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(26.dp))
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(shader.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = style.text)
                                if (shader.enabled) StatusPill("ACTIVE", Color(0xFF34D399))
                            }
                            Text(shader.rendererRequirement, style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                            shader.compatibilityWarning?.let { w ->
                                Text(w, style = MaterialTheme.typography.labelSmall, color = Color(0xFFFBBF24))
                            }
                            Text("${shader.fileName} • ${formatBytes(shader.sizeBytes)}", style = MaterialTheme.typography.labelSmall, color = style.mutedText)
                        }

                        Switch(checked = shader.enabled, onCheckedChange = { onToggleEnabled(shader.fileName, it) })
                        IconButton(onClick = { onExportShader(shader) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.FileDownload, contentDescription = "Export shader", tint = style.secondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onDeleteShader(shader) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove shader", tint = Color(0xFFFB7185), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB 3: DEDICATED WORLD MANAGER PANE
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorldManagerPane(
    worlds: List<ManagedWorldItem>,
    onImportWorldZip: () -> Unit,
    onImportWorldFolder: () -> Unit,
    onOpenWorldFolder: (ManagedWorldItem) -> Unit,
    onRenameWorld: (ManagedWorldItem) -> Unit,
    onDuplicateWorld: (ManagedWorldItem) -> Unit,
    onBackupWorld: (ManagedWorldItem) -> Unit,
    onExportWorld: (ManagedWorldItem) -> Unit,
    onDeleteWorld: (ManagedWorldItem) -> Unit
) {
    val style = LocalDraevxStyle.current
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US) }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Singleplayer Worlds (saves/)", style = MaterialTheme.typography.titleMedium, color = style.text)
                Text("Import ZIP or world folders, back up, restore, duplicate, export, or open world files.", style = MaterialTheme.typography.bodySmall, color = style.mutedText)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onImportWorldFolder,
                    modifier = Modifier.testTag("import_world_folder_btn")
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import Folder")
                }
                Button(
                    onClick = onImportWorldZip,
                    colors = ButtonDefaults.buttonColors(containerColor = style.button),
                    modifier = Modifier.testTag("import_world_zip_btn")
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import / Restore ZIP")
                }
            }
        }

        if (worlds.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No saved worlds in saves/. Create a world in Minecraft or import a world ZIP/folder above.", color = style.mutedText)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(worlds, key = { it.folderName }) { world ->
                    Surface(
                        color = style.background.copy(alpha = 0.48f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, style.subtleStrokeColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(style.cardBase),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (world.iconPath != null && File(world.iconPath).exists()) {
                                        AsyncImage(
                                            model = File(world.iconPath),
                                            contentDescription = world.displayName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Default.Public, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(28.dp))
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(world.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = style.text)
                                        if (world.gameVersion.isNotBlank()) {
                                            StatusPill("MC ${world.gameVersion}", style.primary)
                                        }
                                        if (world.datapackCount > 0) {
                                            StatusPill("${world.datapackCount} datapack(s)", style.secondary)
                                        }
                                    }
                                    Text(
                                        "Folder: saves/${world.folderName}  •  ${formatBytes(world.sizeBytes)}  •  Modified ${dateFmt.format(Date(world.lastModifiedMillis))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = style.mutedText
                                    )
                                }
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(onClick = { onOpenWorldFolder(world) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Icon(Icons.Default.FolderOpen, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open Folder", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(onClick = { onRenameWorld(world) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Icon(Icons.Default.DriveFileRenameOutline, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Rename", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(onClick = { onDuplicateWorld(world) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Duplicate", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(onClick = { onBackupWorld(world) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Icon(Icons.Default.Archive, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Backup", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(onClick = { onExportWorld(world) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Icon(Icons.Default.FileDownload, null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Export ZIP", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = { onDeleteWorld(world) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.55f))
                                ) {
                                    Icon(Icons.Default.Delete, null, tint = Color(0xFFFB7185), modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFB7185))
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
// SMART AUTOMATIC IMPORT REVIEW & FINAL INSTALLATION SUMMARY DIALOG
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartImportReviewDialog(
    instanceName: String,
    mcVersion: String,
    loaderType: String,
    items: List<InspectedImportItem>,
    onChangeType: (String, DetectedImportType) -> Unit,
    onRemoveItem: (String) -> Unit,
    onCancel: () -> Unit,
    onConfirm: (includeIncompatibleMods: Boolean, overwriteExisting: Boolean) -> Unit
) {
    val style = LocalDraevxStyle.current
    var includeIncompatible by remember { mutableStateOf(false) }
    var overwriteExisting by remember { mutableStateOf(false) }

    val hasIncompatible = items.any { it.resolvedType == DetectedImportType.MOD && !it.isCompatible }
    val hasDuplicates = items.any { it.isDuplicate }
    val hasAmbiguous = items.any { it.resolvedType == DetectedImportType.AMBIGUOUS }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Import Review → $instanceName ($mcVersion $loaderType)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Verify destination folders and compatibility warnings before copying files into this isolated instance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = style.mutedText
                )
                LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items, key = { it.tempFilePath }) { item ->
                        Surface(
                            color = style.background.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    !item.isZipSafe || item.resolvedType == DetectedImportType.INVALID -> Color(0xFFFB7185)
                                    !item.isCompatible || item.warnings.isNotEmpty() -> Color(0xFFFBBF24)
                                    else -> Color(0xFF34D399).copy(alpha = 0.55f)
                                }
                            )
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.displayName, style = MaterialTheme.typography.labelLarge, color = style.text)
                                        Text(
                                            "${item.originalFileName} (${formatBytes(item.fileSizeBytes)}) → ${item.resolvedType.targetFolder.ifBlank { "Choose type" }}/",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = style.mutedText
                                        )
                                    }
                                    IconButton(onClick = { onRemoveItem(item.tempFilePath) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove from import", tint = style.mutedText, modifier = Modifier.size(16.dp))
                                    }
                                }

                                // Allow user to choose type when detection is ambiguous
                                if (item.detectedType == DetectedImportType.AMBIGUOUS && item.isZipSafe) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        listOf(
                                            DetectedImportType.RESOURCE_PACK,
                                            DetectedImportType.SHADER_PACK,
                                            DetectedImportType.WORLD,
                                            DetectedImportType.MODPACK
                                        ).forEach { choice ->
                                            FilterChip(
                                                selected = item.resolvedType == choice,
                                                onClick = { onChangeType(item.tempFilePath, choice) },
                                                label = { Text(choice.label, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                }

                                item.infoNotes.forEach { note ->
                                    Text("• $note", style = MaterialTheme.typography.labelSmall, color = Color(0xFF34D399))
                                }
                                item.warnings.forEach { warn ->
                                    Text("⚠ $warn", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFBBF24))
                                }
                            }
                        }
                    }
                }

                if (hasIncompatible) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeIncompatible, onCheckedChange = { includeIncompatible = it })
                        Text(
                            "Install incompatible mods anyway (not recommended — skipped by default)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFBBF24)
                        )
                    }
                }
                if (hasDuplicates) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = overwriteExisting, onCheckedChange = { overwriteExisting = it })
                        Text(
                            "Overwrite existing duplicate files (unchecked keeps existing files safe)",
                            style = MaterialTheme.typography.labelSmall,
                            color = style.text
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(includeIncompatible, overwriteExisting) },
                enabled = !hasAmbiguous
            ) {
                Text("Install Into Instance")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}
