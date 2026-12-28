package com.watersort.game.data

import android.content.Context
import com.watersort.game.BuildConfig
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.importer.GamePackageManager

/**
 * Handles seamless overwrite-install upgrades without losing any player data:
 * 1. Backfills stage/level progress from v1.0.0 win counters so progress immediately appears.
 * 2. Migrates legacy 2048 & Sudoku in-progress boards into the unified snapshot system.
 * 3. Preserves all Water Sort stars/levels/preferences and clears only transient UI state.
 */
object AppUpgradeManager {

    data class UpgradeReport(
        val upgraded: Boolean,
        val fromVersion: Int,
        val toVersion: Int
    )

    fun runMigrationsIfNeeded(context: Context): UpgradeReport {
        val storage = CollectionStorage(context)
        val currentVersion = BuildConfig.VERSION_CODE
        val prevVersion = storage.lastInstalledVersionCode

        // Clean up any stale imported copies of games that are now natively built-in
        // (e.g. old HTML5 Starwatch or PetLink25 plugin copies) without touching saved progress.
        runCatching { GamePackageManager(context).pruneBuiltInDuplicates() }

        if (prevVersion == currentVersion) {
            return UpgradeReport(upgraded = false, fromVersion = prevVersion, toVersion = currentVersion)
        }

        // Migration to v2 (versionCode >= 2):
        if (prevVersion < 2) {
            migrateV1ToV2(storage)
        }

        storage.lastInstalledVersionCode = currentVersion
        return UpgradeReport(upgraded = prevVersion > 0, fromVersion = prevVersion, toVersion = currentVersion)
    }

    /**
     * Pure testable migration logic from v1.0.0 -> v2.0.0.
     */
    fun migrateV1ToV2(storage: CollectionStorage) {
        // 1. Backfill Link-Link & Match-3 latest frontier stage from v1 wins counter
        listOf(MiniGameCatalog.ID_LINKLINK, MiniGameCatalog.ID_MATCH3).forEach { id ->
            val wins = storage.getWins(id)
            if (wins > 0) {
                storage.advanceLatestProgress(id, wins + 1)
                for (s in 1..wins) {
                    storage.markStageCleared(id, s)
                }
            }
        }

        // 2. Backfill Klotski cleared stages from v1 wins counter
        val klotskiWins = storage.getWins(MiniGameCatalog.ID_KLOTSKI)
        if (klotskiWins > 0) {
            val capped = klotskiWins.coerceAtMost(3)
            storage.advanceLatestProgress(MiniGameCatalog.ID_KLOTSKI, capped)
            for (s in 0 until capped) {
                storage.markStageCleared(MiniGameCatalog.ID_KLOTSKI, s)
            }
        }

        // 3. Migrate legacy 2048 saved board into unified snapshot format
        val legacy2048Board = storage.getString("2048_board", "")
        if (legacy2048Board.isNotBlank() && storage.loadSnapshot(MiniGameCatalog.ID_2048) == null) {
            val legacyScore = storage.getInt("2048_score", 0)
            storage.saveSnapshot(
                gameId = MiniGameCatalog.ID_2048,
                summary = "上次残局：当前 $legacyScore 分",
                payload = "$legacyScore|$legacy2048Board"
            )
        }

        // 4. Migrate legacy Sudoku saved board into unified snapshot format
        val legacyInit = storage.getString("sudoku_init", "")
        val legacySol = storage.getString("sudoku_sol", "")
        val legacyCur = storage.getString("sudoku_cur", "")
        if (legacyInit.length == 81 && legacySol.length == 81 && legacyCur.length == 81 &&
            storage.loadSnapshot(MiniGameCatalog.ID_SUDOKU) == null
        ) {
            val diffOrd = storage.getInt("sudoku_diff", 0)
            val emptyLeft = legacyCur.count { it == '0' }
            if (emptyLeft > 0) {
                storage.saveSnapshot(
                    gameId = MiniGameCatalog.ID_SUDOKU,
                    summary = "上次残局：还剩 $emptyLeft 个空格",
                    payload = "$diffOrd|$legacyInit|$legacySol|$legacyCur"
                )
            }
        }
    }
}
