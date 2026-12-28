package com.watersort.game.games.starwatch

import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.importer.GamePackageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StarwatchEngineTest {

    @Test
    fun all100LevelsAnd50EnemiesLoadCleanly() {
        assertEquals(100, StarwatchCatalog.CAMPAIGN_LEVELS.size)
        assertEquals(50, StarwatchCatalog.ROSTER_ORDER.size)
        assertEquals(50, StarwatchCatalog.ENEMIES.size)
        for (key in StarwatchCatalog.ROSTER_ORDER) {
            assertNotNull("Missing enemy $key", StarwatchCatalog.ENEMIES[key])
        }
        for (lv in StarwatchCatalog.CAMPAIGN_LEVELS) {
            assertTrue("Level ${lv.id} path empty", lv.path.size >= 2)
            assertTrue("Level ${lv.id} plots empty", lv.plots.isNotEmpty())
            assertTrue("Level ${lv.id} waves empty", lv.waves.size >= 7)
        }
    }

    @Test
    fun buildUpgradeTuneSellAndCombatLoopWorks() {
        val level = StarwatchCatalog.CAMPAIGN_LEVELS[0]
        val engine = StarwatchGameEngine(level, Random(42))
        val initialGold = engine.gold

        val err = engine.buildTower(0, "arrow")
        assertNull("Expected valid tower build", err)
        assertEquals(1, engine.towers.size)
        assertTrue(engine.gold < initialGold)

        val tower = engine.towers.first()
        val beforeDmg = tower.currentLevel.dmg
        assertTrue("Upgrade should succeed", engine.upgradeTower(tower.id))
        assertEquals(1, tower.level)
        assertTrue(tower.currentLevel.dmg > beforeDmg)

        val dmgAfterUpgrade = tower.currentLevel.dmg
        assertTrue("Tune should succeed", engine.tuneTower(tower.id))
        assertEquals(1, tower.tune)
        assertTrue(tower.currentLevel.dmg > dmgAfterUpgrade)

        // Start wave 1 and simulate 12 seconds
        assertTrue(engine.callNextWave() >= 0)
        repeat(400) { engine.update(0.03f) }
        assertTrue("Expected combat progress (kills or damage)", engine.kills > 0 || engine.enemies.isNotEmpty())

        val sold = engine.sellTower(tower.id)
        assertTrue("Sell value should be positive", sold > 0)
        assertEquals(0, engine.towers.size)
    }

    @Test
    fun activeSpellsAndCooldownWork() {
        val engine = StarwatchGameEngine(StarwatchCatalog.CAMPAIGN_LEVELS[0], Random(7))
        assertTrue(engine.castMeteor(480f, 300f))
        assertTrue(engine.meteorCd > 0f)
        assertTrue(engine.castFreeze(480f, 300f))
        assertTrue(engine.freezeCd > 0f)
    }

    @Test
    fun builtInDuplicateImportGuardBlocksStarwatchAndPetLink() {
        assertEquals(MiniGameCatalog.ID_STARWATCH, GamePackageManager.builtInGameIdFor("starwatch_td", "星界守望"))
        assertEquals(MiniGameCatalog.ID_STARWATCH, GamePackageManager.builtInGameIdFor("custom_starwatch_td", null))
        assertEquals(MiniGameCatalog.ID_STARWATCH, GamePackageManager.builtInGameIdFor("pkg_1234", "星界守望-100关图鉴版"))
        assertEquals(MiniGameCatalog.ID_PET_LINK, GamePackageManager.builtInGameIdFor("pet_link_25_native", "宠物连连看 2.5"))
        assertNull(GamePackageManager.builtInGameIdFor("space_shooter_native", "星际战机"))
        assertNull(GamePackageManager.builtInGameIdFor("neon_breakout", "霓虹打砖块"))
    }
}
