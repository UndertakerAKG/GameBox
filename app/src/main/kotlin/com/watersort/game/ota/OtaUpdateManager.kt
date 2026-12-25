package com.watersort.game.ota

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.watersort.game.importer.GameImportResult
import com.watersort.game.importer.GamePackageManager
import com.watersort.game.importer.GameRuntimeType
import com.watersort.game.importer.ImportedGameRecord
import com.watersort.game.importer.SimpleJsonCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Pure semantic version comparator (`"v2.5.1"`, `"2.10.1"`, etc.).
 */
object OtaVersionComparator {
    fun parseParts(version: String): List<Int> {
        val cleaned = version.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+')
        if (cleaned.isEmpty()) return listOf(0)
        return cleaned.split('.').map { it.toIntOrNull() ?: 0 }
    }

    fun compare(a: String, b: String): Int {
        val pa = parseParts(a)
        val pb = parseParts(b)
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun isNewer(remoteVersion: String, currentVersion: String): Boolean =
        compare(remoteVersion, currentVersion) > 0
}

data class AppReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val fallbackApkUrl: String = "",
    val apkSizeBytes: Long,
    val htmlUrl: String,
    val extraMirrorPrefixes: List<String> = emptyList(),
    val sourceLabel: String = "GitCode 国内直连"
)

sealed class AppUpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : AppUpdateCheckResult()
    data class UpToDate(val latestTag: String, val sourceLabel: String = "") : AppUpdateCheckResult()
    data class Error(val message: String) : AppUpdateCheckResult()
}

sealed class ApkInstallLaunchResult {
    data object Launched : ApkInstallLaunchResult()
    data object NeedsUnknownSourcesPermission : ApkInstallLaunchResult()
    data class Error(val message: String) : ApkInstallLaunchResult()
}

data class RemotePluginEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val version: String,
    val iconEmoji: String,
    val category: String,
    val runtimeType: GameRuntimeType,
    val sizeBytes: Long,
    val changelog: String,
    val repoPath: String,
    val downloadUrl: String,
    val fileName: String,
    val accentStartHex: String,
    val accentEndHex: String
) {
    /** Canonical internal game id matching [ImportedGameRecord.id]. */
    val internalGameId: String get() = ImportedGameRecord.sanitizeId(id)
}

sealed class PluginCatalogResult {
    data class Success(val plugins: List<RemotePluginEntry>, val sourceLabel: String) : PluginCatalogResult()
    data class Error(val message: String) : PluginCatalogResult()
}

/**
 * China-friendly Zero-VPN Dual OTA Engine for GameBox (`游戏盒子`):
 *
 * 1. **Zero-VPN App Self-OTA**:
 *    - Checks static `ota/latest.json` via multi-CDN (`gcore.jsdelivr.net` -> `cdn.jsdelivr.net` ->
 *      `fastly.jsdelivr.net` -> built-in GitHub mirrors -> `raw.githubusercontent.com` -> GitHub API),
 *      requiring NO VPN in Mainland China.
 *    - Downloads APK automatically across built-in China acceleration mirrors (`gh-proxy.com`, `ghproxy.net`,
 *      plus any dynamic mirrors specified in `ota/latest.json` and user custom mirror), validates ZIP/APK
 *      magic bytes (`PK\x03\x04`) so proxy error pages are automatically skipped, then launches Android's
 *      official `FileProvider` overwrite installer.
 *
 * 2. **Zero-VPN Online Game Plugin Catalog OTA**:
 *    - Fetches `plugins/catalog.json` & `.gbplugin`/`.zip`/`.html` packages through the same fast
 *      multi-CDN + mirror chain and hot-installs/upgrades them via [GamePackageManager] with zero APK reinstall!
 */
object OtaUpdateManager {

    const val REPO_OWNER = "UndertakerAKG"
    const val REPO_NAME = "GameBox"
    const val DEFAULT_BRANCH = "main"

    const val GITCODE_OWNER = "zeroone01"
    const val GITCODE_REPO = "GameBox"

    const val REPO_OTA_MANIFEST_PATH = "ota/latest.json"
    const val REPO_PLUGIN_CATALOG_PATH = "plugins/catalog.json"

    const val GITCODE_LATEST_RELEASE_API =
        "https://api.gitcode.com/api/v5/repos/$GITCODE_OWNER/$GITCODE_REPO/releases/latest"
    const val GITHUB_LATEST_RELEASE_API =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    /** Verified China-accessible GitHub file acceleration mirrors used automatically when no VPN is active. */
    val BUILTIN_GITHUB_MIRRORS: List<Pair<String, String>> = listOf(
        "https://gh-proxy.com/" to "国内加速镜像 1 (gh-proxy)",
        "https://ghproxy.net/" to "国内加速镜像 2 (ghproxy.net)"
    )

    /** Multi-edge jsDelivr CDN hosts (fast & accessible in Mainland China without VPN). */
    private val JSDELIVR_HOSTS: List<Pair<String, String>> = listOf(
        "https://gcore.jsdelivr.net" to "Gcore CDN（免梯子）",
        "https://cdn.jsdelivr.net" to "jsDelivr CDN（免梯子）",
        "https://fastly.jsdelivr.net" to "Fastly CDN（免梯子）"
    )

    private const val CONNECT_TIMEOUT_MS = 6_500
    private const val READ_TIMEOUT_MS = 18_000
    private const val MIN_VALID_APK_BYTES = 1024L * 1024L // 1 MB sanity floor
    private const val USER_AGENT = "GameBox-Android-OTA"

    /**
     * Prepends an optional acceleration proxy prefix (e.g. `https://gh-proxy.com/`)
     * to GitHub URLs while leaving non-GitHub URLs untouched.
     */
    fun applyMirror(rawUrl: String, mirrorPrefix: String): String {
        val prefix = mirrorPrefix.trim()
        if (prefix.isEmpty()) return rawUrl
        val isGitHubUrl = rawUrl.startsWith("https://github.com/") ||
            rawUrl.startsWith("https://raw.githubusercontent.com/") ||
            rawUrl.startsWith("https://api.github.com/")
        if (!isGitHubUrl) return rawUrl
        val normalized = if (prefix.endsWith("/")) prefix else "$prefix/"
        return normalized + rawUrl
    }

    fun gitCodeRawUrlForRepoPath(repoPath: String): String {
        val clean = repoPath.trimStart('/')
        return "https://api.gitcode.com/api/v5/repos/$GITCODE_OWNER/$GITCODE_REPO/raw/$clean?ref=$DEFAULT_BRANCH"
    }

    fun githubRawUrlForRepoPath(repoPath: String): String {
        val clean = repoPath.trimStart('/')
        return "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/$DEFAULT_BRANCH/$clean"
    }

    /**
     * Builds an ordered list of `(url, displayLabel)` candidates for any file inside this repo:
     * 1. Optional user custom mirror
     * 2. **GitCode Domestic Direct (`api.gitcode.com`)** — #1 Zero-VPN China primary!
     * 3. Multi-edge jsDelivr CDNs (Gcore / jsDelivr / Fastly)
     * 4. Built-in China GitHub acceleration mirrors
     * 5. GitHub Raw direct fallback
     */
    fun buildRepoFileUrls(repoPath: String, customMirrorPrefix: String = ""): List<Pair<String, String>> {
        val clean = repoPath.trimStart('/')
        val rawUrl = githubRawUrlForRepoPath(clean)
        val list = mutableListOf<Pair<String, String>>()
        if (customMirrorPrefix.isNotBlank()) {
            list.add(applyMirror(rawUrl, customMirrorPrefix) to "自定义加速镜像")
        }
        list.add(gitCodeRawUrlForRepoPath(clean) to "GitCode 国内直连")
        for ((host, label) in JSDELIVR_HOSTS) {
            list.add("$host/gh/$REPO_OWNER/$REPO_NAME@$DEFAULT_BRANCH/$clean" to label)
        }
        for ((mirror, label) in BUILTIN_GITHUB_MIRRORS) {
            list.add(applyMirror(rawUrl, mirror) to label)
        }
        list.add(rawUrl to "GitHub 直连")
        return list.distinctBy { it.first }
    }

    /**
     * Builds an ordered list of `(url, displayLabel)` candidates for downloading the Release APK:
     * Prioritizes **GitCode Domestic Direct** first (zero VPN, zero login), then falls back to
     * GitHub acceleration mirrors and GitHub direct!
     */
    fun buildApkDownloadUrls(
        rawDownloadUrl: String,
        fallbackApkUrl: String = "",
        customMirrorPrefix: String = "",
        extraMirrorPrefixes: List<String> = emptyList()
    ): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        val primaryIsGitCode = rawDownloadUrl.startsWith("https://gitcode.com/") ||
            rawDownloadUrl.startsWith("https://api.gitcode.com/")
        if (primaryIsGitCode) {
            list.add(rawDownloadUrl to "GitCode 国内直连")
        }

        val githubUrl = when {
            !primaryIsGitCode -> rawDownloadUrl
            fallbackApkUrl.isNotBlank() -> fallbackApkUrl
            else -> ""
        }
        if (githubUrl.isNotBlank()) {
            if (customMirrorPrefix.isNotBlank()) {
                list.add(applyMirror(githubUrl, customMirrorPrefix) to "自定义加速镜像")
            }
            for (extra in extraMirrorPrefixes) {
                if (extra.isNotBlank()) {
                    list.add(applyMirror(githubUrl, extra) to "云端推荐加速镜像")
                }
            }
            for ((mirror, label) in BUILTIN_GITHUB_MIRRORS) {
                list.add(applyMirror(githubUrl, mirror) to label)
            }
            list.add(githubUrl to "GitHub 直连")
        }
        return list.distinctBy { it.first }
    }

    fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < MIN_VALID_APK_BYTES) return false
        return runCatching {
            val header = ByteArray(4)
            FileInputStream(file).use { it.read(header) == 4 } &&
                header[0] == 0x50.toByte() && // 'P'
                header[1] == 0x4B.toByte() && // 'K'
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        }.getOrDefault(false)
    }

    // ---- Pure-Kotlin JSON Parsers (Unit-Testable on JVM) ----

    /**
     * Parses our zero-VPN static manifest `ota/latest.json` hosted on CDN/mirrors.
     */
    fun parseStaticOtaManifestJson(jsonText: String, sourceLabel: String = "CDN"): AppReleaseInfo? {
        val obj = SimpleJsonCodec.parseObject(jsonText) ?: return null
        val tagName = obj["tagName"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val title = obj["title"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: tagName
        val notes = obj["releaseNotes"]?.toString()?.trim().orEmpty()
        val apkName = obj["apkName"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: "GameBox-$tagName.apk"
        val apkUrl = obj["apkDownloadUrl"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val fallbackUrl = obj["fallbackApkUrl"]?.toString()?.trim().orEmpty()
        val apkSize = (obj["apkSizeBytes"] as? Number)?.toLong() ?: 0L
        val htmlUrl = obj["htmlUrl"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: "https://gitcode.com/$GITCODE_OWNER/$GITCODE_REPO/releases/tag/$tagName"
        val mirrors = (obj["apkMirrors"] as? List<*>)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotEmpty() } }
            ?: emptyList()

        return AppReleaseInfo(
            tagName = tagName,
            title = title,
            releaseNotes = notes,
            apkName = apkName,
            apkDownloadUrl = apkUrl,
            fallbackApkUrl = fallbackUrl,
            apkSizeBytes = apkSize,
            htmlUrl = htmlUrl,
            extraMirrorPrefixes = mirrors,
            sourceLabel = sourceLabel
        )
    }

    fun parseGitHubReleaseJson(jsonText: String, sourceLabel: String = "GitHub API"): AppReleaseInfo? {
        val obj = SimpleJsonCodec.parseObject(jsonText) ?: return null
        val tagName = obj["tag_name"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val title = obj["name"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: tagName
        val notes = obj["body"]?.toString()?.trim().orEmpty()
        val htmlUrl = obj["html_url"]?.toString()?.trim()
            ?: "https://github.com/$REPO_OWNER/$REPO_NAME/releases/tag/$tagName"

        val assets = obj["assets"] as? List<*> ?: emptyList<Any?>()
        var apkName = ""
        var apkUrl = ""
        var apkSize = 0L
        for (item in assets) {
            val map = item as? Map<*, *> ?: continue
            val name = map["name"]?.toString()?.trim().orEmpty()
            val dl = map["browser_download_url"]?.toString()?.trim().orEmpty()
            if (name.lowercase().endsWith(".apk") && dl.isNotEmpty()) {
                apkName = name
                apkUrl = dl
                apkSize = (map["size"] as? Number)?.toLong() ?: 0L
                break
            }
        }
        if (apkUrl.isEmpty()) return null
        return AppReleaseInfo(
            tagName = tagName,
            title = title,
            releaseNotes = notes,
            apkName = apkName,
            apkDownloadUrl = apkUrl,
            apkSizeBytes = apkSize,
            htmlUrl = htmlUrl,
            sourceLabel = sourceLabel
        )
    }

    fun parsePluginCatalogJson(jsonText: String): List<RemotePluginEntry>? {
        val obj = SimpleJsonCodec.parseObject(jsonText) ?: return null
        val list = obj["plugins"] as? List<*> ?: return null
        val results = mutableListOf<RemotePluginEntry>()
        for (item in list) {
            val m = item as? Map<*, *> ?: continue
            val id = m["id"]?.toString()?.trim().orEmpty()
            val title = m["title"]?.toString()?.trim().orEmpty()
            val repoPath = m["repoPath"]?.toString()?.trim().orEmpty()
            val explicitUrl = m["downloadUrl"]?.toString()?.trim().orEmpty()
            val resolvedUrl = explicitUrl.ifEmpty {
                if (repoPath.isNotEmpty()) githubRawUrlForRepoPath(repoPath) else ""
            }
            if (id.isEmpty() || title.isEmpty() || resolvedUrl.isEmpty()) continue

            val fileName = m["fileName"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: resolvedUrl.substringAfterLast('/')
            val runtime = GameRuntimeType.fromId(m["runtimeType"]?.toString())
            results.add(
                RemotePluginEntry(
                    id = id,
                    title = title,
                    subtitle = m["subtitle"]?.toString()?.trim()?.ifEmpty { "在线游戏插件" } ?: "在线游戏插件",
                    version = m["version"]?.toString()?.trim()?.ifEmpty { "1.0.0" } ?: "1.0.0",
                    iconEmoji = m["iconEmoji"]?.toString()?.trim()?.ifEmpty { "🎮" } ?: "🎮",
                    category = m["category"]?.toString()?.trim()?.ifEmpty { "arcade" } ?: "arcade",
                    runtimeType = runtime,
                    sizeBytes = (m["sizeBytes"] as? Number)?.toLong() ?: 0L,
                    changelog = m["changelog"]?.toString()?.trim().orEmpty(),
                    repoPath = repoPath,
                    downloadUrl = resolvedUrl,
                    fileName = fileName,
                    accentStartHex = m["accentStart"]?.toString()?.trim()?.ifEmpty { "#6366F1" } ?: "#6366F1",
                    accentEndHex = m["accentEnd"]?.toString()?.trim()?.ifEmpty { "#EC4899" } ?: "#EC4899"
                )
            )
        }
        return results
    }

    // ---- Network Operations (Always executed on Dispatchers.IO, strictly user-initiated) ----

    /**
     * Zero-VPN App update check:
     * 1. First queries static `ota/latest.json` via fast China-accessible CDN & mirrors (no `api.github.com` needed!).
     * 2. Falls back to GitHub Releases API only if all CDN/mirror nodes are unreachable.
     */
    suspend fun checkAppUpdate(
        currentVersion: String,
        mirrorPrefix: String = ""
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        var lastError = "暂时无法连接更新服务器，请检查手机网络连接。"

        // Phase 1: Zero-VPN static manifest via multi-CDN & mirrors
        val manifestCandidates = buildRepoFileUrls(REPO_OTA_MANIFEST_PATH, mirrorPrefix)
        for ((url, label) in manifestCandidates) {
            try {
                val json = httpGetText(url, accept = "application/json")
                val release = parseStaticOtaManifestJson(json, sourceLabel = label)
                if (release != null) {
                    return@withContext if (OtaVersionComparator.isNewer(release.tagName, currentVersion)) {
                        AppUpdateCheckResult.UpdateAvailable(release)
                    } else {
                        AppUpdateCheckResult.UpToDate(release.tagName, label)
                    }
                }
            } catch (e: Exception) {
                lastError = "${e.message ?: e.javaClass.simpleName}"
            }
        }

        // Phase 2: Fallback to GitCode Releases API -> GitHub Releases API
        val apiCandidates = buildList {
            add(GITCODE_LATEST_RELEASE_API to "GitCode Release API")
            if (mirrorPrefix.isNotBlank()) add(applyMirror(GITHUB_LATEST_RELEASE_API, mirrorPrefix) to "自定义镜像 API")
            add(GITHUB_LATEST_RELEASE_API to "GitHub API")
        }.distinctBy { it.first }

        for ((url, label) in apiCandidates) {
            try {
                val json = httpGetText(url, accept = "application/vnd.github+json")
                val release = parseGitHubReleaseJson(json, sourceLabel = label)
                if (release != null) {
                    return@withContext if (OtaVersionComparator.isNewer(release.tagName, currentVersion)) {
                        AppUpdateCheckResult.UpdateAvailable(release)
                    } else {
                        AppUpdateCheckResult.UpToDate(release.tagName, label)
                    }
                }
            } catch (e: Exception) {
                lastError = "${e.message ?: e.javaClass.simpleName}"
            }
        }

        AppUpdateCheckResult.Error("检查更新失败（$lastError），请确认网络正常或在下方设置自定义加速镜像。")
    }

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        mirrorPrefix: String = "",
        onProgress: (downloadedBytes: Long, totalBytes: Long, activeNodeLabel: String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val outDir = File(context.cacheDir, "ota_updates").apply { mkdirs() }
        outDir.listFiles()?.forEach { old ->
            if (old.name != release.apkName) old.delete()
        }
        val finalFile = File(outDir, release.apkName)
        val tmpFile = File(outDir, "${release.apkName}.part")

        val urls = buildApkDownloadUrls(
            rawDownloadUrl = release.apkDownloadUrl,
            fallbackApkUrl = release.fallbackApkUrl,
            customMirrorPrefix = mirrorPrefix,
            extraMirrorPrefixes = release.extraMirrorPrefixes
        )

        var lastException: Exception? = null
        for ((urlStr, nodeLabel) in urls) {
            try {
                if (tmpFile.exists()) tmpFile.delete()
                val conn = openConnection(urlStr)
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) throw IllegalStateException("HTTP $code")
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSizeBytes
                    var downloaded = 0L
                    onProgress(0L, total, nodeLabel)
                    conn.inputStream.use { input ->
                        FileOutputStream(tmpFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                                onProgress(downloaded, total, nodeLabel)
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
                // Verify downloaded file is a genuine APK (ZIP header PK\x03\x04 & >= 1 MB), not an HTML error page!
                if (!isValidApkFile(tmpFile)) {
                    tmpFile.delete()
                    throw IllegalStateException("节点 $nodeLabel 返回内容无效，自动切换下一线路")
                }
                if (finalFile.exists()) finalFile.delete()
                if (!tmpFile.renameTo(finalFile)) {
                    tmpFile.copyTo(finalFile, overwrite = true)
                    tmpFile.delete()
                }
                return@withContext Result.success(finalFile)
            } catch (e: Exception) {
                lastException = e
                if (tmpFile.exists()) tmpFile.delete()
            }
        }
        Result.failure(lastException ?: IllegalStateException("所有下载线路均失败"))
    }

    fun launchApkInstaller(context: Context, apkFile: File): ApkInstallLaunchResult {
        if (!apkFile.exists() || !apkFile.isFile) {
            return ApkInstallLaunchResult.Error("安装包文件不存在，请重新下载。")
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(permIntent)
                return ApkInstallLaunchResult.NeedsUnknownSourcesPermission
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            ApkInstallLaunchResult.Launched
        } catch (e: Exception) {
            ApkInstallLaunchResult.Error("无法拉起系统安装器：${e.message ?: e.javaClass.simpleName}")
        }
    }

    suspend fun fetchPluginCatalog(
        mirrorPrefix: String = ""
    ): PluginCatalogResult = withContext(Dispatchers.IO) {
        val sources = buildRepoFileUrls(REPO_PLUGIN_CATALOG_PATH, mirrorPrefix)
        var lastErr = "无法获取在线游戏库，请检查网络连接。"
        for ((url, label) in sources) {
            try {
                val text = httpGetText(url, accept = "application/json")
                val entries = parsePluginCatalogJson(text)
                if (entries != null) {
                    return@withContext PluginCatalogResult.Success(entries, label)
                }
            } catch (e: Exception) {
                lastErr = "${e.message ?: e.javaClass.simpleName}"
            }
        }
        PluginCatalogResult.Error("连接在线游戏库失败（$lastErr）")
    }

    suspend fun downloadAndInstallPlugin(
        packageManager: GamePackageManager,
        entry: RemotePluginEntry,
        mirrorPrefix: String = "",
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): GameImportResult = withContext(Dispatchers.IO) {
        val candidateUrls = buildList {
            if (entry.repoPath.isNotBlank()) {
                buildRepoFileUrls(entry.repoPath, mirrorPrefix).forEach { add(it.first) }
            }
            if (mirrorPrefix.isNotBlank()) add(applyMirror(entry.downloadUrl, mirrorPrefix))
            for ((mirror, _) in BUILTIN_GITHUB_MIRRORS) {
                add(applyMirror(entry.downloadUrl, mirror))
            }
            add(entry.downloadUrl)
        }.distinct()

        var lastError = "插件下载失败，请稍后重试。"
        for (urlStr in candidateUrls) {
            try {
                val bytes = httpGetBytes(urlStr, entry.sizeBytes, onProgress)
                if (bytes.isNotEmpty()) {
                    val result = packageManager.importFromStream(
                        ByteArrayInputStream(bytes),
                        entry.fileName
                    )
                    if (result is GameImportResult.Success) {
                        return@withContext result
                    } else if (result is GameImportResult.Failure) {
                        // Try next mirror in case a proxy returned an error HTML page
                        lastError = result.reason
                    }
                }
            } catch (e: Exception) {
                lastError = "下载失败：${e.message ?: e.javaClass.simpleName}"
            }
        }
        GameImportResult.Failure(lastError)
    }

    private fun openConnection(urlStr: String, accept: String? = null): HttpURLConnection {
        var currentUrl = urlStr
        var redirects = 0
        while (redirects < 5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
                if (accept != null) setRequestProperty("Accept", accept)
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 || code == 308
            ) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Empty redirect location")
                currentUrl = URL(URL(currentUrl), loc).toString()
                redirects++
                continue
            }
            return conn
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun httpGetText(urlStr: String, accept: String? = null): String {
        val conn = openConnection(urlStr, accept)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            return conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun httpGetBytes(
        urlStr: String,
        fallbackTotal: Long,
        onProgress: (Long, Long) -> Unit
    ): ByteArray {
        val conn = openConnection(urlStr)
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: fallbackTotal
            val out = ByteArrayOutputStream()
            var downloaded = 0L
            conn.inputStream.use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    downloaded += read
                    if (downloaded > GamePackageManager.MAX_PACKAGE_BYTES) {
                        throw IllegalStateException("文件体积超过限制")
                    }
                    out.write(buf, 0, read)
                    onProgress(downloaded, total)
                }
            }
            return out.toByteArray()
        } finally {
            conn.disconnect()
        }
    }
}
