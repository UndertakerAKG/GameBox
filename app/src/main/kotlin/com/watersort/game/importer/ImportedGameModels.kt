package com.watersort.game.importer

import androidx.compose.ui.graphics.Color
import com.watersort.game.hub.GameCategory
import com.watersort.game.hub.GameRuleStep
import com.watersort.game.hub.MiniGameDescriptor

enum class GameRuntimeType(val id: String) {
    NATIVE_DEX("native_dex"),
    HTML5("html5");

    companion object {
        fun fromId(raw: String?): GameRuntimeType =
            entries.find { it.id.equals(raw, ignoreCase = true) } ?: HTML5
    }
}

/**
 * Metadata for a user-imported offline mini-game stored in app-private storage.
 * Supports BOTH:
 * - [GameRuntimeType.NATIVE_DEX]: Pure native Kotlin / Jetpack Compose plugins (`.gbplugin` / `.zip` with `classes.dex`)
 * - [GameRuntimeType.HTML5]: Offline HTML5 packages (`.html` / `.zip`)
 */
data class ImportedGameRecord(
    val id: String,
    val title: String,
    val subtitle: String,
    val version: String,
    val iconEmoji: String,
    val categoryId: String,
    val entryFile: String,
    val runtimeType: GameRuntimeType = GameRuntimeType.HTML5,
    val entryClass: String = "",
    val minApiVersion: Int = 1,
    val accentStartHex: String,
    val accentEndHex: String,
    val rules: List<GameRuleStep>,
    val tips: List<String>,
    val importedAtMs: Long,
    val packageSizeBytes: Long
) {
    fun toDescriptor(): MiniGameDescriptor {
        val cat = when (categoryId.lowercase()) {
            "puzzle" -> GameCategory.PUZZLE
            "arcade" -> GameCategory.ARCADE
            "board" -> GameCategory.BOARD
            else -> GameCategory.IMPORTED
        }
        val isNative = runtimeType == GameRuntimeType.NATIVE_DEX
        return MiniGameDescriptor(
            id = id,
            title = title,
            subtitle = subtitle,
            category = cat,
            iconEmoji = iconEmoji.ifBlank { if (isNative) "⚡" else "🕹️" },
            accentStart = parseHexColor(accentStartHex, Color(0xFF6366F1)),
            accentEnd = parseHexColor(accentEndHex, Color(0xFFEC4899)),
            available = true,
            hasInteractiveTutorial = false,
            isImported = true,
            isNativePlugin = isNative,
            version = version,
            rules = rules.ifEmpty {
                listOf(
                    GameRuleStep(
                        if (isNative) "⚡" else "🕹️",
                        if (isNative) "纯原生插件" else "离线游玩",
                        if (isNative) "这是动态加载的纯原生 Kotlin / Jetpack Compose 插件，原生渲染流畅运行，无需重装 App。"
                        else "这是您自行导入的离线小游戏，无需联网即可随时畅玩。"
                    ),
                    GameRuleStep("💾", "进度保存", "最高分与残局数据保存在本机，后续覆盖更新插件包不会丢失记录。"),
                    GameRuleStep("↻", "重新开始", "点击右上角刷新按钮可立即重新开始当前游戏。")
                )
            },
            tips = tips
        )
    }

    companion object {
        const val ID_PREFIX = "custom_"

        fun sanitizeId(raw: String): String {
            val base = raw.trim().lowercase()
                .removePrefix(ID_PREFIX)
                .replace(Regex("[^a-z0-9_-]+"), "_")
                .trim('_', '-')
            val clean = if (base.isEmpty()) "game_${System.currentTimeMillis() % 100000}" else base.take(40)
            return "$ID_PREFIX$clean"
        }

        fun parseHexColor(hex: String?, fallback: Color): Color {
            if (hex.isNullOrBlank()) return fallback
            val clean = hex.trim().removePrefix("#")
            return try {
                val argb = when (clean.length) {
                    6 -> (0xFF000000L or clean.toLong(16))
                    8 -> clean.toLong(16)
                    else -> return fallback
                }
                Color(argb)
            } catch (_: NumberFormatException) {
                fallback
            }
        }
    }
}

sealed class GameImportResult {
    data class Success(val record: ImportedGameRecord, val isUpdate: Boolean) : GameImportResult()
    data class Failure(val reason: String) : GameImportResult()
}

/**
 * Pure-Kotlin zero-dependency JSON parser and serializer for `manifest.json` and `meta.json`.
 * Works identically on Android runtime and pure JVM unit tests (no `org.json` stub limitations).
 */
object SimpleJsonCodec {

    fun parseObject(jsonText: String): Map<String, Any?>? {
        val cleaned = jsonText.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return null
        val parser = Parser(cleaned)
        return try {
            val value = parser.parseValue()
            @Suppress("UNCHECKED_CAST")
            value as? Map<String, Any?>
        } catch (_: Exception) {
            null
        }
    }

    fun toJson(value: Any?): String = when (value) {
        null -> "null"
        is Boolean -> value.toString()
        is Number -> value.toString()
        is String -> quote(value)
        is Map<*, *> -> value.entries.joinToString(prefix = "{", postfix = "}") { (k, v) ->
            "${quote(k.toString())}:${toJson(v)}"
        }
        is List<*> -> value.joinToString(prefix = "[", postfix = "]") { toJson(it) }
        else -> quote(value.toString())
    }

    fun quote(str: String): String {
        val sb = StringBuilder(str.length + 2)
        sb.append('"')
        for (ch in str) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    fun serializeRecord(record: ImportedGameRecord): String {
        val map = linkedMapOf<String, Any?>(
            "id" to record.id,
            "title" to record.title,
            "subtitle" to record.subtitle,
            "version" to record.version,
            "iconEmoji" to record.iconEmoji,
            "category" to record.categoryId,
            "entry" to record.entryFile,
            "runtimeType" to record.runtimeType.id,
            "entryClass" to record.entryClass,
            "minApiVersion" to record.minApiVersion,
            "accentStart" to record.accentStartHex,
            "accentEnd" to record.accentEndHex,
            "importedAtMs" to record.importedAtMs,
            "packageSizeBytes" to record.packageSizeBytes,
            "rules" to record.rules.map { step ->
                linkedMapOf(
                    "icon" to step.icon,
                    "title" to step.title,
                    "description" to step.description
                )
            },
            "tips" to record.tips
        )
        return toJson(map)
    }

    fun parseRecord(
        jsonText: String,
        fallbackId: String,
        fallbackTitle: String,
        fallbackEntry: String = "index.html",
        defaultRuntime: GameRuntimeType = GameRuntimeType.HTML5,
        importedAtMs: Long = System.currentTimeMillis(),
        packageSizeBytes: Long = 0L
    ): ImportedGameRecord? {
        val obj = parseObject(jsonText) ?: return null
        val rawId = obj["id"]?.toString()?.takeIf { it.isNotBlank() } ?: fallbackId
        val id = ImportedGameRecord.sanitizeId(rawId)
        val title = obj["title"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackTitle
        val entryClass = obj["entryClass"]?.toString()?.trim().orEmpty()
        val explicitRuntime = obj["runtimeType"]?.toString()?.trim()
        val runtimeType = when {
            !explicitRuntime.isNullOrEmpty() -> GameRuntimeType.fromId(explicitRuntime)
            entryClass.isNotEmpty() -> GameRuntimeType.NATIVE_DEX
            else -> defaultRuntime
        }
        val subtitle = obj["subtitle"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (runtimeType == GameRuntimeType.NATIVE_DEX) "纯原生 Kotlin 插件 · 离线畅玩" else "自定义导入 · 离线畅玩"
        val version = obj["version"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: "1.0.0"
        val iconEmoji = obj["iconEmoji"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (runtimeType == GameRuntimeType.NATIVE_DEX) "⚡" else "🕹️"
        val categoryId = obj["category"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: "imported"
        val rawEntry = (obj["dexFile"] ?: obj["entry"])?.toString()?.trim()?.replace('\\', '/')?.removePrefix("/")
        val entryFile = rawEntry?.takeIf { it.isNotEmpty() && !it.contains("..") } ?: fallbackEntry
        val minApiVersion = (obj["minApiVersion"] as? Number)?.toInt() ?: 1
        val accentStart = obj["accentStart"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: "#6366F1"
        val accentEnd = obj["accentEnd"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: "#EC4899"
        val savedAt = (obj["importedAtMs"] as? Number)?.toLong() ?: importedAtMs
        val sizeBytes = (obj["packageSizeBytes"] as? Number)?.toLong() ?: packageSizeBytes

        val rulesList = mutableListOf<GameRuleStep>()
        val rawRules = obj["rules"] as? List<*>
        rawRules?.forEach { item ->
            val m = item as? Map<*, *> ?: return@forEach
            val rTitle = m["title"]?.toString()?.trim().orEmpty()
            val rDesc = m["description"]?.toString()?.trim().orEmpty()
            val rIcon = m["icon"]?.toString()?.trim()?.ifEmpty { "🎮" } ?: "🎮"
            if (rTitle.isNotEmpty() || rDesc.isNotEmpty()) {
                rulesList.add(GameRuleStep(rIcon, rTitle.ifEmpty { "规则说明" }, rDesc))
            }
        }

        val tipsList = mutableListOf<String>()
        val rawTips = obj["tips"] as? List<*>
        rawTips?.forEach { item ->
            val t = item?.toString()?.trim().orEmpty()
            if (t.isNotEmpty()) tipsList.add(t)
        }

        return ImportedGameRecord(
            id = id,
            title = title.take(30),
            subtitle = subtitle.take(40),
            version = version.take(16),
            iconEmoji = iconEmoji.take(6),
            categoryId = categoryId,
            entryFile = entryFile,
            runtimeType = runtimeType,
            entryClass = entryClass,
            minApiVersion = minApiVersion,
            accentStartHex = accentStart,
            accentEndHex = accentEnd,
            rules = rulesList,
            tips = tipsList,
            importedAtMs = savedAt,
            packageSizeBytes = sizeBytes
        )
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) throw IllegalArgumentException("Unexpected EOF")
            return when (src[pos]) {
                '{' -> parseObj()
                '[' -> parseArr()
                '"' -> parseStr()
                't' -> expectLiteral("true", true)
                'f' -> expectLiteral("false", false)
                'n' -> expectLiteral("null", null)
                '-', in '0'..'9' -> parseNum()
                else -> throw IllegalArgumentException("Unexpected char ${src[pos]} at $pos")
            }
        }

        private fun parseObj(): Map<String, Any?> {
            pos++ // '{'
            skipWhitespace()
            val map = linkedMapOf<String, Any?>()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWhitespace()
                val key = parseStr()
                skipWhitespace()
                if (pos >= src.length || src[pos] != ':') throw IllegalArgumentException("Expected ':'")
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == '}') {
                    pos++
                    return map
                } else {
                    throw IllegalArgumentException("Expected ',' or '}'")
                }
            }
            throw IllegalArgumentException("Unterminated object")
        }

        private fun parseArr(): List<Any?> {
            pos++ // '['
            skipWhitespace()
            val list = mutableListOf<Any?>()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == ']') {
                    pos++
                    return list
                } else {
                    throw IllegalArgumentException("Expected ',' or ']'")
                }
            }
            throw IllegalArgumentException("Unterminated array")
        }

        private fun parseStr(): String {
            if (pos >= src.length || src[pos] != '"') throw IllegalArgumentException("Expected '\"'")
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Incomplete escape")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseNum(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos] in '0'..'9') pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun <T> expectLiteral(lit: String, result: T): T {
            if (!src.startsWith(lit, pos)) throw IllegalArgumentException("Expected $lit")
            pos += lit.length
            return result
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos] in " \t\r\n") pos++
        }
    }
}
