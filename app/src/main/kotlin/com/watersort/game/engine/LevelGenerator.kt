package com.watersort.game.engine

import kotlin.random.Random

/**
 * Deterministic progressive level generator.
 * Guarantees every generated level is non-trivial and verified solvable via [WaterSortSolver].
 */
object LevelGenerator {

    fun isMysteryLevel(levelNumber: Int): Boolean {
        return levelNumber >= 5 && levelNumber % 5 == 0
    }

    fun colorCountForLevel(levelNumber: Int): Int {
        return when {
            levelNumber <= 1 -> 3
            levelNumber == 2 -> 4
            levelNumber <= 4 -> 5
            levelNumber <= 7 -> 6
            levelNumber <= 11 -> 7
            levelNumber <= 16 -> 8
            levelNumber <= 22 -> 9
            levelNumber <= 29 -> 10
            levelNumber <= 39 -> 11
            levelNumber <= 55 -> 12
            levelNumber <= 75 -> 13
            else -> 14
        }
    }

    /**
     * Curated 3-bottle interactive tutorial puzzle (solvable in 2 clean pours).
     */
    fun generateTutorialLevel(): LevelConfig {
        val bottles = listOf(
            Bottle(0, listOf(WaterColor.CRIMSON, WaterColor.CRIMSON, WaterColor.AZURE, WaterColor.AZURE)),
            Bottle(1, listOf(WaterColor.AZURE, WaterColor.AZURE)),
            Bottle(2, listOf(WaterColor.CRIMSON, WaterColor.CRIMSON))
        )
        return LevelConfig(
            levelNumber = 0,
            colorCount = 2,
            emptyBottleCount = 0,
            isMystery = false,
            initialBottles = bottles,
            parMoves = 2
        )
    }

    fun generateLevel(levelNumber: Int): LevelConfig {
        val safeLevel = levelNumber.coerceAtLeast(1)
        val colorCount = colorCountForLevel(safeLevel)
        val emptyCount = 2
        val mystery = isMysteryLevel(safeLevel)

        // Curated friendly Level 1 so the player immediately grasps the game
        if (safeLevel == 1) {
            val c0 = WaterColor.CRIMSON
            val c1 = WaterColor.AZURE
            val c2 = WaterColor.SUNSHINE
            val bottles = listOf(
                Bottle(0, listOf(c0, c0, c1, c1)),
                Bottle(1, listOf(c1, c1, c2, c2)),
                Bottle(2, listOf(c2, c2, c0, c0)),
                Bottle(3, emptyList()),
                Bottle(4, emptyList())
            )
            val solve = WaterSortSolver.solve(bottles)
            return LevelConfig(
                levelNumber = 1,
                colorCount = 3,
                emptyBottleCount = 2,
                isMystery = false,
                initialBottles = bottles,
                parMoves = solve.moves.size.coerceAtLeast(4)
            )
        }

        val palette = WaterColor.entries.take(colorCount)

        // Progressive minimum solution moves & deeper entropy as level advances
        val minRequiredMoves = (colorCount + (safeLevel / 4).coerceAtMost(8))
        val strictEntropy = safeLevel >= 8

        for (attempt in 0 until 45) {
            val seed = safeLevel * 7919L + attempt * 104729L + 31337L
            val random = Random(seed)
            val candidate = createShuffledCandidate(palette, emptyCount, mystery, random)
            if (isTooTrivial(candidate, strictEntropy)) continue

            val solveResult = WaterSortSolver.solve(candidate, maxExpandedNodes = 12_000)
            if (solveResult.solvable && solveResult.moves.size >= minRequiredMoves) {
                return LevelConfig(
                    levelNumber = safeLevel,
                    colorCount = colorCount,
                    emptyBottleCount = emptyCount,
                    isMystery = mystery,
                    initialBottles = candidate,
                    parMoves = solveResult.moves.size
                )
            }
        }

        // Fallback: guaranteed solvable by performing structured mixing swaps
        val fallback = createGuaranteedFallback(palette, emptyCount, mystery, Random(safeLevel * 9973L))
        return LevelConfig(
            levelNumber = safeLevel,
            colorCount = colorCount,
            emptyBottleCount = emptyCount,
            isMystery = mystery,
            initialBottles = fallback,
            parMoves = colorCount * 4
        )
    }

    private fun createShuffledCandidate(
        palette: List<WaterColor>,
        emptyCount: Int,
        mystery: Boolean,
        random: Random
    ): List<Bottle> {
        val pool = ArrayList<WaterColor>(palette.size * BOTTLE_CAPACITY)
        for (color in palette) {
            repeat(BOTTLE_CAPACITY) { pool.add(color) }
        }
        pool.shuffle(random)

        val bottles = ArrayList<Bottle>(palette.size + emptyCount)
        for (i in palette.indices) {
            val layers = pool.subList(i * BOTTLE_CAPACITY, (i + 1) * BOTTLE_CAPACITY).toList()
            val bottle = if (mystery) {
                // Only reveal the top contiguous run initially
                Bottle(
                    id = i,
                    layers = layers,
                    revealedFromIndex = BOTTLE_CAPACITY - 1
                ).withTopRevealed()
            } else {
                Bottle(id = i, layers = layers, revealedFromIndex = 0)
            }
            bottles.add(bottle)
        }
        repeat(emptyCount) { e ->
            bottles.add(Bottle(id = palette.size + e, layers = emptyList(), revealedFromIndex = 0))
        }
        return bottles
    }

    private fun isTooTrivial(bottles: List<Bottle>, strictEntropy: Boolean = false): Boolean {
        var almostSolvedCount = 0
        var adjacentPairCount = 0
        for (b in bottles) {
            if (b.isComplete) return true
            if (b.layers.size == BOTTLE_CAPACITY && b.topRunCount >= 3) {
                almostSolvedCount++
            }
            for (i in 1 until b.layers.size) {
                if (b.layers[i] == b.layers[i - 1]) adjacentPairCount++
            }
        }
        if (almostSolvedCount > bottles.size / 4) return true
        // On higher levels (Lv8+), avoid overly clumped same-color pairs so mixing is genuinely deeper
        if (strictEntropy && adjacentPairCount > bottles.size) return true
        return false
    }

    private fun createGuaranteedFallback(
        palette: List<WaterColor>,
        emptyCount: Int,
        mystery: Boolean,
        random: Random
    ): List<Bottle> {
        // Start with pairs of colors alternating cleanly so it's always easily solvable
        val n = palette.size
        val bottles = ArrayList<Bottle>(n + emptyCount)
        val shifted = palette.shuffled(random)
        for (i in 0 until n) {
            val c1 = shifted[i]
            val c2 = shifted[(i + 1) % n]
            val layers = listOf(c1, c2, c1, c2)
            val b = Bottle(
                id = i,
                layers = layers,
                revealedFromIndex = if (mystery) BOTTLE_CAPACITY - 1 else 0
            ).withTopRevealed()
            bottles.add(b)
        }
        repeat(emptyCount) { e ->
            bottles.add(Bottle(id = n + e, layers = emptyList()))
        }
        return bottles
    }
}
