package com.watersort.game.data

import android.content.Context
import com.watersort.game.engine.AppThemeStyle
import com.watersort.game.engine.BottleSkin

class GameStorage(context: Context) {

    private val prefs = context.getSharedPreferences("water_sort_prefs", Context.MODE_PRIVATE)

    var currentLevel: Int
        get() = prefs.getInt(KEY_CURRENT_LEVEL, 1).coerceAtLeast(1)
        set(value) = prefs.edit().putInt(KEY_CURRENT_LEVEL, value.coerceAtLeast(1)).apply()

    var maxUnlockedLevel: Int
        get() = prefs.getInt(KEY_MAX_UNLOCKED, 1).coerceAtLeast(1)
        set(value) = prefs.edit().putInt(KEY_MAX_UNLOCKED, value.coerceAtLeast(1)).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, value).apply()

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, value).apply()

    var colorblindSymbols: Boolean
        get() = prefs.getBoolean(KEY_COLORBLIND_SYMBOLS, false)
        set(value) = prefs.edit().putBoolean(KEY_COLORBLIND_SYMBOLS, value).apply()

    var bottleSkin: BottleSkin
        get() = BottleSkin.fromId(prefs.getString(KEY_BOTTLE_SKIN, BottleSkin.CLASSIC_TUBE.id))
        set(value) = prefs.edit().putString(KEY_BOTTLE_SKIN, value.id).apply()

    var themeStyle: AppThemeStyle
        get() = AppThemeStyle.fromId(prefs.getString(KEY_THEME_STYLE, AppThemeStyle.STARRY_NIGHT.id))
        set(value) = prefs.edit().putString(KEY_THEME_STYLE, value.id).apply()

    var waterSortTutorialCompleted: Boolean
        get() = prefs.getBoolean(KEY_TUTORIAL_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_TUTORIAL_COMPLETED, value).apply()

    fun getStars(level: Int): Int {
        return prefs.getInt("$KEY_STARS_PREFIX$level", 0).coerceIn(0, 3)
    }

    fun saveStars(level: Int, stars: Int) {
        val prev = getStars(level)
        if (stars > prev) {
            prefs.edit().putInt("$KEY_STARS_PREFIX$level", stars.coerceIn(0, 3)).apply()
        }
    }

    fun getAllStars(upToLevel: Int): Map<Int, Int> {
        val map = HashMap<Int, Int>()
        for (lvl in 1..upToLevel) {
            val s = getStars(lvl)
            if (s > 0) map[lvl] = s
        }
        return map
    }

    fun getTotalStars(): Int {
        return getAllStars(maxOf(maxUnlockedLevel, 100)).values.sum()
    }

    fun saveInProgressSnapshot(summary: String, payload: String) {
        prefs.edit()
            .putString(KEY_SNAP_SUMMARY, summary)
            .putString(KEY_SNAP_PAYLOAD, payload)
            .apply()
    }

    fun loadInProgressSnapshot(): Pair<String, String>? {
        val pay = prefs.getString(KEY_SNAP_PAYLOAD, null)
        if (pay.isNullOrBlank()) return null
        val sum = prefs.getString(KEY_SNAP_SUMMARY, "上次未完成的倒水瓶残局") ?: "上次未完成的倒水瓶残局"
        return sum to pay
    }

    fun clearInProgressSnapshot() {
        prefs.edit()
            .remove(KEY_SNAP_SUMMARY)
            .remove(KEY_SNAP_PAYLOAD)
            .apply()
    }

    companion object {
        private const val KEY_CURRENT_LEVEL = "current_level"
        private const val KEY_MAX_UNLOCKED = "max_unlocked_level"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_COLORBLIND_SYMBOLS = "colorblind_symbols"
        private const val KEY_BOTTLE_SKIN = "bottle_skin"
        private const val KEY_THEME_STYLE = "theme_style"
        private const val KEY_TUTORIAL_COMPLETED = "water_sort_tutorial_completed"
        private const val KEY_STARS_PREFIX = "stars_lvl_"
        private const val KEY_SNAP_SUMMARY = "water_sort_snap_summary"
        private const val KEY_SNAP_PAYLOAD = "water_sort_snap_payload"
    }
}
