package com.example.draevx.engine.files

import com.example.draevx.core.security.SafeArchiveExtractor
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

// =============================================================================
// 1. MINECRAFT DIRECTORY STRUCTURE & FILE MANAGER MODELS
// =============================================================================

enum class FileSortField { NAME, DATE, SIZE }

enum class FileTypeFilter(val label: String) {
    ALL("All"),
    FOLDERS("Folders"),
    MODS("Mods (.jar)"),
    PACKS("Packs (.zip)"),
    CONFIGS("Configs"),
    IMAGES("Images"),
    LOGS("Logs")
}

data class KnownMinecraftPathSpec(
    val name: String,
    val purpose: String,
    val isDirectory: Boolean,
    val isSharedGlobal: Boolean = false,
    val requiresModLoader: Boolean = false,
    val categoryTag: String
)

data class GameFileEntry(
    val name: String,
    val relativePath: String,
    val absolutePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val extension: String,
    val purposeHint: String = "",
    val childCount: Int = 0
)

enum class DetectedImportType(val label: String, val targetFolder: String) {
    MOD("Minecraft Mod", "mods"),
    RESOURCE_PACK("Resource Pack", "resourcepacks"),
    SHADER_PACK("Shader Pack", "shaderpacks"),
    WORLD("Minecraft World", "saves"),
    MODPACK("Modpack Archive", "modpacks"),
    AMBIGUOUS("Unknown / Choose Type", ""),
    INVALID("Invalid / Unsafe File", "")
}

data class InspectedImportItem(
    val tempFilePath: String,
    val originalFileName: String,
    val fileSizeBytes: Long,
    val detectedType: DetectedImportType,
    val resolvedType: DetectedImportType = detectedType,
    val displayName: String,
    val modId: String = "",
    val versionString: String = "",
    val detectedLoader: String = "",
    val detectedMcVersion: String = "",
    val requiredDependencies: List<String> = emptyList(),
    val isDuplicate: Boolean = false,
    val isCompatible: Boolean = true,
    val isZipSafe: Boolean = true,
    val conflictTargetName: String = "",
    val warnings: List<String> = emptyList(),
    val infoNotes: List<String> = emptyList()
)

data class ResourcePackItem(
    val fileName: String,
    val absolutePath: String,
    val displayName: String,
    val description: String,
    val packFormat: Int?,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val iconCachePath: String?,
    val enabled: Boolean,
    val priorityIndex: Int
)

data class ShaderPackItem(
    val fileName: String,
    val absolutePath: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val previewCachePath: String?,
    val enabled: Boolean,
    val compatibilitySummary: String,
    val compatibilityWarning: String?,
    val rendererRequirement: String
)

data class ManagedWorldItem(
    val folderName: String,
    val absolutePath: String,
    val displayName: String,
    val gameVersion: String,
    val iconPath: String?,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val hasLevelDat: Boolean,
    val datapackCount: Int
)

data class ImportExecutionSummary(
    val installedCount: Int,
    val skippedCount: Int,
    val details: List<String>
)

// =============================================================================
// 2. OFFICIAL MINECRAFT DIRECTORY REGISTRY
// =============================================================================

object MinecraftDirectoryRegistry {

    val KNOWN_ENTRIES: List<KnownMinecraftPathSpec> = listOf(
        KnownMinecraftPathSpec("mods", "Minecraft mods (.jar)", true, requiresModLoader = true, categoryTag = "Mods"),
        KnownMinecraftPathSpec("resourcepacks", "Resource packs (.zip / folder)", true, categoryTag = "Packs"),
        KnownMinecraftPathSpec("shaderpacks", "Shader packs (.zip)", true, categoryTag = "Shaders"),
        KnownMinecraftPathSpec("saves", "Singleplayer worlds", true, categoryTag = "Worlds"),
        KnownMinecraftPathSpec("screenshots", "In-game screenshots", true, categoryTag = "Media"),
        KnownMinecraftPathSpec("config", "Mod configurations", true, requiresModLoader = true, categoryTag = "Config"),
        KnownMinecraftPathSpec("defaultconfigs", "Default mod configurations", true, requiresModLoader = true, categoryTag = "Config"),
        KnownMinecraftPathSpec("logs", "Game logs", true, categoryTag = "Logs"),
        KnownMinecraftPathSpec("crash-reports", "Crash reports", true, categoryTag = "Logs"),
        KnownMinecraftPathSpec("datapacks", "World data packs (inside saves/<world>/)", true, categoryTag = "Worlds"),
        KnownMinecraftPathSpec("versions", "Minecraft versions (shared launcher store)", true, isSharedGlobal = true, categoryTag = "Shared"),
        KnownMinecraftPathSpec("libraries", "Minecraft libraries (shared launcher store)", true, isSharedGlobal = true, categoryTag = "Shared"),
        KnownMinecraftPathSpec("assets", "Game assets (shared launcher store)", true, isSharedGlobal = true, categoryTag = "Shared"),
        KnownMinecraftPathSpec("options.txt", "Minecraft settings", false, categoryTag = "Settings"),
        KnownMinecraftPathSpec("servers.dat", "Saved multiplayer servers", false, categoryTag = "Network"),
        KnownMinecraftPathSpec("shaderconfig", "Shader configuration where supported", true, requiresModLoader = true, categoryTag = "Shaders")
    )

    fun purposeFor(name: String): String =
        KNOWN_ENTRIES.firstOrNull { it.name.equals(name, ignoreCase = true) }?.purpose.orEmpty()

    /**
     * Ensures core compatible Minecraft folders exist for the given instance without
     * creating unnecessary mod-loader-only directories on pure Vanilla instances.
     */
    fun ensureCompatibleStructure(instanceDir: File, loaderType: String) {
        if (!instanceDir.exists()) instanceDir.mkdirs()
        listOf("saves", "resourcepacks", "screenshots", "logs", "crash-reports").forEach {
            File(instanceDir, it).mkdirs()
        }
        if (!loaderType.equals("Vanilla", ignoreCase = true)) {
            listOf("mods", "config", "shaderpacks").forEach {
                File(instanceDir, it).mkdirs()
            }
        }
    }
}

// =============================================================================
// 3. CONFINED GAME DIRECTORY FILE MANAGER ENGINE
// =============================================================================

object GameDirectoryEngine {

    fun listDirectory(
        instanceRoot: File,
        relativeDir: String,
        query: String = "",
        sortField: FileSortField = FileSortField.NAME,
        ascending: Boolean = true,
        typeFilter: FileTypeFilter = FileTypeFilter.ALL
    ): Result<List<GameFileEntry>> = runCatching {
        val targetDir = resolveInsideRoot(instanceRoot, relativeDir)
        if (!targetDir.exists() || !targetDir.isDirectory) return@runCatching emptyList()

        val rawFiles = if (query.isBlank()) {
            targetDir.listFiles()?.toList().orEmpty()
        } else {
            val q = query.trim().lowercase(Locale.US)
            targetDir.walkTopDown()
                .maxDepth(5)
                .filter { it != targetDir && it.name.lowercase(Locale.US).contains(q) }
                .take(400)
                .toList()
        }

        val rootCanonical = instanceRoot.canonicalFile
        val mapped = rawFiles.mapNotNull { f ->
            runCatching {
                val rel = f.canonicalFile.relativeTo(rootCanonical).path.replace('\\', '/')
                val ext = if (f.isDirectory) "" else f.extension.lowercase(Locale.US)
                GameFileEntry(
                    name = f.name,
                    relativePath = rel,
                    absolutePath = f.absolutePath,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isDirectory) 0L else f.length(),
                    lastModifiedMillis = f.lastModified(),
                    extension = ext,
                    purposeHint = MinecraftDirectoryRegistry.purposeFor(f.name),
                    childCount = if (f.isDirectory) f.list()?.size ?: 0 else 0
                )
            }.getOrNull()
        }.filter { entry ->
            matchesFilter(entry, typeFilter)
        }

        val comparator = when (sortField) {
            FileSortField.NAME -> compareBy<GameFileEntry> { !it.isDirectory }.thenBy { it.name.lowercase(Locale.US) }
            FileSortField.DATE -> compareBy<GameFileEntry> { !it.isDirectory }.thenBy { it.lastModifiedMillis }
            FileSortField.SIZE -> compareBy<GameFileEntry> { !it.isDirectory }.thenBy { it.sizeBytes }
        }
        val sorted = mapped.sortedWith(comparator)
        if (ascending) sorted else {
            val dirs = sorted.filter { it.isDirectory }.reversed()
            val files = sorted.filter { !it.isDirectory }.reversed()
            dirs + files
        }
    }

    private fun matchesFilter(entry: GameFileEntry, filter: FileTypeFilter): Boolean = when (filter) {
        FileTypeFilter.ALL -> true
        FileTypeFilter.FOLDERS -> entry.isDirectory
        FileTypeFilter.MODS -> !entry.isDirectory && (entry.extension == "jar" || entry.name.endsWith(".jar.disabled", ignoreCase = true))
        FileTypeFilter.PACKS -> !entry.isDirectory && entry.extension in setOf("zip", "mrpack")
        FileTypeFilter.CONFIGS -> !entry.isDirectory && entry.extension in setOf("txt", "json", "json5", "toml", "cfg", "properties", "yml", "yaml", "dat")
        FileTypeFilter.IMAGES -> !entry.isDirectory && entry.extension in setOf("png", "jpg", "jpeg", "webp")
        FileTypeFilter.LOGS -> !entry.isDirectory && (entry.extension in setOf("log", "gz") || entry.name.startsWith("crash-"))
    }

    fun resolveInsideRoot(instanceRoot: File, relativePath: String): File {
        val clean = relativePath.trim().trimStart('/')
        return if (clean.isEmpty()) instanceRoot.canonicalFile
        else SafeArchiveExtractor.resolveConfinedFile(instanceRoot, clean)
    }

    fun sanitizeFileName(rawName: String): String {
        val trimmed = rawName.trim()
        require(trimmed.isNotEmpty()) { "Name cannot be empty." }
        require(!trimmed.contains('/') && !trimmed.contains('\\') && !trimmed.contains("..")) {
            "Name cannot contain path separators or '..'."
        }
        require(trimmed != "." && trimmed != "..") { "Invalid file name." }
        return trimmed
    }

    fun createFolder(instanceRoot: File, parentRelativeDir: String, folderName: String): Result<File> = runCatching {
        val safeName = sanitizeFileName(folderName)
        val parent = resolveInsideRoot(instanceRoot, parentRelativeDir)
        val target = SafeArchiveExtractor.resolveConfinedFile(parent, safeName)
        require(!target.exists()) { "A file or folder named '$safeName' already exists." }
        require(target.mkdirs()) { "Could not create folder '$safeName'." }
        target
    }

    fun renameEntry(instanceRoot: File, relativePath: String, newName: String): Result<File> = runCatching {
        val safeName = sanitizeFileName(newName)
        val src = resolveInsideRoot(instanceRoot, relativePath)
        require(src.exists() && src.canonicalFile != instanceRoot.canonicalFile) {
            "Target entry does not exist or cannot be renamed."
        }
        val parent = src.parentFile ?: error("Missing parent directory")
        val dst = SafeArchiveExtractor.resolveConfinedFile(parent, safeName)
        require(!dst.exists()) { "A file or folder named '$safeName' already exists." }
        require(src.renameTo(dst)) { "Failed to rename '${src.name}' to '$safeName'." }
        dst
    }

    fun copyEntries(
        instanceRoot: File,
        sourceRelativePaths: List<String>,
        destinationRelativeDir: String,
        allowOverwrite: Boolean = false
    ): Result<Int> = runCatching {
        val destDir = resolveInsideRoot(instanceRoot, destinationRelativeDir)
        require(destDir.exists() && destDir.isDirectory) { "Destination folder does not exist." }
        var copied = 0
        sourceRelativePaths.forEach { rel ->
            val src = resolveInsideRoot(instanceRoot, rel)
            if (!src.exists() || src.canonicalFile == instanceRoot.canonicalFile) return@forEach
            val dst = SafeArchiveExtractor.resolveConfinedFile(destDir, src.name)
            if (src.canonicalFile == dst.canonicalFile) return@forEach
            require(!dst.canonicalPath.startsWith(src.canonicalPath + File.separator)) {
                "Cannot copy a folder into itself."
            }
            if (dst.exists() && !allowOverwrite) {
                error("'${src.name}' already exists in destination. Rename or enable overwrite.")
            }
            if (src.isDirectory) {
                src.copyRecursively(dst, overwrite = allowOverwrite)
            } else {
                src.copyTo(dst, overwrite = allowOverwrite)
            }
            copied++
        }
        copied
    }

    fun moveEntries(
        instanceRoot: File,
        sourceRelativePaths: List<String>,
        destinationRelativeDir: String,
        allowOverwrite: Boolean = false
    ): Result<Int> = runCatching {
        val destDir = resolveInsideRoot(instanceRoot, destinationRelativeDir)
        require(destDir.exists() && destDir.isDirectory) { "Destination folder does not exist." }
        var moved = 0
        sourceRelativePaths.forEach { rel ->
            val src = resolveInsideRoot(instanceRoot, rel)
            if (!src.exists() || src.canonicalFile == instanceRoot.canonicalFile) return@forEach
            val dst = SafeArchiveExtractor.resolveConfinedFile(destDir, src.name)
            if (src.canonicalFile == dst.canonicalFile) return@forEach
            require(!dst.canonicalPath.startsWith(src.canonicalPath + File.separator)) {
                "Cannot move a folder into itself."
            }
            if (dst.exists() && !allowOverwrite) {
                error("'${src.name}' already exists in destination.")
            }
            if (dst.exists() && allowOverwrite) {
                dst.deleteRecursively()
            }
            if (!src.renameTo(dst)) {
                if (src.isDirectory) {
                    src.copyRecursively(dst, overwrite = true)
                    src.deleteRecursively()
                } else {
                    src.copyTo(dst, overwrite = true)
                    src.delete()
                }
            }
            moved++
        }
        moved
    }

    fun deleteEntries(instanceRoot: File, relativePaths: List<String>): Result<Int> = runCatching {
        var deleted = 0
        relativePaths.forEach { rel ->
            val target = resolveInsideRoot(instanceRoot, rel)
            require(target.canonicalFile != instanceRoot.canonicalFile) {
                "Refusing to delete the root instance directory from the file manager."
            }
            if (target.exists() && target.deleteRecursively()) {
                deleted++
            }
        }
        deleted
    }

    fun exportEntryToOutputStream(instanceRoot: File, relativePath: String, out: OutputStream): Result<Unit> = runCatching {
        val target = resolveInsideRoot(instanceRoot, relativePath)
        require(target.exists()) { "Selected file or folder does not exist." }
        if (target.isFile) {
            target.inputStream().buffered().use { it.copyTo(out) }
        } else {
            zipDirectory(target, out, includeRootFolderName = target.name)
        }
    }

    fun zipDirectory(sourceDir: File, out: OutputStream, includeRootFolderName: String? = null) {
        ZipOutputStream(out.buffered()).use { zos ->
            val baseCanonical = sourceDir.canonicalFile
            sourceDir.walkTopDown().forEach { f ->
                val rel = f.canonicalFile.relativeTo(baseCanonical).path.replace('\\', '/')
                val entryName = when {
                    includeRootFolderName.isNullOrBlank() -> rel
                    rel.isBlank() -> "$includeRootFolderName/"
                    else -> "$includeRootFolderName/$rel"
                }
                if (entryName.isBlank()) return@forEach
                if (f.isDirectory) {
                    val dirName = if (entryName.endsWith("/")) entryName else "$entryName/"
                    zos.putNextEntry(ZipEntry(dirName))
                    zos.closeEntry()
                } else {
                    zos.putNextEntry(ZipEntry(entryName))
                    f.inputStream().buffered().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
    }

    fun computeDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}

// =============================================================================
// 4. AUTOMATIC IMPORT DETECTION, MOD METADATA & ZIP VALIDATION
// =============================================================================

object MinecraftImportInspector {

    private val UNSAFE_PATH_REGEX = Regex("(^|/|\\\\)\\.\\.(/|\\\\|$)")

    fun inspectFile(
        file: File,
        originalFileName: String,
        instanceMcVersion: String,
        instanceLoader: String,
        instanceRenderer: String,
        existingModFiles: Set<String>,
        existingWorldNames: Set<String>
    ): InspectedImportItem {
        val safeName = originalFileName.trim().ifBlank { file.name }
        val lower = safeName.lowercase(Locale.US)
        val size = file.length()

        if (!file.exists() || size <= 0L) {
            return InspectedImportItem(
                tempFilePath = file.absolutePath,
                originalFileName = safeName,
                fileSizeBytes = size,
                detectedType = DetectedImportType.INVALID,
                displayName = safeName,
                isCompatible = false,
                isZipSafe = false,
                warnings = listOf("File is empty or unreadable.")
            )
        }

        // Verify valid ZIP/JAR archive signature & check every entry for Zip-Slip path traversal
        val zipCheck = validateZipEntriesSafely(file)
        if (!zipCheck.first) {
            val isJarOrZip = lower.endsWith(".jar") || lower.endsWith(".zip") || lower.endsWith(".mrpack")
            return InspectedImportItem(
                tempFilePath = file.absolutePath,
                originalFileName = safeName,
                fileSizeBytes = size,
                detectedType = if (isJarOrZip) DetectedImportType.INVALID else DetectedImportType.AMBIGUOUS,
                displayName = safeName,
                isCompatible = !isJarOrZip,
                isZipSafe = false,
                warnings = listOf(zipCheck.second ?: "Archive failed safety validation.")
            )
        }

        val entryNames = zipCheck.third

        return when {
            lower.endsWith(".jar") -> inspectModJar(
                file = file,
                originalFileName = safeName,
                entryNames = entryNames,
                instanceMcVersion = instanceMcVersion,
                instanceLoader = instanceLoader,
                existingModFiles = existingModFiles
            )
            lower.endsWith(".mrpack") || entryNames.any { it.equals("modrinth.index.json", ignoreCase = true) || it.equals("manifest.json", ignoreCase = true) } -> {
                InspectedImportItem(
                    tempFilePath = file.absolutePath,
                    originalFileName = safeName,
                    fileSizeBytes = size,
                    detectedType = DetectedImportType.MODPACK,
                    displayName = safeName.substringBeforeLast('.'),
                    infoNotes = listOf("Detected supported modpack manifest inside archive (${entryNames.size} entries).")
                )
            }
            else -> inspectZipArchive(
                file = file,
                originalFileName = safeName,
                entryNames = entryNames,
                instanceMcVersion = instanceMcVersion,
                instanceLoader = instanceLoader,
                instanceRenderer = instanceRenderer,
                existingWorldNames = existingWorldNames
            )
        }
    }

    /**
     * Scans every entry in a ZIP/JAR without extracting to verify ZIP integrity and block Zip-Slip.
     */
    fun validateZipEntriesSafely(file: File): Triple<Boolean, String?, List<String>> {
        val names = mutableListOf<String>()
        var totalDeclaredBytes = 0L
        return runCatching {
            ZipFile(file).use { zf ->
                val entries = zf.entries()
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    val n = e.name.replace('\\', '/')
                    if (n.startsWith("/") || UNSAFE_PATH_REGEX.containsMatchIn(n)) {
                        return Triple(false, "Blocked unsafe archive entry (path traversal): ${e.name}", emptyList())
                    }
                    if (e.size > 0L) {
                        totalDeclaredBytes += e.size
                        if (totalDeclaredBytes > 1024L * 1024L * 1024L) {
                            return Triple(false, "Archive uncompressed size exceeds 1 GB safety cap.", emptyList())
                        }
                    }
                    names.add(n)
                }
            }
            if (names.isEmpty()) Triple(false, "Archive contains no entries.", emptyList<String>())
            else Triple(true, null, names)
        }.getOrElse { ex ->
            Triple(false, "Not a valid ZIP/JAR archive: ${ex.message}", emptyList<String>())
        }
    }

    private fun inspectModJar(
        file: File,
        originalFileName: String,
        entryNames: List<String>,
        instanceMcVersion: String,
        instanceLoader: String,
        existingModFiles: Set<String>
    ): InspectedImportItem {
        val warnings = mutableListOf<String>()
        val notes = mutableListOf<String>()
        var modName = originalFileName.removeSuffix(".jar")
        var modId = ""
        var modVer = ""
        var detectedLoader = "Unknown"
        var detectedMc = ""
        val reqDeps = mutableListOf<String>()

        ZipFile(file).use { zf ->
            when {
                entryNames.any { it == "fabric.mod.json" } -> {
                    detectedLoader = "Fabric"
                    val text = readZipEntryText(zf, "fabric.mod.json")
                    modId = extractJsonString(text, "id").ifBlank { modName }
                    modName = extractJsonString(text, "name").ifBlank { modId }
                    modVer = extractJsonString(text, "version")
                    val dependsBlock = extractJsonObjectBlock(text, "depends")
                    detectedMc = extractJsonString(dependsBlock, "minecraft")
                    extractJsonKeys(dependsBlock).filterNot { it in setOf("minecraft", "java", "fabricloader") }
                        .forEach { reqDeps.add(it) }
                }
                entryNames.any { it == "quilt.mod.json" } -> {
                    detectedLoader = "Quilt"
                    val text = readZipEntryText(zf, "quilt.mod.json")
                    modId = extractJsonString(text, "id").ifBlank { modName }
                    modName = extractJsonString(text, "name").ifBlank { modId }
                    modVer = extractJsonString(text, "version")
                }
                entryNames.any { it == "META-INF/neoforge.mods.toml" } -> {
                    detectedLoader = "NeoForge"
                    val text = readZipEntryText(zf, "META-INF/neoforge.mods.toml")
                    modId = extractTomlString(text, "modId")
                    modName = extractTomlString(text, "displayName").ifBlank { modId.ifBlank { modName } }
                    modVer = extractTomlString(text, "version")
                    detectedMc = extractTomlMinecraftRange(text)
                }
                entryNames.any { it == "META-INF/mods.toml" } -> {
                    detectedLoader = "Forge"
                    val text = readZipEntryText(zf, "META-INF/mods.toml")
                    modId = extractTomlString(text, "modId")
                    modName = extractTomlString(text, "displayName").ifBlank { modId.ifBlank { modName } }
                    modVer = extractTomlString(text, "version")
                    detectedMc = extractTomlMinecraftRange(text)
                }
                entryNames.any { it == "mcmod.info" } -> {
                    detectedLoader = "Forge"
                    val text = readZipEntryText(zf, "mcmod.info")
                    modId = extractJsonString(text, "modid")
                    modName = extractJsonString(text, "name").ifBlank { modId.ifBlank { modName } }
                    modVer = extractJsonString(text, "version")
                    detectedMc = extractJsonString(text, "mcversion")
                }
                else -> {
                    warnings.add("JAR does not contain standard Fabric, Quilt, Forge, or NeoForge mod metadata.")
                }
            }
        }

        var compatible = true
        if (instanceLoader.equals("Vanilla", ignoreCase = true)) {
            compatible = false
            warnings.add("Target instance uses Vanilla Minecraft (no mod loader). Switch instance to $detectedLoader or another mod loader first.")
        } else if (detectedLoader != "Unknown" && !isLoaderCompatible(detectedLoader, instanceLoader)) {
            compatible = false
            warnings.add("Loader mismatch: mod targets $detectedLoader, but this instance uses $instanceLoader.")
        }

        if (detectedMc.isNotBlank() && !isMinecraftVersionCompatible(detectedMc, instanceMcVersion)) {
            compatible = false
            warnings.add("Minecraft version mismatch: mod expects '$detectedMc', instance runs $instanceMcVersion.")
        }

        if (reqDeps.isNotEmpty()) {
            notes.add("Declared dependencies: ${reqDeps.joinToString(", ")}")
            warnings.add("Verify required dependencies are installed: ${reqDeps.joinToString(", ")}")
        }

        val duplicate = existingModFiles.any {
            it.equals(originalFileName, ignoreCase = true) ||
                (modId.isNotBlank() && it.lowercase(Locale.US).contains(modId.lowercase(Locale.US)))
        }
        if (duplicate) {
            warnings.add("Duplicate mod detected: a matching mod file already exists in this instance's mods/ folder.")
        }

        return InspectedImportItem(
            tempFilePath = file.absolutePath,
            originalFileName = originalFileName,
            fileSizeBytes = file.length(),
            detectedType = if (detectedLoader == "Unknown" && !entryNames.any { it.endsWith(".class") }) {
                DetectedImportType.INVALID
            } else {
                DetectedImportType.MOD
            },
            displayName = modName,
            modId = modId,
            versionString = modVer,
            detectedLoader = detectedLoader,
            detectedMcVersion = detectedMc,
            requiredDependencies = reqDeps,
            isDuplicate = duplicate,
            isCompatible = compatible,
            isZipSafe = true,
            conflictTargetName = if (duplicate) originalFileName else "",
            warnings = warnings,
            infoNotes = notes
        )
    }

    private fun inspectZipArchive(
        file: File,
        originalFileName: String,
        entryNames: List<String>,
        instanceMcVersion: String,
        instanceLoader: String,
        instanceRenderer: String,
        existingWorldNames: Set<String>
    ): InspectedImportItem {
        val baseName = originalFileName.substringBeforeLast('.')

        // 1. Check Minecraft World (level.dat at root or inside 1 top-level folder)
        val levelDatEntry = entryNames.firstOrNull { path ->
            val parts = path.trimEnd('/').split('/')
            (parts.size == 1 && parts[0].equals("level.dat", ignoreCase = true)) ||
                (parts.size == 2 && parts[1].equals("level.dat", ignoreCase = true))
        }
        if (levelDatEntry != null) {
            val proposedFolder = levelDatEntry.substringBefore('/', baseName).ifBlank { baseName }
            var worldName = proposedFolder
            var worldVer = ""
            ZipFile(file).use { zf ->
                zf.getEntry(levelDatEntry)?.let { ze ->
                    val meta = runCatching {
                        MinecraftNbtReader.readLevelDatSummary(zf.getInputStream(ze).readBytes())
                    }.getOrNull()
                    if (meta != null) {
                        if (meta.first.isNotBlank()) worldName = meta.first
                        worldVer = meta.second
                    }
                }
            }
            val conflict = existingWorldNames.any { it.equals(proposedFolder, ignoreCase = true) }
            val warnings = buildList {
                if (conflict) add("World folder '$proposedFolder' already exists. Importing will create a uniquely named copy unless overwrite is confirmed.")
            }
            return InspectedImportItem(
                tempFilePath = file.absolutePath,
                originalFileName = originalFileName,
                fileSizeBytes = file.length(),
                detectedType = DetectedImportType.WORLD,
                displayName = worldName,
                detectedMcVersion = worldVer,
                isDuplicate = conflict,
                conflictTargetName = proposedFolder,
                warnings = warnings,
                infoNotes = listOfNotNull(
                    "Detected valid level.dat inside archive.",
                    worldVer.takeIf { it.isNotBlank() }?.let { "Recorded Minecraft version: $it" }
                )
            )
        }

        // 2. Check Shader Pack (shaders/ folder containing GLSL shaders or shaders.properties)
        val hasShaderFiles = entryNames.any { p ->
            val low = p.lowercase(Locale.US)
            low.contains("shaders/") && (low.endsWith(".fsh") || low.endsWith(".vsh") || low.endsWith("shaders.properties"))
        }
        if (hasShaderFiles) {
            val (summary, warn, req) = ShaderPackManager.evaluateShaderEnvironment(instanceMcVersion, instanceLoader, instanceRenderer)
            val warnings = buildList {
                if (warn != null) add(warn)
                add("Desktop GLSL shaders are not guaranteed to work on Android mobile GPUs and may reduce FPS or fail to compile.")
            }
            return InspectedImportItem(
                tempFilePath = file.absolutePath,
                originalFileName = originalFileName,
                fileSizeBytes = file.length(),
                detectedType = DetectedImportType.SHADER_PACK,
                displayName = baseName,
                warnings = warnings,
                infoNotes = listOf(summary, "Renderer requirement: $req")
            )
        }

        // 3. Check Resource Pack (pack.mcmeta at root)
        val packMcmetaEntry = entryNames.firstOrNull { it.equals("pack.mcmeta", ignoreCase = true) }
        if (packMcmetaEntry != null) {
            var desc = ""
            var packFmt: Int? = null
            ZipFile(file).use { zf ->
                val txt = readZipEntryText(zf, packMcmetaEntry)
                desc = extractJsonString(txt, "description")
                packFmt = Regex("\"pack_format\"\\s*:\\s*(\\d+)").find(txt)?.groupValues?.get(1)?.toIntOrNull()
            }
            return InspectedImportItem(
                tempFilePath = file.absolutePath,
                originalFileName = originalFileName,
                fileSizeBytes = file.length(),
                detectedType = DetectedImportType.RESOURCE_PACK,
                displayName = baseName,
                versionString = packFmt?.let { "Format $it" }.orEmpty(),
                infoNotes = listOfNotNull(
                    "Detected pack.mcmeta (${packFmt?.let { "pack_format $it" } ?: "resource pack"}).",
                    desc.takeIf { it.isNotBlank() }
                )
            )
        }

        // 4. Ambiguous ZIP — ask user to choose import type
        return InspectedImportItem(
            tempFilePath = file.absolutePath,
            originalFileName = originalFileName,
            fileSizeBytes = file.length(),
            detectedType = DetectedImportType.AMBIGUOUS,
            displayName = baseName,
            warnings = listOf("Could not automatically determine whether this ZIP is a Resource Pack, Shader Pack, World, or Modpack. Please select the import type below.")
        )
    }

    fun isLoaderCompatible(modLoader: String, instanceLoader: String): Boolean {
        val m = modLoader.lowercase(Locale.US)
        val i = instanceLoader.lowercase(Locale.US)
        if (m == i) return true
        // Quilt supports most Fabric mods
        if (i == "quilt" && m == "fabric") return true
        return false
    }

    fun isMinecraftVersionCompatible(declaredRange: String, instanceMcVersion: String): Boolean {
        val range = declaredRange.trim()
        if (range.isBlank() || range == "*" || range.equals("any", ignoreCase = true)) return true
        val inst = instanceMcVersion.trim()
        if (range.contains(inst)) return true
        val instMajorMinor = inst.split('.').take(2).joinToString(".")
        if (range.contains("${instMajorMinor}.x") || range.contains("~$instMajorMinor") || range.contains("^$instMajorMinor")) {
            return true
        }
        // Simple >= lower-bound check e.g. ">=1.20" or "[1.20,)"
        val gteMatch = Regex("(?:>=|\\[)\\s*(\\d+\\.\\d+(?:\\.\\d+)?)").find(range)
        if (gteMatch != null) {
            val minVer = gteMatch.groupValues[1]
            if (compareVersions(inst, minVer) >= 0) {
                val maxMatch = Regex("(?:<=|<|,)\\s*(\\d+\\.\\d+(?:\\.\\d+)?)").find(range)
                if (maxMatch == null) return true
                val maxVer = maxMatch.groupValues[1]
                return compareVersions(inst, maxVer) <= 0
            }
            return false
        }
        return false
    }

    private fun compareVersions(a: String, b: String): Int {
        val pa = a.split('.').map { it.toIntOrNull() ?: 0 }
        val pb = b.split('.').map { it.toIntOrNull() ?: 0 }
        val len = maxOf(pa.size, pb.size)
        for (i in 0 until len) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun readZipEntryText(zf: ZipFile, path: String): String {
        val entry = zf.getEntry(path) ?: return ""
        return zf.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText().take(32_000) }
    }

    private fun extractJsonString(json: String, key: String): String {
        val m = Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"").find(json)
        return m?.groupValues?.get(1)?.replace("\\n", " ")?.trim().orEmpty()
    }

    private fun extractJsonObjectBlock(json: String, key: String): String {
        val idx = json.indexOf("\"$key\"")
        if (idx < 0) return ""
        val start = json.indexOf('{', idx)
        if (start < 0) return ""
        var depth = 0
        for (i in start until json.length) {
            when (json[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return json.substring(start, i + 1)
                }
            }
        }
        return ""
    }

    private fun extractJsonKeys(objJson: String): List<String> =
        Regex("\"([a-zA-Z0-9_.-]+)\"\\s*:").findAll(objJson).map { it.groupValues[1] }.toList()

    private fun extractTomlString(toml: String, key: String): String =
        Regex("(?m)^\\s*$key\\s*=\\s*\"([^\"]*)\"").find(toml)?.groupValues?.get(1)?.trim().orEmpty()

    private fun extractTomlMinecraftRange(toml: String): String {
        val idx = toml.indexOf("modId=\"minecraft\"")
            .takeIf { it >= 0 }
            ?: toml.indexOf("modId = \"minecraft\"")
        if (idx < 0) return ""
        val window = toml.substring(idx, minOf(toml.length, idx + 320))
        return extractTomlString(window, "versionRange")
    }
}

// =============================================================================
// 5. RESOURCE PACK MANAGER (REAL options.txt + pack.mcmeta + pack.png)
// =============================================================================

object ResourcePackManager {

    fun scanResourcePacks(instanceDir: File, iconCacheDir: File): List<ResourcePackItem> {
        val packsDir = File(instanceDir, "resourcepacks")
        if (!packsDir.exists() || !packsDir.isDirectory) return emptyList()
        val enabledList = readEnabledPackIds(instanceDir)
        if (!iconCacheDir.exists()) iconCacheDir.mkdirs()

        val files = packsDir.listFiles()?.filter {
            (it.isFile && it.extension.equals("zip", ignoreCase = true)) || it.isDirectory
        }.orEmpty()

        return files.map { f ->
            val packId = "file/${f.name}"
            val priority = enabledList.indexOf(packId)
            var desc = ""
            var packFmt: Int? = null
            var iconPath: String? = null

            if (f.isFile) {
                runCatching {
                    ZipFile(f).use { zf ->
                        zf.getEntry("pack.mcmeta")?.let { ze ->
                            val txt = zf.getInputStream(ze).bufferedReader().use { it.readText().take(8192) }
                            desc = Regex("\"description\"\\s*:\\s*\"([^\"]*)\"").find(txt)?.groupValues?.get(1)
                                ?.replace(Regex("§[0-9a-fk-or]"), "")?.trim().orEmpty()
                            packFmt = Regex("\"pack_format\"\\s*:\\s*(\\d+)").find(txt)?.groupValues?.get(1)?.toIntOrNull()
                        }
                        zf.getEntry("pack.png")?.let { ze ->
                            val cached = File(iconCacheDir, "rp_${f.name.hashCode()}_${f.lastModified()}.png")
                            if (!cached.exists()) {
                                zf.getInputStream(ze).use { inp -> cached.outputStream().use { inp.copyTo(it) } }
                            }
                            iconPath = cached.absolutePath
                        }
                    }
                }
            } else {
                val mcmeta = File(f, "pack.mcmeta")
                if (mcmeta.exists()) {
                    val txt = runCatching { mcmeta.readText().take(8192) }.getOrDefault("")
                    desc = Regex("\"description\"\\s*:\\s*\"([^\"]*)\"").find(txt)?.groupValues?.get(1)
                        ?.replace(Regex("§[0-9a-fk-or]"), "")?.trim().orEmpty()
                    packFmt = Regex("\"pack_format\"\\s*:\\s*(\\d+)").find(txt)?.groupValues?.get(1)?.toIntOrNull()
                }
                val png = File(f, "pack.png")
                if (png.exists()) iconPath = png.absolutePath
            }

            ResourcePackItem(
                fileName = f.name,
                absolutePath = f.absolutePath,
                displayName = f.name.removeSuffix(".zip"),
                description = desc.ifBlank { "Minecraft Resource Pack" },
                packFormat = packFmt,
                sizeBytes = if (f.isFile) f.length() else GameDirectoryEngine.computeDirectorySize(f),
                lastModifiedMillis = f.lastModified(),
                iconCachePath = iconPath,
                enabled = priority >= 0,
                priorityIndex = priority
            )
        }.sortedWith(compareByDescending<ResourcePackItem> { it.enabled }.thenByDescending { it.priorityIndex }.thenBy { it.displayName.lowercase(Locale.US) })
    }

    fun readEnabledPackIds(instanceDir: File): List<String> {
        val options = File(instanceDir, "options.txt")
        if (!options.exists()) return listOf("vanilla")
        val line = runCatching { options.readLines().firstOrNull { it.startsWith("resourcePacks:") } }.getOrNull()
            ?: return listOf("vanilla")
        val raw = line.substringAfter("resourcePacks:").trim()
        val parsed = Regex("\"([^\"]+)\"").findAll(raw).map { it.groupValues[1] }.toList()
        return if (parsed.isEmpty()) listOf("vanilla") else parsed
    }

    fun writeEnabledPackIds(instanceDir: File, packIds: List<String>) {
        val options = File(instanceDir, "options.txt")
        if (!instanceDir.exists()) instanceDir.mkdirs()
        val cleanIds = buildList {
            if ("vanilla" !in packIds) add("vanilla")
            packIds.distinct().forEach { add(it) }
        }
        val formatted = "resourcePacks:[${cleanIds.joinToString(",") { "\"$it\"" }}]"
        val lines = if (options.exists()) options.readLines().toMutableList() else mutableListOf()
        val idx = lines.indexOfFirst { it.startsWith("resourcePacks:") }
        if (idx >= 0) lines[idx] = formatted else lines.add(formatted)
        options.writeText(lines.joinToString("\n") + "\n")
    }

    fun setPackEnabled(instanceDir: File, fileName: String, enabled: Boolean) {
        val packId = "file/$fileName"
        val current = readEnabledPackIds(instanceDir).toMutableList()
        current.remove(packId)
        if (enabled) current.add(packId)
        writeEnabledPackIds(instanceDir, current)
    }

    fun movePackPriority(instanceDir: File, fileName: String, higherPriority: Boolean) {
        val packId = "file/$fileName"
        val current = readEnabledPackIds(instanceDir).toMutableList()
        val idx = current.indexOf(packId)
        if (idx < 0) return
        // In Minecraft options.txt, later entries override earlier entries (higher priority)
        val targetIdx = if (higherPriority) (idx + 1).coerceAtMost(current.lastIndex) else (idx - 1).coerceAtLeast(1)
        if (targetIdx != idx && targetIdx in current.indices) {
            current.removeAt(idx)
            current.add(targetIdx, packId)
            writeEnabledPackIds(instanceDir, current)
        }
    }
}

// =============================================================================
// 6. SHADER PACK MANAGER (REAL iris.properties / optionsshaders.txt + HONEST COMPAT)
// =============================================================================

object ShaderPackManager {

    fun evaluateShaderEnvironment(mcVersion: String, loaderType: String, renderer: String): Triple<String, String?, String> {
        val loaderLower = loaderType.lowercase(Locale.US)
        val req = when (loaderLower) {
            "fabric", "quilt" -> "Requires Iris Shaders + Sodium (Fabric/Quilt) & OpenGL 3.2+ (Zink/ANGLE recommended)"
            "forge", "neoforge" -> "Requires Oculus/Iris + Embeddium (Forge/NeoForge) & OpenGL 3.2+ (Zink/ANGLE recommended)"
            else -> "Vanilla Minecraft does not load shaders natively — requires Fabric (Iris) or Forge/NeoForge (Oculus)"
        }
        val warning = when {
            loaderLower == "vanilla" ->
                "Vanilla $mcVersion cannot render shader packs without a shader mod (Iris/Oculus)."
            renderer.equals("GL4ES", ignoreCase = true) ->
                "GL4ES translates legacy OpenGL 2.1; most modern GLSL 1.50+ desktop shaders require Zink or ANGLE on Vulkan-capable Android GPUs."
            else -> null
        }
        val summary = "$loaderType $mcVersion • Renderer: $renderer"
        return Triple(summary, warning, req)
    }

    fun getActiveShaderPackName(instanceDir: File): String? {
        val irisProps = File(instanceDir, "config/iris.properties")
        if (irisProps.exists()) {
            val lines = runCatching { irisProps.readLines() }.getOrDefault(emptyList())
            val enabled = lines.firstOrNull { it.startsWith("enableShaders=") }?.substringAfter("=")?.trim() != "false"
            val pack = lines.firstOrNull { it.startsWith("shaderPack=") }?.substringAfter("=")?.trim()
            if (enabled && !pack.isNullOrBlank() && pack != "(off)") return pack
        }
        val optiProps = File(instanceDir, "optionsshaders.txt")
        if (optiProps.exists()) {
            val pack = runCatching { optiProps.readLines() }.getOrDefault(emptyList())
                .firstOrNull { it.startsWith("shaderPack=") }?.substringAfter("=")?.trim()
            if (!pack.isNullOrBlank() && pack != "(off)" && pack != "OFF") return pack
        }
        return null
    }

    fun setActiveShaderPack(instanceDir: File, fileName: String?) {
        val configDir = File(instanceDir, "config").apply { mkdirs() }
        val irisProps = File(configDir, "iris.properties")
        val map = linkedMapOf<String, String>()
        if (irisProps.exists()) {
            runCatching {
                irisProps.readLines().forEach { line ->
                    val eq = line.indexOf('=')
                    if (eq > 0 && !line.trimStart().startsWith("#")) {
                        map[line.substring(0, eq).trim()] = line.substring(eq + 1).trim()
                    }
                }
            }
        }
        if (fileName.isNullOrBlank()) {
            map["enableShaders"] = "false"
            map["shaderPack"] = ""
        } else {
            map["enableShaders"] = "true"
            map["shaderPack"] = fileName
        }
        irisProps.writeText(map.entries.joinToString("\n") { "${it.key}=${it.value}" } + "\n")
    }

    fun scanShaderPacks(
        instanceDir: File,
        mcVersion: String,
        loaderType: String,
        renderer: String,
        iconCacheDir: File
    ): List<ShaderPackItem> {
        val dir = File(instanceDir, "shaderpacks")
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        if (!iconCacheDir.exists()) iconCacheDir.mkdirs()

        val activeName = getActiveShaderPackName(instanceDir)
        val (summary, warn, req) = evaluateShaderEnvironment(mcVersion, loaderType, renderer)

        return dir.listFiles()
            ?.filter { (it.isFile && it.extension.equals("zip", ignoreCase = true)) || it.isDirectory }
            ?.map { f ->
                var previewPath: String? = null
                if (f.isFile) {
                    runCatching {
                        ZipFile(f).use { zf ->
                            val imgEntry = zf.entries().asSequence().firstOrNull { e ->
                                !e.isDirectory && (e.name.endsWith("pack.png", ignoreCase = true) || e.name.endsWith("icon.png", ignoreCase = true))
                            }
                            if (imgEntry != null) {
                                val cached = File(iconCacheDir, "sh_${f.name.hashCode()}_${f.lastModified()}.png")
                                if (!cached.exists()) {
                                    zf.getInputStream(imgEntry).use { inp -> cached.outputStream().use { inp.copyTo(it) } }
                                }
                                previewPath = cached.absolutePath
                            }
                        }
                    }
                }
                ShaderPackItem(
                    fileName = f.name,
                    absolutePath = f.absolutePath,
                    displayName = f.name.removeSuffix(".zip"),
                    sizeBytes = if (f.isFile) f.length() else GameDirectoryEngine.computeDirectorySize(f),
                    lastModifiedMillis = f.lastModified(),
                    previewCachePath = previewPath,
                    enabled = activeName != null && activeName.equals(f.name, ignoreCase = true),
                    compatibilitySummary = summary,
                    compatibilityWarning = warn,
                    rendererRequirement = req
                )
            }
            ?.sortedWith(compareByDescending<ShaderPackItem> { it.enabled }.thenBy { it.displayName.lowercase(Locale.US) })
            .orEmpty()
    }
}

// =============================================================================
// 7. WORLD MANAGER & LIGHTWEIGHT PURE-KOTLIN GZIP NBT level.dat READER
// =============================================================================

object MinecraftNbtReader {
    /**
     * Parses a gzipped (or raw) Minecraft `level.dat` NBT compound to extract
     * `Data.LevelName` and `Data.Version.Name` cleanly on JVM/Android without third-party NBT libs.
     */
    fun readLevelDatSummary(rawBytes: ByteArray): Pair<String, String> {
        val unpacked = if (rawBytes.size >= 2 && rawBytes[0] == 0x1f.toByte() && rawBytes[1] == 0x8b.toByte()) {
            runCatching { GZIPInputStream(ByteArrayInputStream(rawBytes)).use { it.readBytes() } }
                .getOrDefault(rawBytes)
        } else {
            rawBytes
        }
        var levelName = ""
        var versionName = ""
        runCatching {
            val dis = DataInputStream(ByteArrayInputStream(unpacked))
            val rootType = dis.readUnsignedByte()
            if (rootType == 10) { // TAG_Compound
                readUtf(dis) // root name
                readCompound(dis, path = "") { path, value ->
                    if (path == "Data/LevelName") levelName = value
                    if (path == "Data/Version/Name") versionName = value
                }
            }
        }
        return levelName to versionName
    }

    private fun readCompound(dis: DataInputStream, path: String, onString: (String, String) -> Unit) {
        while (true) {
            val tagType = dis.readUnsignedByte()
            if (tagType == 0) return // TAG_End
            val name = readUtf(dis)
            val fullPath = if (path.isEmpty()) name else "$path/$name"
            skipOrReadPayload(dis, tagType, fullPath, onString)
        }
    }

    private fun skipOrReadPayload(dis: DataInputStream, tagType: Int, path: String, onString: (String, String) -> Unit) {
        when (tagType) {
            1 -> dis.readByte()
            2 -> dis.readShort()
            3 -> dis.readInt()
            4 -> dis.readLong()
            5 -> dis.readFloat()
            6 -> dis.readDouble()
            7 -> {
                val len = dis.readInt()
                if (len > 0) dis.skipBytes(len)
            }
            8 -> {
                val value = readUtf(dis)
                onString(path, value)
            }
            9 -> {
                val elemType = dis.readUnsignedByte()
                val count = dis.readInt()
                repeat(count.coerceAtLeast(0)) { skipOrReadPayload(dis, elemType, "$path[]", onString) }
            }
            10 -> readCompound(dis, path, onString)
            11 -> {
                val len = dis.readInt()
                if (len > 0) dis.skipBytes(len * 4)
            }
            12 -> {
                val len = dis.readInt()
                if (len > 0) dis.skipBytes(len * 8)
            }
        }
    }

    private fun readUtf(dis: DataInputStream): String {
        val len = dis.readUnsignedShort()
        val buf = ByteArray(len)
        dis.readFully(buf)
        return String(buf, Charsets.UTF_8)
    }
}

object WorldManagerEngine {

    fun scanWorlds(instanceDir: File): List<ManagedWorldItem> {
        val savesDir = File(instanceDir, "saves")
        if (!savesDir.exists() || !savesDir.isDirectory) return emptyList()
        return savesDir.listFiles()
            ?.filter { it.isDirectory }
            ?.map { folder ->
                val levelDat = File(folder, "level.dat")
                var displayName = folder.name
                var version = ""
                if (levelDat.exists() && levelDat.isFile) {
                    val (n, v) = MinecraftNbtReader.readLevelDatSummary(levelDat.readBytes())
                    if (n.isNotBlank()) displayName = n
                    version = v
                }
                val icon = File(folder, "icon.png").takeIf { it.exists() && it.isFile }?.absolutePath
                val datapacksDir = File(folder, "datapacks")
                val dpCount = if (datapacksDir.exists() && datapacksDir.isDirectory) {
                    datapacksDir.listFiles()?.count { it.isDirectory || it.extension.equals("zip", ignoreCase = true) } ?: 0
                } else 0
                ManagedWorldItem(
                    folderName = folder.name,
                    absolutePath = folder.absolutePath,
                    displayName = displayName,
                    gameVersion = version,
                    iconPath = icon,
                    sizeBytes = GameDirectoryEngine.computeDirectorySize(folder),
                    lastModifiedMillis = maxOf(folder.lastModified(), levelDat.lastModified()),
                    hasLevelDat = levelDat.exists(),
                    datapackCount = dpCount
                )
            }
            ?.sortedByDescending { it.lastModifiedMillis }
            .orEmpty()
    }

    fun renameWorldSafely(instanceDir: File, currentFolderName: String, newFolderName: String): Result<File> = runCatching {
        val savesDir = File(instanceDir, "saves").apply { mkdirs() }
        val safeOld = GameDirectoryEngine.sanitizeFileName(currentFolderName)
        val safeNew = GameDirectoryEngine.sanitizeFileName(newFolderName)
        val src = SafeArchiveExtractor.resolveConfinedFile(savesDir, safeOld)
        val dst = SafeArchiveExtractor.resolveConfinedFile(savesDir, safeNew)
        require(src.exists() && src.isDirectory) { "World '$safeOld' not found." }
        require(!dst.exists()) { "A world named '$safeNew' already exists." }
        require(src.renameTo(dst)) { "Failed to rename world '$safeOld'." }
        dst
    }

    fun duplicateWorld(instanceDir: File, folderName: String): Result<File> = runCatching {
        val savesDir = File(instanceDir, "saves").apply { mkdirs() }
        val safeName = GameDirectoryEngine.sanitizeFileName(folderName)
        val src = SafeArchiveExtractor.resolveConfinedFile(savesDir, safeName)
        require(src.exists() && src.isDirectory) { "World '$safeName' not found." }
        val dst = allocateUniqueDir(savesDir, "${safeName}_copy")
        src.copyRecursively(dst, overwrite = false)
        dst
    }

    fun importWorldZip(
        zipFile: File,
        instanceDir: File,
        preferredFolderName: String? = null,
        overwriteExisting: Boolean = false
    ): Result<File> = runCatching {
        val validation = MinecraftImportInspector.validateZipEntriesSafely(zipFile)
        require(validation.first) { validation.second ?: "Unsafe or corrupt world ZIP archive." }
        val entries = validation.third
        val levelDatPath = entries.firstOrNull { path ->
            val parts = path.trimEnd('/').split('/')
            (parts.size == 1 && parts[0].equals("level.dat", ignoreCase = true)) ||
                (parts.size == 2 && parts[1].equals("level.dat", ignoreCase = true))
        } ?: error("Archive is not a valid Minecraft world (missing level.dat).")

        val savesDir = File(instanceDir, "saves").apply { mkdirs() }
        val prefixToStrip = if (levelDatPath.contains('/')) levelDatPath.substringBefore('/') + "/" else ""
        val rawFolder = preferredFolderName?.takeIf { it.isNotBlank() }
            ?: prefixToStrip.trimEnd('/').ifBlank { zipFile.nameWithoutExtension }
        val safeFolder = GameDirectoryEngine.sanitizeFileName(rawFolder)

        val existingCandidate = SafeArchiveExtractor.resolveConfinedFile(savesDir, safeFolder)
        val targetDir = when {
            !existingCandidate.exists() -> existingCandidate
            overwriteExisting -> {
                existingCandidate.deleteRecursively()
                existingCandidate
            }
            else -> error("WORLD_EXISTS:$safeFolder")
        }
        targetDir.mkdirs()

        // Extract strictly confined inside targetDir
        var totalBytes = 0L
        val maxBytes = 768L * 1024L * 1024L
        ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            val buf = ByteArray(8192)
            while (entry != null) {
                val normalized = entry.name.replace('\\', '/').trimStart('/')
                val rel = if (prefixToStrip.isNotEmpty()) {
                    if (!normalized.startsWith(prefixToStrip)) {
                        zis.closeEntry()
                        entry = zis.nextEntry
                        continue
                    }
                    normalized.removePrefix(prefixToStrip)
                } else normalized

                if (rel.isNotBlank()) {
                    val outFile = SafeArchiveExtractor.resolveConfinedFile(targetDir, rel)
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        outFile.outputStream().buffered().use { out ->
                            var n: Int
                            while (zis.read(buf).also { n = it } != -1) {
                                totalBytes += n
                                if (totalBytes > maxBytes) error("World archive exceeded safe size limit.")
                                out.write(buf, 0, n)
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        require(File(targetDir, "level.dat").exists()) { "Extracted world is missing level.dat." }
        targetDir
    }

    fun backupWorldToFile(instanceDir: File, folderName: String, backupsDir: File): Result<File> = runCatching {
        val savesDir = File(instanceDir, "saves")
        val safeName = GameDirectoryEngine.sanitizeFileName(folderName)
        val worldDir = SafeArchiveExtractor.resolveConfinedFile(savesDir, safeName)
        require(worldDir.exists() && worldDir.isDirectory) { "World '$safeName' not found." }
        if (!backupsDir.exists()) backupsDir.mkdirs()
        val outZip = File(backupsDir, "world_${safeName}_${System.currentTimeMillis()}.zip")
        outZip.outputStream().use { out ->
            GameDirectoryEngine.zipDirectory(worldDir, out, includeRootFolderName = safeName)
        }
        outZip
    }

    fun exportWorldToStream(instanceDir: File, folderName: String, out: OutputStream): Result<Unit> = runCatching {
        val savesDir = File(instanceDir, "saves")
        val safeName = GameDirectoryEngine.sanitizeFileName(folderName)
        val worldDir = SafeArchiveExtractor.resolveConfinedFile(savesDir, safeName)
        require(worldDir.exists() && worldDir.isDirectory) { "World '$safeName' not found." }
        GameDirectoryEngine.zipDirectory(worldDir, out, includeRootFolderName = safeName)
    }

    fun deleteWorldSafely(instanceDir: File, folderName: String): Result<Unit> = runCatching {
        val savesDir = File(instanceDir, "saves")
        val safeName = GameDirectoryEngine.sanitizeFileName(folderName)
        val worldDir = SafeArchiveExtractor.resolveConfinedFile(savesDir, safeName)
        require(worldDir.exists() && worldDir.isDirectory) { "World '$safeName' not found." }
        require(worldDir.deleteRecursively()) { "Could not delete world '$safeName'." }
    }

    fun allocateUniqueDir(parent: File, baseName: String): File {
        val cleanBase = GameDirectoryEngine.sanitizeFileName(baseName)
        var candidate = SafeArchiveExtractor.resolveConfinedFile(parent, cleanBase)
        var counter = 2
        while (candidate.exists()) {
            candidate = SafeArchiveExtractor.resolveConfinedFile(parent, "${cleanBase}_$counter")
            counter++
        }
        return candidate
    }
}
