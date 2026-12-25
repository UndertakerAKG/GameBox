package com.watersort.game.hub

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.data.ControlSizeTier

/**
 * Precision responsive metrics tuned for flagship Android phones & tablets, including:
 * - OPPO Find X8 Ultra (6.82" QHD+ 3168×1440, 2.2:1 tall OLED, ~384–411 × 845–905 dp)
 * - OPPO Pad Air 6 / 12.1" 7:5 ReadFit LCD (2800×1980, 1.414:1, ~880–990 × 1244–1400 dp)
 */
data class AdaptiveWindowInfo(
    val isTablet: Boolean,
    val isLandscape: Boolean,
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val sizeTier: ControlSizeTier
) {
    val shortSideDp: Int get() = minOf(screenWidthDp, screenHeightDp)
    val longSideDp: Int get() = maxOf(screenWidthDp, screenHeightDp)
    val aspectRatio: Float get() = if (shortSideDp > 0) longSideDp.toFloat() / shortSideDp.toFloat() else 1.8f

    /** 12.1"+ large tablet tier (e.g. OPPO Pad Air 6 2800×1980). */
    val isLargeTablet: Boolean get() = isTablet && shortSideDp >= 720

    /** 7:5 / 4:3 squarish ReadFit tablet aspect (ratio <= 1.52). */
    val isSquarishTablet: Boolean get() = isTablet && aspectRatio <= 1.52f

    /** Extra-tall flagship phone aspect (e.g. Find X8 Ultra 2.2:1 QHD+). */
    val isTallPhone: Boolean get() = !isTablet && aspectRatio >= 1.98f

    /** Compact vertical height in phone landscape (e.g. 360–440 dp). */
    val isCompactPhoneLandscape: Boolean get() = !isTablet && isLandscape && screenHeightDp <= 440

    val seniorMode: Boolean get() = sizeTier == ControlSizeTier.LARGE || sizeTier == ControlSizeTier.EXTRA_LARGE
    val useTwoPaneGameLayout: Boolean get() = isLandscape
    val useTabletNavRail: Boolean get() = isTablet && isLandscape

    /**
     * Optimal Hub card grid columns across form factors:
     * - 12.1" Pad Landscape (nav rail + ~1000–1130dp gallery): 4 crisp columns
     * - 12.1" Pad Portrait (7:5 ~880–990dp): 3 spacious columns
     * - Find X8 Ultra Landscape (~845–905dp ultra-wide): 4 columns
     * - Standard Phone Landscape: 3 columns
     * - Phone Portrait (~384–411dp): 2 columns
     */
    val hubGridColumns: Int
        get() = when {
            isLargeTablet && isLandscape && screenWidthDp >= 1100 -> 4
            isTablet -> 3
            !isTablet && isLandscape && screenWidthDp >= 760 -> 4
            !isTablet && isLandscape -> 3
            else -> 2
        }

    /** Left navigation rail width in Tablet Landscape. */
    val tabletNavRailWidth: Dp
        get() = if (isLargeTablet) 268.dp else 236.dp

    /** Max width for centered control decks so buttons stay crisp and let the board dominate. */
    val maxControlsWidth: Dp
        get() = when {
            isLargeTablet && !isLandscape -> 540.dp
            isTablet && !isLandscape -> 480.dp
            isLargeTablet && isLandscape -> 340.dp
            isTablet && isLandscape -> 300.dp
            else -> Dp.Unspecified
        }

    /** Board-to-controls horizontal weight ratio in 2-pane Landscape mode (maximizes playfield!). */
    val twoPaneBoardWeight: Float
        get() = when {
            isSquarishTablet -> 1.85f // Gives 7:5 OPPO Pad Air 6 massive board area (~65-70% width)
            isLargeTablet -> 1.78f
            isTablet -> 1.65f
            isTallPhone -> 1.72f // Maximizes board on 2.2:1 Find X8 Ultra landscape
            else -> 1.55f
        }

    /** Primary action button height across all 4 tiers, height-safe in compact phone landscape. */
    val controlHeight: Dp
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 44.dp
                ControlSizeTier.MEDIUM -> 54.dp
                ControlSizeTier.LARGE -> 66.dp
                ControlSizeTier.EXTRA_LARGE -> 80.dp
            }
            return when {
                isLargeTablet -> base + 10.dp
                isTablet -> base + 6.dp
                isCompactPhoneLandscape -> (base - 10.dp).coerceIn(40.dp, 62.dp)
                else -> base
            }
        }

    /** Cross D-Pad vertical key height (width stretches responsively so it NEVER clips). */
    val dpadKeyHeight: Dp
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 46.dp
                ControlSizeTier.MEDIUM -> 58.dp
                ControlSizeTier.LARGE -> 72.dp
                ControlSizeTier.EXTRA_LARGE -> 86.dp
            }
            return when {
                isLargeTablet -> base + 10.dp
                isTablet -> base + 6.dp
                isCompactPhoneLandscape -> (base - 14.dp).coerceIn(40.dp, 60.dp)
                isLandscape -> (base - 6.dp).coerceAtLeast(44.dp)
                isTallPhone -> base + 4.dp
                else -> base
            }
        }

    /** Chip button height for difficulty/mode toggles. */
    val chipHeight: Dp
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 38.dp
                ControlSizeTier.MEDIUM -> 46.dp
                ControlSizeTier.LARGE -> 54.dp
                ControlSizeTier.EXTRA_LARGE -> 64.dp
            }
            return when {
                isLargeTablet -> base + 4.dp
                isCompactPhoneLandscape -> (base - 6.dp).coerceAtLeast(36.dp)
                else -> base
            }
        }

    /** Top bar circular icon button diameter. */
    val headerIconSize: Dp
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 38.dp
                ControlSizeTier.MEDIUM -> 44.dp
                ControlSizeTier.LARGE -> 50.dp
                ControlSizeTier.EXTRA_LARGE -> 56.dp
            }
            return when {
                isLargeTablet -> base + 6.dp
                isTablet -> base + 4.dp
                isCompactPhoneLandscape -> (base - 4.dp).coerceAtLeast(36.dp)
                else -> base
            }
        }

    val actionFontSize: TextUnit
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 13.sp
                ControlSizeTier.MEDIUM -> 15.5.sp
                ControlSizeTier.LARGE -> 18.sp
                ControlSizeTier.EXTRA_LARGE -> 21.sp
            }
            return when {
                isLargeTablet -> (base.value + 2.0f).sp
                isTablet -> (base.value + 1.5f).sp
                isCompactPhoneLandscape -> (base.value - 1.5f).coerceAtLeast(12f).sp
                else -> base
            }
        }

    val chipFontSize: TextUnit
        get() = when (sizeTier) {
            ControlSizeTier.SMALL -> 12.sp
            ControlSizeTier.MEDIUM -> 14.sp
            ControlSizeTier.LARGE -> 16.sp
            ControlSizeTier.EXTRA_LARGE -> 18.sp
        }

    val headerTitleSize: TextUnit
        get() = when (sizeTier) {
            ControlSizeTier.SMALL -> if (isLargeTablet) 19.sp else if (isTablet) 17.sp else 14.5.sp
            ControlSizeTier.MEDIUM -> if (isLargeTablet) 20.sp else if (isTablet) 18.sp else 16.sp
            ControlSizeTier.LARGE -> if (isLargeTablet) 22.sp else if (isTablet) 20.sp else 17.5.sp
            ControlSizeTier.EXTRA_LARGE -> if (isLargeTablet) 24.sp else if (isTablet) 22.sp else 19.sp
        }

    val sudokuKeyHeight: Dp
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 44.dp
                ControlSizeTier.MEDIUM -> 54.dp
                ControlSizeTier.LARGE -> 64.dp
                ControlSizeTier.EXTRA_LARGE -> 76.dp
            }
            return when {
                isLargeTablet -> base + 8.dp
                isCompactPhoneLandscape -> (base - 12.dp).coerceIn(38.dp, 56.dp)
                isLandscape && !isTablet -> (base - 8.dp).coerceAtLeast(42.dp)
                else -> base
            }
        }

    val sudokuKeyFontSize: TextUnit
        get() = when (sizeTier) {
            ControlSizeTier.SMALL -> 18.sp
            ControlSizeTier.MEDIUM -> 21.sp
            ControlSizeTier.LARGE -> 25.sp
            ControlSizeTier.EXTRA_LARGE -> 29.sp
        }

    val waterSortCircleSize: Dp
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 42.dp
                ControlSizeTier.MEDIUM -> 50.dp
                ControlSizeTier.LARGE -> 58.dp
                ControlSizeTier.EXTRA_LARGE -> 68.dp
            }
            return if (isLargeTablet) base + 8.dp else base
        }

    /** Slimmer icon button diameter inside active games so the game playfield gets maximum height. */
    val compactGameHeaderIconSize: Dp
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 34.dp
                ControlSizeTier.MEDIUM -> 36.dp
                ControlSizeTier.LARGE -> 40.dp
                ControlSizeTier.EXTRA_LARGE -> 44.dp
            }
            return when {
                isLargeTablet -> base + 4.dp
                isCompactPhoneLandscape -> 34.dp
                else -> base
            }
        }

    /** Tight horizontal edge margin inside games so boards expand nearly edge-to-edge. */
    val gameHorizontalPadding: Dp
        get() = when {
            isLargeTablet -> 14.dp
            isTablet -> 10.dp
            isCompactPhoneLandscape -> 8.dp
            else -> 5.dp
        }

    val horizontalPadding: Dp
        get() = when {
            isLargeTablet -> 28.dp
            isTablet -> 22.dp
            isCompactPhoneLandscape -> 14.dp
            else -> 12.dp
        }

    val bottomErgonomicPadding: Dp
        get() = when {
            isTallPhone && !isLandscape -> 6.dp
            isLargeTablet && !isLandscape -> 8.dp
            else -> 2.dp
        }

    val hubGridSpacing: Dp
        get() = when {
            isLargeTablet -> 16.dp
            isTablet -> 14.dp
            else -> 12.dp
        }

    val hubCardIconSize: Dp
        get() = when {
            isLargeTablet -> 62.dp
            isTablet -> 56.dp
            isCompactPhoneLandscape -> 44.dp
            else -> 50.dp
        }
}

@Composable
fun rememberAdaptiveWindowInfo(sizeTier: ControlSizeTier): AdaptiveWindowInfo {
    val config = LocalConfiguration.current
    val sw = config.smallestScreenWidthDp
    val w = config.screenWidthDp
    val h = config.screenHeightDp
    return AdaptiveWindowInfo(
        isTablet = sw >= 600,
        isLandscape = w > h,
        screenWidthDp = w,
        screenHeightDp = h,
        sizeTier = sizeTier
    )
}
