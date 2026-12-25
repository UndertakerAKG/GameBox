package com.watersort.game.ota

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.BuildConfig
import com.watersort.game.importer.GamePackageManager
import com.watersort.game.ui.theme.GameThemePalette
import kotlinx.coroutines.launch
import java.io.File

/**
 * Self-contained App OTA Update card embedded inside Hub Global Settings:
 * Checks GitHub Releases (`UndertakerAKG/GameBox`), downloads the latest APK with progress,
 * and launches Android's official FileProvider overwrite installer (zero data loss).
 */
@Composable
fun AppOtaUpdateSection(
    palette: GameThemePalette,
    mirrorPrefix: String,
    onMirrorPrefixChange: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var checking by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<AppUpdateCheckResult?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var activeDownloadNode by remember { mutableStateOf("") }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var actionNotice by remember { mutableStateOf<String?>(null) }
    var noticeIsError by remember { mutableStateOf(false) }
    var showMirrorConfig by remember { mutableStateOf(false) }
    var mirrorDraft by remember(mirrorPrefix) { mutableStateOf(mirrorPrefix) }

    fun triggerInstall(file: File) {
        when (val res = OtaUpdateManager.launchApkInstaller(context, file)) {
            ApkInstallLaunchResult.Launched -> {
                noticeIsError = false
                actionNotice = "📦 已唤起系统安装器，直接点击「更新/安装」即可无损覆盖升级！"
            }
            ApkInstallLaunchResult.NeedsUnknownSourcesPermission -> {
                noticeIsError = false
                actionNotice = "🔐 已打开系统授权页，请允许「游戏盒子」安装应用后返回，再点一次「立即安装」。"
            }
            is ApkInstallLaunchResult.Error -> {
                noticeIsError = true
                actionNotice = "⚠️ ${res.message}"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surfaceGlass)
            .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "☁️ 应用本体 OTA 更新",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary
                )
                Text(
                    text = "当前版本：v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · GitCode 国内直连主线路",
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
            }
        }

        Button(
            enabled = !checking && !downloading,
            onClick = {
                checking = true
                actionNotice = null
                checkResult = null
                scope.launch {
                    val res = OtaUpdateManager.checkAppUpdate(
                        currentVersion = BuildConfig.VERSION_NAME,
                        mirrorPrefix = mirrorPrefix
                    )
                    checkResult = res
                    checking = false
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
        ) {
            if (checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.2.dp,
                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "正在自动测速检查最新版本…",
                    fontWeight = FontWeight.Bold,
                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                )
            } else {
                Text(
                    text = "🔄 检查应用更新（GitCode 国内直连）",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                )
            }
        }

        when (val res = checkResult) {
            is AppUpdateCheckResult.UpToDate -> {
                val via = if (res.sourceLabel.isNotBlank()) " · 线路：${res.sourceLabel}" else ""
                Text(
                    text = "🎉 当前已是最新版本（${res.latestTag}$via）",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF10B981)
                )
            }

            is AppUpdateCheckResult.Error -> {
                Text(
                    text = "⚠️ ${res.message}",
                    fontSize = 12.5.sp,
                    color = Color(0xFFEF4444)
                )
            }

            is AppUpdateCheckResult.UpdateAvailable -> {
                val rel = res.release
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.accentPrimary.copy(alpha = 0.14f))
                        .border(1.dp, palette.accentPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "🆕 发现新版本：${rel.tagName}（${GamePackageManager.formatFileSize(rel.apkSizeBytes)}）",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                    if (rel.releaseNotes.isNotBlank()) {
                        Text(
                            text = rel.releaseNotes.take(400),
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = palette.textSecondary
                        )
                    }

                    if (downloading) {
                        val progress = if (totalBytes > 0) {
                            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = palette.accentPrimary
                        )
                        Text(
                            text = buildString {
                                append("正在下载：${GamePackageManager.formatFileSize(downloadedBytes)} / ${GamePackageManager.formatFileSize(totalBytes)}")
                                if (activeDownloadNode.isNotBlank()) append("（$activeDownloadNode）")
                            },
                            fontSize = 12.sp,
                            color = palette.textSecondary
                        )
                    } else if (downloadedApk != null && downloadedApk!!.exists()) {
                        Button(
                            onClick = { triggerInstall(downloadedApk!!) },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                        ) {
                            Text(
                                text = "📦 安装已下载的 ${rel.tagName}",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                downloading = true
                                downloadedBytes = 0L
                                totalBytes = rel.apkSizeBytes
                                actionNotice = null
                                scope.launch {
                                    val dlRes = OtaUpdateManager.downloadApk(
                                        context = context,
                                        release = rel,
                                        mirrorPrefix = mirrorPrefix,
                                        onProgress = { dl, tot, node ->
                                            downloadedBytes = dl
                                            totalBytes = tot
                                            activeDownloadNode = node
                                        }
                                    )
                                    downloading = false
                                    dlRes.onSuccess { file ->
                                        downloadedApk = file
                                        triggerInstall(file)
                                    }.onFailure { err ->
                                        noticeIsError = true
                                        actionNotice = "⚠️ 下载失败：${err.message ?: "网络异常"}（可尝试在下方配置加速镜像）"
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                        ) {
                            Text(
                                text = "⬇ 立即下载并更新至 ${rel.tagName}",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            null -> Unit
        }

        if (!actionNotice.isNullOrBlank()) {
            Text(
                text = actionNotice!!,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (noticeIsError) Color(0xFFEF4444) else palette.textPrimary
            )
        }

        // Optional GitHub Mirror / Proxy Acceleration Prefix
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showMirrorConfig = !showMirrorConfig }
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (mirrorPrefix.isBlank()) "🌐 更新线路（优先 GitCode 国内直连，CDN/GitHub 兜底）" else "🌐 已优先使用自定义镜像",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textSecondary
            )
            Text(
                text = if (showMirrorConfig) "收起 ▲" else "设置 ▼",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = palette.accentPrimary
            )
        }

        AnimatedVisibility(visible = showMirrorConfig) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = mirrorDraft,
                    onValueChange = { mirrorDraft = it },
                    placeholder = { Text("留空直连，或填入加速前缀如 https://gh-proxy.com/", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedBorderColor = palette.accentPrimary,
                        unfocusedBorderColor = palette.surfaceBorder
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            mirrorDraft = ""
                            onMirrorPrefixChange("")
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("恢复直连", color = palette.textPrimary, fontSize = 13.sp)
                    }
                    Button(
                        onClick = { onMirrorPrefixChange(mirrorDraft.trim()) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
                    ) {
                        Text(
                            text = "保存镜像",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                        )
                    }
                }
            }
        }
    }
}
