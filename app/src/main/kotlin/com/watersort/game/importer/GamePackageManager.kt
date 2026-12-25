package com.watersort.game.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Manages self-imported offline HTML5 / ZIP mini-game packages under `filesDir/imported_games/`.
 *
 * Supported formats:
 * 1. `.zip` or `.gamebox` archive containing `index.html` (+ optional `manifest.json` and local assets)
 * 2. Standalone `.html` / `.htm` single-file mini-game
 *
 * Security & Persistence guarantees:
 * - Strict ZIP-slip path traversal prevention (rejects `..` or absolute paths)
 * - Uncompressed size & entry count limits to prevent zip bombs
 * - Re-importing a game with the same `id` atomically updates its files while keeping all
 *   high scores, level progress, and unfinished snapshots in `CollectionStorage` intact!
 */
class GamePackageManager(private val rootDir: File) {

    constructor(context: Context) : this(File(context.filesDir, ROOT_FOLDER_NAME))

    init {
        if (!rootDir.exists()) rootDir.mkdirs()
    }

    fun listImportedGames(): List<ImportedGameRecord> {
        if (!rootDir.exists()) return emptyList()
        val dirs = rootDir.listFiles()?.filter { it.isDirectory && !it.name.startsWith("_tmp_") } ?: return emptyList()
        val records = mutableListOf<ImportedGameRecord>()
        for (dir in dirs) {
            val metaFile = File(dir, META_FILE_NAME)
            if (!metaFile.exists()) continue
            val record = runCatching {
                SimpleJsonCodec.parseRecord(
                    jsonText = metaFile.readText(StandardCharsets.UTF_8),
                    fallbackId = dir.name,
                    fallbackTitle = dir.name
                )
            }.getOrNull()
            if (record != null) {
                val entry = File(dir, record.entryFile)
                if (entry.exists() && entry.isFile) {
                    records.add(record)
                }
            }
        }
        return records.sortedByDescending { it.importedAtMs }
    }

    fun getRecord(gameId: String): ImportedGameRecord? {
        val dir = gameDir(gameId)
        val metaFile = File(dir, META_FILE_NAME)
        if (!metaFile.exists()) return null
        return runCatching {
            SimpleJsonCodec.parseRecord(
                jsonText = metaFile.readText(StandardCharsets.UTF_8),
                fallbackId = gameId,
                fallbackTitle = gameId
            )
        }.getOrNull()
    }

    fun gameDir(gameId: String): File = File(rootDir, gameId)

    /**
     * Resolves a relative asset path requested from virtual origin `https://gamebox.local/`
     * strictly inside [gameDir], blocking any directory traversal.
     */
    fun resolveAssetFile(gameId: String, relativePath: String): File? {
        val baseDir = gameDir(gameId)
        if (!baseDir.exists()) return null
        val cleanPath = relativePath.substringBefore('?').substringBefore('#').trimStart('/')
        if (cleanPath.isEmpty() || cleanPath.contains("..")) return null
        val candidate = File(baseDir, cleanPath)
        val baseCanonical = baseDir.canonicalPath
        val candCanonical = candidate.canonicalPath
        if (candCanonical != baseCanonical && !candCanonical.startsWith(baseCanonical + File.separator)) {
            return null
        }
        return if (candidate.exists() && candidate.isFile) candidate else null
    }

    fun deleteGame(gameId: String): Boolean {
        val dir = gameDir(gameId)
        return if (dir.exists()) dir.deleteRecursively() else false
    }

    /**
     * Imports a game from an Android SAF [Uri] returned by `ActivityResultContracts.OpenDocument`.
     */
    fun importFromUri(context: Context, uri: Uri): GameImportResult {
        val fileName = resolveDisplayName(context, uri) ?: "custom_game.zip"
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                importFromStream(stream, fileName)
            } ?: GameImportResult.Failure("无法读取所选文件，请检查文件权限或重新选择。")
        } catch (e: Exception) {
            GameImportResult.Failure("导入读取失败：${e.message ?: "未知错误"}")
        }
    }

    /**
     * Imports a built-in demo asset file (e.g., `sample_games/breakout.html`) for instant 1-tap testing.
     */
    fun importFromAsset(context: Context, assetPath: String, displayName: String): GameImportResult {
        return try {
            context.assets.open(assetPath).use { stream ->
                importFromStream(stream, displayName)
            }
        } catch (e: Exception) {
            GameImportResult.Failure("内置示例加载失败：${e.message ?: "未知错误"}")
        }
    }

    /**
     * Core format-agnostic importer (unit-testable directly on JVM!).
     * Auto-detects ZIP magic bytes (`PK\x03\x04`) or HTML content.
     */
    fun importFromStream(inputStream: InputStream, originalFileName: String): GameImportResult {
        val bytes = readBoundedBytes(inputStream, MAX_PACKAGE_BYTES)
            ?: return GameImportResult.Failure("游戏包体积超过限制（最大支持 ${MAX_PACKAGE_BYTES / (1024 * 1024)} MB）。")
        if (bytes.isEmpty()) {
            return GameImportResult.Failure("所选文件为空，请选择有效的 .zip / .gamebox / .html 游戏包。")
        }

        val isZip = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte() || bytes[2] == 0x07.toByte())

        return if (isZip) {
            importZipBytes(bytes, originalFileName)
        } else {
            importSingleHtmlBytes(bytes, originalFileName)
        }
    }

    private fun importSingleHtmlBytes(bytes: ByteArray, originalFileName: String): GameImportResult {
        val html = String(bytes, StandardCharsets.UTF_8)
        val trimmedLower = html.take(4096).lowercase(Locale.ROOT)
        val looksLikeHtml = trimmedLower.contains("<html") ||
            trimmedLower.contains("<!doctype") ||
            trimmedLower.contains("<canvas") ||
            trimmedLower.contains("<script") ||
            originalFileName.lowercase(Locale.ROOT).endsWith(".html") ||
            originalFileName.lowercase(Locale.ROOT).endsWith(".htm")

        if (!looksLikeHtml) {
            return GameImportResult.Failure("无法识别该文件格式。请导入 .zip / .gamebox 游戏包或单文件 .html 游戏。")
        }

        val baseName = originalFileName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .substringBeforeLast('.')
            .trim()
            .ifEmpty { "自定义小游戏" }

        val htmlTitle = extractHtmlTitle(html)
        val embeddedManifestJson = extractEmbeddedManifestJson(html)
        val fallbackId = ImportedGameRecord.sanitizeId(deriveStableSlug(baseName, htmlTitle))
        val fallbackTitle = htmlTitle ?: baseName

        val record = if (embeddedManifestJson != null) {
            SimpleJsonCodec.parseRecord(
                jsonText = embeddedManifestJson,
                fallbackId = fallbackId,
                fallbackTitle = fallbackTitle,
                fallbackEntry = "index.html",
                importedAtMs = System.currentTimeMillis(),
                packageSizeBytes = bytes.size.toLong()
            )
        } else null

        val finalRecord = record ?: ImportedGameRecord(
            id = fallbackId,
            title = fallbackTitle.take(30),
            subtitle = "单文件导入 · 离线畅玩",
            version = "1.0.0",
            iconEmoji = "🎮",
            categoryId = "imported",
            entryFile = "index.html",
            accentStartHex = "#06B6D4",
            accentEndHex = "#6366F1",
            rules = emptyList(),
            tips = emptyList(),
            importedAtMs = System.currentTimeMillis(),
            packageSizeBytes = bytes.size.toLong()
        )

        val targetDir = gameDir(finalRecord.id)
        val isUpdate = targetDir.exists()
        val stagingDir = File(rootDir, "_tmp_${System.nanoTime()}")
        return try {
            stagingDir.mkdirs()
            File(stagingDir, "index.html").writeBytes(bytes)
            File(stagingDir, META_FILE_NAME).writeText(
                SimpleJsonCodec.serializeRecord(finalRecord),
                StandardCharsets.UTF_8
            )
            replaceDirectory(stagingDir, targetDir)
            GameImportResult.Success(finalRecord, isUpdate = isUpdate)
        } catch (e: Exception) {
            stagingDir.deleteRecursively()
            GameImportResult.Failure("保存单文件游戏失败：${e.message ?: "存储异常"}")
        }
    }

    private fun importZipBytes(bytes: ByteArray, originalFileName: String): GameImportResult {
        val stagingDir = File(rootDir, "_tmp_${System.nanoTime()}")
        stagingDir.mkdirs()

        try {
            val entries = linkedMapOf<String, ByteArray>()
            var totalBytes = 0L
            var entryCount = 0

            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val rawName = entry.name.replace('\\', '/')
                    // Skip macOS metadata clutter
                    if (rawName.startsWith("__MACOSX/") || rawName.endsWith("/.DS_Store") || rawName == ".DS_Store") {
                        zis.closeEntry()
                        continue
                    }
                    // Strict ZIP-slip check
                    if (rawName.startsWith("/") || rawName.split('/').any { it == ".." }) {
                        return GameImportResult.Failure("安全校验未通过：压缩包包含非法路径（$rawName）。")
                    }
                    if (!entry.isDirectory) {
                        entryCount++
                        if (entryCount > MAX_ZIP_ENTRIES) {
                            return GameImportResult.Failure("压缩包文件数量过多（上限 $MAX_ZIP_ENTRIES 个文件）。")
                        }
                        val data = readBoundedBytes(zis, MAX_PACKAGE_BYTES - totalBytes)
                            ?: return GameImportResult.Failure("压缩包解压后体积超过限制（最大 ${MAX_PACKAGE_BYTES / (1024 * 1024)} MB）。")
                        totalBytes += data.size
                        entries[rawName.trimStart('/')] = data
                    }
                    zis.closeEntry()
                }
            }

            if (entries.isEmpty()) {
                return GameImportResult.Failure("压缩包内没有任何有效文件。")
            }

            // Auto-unwrap a single common top-level directory (e.g. `my_game/index.html` -> `index.html`)
            val normalizedEntries = unwrapSingleTopFolder(entries)

            // Write validated files to staging directory
            val stagingCanonical = stagingDir.canonicalPath
            for ((relPath, content) in normalizedEntries) {
                val outFile = File(stagingDir, relPath)
                val outCanonical = outFile.canonicalPath
                if (!outCanonical.startsWith(stagingCanonical + File.separator)) {
                    return GameImportResult.Failure("安全校验未通过：非法解压目标（$relPath）。")
                }
                outFile.parentFile?.mkdirs()
                outFile.writeBytes(content)
            }

            val baseName = originalFileName
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .substringBeforeLast('.')
                .trim()
                .ifEmpty { "自定义游戏" }

            // Locate manifest.json (optional) and entry html
            val manifestFile = File(stagingDir, MANIFEST_FILE_NAME)
            val defaultEntry = when {
                File(stagingDir, "index.html").exists() -> "index.html"
                else -> normalizedEntries.keys.firstOrNull {
                    it.lowercase(Locale.ROOT).endsWith(".html") || it.lowercase(Locale.ROOT).endsWith(".htm")
                }
            }

            val fallbackId = ImportedGameRecord.sanitizeId(deriveStableSlug(baseName, null))
            val parsedRecord = if (manifestFile.exists()) {
                SimpleJsonCodec.parseRecord(
                    jsonText = manifestFile.readText(StandardCharsets.UTF_8),
                    fallbackId = fallbackId,
                    fallbackTitle = baseName,
                    fallbackEntry = defaultEntry ?: "index.html",
                    importedAtMs = System.currentTimeMillis(),
                    packageSizeBytes = totalBytes
                ) ?: return GameImportResult.Failure("manifest.json 格式有误，请检查 JSON 语法。")
            } else {
                if (defaultEntry == null) {
                    return GameImportResult.Failure("压缩包中未找到 index.html 或任何 HTML 入口文件。")
                }
                val entryHtml = File(stagingDir, defaultEntry).readText(StandardCharsets.UTF_8)
                val htmlTitle = extractHtmlTitle(entryHtml) ?: baseName
                ImportedGameRecord(
                    id = fallbackId,
                    title = htmlTitle.take(30),
                    subtitle = "游戏包导入 · 离线畅玩",
                    version = "1.0.0",
                    iconEmoji = "🧩",
                    categoryId = "imported",
                    entryFile = defaultEntry,
                    accentStartHex = "#38BDF8",
                    accentEndHex = "#818CF8",
                    rules = emptyList(),
                    tips = emptyList(),
                    importedAtMs = System.currentTimeMillis(),
                    packageSizeBytes = totalBytes
                )
            }

            // Ensure declared entry file actually exists inside stagingDir
            val entryFile = File(stagingDir, parsedRecord.entryFile)
            val entryCanonical = entryFile.canonicalPath
            if (!entryCanonical.startsWith(stagingCanonical + File.separator) || !entryFile.exists() || !entryFile.isFile) {
                return GameImportResult.Failure("游戏包缺少入口文件：${parsedRecord.entryFile}")
            }

            File(stagingDir, META_FILE_NAME).writeText(
                SimpleJsonCodec.serializeRecord(parsedRecord),
                StandardCharsets.UTF_8
            )

            val targetDir = gameDir(parsedRecord.id)
            val isUpdate = targetDir.exists()
            replaceDirectory(stagingDir, targetDir)
            return GameImportResult.Success(parsedRecord, isUpdate = isUpdate)
        } catch (e: Exception) {
            stagingDir.deleteRecursively()
            return GameImportResult.Failure("解压或解析游戏包失败：${e.message ?: "未知错误"}")
        } finally {
            if (stagingDir.exists()) stagingDir.deleteRecursively()
        }
    }

    private fun unwrapSingleTopFolder(entries: Map<String, ByteArray>): Map<String, ByteArray> {
        if (entries.isEmpty()) return entries
        val firstSegments = entries.keys.map { key ->
            val slash = key.indexOf('/')
            if (slash <= 0) return entries else key.substring(0, slash)
        }.toSet()
        if (firstSegments.size != 1) return entries
        val prefix = firstSegments.first() + "/"
        return entries.entries.associate { (k, v) -> k.removePrefix(prefix) to v }
    }

    private fun replaceDirectory(stagingDir: File, targetDir: File) {
        if (targetDir.exists()) {
            targetDir.deleteRecursively()
        }
        if (!stagingDir.renameTo(targetDir)) {
            stagingDir.copyRecursively(targetDir, overwrite = true)
            stagingDir.deleteRecursively()
        }
    }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = stream.read(buf)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun extractHtmlTitle(html: String): String? {
        val match = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html) ?: return null
        return match.groupValues[1].replace(Regex("\\s+"), " ").trim().takeIf { it.isNotEmpty() }
    }

    /**
     * Allows single-file `.html` games to embed metadata via:
     * `<script type="application/json" id="gamebox-manifest">{ ... }</script>`
     */
    private fun extractEmbeddedManifestJson(html: String): String? {
        val match = Regex(
            "<script[^>]*id\\s*=\\s*[\"']gamebox-manifest[\"'][^>]*>(.*?)</script>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).find(html) ?: return null
        return match.groupValues[1].trim().takeIf { it.startsWith("{") }
    }

    private fun deriveStableSlug(baseName: String, htmlTitle: String?): String {
        val ascii = baseName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_-]+"), "_").trim('_')
        if (ascii.length >= 3) return ascii
        val seed = (htmlTitle ?: baseName).ifBlank { "game" }
        val hash = Integer.toHexString(seed.hashCode())
        return "pkg_$hash"
    }

    companion object {
        const val ROOT_FOLDER_NAME = "imported_games"
        const val MANIFEST_FILE_NAME = "manifest.json"
        const val META_FILE_NAME = ".gamebox_meta.json"
        const val VIRTUAL_HOST = "gamebox.local"
        const val VIRTUAL_ORIGIN = "https://$VIRTUAL_HOST/"
        const val MAX_PACKAGE_BYTES = 50L * 1024L * 1024L // 50 MB
        const val MAX_ZIP_ENTRIES = 500

        fun guessMimeType(fileName: String): String {
            return when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
                "html", "htm" -> "text/html"
                "js", "mjs" -> "application/javascript"
                "css" -> "text/css"
                "json" -> "application/json"
                "svg" -> "image/svg+xml"
                "png" -> "image/png"
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "ico" -> "image/x-icon"
                "mp3" -> "audio/mpeg"
                "wav" -> "audio/wav"
                "ogg" -> "audio/ogg"
                "woff" -> "font/woff"
                "woff2" -> "font/woff2"
                "ttf" -> "font/ttf"
                "wasm" -> "application/wasm"
                "txt" -> "text/plain"
                else -> "application/octet-stream"
            }
        }

        fun formatFileSize(bytes: Long): String {
            return when {
                bytes < 1024L -> "${bytes} B"
                bytes < 1024L * 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
                else -> String.format(Locale.ROOT, "%.2f MB", bytes / (1024.0 * 1024.0))
            }
        }
    }
}
