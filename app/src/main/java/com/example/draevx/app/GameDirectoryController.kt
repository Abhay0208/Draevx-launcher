package com.example.draevx.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.draevx.core.database.DraevxDatabase
import com.example.draevx.core.database.InstalledModEntity
import com.example.draevx.core.database.MinecraftInstanceEntity
import com.example.draevx.core.security.SafeArchiveExtractor
import com.example.draevx.core.storage.StorageAnalyzer
import com.example.draevx.engine.files.DetectedImportType
import com.example.draevx.engine.files.FileSortField
import com.example.draevx.engine.files.FileTypeFilter
import com.example.draevx.engine.files.GameDirectoryEngine
import com.example.draevx.engine.files.GameFileEntry
import com.example.draevx.engine.files.ImportExecutionSummary
import com.example.draevx.engine.files.InspectedImportItem
import com.example.draevx.engine.files.ManagedWorldItem
import com.example.draevx.engine.files.MinecraftDirectoryRegistry
import com.example.draevx.engine.files.MinecraftImportInspector
import com.example.draevx.engine.files.ResourcePackItem
import com.example.draevx.engine.files.ResourcePackManager
import com.example.draevx.engine.files.ShaderPackItem
import com.example.draevx.engine.files.ShaderPackManager
import com.example.draevx.engine.files.WorldManagerEngine
import com.example.draevx.engine.minecraft.MinecraftLaunchEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class ClipboardOperation { NONE, COPY, MOVE }

data class GameDirectoryUiState(
    val instanceId: String = "",
    val instanceName: String = "",
    val mcVersion: String = "",
    val loaderType: String = "Vanilla",
    val renderer: String = "GL4ES",
    val rootPath: String = "",
    val currentRelativeDir: String = "",
    val searchQuery: String = "",
    val sortField: FileSortField = FileSortField.NAME,
    val sortAscending: Boolean = true,
    val typeFilter: FileTypeFilter = FileTypeFilter.ALL,
    val entries: List<GameFileEntry> = emptyList(),
    val selectedRelativePaths: Set<String> = emptySet(),
    val clipboardPaths: List<String> = emptyList(),
    val clipboardOp: ClipboardOperation = ClipboardOperation.NONE,
    val resourcePacks: List<ResourcePackItem> = emptyList(),
    val shaderPacks: List<ShaderPackItem> = emptyList(),
    val worlds: List<ManagedWorldItem> = emptyList(),
    val pendingImports: List<InspectedImportItem> = emptyList(),
    val worldOverwritePrompt: Pair<File, String>? = null, // tempZip to existingWorldName
    val isBusy: Boolean = false,
    val lastMessage: String? = null
)

class GameDirectoryController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val db: DraevxDatabase,
    private val storageAnalyzer: StorageAnalyzer,
    private val launchEngine: MinecraftLaunchEngine,
    private val onToast: (String) -> Unit,
    private val onInstanceDataChanged: (String) -> Unit
) {
    private val _state = MutableStateFlow(GameDirectoryUiState())
    val state: StateFlow<GameDirectoryUiState> = _state.asStateFlow()

    private var currentInstance: MinecraftInstanceEntity? = null

    private fun activeRoot(): File? {
        val inst = currentInstance ?: return null
        return launchEngine.getInstanceDir(inst.id, inst.customGameDir)
    }

    fun openInstance(instance: MinecraftInstanceEntity, initialRelativeDir: String = "") {
        currentInstance = instance
        val root = launchEngine.getInstanceDir(instance.id, instance.customGameDir)
        MinecraftDirectoryRegistry.ensureCompatibleStructure(root, instance.loaderType)
        _state.value = _state.value.copy(
            instanceId = instance.id,
            instanceName = instance.name,
            mcVersion = instance.mcVersion,
            loaderType = instance.loaderType,
            renderer = instance.renderer,
            rootPath = root.absolutePath,
            currentRelativeDir = initialRelativeDir.trim('/'),
            selectedRelativePaths = emptySet(),
            searchQuery = ""
        )
        refreshAll()
    }

    fun navigateTo(relativeDir: String) {
        _state.value = _state.value.copy(
            currentRelativeDir = relativeDir.trim('/'),
            selectedRelativePaths = emptySet(),
            searchQuery = ""
        )
        refreshFileListing()
    }

    fun navigateUp() {
        val cur = _state.value.currentRelativeDir
        if (cur.isBlank()) return
        val parent = cur.substringBeforeLast('/', "")
        navigateTo(parent)
    }

    fun setSearchQuery(q: String) {
        _state.value = _state.value.copy(searchQuery = q)
        refreshFileListing()
    }

    fun setSort(field: FileSortField, ascending: Boolean) {
        _state.value = _state.value.copy(sortField = field, sortAscending = ascending)
        refreshFileListing()
    }

    fun setFilter(filter: FileTypeFilter) {
        _state.value = _state.value.copy(typeFilter = filter)
        refreshFileListing()
    }

    fun toggleSelection(relativePath: String) {
        val cur = _state.value.selectedRelativePaths
        val next = if (relativePath in cur) cur - relativePath else cur + relativePath
        _state.value = _state.value.copy(selectedRelativePaths = next)
    }

    fun clearSelection() {
        _state.value = _state.value.copy(selectedRelativePaths = emptySet())
    }

    fun selectAllVisible() {
        _state.value = _state.value.copy(selectedRelativePaths = _state.value.entries.map { it.relativePath }.toSet())
    }

    fun stageClipboard(op: ClipboardOperation) {
        val sel = _state.value.selectedRelativePaths.toList()
        if (sel.isEmpty()) return
        _state.value = _state.value.copy(
            clipboardPaths = sel,
            clipboardOp = op,
            selectedRelativePaths = emptySet()
        )
        onToast("${sel.size} item(s) ready to ${if (op == ClipboardOperation.COPY) "copy" else "move"}. Navigate to destination and tap Paste.")
    }

    fun clearClipboard() {
        _state.value = _state.value.copy(clipboardPaths = emptyList(), clipboardOp = ClipboardOperation.NONE)
    }

    fun pasteClipboard(allowOverwrite: Boolean = false) {
        val root = activeRoot() ?: return
        val st = _state.value
        if (st.clipboardPaths.isEmpty() || st.clipboardOp == ClipboardOperation.NONE) return
        scope.launch(Dispatchers.IO) {
            val res = when (st.clipboardOp) {
                ClipboardOperation.COPY -> GameDirectoryEngine.copyEntries(root, st.clipboardPaths, st.currentRelativeDir, allowOverwrite)
                ClipboardOperation.MOVE -> GameDirectoryEngine.moveEntries(root, st.clipboardPaths, st.currentRelativeDir, allowOverwrite)
                ClipboardOperation.NONE -> Result.success(0)
            }
            res.onSuccess { count ->
                _state.value = _state.value.copy(clipboardPaths = emptyList(), clipboardOp = ClipboardOperation.NONE)
                onToast("${if (st.clipboardOp == ClipboardOperation.COPY) "Copied" else "Moved"} $count item(s)")
                refreshAll()
                onInstanceDataChanged(st.instanceId)
            }.onFailure { err ->
                onToast(err.message ?: "Paste failed")
            }
        }
    }

    fun createFolder(name: String) {
        val root = activeRoot() ?: return
        val parentRel = _state.value.currentRelativeDir
        scope.launch(Dispatchers.IO) {
            GameDirectoryEngine.createFolder(root, parentRel, name).onSuccess {
                onToast("Created folder '${it.name}'")
                refreshAll()
            }.onFailure { onToast(it.message ?: "Could not create folder") }
        }
    }

    fun ensureAndOpenKnownFolder(folderName: String) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            val dir = SafeArchiveExtractor.resolveConfinedFile(root, folderName)
            if (!dir.exists()) dir.mkdirs()
            withContext(Dispatchers.Main) {
                navigateTo(folderName)
            }
        }
    }

    fun renameEntry(relativePath: String, newName: String) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            GameDirectoryEngine.renameEntry(root, relativePath, newName).onSuccess {
                onToast("Renamed to '${it.name}'")
                refreshAll()
                onInstanceDataChanged(_state.value.instanceId)
            }.onFailure { onToast(it.message ?: "Rename failed") }
        }
    }

    fun deleteEntries(relativePaths: List<String>) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            GameDirectoryEngine.deleteEntries(root, relativePaths).onSuccess { count ->
                _state.value = _state.value.copy(selectedRelativePaths = emptySet())
                syncModsTableWithDisk()
                onToast("Deleted $count item(s)")
                refreshAll()
                onInstanceDataChanged(_state.value.instanceId)
            }.onFailure { onToast(it.message ?: "Delete failed") }
        }
    }

    fun exportEntryToUri(relativePath: String, targetUri: Uri) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    GameDirectoryEngine.exportEntryToOutputStream(root, relativePath, out).getOrThrow()
                } ?: error("Cannot write to selected destination")
            }.onSuccess {
                onToast("Exported successfully")
            }.onFailure { onToast("Export failed: ${it.message}") }
        }
    }

    /**
     * Attempts to hand off the instance directory or a specific file inside it to an external Android
     * file manager via FileProvider; returns false if no external handler accepts it (so integrated browser remains active).
     */
    fun openInExternalFileManager(relativePath: String = ""): Boolean {
        val root = activeRoot() ?: return false
        return runCatching {
            val target = GameDirectoryEngine.resolveInsideRoot(root, relativePath)
            val authority = "${context.packageName}.fileprovider"
            if (target.isFile) {
                val uri = FileProvider.getUriForFile(context, authority, target)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "Open ${target.name}"))
                true
            } else {
                // Most Android file managers cannot browse app-private filesDir directly; try Documents UI gracefully
                val sampleFile = target.listFiles()?.firstOrNull { it.isFile }
                if (sampleFile != null) {
                    val uri = FileProvider.getUriForFile(context, authority, sampleFile)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "*/*"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share from ${target.name}"))
                    true
                } else {
                    onToast("Using DRAEVX Integrated File Manager for private Android scoped storage (${target.name}).")
                    false
                }
            }
        }.getOrElse {
            onToast("External file manager unavailable for app-private storage — using DRAEVX Integrated File Manager.")
            false
        }
    }

    // =========================================================================
    // SMART AUTOMATIC IMPORT INSPECTION & EXECUTION
    // =========================================================================

    fun inspectImportUris(uris: List<Uri>, forcedType: DetectedImportType? = null) {
        val inst = currentInstance ?: return
        val root = activeRoot() ?: return
        if (uris.isEmpty()) return

        scope.launch(Dispatchers.IO) {
            _state.value = _state.value.copy(isBusy = true)
            val stagingDir = File(context.cacheDir, "import_staging").apply { mkdirs() }
            val existingMods = File(root, "mods").listFiles()?.map { it.name }?.toSet().orEmpty()
            val existingWorlds = File(root, "saves").listFiles()?.filter { it.isDirectory }?.map { it.name }?.toSet().orEmpty()

            val inspected = uris.mapNotNull { uri ->
                runCatching {
                    val origName = queryDisplayName(uri) ?: "imported_${System.currentTimeMillis()}.zip"
                    val tempFile = File(stagingDir, "${UUID.randomUUID().toString().take(8)}_$origName")
                    context.contentResolver.openInputStream(uri)?.use { inp ->
                        tempFile.outputStream().buffered().use { inp.copyTo(it) }
                    } ?: error("Unreadable file")

                    val base = MinecraftImportInspector.inspectFile(
                        file = tempFile,
                        originalFileName = origName,
                        instanceMcVersion = inst.mcVersion,
                        instanceLoader = inst.loaderType,
                        instanceRenderer = inst.renderer,
                        existingModFiles = existingMods,
                        existingWorldNames = existingWorlds
                    )
                    if (forcedType != null && base.isZipSafe && base.detectedType != DetectedImportType.INVALID) {
                        base.copy(resolvedType = forcedType)
                    } else {
                        base
                    }
                }.getOrNull()
            }

            _state.value = _state.value.copy(
                pendingImports = _state.value.pendingImports + inspected,
                isBusy = false
            )
            if (inspected.isEmpty()) {
                onToast("Could not read selected file(s).")
            }
        }
    }

    fun updatePendingImportType(tempFilePath: String, chosenType: DetectedImportType) {
        _state.value = _state.value.copy(
            pendingImports = _state.value.pendingImports.map {
                if (it.tempFilePath == tempFilePath) it.copy(resolvedType = chosenType) else it
            }
        )
    }

    fun removePendingImport(tempFilePath: String) {
        runCatching { File(tempFilePath).delete() }
        _state.value = _state.value.copy(
            pendingImports = _state.value.pendingImports.filterNot { it.tempFilePath == tempFilePath }
        )
    }

    fun clearPendingImports() {
        _state.value.pendingImports.forEach { runCatching { File(it.tempFilePath).delete() } }
        _state.value = _state.value.copy(pendingImports = emptyList())
    }

    /**
     * Installs inspected items into the strictly isolated selected instance directory.
     * Incompatible mods are skipped unless `includeIncompatibleMods` is explicitly confirmed by the user.
     */
    fun confirmPendingImports(
        includeIncompatibleMods: Boolean = false,
        overwriteExistingFiles: Boolean = false
    ) {
        val inst = currentInstance ?: return
        val root = activeRoot() ?: return
        val items = _state.value.pendingImports
        if (items.isEmpty()) return

        scope.launch(Dispatchers.IO) {
            _state.value = _state.value.copy(isBusy = true)
            var installed = 0
            var skipped = 0
            val details = mutableListOf<String>()

            items.forEach { item ->
                val srcFile = File(item.tempFilePath)
                if (!srcFile.exists() || !item.isZipSafe || item.resolvedType == DetectedImportType.INVALID || item.resolvedType == DetectedImportType.AMBIGUOUS) {
                    skipped++
                    details.add("Skipped '${item.originalFileName}' (${item.resolvedType.label})")
                    runCatching { srcFile.delete() }
                    return@forEach
                }

                if (item.resolvedType == DetectedImportType.MOD && !item.isCompatible && !includeIncompatibleMods) {
                    skipped++
                    details.add("Blocked incompatible mod '${item.displayName}'")
                    runCatching { srcFile.delete() }
                    return@forEach
                }

                runCatching {
                    when (item.resolvedType) {
                        DetectedImportType.MOD -> {
                            val modsDir = File(root, "mods").apply { mkdirs() }
                            val safeName = GameDirectoryEngine.sanitizeFileName(item.originalFileName)
                            val dst = SafeArchiveExtractor.resolveConfinedFile(modsDir, safeName)
                            if (dst.exists() && !overwriteExistingFiles) {
                                error("Duplicate mod '${dst.name}' skipped")
                            }
                            srcFile.copyTo(dst, overwrite = true)
                            db.installedModDao().upsert(
                                InstalledModEntity(
                                    id = "local_${inst.id}_${dst.name.hashCode()}",
                                    instanceId = inst.id,
                                    projectId = item.modId.ifBlank { dst.nameWithoutExtension },
                                    slug = item.modId.ifBlank { dst.nameWithoutExtension },
                                    name = item.displayName,
                                    versionNumber = item.versionString.ifBlank { "Local" },
                                    fileName = dst.name,
                                    localPath = dst.absolutePath,
                                    mcVersion = item.detectedMcVersion.ifBlank { inst.mcVersion },
                                    loader = item.detectedLoader.ifBlank { inst.loaderType },
                                    author = "Local Import",
                                    description = "Imported via DRAEVX Game Directory Manager",
                                    enabled = true,
                                    fileSizeBytes = dst.length()
                                )
                            )
                            installed++
                            details.add("Installed mod '${item.displayName}' → mods/")
                        }
                        DetectedImportType.RESOURCE_PACK -> {
                            val dir = File(root, "resourcepacks").apply { mkdirs() }
                            val safeName = GameDirectoryEngine.sanitizeFileName(item.originalFileName)
                            val dst = SafeArchiveExtractor.resolveConfinedFile(dir, safeName)
                            if (dst.exists() && !overwriteExistingFiles) error("Resource pack '${dst.name}' already exists")
                            srcFile.copyTo(dst, overwrite = true)
                            installed++
                            details.add("Installed resource pack '${item.displayName}' → resourcepacks/")
                        }
                        DetectedImportType.SHADER_PACK -> {
                            val dir = File(root, "shaderpacks").apply { mkdirs() }
                            val safeName = GameDirectoryEngine.sanitizeFileName(item.originalFileName)
                            val dst = SafeArchiveExtractor.resolveConfinedFile(dir, safeName)
                            if (dst.exists() && !overwriteExistingFiles) error("Shader pack '${dst.name}' already exists")
                            srcFile.copyTo(dst, overwrite = true)
                            installed++
                            details.add("Installed shader pack '${item.displayName}' → shaderpacks/")
                        }
                        DetectedImportType.WORLD -> {
                            val res = WorldManagerEngine.importWorldZip(
                                zipFile = srcFile,
                                instanceDir = root,
                                preferredFolderName = item.conflictTargetName.ifBlank { item.displayName },
                                overwriteExisting = overwriteExistingFiles
                            )
                            if (res.isSuccess) {
                                installed++
                                details.add("Imported world '${res.getOrThrow().name}' → saves/")
                            } else {
                                val msg = res.exceptionOrNull()?.message.orEmpty()
                                if (msg.startsWith("WORLD_EXISTS:")) {
                                    // Preserve existing world safely by allocating a unique non-destructive folder name
                                    val uniqueName = WorldManagerEngine.allocateUniqueDir(
                                        File(root, "saves").apply { mkdirs() },
                                        msg.removePrefix("WORLD_EXISTS:")
                                    ).name
                                    val retry = WorldManagerEngine.importWorldZip(srcFile, root, uniqueName, overwriteExisting = false).getOrThrow()
                                    installed++
                                    details.add("Imported world as '${retry.name}' (preserved existing world)")
                                } else {
                                    throw res.exceptionOrNull()!!
                                }
                            }
                        }
                        DetectedImportType.MODPACK -> {
                            val packsDir = File(root, "modpacks").apply { mkdirs() }
                            val safeName = GameDirectoryEngine.sanitizeFileName(item.originalFileName)
                            val dst = SafeArchiveExtractor.resolveConfinedFile(packsDir, safeName)
                            srcFile.copyTo(dst, overwrite = overwriteExistingFiles)
                            installed++
                            details.add("Saved modpack archive '${dst.name}' → modpacks/")
                        }
                        else -> skipped++
                    }
                }.onFailure { err ->
                    skipped++
                    details.add("Failed '${item.originalFileName}': ${err.message}")
                }
                runCatching { srcFile.delete() }
            }

            _state.value = _state.value.copy(
                pendingImports = emptyList(),
                isBusy = false,
                lastMessage = "Imported $installed item(s)" + if (skipped > 0) ", skipped $skipped" else ""
            )
            onToast("Imported $installed item(s)" + if (skipped > 0) " ($skipped skipped)" else "")
            refreshAll()
            onInstanceDataChanged(inst.id)
        }
    }

    // =========================================================================
    // RESOURCE PACK & SHADER PACK CONFIG ACTIONS
    // =========================================================================

    fun setResourcePackEnabled(fileName: String, enabled: Boolean) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            ResourcePackManager.setPackEnabled(root, fileName, enabled)
            refreshResourcePacks()
            onToast("${if (enabled) "Enabled" else "Disabled"} resource pack '$fileName' in options.txt")
        }
    }

    fun moveResourcePackPriority(fileName: String, higherPriority: Boolean) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            ResourcePackManager.movePackPriority(root, fileName, higherPriority)
            refreshResourcePacks()
        }
    }

    fun deleteResourcePack(fileName: String) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            ResourcePackManager.setPackEnabled(root, fileName, false)
            GameDirectoryEngine.deleteEntries(root, listOf("resourcepacks/$fileName"))
            refreshAll()
            onInstanceDataChanged(_state.value.instanceId)
            onToast("Removed resource pack '$fileName'")
        }
    }

    fun setShaderPackEnabled(fileName: String, enabled: Boolean) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            ShaderPackManager.setActiveShaderPack(root, if (enabled) fileName else null)
            refreshShaderPacks()
            onToast(if (enabled) "Selected shader '$fileName' in config/iris.properties" else "Disabled active shader pack")
        }
    }

    fun deleteShaderPack(fileName: String) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            if (ShaderPackManager.getActiveShaderPackName(root).equals(fileName, ignoreCase = true)) {
                ShaderPackManager.setActiveShaderPack(root, null)
            }
            GameDirectoryEngine.deleteEntries(root, listOf("shaderpacks/$fileName"))
            refreshAll()
            onInstanceDataChanged(_state.value.instanceId)
            onToast("Removed shader pack '$fileName'")
        }
    }

    // =========================================================================
    // WORLD MANAGER ACTIONS
    // =========================================================================

    fun renameWorld(folderName: String, newName: String) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            WorldManagerEngine.renameWorldSafely(root, folderName, newName).onSuccess {
                onToast("Renamed world to '${it.name}'")
                refreshAll()
                onInstanceDataChanged(_state.value.instanceId)
            }.onFailure { onToast(it.message ?: "Rename failed") }
        }
    }

    fun duplicateWorld(folderName: String) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            WorldManagerEngine.duplicateWorld(root, folderName).onSuccess {
                onToast("Duplicated world as '${it.name}'")
                refreshAll()
                onInstanceDataChanged(_state.value.instanceId)
            }.onFailure { onToast(it.message ?: "Duplicate failed") }
        }
    }

    fun backupWorld(folderName: String) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            WorldManagerEngine.backupWorldToFile(root, folderName, storageAnalyzer.backupsDir).onSuccess {
                onToast("Backed up '$folderName' → backups/${it.name}")
                onInstanceDataChanged(_state.value.instanceId)
            }.onFailure { onToast(it.message ?: "Backup failed") }
        }
    }

    fun exportWorldToUri(folderName: String, targetUri: Uri) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    WorldManagerEngine.exportWorldToStream(root, folderName, out).getOrThrow()
                } ?: error("Unable to open output stream")
            }.onSuccess {
                onToast("Exported world '$folderName' as ZIP")
            }.onFailure { onToast("Export failed: ${it.message}") }
        }
    }

    fun restoreOrImportWorldZipUri(uri: Uri) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            val stagingDir = File(context.cacheDir, "world_staging").apply { mkdirs() }
            val origName = queryDisplayName(uri) ?: "world_import.zip"
            val tempZip = File(stagingDir, "${UUID.randomUUID().toString().take(8)}_$origName")
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { inp ->
                    tempZip.outputStream().buffered().use { inp.copyTo(it) }
                } ?: error("Cannot read ZIP file")
            }.onFailure {
                onToast("Could not read world ZIP: ${it.message}")
                return@launch
            }

            val res = WorldManagerEngine.importWorldZip(tempZip, root, overwriteExisting = false)
            if (res.isSuccess) {
                runCatching { tempZip.delete() }
                onToast("Imported world '${res.getOrThrow().name}'")
                refreshAll()
                onInstanceDataChanged(_state.value.instanceId)
            } else {
                val msg = res.exceptionOrNull()?.message.orEmpty()
                if (msg.startsWith("WORLD_EXISTS:")) {
                    val conflictName = msg.removePrefix("WORLD_EXISTS:")
                    _state.value = _state.value.copy(worldOverwritePrompt = tempZip to conflictName)
                } else {
                    runCatching { tempZip.delete() }
                    onToast(msg.ifBlank { "World import failed" })
                }
            }
        }
    }

    fun resolveWorldOverwrite(overwriteExisting: Boolean) {
        val prompt = _state.value.worldOverwritePrompt ?: return
        val root = activeRoot() ?: return
        _state.value = _state.value.copy(worldOverwritePrompt = null)
        scope.launch(Dispatchers.IO) {
            val (tempZip, conflictName) = prompt
            val targetName = if (overwriteExisting) {
                conflictName
            } else {
                WorldManagerEngine.allocateUniqueDir(File(root, "saves").apply { mkdirs() }, conflictName).name
            }
            WorldManagerEngine.importWorldZip(tempZip, root, targetName, overwriteExisting = overwriteExisting)
                .onSuccess {
                    onToast("Restored world '${it.name}'")
                    refreshAll()
                    onInstanceDataChanged(_state.value.instanceId)
                }
                .onFailure { onToast("Restore failed: ${it.message}") }
            runCatching { tempZip.delete() }
        }
    }

    fun cancelWorldOverwritePrompt() {
        _state.value.worldOverwritePrompt?.first?.let { runCatching { it.delete() } }
        _state.value = _state.value.copy(worldOverwritePrompt = null)
    }

    /**
     * Imports a Minecraft world folder chosen via Android's SAF OpenDocumentTree without broad storage permissions.
     */
    fun importWorldFolderTreeUri(treeUri: Uri) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            _state.value = _state.value.copy(isBusy = true)
            runCatching {
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val folderName = rootDocId.substringAfterLast('/').substringAfterLast(':').ifBlank { "ImportedWorld" }
                val savesDir = File(root, "saves").apply { mkdirs() }
                val tempStage = File(context.cacheDir, "world_tree_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }

                copySafTreeRecursive(treeUri, rootDocId, tempStage)
                require(File(tempStage, "level.dat").exists()) {
                    tempStage.deleteRecursively()
                    "Selected folder is not a valid Minecraft world (missing level.dat)."
                }
                val dst = WorldManagerEngine.allocateUniqueDir(savesDir, GameDirectoryEngine.sanitizeFileName(folderName))
                tempStage.copyRecursively(dst, overwrite = false)
                tempStage.deleteRecursively()
                dst
            }.onSuccess { importedDir ->
                onToast("Imported world folder '${importedDir.name}'")
                refreshAll()
                onInstanceDataChanged(_state.value.instanceId)
            }.onFailure { err ->
                onToast(err.message ?: "World folder import failed")
            }
            _state.value = _state.value.copy(isBusy = false)
        }
    }

    private fun copySafTreeRecursive(treeUri: Uri, parentDocId: String, destDir: File) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val docId = cursor.getString(0) ?: continue
                val name = cursor.getString(1) ?: continue
                val mime = cursor.getString(2) ?: ""
                val safeTarget = SafeArchiveExtractor.resolveConfinedFile(destDir, name)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    safeTarget.mkdirs()
                    copySafTreeRecursive(treeUri, docId, safeTarget)
                } else {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    context.contentResolver.openInputStream(docUri)?.use { inp ->
                        safeTarget.outputStream().buffered().use { inp.copyTo(it) }
                    }
                }
            }
        }
    }

    fun deleteWorld(folderName: String) {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            WorldManagerEngine.deleteWorldSafely(root, folderName).onSuccess {
                onToast("Deleted world '$folderName'")
                refreshAll()
                onInstanceDataChanged(_state.value.instanceId)
            }.onFailure { onToast(it.message ?: "Delete failed") }
        }
    }

    // =========================================================================
    // REFRESH & SYNC HELPERS
    // =========================================================================

    fun refreshAll() {
        refreshFileListing()
        refreshResourcePacks()
        refreshShaderPacks()
        refreshWorlds()
    }

    private fun refreshFileListing() {
        val root = activeRoot() ?: return
        val st = _state.value
        scope.launch(Dispatchers.IO) {
            val list = GameDirectoryEngine.listDirectory(
                instanceRoot = root,
                relativeDir = st.currentRelativeDir,
                query = st.searchQuery,
                sortField = st.sortField,
                ascending = st.sortAscending,
                typeFilter = st.typeFilter
            ).getOrDefault(emptyList())
            _state.value = _state.value.copy(entries = list)
        }
    }

    private fun refreshResourcePacks() {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            val cache = File(storageAnalyzer.thumbnailsDir, "pack_icons")
            val packs = ResourcePackManager.scanResourcePacks(root, cache)
            _state.value = _state.value.copy(resourcePacks = packs)
        }
    }

    private fun refreshShaderPacks() {
        val inst = currentInstance ?: return
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            val cache = File(storageAnalyzer.thumbnailsDir, "shader_icons")
            val shaders = ShaderPackManager.scanShaderPacks(root, inst.mcVersion, inst.loaderType, inst.renderer, cache)
            _state.value = _state.value.copy(shaderPacks = shaders)
        }
    }

    private fun refreshWorlds() {
        val root = activeRoot() ?: return
        scope.launch(Dispatchers.IO) {
            val worlds = WorldManagerEngine.scanWorlds(root)
            _state.value = _state.value.copy(worlds = worlds)
        }
    }

    private suspend fun syncModsTableWithDisk() {
        val inst = currentInstance ?: return
        val mods = db.installedModDao().getForInstance(inst.id)
        mods.forEach { m ->
            if (!File(m.localPath).exists()) {
                db.installedModDao().deleteById(m.id)
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }
}
