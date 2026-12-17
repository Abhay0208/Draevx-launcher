package com.example.draevx.core.downloads

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.StatFs
import com.example.draevx.core.database.DownloadTaskDao
import com.example.draevx.core.database.DownloadTaskEntity
import com.example.draevx.core.network.DraevxHttp
import com.example.draevx.core.network.OfficialPackageRegistry
import com.example.draevx.core.security.IntegrityVerifier
import com.example.draevx.core.telemetry.DiagnosticsLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class CentralDownloadManager(
    private val context: Context,
    private val downloadTaskDao: DownloadTaskDao,
    private val logger: DiagnosticsLogger
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    @Volatile
    private var maxConcurrent: Int = 3

    @Volatile
    private var concurrencyGate: Semaphore = Semaphore(3)

    @Volatile
    var retryCount: Int = 3

    @Volatile
    var autoRetryEnabled: Boolean = true

    @Volatile
    var verifyShaEnabled: Boolean = true

    @Volatile
    var wifiOnlyEnabled: Boolean = false

    val allTasks: Flow<List<DownloadTaskEntity>> = downloadTaskDao.observeAll()

    fun applyConfig(
        maxConcurrentDownloads: Int,
        retryCount: Int,
        autoRetry: Boolean,
        verifySha: Boolean,
        wifiOnly: Boolean
    ) {
        val clampedConc = maxConcurrentDownloads.coerceIn(1, 6)
        if (clampedConc != maxConcurrent) {
            maxConcurrent = clampedConc
            concurrencyGate = Semaphore(clampedConc)
        }
        this.retryCount = retryCount.coerceIn(0, 6)
        this.autoRetryEnabled = autoRetry
        this.verifyShaEnabled = verifySha
        this.wifiOnlyEnabled = wifiOnly
    }

    fun pauseAllActive() {
        activeJobs.keys.toList().forEach { pauseTask(it) }
    }

    fun resumeAllPaused() {
        scope.launch {
            downloadTaskDao.getByStatus("PAUSED").forEach { startTask(it) }
        }
    }

    private fun isOnUnmeteredWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    suspend fun enqueueDownload(
        title: String,
        category: String,
        url: String,
        targetFile: File,
        expectedSha1: String? = null,
        priority: Int = 5,
        onCompleted: (suspend (File) -> Unit)? = null
    ): String {
        val id = UUID.randomUUID().toString()
        val task = DownloadTaskEntity(
            id = id,
            title = title,
            category = category,
            url = url,
            targetPath = targetFile.absolutePath,
            expectedSha1 = expectedSha1,
            status = "QUEUED",
            priority = priority
        )
        downloadTaskDao.upsert(task)
        startTask(task, onCompleted)
        return id
    }

    fun startTask(task: DownloadTaskEntity, onCompleted: (suspend (File) -> Unit)? = null) {
        activeJobs[task.id]?.cancel()
        val job = scope.launch {
            concurrencyGate.withPermit {
                executeDownload(task, onCompleted)
            }
        }
        activeJobs[task.id] = job
    }

    fun pauseTask(taskId: String) {
        activeJobs[taskId]?.cancel()
        activeJobs.remove(taskId)
        scope.launch {
            val current = downloadTaskDao.getById(taskId) ?: return@launch
            if (current.status == "DOWNLOADING" || current.status == "QUEUED") {
                downloadTaskDao.updateProgress(
                    id = taskId,
                    status = "PAUSED",
                    downloaded = current.downloadedBytes,
                    total = current.totalBytes,
                    speed = 0L,
                    error = null
                )
            }
        }
    }

    fun resumeTask(taskId: String) {
        scope.launch {
            val task = downloadTaskDao.getById(taskId) ?: return@launch
            startTask(task)
        }
    }

    fun cancelTask(taskId: String) {
        activeJobs[taskId]?.cancel()
        activeJobs.remove(taskId)
        scope.launch {
            val task = downloadTaskDao.getById(taskId) ?: return@launch
            runCatching { File(task.targetPath).delete() }
            runCatching { File("${task.targetPath}.part").delete() }
            downloadTaskDao.updateProgress(
                id = taskId,
                status = "CANCELLED",
                downloaded = 0L,
                total = task.totalBytes,
                speed = 0L,
                error = "Cancelled by user"
            )
        }
    }

    fun retryTask(taskId: String) {
        scope.launch {
            val task = downloadTaskDao.getById(taskId) ?: return@launch
            runCatching { File(task.targetPath).delete() }
            runCatching { File("${task.targetPath}.part").delete() }
            downloadTaskDao.updateProgress(
                id = taskId,
                status = "QUEUED",
                downloaded = 0L,
                total = 0L,
                speed = 0L,
                error = null
            )
            startTask(task.copy(downloadedBytes = 0L, status = "QUEUED"))
        }
    }

    fun clearHistory() {
        scope.launch { downloadTaskDao.clearFinished() }
    }

    private suspend fun executeDownload(
        task: DownloadTaskEntity,
        onCompleted: (suspend (File) -> Unit)?
    ) {
        val targetFile = File(task.targetPath)
        val partFile = File(targetFile.parentFile, "${targetFile.name}.part")
        try {
            require(task.url.startsWith("https://")) { "Blocked non-HTTPS download URL" }
            require(OfficialPackageRegistry.isAllowedDownloadUrl(task.url, task.category)) {
                "Blocked non-official package host for ${task.category}: ${OfficialPackageRegistry.extractHost(task.url) ?: "unknown"}"
            }
            if (wifiOnlyEnabled && !isOnUnmeteredWifi()) {
                error("Wi-Fi only downloads enabled — waiting for Wi-Fi connection")
            }
            targetFile.parentFile?.mkdirs()

            // Skip re-downloading if final verified file is already intact on disk
            if (targetFile.exists() && !task.expectedSha1.isNullOrBlank() &&
                IntegrityVerifier.verifyFile(targetFile, task.expectedSha1, "SHA-1")
            ) {
                downloadTaskDao.updateProgress(
                    id = task.id,
                    status = "VERIFIED",
                    downloaded = targetFile.length(),
                    total = targetFile.length(),
                    speed = 0L,
                    error = null
                )
                onCompleted?.invoke(targetFile)
                return
            }

            // Storage safety check (require at least 25 MB free)
            val freeBytes = runCatching { StatFs(context.filesDir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)
            if (freeBytes < 25L * 1024L * 1024L) {
                error("Insufficient free storage (<25 MB remaining)")
            }

            logger.log("INFO", "Download", "Starting ${task.category}: ${task.title}")

            var lastError: Exception? = null
            var succeeded = false
            val maxAttempts = if (autoRetryEnabled) (1 + retryCount).coerceIn(1, 7) else 1
            for (attempt in 1..maxAttempts) {
                try {
                    val existingLength = if (partFile.exists()) partFile.length() else 0L
                    val reqBuilder = Request.Builder().url(task.url)
                    if (existingLength > 0L) {
                        reqBuilder.header("Range", "bytes=$existingLength-")
                    }

                    downloadTaskDao.updateProgress(task.id, "DOWNLOADING", existingLength, task.totalBytes, 0L, null)

                    DraevxHttp.client.newCall(reqBuilder.build()).execute().use { response ->
                        if (response.code == 416) {
                            partFile.delete()
                            throw IllegalStateException("Range reset (HTTP 416)")
                        }
                        if (!response.isSuccessful && response.code != 206) {
                            error("HTTP ${response.code} ${response.message}")
                        }
                        val isResumed = response.code == 206
                        val contentLength = response.body?.contentLength() ?: -1L
                        val totalBytes = if (contentLength > 0L) {
                            if (isResumed) existingLength + contentLength else contentLength
                        } else {
                            0L
                        }

                        val stream = response.body?.byteStream() ?: error("Empty download stream")
                        var downloaded = if (isResumed) existingLength else 0L
                        var lastUpdateMs = System.currentTimeMillis()
                        var bytesSinceTick = 0L

                        RandomAccessFile(partFile, "rw").use { raf ->
                            if (isResumed) {
                                raf.seek(existingLength)
                            } else {
                                raf.setLength(0L)
                            }
                            val buffer = ByteArray(16384)
                            stream.use { input ->
                                var read: Int
                                while (input.read(buffer).also { read = it } != -1) {
                                    raf.write(buffer, 0, read)
                                    downloaded += read
                                    bytesSinceTick += read
                                    val now = System.currentTimeMillis()
                                    val dt = now - lastUpdateMs
                                    if (dt >= 300L) {
                                        val speed = (bytesSinceTick * 1000L) / dt.coerceAtLeast(1L)
                                        downloadTaskDao.updateProgress(
                                            id = task.id,
                                            status = "DOWNLOADING",
                                            downloaded = downloaded,
                                            total = maxOf(totalBytes, downloaded),
                                            speed = speed,
                                            error = null
                                        )
                                        bytesSinceTick = 0L
                                        lastUpdateMs = now
                                    }
                                }
                            }
                        }
                    }

                    if (verifyShaEnabled) {
                        val verified = IntegrityVerifier.verifyFile(partFile, task.expectedSha1, "SHA-1")
                        if (!verified) {
                            partFile.delete()
                            error("SHA-1 integrity check failed for ${task.title}")
                        }
                    }

                    if (targetFile.exists()) targetFile.delete()
                    if (!partFile.renameTo(targetFile)) {
                        partFile.copyTo(targetFile, overwrite = true)
                        partFile.delete()
                    }
                    succeeded = true
                    break
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    lastError = e
                    if (attempt < maxAttempts) {
                        delay(450L * attempt)
                    }
                }
            }

            if (!succeeded) {
                throw lastError ?: IllegalStateException("Download failed")
            }

            val finalStatus = if (!task.expectedSha1.isNullOrBlank()) "VERIFIED" else "COMPLETED"
            downloadTaskDao.updateProgress(
                id = task.id,
                status = finalStatus,
                downloaded = targetFile.length(),
                total = targetFile.length(),
                speed = 0L,
                error = null
            )
            logger.log("INFO", "Download", "$finalStatus: ${task.title} (${targetFile.length()} bytes)")
            onCompleted?.invoke(targetFile)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            logger.log("ERROR", "Download", "Failed ${task.title}: ${e.message}")
            downloadTaskDao.updateProgress(
                id = task.id,
                status = "FAILED",
                downloaded = if (partFile.exists()) partFile.length() else if (targetFile.exists()) targetFile.length() else 0L,
                total = task.totalBytes,
                speed = 0L,
                error = e.message ?: "Download failed"
            )
        } finally {
            activeJobs.remove(task.id)
        }
    }

    fun generateThumbnail(sourceImage: File, thumbFile: File, maxDimension: Int = 360): Boolean = runCatching {
        thumbFile.parentFile?.mkdirs()
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceImage.absolutePath, opts)
        val rawW = opts.outWidth
        val rawH = opts.outHeight
        if (rawW <= 0 || rawH <= 0) return false
        var sample = 1
        while (rawW / sample > maxDimension * 2 || rawH / sample > maxDimension * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeFile(sourceImage.absolutePath, decodeOpts) ?: return false
        thumbFile.outputStream().buffered().use { out ->
            bmp.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, out)
        }
        bmp.recycle()
        true
    }.getOrDefault(false)
}
