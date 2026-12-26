package com.watersort.game.engine

object WaterSortEngine {

    /**
     * Checks whether pouring from [source] into [target] is legal.
     */
    fun canPour(source: Bottle, target: Bottle): Boolean {
        if (source.isEmpty || target.isFull) return false
        if (source.isComplete) return false
        if (target.isEmpty) return true
        return source.topColor == target.topColor
    }

    /**
     * Returns how many contiguous liquid units will pour from [source] to [target].
     */
    fun pourAmount(source: Bottle, target: Bottle): Int {
        if (!canPour(source, target)) return 0
        // In mystery levels, only revealed contiguous top layers pour?
        // Actually in classic mystery water sort, pouring pours the revealed top color;
        // if an identical hidden layer is underneath, it stays hidden until uncovered or pours with it.
        // Keeping topRunCount bounded by visible layers feels fair and never surprises players!
        val visibleTopRun = visibleTopRunCount(source)
        return minOf(visibleTopRun, target.freeSpace)
    }

    fun visibleTopRunCount(bottle: Bottle): Int {
        val top = bottle.topColor ?: return 0
        var count = 0
        for (i in bottle.layers.lastIndex downTo bottle.revealedFromIndex) {
            if (bottle.layers[i] == top) count++ else break
        }
        return count.coerceAtLeast(1)
    }

    /**
     * Applies a pour from [fromIndex] to [toIndex], returning the updated bottles and the number of poured layers.
     */
    fun applyPour(bottles: List<Bottle>, fromIndex: Int, toIndex: Int): Pair<List<Bottle>, Int>? {
        if (fromIndex == toIndex) return null
        if (fromIndex !in bottles.indices || toIndex !in bottles.indices) return null
        val source = bottles[fromIndex]
        val target = bottles[toIndex]
        val amount = pourAmount(source, target)
        if (amount <= 0) return null

        val color = source.topColor ?: return null
        val newSourceLayers = source.layers.dropLast(amount)
        val newTargetLayers = target.layers + List(amount) { color }

        val updatedSource = source.copy(
            layers = newSourceLayers,
            revealedFromIndex = source.revealedFromIndex.coerceAtMost(newSourceLayers.size)
        ).withTopRevealed()

        val updatedTarget = target.copy(
            layers = newTargetLayers
        )

        val next = bottles.toMutableList()
        next[fromIndex] = updatedSource
        next[toIndex] = updatedTarget
        return next to amount
    }

    fun isSolved(bottles: List<Bottle>): Boolean {
        return bottles.all { it.isEmpty || it.isComplete }
    }

    /**
     * Checks if there is at least one meaningful legal move left.
     * Excludes completely pointless moves like pouring a pure-color bottle into an empty bottle.
     */
    fun hasAnyUsefulMove(bottles: List<Bottle>): Boolean {
        if (isSolved(bottles)) return false
        for (i in bottles.indices) {
            val src = bottles[i]
            if (src.isEmpty || src.isComplete) continue
            for (j in bottles.indices) {
                if (i == j) continue
                val dst = bottles[j]
                if (!canPour(src, dst)) continue
                // Pouring an all-one-color bottle into an empty bottle is a no-op
                if (dst.isEmpty && src.isMonochrome) continue
                return true
            }
        }
        return false
    }

    /**
     * Computes 1 to 3 stars based on player's move count relative to par moves.
     */
    fun calculateStars(moves: Int, parMoves: Int, extraBottlesUsed: Int): Int {
        if (extraBottlesUsed > 0) {
            return if (moves <= parMoves + 8) 2 else 1
        }
        return when {
            moves <= parMoves + 4 -> 3
            moves <= parMoves + 12 -> 2
            else -> 1
        }
    }
}
