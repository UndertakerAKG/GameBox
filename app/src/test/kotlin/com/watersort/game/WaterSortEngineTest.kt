package com.watersort.game

import com.watersort.game.engine.Bottle
import com.watersort.game.engine.LevelGenerator
import com.watersort.game.engine.WaterColor
import com.watersort.game.engine.WaterSortEngine
import com.watersort.game.engine.WaterSortSolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaterSortEngineTest {

    @Test
    fun pour_into_empty_bottle_moves_entire_top_run() {
        val bottles = listOf(
            Bottle(0, listOf(WaterColor.CRIMSON, WaterColor.AZURE, WaterColor.AZURE)),
            Bottle(1, emptyList())
        )
        val result = WaterSortEngine.applyPour(bottles, 0, 1)
        assertNotNull(result)
        val (next, amount) = result!!
        assertEquals(2, amount)
        assertEquals(listOf(WaterColor.CRIMSON), next[0].layers)
        assertEquals(listOf(WaterColor.AZURE, WaterColor.AZURE), next[1].layers)
    }

    @Test
    fun pour_rejects_mismatched_top_color() {
        val bottles = listOf(
            Bottle(0, listOf(WaterColor.CRIMSON, WaterColor.AZURE)),
            Bottle(1, listOf(WaterColor.EMERALD))
        )
        assertFalse(WaterSortEngine.canPour(bottles[0], bottles[1]))
        assertNull(WaterSortEngine.applyPour(bottles, 0, 1))
    }

    @Test
    fun pour_caps_by_target_free_space() {
        val bottles = listOf(
            Bottle(0, listOf(WaterColor.AZURE, WaterColor.AZURE, WaterColor.AZURE)),
            Bottle(1, listOf(WaterColor.CRIMSON, WaterColor.CRIMSON, WaterColor.AZURE))
        )
        val (next, amount) = WaterSortEngine.applyPour(bottles, 0, 1)!!
        assertEquals(1, amount)
        assertEquals(2, next[0].layers.size)
        assertEquals(4, next[1].layers.size)
    }

    @Test
    fun mystery_bottle_reveals_uncovered_top_run() {
        val b0 = Bottle(
            id = 0,
            layers = listOf(WaterColor.CRIMSON, WaterColor.EMERALD, WaterColor.EMERALD, WaterColor.AZURE),
            revealedFromIndex = 3
        )
        val b1 = Bottle(id = 1, layers = emptyList())
        val (next, amount) = WaterSortEngine.applyPour(listOf(b0, b1), 0, 1)!!
        assertEquals(1, amount)
        // Indices 1 and 2 are both EMERALD, so both should now be revealed!
        assertEquals(1, next[0].revealedFromIndex)
        assertTrue(next[0].isLayerHidden(0))
        assertFalse(next[0].isLayerHidden(1))
        assertFalse(next[0].isLayerHidden(2))
    }

    @Test
    fun completed_bottle_cannot_pour_out() {
        val complete = Bottle(
            0,
            listOf(WaterColor.CRIMSON, WaterColor.CRIMSON, WaterColor.CRIMSON, WaterColor.CRIMSON)
        )
        val empty = Bottle(1, emptyList())
        assertTrue(complete.isComplete)
        assertFalse(WaterSortEngine.canPour(complete, empty))
    }

    @Test
    fun tutorial_level_solves_in_exact_two_guided_pours() {
        val tutorial = LevelGenerator.generateTutorialLevel()
        assertEquals(3, tutorial.initialBottles.size)
        assertFalse(WaterSortEngine.isSolved(tutorial.initialBottles))

        val (afterStep1, amt1) = WaterSortEngine.applyPour(tutorial.initialBottles, 0, 1)!!
        assertEquals(2, amt1)
        assertTrue("Bottle 1 should be complete after pouring blue", afterStep1[1].isComplete)

        val (afterStep2, amt2) = WaterSortEngine.applyPour(afterStep1, 0, 2)!!
        assertEquals(2, amt2)
        assertTrue("Bottle 2 should be complete after pouring red", afterStep2[2].isComplete)
        assertTrue("Tutorial should be completely solved in 2 pours", WaterSortEngine.isSolved(afterStep2))
    }

    @Test
    fun solver_solves_generated_levels_1_to_25() {
        for (lvl in 1..25) {
            val config = LevelGenerator.generateLevel(lvl)
            assertEquals(lvl, config.levelNumber)
            assertFalse("Level $lvl should not start already solved", WaterSortEngine.isSolved(config.initialBottles))
            val solveResult = WaterSortSolver.solve(config.initialBottles, maxExpandedNodes = 20_000)
            assertTrue("Level $lvl must be solvable!", solveResult.solvable)

            // Verify replaying every move returned by solver actually reaches solved state!
            var sim = config.initialBottles.map { it.copy(revealedFromIndex = 0) }
            for (m in solveResult.moves) {
                val res = WaterSortEngine.applyPour(sim, m.fromIndex, m.toIndex)
                assertNotNull("Move $m on level $lvl should be legal", res)
                sim = res!!.first
            }
            assertTrue("Level $lvl should be solved after replaying solver moves", WaterSortEngine.isSolved(sim))
        }
    }
}
