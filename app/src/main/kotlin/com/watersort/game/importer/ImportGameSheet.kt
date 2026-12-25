package com.watersort.game.importer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.hub.AdaptiveWindowInfo
import com.watersort.game.ui.theme.GameThemePalette

/**
 * Bottom sheet for importing offline game packages (`.zip`, `.gamebox`, `.html`),
 * trying the built-in sample importable package, reading the package format spec,
 * and managing/deleting already imported games.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportGameSheet(
    importedGames: List<ImportedGameRecord>,
    statusMessage: String?,
    statusIsError: Boolean,
    palette: GameThemePalette,
    windowInfo: AdaptiveWindowInfo,
    onPickFileToImport: () -> Unit,
    onImportBuiltInSample: () -> Unit,
    onPlayImported: (String) -> Unit,
    onDeleteImported: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (palette.isDark) Color(0xFF141D3D) else Color(0xFFFFF8F2)
    var showFormatGuide by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "📦 自行导入离线小游戏",
                fontSize = if (windowInfo.seniorMode) 22.sp else 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary
            )
            Text(
                text = "无需重新安装 App！直接选择手机里的 .zip / .gamebox 游戏包或单文件 .html 小游戏，即可离线加入合集大厅。",
                fontSize = if (windowInfo.seniorMode) 14.sp else 13.sp,
                lineHeight = 20.sp,
                color = palette.textSecondary
            )

            if (!statusMessage.isNullOrBlank()) {
                val bannerBg = if (statusIsError) Color(0x33EF4444) else Color(0x3310B981)
                val bannerBorder = if (statusIsError) Color(0xCCEF4444) else Color(0xCC10B981)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(bannerBg)
                        .border(1.2.dp, bannerBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = statusMessage,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
            }

            // Primary action: Pick file via Android SAF
            Button(
                onClick = onPickFileToImport,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (windowInfo.seniorMode) 58.dp else 52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
            ) {
                Text(
                    text = "📂 选择文件导入 (.zip / .gamebox / .html)",
                    fontSize = if (windowInfo.seniorMode) 16.sp else 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                )
            }

            // Secondary 1-tap sample import so users can verify the feature right away
            OutlinedButton(
                onClick = onImportBuiltInSample,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (windowInfo.seniorMode) 52.dp else 46.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "🎁 一键体验：导入示例游戏「霓虹打砖块」",
                    fontSize = if (windowInfo.seniorMode) 15.sp else 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }

            // Imported Games Management List
            if (importedGames.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "🗂️ 已导入的游戏（${importedGames.size} 款）",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )

                importedGames.forEach { rec ->
                    val startColor = ImportedGameRecord.parseHexColor(rec.accentStartHex, Color(0xFF0EA5E9))
                    val endColor = ImportedGameRecord.parseHexColor(rec.accentEndHex, Color(0xFF6366F1))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.surfaceGlass)
                            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Brush.linearGradient(listOf(startColor, endColor))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = rec.iconEmoji, fontSize = 23.sp)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.title,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "v${rec.version} · ${GamePackageManager.formatFileSize(rec.packageSizeBytes)}",
                                    fontSize = 12.sp,
                                    color = palette.textSecondary,
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.accentPrimary)
                                    .clickable {
                                        onDismiss()
                                        onPlayImported(rec.id)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "开玩",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x33EF4444))
                                    .border(1.dp, Color(0x88EF4444), RoundedCornerShape(10.dp))
                                    .clickable {
                                        pendingDeleteId = if (pendingDeleteId == rec.id) null else rec.id
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "🗑",
                                    fontSize = 13.sp,
                                    color = palette.textPrimary
                                )
                            }
                        }

                        AnimatedVisibility(visible = pendingDeleteId == rec.id) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x28EF4444))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "确认移除此游戏包？（重新导入同 ID 可恢复成绩）",
                                    fontSize = 12.sp,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFFEF4444))
                                        .clickable {
                                            pendingDeleteId = null
                                            onDeleteImported(rec.id)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "确认删除",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Format Specification Guide
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceGlass)
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(14.dp))
                    .clickable { showFormatGuide = !showFormatGuide }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "📖 游戏包格式说明与扩展接口",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = if (showFormatGuide) "收起 ▲" else "展开 ▼",
                    fontSize = 12.5.sp,
                    color = palette.accentPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            AnimatedVisibility(visible = showFormatGuide) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceGlass)
                        .border(1.dp, palette.surfaceBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "方式一：单文件 .html（最简单）",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "直接导入任意自包含的 HTML5 小游戏文件，自动读取 <title> 作为名称；也可用 <script type=\"application/json\" id=\"gamebox-manifest\"> 声明图标、配色和玩法说明。",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = palette.textSecondary
                    )

                    Text(
                        text = "方式二：.zip / .gamebox 游戏包（推荐）",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "将 index.html、本地图片/脚本以及可选的 manifest.json 打包成 .zip 即可。同 id 再次导入会自动覆盖升级且保留原最高分与残局！",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = palette.textSecondary
                    )

                    Text(
                        text = """
                        {
                          "id": "my_game",
                          "title": "我的小游戏",
                          "subtitle": "一句话介绍",
                          "version": "1.0.0",
                          "iconEmoji": "🚀",
                          "entry": "index.html"
                        }
                        """.trimIndent(),
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 16.sp,
                        color = palette.accentPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x22000000))
                            .padding(10.dp)
                    )

                    Text(
                        text = "原生增强桥接：window.GameBoxBridge",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "• saveBestScore(score) / getBestScore()：保存最高分\n" +
                            "• saveState(summary, json) / loadState()：支持残局续玩\n" +
                            "• playSound('select'|'merge'|'win'|'lose')：调用原生音效震动\n" +
                            "• getGameInfo()：读取当前主题与适老大按键挡位",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}
