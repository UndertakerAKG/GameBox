package com.watersort.game.plugin

import androidx.compose.runtime.Composable

/**
 * Stable Host <-> Native Plugin contract for GameBox (游戏盒子).
 *
 * Any external Kotlin + Jetpack Compose game compiled against `:plugin-api` (as `compileOnly`)
 * and packaged into a `.gbplugin` / `.zip` (`plugin.json` + `classes.dex`) can be dynamically
 * imported and executed natively inside GameBox without reinstalling the APK!
 */
object PluginApiConstants {
    const val CURRENT_API_VERSION = 1
}

data class PluginRuleStep(
    val icon: String,
    val title: String,
    val description: String
)

enum class PluginSound {
    SELECT,
    MERGE,
    COMPLETE,
    WIN,
    LOSE,
    UNDO,
    INVALID
}

enum class PluginControlSize {
    SMALL,
    MEDIUM,
    LARGE,
    EXTRA_LARGE
}

data class PluginThemeColors(
    val isDark: Boolean,
    val backgroundTop: Long,
    val backgroundMid: Long,
    val backgroundBottom: Long,
    val surfaceGlass: Long,
    val surfaceBorder: Long,
    val textPrimary: Long,
    val textSecondary: Long,
    val accentPrimary: Long,
    val accentSecondary: Long
)

/**
 * Native services provided by the GameBox host to every dynamically loaded Kotlin/Compose plugin.
 */
interface PluginHostBridge {
    val themeColors: PluginThemeColors
    val controlSize: PluginControlSize
    val bestScore: Int
    val wins: Int
    val latestStage: Int

    fun playSound(sound: PluginSound)
    fun saveBestScore(score: Int): Boolean
    fun incrementWins(): Int
    fun advanceStage(stage: Int): Int

    fun saveSnapshot(summary: String, payload: String)
    fun loadSnapshot(): String?
    fun clearSnapshot()

    fun exitToHub()

    /**
     * Registers a callback invoked when the user taps the host top-bar `↻` Restart button.
     */
    fun registerRestartHandler(onRestart: () -> Unit)

    /**
     * Registers callbacks invoked when the host's ResumeGameDialog resolves.
     */
    fun registerResumeHandler(onResume: (payload: String) -> Unit, onNewGame: () -> Unit)
}

/**
 * Entry-point interface implemented by every native Kotlin/Compose game plugin.
 * Implementations MUST provide a public no-arg constructor.
 */
interface NativeGamePlugin {
    val pluginId: String
    val title: String
    val subtitle: String
    val version: String
    val iconEmoji: String
    val category: String get() = "imported"
    val accentStartColor: Long get() = 0xFF6366F1
    val accentEndColor: Long get() = 0xFFEC4899
    val rules: List<PluginRuleStep> get() = emptyList()
    val tips: List<String> get() = emptyList()

    /**
     * Full native Jetpack Compose UI of the mini-game.
     */
    @Composable
    fun Content(host: PluginHostBridge)
}
