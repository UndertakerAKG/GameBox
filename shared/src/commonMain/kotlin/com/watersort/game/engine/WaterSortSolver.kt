package com.watersort.game.engine

/**
 * Pure-Kotlin multiplatform A* / Best-First solver for Water Sort (zero java.util dependencies).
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

    private class MinHeap<T : Comparable<T>> {
        private val data = ArrayList<T>()
        fun isNotEmpty(): Boolean = data.isNotEmpty()
        fun add(item: T) {
            data.add(item)
            var idx = data.lastIndex
            while (idx > 0) {
                val parent = (idx - 1) ushr 1
                if (data[idx] < data[parent]) {
                    val tmp = data[idx]; data[idx] = data[parent]; data[parent] = tmp
                    idx = parent
                } else break
            }
        }
        fun poll(): T? {
            if (data.isEmpty()) return null
            val top = data[0]
            val last = data.removeAt(data.lastIndex)
            if (data.isNotEmpty()) {
                data[0] = last
                var idx = 0
                val n = data.size
                while (true) {
                    val left = (idx shl 1) + 1
                    val right = left + 1
                    var smallest = idx
                    if (left < n && data[left] < data[smallest]) smallest = left
                    if (right < n && data[right] < data[smallest]) smallest = right
                    if (smallest != idx) {
                        val tmp = data[idx]; data[idx] = data[smallest]; data[smallest] = tmp
                        idx = smallest
                    } else break
                }
            }
            return top
        }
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
        val queue = MinHeap<SearchNode>()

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
                        if (srcMono) continue
                        if (usedEmptyTarget) continue
                    } else {
                        if (dst[dst.lastIndex] != srcTop) continue
                    }

                    val amount = minOf(srcRun, capacity - dst.size)
                    val nextState = applyMoveRaw(current.state, from, to, amount)
                    val key = canonicalKey(nextState)
                    if (visited.add(key)) {
                        if (dst.isEmpty()) usedEmptyTarget = true
                        val nextDepth = current.depth + 1
                        val h = heuristic(nextState, capacity)
                        queue.add(
                            SearchNode(
                                state = nextState,
                                parent = current,
                                move = Move(from, to),
                                depth = nextDepth,
                                priority = nextDepth + h * 2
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

    private fun applyMoveRaw(state: Array<IntArray>, from: Int, to: Int, amount: Int): Array<IntArray> {
        val next = state.copyOf()
        val src = state[from]
        val dst = state[to]
        val color = src[src.lastIndex]
        next[from] = IntArray(src.size - amount) { src[it] }
        next[to] = IntArray(dst.size + amount) { i -> if (i < dst.size) dst[i] else color }
        return next
    }

    private fun isComplete(bottle: IntArray, capacity: Int): Boolean =
        bottle.size == capacity && isMonochrome(bottle)

    private fun isMonochrome(bottle: IntArray): Boolean {
        if (bottle.isEmpty()) return true
        val first = bottle[0]
        for (i in 1 until bottle.size) if (bottle[i] != first) return false
        return true
    }

    private fun isGoal(state: Array<IntArray>, capacity: Int): Boolean {
        for (b in state) if (b.isNotEmpty() && !isComplete(b, capacity)) return false
        return true
    }

    private fun heuristic(state: Array<IntArray>, capacity: Int): Int {
        var transitions = 0
        var distinctBottomColorsMask = 0
        var completeCount = 0
        for (b in state) {
            if (b.isEmpty()) continue
            if (isComplete(b, capacity)) {
                completeCount++
                continue
            }
            val bottom = b[0]
            if ((distinctBottomColorsMask and (1 shl bottom)) != 0) transitions++
            distinctBottomColorsMask = distinctBottomColorsMask or (1 shl bottom)
            for (i in 1 until b.size) if (b[i] != b[i - 1]) transitions++
        }
        return transitions * 2 - completeCount
    }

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
