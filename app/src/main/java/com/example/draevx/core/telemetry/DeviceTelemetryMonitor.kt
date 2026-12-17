package com.example.draevx.core.telemetry

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.view.Choreographer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DeviceTelemetrySnapshot(
    val totalRamMb: Long = 0L,
    val availableRamMb: Long = 0L,
    val usedRamMb: Long = 0L,
    val lowMemory: Boolean = false,
    val recommendedRamMb: Int = 2048,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val primaryAbi: String = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
    val supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList(),
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val androidVersion: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    val thermalStatusLabel: String = "Nominal",
    val isThermallyThrottled: Boolean = false,
    val isBatterySaverOn: Boolean = false,
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val vulkanSupported: Boolean = false,
    val openGlEsVersion: String = "3.0+",
    val freeStorageBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val measuredUiFps: Int = 0,
    val isOnline: Boolean = true
)

class DeviceTelemetryMonitor(private val context: Context) {

    private val _snapshot = MutableStateFlow(readSnapshot(0))
    val snapshot: StateFlow<DeviceTelemetrySnapshot> = _snapshot.asStateFlow()

    private var frameCount = 0
    private var lastFrameCheckNanos = 0L
    private var currentFps = 0
    private var runningFpsTracker = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!runningFpsTracker) return
            if (lastFrameCheckNanos == 0L) {
                lastFrameCheckNanos = frameTimeNanos
            }
            frameCount++
            val elapsedNanos = frameTimeNanos - lastFrameCheckNanos
            if (elapsedNanos >= 1_000_000_000L) {
                currentFps = ((frameCount * 1_000_000_000L) / elapsedNanos).toInt()
                frameCount = 0
                lastFrameCheckNanos = frameTimeNanos
                refresh()
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun start() {
        if (!runningFpsTracker) {
            runningFpsTracker = true
            frameCount = 0
            lastFrameCheckNanos = 0L
            runCatching { Choreographer.getInstance().postFrameCallback(frameCallback) }
        }
        refresh()
    }

    fun stop() {
        runningFpsTracker = false
        runCatching { Choreographer.getInstance().removeFrameCallback(frameCallback) }
    }

    fun refresh() {
        _snapshot.value = readSnapshot(currentFps)
    }

    private fun readSnapshot(fps: Int): DeviceTelemetrySnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)
        val recommendedRam = when {
            totalRamMb >= 10000 -> 4096
            totalRamMb >= 7000 -> 3072
            totalRamMb >= 5000 -> 2048
            totalRamMb >= 3000 -> 1536
            else -> 1024
        }

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batterySaver = pm?.isPowerSaveMode == true
        val (thermalLabel, throttled) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
            when (pm.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Nominal" to false
                PowerManager.THERMAL_STATUS_LIGHT -> "Warm (Light)" to false
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate Load" to true
                PowerManager.THERMAL_STATUS_SEVERE -> "Severe Heat" to true
                PowerManager.THERMAL_STATUS_CRITICAL -> "Critical Heat" to true
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Emergency Thermal" to true
                else -> "Unavailable" to false
            }
        } else {
            "API <29 (N/A)" to false
        }

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val vulkanSupported = context.packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
        val glEsVersion = am?.deviceConfigurationInfo?.glEsVersion ?: "3.0"

        val statFs = runCatching { StatFs(context.filesDir.absolutePath) }.getOrElse {
            StatFs(Environment.getDataDirectory().absolutePath)
        }
        val freeBytes = statFs.availableBytes
        val totalBytes = statFs.totalBytes

        val online = isNetworkAvailable()

        return DeviceTelemetrySnapshot(
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            usedRamMb = usedRamMb,
            lowMemory = memInfo.lowMemory,
            recommendedRamMb = recommendedRam,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            thermalStatusLabel = thermalLabel,
            isThermallyThrottled = throttled,
            isBatterySaverOn = batterySaver,
            batteryPercent = batteryPct,
            isCharging = charging,
            vulkanSupported = vulkanSupported,
            openGlEsVersion = glEsVersion,
            freeStorageBytes = freeBytes,
            totalStorageBytes = totalBytes,
            measuredUiFps = fps,
            isOnline = online
        )
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

data class LogEntry(
    val timestamp: String,
    val level: String,
    val tag: String,
    val message: String
)

class DiagnosticsLogger(private val context: Context) {
    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    @Volatile
    var verboseEnabled: Boolean = false

    @Volatile
    var keepFileLogs: Boolean = true

    @Volatile
    var crashReportsEnabled: Boolean = true

    private val formatter = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun log(level: String, tag: String, message: String) {
        if (level.equals("DEBUG", ignoreCase = true) && !verboseEnabled) return
        val safeMessage = com.example.draevx.core.preferences.SettingsValidator.redactSensitiveText(message)
        val entry = LogEntry(
            timestamp = formatter.format(Date()),
            level = level,
            tag = tag,
            message = safeMessage
        )
        _logs.value = (_logs.value + entry).takeLast(400)
        if (keepFileLogs) {
            runCatching {
                val logDir = File(context.filesDir, "logs").apply { mkdirs() }
                File(logDir, "draevx_latest.log").appendText("[${entry.timestamp}][${entry.level}][${entry.tag}] ${entry.message}\n")
            }
        }
    }

    fun recordCrashReport(title: String, details: String) {
        if (!crashReportsEnabled) return
        val safeDetails = com.example.draevx.core.preferences.SettingsValidator.redactSensitiveText(details)
        log("ERROR", "Crash", "$title — saved local crash report")
        runCatching {
            val crashDir = File(context.filesDir, "logs/crashes").apply { mkdirs() }
            val file = File(crashDir, "crash_${System.currentTimeMillis()}.txt")
            file.writeText(
                buildString {
                    appendLine("=== DRAEVX CRASH REPORT ===")
                    appendLine("Title: $title")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
                    appendLine("===========================")
                    appendLine(safeDetails)
                }
            )
        }
    }

    fun listCrashReports(): List<File> {
        val crashDir = File(context.filesDir, "logs/crashes")
        if (!crashDir.exists()) return emptyList()
        return crashDir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }.orEmpty()
    }

    fun clear() {
        _logs.value = emptyList()
        runCatching { File(context.filesDir, "logs/draevx_latest.log").delete() }
        runCatching {
            File(context.filesDir, "logs/crashes").listFiles()?.forEach { it.delete() }
        }
    }

    fun exportLogText(extraHeader: String = ""): String {
        val raw = buildString {
            appendLine("=== DRAEVX DIAGNOSTIC LOG ===")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("Note: Tokens, credentials, and secrets are automatically stripped.")
            if (extraHeader.isNotBlank()) {
                appendLine(extraHeader)
            }
            appendLine("=============================")
            _logs.value.forEach {
                appendLine("[${it.timestamp}][${it.level}][${it.tag}] ${it.message}")
            }
        }
        return com.example.draevx.core.preferences.SettingsValidator.redactSensitiveText(raw)
    }
}
