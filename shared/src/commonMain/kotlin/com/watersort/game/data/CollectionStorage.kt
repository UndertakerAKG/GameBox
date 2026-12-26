package com.watersort.game.data

import com.watersort.game.platform.KeyValueStore
import com.watersort.game.platform.createKeyValueStore

enum class ControlSizeTier(val id: String, val label: String) {
    SMALL("small", "小号"),
    MEDIUM("medium", "中号"),
    LARGE("large", "大号"),
    EXTRA_LARGE("xlarge", "超大号");

    fun next(): ControlSizeTier = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromId(id: String?): ControlSizeTier = entries.find { it.id == id } ?: LARGE
    }
}

enum class ResumePolicy(val id: String, val label: String, val desc: String) {
    ASK("ask", "每次询问", "进入时弹窗提示「是否继续上一局？」"),
    AUTO_RESUME("auto", "自动继续", "直接恢复上次退出前的残局"),
    ALWAYS_NEW("new", "每次新开", "跳过残局，直接开始新的一局");

    companion object {
        fun fromId(id: String?): ResumePolicy = entries.find { it.id == id } ?: ASK
    }
}

data class SavedSnapshot(
    val summary: String,
    val payload: String
)

class CollectionStorage(
    private val store: KeyValueStore = createKeyValueStore("mini_game_collection_prefs")
) {
    var seniorMode: Boolean
        get() = controlSizeTier == ControlSizeTier.LARGE || controlSizeTier == ControlSizeTier.EXTRA_LARGE
        set(value) {
            controlSizeTier = if (value) ControlSizeTier.LARGE else ControlSizeTier.MEDIUM
        }

    var controlSizeTier: ControlSizeTier
        get() {
            val saved = store.getString(KEY_CONTROL_SIZE_TIER, null)
            if (saved != null) return ControlSizeTier.fromId(saved)
            val legacySenior = store.getBoolean(KEY_SENIOR_MODE, true)
            return if (legacySenior) ControlSizeTier.LARGE else ControlSizeTier.MEDIUM
        }
        set(value) {
            store.putString(KEY_CONTROL_SIZE_TIER, value.id)
            store.putBoolean(KEY_SENIOR_MODE, value == ControlSizeTier.LARGE || value == ControlSizeTier.EXTRA_LARGE)
        }

    var resumePolicy: ResumePolicy
        get() = ResumePolicy.fromId(store.getString(KEY_RESUME_POLICY, ResumePolicy.ASK.id))
        set(value) = store.putString(KEY_RESUME_POLICY, value.id)

    var lastInstalledVersionCode: Int
        get() = store.getInt(KEY_LAST_VERSION_CODE, 0)
        set(value) = store.putInt(KEY_LAST_VERSION_CODE, value)

    var otaMirrorPrefix: String
        get() = store.getString(KEY_OTA_MIRROR_PREFIX, "") ?: ""
        set(value) = store.putString(KEY_OTA_MIRROR_PREFIX, value.trim())

    fun isTutorialDone(gameId: String): Boolean = store.getBoolean("tut_$gameId", false)

    fun markTutorialDone(gameId: String) {
        store.putBoolean("tut_$gameId", true)
    }

    fun getBestScore(gameId: String): Int = store.getInt("best_score_$gameId", 0)

    fun saveBestScore(gameId: String, score: Int): Boolean {
        val prev = getBestScore(gameId)
        if (score > prev) {
            store.putInt("best_score_$gameId", score)
            return true
        }
        return false
    }

    fun getWins(gameId: String): Int = store.getInt("wins_$gameId", 0)

    fun incrementWins(gameId: String): Int {
        val next = getWins(gameId) + 1
        store.putInt("wins_$gameId", next)
        return next
    }

    fun getBestTimeSec(gameId: String): Int = store.getInt("best_time_$gameId", 0)

    fun saveBestTimeSec(gameId: String, sec: Int) {
        val prev = getBestTimeSec(gameId)
        if (sec > 0 && (prev == 0 || sec < prev)) {
            store.putInt("best_time_$gameId", sec)
        }
    }

    fun getLatestProgressStage(gameId: String, defaultStage: Int = 1): Int {
        val maxS = store.getInt("max_stage_$gameId", defaultStage)
        val curS = store.getInt("cur_stage_$gameId", defaultStage)
        return maxOf(maxS, curS, defaultStage)
    }

    fun advanceLatestProgress(gameId: String, nextStage: Int): Int {
        val prev = getLatestProgressStage(gameId, nextStage)
        val updated = maxOf(prev, nextStage)
        store.putInt("max_stage_$gameId", updated)
        store.putInt("cur_stage_$gameId", updated)
        return updated
    }

    fun getCurrentStage(gameId: String, defaultStage: Int = 1): Int =
        getLatestProgressStage(gameId, defaultStage)

    fun saveCurrentStage(gameId: String, stage: Int) {
        advanceLatestProgress(gameId, stage)
    }

    fun getMaxStage(gameId: String, defaultStage: Int = 1): Int =
        getLatestProgressStage(gameId, defaultStage)

    fun getClearedStages(gameId: String): Set<Int> {
        val raw = store.getString("cleared_stages_$gameId", "") ?: ""
        if (raw.isBlank()) return emptySet()
        return raw.split(",").mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun markStageCleared(gameId: String, stage: Int): Set<Int> {
        val next = getClearedStages(gameId) + stage
        store.putString("cleared_stages_$gameId", next.sorted().joinToString(","))
        return next
    }

    fun saveSnapshot(gameId: String, summary: String, payload: String) {
        store.putString("snap_sum_$gameId", summary)
        store.putString("snap_pay_$gameId", payload)
    }

    fun loadSnapshot(gameId: String): SavedSnapshot? {
        val pay = store.getString("snap_pay_$gameId", null)
        if (pay.isNullOrBlank()) return null
        val sum = store.getString("snap_sum_$gameId", "上次未完成的对局") ?: "上次未完成的对局"
        return SavedSnapshot(summary = sum, payload = pay)
    }

    fun clearSnapshot(gameId: String) {
        store.remove("snap_sum_$gameId")
        store.remove("snap_pay_$gameId")
    }

    fun getInt(key: String, defaultValue: Int = 0): Int = store.getInt(key, defaultValue)
    fun putInt(key: String, value: Int) { store.putInt(key, value) }
    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean = store.getBoolean(key, defaultValue)
    fun putBoolean(key: String, value: Boolean) { store.putBoolean(key, value) }
    fun getString(key: String, defaultValue: String = ""): String = store.getString(key, defaultValue) ?: defaultValue
    fun putString(key: String, value: String) { store.putString(key, value) }

    companion object {
        private const val KEY_SENIOR_MODE = "pref_senior_mode"
        private const val KEY_CONTROL_SIZE_TIER = "pref_control_size_tier"
        private const val KEY_RESUME_POLICY = "pref_resume_policy"
        private const val KEY_LAST_VERSION_CODE = "meta_last_version_code"
        private const val KEY_OTA_MIRROR_PREFIX = "pref_ota_mirror_prefix"
    }
}
