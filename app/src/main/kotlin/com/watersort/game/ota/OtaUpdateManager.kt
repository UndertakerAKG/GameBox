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
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Pure semantic version comparator (`"v2.5.0"`, `"2.10.1"`, etc.).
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
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed class AppUpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : AppUpdateCheckResult()
    data class UpToDate(val latestTag: String) : AppUpdateCheckResult()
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
 * Dual OTA Engine for GameBox (`游戏盒子`):
 * 1. **App Self-OTA**: Checks `UndertakerAKG/GameBox` GitHub Releases, downloads APK with progress,
 *    and launches Android's official `FileProvider` overwrite installer.
 * 2. **Online Game Plugin Catalog OTA**: Fetches `plugins/catalog.json` (with automatic jsDelivr CDN
 *    & GitHub Raw fallback + optional user mirror prefix), downloads `.gbplugin` / `.zip` / `.html`
 *    packages, and hot-installs/upgrades them via [GamePackageManager] with zero APK reinstall!
 */
object OtaUpdateManager {

    const val REPO_OWNER = "UndertakerAKG"
    const val REPO_NAME = "GameBox"
    const val DEFAULT_BRANCH = "main"

    const val GITHUB_LATEST_RELEASE_API =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    const val GITHUB_RAW_CATALOG_URL =
        "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/$DEFAULT_BRANCH/plugins/catalog.json"
    const val JSDELIVR_CATALOG_URL =
        "https://cdn.jsdelivr.net/gh/$REPO_OWNER/$REPO_NAME@$DEFAULT_BRANCH/plugins/catalog.json"

    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val USER_AGENT = "GameBox-Android-OTA"

    /**
     * Prepends an optional user-configured acceleration proxy prefix (e.g. `https://gh-proxy.com/`)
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

    fun jsDelivrUrlForRepoPath(repoPath: String): String {
        val clean = repoPath.trimStart('/')
        return "https://cdn.jsdelivr.net/gh/$REPO_OWNER/$REPO_NAME@$DEFAULT_BRANCH/$clean"
    }

    fun githubRawUrlForRepoPath(repoPath: String): String {
        val clean = repoPath.trimStart('/')
        return "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/$DEFAULT_BRANCH/$clean"
    }

    // ---- Pure-Kotlin JSON Parsers (Unit-Testable on JVM) ----

    fun parseGitHubReleaseJson(jsonText: String): AppReleaseInfo? {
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
            htmlUrl = htmlUrl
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

    suspend fun checkAppUpdate(
        currentVersion: String,
        mirrorPrefix: String = ""
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        val candidateUrls = buildList {
            if (mirrorPrefix.isNotBlank()) add(applyMirror(GITHUB_LATEST_RELEASE_API, mirrorPrefix))
            add(GITHUB_LATEST_RELEASE_API)
        }.distinct()

        var lastError = "无法连接到 GitHub，请检查网络或配置镜像加速地址。"
        for (url in candidateUrls) {
            try {
                val json = httpGetText(url, accept = "application/vnd.github+json")
                val release = parseGitHubReleaseJson(json)
                    ?: return@withContext AppUpdateCheckResult.Error("最新 Release 中未找到可下载的 APK 文件。")
                return@withContext if (OtaVersionComparator.isNewer(release.tagName, currentVersion)) {
                    AppUpdateCheckResult.UpdateAvailable(release)
                } else {
                    AppUpdateCheckResult.UpToDate(release.tagName)
                }
            } catch (e: Exception) {
                lastError = "检查更新失败：${e.message ?: e.javaClass.simpleName}"
            }
        }
        AppUpdateCheckResult.Error(lastError)
    }

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        mirrorPrefix: String = "",
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val outDir = File(context.cacheDir, "ota_updates").apply { mkdirs() }
        // Clean previous cached APKs to save storage
        outDir.listFiles()?.forEach { old ->
            if (old.name != release.apkName) old.delete()
        }
        val finalFile = File(outDir, release.apkName)
        val tmpFile = File(outDir, "${release.apkName}.part")

        val urls = buildList {
            if (mirrorPrefix.isNotBlank()) add(applyMirror(release.apkDownloadUrl, mirrorPrefix))
            add(release.apkDownloadUrl)
        }.distinct()

        var lastException: Exception? = null
        for (urlStr in urls) {
            try {
                if (tmpFile.exists()) tmpFile.delete()
                val conn = openConnection(urlStr)
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) throw IllegalStateException("HTTP $code")
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSizeBytes
                    var downloaded = 0L
                    conn.inputStream.use { input ->
                        FileOutputStream(tmpFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                                onProgress(downloaded, total)
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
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
        Result.failure(lastException ?: IllegalStateException("APK 下载失败"))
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
        val sources = buildList {
            if (mirrorPrefix.isNotBlank()) {
                add(applyMirror(GITHUB_RAW_CATALOG_URL, mirrorPrefix) to "自定义镜像")
            }
            add(JSDELIVR_CATALOG_URL to "jsDelivr CDN")
            add(GITHUB_RAW_CATALOG_URL to "GitHub Raw")
        }

        var lastErr = "无法获取在线游戏库，请检查网络连接。"
        for ((url, label) in sources) {
            try {
                val text = httpGetText(url, accept = "application/json")
                val entries = parsePluginCatalogJson(text)
                if (entries != null) {
                    return@withContext PluginCatalogResult.Success(entries, label)
                }
            } catch (e: Exception) {
                lastErr = "连接在线游戏库失败：${e.message ?: e.javaClass.simpleName}"
            }
        }
        PluginCatalogResult.Error(lastErr)
    }

    suspend fun downloadAndInstallPlugin(
        packageManager: GamePackageManager,
        entry: RemotePluginEntry,
        mirrorPrefix: String = "",
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): GameImportResult = withContext(Dispatchers.IO) {
        val candidateUrls = buildList {
            if (mirrorPrefix.isNotBlank()) add(applyMirror(entry.downloadUrl, mirrorPrefix))
            if (entry.repoPath.isNotBlank()) add(jsDelivrUrlForRepoPath(entry.repoPath))
            add(entry.downloadUrl)
        }.distinct()

        var lastError = "插件下载失败，请稍后重试。"
        for (urlStr in candidateUrls) {
            try {
                val bytes = httpGetBytes(urlStr, entry.sizeBytes, onProgress)
                if (bytes.isNotEmpty()) {
                    return@withContext packageManager.importFromStream(
                        ByteArrayInputStream(bytes),
                        entry.fileName
                    )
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
