package com.watersort.game.ui.theme

import androidx.compose.ui.graphics.Color
import com.watersort.game.engine.AppThemeStyle

data class GameThemePalette(
    val backgroundTop: Color,
    val backgroundMid: Color,
    val backgroundBottom: Color,
    val ambientOrb1: Color,
    val ambientOrb2: Color,
    val surfaceGlass: Color,
    val surfaceBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val glassStroke: Color,
    val glassFill: Color,
    val glassHighlight: Color,
    val isDark: Boolean
)

fun paletteFor(style: AppThemeStyle): GameThemePalette {
    return when (style) {
        AppThemeStyle.STARRY_NIGHT -> GameThemePalette(
            backgroundTop = Color(0xFF0E1530),
            backgroundMid = Color(0xFF17224A),
            backgroundBottom = Color(0xFF0B1026),
            ambientOrb1 = Color(0x334D7CFF),
            ambientOrb2 = Color(0x2EA855F7),
            surfaceGlass = Color(0x24FFFFFF),
            surfaceBorder = Color(0x38FFFFFF),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFFB6C2E2),
            accentPrimary = Color(0xFF38BDF8),
            accentSecondary = Color(0xFFA855F7),
            glassStroke = Color(0xCCEEF6FF),
            glassFill = Color(0x18FFFFFF),
            glassHighlight = Color(0x55FFFFFF),
            isDark = true
        )

        AppThemeStyle.MORNING_PASTEL -> GameThemePalette(
            backgroundTop = Color(0xFFFFF5EB),
            backgroundMid = Color(0xFFFCE7D8),
            backgroundBottom = Color(0xFFF4D9CE),
            ambientOrb1 = Color(0x55FFB88C),
            ambientOrb2 = Color(0x44A5B4FC),
            surfaceGlass = Color(0xB8FFFFFF),
            surfaceBorder = Color(0x66D6B8A8),
            textPrimary = Color(0xFF2B2335),
            textSecondary = Color(0xFF6B5D75),
            accentPrimary = Color(0xFFFF6B4A),
            accentSecondary = Color(0xFFF59E0B),
            glassStroke = Color(0xCC6D5E78),
            glassFill = Color(0x40FFFFFF),
            glassHighlight = Color(0x80FFFFFF),
            isDark = false
        )

        AppThemeStyle.FOREST_SAGE -> GameThemePalette(
            backgroundTop = Color(0xFF0D2824),
            backgroundMid = Color(0xFF143D36),
            backgroundBottom = Color(0xFF091E1B),
            ambientOrb1 = Color(0x332DD4BF),
            ambientOrb2 = Color(0x2E84CC16),
            surfaceGlass = Color(0x22FFFFFF),
            surfaceBorder = Color(0x38A7F3D0),
            textPrimary = Color(0xFFECFDF5),
            textSecondary = Color(0xFFA7D7C5),
            accentPrimary = Color(0xFF34D399),
            accentSecondary = Color(0xFFFBBF24),
            glassStroke = Color(0xCCE6FFF5),
            glassFill = Color(0x18FFFFFF),
            glassHighlight = Color(0x52FFFFFF),
            isDark = true
        )
    }
}
