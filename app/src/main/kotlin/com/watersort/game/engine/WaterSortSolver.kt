package com.watersort.game.engine

import java.util.PriorityQueue

/**
 * Fast canonical-state Best-First / A* solver for Water Sort.
 * Used both for verifying generated levels are 100% solvable and for the in-game Hint system.
 */
object WaterSortSolver {

    data class SolveResult(
        val solvable: Boolean,
        val moves: List<Move> = emptyList()
    )

    private class SearchNode(
        val state: Array<IntArray>,
        val parent: SearchNode?,
        val move: Move?,
        val depth: Int,
        val priority: Int
    ) : Comparable<SearchNode> {
        override fun compareTo(other: SearchNode): Int = this.priority.compareTo(other.priority)
    }

    fun solve(
        bottles: List<Bottle>,
        maxExpandedNodes: Int = 12_000
    ): SolveResult {
        if (WaterSortEngine.isSolved(bottles)) {
            return SolveResult(solvable = true, moves = emptyList())
        }

        val capacity = bottles.firstOrNull()?.capacity ?: BOTTLE_CAPACITY
        val initialState = Array(bottles.size) { idx ->
            val b = bottles[idx]
            IntArray(b.layers.size) { layerIdx -> b.layers[layerIdx].id }
        }

        val visited = HashSet<String>(4096)
        val queue = PriorityQueue<SearchNode>()

        val startKey = canonicalKey(initialState)
        visited.add(startKey)
        queue.add(
            SearchNode(
                state = initialState,
                parent = null,
                move = null,
                depth = 0,
                priority = heuristic(initialState, capacity)
            )
        )

        var expanded = 0
        while (queue.isNotEmpty() && expanded < maxExpandedNodes) {
            val current = queue.poll() ?: break
            expanded++

            if (isGoal(current.state, capacity)) {
                return SolveResult(solvable = true, moves = reconstructPath(current))
            }

            val n = current.state.size
            var usedEmptyTarget = false

            for (from in 0 until n) {
                val src = current.state[from]
                if (src.isEmpty()) continue
                if (isComplete(src, capacity)) continue

                val srcTop = src[src.lastIndex]
                val srcMono = isMonochrome(src)
                var srcRun = 1
                var k = src.lastIndex - 1
                while (k >= 0 && src[k] == srcTop) {
                    srcRun++
                    k--
                }

                for (to in 0 until n) {
                    if (from == to) continue
                    val dst = current.state[to]
                    if (dst.size >= capacity) continue

                    if (dst.isEmpty()) {
                        // Never pour a monochrome bottle into an empty bottle (pure symmetry no-op)
                        if (srcMono) continue
                        // Only need to consider pouring into one empty bottle per source
                        if (usedEmptyTarget) continue
                    } else {
                        if (dst[dst.lastIndex] != srcTop) continue
                    }

                    val amount = minOf(srcRun, capacity - dst.size)
                    // Avoid splitting a same-color run when target has less space than run unless it completes target
                    val dstWillComplete = dst.size + amount == capacity && isMonochrome(dst)
                    if (amount < srcRun && !dstWillComplete && dst.isNotEmpty()) {
                        // Still allow if it's necessary, just lower priority via heuristic
                    }

                    val nextState = applyMoveRaw(current.state, from, to, amount)
                    val key = canonicalKey(nextState)
                    if (visited.add(key)) {
                        if (dst.isEmpty()) usedEmptyTarget = true
                        val nextDepth = current.depth + 1
                        val h = heuristic(nextState, capacity)
                        // Greedy-weighted A* (weight = 2) finds short solutions extremely quickly
                        val priority = nextDepth + h * 2
                        queue.add(
                            SearchNode(
                                state = nextState,
                                parent = current,
                                move = Move(from, to),
                                depth = nextDepth,
                                priority = priority
                            )
                        )
                    }
                }
            }
        }

        return SolveResult(solvable = false)
    }

    fun findNextHint(bottles: List<Bottle>): Move? {
        val result = solve(bottles, maxExpandedNodes = 25_000)
        return if (result.solvable) result.moves.firstOrNull() else null
    }

    private fun applyMoveRaw(
        state: Array<IntArray>,
        from: Int,
        to: Int,
        amount: Int
    ): Array<IntArray> {
        val next = state.clone()
        val src = state[from]
        val dst = state[to]
        val color = src[src.lastIndex]

        val newSrc = IntArray(src.size - amount) { src[it] }
        val newDst = IntArray(dst.size + amount) { i ->
            if (i < dst.size) dst[i] else color
        }
        next[from] = newSrc
        next[to] = newDst
        return next
    }

    private fun isComplete(bottle: IntArray, capacity: Int): Boolean {
        if (bottle.size != capacity) return false
        return isMonochrome(bottle)
    }

    private fun isMonochrome(bottle: IntArray): Boolean {
        if (bottle.isEmpty()) return true
        val first = bottle[0]
        for (i in 1 until bottle.size) {
            if (bottle[i] != first) return false
        }
        return true
    }

    private fun isGoal(state: Array<IntArray>, capacity: Int): Boolean {
        for (b in state) {
            if (b.isNotEmpty() && !isComplete(b, capacity)) return false
        }
        return true
    }

    /**
     * Heuristic estimates minimum remaining pours:
     * Counts color transitions inside bottles + number of fragmented color groups across bottles.
     */
    private fun heuristic(state: Array<IntArray>, capacity: Int): Int {
        var transitions = 0
        var incompleteColorsMask = 0
        var distinctBottomColorsMask = 0
        var completeCount = 0

        for (b in state) {
            if (b.isEmpty()) continue
            if (isComplete(b, capacity)) {
                completeCount++
                continue
            }
            val bottom = b[0]
            if ((distinctBottomColorsMask and (1 shl bottom)) != 0) {
                // Two non-complete bottles share the same bottom color -> at least one extra merge needed
                transitions++
            }
            distinctBottomColorsMask = distinctBottomColorsMask or (1 shl bottom)

            for (i in 1 until b.size) {
                if (b[i] != b[i - 1]) {
                    transitions++
                    incompleteColorsMask = incompleteColorsMask or (1 shl b[i])
                }
            }
        }
        return transitions * 2 - completeCount
    }

    /**
     * Canonical state string: sorts individual bottle encodings so order of bottles doesn't matter.
     */
    private fun canonicalKey(state: Array<IntArray>): String {
        val encoded = Array(state.size) { idx ->
            val b = state[idx]
            if (b.isEmpty()) "" else buildString(b.size) {
                for (c in b) append(('A'.code + c).toChar())
            }
        }
        encoded.sort()
        return encoded.joinToString("|")
    }

    private fun reconstructPath(goalNode: SearchNode): List<Move> {
        val result = ArrayList<Move>()
        var node: SearchNode? = goalNode
        while (node?.move != null) {
            result.add(node.move)
            node = node.parent
        }
        result.reverse()
        return result
    }
}
