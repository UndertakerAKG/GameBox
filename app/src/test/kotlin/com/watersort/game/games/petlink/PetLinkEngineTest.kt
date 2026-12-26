package com.watersort.game.games.petlink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class PetLinkEngineTest {

    @Test
    fun `all 50 stages preserve classic 1 to 9 rules and scale extended chapters through 50`() {
        assertEquals(50, PetLinkEngine.TOTAL_LEVELS)
        assertEquals(30, PetLinkEngine.stageSpecFor(1).distinctPets)
        assertEquals(PetShiftMode.NONE, PetLinkEngine.stageSpecFor(1).shiftMode)
        assertEquals(2000, PetLinkEngine.stageSpecFor(1).timeLimitTenths)

        assertEquals(35, PetLinkEngine.stageSpecFor(2).distinctPets)
        assertEquals(PetShiftMode.NONE, PetLinkEngine.stageSpecFor(2).shiftMode)

        assertEquals(40, PetLinkEngine.stageSpecFor(3).distinctPets)
        assertEquals(PetShiftMode.SPLIT_VERTICAL, PetLinkEngine.stageSpecFor(3).shiftMode)
        assertEquals(PetShiftMode.SPLIT_HORIZONTAL, PetLinkEngine.stageSpecFor(4).shiftMode)
        assertEquals(PetShiftMode.SHIFT_LEFT, PetLinkEngine.stageSpecFor(5).shiftMode)
        assertEquals(PetShiftMode.SHIFT_DOWN, PetLinkEngine.stageSpecFor(6).shiftMode)
        assertEquals(PetShiftMode.SHIFT_UP, PetLinkEngine.stageSpecFor(7).shiftMode)
        assertEquals(PetShiftMode.SHIFT_RIGHT, PetLinkEngine.stageSpecFor(8).shiftMode)
        assertEquals(PetShiftMode.GATHER_CENTER, PetLinkEngine.stageSpecFor(9).shiftMode)

        // Extended stages 10..50 unlock all 42..45 original pets and tighten timer down to 110s
        assertEquals(42, PetLinkEngine.stageSpecFor(10).distinctPets)
        assertEquals(PetShiftMode.GATHER_VERTICAL, PetLinkEngine.stageSpecFor(10).shiftMode)
        assertEquals(45, PetLinkEngine.stageSpecFor(20).distinctPets)
        assertEquals(45, PetLinkEngine.stageSpecFor(50).distinctPets)
        assertEquals(1100, PetLinkEngine.stageSpecFor(50).timeLimitTenths)
        assertEquals(PetShiftMode.GATHER_CENTER, PetLinkEngine.stageSpecFor(50).shiftMode)
    }

    @Test
    fun `created board has 140 balanced tiles in pairs and at least one solvable match`() {
        for (lvl in 1..PetLinkEngine.TOTAL_LEVELS) {
            val board = PetLinkEngine.createBoard(lvl, Random(100 + lvl))
            assertEquals(10, board.rows)
            assertEquals(14, board.cols)
            assertEquals(140, board.cells.size)
            val counts = board.cells.groupingBy { it }.eachCount()
            assertTrue("Every pet must appear an even number of times", counts.values.all { it % 2 == 0 })
            assertEquals(PetLinkEngine.stageSpecFor(lvl).distinctPets, counts.keys.size)
            assertNotNull("Stage $lvl should have an immediate valid pair", PetLinkEngine.findHintPair(board))
        }
    }

    @Test
    fun `pathfinding supports straight, outer border, and rejects blocked 3-turn paths`() {
        // 4x4 board where (0,0) and (0,3) connect via top outer channel even with (0,1),(0,2) blocked
        val cells = MutableList(16) { 5 }
        cells[0] = 0
        cells[3] = 0
        val board = PetLinkBoard(4, 4, cells)
        val outerPath = PetLinkEngine.findPath(board, 0, 3)
        assertNotNull("Top-edge tiles should connect via outer border", outerPath)
        assertTrue(outerPath!!.size <= 4)

        // Inner surrounded tiles (1,1) and (2,2) cannot connect when fully enclosed
        val enclosed = MutableList(16) { 9 }
        enclosed[5] = 1
        enclosed[10] = 1
        val blockedBoard = PetLinkBoard(4, 4, enclosed)
        assertNull(PetLinkEngine.findPath(blockedBoard, 5, 10))
    }

    @Test
    fun `shift rules compact tiles accurately for all directional and gather modes`() {
        // Test SHIFT_LEFT on 2x4
        val leftSrc = PetLinkBoard(2, 4, listOf(-1, 3, -1, 7, 1, -1, 2, -1))
        val leftRes = PetLinkEngine.applyShift(leftSrc, PetShiftMode.SHIFT_LEFT)
        assertEquals(listOf(3, 7, -1, -1, 1, 2, -1, -1), leftRes.cells)

        // Test SHIFT_RIGHT on 2x4
        val rightRes = PetLinkEngine.applyShift(leftSrc, PetShiftMode.SHIFT_RIGHT)
        assertEquals(listOf(-1, -1, 3, 7, -1, -1, 1, 2), rightRes.cells)

        // Test SPLIT_VERTICAL on 4x2 (top half 0..1 UP, bottom half 2..3 DOWN)
        val svSrc = PetLinkBoard(4, 2, listOf(-1, 1, 2, -1, 3, -1, -1, 4))
        val svRes = PetLinkEngine.applyShift(svSrc, PetShiftMode.SPLIT_VERTICAL)
        assertEquals(listOf(2, 1, -1, -1, -1, -1, 3, 4), svRes.cells)

        // Test GATHER_CENTER on 4x4 (corners should pull inward toward center 4 cells)
        val gcCells = MutableList(16) { -1 }
        gcCells[0] = 1   // top-left corner
        gcCells[3] = 2   // top-right corner
        gcCells[12] = 3  // bottom-left corner
        gcCells[15] = 4  // bottom-right corner
        val gcRes = PetLinkEngine.applyShift(PetLinkBoard(4, 4, gcCells), PetShiftMode.GATHER_CENTER)
        assertEquals(1, gcRes.cells[5])  // (1,1)
        assertEquals(2, gcRes.cells[6])  // (1,2)
        assertEquals(3, gcRes.cells[9])  // (2,1)
        assertEquals(4, gcRes.cells[10]) // (2,2)

        // Test ALTERNATE_ROWS (row 0 -> left, row 1 -> right)
        val altRes = PetLinkEngine.applyShift(leftSrc, PetShiftMode.ALTERNATE_ROWS)
        assertEquals(listOf(3, 7, -1, -1, -1, -1, 1, 2), altRes.cells)

        // Test SPLIT_OUTWARD (center 4 push to 4 corners)
        val soCells = MutableList(16) { -1 }
        soCells[5] = 1; soCells[6] = 2; soCells[9] = 3; soCells[10] = 4
        val soRes = PetLinkEngine.applyShift(PetLinkBoard(4, 4, soCells), PetShiftMode.SPLIT_OUTWARD)
        assertEquals(1, soRes.cells[0])
        assertEquals(2, soRes.cells[3])
        assertEquals(3, soRes.cells[12])
        assertEquals(4, soRes.cells[15])
    }

    @Test
    fun `snapshot serialization round-trips level, score, time, lives, and board`() {
        val board = PetLinkEngine.createBoard(4, Random(42))
        val snap = PetLinkSnapshot(level = 4, score = 380, timeLeftTenths = 1425, lives = 7, board = board)
        val raw = PetLinkEngine.serializeSnapshot(snap)
        val parsed = PetLinkEngine.parseSnapshot(raw)
        assertNotNull(parsed)
        assertEquals(snap, parsed)
    }

    @Test
    fun `original 45 pet pngs and 3 swf sound assets are bundled in Android assets`() {
        val assetsRoot = File("src/main/assets/games/petlink").takeIf { it.exists() }
            ?: File("app/src/main/assets/games/petlink")
        assertTrue("Expected petlink assets dir to exist", assetsRoot.exists())
        for (i in 1..45) {
            val f = File(assetsRoot, "pets/pet_%02d.png".format(i))
            assertTrue("Missing ${f.name}", f.exists() && f.length() > 500)
        }
        assertTrue(File(assetsRoot, "sounds/click.wav").let { it.exists() && it.length() > 500 })
        assertTrue(File(assetsRoot, "sounds/match.mp3").let { it.exists() && it.length() > 500 })
        assertTrue(File(assetsRoot, "sounds/clear.mp3").let { it.exists() && it.length() > 2000 })
    }
}
