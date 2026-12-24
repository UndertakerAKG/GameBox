package com.watersort.game.hub

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.data.ControlSizeTier

data class AdaptiveWindowInfo(
    val isTablet: Boolean,
    val isLandscape: Boolean,
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val sizeTier: ControlSizeTier
) {
    val seniorMode: Boolean get() = sizeTier == ControlSizeTier.LARGE || sizeTier == ControlSizeTier.EXTRA_LARGE
    val useTwoPaneGameLayout: Boolean get() = isLandscape
    val useTabletNavRail: Boolean get() = isTablet && isLandscape

    val hubGridColumns: Int
        get() = when {
            isTablet && isLandscape -> 3
            isTablet && !isLandscape -> 3
            !isTablet && isLandscape -> 3
            else -> 2
        }

    /** Primary action button height across all 4 tiers (Small / Medium / Large / Extra Large). */
    val controlHeight: Dp
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 44.dp
                ControlSizeTier.MEDIUM -> 54.dp
                ControlSizeTier.LARGE -> 66.dp
                ControlSizeTier.EXTRA_LARGE -> 80.dp
            }
            return if (isTablet) base + 8.dp else base
        }

    /** Cross D-Pad vertical key height (width stretches responsively so it NEVER clips!). */
    val dpadKeyHeight: Dp
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 46.dp
                ControlSizeTier.MEDIUM -> 58.dp
                ControlSizeTier.LARGE -> 72.dp
                ControlSizeTier.EXTRA_LARGE -> 86.dp
            }
            return when {
                isTablet -> base + 8.dp
                isLandscape -> (base - 6.dp).coerceAtLeast(44.dp)
                else -> base
            }
        }

    /** Chip button height for difficulty/mode toggles. */
    val chipHeight: Dp
        get() = when (sizeTier) {
            ControlSizeTier.SMALL -> 38.dp
            ControlSizeTier.MEDIUM -> 46.dp
            ControlSizeTier.LARGE -> 54.dp
            ControlSizeTier.EXTRA_LARGE -> 64.dp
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
            return if (isTablet) base + 4.dp else base
        }

    val actionFontSize: TextUnit
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 13.sp
                ControlSizeTier.MEDIUM -> 15.5.sp
                ControlSizeTier.LARGE -> 18.sp
                ControlSizeTier.EXTRA_LARGE -> 21.sp
            }
            return if (isTablet) (base.value + 1.5f).sp else base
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
            ControlSizeTier.SMALL -> if (isTablet) 17.sp else 14.5.sp
            ControlSizeTier.MEDIUM -> if (isTablet) 18.sp else 16.sp
            ControlSizeTier.LARGE -> if (isTablet) 20.sp else 17.5.sp
            ControlSizeTier.EXTRA_LARGE -> if (isTablet) 22.sp else 19.sp
        }

    val sudokuKeyHeight: Dp
        get() {
            val base = when (sizeTier) {
                ControlSizeTier.SMALL -> 44.dp
                ControlSizeTier.MEDIUM -> 54.dp
                ControlSizeTier.LARGE -> 64.dp
                ControlSizeTier.EXTRA_LARGE -> 76.dp
            }
            return if (isLandscape && !isTablet) (base - 8.dp).coerceAtLeast(42.dp) else base
        }

    val sudokuKeyFontSize: TextUnit
        get() = when (sizeTier) {
            ControlSizeTier.SMALL -> 18.sp
            ControlSizeTier.MEDIUM -> 21.sp
            ControlSizeTier.LARGE -> 25.sp
            ControlSizeTier.EXTRA_LARGE -> 29.sp
        }

    val waterSortCircleSize: Dp
        get() = when (sizeTier) {
            ControlSizeTier.SMALL -> 42.dp
            ControlSizeTier.MEDIUM -> 50.dp
            ControlSizeTier.LARGE -> 58.dp
            ControlSizeTier.EXTRA_LARGE -> 68.dp
        }

    val horizontalPadding: Dp
        get() = if (isTablet) 24.dp else 12.dp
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
