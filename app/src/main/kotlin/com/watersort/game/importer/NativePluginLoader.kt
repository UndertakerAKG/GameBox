package com.watersort.game.importer

import android.content.Context
import android.os.Build
import com.watersort.game.plugin.NativeGamePlugin
import com.watersort.game.plugin.PluginApiConstants
import dalvik.system.DexClassLoader
import dalvik.system.InMemoryDexClassLoader
import java.io.File
import java.nio.ByteBuffer

sealed class NativePluginLoadResult {
    data class Loaded(val plugin: NativeGamePlugin) : NativePluginLoadResult()
    data class Failure(val reason: String) : NativePluginLoadResult()
}

/**
 * Dynamically loads compiled Kotlin / Jetpack Compose game plugins (`classes.dex`) at runtime
 * without reinstalling the host APK.
 *
 * - Android 8.0+ (API 26–36): Uses [InMemoryDexClassLoader] directly from a read-only RAM ByteBuffer,
 *   fully compliant with Android 14+ Safer Dynamic Code Loading (zero writable-file SecurityException)
 *   and zero stale `.odex` cache when upgrading a plugin in-place.
 * - Android 7.0–7.1 (API 24–25): Falls back to read-only [DexClassLoader].
 */
object NativePluginLoader {

    fun hasValidDexMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        // Standard Android DEX header: "dex\n035\0" .. "dex\n041\0"
        return bytes[0] == 0x64.toByte() && // 'd'
            bytes[1] == 0x65.toByte() && // 'e'
            bytes[2] == 0x78.toByte() && // 'x'
            bytes[3] == 0x0A.toByte()    // '\n'
    }

    fun loadPlugin(
        context: Context,
        record: ImportedGameRecord,
        dexFile: File
    ): NativePluginLoadResult {
        if (record.minApiVersion > PluginApiConstants.CURRENT_API_VERSION) {
            return NativePluginLoadResult.Failure(
                "此插件需要更高版本的游戏盒子插件接口（需要 API v${record.minApiVersion}，当前为 v${PluginApiConstants.CURRENT_API_VERSION}）。"
            )
        }
        if (record.entryClass.isBlank()) {
            return NativePluginLoadResult.Failure("插件描述文件 plugin.json 缺少入口类名（entryClass）。")
        }
        if (!dexFile.exists() || !dexFile.isFile) {
            return NativePluginLoadResult.Failure("找不到原生插件字节码文件（${record.entryFile}），请重新导入。")
        }

        return try {
            val dexBytes = dexFile.readBytes()
            if (!hasValidDexMagic(dexBytes)) {
                return NativePluginLoadResult.Failure("插件 DEX 文件格式无效或已损坏。")
            }

            val hostClassLoader = NativeGamePlugin::class.java.classLoader
                ?: context.classLoader

            val pluginClassLoader: ClassLoader = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                InMemoryDexClassLoader(ByteBuffer.wrap(dexBytes), hostClassLoader)
            } else {
                val odexDir = File(context.codeCacheDir, "gb_plugin_odex/${record.id}_${record.importedAtMs}")
                if (!odexDir.exists()) odexDir.mkdirs()
                dexFile.setReadOnly()
                DexClassLoader(dexFile.absolutePath, odexDir.absolutePath, null, hostClassLoader)
            }

            val loadedClass = pluginClassLoader.loadClass(record.entryClass)
            if (!NativeGamePlugin::class.java.isAssignableFrom(loadedClass)) {
                return NativePluginLoadResult.Failure(
                    "入口类 ${record.entryClass} 未实现 NativeGamePlugin 接口。"
                )
            }

            val instance = loadedClass.getDeclaredConstructor().newInstance() as NativeGamePlugin
            NativePluginLoadResult.Loaded(instance)
        } catch (e: ClassNotFoundException) {
            NativePluginLoadResult.Failure("未在插件中找到入口类：${record.entryClass}")
        } catch (e: LinkageError) {
            NativePluginLoadResult.Failure("插件与当前宿主版本不兼容：${e.message ?: e.javaClass.simpleName}")
        } catch (e: Throwable) {
            NativePluginLoadResult.Failure("原生插件加载失败：${e.message ?: e.javaClass.simpleName}")
        }
    }
}
