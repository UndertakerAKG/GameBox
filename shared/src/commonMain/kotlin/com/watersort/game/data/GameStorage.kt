package com.watersort.game.data

import com.watersort.game.engine.AppThemeStyle
import com.watersort.game.engine.BottleSkin
import com.watersort.game.platform.KeyValueStore
import com.watersort.game.platform.createKeyValueStore

class GameStorage(
    private val store: KeyValueStore = createKeyValueStore("water_sort_prefs")
) {
    var currentLevel: Int
        get() = store.getInt(KEY_CURRENT_LEVEL, 1).coerceAtLeast(1)
        set(value) = store.putInt(KEY_CURRENT_LEVEL, value.coerceAtLeast(1))

    var maxUnlockedLevel: Int
        get() = store.getInt(KEY_MAX_UNLOCKED, 1).coerceAtLeast(1)
        set(value) = store.putInt(KEY_MAX_UNLOCKED, value.coerceAtLeast(1))

    var soundEnabled: Boolean
        get() = store.getBoolean(KEY_SOUND_ENABLED, true)
        set(value) = store.putBoolean(KEY_SOUND_ENABLED, value)

    var hapticsEnabled: Boolean
        get() = store.getBoolean(KEY_HAPTICS_ENABLED, true)
        set(value) = store.putBoolean(KEY_HAPTICS_ENABLED, value)

    var colorblindSymbols: Boolean
        get() = store.getBoolean(KEY_COLORBLIND_SYMBOLS, false)
        set(value) = store.putBoolean(KEY_COLORBLIND_SYMBOLS, value)

    var bottleSkin: BottleSkin
        get() = BottleSkin.fromId(store.getString(KEY_BOTTLE_SKIN, BottleSkin.CLASSIC_TUBE.id))
        set(value) = store.putString(KEY_BOTTLE_SKIN, value.id)

    var themeStyle: AppThemeStyle
        get() = AppThemeStyle.fromId(store.getString(KEY_THEME_STYLE, AppThemeStyle.STARRY_NIGHT.id))
        set(value) = store.putString(KEY_THEME_STYLE, value.id)

    var waterSortTutorialCompleted: Boolean
        get() = store.getBoolean(KEY_TUTORIAL_COMPLETED, false)
        set(value) = store.putBoolean(KEY_TUTORIAL_COMPLETED, value)

    fun getStars(level: Int): Int = store.getInt("$KEY_STARS_PREFIX$level", 0).coerceIn(0, 3)

    fun saveStars(level: Int, stars: Int) {
        val prev = getStars(level)
        if (stars > prev) {
            store.putInt("$KEY_STARS_PREFIX$level", stars.coerceIn(0, 3))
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

    fun getTotalStars(): Int = getAllStars(maxOf(maxUnlockedLevel, 100)).values.sum()

    fun saveInProgressSnapshot(summary: String, payload: String) {
        store.putString(KEY_SNAP_SUMMARY, summary)
        store.putString(KEY_SNAP_PAYLOAD, payload)
    }

    fun loadInProgressSnapshot(): Pair<String, String>? {
        val pay = store.getString(KEY_SNAP_PAYLOAD, null)
        if (pay.isNullOrBlank()) return null
        val sum = store.getString(KEY_SNAP_SUMMARY, "上次未完成的倒水瓶残局") ?: "上次未完成的倒水瓶残局"
        return sum to pay
    }

    fun clearInProgressSnapshot() {
        store.remove(KEY_SNAP_SUMMARY)
        store.remove(KEY_SNAP_PAYLOAD)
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
