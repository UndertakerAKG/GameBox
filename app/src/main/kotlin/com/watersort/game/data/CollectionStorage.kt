package com.watersort.game.data

import android.content.Context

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

/**
 * Shared offline persistence for all mini-games in the collection:
 * - Tutorial completion flags
 * - Latest frontier progress level (NEVER overwritten when replaying/jumping to other levels)
 * - Cleared stages & high scores
 * - Unfinished match snapshots ("继续上一局")
 * - Senior-friendly large controls toggle & Resume policy preference
 */
class CollectionStorage(context: Context) {
    private val prefs = context.getSharedPreferences("mini_game_collection_prefs", Context.MODE_PRIVATE)

    // ---- Global UX Preferences ----

    var seniorMode: Boolean
        get() = controlSizeTier == ControlSizeTier.LARGE || controlSizeTier == ControlSizeTier.EXTRA_LARGE
        set(value) {
            controlSizeTier = if (value) ControlSizeTier.LARGE else ControlSizeTier.MEDIUM
        }

    var controlSizeTier: ControlSizeTier
        get() {
            val saved = prefs.getString(KEY_CONTROL_SIZE_TIER, null)
            if (saved != null) return ControlSizeTier.fromId(saved)
            // Backwards compatible with v2.0.0 boolean preference
            val legacySenior = prefs.getBoolean(KEY_SENIOR_MODE, true)
            return if (legacySenior) ControlSizeTier.LARGE else ControlSizeTier.MEDIUM
        }
        set(value) = prefs.edit()
            .putString(KEY_CONTROL_SIZE_TIER, value.id)
            .putBoolean(KEY_SENIOR_MODE, value == ControlSizeTier.LARGE || value == ControlSizeTier.EXTRA_LARGE)
            .apply()

    var resumePolicy: ResumePolicy
        get() = ResumePolicy.fromId(prefs.getString(KEY_RESUME_POLICY, ResumePolicy.ASK.id))
        set(value) = prefs.edit().putString(KEY_RESUME_POLICY, value.id).apply()

    var lastInstalledVersionCode: Int
        get() = prefs.getInt(KEY_LAST_VERSION_CODE, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_VERSION_CODE, value).apply()

    var otaMirrorPrefix: String
        get() = prefs.getString(KEY_OTA_MIRROR_PREFIX, "") ?: ""
        set(value) = prefs.edit().putString(KEY_OTA_MIRROR_PREFIX, value.trim()).apply()

    // ---- Tutorial & Scores ----

    fun isTutorialDone(gameId: String): Boolean = prefs.getBoolean("tut_$gameId", false)

    fun markTutorialDone(gameId: String) {
        prefs.edit().putBoolean("tut_$gameId", true).apply()
    }

    fun getBestScore(gameId: String): Int = prefs.getInt("best_score_$gameId", 0)

    fun saveBestScore(gameId: String, score: Int): Boolean {
        val prev = getBestScore(gameId)
        if (score > prev) {
            prefs.edit().putInt("best_score_$gameId", score).apply()
            return true
        }
        return false
    }

    fun getWins(gameId: String): Int = prefs.getInt("wins_$gameId", 0)

    fun incrementWins(gameId: String): Int {
        val next = getWins(gameId) + 1
        prefs.edit().putInt("wins_$gameId", next).apply()
        return next
    }

    fun getBestTimeSec(gameId: String): Int = prefs.getInt("best_time_$gameId", 0)

    fun saveBestTimeSec(gameId: String, sec: Int) {
        val prev = getBestTimeSec(gameId)
        if (sec > 0 && (prev == 0 || sec < prev)) {
            prefs.edit().putInt("best_time_$gameId", sec).apply()
        }
    }

    // ---- Stage / Level Progression Memory (Never loses latest frontier progress!) ----

    /**
     * Returns the player's latest frontier progress stage (highest unlocked / active progression).
     * Never decreases when jumping to play an arbitrary level.
     */
    fun getLatestProgressStage(gameId: String, defaultStage: Int = 1): Int {
        val maxS = prefs.getInt("max_stage_$gameId", defaultStage)
        val curS = prefs.getInt("cur_stage_$gameId", defaultStage)
        return maxOf(maxS, curS, defaultStage)
    }

    /**
     * Advances latest frontier progress only if [nextStage] is higher than recorded progress.
     */
    fun advanceLatestProgress(gameId: String, nextStage: Int): Int {
        val prev = getLatestProgressStage(gameId, nextStage)
        val updated = maxOf(prev, nextStage)
        prefs.edit()
            .putInt("max_stage_$gameId", updated)
            .putInt("cur_stage_$gameId", updated)
            .apply()
        return updated
    }

    fun getCurrentStage(gameId: String, defaultStage: Int = 1): Int {
        return getLatestProgressStage(gameId, defaultStage)
    }

    fun saveCurrentStage(gameId: String, stage: Int) {
        advanceLatestProgress(gameId, stage)
    }

    fun getMaxStage(gameId: String, defaultStage: Int = 1): Int {
        return getLatestProgressStage(gameId, defaultStage)
    }

    fun getClearedStages(gameId: String): Set<Int> {
        val raw = prefs.getString("cleared_stages_$gameId", "") ?: ""
        if (raw.isBlank()) return emptySet()
        return raw.split(",").mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun markStageCleared(gameId: String, stage: Int): Set<Int> {
        val next = getClearedStages(gameId) + stage
        prefs.edit().putString("cleared_stages_$gameId", next.sorted().joinToString(",")).apply()
        return next
    }

    // ---- Unfinished Match Snapshots ("是否要继续上一局游戏？") ----

    fun saveSnapshot(gameId: String, summary: String, payload: String) {
        prefs.edit()
            .putString("snap_sum_$gameId", summary)
            .putString("snap_pay_$gameId", payload)
            .apply()
    }

    fun loadSnapshot(gameId: String): SavedSnapshot? {
        val pay = prefs.getString("snap_pay_$gameId", null)
        if (pay.isNullOrBlank()) return null
        val sum = prefs.getString("snap_sum_$gameId", "上次未完成的对局") ?: "上次未完成的对局"
        return SavedSnapshot(summary = sum, payload = pay)
    }

    fun clearSnapshot(gameId: String) {
        prefs.edit()
            .remove("snap_sum_$gameId")
            .remove("snap_pay_$gameId")
            .apply()
    }

    // ---- Generic Preferences ----

    fun getInt(key: String, defaultValue: Int = 0): Int = prefs.getInt(key, defaultValue)

    fun putInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean = prefs.getBoolean(key, defaultValue)

    fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    fun getString(key: String, defaultValue: String = ""): String = prefs.getString(key, defaultValue) ?: defaultValue

    fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    companion object {
        private const val KEY_SENIOR_MODE = "pref_senior_mode"
        private const val KEY_CONTROL_SIZE_TIER = "pref_control_size_tier"
        private const val KEY_RESUME_POLICY = "pref_resume_policy"
        private const val KEY_LAST_VERSION_CODE = "meta_last_version_code"
        private const val KEY_OTA_MIRROR_PREFIX = "pref_ota_mirror_prefix"
    }
}
