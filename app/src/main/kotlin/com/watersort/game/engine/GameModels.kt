package com.watersort.game.engine

import androidx.compose.ui.graphics.Color

const val BOTTLE_CAPACITY = 4
const val MAX_EXTRA_BOTTLES = 2

enum class WaterColor(
    val id: Int,
    val label: String,
    val mainColor: Color,
    val lightColor: Color,
    val darkColor: Color,
    val symbol: String
) {
    CRIMSON(0, "樱桃红", Color(0xFFFF3B5C), Color(0xFFFF7A91), Color(0xFFC41838), "●"),
    AZURE(1, "天空蓝", Color(0xFF2196F3), Color(0xFF6EC6FF), Color(0xFF0D62B3), "▲"),
    EMERALD(2, "翡翠绿", Color(0xFF2ECC71), Color(0xFF7BE8A8), Color(0xFF198F4B), "◆"),
    SUNSHINE(3, "柠檬黄", Color(0xFFFFC928), Color(0xFFFFE57F), Color(0xFFD19300), "★"),
    VIOLET(4, "葡萄紫", Color(0xFF9B51E0), Color(0xFFC896F5), Color(0xFF6B24B3), "♥"),
    TANGERINE(5, "蜜橘橙", Color(0xFFFF7A1A), Color(0xFFFFAD66), Color(0xFFC74E00), "✚"),
    AQUA(6, "薄荷青", Color(0xFF00D2D3), Color(0xFF72F2F2), Color(0xFF009091), "■"),
    SAKURA(7, "樱花粉", Color(0xFFFF6EB4), Color(0xFFFFACD6), Color(0xFFC9387E), "✿"),
    LIME(8, "青柠绿", Color(0xFFA3E635), Color(0xFFD2FA87), Color(0xFF6BA60B), "✦"),
    ROYAL(9, "深海靛", Color(0xFF3F51B5), Color(0xFF7986CB), Color(0xFF23307A), "⬢"),
    COCOA(10, "焦糖棕", Color(0xFFA4633E), Color(0xFFD19673), Color(0xFF6E3B1E), "▼"),
    SILVER(11, "月光银", Color(0xFF94A3B8), Color(0xFFCBD5E1), Color(0xFF64748B), "◉"),
    CORAL(12, "珊瑚橘", Color(0xFFFF6B6B), Color(0xFFFFA5A5), Color(0xFFC93E3E), "❖"),
    TEAL(13, "孔雀蓝", Color(0xFF14B8A6), Color(0xFF5EEAD4), Color(0xFF0D7D71), "⬟");

    companion object {
        fun fromId(id: Int): WaterColor = entries[id.coerceIn(0, entries.lastIndex)]
    }
}

/**
 * Represents a single bottle/tube.
 * [layers] is ordered from bottom (index 0) to top (last index).
 * [revealedFromIndex] is used in Mystery levels: indices < revealedFromIndex are hidden ("?") until uncovered.
 */
data class Bottle(
    val id: Int,
    val layers: List<WaterColor>,
    val capacity: Int = BOTTLE_CAPACITY,
    val revealedFromIndex: Int = 0
) {
    val isEmpty: Boolean get() = layers.isEmpty()
    val isFull: Boolean get() = layers.size >= capacity
    val freeSpace: Int get() = (capacity - layers.size).coerceAtLeast(0)
    val topColor: WaterColor? get() = layers.lastOrNull()

    val topRunCount: Int
        get() {
            val top = topColor ?: return 0
            var count = 0
            for (i in layers.lastIndex downTo 0) {
                if (layers[i] == top) count++ else break
            }
            return count
        }

    val isMonochrome: Boolean
        get() = layers.isNotEmpty() && layers.all { it == layers.first() }

    val isComplete: Boolean
        get() = layers.size == capacity && isMonochrome

    fun isLayerHidden(index: Int): Boolean {
        if (index !in layers.indices) return false
        return index < revealedFromIndex
    }

    /**
     * Reveals the new top contiguous block if layers above it were poured away.
     */
    fun withTopRevealed(): Bottle {
        if (layers.isEmpty()) return copy(revealedFromIndex = 0)
        val top = layers.last()
        var firstOfTopRun = layers.lastIndex
        while (firstOfTopRun > 0 && layers[firstOfTopRun - 1] == top) {
            firstOfTopRun--
        }
        val newRevealed = minOf(revealedFromIndex, firstOfTopRun)
        return if (newRevealed != revealedFromIndex) copy(revealedFromIndex = newRevealed) else this
    }
}

data class Move(
    val fromIndex: Int,
    val toIndex: Int
)

data class MoveRecord(
    val bottlesBefore: List<Bottle>,
    val move: Move,
    val pouredCount: Int
)

data class LevelConfig(
    val levelNumber: Int,
    val colorCount: Int,
    val emptyBottleCount: Int,
    val isMystery: Boolean,
    val initialBottles: List<Bottle>,
    val parMoves: Int
)

enum class BottleSkin(val id: String, val displayName: String) {
    CLASSIC_TUBE("classic", "经典试管"),
    POTION_FLASK("potion", "魔法药瓶"),
    CRYSTAL_SQUARE("crystal", "晶透方瓶");

    companion object {
        fun fromId(id: String?): BottleSkin = entries.find { it.id == id } ?: CLASSIC_TUBE
    }
}

enum class AppThemeStyle(val id: String, val displayName: String) {
    STARRY_NIGHT("starry", "星空午夜"),
    MORNING_PASTEL("morning", "晨曦暖阳"),
    FOREST_SAGE("forest", "森系微风");

    companion object {
        fun fromId(id: String?): AppThemeStyle = entries.find { it.id == id } ?: STARRY_NIGHT
    }
}
