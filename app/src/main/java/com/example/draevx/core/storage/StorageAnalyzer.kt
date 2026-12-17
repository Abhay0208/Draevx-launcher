package com.example.draevx.core.storage

import android.content.Context
import com.example.draevx.core.security.SafeArchiveExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class StorageCategoryStat(
    val key: String,
    val label: String,
    val path: String,
    val bytes: Long,
    val fileCount: Int,
    val canQuickClear: Boolean = false
)

data class LargeFileItem(
    val name: String,
    val relativePath: String,
    val absolutePath: String,
    val bytes: Long,
    val category: String
)

data class StorageSummary(
    val categories: List<StorageCategoryStat> = emptyList(),
    val largeFiles: List<LargeFileItem> = emptyList(),
    val totalLauncherBytes: Long = 0L
)

class StorageAnalyzer(private val context: Context) {

    val rootDir: File get() = context.filesDir
    val minecraftVersionsDir: File get() = File(rootDir, "minecraft/versions").apply { mkdirs() }
    val minecraftLibrariesDir: File get() = File(rootDir, "minecraft/libraries").apply { mkdirs() }
    val minecraftLoadersDir: File get() = File(rootDir, "minecraft/loaders").apply { mkdirs() }
    val instancesDir: File get() = File(rootDir, "instances").apply { mkdirs() }
    val javaRuntimesDir: File get() = File(rootDir, "java_runtimes").apply { mkdirs() }
    val wallpapersDir: File get() = File(rootDir, "anime_wallpapers").apply { mkdirs() }
    val thumbnailsDir: File get() = File(rootDir, "thumbnails").apply { mkdirs() }
    val models3dDir: File get() = File(rootDir, "models_3d").apply { mkdirs() }
    val instanceIconsDir: File get() = File(rootDir, "instance_icons").apply { mkdirs() }
    val backupsDir: File get() = File(rootDir, "backups").apply { mkdirs() }
    val logsDir: File get() = File(rootDir, "logs").apply { mkdirs() }

    suspend fun analyze(): StorageSummary = withContext(Dispatchers.IO) {
        val specs = listOf(
            Triple("versions", "Minecraft Versions", minecraftVersionsDir),
            Triple("libraries", "Mojang & Loader Libraries", minecraftLibrariesDir),
            Triple("loaders", "Mod Loader Installers", minecraftLoadersDir),
            Triple("instances", "Instances & Worlds", instancesDir),
            Triple("java", "Java Runtimes", javaRuntimesDir),
            Triple("wallpapers", "Anime Wallpapers", wallpapersDir),
            Triple("models3d", "3D Characters", models3dDir),
            Triple("thumbnails", "Thumbnails", thumbnailsDir),
            Triple("backups", "Instance Backups", backupsDir),
            Triple("logs", "Logs & Diagnostics", logsDir),
            Triple("cache", "App Cache & Temp", context.cacheDir)
        )

        val largeFiles = mutableListOf<LargeFileItem>()
        val stats = specs.map { (key, label, dir) ->
            var bytes = 0L
            var count = 0
            dir.walkTopDown().forEach { f ->
                if (f.isFile) {
                    val sz = f.length()
                    bytes += sz
                    count++
                    if (sz >= 512 * 1024) { // >= 512 KB
                        largeFiles.add(
                            LargeFileItem(
                                name = f.name,
                                relativePath = f.relativeToOrSelf(rootDir).path,
                                absolutePath = f.absolutePath,
                                bytes = sz,
                                category = label
                            )
                        )
                    }
                }
            }
            StorageCategoryStat(
                key = key,
                label = label,
                path = dir.absolutePath,
                bytes = bytes,
                fileCount = count,
                canQuickClear = key == "cache" || key == "logs" || key == "thumbnails"
            )
        }

        StorageSummary(
            categories = stats,
            largeFiles = largeFiles.sortedByDescending { it.bytes }.take(15),
            totalLauncherBytes = stats.sumOf { it.bytes }
        )
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        context.cacheDir.walkBottomUp().forEach { file ->
            if (file != context.cacheDir) {
                val len = if (file.isFile) file.length() else 0L
                if (file.delete()) freed += len
            }
        }
        freed
    }

    suspend fun clearThumbnails(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        thumbnailsDir.walkBottomUp().forEach { file ->
            if (file != thumbnailsDir) {
                val len = if (file.isFile) file.length() else 0L
                if (file.delete()) freed += len
            }
        }
        freed
    }

    suspend fun backupInstanceToZip(instanceId: String, label: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceDir = File(instancesDir, instanceId)
            if (!sourceDir.exists()) sourceDir.mkdirs()
            val safeName = label.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
            val zipFile = File(backupsDir, "${safeName}_${System.currentTimeMillis()}.zip")
            ZipOutputStream(zipFile.outputStream().buffered()).use { zos ->
                sourceDir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val relPath = file.relativeTo(sourceDir).path.replace('\\', '/')
                    zos.putNextEntry(ZipEntry(relPath))
                    file.inputStream().buffered().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            zipFile
        }
    }

    suspend fun restoreInstanceFromZip(zipFile: File, instanceId: String): Result<Int> = withContext(Dispatchers.IO) {
        val targetDir = File(instancesDir, instanceId)
        SafeArchiveExtractor.extractZipSafely(zipFile, targetDir).map { it.size }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unitIdx = 0
    while (value >= 1024.0 && unitIdx < units.lastIndex) {
        value /= 1024.0
        unitIdx++
    }
    return if (unitIdx == 0) "${bytes} B" else String.format(java.util.Locale.US, "%.1f %s", value, units[unitIdx])
}
