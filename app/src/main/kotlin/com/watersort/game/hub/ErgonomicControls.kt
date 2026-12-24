package com.watersort.game.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.watersort.game.data.ResumePolicy
import com.watersort.game.ui.theme.GameThemePalette

/**
 * Senior-friendly chunky action button with generous touch target (50-62dp),
 * high-contrast label, and zero text wrapping.
 */
@Composable
fun ErgonomicActionButton(
    text: String,
    palette: GameThemePalette,
    windowInfo: AdaptiveWindowInfo,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentGradient: List<Color>? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val bgModifier = when {
        accentGradient != null -> Modifier.background(Brush.horizontalGradient(accentGradient))
        highlighted -> Modifier.background(palette.accentPrimary)
        else -> Modifier.background(palette.surfaceGlass)
    }
    val fgColor = when {
        accentGradient != null -> Color.White
        highlighted -> if (palette.isDark) Color(0xFF0A1228) else Color.White
        else -> palette.textPrimary
    }
    val borderColor = if (highlighted || accentGradient != null) {
        Color.White.copy(alpha = 0.7f)
    } else {
        palette.surfaceBorder
    }

    Box(
        modifier = modifier
            .height(windowInfo.controlHeight)
            .clip(RoundedCornerShape(16.dp))
            .then(bgModifier)
            .border(if (highlighted) 2.dp else 1.2.dp, borderColor, RoundedCornerShape(16.dp))
            .alpha(if (enabled) 1f else 0.42f)
            .bouncyClickable(enabled = enabled, pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = windowInfo.actionFontSize,
            fontWeight = FontWeight.ExtraBold,
            color = fgColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Senior-friendly tactile Inverted-T Cross D-Pad:
 *        [ ▲ 上 ]
 * [ ◀ 左 ][ ▼ 下 ][ ▶ 右 ]
 * Eliminates mis-taps for directional games (2048, Snake).
 */
@Composable
fun ErgonomicCrossDPad(
    palette: GameThemePalette,
    windowInfo: AdaptiveWindowInfo,
    highlightDir: String? = null,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kh = windowInfo.dpadKeyHeight
    val fontSize = windowInfo.actionFontSize
    val gap = when (windowInfo.sizeTier) {
        com.watersort.game.data.ControlSizeTier.SMALL -> 6.dp
        com.watersort.game.data.ControlSizeTier.MEDIUM -> 8.dp
        com.watersort.game.data.ControlSizeTier.LARGE -> 10.dp
        com.watersort.game.data.ControlSizeTier.EXTRA_LARGE -> 12.dp
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            Spacer(modifier = Modifier.weight(1f))
            DPadKey("▲ 上", kh, fontSize, highlightDir == "UP", palette, Modifier.weight(1f), onUp)
            Spacer(modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            DPadKey("◀ 左", kh, fontSize, highlightDir == "LEFT", palette, Modifier.weight(1f), onLeft)
            DPadKey("▼ 下", kh, fontSize, highlightDir == "DOWN", palette, Modifier.weight(1f), onDown)
            DPadKey("▶ 右", kh, fontSize, highlightDir == "RIGHT", palette, Modifier.weight(1f), onRight)
        }
    }
}

@Composable
private fun DPadKey(
    label: String,
    h: Dp,
    fontSize: TextUnit,
    highlighted: Boolean,
    palette: GameThemePalette,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val bg = if (highlighted) Color(0xFFFFD166) else palette.surfaceGlass
    val fg = if (highlighted) Color(0xFF1E1B4B) else palette.textPrimary
    val border = if (highlighted) Color.White else palette.surfaceBorder
    Box(
        modifier = modifier
            .height(h)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(if (highlighted) 2.5.dp else 1.5.dp, border, RoundedCornerShape(18.dp))
            .bouncyClickable(pressedScale = 0.92f, onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Senior-friendly split arcade controller for Tetris:
 * Separates Left/Down/Right directional movement from prominent color-coded Rotate & Hard Drop buttons!
 */
@Composable
fun ErgonomicTetrisPad(
    palette: GameThemePalette,
    windowInfo: AdaptiveWindowInfo,
    highlightRight: Boolean = false,
    highlightDrop: Boolean = false,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onDown: () -> Unit,
    onRotate: () -> Unit,
    onHardDrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gap = when (windowInfo.sizeTier) {
        com.watersort.game.data.ControlSizeTier.SMALL -> 6.dp
        com.watersort.game.data.ControlSizeTier.MEDIUM -> 8.dp
        com.watersort.game.data.ControlSizeTier.LARGE -> 10.dp
        com.watersort.game.data.ControlSizeTier.EXTRA_LARGE -> 12.dp
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        // Row 1: Prominent Color-Coded Rotate & Instant Drop
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            ErgonomicActionButton(
                text = "↻ 旋转方块",
                palette = palette,
                windowInfo = windowInfo,
                accentGradient = listOf(Color(0xFF0EA5E9), Color(0xFF2563EB)),
                modifier = Modifier.weight(1f),
                onClick = onRotate
            )
            ErgonomicActionButton(
                text = "⬇ 瞬间落下",
                palette = palette,
                windowInfo = windowInfo,
                highlighted = highlightDrop,
                accentGradient = if (highlightDrop) null else listOf(Color(0xFFF59E0B), Color(0xFFEA580C)),
                modifier = Modifier.weight(1f),
                onClick = onHardDrop
            )
        }
        // Row 2: Chunky Left / Soft Down / Right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            ErgonomicActionButton(
                text = "◀ 左移",
                palette = palette,
                windowInfo = windowInfo,
                modifier = Modifier.weight(1f),
                onClick = onLeft
            )
            ErgonomicActionButton(
                text = "▼ 下落",
                palette = palette,
                windowInfo = windowInfo,
                modifier = Modifier.weight(1f),
                onClick = onDown
            )
            ErgonomicActionButton(
                text = "▶ 右移",
                palette = palette,
                windowInfo = windowInfo,
                highlighted = highlightRight,
                modifier = Modifier.weight(1f),
                onClick = onRight
            )
        }
    }
}

/**
 * Unified "是否要继续上一局游戏？" Resume Prompt Dialog with inline Resume Policy selector.
 */
@Composable
fun ResumeGameDialog(
    gameTitle: String,
    summary: String,
    currentPolicy: ResumePolicy,
    palette: GameThemePalette,
    onPolicyChange: (ResumePolicy) -> Unit,
    onResume: () -> Unit,
    onStartNew: () -> Unit
) {
    var selectedPolicy by remember(currentPolicy) { mutableStateOf(currentPolicy) }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        val cardBg = if (palette.isDark) Color(0xFF1B264F) else Color(0xFFFFFAF5)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(cardBg)
                .border(1.5.dp, palette.surfaceBorder, RoundedCornerShape(26.dp))
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "💾", fontSize = 40.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "是否要继续上一局游戏？",
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "$gameTitle\n$summary",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    onPolicyChange(selectedPolicy)
                    onResume()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
            ) {
                Text(
                    text = "▶ 继续上一局残局",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    onPolicyChange(selectedPolicy)
                    onStartNew()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "🆕 放弃残局，开始新游戏",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "下次进入残局偏好：",
                fontSize = 12.sp,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ResumePolicy.entries.forEach { p ->
                    GlassChipButton(
                        text = p.label,
                        selected = selectedPolicy == p,
                        palette = palette,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            selectedPolicy = p
                            onPolicyChange(p)
                        }
                    )
                }
            }
        }
    }
}

/**
 * Open-Access Level Selector allowing the player to choose ANY level freely
 * WITHOUT losing or overwriting their latest frontier progress!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedLevelPickerSheet(
    title: String,
    currentPlayingLevel: Int,
    latestProgressLevel: Int,
    clearedLevels: Set<Int>,
    totalSelectableLevels: Int,
    palette: GameThemePalette,
    levelLabel: (Int) -> String = { "$it" },
    badgeForLevel: (Int) -> String? = { null },
    onSelectLevel: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (palette.isDark) Color(0xFF141D3D) else Color(0xFFFFF8F2)
    val count = maxOf(totalSelectableLevels, latestProgressLevel + 15)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$title · 自由选关",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "可任选任意关卡游玩，不会丢失最新进度（第 $latestProgressLevel 关）",
                        fontSize = 12.5.sp,
                        color = palette.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick jump straight back to latest progress
            if (currentPlayingLevel != latestProgressLevel) {
                Button(
                    onClick = {
                        onSelectLevel(latestProgressLevel)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
                ) {
                    Text(
                        text = "🚀 回到最新进度（第 $latestProgressLevel 关）",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(count) { idx ->
                    val lvl = idx + 1
                    val isCurrent = lvl == currentPlayingLevel
                    val isLatest = lvl == latestProgressLevel
                    val isCleared = lvl in clearedLevels
                    val extraBadge = badgeForLevel(lvl)

                    val bg = when {
                        isCurrent -> palette.accentPrimary
                        isLatest -> Color(0x44F59E0B)
                        isCleared -> Color(0x3310B981)
                        else -> palette.surfaceGlass
                    }
                    val borderCol = when {
                        isCurrent -> Color.White
                        isLatest -> Color(0xFFFBBF24)
                        isCleared -> Color(0xFF34D399)
                        else -> palette.surfaceBorder
                    }

                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .border(if (isCurrent || isLatest) 2.dp else 1.dp, borderCol, RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectLevel(lvl)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = levelLabel(lvl),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isCurrent) {
                                    if (palette.isDark) Color(0xFF0A1228) else Color.White
                                } else palette.textPrimary,
                                maxLines = 1
                            )
                            val sub = when {
                                isLatest -> "最新"
                                extraBadge != null -> extraBadge
                                isCleared -> "✓"
                                else -> null
                            }
                            if (sub != null) {
                                Text(
                                    text = sub,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isCurrent -> if (palette.isDark) Color(0xFF0A1228) else Color.White
                                        isLatest -> Color(0xFFFBBF24)
                                        isCleared -> Color(0xFF34D399)
                                        else -> Color(0xFFFDE047)
                                    },
                                    lineHeight = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
