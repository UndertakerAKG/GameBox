package com.watersort.game.hub

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.watersort.game.ui.theme.GameThemePalette

/**
 * Distinct background motif drawn per game so every mini-game feels like its own handcrafted title.
 */
enum class GameBackdropPattern {
    BUBBLES,        // Water Sort — floating laboratory liquid bubbles
    WARM_TILES,     // 2048 — subtle diagonal geometric tiles
    GRAPH_PAPER,    // Sudoku — crisp minimalist study grid lines
    RADAR_GRID,     // Minesweeper — tactical concentric radar rings & crosshair
    WOOD_LATTICE,   // Klotski — ancient crimson mahogany corner brackets & warm lantern
    ORCHARD_SUN,    // Watermelon — sunlit orchard rays & soft fruit glow
    CYBER_GRID,     // Tetris — synthwave arcade perspective grid
    PETAL_BLOOM,    // Link-Link — soft blossom petals
    ZEN_INK_WASH,   // Gomoku — serene bamboo & mountain ink curves
    PIXEL_MATRIX,   // Snake — retro emerald dot-matrix screen
    VELVET_STARS,   // Memory — royal amethyst diamond stars
    CRYSTAL_RAYS,   // Match-3 — prismatic crystal light beams
    ASTRAL_BASTION, // Starwatch — deep emerald-gold starlight
    PET_PAWS,       // Pet Link 2.5 — classic retro dark-arcade lime paw & stage frame
    PLUGIN_GLOW     // Imported / Native Plugins — accent-derived radial glow
}

/**
 * Per-game bespoke visual identity overriding the generic shared gradient & chrome shape.
 */
data class GameVisualStyle(
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val headerBg: Color,
    val headerBorder: Color,
    val accent: Color,
    val accentSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val headerCornerRadius: Dp,
    val pattern: GameBackdropPattern,
    val patternColor: Color
)

object GameVisualThemeCatalog {

    fun styleFor(game: MiniGameDescriptor, basePalette: GameThemePalette): GameVisualStyle {
        val dark = basePalette.isDark
        return when (game.id) {
            MiniGameCatalog.ID_WATER_SORT -> if (dark) GameVisualStyle(
                bgTop = Color(0xFF071B30), bgMid = Color(0xFF0C2B4B), bgBottom = Color(0xFF08192C),
                headerBg = Color(0x2838BDF8), headerBorder = Color(0x557DD3FC),
                accent = Color(0xFF38BDF8), accentSoft = Color(0x3338BDF8),
                textPrimary = Color(0xFFF0F9FF), textSecondary = Color(0xFF93C5FD),
                headerCornerRadius = 20.dp, pattern = GameBackdropPattern.BUBBLES,
                patternColor = Color(0x2238BDF8)
            ) else GameVisualStyle(
                bgTop = Color(0xFFE0F2FE), bgMid = Color(0xFFF0F9FF), bgBottom = Color(0xFFDBEAFE),
                headerBg = Color(0xCCFFFFFF), headerBorder = Color(0x8838BDF8),
                accent = Color(0xFF0284C7), accentSoft = Color(0x220284C7),
                textPrimary = Color(0xFF0C2A4A), textSecondary = Color(0xFF3B6B9A),
                headerCornerRadius = 20.dp, pattern = GameBackdropPattern.BUBBLES,
                patternColor = Color(0x260284C7)
            )

            MiniGameCatalog.ID_2048 -> if (dark) GameVisualStyle(
                bgTop = Color(0xFF231914), bgMid = Color(0xFF2E2018), bgBottom = Color(0xFF1A120E),
                headerBg = Color(0x2EF59E0B), headerBorder = Color(0x66FBBF24),
                accent = Color(0xFFF59E0B), accentSoft = Color(0x33F59E0B),
                textPrimary = Color(0xFFFFFBEB), textSecondary = Color(0xFFFDE68A),
                headerCornerRadius = 14.dp, pattern = GameBackdropPattern.WARM_TILES,
                patternColor = Color(0x18F59E0B)
            ) else GameVisualStyle(
                bgTop = Color(0xFFFAF3E8), bgMid = Color(0xFFF5E9D6), bgBottom = Color(0xFFEDE0C8),
                headerBg = Color(0xD8FFFBF5), headerBorder = Color(0x99D97706),
                accent = Color(0xFFD97706), accentSoft = Color(0x22D97706),
                textPrimary = Color(0xFF3E2714), textSecondary = Color(0xFF8C6239),
                headerCornerRadius = 14.dp, pattern = GameBackdropPattern.WARM_TILES,
                patternColor = Color(0x18B45309)
            )

            MiniGameCatalog.ID_SUDOKU -> if (dark) GameVisualStyle(
                bgTop = Color(0xFF0B1F1E), bgMid = Color(0xFF102A28), bgBottom = Color(0xFF081716),
                headerBg = Color(0x2610B981), headerBorder = Color(0x5534D399),
                accent = Color(0xFF10B981), accentSoft = Color(0x2A10B981),
                textPrimary = Color(0xFFECFDF5), textSecondary = Color(0xFF6EE7B7),
                headerCornerRadius = 10.dp, pattern = GameBackdropPattern.GRAPH_PAPER,
                patternColor = Color(0x1634D399)
            ) else GameVisualStyle(
                bgTop = Color(0xFFF3FAF7), bgMid = Color(0xFFEAF5F0), bgBottom = Color(0xFFE1F0E8),
                headerBg = Color(0xE0FFFFFF), headerBorder = Color(0x77059669),
                accent = Color(0xFF059669), accentSoft = Color(0x20059669),
                textPrimary = Color(0xFF0F2F28), textSecondary = Color(0xFF426B60),
                headerCornerRadius = 10.dp, pattern = GameBackdropPattern.GRAPH_PAPER,
                patternColor = Color(0x18059669)
            )

            MiniGameCatalog.ID_MINESWEEPER -> if (dark) GameVisualStyle(
                bgTop = Color(0xFF141A21), bgMid = Color(0xFF1B242E), bgBottom = Color(0xFF10151B),
                headerBg = Color(0x28EF4444), headerBorder = Color(0x66F87171),
                accent = Color(0xFFEF4444), accentSoft = Color(0x2EEF4444),
                textPrimary = Color(0xFFF1F5F9), textSecondary = Color(0xFF94A3B8),
                headerCornerRadius = 8.dp, pattern = GameBackdropPattern.RADAR_GRID,
                patternColor = Color(0x1B94A3B8)
            ) else GameVisualStyle(
                bgTop = Color(0xFFEDF1F5), bgMid = Color(0xFFE2E8F0), bgBottom = Color(0xFFD8E0EA),
                headerBg = Color(0xE6FFFFFF), headerBorder = Color(0x88DC2626),
                accent = Color(0xFFDC2626), accentSoft = Color(0x22DC2626),
                textPrimary = Color(0xFF1E293B), textSecondary = Color(0xFF475569),
                headerCornerRadius = 8.dp, pattern = GameBackdropPattern.RADAR_GRID,
                patternColor = Color(0x1D475569)
            )

            MiniGameCatalog.ID_KLOTSKI -> if (dark) GameVisualStyle(
                bgTop = Color(0xFF28120E), bgMid = Color(0xFF3A1A13), bgBottom = Color(0xFF1C0C09),
                headerBg = Color(0x33D97706), headerBorder = Color(0x88F59E0B),
                accent = Color(0xFFF59E0B), accentSoft = Color(0x33D97706),
                textPrimary = Color(0xFFFFF7ED), textSecondary = Color(0xFFFDBA74),
                headerCornerRadius = 10.dp, pattern = GameBackdropPattern.WOOD_LATTICE,
                patternColor = Color(0x22F59E0B)
            ) else GameVisualStyle(
                bgTop = Color(0xFFFBF3E6), bgMid = Color(0xFFF4E4CD), bgBottom = Color(0xFFEBD3B0),
                headerBg = Color(0xE0FFFDF9), headerBorder = Color(0x99B45309),
                accent = Color(0xFFB45309), accentSoft = Color(0x24B45309),
                textPrimary = Color(0xFF431407), textSecondary = Color(0xFF9A3412),
                headerCornerRadius = 10.dp, pattern = GameBackdropPattern.WOOD_LATTICE,
                patternColor = Color(0x1FB45309)
            )

            MiniGameCatalog.ID_WATERMELON -> if (dark) GameVisualStyle(
                bgTop = Color(0xFF112618), bgMid = Color(0xFF193520), bgBottom = Color(0xFF0E1E13),
                headerBg = Color(0x2B22C55E), headerBorder = Color(0x664ADE80),
                accent = Color(0xFF4ADE80), accentSoft = Color(0x3022C55E),
                textPrimary = Color(0xFFF0FDF4), textSecondary = Color(0xFF86EFAC),
                headerCornerRadius = 22.dp, pattern = GameBackdropPattern.ORCHARD_SUN,
                patternColor = Color(0x1F4ADE80)
            ) else GameVisualStyle(
                bgTop = Color(0xFFFFF8E8), bgMid = Color(0xFFF2FCEB), bgBottom = Color(0xFFE4F7DC),
                headerBg = Color(0xE0FFFFFF), headerBorder = Color(0x8816A34A),
                accent = Color(0xFF16A34A), accentSoft = Color(0x2216A34A),
                textPrimary = Color(0xFF14532D), textSecondary = Color(0xFF3F7D4C),
                headerCornerRadius = 22.dp, pattern = GameBackdropPattern.ORCHARD_SUN,
                patternColor = Color(0x2216A34A)
            )

            MiniGameCatalog.ID_TETRIS -> GameVisualStyle(
                bgTop = Color(0xFF0B0820), bgMid = Color(0xFF140F38), bgBottom = Color(0xFF080617),
                headerBg = Color(0x306366F1), headerBorder = Color(0x88818CF8),
                accent = Color(0xFF818CF8), accentSoft = Color(0x336366F1),
                textPrimary = Color(0xFFEEF2FF), textSecondary = Color(0xFFA5B4FC),
                headerCornerRadius = 8.dp, pattern = GameBackdropPattern.CYBER_GRID,
                patternColor = Color(0x22818CF8)
            )

            MiniGameCatalog.ID_LINKLINK -> if (dark) GameVisualStyle(
                bgTop = Color(0xFF291126), bgMid = Color(0xFF381633), bgBottom = Color(0xFF1E0C1C),
                headerBg = Color(0x2EEC4899), headerBorder = Color(0x66F472B6),
                accent = Color(0xFFF472B6), accentSoft = Color(0x30EC4899),
                textPrimary = Color(0xFFFDF2F8), textSecondary = Color(0xFFF9A8D4),
                headerCornerRadius = 20.dp, pattern = GameBackdropPattern.PETAL_BLOOM,
                patternColor = Color(0x22F472B6)
            ) else GameVisualStyle(
                bgTop = Color(0xFFFFF1F7), bgMid = Color(0xFFFCE7F3), bgBottom = Color(0xFFFAD8EC),
                headerBg = Color(0xE6FFFFFF), headerBorder = Color(0x88DB2777),
                accent = Color(0xFFDB2777), accentSoft = Color(0x22DB2777),
                textPrimary = Color(0xFF500724), textSecondary = Color(0xFF9D174D),
                headerCornerRadius = 20.dp, pattern = GameBackdropPattern.PETAL_BLOOM,
                patternColor = Color(0x20DB2777)
            )

            MiniGameCatalog.ID_GOMOKU -> if (dark) GameVisualStyle(
                bgTop = Color(0xFF201812), bgMid = Color(0xFF2C2118), bgBottom = Color(0xFF17110C),
                headerBg = Color(0x30C2A278), headerBorder = Color(0x77D6B88C),
                accent = Color(0xFFE5C79B), accentSoft = Color(0x2EC2A278),
                textPrimary = Color(0xFFFAF5EE), textSecondary = Color(0xFFD6C2A8),
                headerCornerRadius = 12.dp, pattern = GameBackdropPattern.ZEN_INK_WASH,
                patternColor = Color(0x1ED6B88C)
            ) else GameVisualStyle(
                bgTop = Color(0xFFF6EFE2), bgMid = Color(0xFFEDE2CE), bgBottom = Color(0xFFE3D4BA),
                headerBg = Color(0xE6FFFDF8), headerBorder = Color(0x88785A3A),
                accent = Color(0xFF6B4F32), accentSoft = Color(0x206B4F32),
                textPrimary = Color(0xFF291D12), textSecondary = Color(0xFF6B5540),
                headerCornerRadius = 12.dp, pattern = GameBackdropPattern.ZEN_INK_WASH,
                patternColor = Color(0x1B6B4F32)
            )

            MiniGameCatalog.ID_SNAKE -> GameVisualStyle(
                bgTop = Color(0xFF071A10), bgMid = Color(0xFF0C2919), bgBottom = Color(0xFF05130B),
                headerBg = Color(0x2E84CC16), headerBorder = Color(0x77A3E635),
                accent = Color(0xFFA3E635), accentSoft = Color(0x3084CC16),
                textPrimary = Color(0xFFF7FEE7), textSecondary = Color(0xFFBEF264),
                headerCornerRadius = 8.dp, pattern = GameBackdropPattern.PIXEL_MATRIX,
                patternColor = Color(0x20A3E635)
            )

            MiniGameCatalog.ID_MEMORY -> if (dark) GameVisualStyle(
                bgTop = Color(0xFF1A0F2E), bgMid = Color(0xFF261545), bgBottom = Color(0xFF120A21),
                headerBg = Color(0x30A855F7), headerBorder = Color(0x77C084FC),
                accent = Color(0xFFC084FC), accentSoft = Color(0x30A855F7),
                textPrimary = Color(0xFFFAF5FF), textSecondary = Color(0xFFD8B4FE),
                headerCornerRadius = 18.dp, pattern = GameBackdropPattern.VELVET_STARS,
                patternColor = Color(0x22D8B4FE)
            ) else GameVisualStyle(
                bgTop = Color(0xFFF8F2FF), bgMid = Color(0xFFF1E5FF), bgBottom = Color(0xFFE8D5FF),
                headerBg = Color(0xE6FFFFFF), headerBorder = Color(0x889333EA),
                accent = Color(0xFF7E22CE), accentSoft = Color(0x227E22CE),
                textPrimary = Color(0xFF3B0764), textSecondary = Color(0xFF6B21A8),
                headerCornerRadius = 18.dp, pattern = GameBackdropPattern.VELVET_STARS,
                patternColor = Color(0x209333EA)
            )

            MiniGameCatalog.ID_MATCH3 -> if (dark) GameVisualStyle(
                bgTop = Color(0xFF071B2E), bgMid = Color(0xFF0E2C47), bgBottom = Color(0xFF061524),
                headerBg = Color(0x3006B6D4), headerBorder = Color(0x7722D3EE),
                accent = Color(0xFF22D3EE), accentSoft = Color(0x3006B6D4),
                textPrimary = Color(0xFFECFEFF), textSecondary = Color(0xFF67E8F9),
                headerCornerRadius = 16.dp, pattern = GameBackdropPattern.CRYSTAL_RAYS,
                patternColor = Color(0x2022D3EE)
            ) else GameVisualStyle(
                bgTop = Color(0xFFECFEFF), bgMid = Color(0xFFE0F7FA), bgBottom = Color(0xFFCFFAFE),
                headerBg = Color(0xE6FFFFFF), headerBorder = Color(0x880891B2),
                accent = Color(0xFF0891B2), accentSoft = Color(0x220891B2),
                textPrimary = Color(0xFF083344), textSecondary = Color(0xFF155E75),
                headerCornerRadius = 16.dp, pattern = GameBackdropPattern.CRYSTAL_RAYS,
                patternColor = Color(0x200891B2)
            )

            MiniGameCatalog.ID_STARWATCH -> GameVisualStyle(
                bgTop = Color(0xFF07171E), bgMid = Color(0xFF0B2229), bgBottom = Color(0xFF050E16),
                headerBg = Color(0x38133238), headerBorder = Color(0x88EFCE83),
                accent = Color(0xFFEFCE83), accentSoft = Color(0x30EFCE83),
                textPrimary = Color(0xFFF3E3B7), textSecondary = Color(0xFF9EB5AE),
                headerCornerRadius = 10.dp, pattern = GameBackdropPattern.ASTRAL_BASTION,
                patternColor = Color(0x1AEFCE83)
            )

            MiniGameCatalog.ID_PET_LINK -> GameVisualStyle(
                bgTop = Color(0xFF060B12), bgMid = Color(0xFF0B1420), bgBottom = Color(0xFF04070C),
                headerBg = Color(0x3614532D), headerBorder = Color(0x884ADE80),
                accent = Color(0xFF4ADE80), accentSoft = Color(0x2E4ADE80),
                textPrimary = Color(0xFFF0FDF4), textSecondary = Color(0xFF86EFAC),
                headerCornerRadius = 10.dp, pattern = GameBackdropPattern.PET_PAWS,
                patternColor = Color(0x184ADE80)
            )

            else -> GameVisualStyle(
                bgTop = basePalette.backgroundTop, bgMid = basePalette.backgroundMid, bgBottom = basePalette.backgroundBottom,
                headerBg = game.accentStart.copy(alpha = 0.20f), headerBorder = game.accentStart.copy(alpha = 0.55f),
                accent = game.accentStart, accentSoft = game.accentEnd.copy(alpha = 0.25f),
                textPrimary = basePalette.textPrimary, textSecondary = basePalette.textSecondary,
                headerCornerRadius = 14.dp, pattern = GameBackdropPattern.PLUGIN_GLOW,
                patternColor = game.accentStart.copy(alpha = 0.18f)
            )
        }
    }
}

/**
 * Renders the bespoke atmospheric background & procedural vector motif for the active mini-game.
 */
@Composable
fun GameAtmosphereBackdrop(
    style: GameVisualStyle,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(style.bgTop, style.bgMid, style.bgBottom)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val col = style.patternColor

            when (style.pattern) {
                GameBackdropPattern.BUBBLES -> {
                    val pts = listOf(
                        Triple(0.14f, 0.16f, 0.18f),
                        Triple(0.86f, 0.28f, 0.13f),
                        Triple(0.22f, 0.78f, 0.20f),
                        Triple(0.82f, 0.84f, 0.15f)
                    )
                    pts.forEach { (fx, fy, fr) ->
                        val r = minOf(w, h) * fr
                        drawCircle(col, r, Offset(w * fx, h * fy))
                        drawCircle(col.copy(alpha = col.alpha * 1.4f), r, Offset(w * fx, h * fy), style = Stroke(2f))
                    }
                }

                GameBackdropPattern.WARM_TILES -> {
                    val step = minOf(w, h) / 6f
                    for (r in 0..8) {
                        for (c in 0..6) {
                            if ((r + c) % 2 == 0) {
                                drawRect(
                                    color = col.copy(alpha = col.alpha * 0.55f),
                                    topLeft = Offset(c * step, r * step),
                                    size = Size(step * 0.86f, step * 0.86f)
                                )
                            }
                        }
                    }
                }

                GameBackdropPattern.GRAPH_PAPER -> {
                    val step = minOf(w, h) / 11f
                    var x = 0f
                    while (x < w) {
                        drawLine(col, Offset(x, 0f), Offset(x, h), strokeWidth = 1.2f)
                        x += step
                    }
                    var y = 0f
                    while (y < h) {
                        drawLine(col, Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
                        y += step
                    }
                }

                GameBackdropPattern.RADAR_GRID -> {
                    val cx = w * 0.5f
                    val cy = h * 0.48f
                    val maxR = maxOf(w, h) * 0.55f
                    for (i in 1..4) {
                        drawCircle(col, maxR * (i / 4f), Offset(cx, cy), style = Stroke(1.8f))
                    }
                    drawLine(col, Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.2f)
                    drawLine(col, Offset(0f, cy), Offset(w, cy), strokeWidth = 1.2f)
                }

                GameBackdropPattern.WOOD_LATTICE -> {
                    drawCircle(
                        brush = Brush.radialGradient(listOf(col.copy(alpha = col.alpha * 1.8f), Color.Transparent)),
                        radius = maxOf(w, h) * 0.55f,
                        center = Offset(w * 0.5f, h * 0.25f)
                    )
                    val m = 28f
                    drawRect(col, Offset(m, m), Size(w - m * 2, h - m * 2), style = Stroke(2f))
                }

                GameBackdropPattern.ORCHARD_SUN -> {
                    drawCircle(
                        brush = Brush.radialGradient(listOf(col.copy(alpha = col.alpha * 2.1f), Color.Transparent)),
                        radius = w * 0.85f,
                        center = Offset(w * 0.5f, h * 0.08f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(listOf(col, Color.Transparent)),
                        radius = w * 0.65f,
                        center = Offset(w * 0.88f, h * 0.85f)
                    )
                }

                GameBackdropPattern.CYBER_GRID -> {
                    val step = minOf(w, h) / 9f
                    var x = 0f
                    while (x < w) {
                        drawLine(col.copy(alpha = col.alpha * 0.7f), Offset(x, 0f), Offset(x, h), strokeWidth = 1.2f)
                        x += step
                    }
                    var y = 0f
                    while (y < h) {
                        drawLine(col.copy(alpha = col.alpha * 0.7f), Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
                        y += step
                    }
                    drawCircle(
                        brush = Brush.radialGradient(listOf(style.accent.copy(alpha = 0.22f), Color.Transparent)),
                        radius = w * 0.7f,
                        center = Offset(w * 0.5f, h * 0.92f)
                    )
                }

                GameBackdropPattern.PETAL_BLOOM -> {
                    val petals = listOf(0.15f to 0.2f, 0.85f to 0.18f, 0.12f to 0.82f, 0.88f to 0.76f, 0.5f to 0.12f)
                    petals.forEach { (fx, fy) ->
                        drawOval(
                            color = col,
                            topLeft = Offset(w * fx - 46f, h * fy - 24f),
                            size = Size(92f, 48f)
                        )
                    }
                }

                GameBackdropPattern.ZEN_INK_WASH -> {
                    val hill1 = Path().apply {
                        moveTo(0f, h * 0.82f)
                        quadraticTo(w * 0.32f, h * 0.68f, w * 0.66f, h * 0.78f)
                        quadraticTo(w * 0.85f, h * 0.84f, w, h * 0.74f)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(hill1, col)
                    drawCircle(col.copy(alpha = col.alpha * 1.4f), minOf(w, h) * 0.16f, Offset(w * 0.82f, h * 0.16f))
                }

                GameBackdropPattern.PIXEL_MATRIX -> {
                    val step = minOf(w, h) / 12f
                    var y = step * 0.5f
                    while (y < h) {
                        var x = step * 0.5f
                        while (x < w) {
                            drawCircle(col, 2.2f, Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }

                GameBackdropPattern.VELVET_STARS -> {
                    val stars = listOf(0.14f to 0.18f, 0.84f to 0.22f, 0.2f to 0.78f, 0.86f to 0.8f, 0.52f to 0.14f)
                    stars.forEach { (fx, fy) ->
                        val cx = w * fx
                        val cy = h * fy
                        val r = 24f
                        val p = Path().apply {
                            moveTo(cx, cy - r)
                            lineTo(cx + r * 0.35f, cy - r * 0.35f)
                            lineTo(cx + r, cy)
                            lineTo(cx + r * 0.35f, cy + r * 0.35f)
                            lineTo(cx, cy + r)
                            lineTo(cx - r * 0.35f, cy + r * 0.35f)
                            lineTo(cx - r, cy)
                            lineTo(cx - r * 0.35f, cy - r * 0.35f)
                            close()
                        }
                        drawPath(p, col)
                    }
                }

                GameBackdropPattern.CRYSTAL_RAYS -> {
                    for (i in 0..4) {
                        val sx = w * (i * 0.26f)
                        drawLine(col, Offset(sx, 0f), Offset(sx + w * 0.35f, h), strokeWidth = 28f)
                    }
                }

                GameBackdropPattern.PET_PAWS -> {
                    val pawSpots = listOf(
                        0.12f to 0.16f, 0.88f to 0.18f, 0.14f to 0.84f, 0.86f to 0.82f
                    )
                    pawSpots.forEach { (fx, fy) ->
                        val cx = w * fx
                        val cy = h * fy
                        drawCircle(col, 22f, Offset(cx, cy + 8f))
                        drawCircle(col, 9f, Offset(cx - 18f, cy - 12f))
                        drawCircle(col, 9f, Offset(cx - 6f, cy - 20f))
                        drawCircle(col, 9f, Offset(cx + 6f, cy - 20f))
                        drawCircle(col, 9f, Offset(cx + 18f, cy - 12f))
                    }
                    drawRect(col.copy(alpha = col.alpha * 0.9f), Offset(12f, 12f), Size(w - 24f, h - 24f), style = Stroke(1.8f))
                }

                GameBackdropPattern.ASTRAL_BASTION,
                GameBackdropPattern.PLUGIN_GLOW -> {
                    drawCircle(
                        brush = Brush.radialGradient(listOf(col, Color.Transparent)),
                        radius = w * 0.65f,
                        center = Offset(w * 0.16f, h * 0.14f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(listOf(col, Color.Transparent)),
                        radius = w * 0.65f,
                        center = Offset(w * 0.86f, h * 0.82f)
                    )
                }
            }
        }
    }
}
