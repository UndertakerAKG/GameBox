package com.watersort.game

import com.watersort.game.games.game2048.Dir2048
import com.watersort.game.games.game2048.Engine2048
import com.watersort.game.games.gomoku.GomokuEngine
import com.watersort.game.games.klotski.KlotskiEngine
import com.watersort.game.games.linklink.LinkLinkEngine
import com.watersort.game.games.match3.Match3Engine
import com.watersort.game.games.memory.MemoryEngine
import com.watersort.game.games.minesweeper.MinesweeperEngine
import com.watersort.game.games.snake.SnakeDir
import com.watersort.game.games.snake.SnakeEngine
import com.watersort.game.games.sudoku.SudokuDifficulty
import com.watersort.game.games.sudoku.SudokuEngine
import com.watersort.game.games.tetris.TetrisEngine
import com.watersort.game.games.watermelon.WatermelonPhysicsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AllMiniGamesEngineTest {

    @Test
    fun game2048_tutorial_merges_to_8() {
        val b0 = Engine2048.createTutorialBoard()
        val r1 = Engine2048.move(b0, Dir2048.RIGHT)
        assertTrue(r1.moved && r1.merged)
        assertEquals(4, r1.gainedScore)
        val r2 = Engine2048.move(r1.board, Dir2048.DOWN)
        assertTrue(r2.moved && r2.merged)
        assertEquals(8, Engine2048.maxTile(r2.board))
    }

    @Test
    fun sudoku_generates_valid_solvable_board_and_tutorial() {
        val puzzle = SudokuEngine.generate(SudokuDifficulty.EASY, Random(123))
        assertTrue(SudokuEngine.isSolved(puzzle.solution))
        assertFalse(SudokuEngine.isSolved(puzzle.initial))

        val tut = SudokuEngine.generateTutorialPuzzle()
        assertEquals(3, tut.initial.count { it == 0 })
        assertTrue(SudokuEngine.isSolved(tut.solution))
    }

    @Test
    fun minesweeper_first_click_is_safe_and_tutorial_wins() {
        val empty = MinesweeperEngine.createEmpty(9, 9, 10)
        val afterFirst = MinesweeperEngine.reveal(empty, 40, Random(99))
        assertFalse(afterFirst.isLost)
        assertTrue(afterFirst.cells[40].isRevealed)

        val tut = MinesweeperEngine.createTutorialBoard()
        val flagged = MinesweeperEngine.toggleFlag(tut, 24)
        val won = MinesweeperEngine.reveal(flagged, 0)
        assertTrue(won.isWon)
    }

    @Test
    fun klotski_tutorial_solves_in_two_moves() {
        val p0 = KlotskiEngine.tutorialStage.pieces
        assertFalse(KlotskiEngine.isWon(p0))
        val p1 = KlotskiEngine.move(p0, pieceId = 1, dc = 1, dr = 0)
        assertNotNull(p1)
        val p2 = KlotskiEngine.move(p1!!, pieceId = 0, dc = 0, dr = 1)
        assertNotNull(p2)
        assertTrue(KlotskiEngine.isWon(p2!!))
    }

    @Test
    fun watermelon_physics_merges_two_grapes_into_cherry() {
        val eng = WatermelonPhysicsEngine()
        eng.reset(tutorial = true)
        assertEquals(1, eng.bodies.size)
        eng.dropFruit(xNorm = 0.5f, tier = 0)
        repeat(120) { eng.step(1f / 60f) }
        assertTrue("Expected grapes to merge into cherry", eng.mergesCount >= 1)
        assertTrue(eng.bodies.any { it.tier == 1 })
        assertTrue(eng.score > 0)
    }

    @Test
    fun tetris_tutorial_clears_line_on_hard_drop() {
        var st = TetrisEngine.createTutorialState()
        repeat(3) { st = TetrisEngine.move(st, 1, 0)!! }
        val (afterDrop, cleared) = TetrisEngine.hardDrop(st, Random(7))
        assertEquals(1, cleared)
        assertEquals(1, afterDrop.lines)
    }

    @Test
    fun linklink_finds_two_turn_path_and_clears_tutorial() {
        val tut = LinkLinkEngine.createTutorialBoard()
        val path1 = LinkLinkEngine.findPath(tut, 0, 6)
        assertNotNull("Strawberries should connect within 2 turns", path1)
        val path2 = LinkLinkEngine.findPath(tut, 9, 10)
        assertNotNull("Adjacent lemons should connect directly", path2)
    }

    @Test
    fun gomoku_detects_five_in_a_row_and_ai_blocks_open_four() {
        val tut = GomokuEngine.createTutorialBoard().toMutableList()
        val aiMove = GomokuEngine.chooseAiMove(tut, GomokuEngine.WHITE)
        // AI must block either end of the 4-in-a-row at (7,4) or (7,9)!
        assertTrue(
            "AI should block immediate open-4 threat (got $aiMove)",
            aiMove == 7 * GomokuEngine.SIZE + 4 || aiMove == 7 * GomokuEngine.SIZE + 9
        )

        tut[7 * GomokuEngine.SIZE + 9] = GomokuEngine.BLACK
        val winLine = GomokuEngine.findWinningLine(tut, 7 * GomokuEngine.SIZE + 9)
        assertEquals(5, winLine.size)
    }

    @Test
    fun snake_eats_food_and_grows() {
        var st = SnakeEngine.createNew(tutorial = true, Random(1))
        var ateAny = false
        repeat(5) {
            val (next, ate) = SnakeEngine.step(st, SnakeDir.RIGHT, wrapWalls = false, Random(1))
            st = next
            if (ate) ateAny = true
        }
        assertTrue(ateAny)
        assertEquals(4, st.body.size)
    }

    @Test
    fun memory_deck_has_exact_pairs() {
        val deck = MemoryEngine.createDeck(4, 4, Random(11))
        assertEquals(16, deck.size)
        val counts = deck.groupingBy { it.emoji }.eachCount()
        assertTrue(counts.values.all { it == 2 })
    }

    @Test
    fun match3_tutorial_swap_scores_and_refills() {
        val board = Match3Engine.createTutorialBoard()
        val res = Match3Engine.trySwap(board, 3 * Match3Engine.SIZE + 2, 3 * Match3Engine.SIZE + 3, random = Random(5))
        assertTrue(res.valid)
        assertTrue(res.gainedScore >= 75)
        assertEquals(Match3Engine.SIZE * Match3Engine.SIZE, res.board.size)

        // Verify collapseStep reports non-empty fall distances for animated gravity drops
        val swapped = board.toMutableList()
        val tmp = swapped[3 * 7 + 2]; swapped[3 * 7 + 2] = swapped[3 * 7 + 3]; swapped[3 * 7 + 3] = tmp
        val matches = Match3Engine.findMatches(swapped, 7)
        assertTrue(matches.size >= 3)
        val step = Match3Engine.collapseStep(swapped, matches, 7, 6, Random(5))
        assertTrue("Falling gems must report fall row distances", step.fallRowsByIndex.isNotEmpty())
        assertTrue(step.fallRowsByIndex.values.all { it >= 1f })
    }

    @Test
    fun progressive_difficulty_scales_for_linklink_match3_and_klotski() {
        // Link-Link scales grid size, icon types, gravity, and countdown timer
        val ll1 = LinkLinkEngine.stageSpecFor(1)
        val ll6 = LinkLinkEngine.stageSpecFor(6)
        val ll14 = LinkLinkEngine.stageSpecFor(14)
        val ll20 = LinkLinkEngine.stageSpecFor(20)
        assertFalse(ll1.gravityDrop)
        assertTrue(ll6.gravityDrop)
        assertTrue(ll14.timeLimitSec > 0)
        assertTrue(ll20.rows * ll20.cols > ll1.rows * ll1.cols)
        assertTrue(ll20.distinctTypes > ll1.distinctTypes)

        // Link-Link gravity shifts remaining tiles cleanly to bottom of column
        val gBoard = com.watersort.game.games.linklink.LinkBoard(3, 1, listOf(5, -1, -1))
        val dropped = LinkLinkEngine.applyGravityDown(gBoard)
        assertEquals(listOf(-1, -1, 5), dropped.cells)

        // Match-3 scales 7x7 5-gem -> 8x8 7-gem + stone blockers!
        val m1 = Match3Engine.stageSpecFor(1)
        val m8 = Match3Engine.stageSpecFor(8)
        val m16 = Match3Engine.stageSpecFor(16)
        assertEquals(7, m1.size)
        assertEquals(5, m1.gemTypes)
        assertTrue(m1.stonePositions.isEmpty())
        assertEquals(8, m8.size)
        assertTrue(m8.stonePositions.isNotEmpty())
        assertEquals(7, m16.gemTypes)
        assertTrue(m16.targetScore > m8.targetScore)
        val b16 = Match3Engine.createBoard(m16.size, m16.gemTypes, m16.stonePositions, Random(3))
        assertEquals(64, b16.size)
        for (st in m16.stonePositions) assertEquals(Match3Engine.STONE, b16[st])

        // Klotski has 8 valid non-overlapping progressive stages
        assertEquals(8, KlotskiEngine.classicStages.size)
        for (stage in KlotskiEngine.classicStages) {
            val grid = Array(KlotskiEngine.ROWS) { BooleanArray(KlotskiEngine.COLS) }
            for (p in stage.pieces) {
                for (r in p.row until p.row + p.h) {
                    for (c in p.col until p.col + p.w) {
                        assertTrue("Piece ${p.name} in ${stage.title} out of bounds", r in 0 until 5 && c in 0 until 4)
                        assertFalse("Overlap in ${stage.title} at ($r,$c)", grid[r][c])
                        grid[r][c] = true
                    }
                }
            }
        }
    }

    @Test
    fun watermelon_tilt_gravity_and_shake_rearrange_work_safely() {
        val eng = WatermelonPhysicsEngine()
        eng.reset(tutorial = false)
        eng.restore(
            savedScore = 50,
            savedBodies = listOf(
                Triple(0, 0.25f, 1.20f),
                Triple(1, 0.50f, 1.15f),
                Triple(2, 0.75f, 1.10f),
                Triple(3, 0.45f, 0.90f)
            )
        )
        val initialXSum = eng.bodies.sumOf { it.x.toDouble() }
        // Tilt right should pull fruits rightward
        eng.setTiltGravity(tiltXNorm = 0.85f, tiltYNorm = 1.0f)
        repeat(25) { eng.step(0.016f) }
        val tiltedXSum = eng.bodies.sumOf { it.x.toDouble() }
        assertTrue("Expected rightward tilt gravity to shift fruits right", tiltedXSum > initialXSum + 0.05)

        // Shake rearrange keeps fruit count intact, imparts upward velocity, stays within bounds & enables grace timer
        val countBefore = eng.bodies.size
        assertTrue(eng.rearrangeByShake(Random(42)))
        assertEquals(countBefore, eng.bodies.size)
        assertTrue(eng.shakeGraceTimer >= 2.0f)
        assertTrue(eng.jarShakeTimer > 0f)
        for (b in eng.bodies) {
            val r = com.watersort.game.games.watermelon.WATERMELON_TIERS[b.tier].radiusNorm
            assertTrue("Fruit x out of bounds: ${b.x}", b.x >= r - 0.005f && b.x <= WatermelonPhysicsEngine.WORLD_W - r + 0.005f)
            assertTrue("Fruit y out of bounds: ${b.y}", b.y >= WatermelonPhysicsEngine.DANGER_Y && b.y <= WatermelonPhysicsEngine.WORLD_H - r + 0.005f)
            assertTrue("Expected upward bounce vy < 0, got ${b.vy}", b.vy < 0f)
        }
    }
}
