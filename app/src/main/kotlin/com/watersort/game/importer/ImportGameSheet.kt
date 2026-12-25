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
                text = "⚡ 导入原生游戏插件",
                fontSize = if (windowInfo.seniorMode) 22.sp else 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary
            )
            Text(
                text = "无需重新安装 App！直接选择编译好的纯原生 Kotlin/Compose 插件包（.gbplugin / .zip），通过内存 DEX 类加载器原生流畅运行（同时兼容离线 .html 游戏包）。",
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
                    text = "📂 选择插件包导入 (.gbplugin / .zip)",
                    fontSize = if (windowInfo.seniorMode) 16.sp else 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                )
            }

            // Secondary 1-tap sample import so users can verify native Kotlin/Compose loading right away
            OutlinedButton(
                onClick = onImportBuiltInSample,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (windowInfo.seniorMode) 52.dp else 46.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "🚀 一键体验：导入原生 Kotlin 插件「星际战机」",
                    fontSize = if (windowInfo.seniorMode) 14.5.sp else 13.5.sp,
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
                                val runtimeTag = if (rec.runtimeType == GameRuntimeType.NATIVE_DEX) "⚡原生" else "HTML5"
                                Text(
                                    text = "$runtimeTag · v${rec.version} · ${GamePackageManager.formatFileSize(rec.packageSizeBytes)}",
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
                        text = "⚡ 原生 Kotlin / Jetpack Compose 插件 (.gbplugin / .zip)",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "实现 :plugin-api 模块的 NativeGamePlugin 接口并编译出仅含插件自身类的 classes.dex，与 plugin.json 一起打包成 .gbplugin（标准 ZIP）。宿主通过 InMemoryDexClassLoader 原生执行，零 WebView 开销、同 ID 覆盖更新不丢存档！",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = palette.textSecondary
                    )

                    Text(
                        text = """
                        {
                          "id": "space_shooter_native",
                          "title": "星际战机",
                          "version": "1.0.0",
                          "iconEmoji": "🚀",
                          "entryClass": "com.gamebox.plugin.spaceshooter.SpaceShooterPlugin",
                          "dexFile": "classes.dex",
                          "minApiVersion": 1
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
                        text = "宿主原生能力接口：PluginHostBridge",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "• Content(host: PluginHostBridge)：直接编写纯原生 Jetpack Compose UI 与 Canvas\n" +
                            "• host.playSound(...)：调用原生 PCM 音效与震动\n" +
                            "• host.saveBestScore() / saveSnapshot()：同步最高分与残局续玩弹窗\n" +
                            "• host.controlSize / themeColors：自动适配 4 挡适老化按键与全局主题",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}
