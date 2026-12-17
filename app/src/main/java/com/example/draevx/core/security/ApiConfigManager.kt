package com.example.draevx.core.security

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.squareup.moshi.Moshi
import java.io.File

data class ParsedApiConfig(
    val microsoftClientId: String = "",
    val curseForgeApiKey: String = ""
)

data class ApiConfigStatus(
    val configFilePath: String = "",
    val configFileExists: Boolean = false,
    val microsoftConfigured: Boolean = false,
    val microsoftSource: String = "Not Configured",
    val microsoftMasked: String = "Not set",
    val curseForgeConfigured: Boolean = false,
    val curseForgeSource: String = "Not Configured",
    val curseForgeMasked: String = "Not set"
)

object ApiConfigParser {
    private val PLACEHOLDER_VALUES = setOf("", "UNCONFIGURED", "YOUR_KEY_HERE", "MY_KEY", "REPLACE_ME")
    private val jsonMapAdapter = Moshi.Builder().build().adapter(Map::class.java)

    fun normalizeValue(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.uppercase() in PLACEHOLDER_VALUES) "" else trimmed
    }

    fun maskKey(raw: String): String {
        val clean = normalizeValue(raw)
        if (clean.isEmpty()) return "Not set"
        return if (clean.length <= 6) "••••••" else "${clean.take(3)}••••${clean.takeLast(4)}"
    }

    /**
     * Parses either JSON (`api_config.json`) or simple `KEY=VALUE` `.env`-style config files.
     * Supports both `microsoft_client_id` / `MICROSOFT_CLIENT_ID` and `curseforge_api_key` / `CURSEFORGE_API_KEY`.
     */
    fun parseConfigText(rawText: String): Result<ParsedApiConfig> = runCatching {
        val trimmed = rawText.trim()
        require(trimmed.isNotEmpty()) { "Config file is empty." }

        if (trimmed.startsWith("{")) {
            val map = jsonMapAdapter.fromJson(trimmed)
                ?: throw IllegalArgumentException("Invalid JSON object in config file.")
            fun readStr(vararg keys: String): String {
                for (k in keys) {
                    val value = map[k]?.toString().orEmpty()
                    if (value.isNotBlank()) return value
                }
                return ""
            }
            val ms = normalizeValue(readStr("microsoft_client_id", "MICROSOFT_CLIENT_ID", "microsoftClientId"))
            val cf = normalizeValue(readStr("curseforge_api_key", "CURSEFORGE_API_KEY", "curseForgeApiKey"))
            ParsedApiConfig(microsoftClientId = ms, curseForgeApiKey = cf)
        } else {
            // Support key=value (.env / .properties) format as well
            val map = mutableMapOf<String, String>()
            trimmed.lineSequence().forEach { line ->
                val cleanLine = line.trim()
                if (cleanLine.isEmpty() || cleanLine.startsWith("#")) return@forEach
                val eq = cleanLine.indexOf('=')
                if (eq > 0) {
                    val k = cleanLine.substring(0, eq).trim()
                    val v = cleanLine.substring(eq + 1).trim().trim('"', '\'')
                    map[k.uppercase()] = v
                }
            }
            require(map.isNotEmpty()) { "Unrecognized config format. Use JSON (api_config.json) or KEY=VALUE lines." }
            val ms = normalizeValue(map["MICROSOFT_CLIENT_ID"] ?: map["MICROSOFTCLIENTID"])
            val cf = normalizeValue(map["CURSEFORGE_API_KEY"] ?: map["CURSEFORGEAPIKEY"])
            ParsedApiConfig(microsoftClientId = ms, curseForgeApiKey = cf)
        }
    }

    fun formatTemplateJson(
        microsoftClientId: String = "UNCONFIGURED",
        curseForgeApiKey: String = "UNCONFIGURED"
    ): String {
        val msVal = microsoftClientId.trim().ifBlank { "UNCONFIGURED" }
        val cfVal = curseForgeApiKey.trim().ifBlank { "UNCONFIGURED" }
        return buildString {
            appendLine("{")
            appendLine("  \"microsoft_client_id\": \"${escapeJson(msVal)}\",")
            appendLine("  \"curseforge_api_key\": \"${escapeJson(cfVal)}\"")
            append("}")
        }
    }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "").replace("\r", "")
}

/**
 * Manages both MICROSOFT_CLIENT_ID and CURSEFORGE_API_KEY from a unified config file
 * (`<filesDir>/config/api_config.json`) with Android Keystore backup and `.env` / BuildConfig fallback.
 */
class ApiConfigManager(
    private val context: Context,
    private val tokenVault: KeyStoreTokenVault
) {
    companion object {
        private const val VAULT_MS_KEY = "config_microsoft_client_id"
        private const val VAULT_CF_KEY = "config_curseforge_api_key"
    }

    val configDir: File get() = File(context.filesDir, "config").apply { mkdirs() }
    val configFile: File get() = File(configDir, "api_config.json")

    private var fileConfig = ParsedApiConfig()

    private val _status = MutableStateFlow(ApiConfigStatus())
    val status: StateFlow<ApiConfigStatus> = _status.asStateFlow()

    init {
        ensureTemplateFileExists()
        reloadFromDisk()
    }

    private fun ensureTemplateFileExists() {
        runCatching {
            if (!configFile.exists()) {
                configFile.writeText(ApiConfigParser.formatTemplateJson())
            }
        }
    }

    fun reloadFromDisk(): Result<ApiConfigStatus> = runCatching {
        ensureTemplateFileExists()
        val parsed = if (configFile.exists() && configFile.length() > 0L) {
            ApiConfigParser.parseConfigText(configFile.readText()).getOrDefault(ParsedApiConfig())
        } else {
            ParsedApiConfig()
        }
        fileConfig = parsed
        refreshStatus()
        _status.value
    }

    fun getMicrosoftClientId(): String {
        val fromFile = ApiConfigParser.normalizeValue(fileConfig.microsoftClientId)
        if (fromFile.isNotEmpty()) return fromFile

        val fromVault = ApiConfigParser.normalizeValue(tokenVault.readSecret(VAULT_MS_KEY))
        if (fromVault.isNotEmpty()) return fromVault

        return ApiConfigParser.normalizeValue(BuildConfig.MICROSOFT_CLIENT_ID)
    }

    fun getCurseForgeApiKey(): String {
        val fromFile = ApiConfigParser.normalizeValue(fileConfig.curseForgeApiKey)
        if (fromFile.isNotEmpty()) return fromFile

        val fromVault = ApiConfigParser.normalizeValue(tokenVault.readSecret(VAULT_CF_KEY))
        if (fromVault.isNotEmpty()) return fromVault

        return ApiConfigParser.normalizeValue(BuildConfig.CURSEFORGE_API_KEY)
    }

    fun saveToConfigFile(microsoftClientId: String, curseForgeApiKey: String): Result<ApiConfigStatus> = runCatching {
        val cleanMs = ApiConfigParser.normalizeValue(microsoftClientId)
        val cleanCf = ApiConfigParser.normalizeValue(curseForgeApiKey)

        configDir.mkdirs()
        configFile.writeText(
            ApiConfigParser.formatTemplateJson(
                microsoftClientId = cleanMs.ifEmpty { "UNCONFIGURED" },
                curseForgeApiKey = cleanCf.ifEmpty { "UNCONFIGURED" }
            )
        )

        if (cleanMs.isNotEmpty()) tokenVault.storeSecret(VAULT_MS_KEY, cleanMs) else tokenVault.deleteSecret(VAULT_MS_KEY)
        if (cleanCf.isNotEmpty()) tokenVault.storeSecret(VAULT_CF_KEY, cleanCf) else tokenVault.deleteSecret(VAULT_CF_KEY)

        fileConfig = ParsedApiConfig(cleanMs, cleanCf)
        refreshStatus()
        _status.value
    }

    fun importConfigFileUri(uri: Uri): Result<ApiConfigStatus> = runCatching {
        val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: error("Unable to read selected config file.")
        val parsed = ApiConfigParser.parseConfigText(content).getOrThrow()
        saveToConfigFile(parsed.microsoftClientId, parsed.curseForgeApiKey).getOrThrow()
    }

    fun exportTemplateToUri(uri: Uri): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
            writer.write(ApiConfigParser.formatTemplateJson())
        } ?: error("Unable to write config template.")
    }

    fun resetConfigFile(): Result<ApiConfigStatus> = saveToConfigFile("", "")

    private fun refreshStatus() {
        val msFile = ApiConfigParser.normalizeValue(fileConfig.microsoftClientId)
        val msVault = ApiConfigParser.normalizeValue(tokenVault.readSecret(VAULT_MS_KEY))
        val msEnv = ApiConfigParser.normalizeValue(BuildConfig.MICROSOFT_CLIENT_ID)
        val (msVal, msSrc) = when {
            msFile.isNotEmpty() -> msFile to "Config File (api_config.json)"
            msVault.isNotEmpty() -> msVault to "Android Keystore"
            msEnv.isNotEmpty() -> msEnv to "Secrets (.env)"
            else -> "" to "Not Configured"
        }

        val cfFile = ApiConfigParser.normalizeValue(fileConfig.curseForgeApiKey)
        val cfVault = ApiConfigParser.normalizeValue(tokenVault.readSecret(VAULT_CF_KEY))
        val cfEnv = ApiConfigParser.normalizeValue(BuildConfig.CURSEFORGE_API_KEY)
        val (cfVal, cfSrc) = when {
            cfFile.isNotEmpty() -> cfFile to "Config File (api_config.json)"
            cfVault.isNotEmpty() -> cfVault to "Android Keystore"
            cfEnv.isNotEmpty() -> cfEnv to "Secrets (.env)"
            else -> "" to "Not Configured"
        }

        _status.value = ApiConfigStatus(
            configFilePath = configFile.absolutePath,
            configFileExists = configFile.exists(),
            microsoftConfigured = msVal.isNotEmpty(),
            microsoftSource = msSrc,
            microsoftMasked = ApiConfigParser.maskKey(msVal),
            curseForgeConfigured = cfVal.isNotEmpty(),
            curseForgeSource = cfSrc,
            curseForgeMasked = ApiConfigParser.maskKey(cfVal)
        )
    }
}
