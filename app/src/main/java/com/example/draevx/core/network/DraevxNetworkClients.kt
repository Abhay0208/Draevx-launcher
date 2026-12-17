package com.example.draevx.core.network

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object DraevxHttp {
    @Volatile
    private var currentTimeoutSec: Int = 20

    @Volatile
    private var currentProxyEnabled: Boolean = false

    @Volatile
    private var currentProxyType: String = "HTTP"

    @Volatile
    private var currentProxyHost: String = ""

    @Volatile
    private var currentProxyPort: Int = 8080

    @Volatile
    private var currentKeepAlive: Boolean = true

    @Volatile
    private var _client: OkHttpClient = buildClient()

    val client: OkHttpClient
        get() = _client

    private fun buildClient(): OkHttpClient {
        val timeout = currentTimeoutSec.coerceIn(5, 90).toLong()
        val builder = OkHttpClient.Builder()
            .connectTimeout(timeout, TimeUnit.SECONDS)
            .readTimeout((timeout + 10L).coerceAtMost(120L), TimeUnit.SECONDS)
            .writeTimeout(timeout, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val reqBuilder = chain.request().newBuilder()
                    .header("User-Agent", "DRAEVX-Launcher/1.0 (Android; Minecraft Java Launcher)")
                if (!currentKeepAlive) {
                    reqBuilder.header("Connection", "close")
                }
                chain.proceed(reqBuilder.build())
            }
        if (currentProxyEnabled && currentProxyHost.isNotBlank() && currentProxyPort in 1..65535) {
            val type = if (currentProxyType.equals("SOCKS", ignoreCase = true)) {
                java.net.Proxy.Type.SOCKS
            } else {
                java.net.Proxy.Type.HTTP
            }
            builder.proxy(java.net.Proxy(type, java.net.InetSocketAddress.createUnresolved(currentProxyHost, currentProxyPort)))
        }
        return builder.build()
    }

    @Synchronized
    fun configure(
        timeoutSec: Int,
        proxyEnabled: Boolean,
        proxyType: String,
        proxyHost: String,
        proxyPort: Int,
        keepAlive: Boolean
    ) {
        val clampedTimeout = timeoutSec.coerceIn(5, 90)
        val cleanHost = proxyHost.trim().substringBefore('/').substringBefore(' ')
        val clampedPort = proxyPort.coerceIn(1, 65535)
        val effectiveProxy = proxyEnabled && cleanHost.isNotBlank()
        if (clampedTimeout == currentTimeoutSec &&
            effectiveProxy == currentProxyEnabled &&
            proxyType == currentProxyType &&
            cleanHost == currentProxyHost &&
            clampedPort == currentProxyPort &&
            keepAlive == currentKeepAlive
        ) {
            return
        }
        currentTimeoutSec = clampedTimeout
        currentProxyEnabled = effectiveProxy
        currentProxyType = proxyType
        currentProxyHost = cleanHost
        currentProxyPort = clampedPort
        currentKeepAlive = keepAlive
        _client = buildClient()
    }

    suspend fun getString(url: String, headers: Map<String, String> = emptyMap()): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(url.startsWith("https://")) { "Only HTTPS endpoints are permitted." }
                val builder = Request.Builder().url(url).get()
                headers.forEach { (k, v) -> builder.header(k, v) }
                client.newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code}: ${resp.message}")
                    }
                    resp.body?.string() ?: error("Empty response body")
                }
            }
        }

    suspend fun postJson(url: String, jsonBody: String, headers: Map<String, String> = emptyMap()): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(url.startsWith("https://")) { "Only HTTPS endpoints are permitted." }
                val body = jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
                val builder = Request.Builder().url(url).post(body)
                headers.forEach { (k, v) -> builder.header(k, v) }
                client.newCall(builder.build()).execute().use { resp ->
                    val text = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code}: ${text.take(240)}")
                    }
                    text
                }
            }
        }

    suspend fun headOk(url: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            require(url.startsWith("https://"))
            val req = Request.Builder().url(url).head().build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }
}

/**
 * Enforces that all Minecraft game jars, libraries, mod loaders, mods, and modpacks come exclusively
 * from verified official upstream domains over HTTPS.
 */
object OfficialPackageRegistry {
    private val OFFICIAL_MINECRAFT_HOSTS = setOf(
        "piston-meta.mojang.com",
        "piston-data.mojang.com",
        "launcher.mojang.com",
        "launchermeta.mojang.com",
        "libraries.minecraft.net",
        "resources.download.minecraft.net",
        "api.modrinth.com",
        "cdn.modrinth.com",
        "cdn-raw.modrinth.com",
        "meta.fabricmc.net",
        "maven.fabricmc.net",
        "meta.quiltmc.org",
        "maven.quiltmc.org",
        "maven.minecraftforge.net",
        "files.minecraftforge.net",
        "maven.neoforged.net",
        "repo1.maven.org",
        "maven.creeperhost.net",
        "libraries.minecraft.net"
    )

    private val OFFICIAL_MEDIA_HOSTS = setOf(
        "graphql.anilist.co",
        "s4.anilist.co",
        "api.jikan.moe",
        "cdn.myanimelist.net",
        "raw.githubusercontent.com",
        "github.com",
        "objects.githubusercontent.com"
    )

    fun extractHost(url: String): String? {
        if (!url.startsWith("https://", ignoreCase = true)) return null
        val afterScheme = url.substringAfter("://")
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val host = authority.substringAfterLast('@').substringBefore(':').lowercase()
        return host.takeIf { it.isNotBlank() }
    }

    fun isOfficialMinecraftPackageUrl(url: String): Boolean {
        val host = extractHost(url) ?: return false
        return host in OFFICIAL_MINECRAFT_HOSTS ||
            host.endsWith(".mojang.com") ||
            host.endsWith(".minecraft.net") ||
            host.endsWith(".modrinth.com") ||
            host.endsWith(".fabricmc.net") ||
            host.endsWith(".quiltmc.org") ||
            host.endsWith(".minecraftforge.net") ||
            host.endsWith(".neoforged.net")
    }

    fun isAllowedDownloadUrl(url: String, category: String): Boolean {
        val host = extractHost(url) ?: return false
        return when (category) {
            "Minecraft", "Mod", "Modpack", "Loader", "Resource Pack", "Shader Pack", "World / Datapack" ->
                isOfficialMinecraftPackageUrl(url)
            else -> isOfficialMinecraftPackageUrl(url) || host in OFFICIAL_MEDIA_HOSTS || host.endsWith(".anilist.co") || host.endsWith(".myanimelist.net")
        }
    }

    /**
     * Converts a Maven coordinate (`group:artifact:version[:classifier]`) into a relative path
     * matching the official Mojang/Fabric/Quilt/Forge repository layout.
     */
    fun mavenCoordinateToPath(coordinate: String): String? {
        val parts = coordinate.trim().split(":")
        if (parts.size < 3) return null
        val groupPath = parts[0].replace('.', '/')
        val artifact = parts[1]
        val versionAndExt = parts[2].split("@")
        val version = versionAndExt[0]
        val ext = if (versionAndExt.size > 1) versionAndExt[1] else "jar"
        val classifierPart = parts.getOrNull(3)?.split("@")?.firstOrNull()?.takeIf { it.isNotBlank() }
        val fileName = if (classifierPart != null) "$artifact-$version-$classifierPart.$ext" else "$artifact-$version.$ext"
        return "$groupPath/$artifact/$version/$fileName"
    }

    fun resolveMavenUrl(baseRepoUrl: String, coordinate: String): Pair<String, String>? {
        val relPath = mavenCoordinateToPath(coordinate) ?: return null
        val cleanBase = baseRepoUrl.trim().ifBlank { "https://libraries.minecraft.net/" }
        val normalizedBase = if (cleanBase.endsWith("/")) cleanBase else "$cleanBase/"
        return relPath to "$normalizedBase$relPath"
    }
}

// =========================================================================
// 1. MOJANG PISTON META API (OFFICIAL MINECRAFT VERSION MANIFEST)
// =========================================================================

data class MojangVersionSummary(
    val id: String,
    val type: String, // release, snapshot, old_beta, old_alpha
    val url: String,
    val releaseTime: String,
    val sha1: String
)

data class MojangLibraryArtifact(
    val name: String,
    val relativePath: String,
    val url: String,
    val sha1: String,
    val size: Long
)

data class MojangVersionDetails(
    val id: String,
    val type: String,
    val mainClass: String,
    val requiredJavaVersion: Int,
    val clientJarUrl: String,
    val clientJarSha1: String,
    val clientJarSize: Long,
    val assetIndexId: String,
    val assetIndexUrl: String,
    val assetIndexSha1: String,
    val libraries: List<MojangLibraryArtifact>,
    val libraryCount: Int,
    val rawJson: String
)

data class MojangManifestResult(
    val latestRelease: String,
    val latestSnapshot: String,
    val versions: List<MojangVersionSummary>
)

class MojangApiClient {
    companion object {
        private const val MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"

        /**
         * Evaluates Mojang library OS rules for Linux/Android runtime compatibility.
         * Keeps cross-platform JARs and Linux-allowed JARs while skipping Windows/macOS-only artifacts.
         */
        fun isLibraryAllowedForAndroidLinux(rules: JSONArray?): Boolean {
            if (rules == null || rules.length() == 0) return true
            var allowed = false
            for (i in 0 until rules.length()) {
                val rule = rules.optJSONObject(i) ?: continue
                val action = rule.optString("action", "allow")
                val osObj = rule.optJSONObject("os")
                val matchesOs = if (osObj == null) {
                    true
                } else {
                    val osName = osObj.optString("name", "")
                    osName.isBlank() || osName.equals("linux", ignoreCase = true)
                }
                if (matchesOs) {
                    allowed = action == "allow"
                }
            }
            return allowed
        }
    }

    suspend fun fetchVersionManifestFull(): Result<MojangManifestResult> =
        DraevxHttp.getString(MANIFEST_URL).mapCatching { body ->
            val root = JSONObject(body)
            val latestObj = root.optJSONObject("latest")
            val latestRelease = latestObj?.optString("release").orEmpty()
            val latestSnapshot = latestObj?.optString("snapshot").orEmpty()
            val arr = root.getJSONArray("versions")
            val list = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        MojangVersionSummary(
                            id = obj.getString("id"),
                            type = obj.getString("type"),
                            url = obj.getString("url"),
                            releaseTime = obj.optString("releaseTime"),
                            sha1 = obj.optString("sha1")
                        )
                    )
                }
            }
            MojangManifestResult(
                latestRelease = latestRelease,
                latestSnapshot = latestSnapshot,
                versions = list
            )
        }

    suspend fun fetchVersionManifest(): Result<Pair<String, List<MojangVersionSummary>>> =
        fetchVersionManifestFull().map { it.latestRelease to it.versions }

    suspend fun fetchVersionDetails(versionUrl: String): Result<MojangVersionDetails> =
        DraevxHttp.getString(versionUrl).mapCatching { body ->
            require(OfficialPackageRegistry.isOfficialMinecraftPackageUrl(versionUrl)) {
                "Rejected non-official Mojang metadata URL: $versionUrl"
            }
            val root = JSONObject(body)
            val downloads = root.getJSONObject("downloads")
            val client = downloads.getJSONObject("client")
            val assetIndex = root.optJSONObject("assetIndex")
            val javaVersion = root.optJSONObject("javaVersion")?.optInt("majorVersion", 17) ?: 8
            val librariesArr = root.optJSONArray("libraries")
            val parsedLibraries = buildList {
                if (librariesArr != null) {
                    val seenPaths = hashSetOf<String>()
                    for (i in 0 until librariesArr.length()) {
                        val libObj = librariesArr.optJSONObject(i) ?: continue
                        if (!isLibraryAllowedForAndroidLinux(libObj.optJSONArray("rules"))) continue
                        val name = libObj.optString("name", "")
                        val artifact = libObj.optJSONObject("downloads")?.optJSONObject("artifact")
                        if (artifact != null) {
                            val url = artifact.optString("url", "")
                            val path = artifact.optString("path", "")
                            val sha1 = artifact.optString("sha1", "")
                            val size = artifact.optLong("size", 0L)
                            if (url.startsWith("https://") && path.isNotBlank() && seenPaths.add(path)) {
                                add(
                                    MojangLibraryArtifact(
                                        name = name.ifBlank { path.substringAfterLast('/') },
                                        relativePath = path,
                                        url = url,
                                        sha1 = sha1,
                                        size = size
                                    )
                                )
                            }
                        } else if (name.isNotBlank() && !libObj.has("natives")) {
                            // Legacy Mojang JSON format (e.g. old_beta/old_alpha) uses Maven coordinate without downloads.artifact
                            val resolved = OfficialPackageRegistry.resolveMavenUrl(
                                libObj.optString("url", "https://libraries.minecraft.net/"),
                                name
                            )
                            if (resolved != null && seenPaths.add(resolved.first)) {
                                add(
                                    MojangLibraryArtifact(
                                        name = name,
                                        relativePath = resolved.first,
                                        url = resolved.second,
                                        sha1 = "",
                                        size = 0L
                                    )
                                )
                            }
                        }
                    }
                }
            }
            MojangVersionDetails(
                id = root.getString("id"),
                type = root.optString("type", "release"),
                mainClass = root.optString("mainClass", "net.minecraft.client.main.Main"),
                requiredJavaVersion = javaVersion,
                clientJarUrl = client.getString("url"),
                clientJarSha1 = client.optString("sha1"),
                clientJarSize = client.optLong("size", 0L),
                assetIndexId = assetIndex?.optString("id").orEmpty().ifBlank { root.optString("assets", "legacy") },
                assetIndexUrl = assetIndex?.optString("url").orEmpty(),
                assetIndexSha1 = assetIndex?.optString("sha1").orEmpty(),
                libraries = parsedLibraries,
                libraryCount = parsedLibraries.size,
                rawJson = body
            )
        }
}

data class MojangAssetObject(
    val logicalPath: String,
    val hash: String,
    val size: Long
) {
    val prefix: String get() = hash.take(2)
    val relativeObjectPath: String get() = "objects/$prefix/$hash"
    val downloadUrl: String get() = "https://resources.download.minecraft.net/$prefix/$hash"
}

/**
 * Pure-Kotlin parser for official Mojang asset index JSON files (`assets/indexes/<id>.json`).
 * Extracts SHA-1 hashes and sizes without relying on Android org.json so it runs cleanly on JVM tests.
 */
object MojangAssetIndexParser {
    private val OBJECT_ENTRY_REGEX = Regex(
        "\"([^\"]+)\"\\s*:\\s*\\{\\s*\"hash\"\\s*:\\s*\"([0-9a-fA-F]{40})\"\\s*,\\s*\"size\"\\s*:\\s*(\\d+)"
    )

    fun parseObjects(rawIndexJson: String): List<MojangAssetObject> {
        val seenHashes = hashSetOf<String>()
        val results = mutableListOf<MojangAssetObject>()
        OBJECT_ENTRY_REGEX.findAll(rawIndexJson).forEach { match ->
            val path = match.groupValues[1]
            val hash = match.groupValues[2].lowercase()
            val size = match.groupValues[3].toLongOrNull() ?: 0L
            if (seenHashes.add(hash)) {
                results.add(MojangAssetObject(logicalPath = path, hash = hash, size = size))
            }
        }
        return results
    }
}

// =========================================================================
// 2. MODRINTH API V2 (MODS, MODPACKS, OPTIMIZATION MODS — NO KEY REQUIRED)
// =========================================================================

data class ModrinthProject(
    val projectId: String,
    val slug: String,
    val title: String,
    val description: String,
    val author: String,
    val projectType: String, // mod, modpack
    val iconUrl: String?,
    val galleryUrls: List<String>,
    val categories: List<String>,
    val downloads: Long,
    val versions: List<String>,
    val license: String,
    val dateModified: String
)

data class ModrinthFileVersion(
    val versionId: String,
    val projectId: String,
    val versionNumber: String,
    val name: String,
    val loaders: List<String>,
    val gameVersions: List<String>,
    val fileName: String,
    val downloadUrl: String,
    val sha1: String?,
    val fileSizeBytes: Long,
    val requiredDependencyProjectIds: List<String>
)

class ModrinthApiClient {
    companion object {
        private const val BASE = "https://api.modrinth.com/v2"
    }

    suspend fun searchProjects(
        query: String = "",
        projectType: String = "modpack", // modpack, mod, resourcepack, shader, datapack
        mcVersion: String? = null,
        loader: String? = null,
        category: String? = null,
        sortIndex: String = "downloads", // downloads, relevance, updated, follows
        limit: Int = 20
    ): Result<List<ModrinthProject>> {
        val facets = mutableListOf<List<String>>()
        facets.add(listOf("project_type:$projectType"))
        if (!mcVersion.isNullOrBlank()) {
            facets.add(listOf("versions:$mcVersion"))
        }
        val loaderApplies = projectType == "mod" || projectType == "modpack"
        if (loaderApplies && !loader.isNullOrBlank() && !loader.equals("Vanilla", ignoreCase = true)) {
            facets.add(listOf("categories:${loader.lowercase()}"))
        }
        if (!category.isNullOrBlank() && category != "All") {
            facets.add(listOf("categories:${category.lowercase()}"))
        }
        val facetsJson = JSONArray().apply {
            facets.forEach { group ->
                put(JSONArray().apply { group.forEach { put(it) } })
            }
        }.toString()

        val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
        val encodedFacets = URLEncoder.encode(facetsJson, "UTF-8")
        val url = "$BASE/search?query=$encodedQuery&facets=$encodedFacets&index=$sortIndex&limit=$limit"

        return DraevxHttp.getString(url).mapCatching { body ->
            val root = JSONObject(body)
            val hits = root.getJSONArray("hits")
            buildList(hits.length()) {
                for (i in 0 until hits.length()) {
                    val item = hits.getJSONObject(i)
                    val catsArr = item.optJSONArray("categories")
                    val cats = buildList {
                        if (catsArr != null) {
                            for (c in 0 until catsArr.length()) add(catsArr.optString(c))
                        }
                    }
                    val verArr = item.optJSONArray("versions")
                    val vers = buildList {
                        if (verArr != null) {
                            for (v in 0 until verArr.length()) add(verArr.optString(v))
                        }
                    }
                    val galArr = item.optJSONArray("gallery")
                    val gallery = buildList {
                        if (galArr != null) {
                            for (g in 0 until galArr.length()) add(galArr.optString(g))
                        }
                    }
                    add(
                        ModrinthProject(
                            projectId = item.getString("project_id"),
                            slug = item.optString("slug"),
                            title = item.optString("title"),
                            description = item.optString("description"),
                            author = item.optString("author", "Community"),
                            projectType = item.optString("project_type", projectType),
                            iconUrl = item.optString("icon_url").takeIf { it.isNotBlank() && it != "null" },
                            galleryUrls = gallery,
                            categories = cats,
                            downloads = item.optLong("downloads", 0L),
                            versions = vers,
                            license = item.optString("license", "Open Source"),
                            dateModified = item.optString("date_modified")
                        )
                    )
                }
            }
        }
    }

    suspend fun getCompatibleVersion(
        projectIdOrSlug: String,
        mcVersion: String,
        loader: String,
        projectType: String = "mod"
    ): Result<ModrinthFileVersion?> {
        val loaderApplies = projectType == "mod" || projectType == "modpack"
        val loaderParam = if (!loaderApplies || loader.equals("Vanilla", ignoreCase = true) || loader.isBlank()) {
            ""
        } else {
            "&loaders=" + URLEncoder.encode("[\"${loader.lowercase()}\"]", "UTF-8")
        }
        val gameVerParam = URLEncoder.encode("[\"$mcVersion\"]", "UTF-8")
        val url = "$BASE/project/$projectIdOrSlug/version?game_versions=$gameVerParam$loaderParam"
        return DraevxHttp.getString(url).mapCatching { body ->
            val arr = JSONArray(body)
            if (arr.length() == 0) return@mapCatching null
            val first = arr.getJSONObject(0)
            val files = first.getJSONArray("files")
            if (files.length() == 0) return@mapCatching null
            var chosen = files.getJSONObject(0)
            for (i in 0 until files.length()) {
                val f = files.getJSONObject(i)
                if (f.optBoolean("primary", false)) {
                    chosen = f
                    break
                }
            }
            val depsArr = first.optJSONArray("dependencies")
            val reqDeps = buildList {
                if (depsArr != null) {
                    for (d in 0 until depsArr.length()) {
                        val dep = depsArr.getJSONObject(d)
                        if (dep.optString("dependency_type") == "required") {
                            val pid = dep.optString("project_id")
                            if (pid.isNotBlank()) add(pid)
                        }
                    }
                }
            }
            val loadersArr = first.optJSONArray("loaders")
            val loaders = buildList {
                if (loadersArr != null) {
                    for (l in 0 until loadersArr.length()) add(loadersArr.optString(l))
                }
            }
            val gvsArr = first.optJSONArray("game_versions")
            val gvs = buildList {
                if (gvsArr != null) {
                    for (g in 0 until gvsArr.length()) add(gvsArr.optString(g))
                }
            }
            ModrinthFileVersion(
                versionId = first.getString("id"),
                projectId = first.getString("project_id"),
                versionNumber = first.optString("version_number"),
                name = first.optString("name"),
                loaders = loaders,
                gameVersions = gvs,
                fileName = chosen.getString("filename"),
                downloadUrl = chosen.getString("url"),
                sha1 = chosen.optJSONObject("hashes")?.optString("sha1")?.takeIf { it.isNotBlank() },
                fileSizeBytes = chosen.optLong("size", 0L),
                requiredDependencyProjectIds = reqDeps
            )
        }
    }
    suspend fun fetchProjectInfo(projectIdOrSlug: String): Result<ModrinthProject> {
        val url = "$BASE/project/${URLEncoder.encode(projectIdOrSlug.trim(), "UTF-8")}"
        return DraevxHttp.getString(url).mapCatching { body ->
            val item = JSONObject(body)
            val catsArr = item.optJSONArray("categories")
            val cats = buildList {
                if (catsArr != null) {
                    for (c in 0 until catsArr.length()) add(catsArr.optString(c))
                }
            }
            val verArr = item.optJSONArray("game_versions")
            val vers = buildList {
                if (verArr != null) {
                    for (v in 0 until verArr.length()) add(verArr.optString(v))
                }
            }
            ModrinthProject(
                projectId = item.getString("id"),
                slug = item.optString("slug"),
                title = item.optString("title", projectIdOrSlug),
                description = item.optString("description"),
                author = "Modrinth Official",
                projectType = item.optString("project_type", "mod"),
                iconUrl = item.optString("icon_url").takeIf { it.isNotBlank() && it != "null" },
                galleryUrls = emptyList(),
                categories = cats,
                downloads = item.optLong("downloads", 0L),
                versions = vers,
                license = item.optJSONObject("license")?.optString("id").orEmpty().ifBlank { "Open Source" },
                dateModified = item.optString("updated")
            )
        }
    }
}

/**
 * Official Modrinth `.mrpack` manifest (`modrinth.index.json`) data structures and parser.
 */
data class ModpackFileSpec(
    val path: String,
    val downloadUrls: List<String>,
    val sha1: String?,
    val fileSize: Long,
    val clientEnv: String // required, optional, unsupported
)

data class ModpackIndexSpec(
    val name: String,
    val versionId: String,
    val summary: String,
    val mcVersion: String,
    val loaderType: String,
    val loaderVersion: String,
    val files: List<ModpackFileSpec>
)

object ModrinthPackParser {
    fun parseIndexJson(rawJson: String): Result<ModpackIndexSpec> = runCatching {
        val root = JSONObject(rawJson)
        val deps = root.optJSONObject("dependencies") ?: JSONObject()
        val mcVersion = deps.optString("minecraft", "").trim()
        val (loaderType, loaderVersion) = when {
            deps.optString("fabric-loader").isNotBlank() -> "Fabric" to deps.optString("fabric-loader")
            deps.optString("quilt-loader").isNotBlank() -> "Quilt" to deps.optString("quilt-loader")
            deps.optString("neoforge").isNotBlank() -> "NeoForge" to deps.optString("neoforge")
            deps.optString("forge").isNotBlank() -> "Forge" to deps.optString("forge")
            else -> "Vanilla" to ""
        }
        val filesArr = root.optJSONArray("files") ?: JSONArray()
        val files = buildList(filesArr.length()) {
            for (i in 0 until filesArr.length()) {
                val obj = filesArr.optJSONObject(i) ?: continue
                val relPath = obj.optString("path", "").replace('\\', '/').trimStart('/')
                if (relPath.isBlank() || relPath.contains("..")) continue
                val envObj = obj.optJSONObject("env")
                val clientEnv = envObj?.optString("client", "required").orEmpty().ifBlank { "required" }
                val dlArr = obj.optJSONArray("downloads")
                val urls = buildList {
                    if (dlArr != null) {
                        for (u in 0 until dlArr.length()) {
                            val url = dlArr.optString(u)
                            if (url.startsWith("https://")) add(url)
                        }
                    }
                }
                val sha1 = obj.optJSONObject("hashes")?.optString("sha1")?.takeIf { it.isNotBlank() }
                if (urls.isNotEmpty()) {
                    add(
                        ModpackFileSpec(
                            path = relPath,
                            downloadUrls = urls,
                            sha1 = sha1,
                            fileSize = obj.optLong("fileSize", 0L),
                            clientEnv = clientEnv
                        )
                    )
                }
            }
        }
        ModpackIndexSpec(
            name = root.optString("name", "Modrinth Modpack"),
            versionId = root.optString("versionId", ""),
            summary = root.optString("summary", ""),
            mcVersion = mcVersion,
            loaderType = loaderType,
            loaderVersion = loaderVersion,
            files = files
        )
    }
}

// =========================================================================
// 3. REAL MOD LOADER METADATA APIS (FABRIC, QUILT, FORGE, NEOFORGE)
// =========================================================================

data class LoaderLibraryArtifact(
    val coordinate: String,
    val relativePath: String,
    val url: String,
    val sha1: String? = null
)

data class ParsedLoaderProfile(
    val loaderType: String,
    val mcVersion: String,
    val loaderVersion: String,
    val mainClass: String,
    val libraries: List<LoaderLibraryArtifact>,
    val installerUrl: String? = null,
    val installerSha1: String? = null,
    val rawJson: String
)

class LoaderMetaClient {

    suspend fun fetchLoaderVersions(loaderType: String, mcVersion: String): Result<List<String>> {
        val cleanMc = mcVersion.trim()
        if (cleanMc.isBlank()) return Result.success(emptyList())
        return when (loaderType.lowercase()) {
            "vanilla" -> Result.success(listOf("Built-in"))
            "fabric" -> fetchFabricOrQuilt("https://meta.fabricmc.net/v2/versions/loader/${URLEncoder.encode(cleanMc, "UTF-8")}")
            "quilt" -> fetchFabricOrQuilt("https://meta.quiltmc.org/v3/versions/loader/${URLEncoder.encode(cleanMc, "UTF-8")}")
            "forge" -> fetchForgeVersions(cleanMc)
            "neoforge" -> fetchNeoForgeVersions(cleanMc)
            else -> Result.success(emptyList())
        }
    }

    suspend fun fetchLoaderProfileJson(
        loaderType: String,
        mcVersion: String,
        loaderVersion: String
    ): Result<String> {
        val encMc = URLEncoder.encode(mcVersion.trim(), "UTF-8")
        val encLoader = URLEncoder.encode(loaderVersion.trim(), "UTF-8")
        return when (loaderType.lowercase()) {
            "vanilla" -> Result.success(
                JSONObject().apply {
                    put("loader", "Vanilla")
                    put("mcVersion", mcVersion)
                    put("mainClass", "net.minecraft.client.main.Main")
                    put("status", "ready")
                }.toString(2)
            )
            "fabric" -> DraevxHttp.getString("https://meta.fabricmc.net/v2/versions/loader/$encMc/$encLoader/profile/json")
            "quilt" -> DraevxHttp.getString("https://meta.quiltmc.org/v3/versions/loader/$encMc/$encLoader/profile/json")
            "forge" -> {
                val fullCoord = if (loaderVersion.startsWith("$mcVersion-")) loaderVersion else "$mcVersion-$loaderVersion"
                val installerUrl = "https://maven.minecraftforge.net/net/minecraftforge/forge/$fullCoord/forge-$fullCoord-installer.jar"
                val exists = DraevxHttp.headOk(installerUrl)
                if (!exists) {
                    return Result.failure(IllegalStateException("Official Forge installer not found at $installerUrl"))
                }
                val sha1 = DraevxHttp.getString("$installerUrl.sha1").getOrNull()?.trim()?.take(40).orEmpty()
                Result.success(
                    JSONObject().apply {
                        put("loader", "Forge")
                        put("mcVersion", mcVersion)
                        put("loaderVersion", loaderVersion)
                        put("mainClass", "cpw.mods.bootstraplauncher.BootstrapLauncher")
                        put("artifactCoordinate", "net.minecraftforge:forge:$fullCoord")
                        put("installerUrl", installerUrl)
                        put("installerSha1", sha1)
                        put("metadataSource", "maven.minecraftforge.net")
                    }.toString(2)
                )
            }
            "neoforge" -> {
                val installerUrl = "https://maven.neoforged.net/releases/net/neoforged/neoforge/$loaderVersion/neoforge-$loaderVersion-installer.jar"
                val exists = DraevxHttp.headOk(installerUrl)
                if (!exists) {
                    return Result.failure(IllegalStateException("Official NeoForge installer not found at $installerUrl"))
                }
                val sha1 = DraevxHttp.getString("$installerUrl.sha1").getOrNull()?.trim()?.take(40).orEmpty()
                Result.success(
                    JSONObject().apply {
                        put("loader", "NeoForge")
                        put("mcVersion", mcVersion)
                        put("loaderVersion", loaderVersion)
                        put("mainClass", "cpw.mods.bootstraplauncher.BootstrapLauncher")
                        put("artifactCoordinate", "net.neoforged:neoforge:$loaderVersion")
                        put("installerUrl", installerUrl)
                        put("installerSha1", sha1)
                        put("metadataSource", "maven.neoforged.net")
                    }.toString(2)
                )
            }
            else -> Result.failure(IllegalArgumentException("Unsupported loader: $loaderType"))
        }
    }

    fun parseLoaderProfile(
        rawJson: String,
        loaderType: String,
        mcVersion: String,
        loaderVersion: String
    ): ParsedLoaderProfile {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: JSONObject()
        val defaultMain = when (loaderType.lowercase()) {
            "fabric" -> "net.fabricmc.loader.impl.launch.knot.KnotClient"
            "quilt" -> "org.quiltmc.loader.impl.launch.knot.KnotClient"
            "forge", "neoforge" -> "cpw.mods.bootstraplauncher.BootstrapLauncher"
            else -> "net.minecraft.client.main.Main"
        }
        val mainClass = obj.optString("mainClass").ifBlank { defaultMain }
        val defaultRepo = when (loaderType.lowercase()) {
            "fabric" -> "https://maven.fabricmc.net/"
            "quilt" -> "https://maven.quiltmc.org/repository/release/"
            "forge" -> "https://maven.minecraftforge.net/"
            "neoforge" -> "https://maven.neoforged.net/releases/"
            else -> "https://libraries.minecraft.net/"
        }
        val libsArr = obj.optJSONArray("libraries")
        val libraries = buildList {
            if (libsArr != null) {
                val seen = hashSetOf<String>()
                for (i in 0 until libsArr.length()) {
                    val lib = libsArr.optJSONObject(i) ?: continue
                    val coord = lib.optString("name", "")
                    if (coord.isBlank()) continue
                    val repoUrl = lib.optString("url", "").ifBlank { defaultRepo }
                    val resolved = OfficialPackageRegistry.resolveMavenUrl(repoUrl, coord) ?: continue
                    val sha1 = lib.optString("sha1", "").takeIf { it.isNotBlank() }
                    if (seen.add(resolved.first)) {
                        add(
                            LoaderLibraryArtifact(
                                coordinate = coord,
                                relativePath = resolved.first,
                                url = resolved.second,
                                sha1 = sha1
                            )
                        )
                    }
                }
            }
        }
        val installerUrl = obj.optString("installerUrl", "").takeIf { it.startsWith("https://") }
        val installerSha1 = obj.optString("installerSha1", "").takeIf { it.isNotBlank() }
        return ParsedLoaderProfile(
            loaderType = loaderType,
            mcVersion = mcVersion,
            loaderVersion = loaderVersion,
            mainClass = mainClass,
            libraries = libraries,
            installerUrl = installerUrl,
            installerSha1 = installerSha1,
            rawJson = rawJson
        )
    }

    private suspend fun fetchFabricOrQuilt(url: String): Result<List<String>> {
        return DraevxHttp.getString(url).mapCatching { body ->
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until minOf(arr.length(), 20)) {
                    val loaderObj = arr.getJSONObject(i).optJSONObject("loader")
                    val ver = loaderObj?.optString("version")
                    if (!ver.isNullOrBlank()) add(ver)
                }
            }
        }
    }

    private suspend fun fetchForgeVersions(mcVersion: String): Result<List<String>> {
        // Primary: official Forge Maven XML metadata (strictly filtered by "$mcVersion-")
        val mavenRes = DraevxHttp.getString("https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml")
            .mapCatching { xml ->
                val prefix = "$mcVersion-"
                val regex = Regex("<version>([^<]+)</version>")
                regex.findAll(xml)
                    .map { it.groupValues[1].trim() }
                    .filter { it.startsWith(prefix) }
                    .map { it.removePrefix(prefix) }
                    .toList()
                    .reversed()
                    .take(20)
            }
        if (mavenRes.isSuccess && !mavenRes.getOrNull().isNullOrEmpty()) {
            return mavenRes
        }
        // Secondary: official Forge promotions_slim.json
        return DraevxHttp.getString("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json")
            .mapCatching { body ->
                val promos = JSONObject(body).optJSONObject("promos") ?: return@mapCatching emptyList()
                buildList {
                    promos.optString("$mcVersion-recommended").takeIf { it.isNotBlank() }?.let { add(it) }
                    promos.optString("$mcVersion-latest").takeIf { it.isNotBlank() && it !in this }?.let { add(it) }
                }
            }
    }

    private suspend fun fetchNeoForgeVersions(mcVersion: String): Result<List<String>> {
        val neoPrefix = neoForgePrefixForMinecraft(mcVersion) ?: return Result.success(emptyList())
        return DraevxHttp.getString("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge")
            .mapCatching { body ->
                val arr = JSONObject(body).optJSONArray("versions") ?: return@mapCatching emptyList()
                buildList {
                    for (i in arr.length() - 1 downTo 0) {
                        val v = arr.optString(i)
                        if (v.startsWith(neoPrefix)) {
                            add(v)
                            if (size >= 20) break
                        }
                    }
                }
            }
    }

    companion object {
        /**
         * Maps official Minecraft 1.20.2+ versions to NeoForge version prefixes:
         * e.g., "1.21.4" -> "21.4.", "1.21" -> "21.0.", "1.20.4" -> "20.4."
         * Returns null for snapshots or pre-1.20.2 versions where NeoForge is not available.
         */
        fun neoForgePrefixForMinecraft(mcVersion: String): String? {
            val parts = mcVersion.trim().split(".")
            if (parts.size < 2 || parts[0] != "1") return null
            val minor = parts[1].toIntOrNull() ?: return null
            val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
            if (minor < 20 || (minor == 20 && patch < 2)) return null
            return "$minor.$patch."
        }
    }
}

// =========================================================================
// 4. ANILIST GRAPHQL + JIKAN V4 API (REAL LEGITIMATE ANIME ARTWORK)
// =========================================================================

data class OnlineAnimeArtwork(
    val id: String,
    val title: String,
    val category: String,
    val creator: String,
    val source: String, // AniList or Jikan (MyAnimeList)
    val license: String,
    val imageUrl: String,
    val bannerUrl: String?,
    val widthHint: Int,
    val heightHint: Int
)

class AnimeArtworkApiClient {
    companion object {
        private const val ANILIST_ENDPOINT = "https://graphql.anilist.co"
        private const val JIKAN_BASE = "https://api.jikan.moe/v4"

        val CATEGORIES = listOf(
            "Anime Girls",
            "Anime Boys",
            "Fantasy",
            "Cyberpunk",
            "Cute Anime",
            "Dark Anime",
            "Warriors",
            "Japanese Streets",
            "Sakura",
            "Castles",
            "Night Sky",
            "Gaming Backgrounds"
        )
    }

    suspend fun discoverArtwork(category: String, query: String = "", page: Int = 1): Result<List<OnlineAnimeArtwork>> {
        // Use AniList GraphQL as primary fast source, fallback to Jikan v4 if needed
        val primary = if (category == "Anime Girls" || category == "Anime Boys") {
            fetchAniListCharacters(category, query, page)
        } else {
            fetchAniListMedia(category, query, page)
        }
        if (primary.isSuccess && primary.getOrNull()?.isNotEmpty() == true) {
            return primary
        }
        return fetchJikanFallback(category, query, page)
    }

    private suspend fun fetchAniListMedia(category: String, query: String, page: Int): Result<List<OnlineAnimeArtwork>> {
        val (genre, searchTerm) = when {
            query.isNotBlank() -> null to query.trim()
            category == "Fantasy" -> "Fantasy" to null
            category == "Cyberpunk" -> "Sci-Fi" to "cyber"
            category == "Cute Anime" -> "Slice of Life" to null
            category == "Dark Anime" -> "Psychological" to null
            category == "Warriors" -> "Action" to "sword"
            category == "Japanese Streets" -> "Slice of Life" to "Tokyo"
            category == "Sakura" -> "Romance" to "Sakura"
            category == "Castles" -> "Fantasy" to "Castle"
            category == "Night Sky" -> "Drama" to "Star"
            category == "Gaming Backgrounds" -> "Adventure" to "Game"
            else -> "Fantasy" to null
        }

        val gql = """
            query (${"$"}page: Int, ${"$"}perPage: Int, ${"$"}genre: String, ${"$"}search: String) {
              Page(page: ${"$"}page, perPage: ${"$"}perPage) {
                media(type: ANIME, sort: POPULARITY_DESC, isAdult: false, genre: ${"$"}genre, search: ${"$"}search) {
                  id
                  title { romaji english }
                  coverImage { extraLarge large }
                  bannerImage
                  studios(isMain: true) { nodes { name } }
                }
              }
            }
        """.trimIndent()

        val vars = JSONObject().apply {
            put("page", page)
            put("perPage", 16)
            if (genre != null) put("genre", genre)
            if (searchTerm != null) put("search", searchTerm)
        }
        val payload = JSONObject().apply {
            put("query", gql)
            put("variables", vars)
        }.toString()

        return DraevxHttp.postJson(ANILIST_ENDPOINT, payload).mapCatching { body ->
            val mediaArr = JSONObject(body)
                .getJSONObject("data")
                .getJSONObject("Page")
                .getJSONArray("media")

            buildList {
                for (i in 0 until mediaArr.length()) {
                    val m = mediaArr.getJSONObject(i)
                    val titleObj = m.optJSONObject("title")
                    val title = titleObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                        ?: titleObj?.optString("romaji")
                        ?: "Anime Artwork"
                    val cover = m.optJSONObject("coverImage")
                    val banner = m.optString("bannerImage").takeIf { it.startsWith("https://") }
                    val coverUrl = cover?.optString("extraLarge")?.takeIf { it.startsWith("https://") }
                        ?: cover?.optString("large")?.takeIf { it.startsWith("https://") }
                    val studioNodes = m.optJSONObject("studios")?.optJSONArray("nodes")
                    val studio = if (studioNodes != null && studioNodes.length() > 0) {
                        studioNodes.getJSONObject(0).optString("name", "AniList Indexed Studio")
                    } else {
                        "AniList Indexed Studio"
                    }

                    // Prefer landscape banner for wide launcher wallpapers if available
                    val preferredUrl = banner ?: coverUrl ?: continue
                    add(
                        OnlineAnimeArtwork(
                            id = "anilist_media_${m.getInt("id")}",
                            title = title,
                            category = category,
                            creator = studio,
                            source = "AniList API",
                            license = "Personal Wallpaper Use — Attribution to $studio via AniList",
                            imageUrl = preferredUrl,
                            bannerUrl = banner,
                            widthHint = if (banner != null) 1920 else 900,
                            heightHint = if (banner != null) 600 else 1280
                        )
                    )
                }
            }
        }
    }

    private suspend fun fetchAniListCharacters(category: String, query: String, page: Int): Result<List<OnlineAnimeArtwork>> {
        val searchTerm = query.trim().ifBlank { null }
        val targetGender = if (category == "Anime Girls") "Female" else "Male"
        val gql = """
            query (${"$"}page: Int, ${"$"}perPage: Int, ${"$"}search: String) {
              Page(page: ${"$"}page, perPage: ${"$"}perPage) {
                characters(sort: FAVOURITES_DESC, search: ${"$"}search) {
                  id
                  name { full }
                  gender
                  image { large }
                  media(perPage: 1, sort: POPULARITY_DESC) {
                    nodes { title { english romaji } }
                  }
                }
              }
            }
        """.trimIndent()

        val vars = JSONObject().apply {
            put("page", page)
            put("perPage", 30)
            if (searchTerm != null) put("search", searchTerm)
        }
        val payload = JSONObject().apply {
            put("query", gql)
            put("variables", vars)
        }.toString()

        return DraevxHttp.postJson(ANILIST_ENDPOINT, payload).mapCatching { body ->
            val chars = JSONObject(body)
                .getJSONObject("data")
                .getJSONObject("Page")
                .getJSONArray("characters")

            buildList {
                for (i in 0 until chars.length()) {
                    val c = chars.getJSONObject(i)
                    val gender = c.optString("gender", "")
                    if (searchTerm == null && gender.isNotBlank() && !gender.equals(targetGender, ignoreCase = true)) {
                        continue
                    }
                    val img = c.optJSONObject("image")?.optString("large").orEmpty()
                    if (!img.startsWith("https://")) continue
                    val fullName = c.optJSONObject("name")?.optString("full") ?: "Character"
                    val mediaNodes = c.optJSONObject("media")?.optJSONArray("nodes")
                    val series = if (mediaNodes != null && mediaNodes.length() > 0) {
                        val t = mediaNodes.getJSONObject(0).optJSONObject("title")
                        t?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                            ?: t?.optString("romaji")
                            ?: "AniList"
                    } else "AniList"

                    add(
                        OnlineAnimeArtwork(
                            id = "anilist_char_${c.getInt("id")}",
                            title = fullName,
                            category = category,
                            creator = series,
                            source = "AniList API",
                            license = "Personal Customization — Source: $series via AniList",
                            imageUrl = img,
                            bannerUrl = null,
                            widthHint = 460,
                            heightHint = 690
                        )
                    )
                }
            }
        }
    }

    private suspend fun fetchJikanFallback(category: String, query: String, page: Int): Result<List<OnlineAnimeArtwork>> {
        val q = URLEncoder.encode(query.ifBlank { category }, "UTF-8")
        val url = "$JIKAN_BASE/anime?q=$q&sfw=true&limit=14&page=$page"
        return DraevxHttp.getString(url).mapCatching { body ->
            val arr = JSONObject(body).getJSONArray("data")
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val images = obj.optJSONObject("images")?.optJSONObject("jpg")
                    val imgUrl = images?.optString("large_image_url")?.takeIf { it.startsWith("https://") }
                        ?: images?.optString("image_url")?.takeIf { it.startsWith("https://") }
                        ?: continue
                    val studios = obj.optJSONArray("studios")
                    val studio = if (studios != null && studios.length() > 0) {
                        studios.getJSONObject(0).optString("name", "Jikan / MAL")
                    } else "Jikan / MAL"
                    add(
                        OnlineAnimeArtwork(
                            id = "jikan_${obj.getInt("mal_id")}",
                            title = obj.optString("title"),
                            category = category,
                            creator = studio,
                            source = "Jikan API v4",
                            license = "Personal Use — Attributed to $studio via Jikan",
                            imageUrl = imgUrl,
                            bannerUrl = null,
                            widthHint = 600,
                            heightHint = 850
                        )
                    )
                }
            }
        }
    }
}

// =========================================================================
// 5. OFFICIAL MICROSOFT OAUTH2 DEVICE CODE -> XBOX LIVE -> XSTS -> MINECRAFT
// =========================================================================

data class MicrosoftDeviceCodeResponse(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresInSeconds: Int,
    val intervalSeconds: Int,
    val message: String
)

data class MinecraftAuthResult(
    val xuid: String,
    val mcUuid: String,
    val username: String,
    val skinUrl: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
    val ownsMinecraft: Boolean
)

class MicrosoftAuthClient {
    companion object {
        private const val DEVICE_CODE_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode"
        private const val TOKEN_URL = "https://login.microsoftonline.com/consumers/oauth2/v2.0/token"
        private const val XBL_AUTH_URL = "https://user.auth.xboxlive.com/user/authenticate"
        private const val XSTS_AUTH_URL = "https://xsts.auth.xboxlive.com/xsts/authorize"
        private const val MC_LOGIN_URL = "https://api.minecraftservices.com/authentication/login_with_xbox"
        private const val MC_PROFILE_URL = "https://api.minecraftservices.com/minecraft/profile"
    }

    fun isClientIdConfigured(): Boolean {
        val cid = BuildConfig.MICROSOFT_CLIENT_ID
        return cid.isNotBlank() && cid != "UNCONFIGURED"
    }

    suspend fun requestDeviceCode(): Result<MicrosoftDeviceCodeResponse> = withContext(Dispatchers.IO) {
        runCatching {
            require(isClientIdConfigured()) {
                "MICROSOFT_CLIENT_ID is not configured in Secrets. Register an Azure Public Client App and set MICROSOFT_CLIENT_ID in AI Studio Secrets."
            }
            val form = FormBody.Builder()
                .add("client_id", BuildConfig.MICROSOFT_CLIENT_ID)
                .add("scope", "XboxLive.signin offline_access")
                .build()
            val req = Request.Builder().url(DEVICE_CODE_URL).post(form).build()
            DraevxHttp.client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Microsoft Device Code failed (${resp.code}): $text")
                val json = JSONObject(text)
                MicrosoftDeviceCodeResponse(
                    deviceCode = json.getString("device_code"),
                    userCode = json.getString("user_code"),
                    verificationUri = json.optString("verification_uri", "https://www.microsoft.com/link"),
                    expiresInSeconds = json.optInt("expires_in", 900),
                    intervalSeconds = json.optInt("interval", 5),
                    message = json.optString("message")
                )
            }
        }
    }

    suspend fun pollDeviceCodeAndExchange(deviceCode: String): Result<MinecraftAuthResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(isClientIdConfigured()) { "MICROSOFT_CLIENT_ID not configured." }
            val form = FormBody.Builder()
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                .add("client_id", BuildConfig.MICROSOFT_CLIENT_ID)
                .add("device_code", deviceCode)
                .build()
            val tokenResp = DraevxHttp.client.newCall(Request.Builder().url(TOKEN_URL).post(form).build()).execute()
            val tokenBody = tokenResp.body?.string().orEmpty()
            if (!tokenResp.isSuccessful) {
                val err = runCatching { JSONObject(tokenBody).optString("error") }.getOrDefault("auth_pending")
                error(err.ifBlank { "Waiting for Microsoft sign-in confirmation..." })
            }
            val msJson = JSONObject(tokenBody)
            val msAccess = msJson.getString("access_token")
            val msRefresh = msJson.optString("refresh_token")

            exchangeMsTokenForMinecraft(msAccess, msRefresh)
        }
    }

    private suspend fun exchangeMsTokenForMinecraft(msAccess: String, msRefresh: String): MinecraftAuthResult {
        // 1. Xbox Live Auth
        val xblReq = JSONObject().apply {
            put("Properties", JSONObject().apply {
                put("AuthMethod", "RPS")
                put("SiteName", "user.auth.xboxlive.com")
                put("RpsTicket", "d=$msAccess")
            })
            put("RelyingParty", "http://auth.xboxlive.com")
            put("TokenType", "JWT")
        }.toString()
        val xblBody = DraevxHttp.postJson(XBL_AUTH_URL, xblReq).getOrThrow()
        val xblJson = JSONObject(xblBody)
        val xblToken = xblJson.getString("Token")
        val uhs = xblJson.getJSONObject("DisplayClaims").getJSONArray("xui").getJSONObject(0).getString("uhs")

        // 2. XSTS Auth
        val xstsReq = JSONObject().apply {
            put("Properties", JSONObject().apply {
                put("SandboxId", "RETAIL")
                put("UserTokens", JSONArray().put(xblToken))
            })
            put("RelyingParty", "rp://api.minecraftservices.com/")
            put("TokenType", "JWT")
        }.toString()
        val xstsBody = DraevxHttp.postJson(XSTS_AUTH_URL, xstsReq).getOrThrow()
        val xstsJson = JSONObject(xstsBody)
        val xstsToken = xstsJson.getString("Token")
        val xuid = xstsJson.getJSONObject("DisplayClaims").getJSONArray("xui").getJSONObject(0).optString("xid", uhs)

        // 3. Minecraft Services Login
        val mcReq = JSONObject().apply {
            put("identityToken", "XBL3.0 x=$uhs;$xstsToken")
        }.toString()
        val mcBody = DraevxHttp.postJson(MC_LOGIN_URL, mcReq).getOrThrow()
        val mcJson = JSONObject(mcBody)
        val mcAccessToken = mcJson.getString("access_token")
        val expiresIn = mcJson.optLong("expires_in", 86400L)

        // 4. Verify Profile & Minecraft Ownership
        val profileResult = DraevxHttp.getString(
            MC_PROFILE_URL,
            headers = mapOf("Authorization" to "Bearer $mcAccessToken")
        )
        val profileJson = profileResult.getOrNull()?.let { JSONObject(it) }
        val ownsGame = profileJson != null && profileJson.has("id") && profileJson.has("name")
        val uuid = profileJson?.optString("id").orEmpty()
        val username = profileJson?.optString("name").orEmpty().ifBlank { "Unverified Account" }
        val skinUrl = profileJson?.optJSONArray("skins")?.optJSONObject(0)?.optString("url").orEmpty()

        return MinecraftAuthResult(
            xuid = xuid,
            mcUuid = uuid,
            username = username,
            skinUrl = skinUrl,
            accessToken = mcAccessToken,
            refreshToken = msRefresh,
            expiresAtMillis = System.currentTimeMillis() + (expiresIn * 1000L),
            ownsMinecraft = ownsGame
        )
    }
}

// =========================================================================
// 6. REAL MINECRAFT REALMS AVAILABILITY CLIENT (NO SIMULATION)
// =========================================================================

data class MinecraftRealmsStatus(
    val available: Boolean,
    val checkedAtMillis: Long = System.currentTimeMillis(),
    val statusLabel: String,
    val detailMessage: String
)

class MinecraftRealmsClient {
    companion object {
        private const val REALMS_AVAILABLE_URL = "https://pc.realms.minecraft.net/mco/available"
        private const val REALMS_COMPATIBLE_URL = "https://pc.realms.minecraft.net/mco/client/compatible"
    }

    /**
     * Checks real Minecraft Realms service availability & client compatibility using
     * an authenticated Microsoft Minecraft access token. Never simulates Realms access.
     */
    suspend fun checkAvailability(
        isLocalAccount: Boolean,
        ownsMinecraft: Boolean,
        username: String,
        mcUuid: String,
        accessToken: String?,
        mcVersion: String
    ): MinecraftRealmsStatus = withContext(Dispatchers.IO) {
        if (isLocalAccount) {
            return@withContext MinecraftRealmsStatus(
                available = false,
                statusLabel = "Microsoft Account Required",
                detailMessage = "Minecraft Realms requires a signed-in Microsoft account that owns Minecraft: Java Edition. Local Offline accounts cannot join or manage Realms."
            )
        }
        if (!ownsMinecraft || accessToken.isNullOrBlank()) {
            return@withContext MinecraftRealmsStatus(
                available = false,
                statusLabel = "Entitlement Required",
                detailMessage = "Your Microsoft account session is missing a verified Minecraft: Java Edition token. Sign in again in Settings → Accounts."
            )
        }
        val cleanUuid = mcUuid.replace("-", "")
        val cookieHeader = "sid=token:$accessToken:$cleanUuid;user=$username;version=$mcVersion"
        runCatching {
            val availBody = DraevxHttp.getString(
                REALMS_AVAILABLE_URL,
                headers = mapOf("Cookie" to cookieHeader)
            ).getOrThrow().trim()
            val compatBody = DraevxHttp.getString(
                REALMS_COMPATIBLE_URL,
                headers = mapOf("Cookie" to cookieHeader)
            ).getOrDefault("UNKNOWN").trim()

            when {
                availBody.equals("true", ignoreCase = true) && compatBody.equals("COMPATIBLE", ignoreCase = true) ->
                    MinecraftRealmsStatus(
                        available = true,
                        statusLabel = "Realms Available ($mcVersion)",
                        detailMessage = "Microsoft account '$username' is authorized and Minecraft $mcVersion is compatible with Realms."
                    )
                availBody.equals("true", ignoreCase = true) ->
                    MinecraftRealmsStatus(
                        available = false,
                        statusLabel = "Version Outdated ($compatBody)",
                        detailMessage = "Realms service is reachable, but Minecraft $mcVersion returned '$compatBody'. Realms requires the latest official release."
                    )
                else ->
                    MinecraftRealmsStatus(
                        available = false,
                        statusLabel = "Realms Unavailable",
                        detailMessage = "Mojang Realms returned '$availBody' for this account."
                    )
            }
        }.getOrElse { ex ->
            MinecraftRealmsStatus(
                available = false,
                statusLabel = "Realms Check Failed",
                detailMessage = "Could not verify Realms availability over HTTPS: ${ex.message ?: "Network error"}"
            )
        }
    }
}
