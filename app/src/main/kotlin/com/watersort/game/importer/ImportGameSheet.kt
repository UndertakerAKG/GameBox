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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.watersort.game.hub.GlassChipButton
import com.watersort.game.ota.OtaUpdateManager
import com.watersort.game.ota.OtaVersionComparator
import com.watersort.game.ota.PluginCatalogResult
import com.watersort.game.ota.RemotePluginEntry
import com.watersort.game.ui.theme.GameThemePalette
import kotlinx.coroutines.launch

/**
 * Dual-mode Plugin Hub Bottom Sheet:
 * - Tab 0 (`☁️ 在线游戏库`): OTA plugin store fetching `plugins/catalog.json` from GitHub/CDN
 *   for 1-tap hot-download & hot-upgrade of native `.gbplugin` / offline games (no APK reinstall!)
 * - Tab 1 (`📂 本地导入与管理`): SAF local file import, 1-tap built-in native sample, delete/manage,
 *   and developer plugin contract guide.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportGameSheet(
    importedGames: List<ImportedGameRecord>,
    packageManager: GamePackageManager,
    otaMirrorPrefix: String,
    statusMessage: String?,
    statusIsError: Boolean,
    palette: GameThemePalette,
    windowInfo: AdaptiveWindowInfo,
    onPickFileToImport: () -> Unit,
    onImportBuiltInSample: () -> Unit,
    onOnlinePluginInstalled: (GameImportResult) -> Unit,
    onPlayImported: (String) -> Unit,
    onDeleteImported: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (palette.isDark) Color(0xFF141D3D) else Color(0xFFFFF8F2)
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Online OTA Store, 1 = Local Import & Manage
    var showFormatGuide by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    // Online OTA Plugin Store state
    var loadingCatalog by remember { mutableStateOf(false) }
    var catalogResult by remember { mutableStateOf<PluginCatalogResult?>(null) }
    var downloadingPluginId by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableLongStateOf(0L) }
    var downloadTotal by remember { mutableLongStateOf(0L) }

    fun refreshCatalog() {
        loadingCatalog = true
        scope.launch {
            catalogResult = OtaUpdateManager.fetchPluginCatalog(otaMirrorPrefix)
            loadingCatalog = false
        }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 0 && catalogResult == null && !loadingCatalog) {
            refreshCatalog()
        }
    }

    val installedById = remember(importedGames) {
        importedGames.associateBy { it.id }
    }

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
                text = "⚡ 游戏插件中心（免重装扩展）",
                fontSize = if (windowInfo.seniorMode) 21.sp else 19.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary
            )

            // 2-tab switcher: Online OTA Catalog vs Local File Import
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChipButton(
                    text = "☁️ 在线游戏库 (OTA)",
                    selected = selectedTab == 0,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 0 }
                )
                GlassChipButton(
                    text = "📂 本地导入 (${importedGames.size})",
                    selected = selectedTab == 1,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 1 }
                )
            }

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

            if (selectedTab == 0) {
                // ---- TAB 0: ONLINE OTA PLUGIN STORE ----
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val srcHint = (catalogResult as? PluginCatalogResult.Success)?.let {
                        val visibleCount = it.plugins.count { p -> GamePackageManager.builtInGameIdFor(p.id, p.title) == null }
                        "源：${it.sourceLabel} · 可扩展 $visibleCount 款（已内置游戏自动隐藏）"
                    } ?: "免重装 App，一键下载/升级新游戏"
                    Text(
                        text = srcHint,
                        fontSize = 12.5.sp,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceGlass)
                            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
                            .clickable(enabled = !loadingCatalog) { refreshCatalog() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (loadingCatalog) "刷新中…" else "🔄 刷新",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentPrimary
                        )
                    }
                }

                if (loadingCatalog) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = palette.accentPrimary)
                        Text(
                            text = "正在连接在线游戏库…",
                            fontSize = 13.5.sp,
                            color = palette.textSecondary
                        )
                    }
                } else {
                    when (val res = catalogResult) {
                        is PluginCatalogResult.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.surfaceGlass)
                                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(16.dp))
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("📡 暂时无法获取在线列表", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                Text(res.message, fontSize = 12.5.sp, color = palette.textSecondary)
                                Text(
                                    text = "提示：可在大厅右上角「⚙ 全局设置」配置加速镜像，或切到「本地导入」一键体验内置原生插件！",
                                    fontSize = 12.sp,
                                    color = palette.accentPrimary
                                )
                                OutlinedButton(onClick = { refreshCatalog() }, shape = RoundedCornerShape(12.dp)) {
                                    Text("重试拉取", color = palette.textPrimary)
                                }
                            }
                        }

                        is PluginCatalogResult.Success -> {
                            val externalPlugins = res.plugins.filter { entry ->
                                GamePackageManager.builtInGameIdFor(entry.id, entry.title) == null
                            }
                            externalPlugins.forEach { entry ->
                                val local = installedById[entry.internalGameId]
                                val hasUpdate = local != null && OtaVersionComparator.isNewer(entry.version, local.version)
                                val isDownloadingThis = downloadingPluginId == entry.id
                                RemotePluginCard(
                                    entry = entry,
                                    localRecord = local,
                                    hasUpdate = hasUpdate,
                                    isDownloading = isDownloadingThis,
                                    anyDownloading = downloadingPluginId != null,
                                    downloadedBytes = downloadProgress,
                                    totalBytes = downloadTotal,
                                    palette = palette,
                                    onDownloadOrUpgrade = {
                                        downloadingPluginId = entry.id
                                        downloadProgress = 0L
                                        downloadTotal = entry.sizeBytes
                                        scope.launch {
                                            val installRes = OtaUpdateManager.downloadAndInstallPlugin(
                                                packageManager = packageManager,
                                                entry = entry,
                                                mirrorPrefix = otaMirrorPrefix,
                                                onProgress = { dl, tot ->
                                                    downloadProgress = dl
                                                    downloadTotal = tot
                                                }
                                            )
                                            downloadingPluginId = null
                                            onOnlinePluginInstalled(installRes)
                                        }
                                    },
                                    onPlay = {
                                        onDismiss()
                                        onPlayImported(entry.internalGameId)
                                    }
                                )
                            }
                        }

                        null -> Unit
                    }
                }
            } else {
                // ---- TAB 1: LOCAL FILE IMPORT & MANAGEMENT ----
                Text(
                    text = "无需重新安装 App！直接选择纯原生 Kotlin/Compose 插件包（.gbplugin / .zip），通过内存 DEX 类加载器原生流畅运行（同时兼容离线 .html 游戏包）。",
                    fontSize = if (windowInfo.seniorMode) 14.sp else 13.sp,
                    lineHeight = 20.sp,
                    color = palette.textSecondary
                )

                Button(
                    onClick = onPickFileToImport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (windowInfo.seniorMode) 58.dp else 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
                ) {
                    Text(
                        text = "📂 选择本地文件导入 (.gbplugin / .zip / .html)",
                        fontSize = if (windowInfo.seniorMode) 15.5.sp else 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                    )
                }

                OutlinedButton(
                    onClick = onImportBuiltInSample,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (windowInfo.seniorMode) 52.dp else 46.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = "🚀 一键离线体验：导入原生 Kotlin 插件「星际战机」",
                        fontSize = if (windowInfo.seniorMode) 14.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }

                if (importedGames.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "🗂️ 已安装的游戏插件（${importedGames.size} 款）",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )

                    importedGames.forEach { rec ->
                        val startColor = ImportedGameRecord.parseHexColor(rec.accentStartHex, Color(0xFF6366F1))
                        val endColor = ImportedGameRecord.parseHexColor(rec.accentEndHex, Color(0xFFEC4899))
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
                                    Text(text = "🗑", fontSize = 13.sp, color = palette.textPrimary)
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
                        text = "📖 原生插件开发与打包规范",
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
                            text = "⚡ 原生 Kotlin / Jetpack Compose 插件 (.gbplugin)",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "实现 :plugin-api 模块的 NativeGamePlugin 接口并编译出仅含插件自身类的 classes.dex，与 plugin.json 一起打包成 .gbplugin。宿主通过 InMemoryDexClassLoader 原生执行，零 WebView 开销、同 ID 覆盖更新不丢存档！",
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
                    }
                }
            }
        }
    }
}

@Composable
private fun RemotePluginCard(
    entry: RemotePluginEntry,
    localRecord: ImportedGameRecord?,
    hasUpdate: Boolean,
    isDownloading: Boolean,
    anyDownloading: Boolean,
    downloadedBytes: Long,
    totalBytes: Long,
    palette: GameThemePalette,
    onDownloadOrUpgrade: () -> Unit,
    onPlay: () -> Unit
) {
    val startColor = ImportedGameRecord.parseHexColor(entry.accentStartHex, Color(0xFF6366F1))
    val endColor = ImportedGameRecord.parseHexColor(entry.accentEndHex, Color(0xFFEC4899))
    val isNative = entry.runtimeType == GameRuntimeType.NATIVE_DEX

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surfaceGlass)
            .border(1.1.dp, palette.surfaceBorder, RoundedCornerShape(18.dp))
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(startColor, endColor))),
                contentAlignment = Alignment.Center
            ) {
                Text(text = entry.iconEmoji, fontSize = 25.sp)
            }
            Spacer(modifier = Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.title,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isNative) "⚡原生" else "HTML5",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isNative) Color(0xFF8B5CF6) else Color(0xFF0EA5E9))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Text(
                    text = entry.subtitle,
                    fontSize = 12.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("v${entry.version}")
                        if (entry.sizeBytes > 0) append(" · ${GamePackageManager.formatFileSize(entry.sizeBytes)}")
                        if (localRecord != null && !hasUpdate) append(" · 已安装最新")
                        else if (localRecord != null && hasUpdate) append(" · 本机 v${localRecord.version}")
                    },
                    fontSize = 11.5.sp,
                    color = if (hasUpdate) Color(0xFFF59E0B) else palette.textSecondary,
                    fontWeight = if (hasUpdate) FontWeight.Bold else FontWeight.Normal
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            when {
                isDownloading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.6.dp,
                        color = palette.accentPrimary
                    )
                }
                localRecord != null && !hasUpdate -> {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF10B981))
                            .clickable(onClick = onPlay)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "▶ 开玩",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
                else -> {
                    val btnBg = if (hasUpdate) Color(0xFFF59E0B) else palette.accentPrimary
                    val btnFg = if (hasUpdate || !palette.isDark) Color.White else Color(0xFF0A1228)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (anyDownloading) btnBg.copy(alpha = 0.4f) else btnBg)
                            .clickable(enabled = !anyDownloading, onClick = onDownloadOrUpgrade)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = if (hasUpdate) "⬆ 升级" else "⬇ 下载",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = btnFg
                        )
                    }
                }
            }
        }

        if (entry.changelog.isNotBlank()) {
            Text(
                text = entry.changelog,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = palette.textSecondary
            )
        }

        if (isDownloading) {
            val pct = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(
                progress = { pct },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = palette.accentPrimary
            )
        }
    }
}
