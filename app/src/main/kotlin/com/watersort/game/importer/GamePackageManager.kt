package com.watersort.game.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.plugin.PluginApiConstants
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset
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
        if (!dir.exists()) return false
        dir.walkBottomUp().forEach { runCatching { it.setWritable(true) } }
        return dir.deleteRecursively()
    }

    /**
     * Removes any previously imported copy of a game that is now natively built into the App
     * (without touching `CollectionStorage`, so 100% of player progress is preserved).
     */
    fun pruneBuiltInDuplicates(): Int {
        var removed = 0
        for (record in listImportedGames()) {
            if (builtInGameIdFor(record.id, record.title) != null) {
                if (deleteGame(record.id)) removed++
            }
        }
        return removed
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

        if (builtInGameIdFor(finalRecord.id, finalRecord.title) != null) {
            return GameImportResult.Failure("「${finalRecord.title}」已原生内置在游戏盒子中，无需重复导入，返回大厅即可直接游玩！")
        }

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
            val extracted = extractZipEntriesWithCharsetFallback(bytes)
                ?: return GameImportResult.Failure("安全校验未通过或压缩包体积/文件数超过限制。")
            val (entries, totalBytes) = extracted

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

            // Check if this ZIP/gbplugin archive is a Native Kotlin/Compose DEX Plugin (`plugin.json` + `classes.dex`)
            val pluginJsonFile = File(stagingDir, PLUGIN_MANIFEST_FILE_NAME)
            val fallbackId = ImportedGameRecord.sanitizeId(deriveStableSlug(baseName, null))

            if (pluginJsonFile.exists()) {
                val parsedNative = SimpleJsonCodec.parseRecord(
                    jsonText = pluginJsonFile.readText(StandardCharsets.UTF_8),
                    fallbackId = fallbackId,
                    fallbackTitle = baseName,
                    fallbackEntry = "classes.dex",
                    defaultRuntime = GameRuntimeType.NATIVE_DEX,
                    importedAtMs = System.currentTimeMillis(),
                    packageSizeBytes = totalBytes
                ) ?: return GameImportResult.Failure("plugin.json 格式有误，请检查 JSON 语法。")

                if (parsedNative.minApiVersion > PluginApiConstants.CURRENT_API_VERSION) {
                    return GameImportResult.Failure(
                        "该原生插件需要插件接口 v${parsedNative.minApiVersion}，当前游戏盒子支持最高 v${PluginApiConstants.CURRENT_API_VERSION}。"
                    )
                }
                if (parsedNative.entryClass.isBlank()) {
                    return GameImportResult.Failure("plugin.json 缺少入口类（entryClass）。")
                }

                val dexFile = File(stagingDir, parsedNative.entryFile)
                val dexCanonical = dexFile.canonicalPath
                if (!dexCanonical.startsWith(stagingCanonical + File.separator) || !dexFile.exists() || !dexFile.isFile) {
                    return GameImportResult.Failure("原生插件包缺少字节码文件：${parsedNative.entryFile}")
                }
                if (!NativePluginLoader.hasValidDexMagic(dexFile.readBytes())) {
                    return GameImportResult.Failure("字节码文件 ${parsedNative.entryFile} 不是有效的 Android DEX 文件。")
                }

                val finalNative = parsedNative.copy(runtimeType = GameRuntimeType.NATIVE_DEX)
                if (builtInGameIdFor(finalNative.id, finalNative.title) != null) {
                    return GameImportResult.Failure("「${finalNative.title}」已原生内置在游戏盒子中，无需重复导入，返回大厅即可直接游玩！")
                }
                File(stagingDir, META_FILE_NAME).writeText(
                    SimpleJsonCodec.serializeRecord(finalNative),
                    StandardCharsets.UTF_8
                )

                val targetDir = gameDir(finalNative.id)
                val isUpdate = targetDir.exists()
                replaceDirectory(stagingDir, targetDir)
                // Mark final classes.dex read-only for Android 14+ defense-in-depth
                runCatching { File(targetDir, finalNative.entryFile).setReadOnly() }
                return GameImportResult.Success(finalNative, isUpdate = isUpdate)
            }

            // Otherwise, treat as offline HTML5 package (`manifest.json` optional + `index.html`)
            val manifestFile = File(stagingDir, MANIFEST_FILE_NAME)
            val defaultEntry = when {
                File(stagingDir, "index.html").exists() -> "index.html"
                else -> normalizedEntries.keys.firstOrNull {
                    it.lowercase(Locale.ROOT).endsWith(".html") || it.lowercase(Locale.ROOT).endsWith(".htm")
                }
            }

            val parsedRecord = if (manifestFile.exists()) {
                SimpleJsonCodec.parseRecord(
                    jsonText = manifestFile.readText(StandardCharsets.UTF_8),
                    fallbackId = fallbackId,
                    fallbackTitle = baseName,
                    fallbackEntry = defaultEntry ?: "index.html",
                    defaultRuntime = GameRuntimeType.HTML5,
                    importedAtMs = System.currentTimeMillis(),
                    packageSizeBytes = totalBytes
                ) ?: return GameImportResult.Failure("manifest.json 格式有误，请检查 JSON 语法。")
            } else {
                if (defaultEntry == null) {
                    return GameImportResult.Failure("压缩包中未找到 plugin.json（原生插件）或 index.html（离线网页游戏）。")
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

            if (builtInGameIdFor(parsedRecord.id, parsedRecord.title) != null) {
                return GameImportResult.Failure("「${parsedRecord.title}」已原生内置在游戏盒子中，无需重复导入，返回大厅即可直接游玩！")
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

    private fun extractZipEntriesWithCharsetFallback(bytes: ByteArray): Pair<LinkedHashMap<String, ByteArray>, Long>? {
        val charsets = buildList {
            add(StandardCharsets.UTF_8)
            runCatching { Charset.forName("GBK") }.getOrNull()?.let { add(it) }
        }
        for (cs in charsets) {
            try {
                val entries = linkedMapOf<String, ByteArray>()
                var totalBytes = 0L
                var entryCount = 0
                ZipInputStream(ByteArrayInputStream(bytes), cs).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        val rawName = entry.name.replace('\\', '/')
                        if (rawName.startsWith("__MACOSX/") || rawName.endsWith("/.DS_Store") || rawName == ".DS_Store") {
                            zis.closeEntry()
                            continue
                        }
                        if (rawName.startsWith("/") || rawName.split('/').any { it == ".." }) {
                            return null
                        }
                        if (!entry.isDirectory) {
                            entryCount++
                            if (entryCount > MAX_ZIP_ENTRIES) return null
                            val data = readBoundedBytes(zis, MAX_PACKAGE_BYTES - totalBytes) ?: return null
                            totalBytes += data.size
                            entries[rawName.trimStart('/')] = data
                        }
                        zis.closeEntry()
                    }
                }
                return entries to totalBytes
            } catch (_: IllegalArgumentException) {
                // Retry with GBK charset for Windows Chinese-named ZIP archives
                continue
            }
        }
        return null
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
            // Ensure previously read-only classes.dex files can be removed cleanly on upgrade
            targetDir.walkBottomUp().forEach { runCatching { it.setWritable(true) } }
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
        const val PLUGIN_MANIFEST_FILE_NAME = "plugin.json"
        const val MANIFEST_FILE_NAME = "manifest.json"
        const val META_FILE_NAME = ".gamebox_meta.json"
        const val VIRTUAL_HOST = "gamebox.local"
        const val VIRTUAL_ORIGIN = "https://$VIRTUAL_HOST/"
        const val MAX_PACKAGE_BYTES = 50L * 1024L * 1024L // 50 MB
        const val MAX_ZIP_ENTRIES = 500

        /**
         * Returns the built-in [MiniGameCatalog] game ID if the given plugin/import ID or title
         * corresponds to a game that is already natively built into the current App, preventing
         * duplicate downloads or duplicate Hub cards.
         */
        fun builtInGameIdFor(rawId: String, title: String? = null): String? {
            val normalizedId = rawId.trim().lowercase(Locale.ROOT).removePrefix(ImportedGameRecord.ID_PREFIX)
            val normalizedTitle = title?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return when {
                normalizedId == "starwatch" ||
                    normalizedId == "starwatch_td" ||
                    normalizedId.startsWith("starwatch_") ||
                    normalizedId.contains("astral_bastion") ||
                    normalizedTitle.contains("星界守望") -> MiniGameCatalog.ID_STARWATCH

                normalizedId == "pet_link_25" ||
                    normalizedId == "pet_link_25_native" ||
                    normalizedId == "petlink" ||
                    normalizedId == "petlink25" ||
                    normalizedTitle.contains("宠物连连看") -> MiniGameCatalog.ID_PET_LINK

                else -> null
            }
        }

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
