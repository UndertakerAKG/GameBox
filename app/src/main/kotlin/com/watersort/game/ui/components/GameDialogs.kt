package com.watersort.game.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.watersort.game.engine.AppThemeStyle
import com.watersort.game.engine.Bottle
import com.watersort.game.engine.BottleSkin
import com.watersort.game.engine.LevelGenerator
import com.watersort.game.engine.WaterColor
import com.watersort.game.ui.theme.GameThemePalette
import com.watersort.game.ui.theme.paletteFor

@Composable
fun VictoryDialog(
    levelNumber: Int,
    moves: Int,
    parMoves: Int,
    stars: Int,
    palette: GameThemePalette,
    onReplay: () -> Unit,
    onNextLevel: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        val cardBg = if (palette.isDark) Color(0xFF1B264F) else Color(0xFFFFFAF5)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(cardBg)
                .border(1.5.dp, palette.surfaceBorder, RoundedCornerShape(28.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "🎉 完美通关！",
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "第 $levelNumber 关已完成",
                fontSize = 15.sp,
                color = palette.textSecondary
            )

            Spacer(modifier = Modifier.height(18.dp))

            // 1-3 Stars display
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 1..3) {
                    val lit = i <= stars
                    Text(
                        text = if (lit) "★" else "☆",
                        fontSize = if (i == 2) 48.sp else 38.sp,
                        color = if (lit) Color(0xFFFFD166) else palette.textSecondary.copy(alpha = 0.35f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Move stats pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surfaceGlass)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("步数", fontSize = 12.sp, color = palette.textSecondary)
                    Text(
                        "$moves",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("参考步数", fontSize = 12.sp, color = palette.textSecondary)
                    Text(
                        "$parMoves",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.accentPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onNextLevel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
            ) {
                Text(
                    text = "挑战第 ${levelNumber + 1} 关  →",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onReplay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "重玩本关",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LevelSelectorSheet(
    currentLevel: Int,
    maxUnlockedLevel: Int,
    levelStars: Map<Int, Int>,
    palette: GameThemePalette,
    onSelectLevel: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (palette.isDark) Color(0xFF141D3D) else Color(0xFFFFF8F2)
    val totalShown = maxOf(maxUnlockedLevel + 30, 100)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "自由选关",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = "可任选任意关卡游玩，不会丢失最新进度（第 $maxUnlockedLevel 关）· 每 5 关为盲盒",
                fontSize = 12.5.sp,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (currentLevel != maxUnlockedLevel) {
                Button(
                    onClick = {
                        onSelectLevel(maxUnlockedLevel)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
                ) {
                    Text(
                        text = "🚀 回到最新进度（第 $maxUnlockedLevel 关）",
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
                    .height(360.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(totalShown) { idx ->
                    val lvl = idx + 1
                    val isLatest = lvl == maxUnlockedLevel
                    val isCurrent = lvl == currentLevel
                    val stars = levelStars[lvl] ?: 0
                    val isMystery = LevelGenerator.isMysteryLevel(lvl)

                    val bgColor = when {
                        isCurrent -> palette.accentPrimary
                        isLatest -> Color(0x44F59E0B)
                        stars > 0 -> Color(0x3310B981)
                        else -> palette.surfaceGlass
                    }
                    val borderColor = when {
                        isCurrent -> Color.White.copy(alpha = 0.85f)
                        isLatest -> Color(0xFFFBBF24)
                        isMystery -> Color(0xFFFDE047)
                        stars > 0 -> Color(0xFF34D399)
                        else -> palette.surfaceBorder
                    }

                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bgColor)
                            .border(if (isCurrent || isLatest) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectLevel(lvl)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$lvl",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isCurrent) {
                                    if (palette.isDark) Color(0xFF0A1228) else Color.White
                                } else palette.textPrimary
                            )
                            when {
                                isLatest -> Text(
                                    text = "最新",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrent) Color.White else Color(0xFFFBBF24),
                                    lineHeight = 10.sp
                                )
                                stars > 0 -> Text(
                                    text = "★".repeat(stars),
                                    fontSize = 9.sp,
                                    color = if (isCurrent) Color(0xFFFFF59D) else Color(0xFFFFD166),
                                    lineHeight = 10.sp
                                )
                                isMystery -> Text(
                                    text = "盲盒",
                                    fontSize = 9.sp,
                                    color = if (isCurrent) Color.White else Color(0xFFFBBF24),
                                    lineHeight = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    colorblindSymbols: Boolean,
    bottleSkin: BottleSkin,
    themeStyle: AppThemeStyle,
    palette: GameThemePalette,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleColorblind: (Boolean) -> Unit,
    onSelectSkin: (BottleSkin) -> Unit,
    onSelectTheme: (AppThemeStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (palette.isDark) Color(0xFF141D3D) else Color(0xFFFFF8F2)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "设置与个性化",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )

            // Switches
            SettingSwitchRow(
                title = "倒水音效",
                subtitle = "清脆玻璃声与流水声",
                checked = soundEnabled,
                palette = palette,
                onCheckedChange = onToggleSound
            )
            SettingSwitchRow(
                title = "震动反馈",
                subtitle = "轻触瓶身与通关触感",
                checked = hapticsEnabled,
                palette = palette,
                onCheckedChange = onToggleHaptics
            )
            SettingSwitchRow(
                title = "色盲/图案辅助",
                subtitle = "在每种颜色水上显示独特符号",
                checked = colorblindSymbols,
                palette = palette,
                onCheckedChange = onToggleColorblind
            )

            // Bottle Skins with live mini previews!
            Text(
                text = "瓶身造型",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            val previewBottle = Bottle(
                id = 0,
                layers = listOf(WaterColor.AZURE, WaterColor.EMERALD, WaterColor.SUNSHINE)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BottleSkin.entries.forEach { skin ->
                    val selected = skin == bottleSkin
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) palette.accentPrimary.copy(alpha = 0.2f) else palette.surfaceGlass)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) palette.accentPrimary else palette.surfaceBorder,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectSkin(skin) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Canvas(modifier = Modifier.size(width = 36.dp, height = 70.dp)) {
                            drawBottleArtwork(
                                bottle = previewBottle,
                                skin = skin,
                                palette = palette,
                                showSymbols = false,
                                wavePhase = 0f,
                                isSelected = false,
                                hintHighlightColor = null,
                                corkProgress = 0f
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = skin.displayName,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = palette.textPrimary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Background themes
            Text(
                text = "背景主题",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppThemeStyle.entries.forEach { style ->
                    val selected = style == themeStyle
                    val p = paletteFor(style)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) palette.accentPrimary.copy(alpha = 0.2f) else palette.surfaceGlass)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) palette.accentPrimary else palette.surfaceBorder,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectTheme(style) }
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(p.backgroundTop, p.backgroundMid, p.accentPrimary)
                                    )
                                )
                                .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = style.displayName,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: GameThemePalette,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surfaceGlass)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = palette.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accentPrimary
            )
        )
    }
}
