package com.jaben.jtv.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import com.jaben.jtv.data.TvSoundEffectManager
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jaben.jtv.data.AppCacheCleaner
import com.jaben.jtv.data.AppUpdateChecker
import com.jaben.jtv.data.UpdateChannel
import com.jaben.jtv.data.UpdateCheckResult
import com.jaben.jtv.ui.components.TvActionButton
import com.jaben.jtv.ui.components.TvFocusBorderColor
import com.jaben.jtv.ui.components.TvSingleLineText
import com.jaben.jtv.ui.components.TvSurfaceDark
import androidx.compose.foundation.shape.CircleShape
import com.jaben.jtv.data.TvThemeManager
import com.jaben.jtv.data.TvThemePreset
import com.jaben.jtv.ui.components.TvSurfaceElevated
import com.jaben.jtv.ui.components.TvTextPrimary
import com.jaben.jtv.ui.components.TvTextSecondary
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalConfiguration

@Composable
fun TvAppSettingsDialog(
    lanUrl: String,
    blockAdultContent: Boolean = true,
    onToggleBlockAdultContent: (Boolean) -> Unit = {},
    onOpenSkipSettings: () -> Unit,
    onUpdateFound: (UpdateCheckResult.UpdateAvailable) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentVersion = remember { AppUpdateChecker.getCurrentVersionName(context) }
    val channel = remember { AppUpdateChecker.getSelectedChannel(context) }
    var muteCurrentVersion by remember { mutableStateOf(AppUpdateChecker.isCurrentVersionMuted(context)) }
    var muteAllUpdates by remember { mutableStateOf(AppUpdateChecker.isUpdatePermanentlyMuted(context)) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf("") }
    var cacheBytes by remember { mutableLongStateOf(AppCacheCleaner.calculateCacheSizeBytes(context)) }
    var isCleaningCache by remember { mutableStateOf(false) }

    val checkBtnFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { checkBtnFocus.requestFocus() }
    }

    val maxSettingsHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(540.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 640.dp)
                .heightIn(max = maxSettingsHeight)
                .clip(RoundedCornerShape(18.dp))
                .background(TvSurfaceDark)
                .border(1.5.dp, TvFocusBorderColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvSingleLineText(
                    text = "JTV 设置 · v$currentVersion",
                    color = TvTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                TvActionButton(
                    text = "关闭",
                    icon = Icons.Rounded.Close,
                    fontSize = 14.sp,
                    onClick = onDismiss
                )
            }

            // 1. 版本更新（置顶）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TvSurfaceElevated)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvSingleLineText(
                        text = "版本更新",
                        color = TvTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (updateStatusText.isNotBlank()) {
                        TvSingleLineText(
                            text = updateStatusText,
                            color = TvFocusBorderColor,
                            fontSize = 13.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvActionButton(
                        text = if (isCheckingUpdate) "检查中..." else "检查更新",
                        icon = Icons.Rounded.SystemUpdate,
                        accent = true,
                        enabled = !isCheckingUpdate,
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                        focusRequester = checkBtnFocus,
                        onClick = {
                            scope.launch {
                                isCheckingUpdate = true
                                updateStatusText = "正在连接 GitHub..."
                                when (val res = AppUpdateChecker.checkLatestRelease(context, channel, respectIgnored = false)) {
                                    is UpdateCheckResult.UpdateAvailable -> {
                                        updateStatusText = "发现新版本 v${res.latestVersion}"
                                        onUpdateFound(res)
                                    }
                                    is UpdateCheckResult.UpToDate -> {
                                        updateStatusText = "已是最新版本 (v${res.currentVersion})"
                                    }
                                    is UpdateCheckResult.Error -> {
                                        updateStatusText = "检查失败：${res.message}"
                                    }
                                }
                                isCheckingUpdate = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = if (muteCurrentVersion) "本版免提醒：开" else "本版免提醒：关",
                        selected = muteCurrentVersion,
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                        onClick = {
                            val next = !muteCurrentVersion
                            muteCurrentVersion = next
                            AppUpdateChecker.setCurrentVersionMuted(context, next)
                            updateStatusText = if (next) "当前 v$currentVersion 不再自动提醒" else "已恢复当前版本更新提醒"
                        },
                        modifier = Modifier.weight(1.15f)
                    )
                    TvActionButton(
                        text = if (muteAllUpdates) "永久屏蔽：开" else "永久屏蔽：关",
                        selected = muteAllUpdates,
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                        onClick = {
                            val next = !muteAllUpdates
                            muteAllUpdates = next
                            AppUpdateChecker.setUpdatePermanentlyMuted(context, next)
                            updateStatusText = if (next) "已永久关闭自动更新弹窗" else "已恢复自动更新检查"
                        },
                        modifier = Modifier.weight(1.05f)
                    )
                }
            }

            // 2. 片头片尾、音效与成人内容屏蔽（第二行）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val soundOn = TvSoundEffectManager.enabled
                TvActionButton(
                    text = "片头片尾与解码设置",
                    icon = Icons.Rounded.Tune,
                    fontSize = 13.5.sp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                    onClick = {
                        onDismiss()
                        onOpenSkipSettings()
                    },
                    modifier = Modifier.weight(1.18f)
                )
                TvActionButton(
                    text = if (soundOn) "音效：开启" else "音效：关闭",
                    icon = if (soundOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    selected = soundOn,
                    fontSize = 13.5.sp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                    onClick = { TvSoundEffectManager.setEnabled(context, !soundOn) },
                    modifier = Modifier.weight(0.86f)
                )
                TvActionButton(
                    text = if (blockAdultContent) "屏蔽成人：开启" else "屏蔽成人：关闭",
                    icon = if (blockAdultContent) Icons.Rounded.VerifiedUser else Icons.Rounded.Block,
                    selected = blockAdultContent,
                    accent = blockAdultContent,
                    fontSize = 13.5.sp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                    onClick = { onToggleBlockAdultContent(!blockAdultContent) },
                    modifier = Modifier.weight(1.06f)
                )
            }

            // 3. 主题与外观（支持根据日落时间自动切换明暗主题 + 多色系）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TvSurfaceElevated)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val autoSunset = TvThemeManager.autoSunsetEnabled
                val activePreset = TvThemeManager.activePreset
                val (sunriseMin, sunsetMin) = TvThemeManager.sunriseSunsetMinutes()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvSingleLineText(
                        text = "主题与外观",
                        color = TvTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    TvSingleLineText(
                        text = if (autoSunset) {
                            "日出 ${TvThemeManager.formatMinutes(sunriseMin)} / 日落 ${TvThemeManager.formatMinutes(sunsetMin)} · 当前「${activePreset.displayName}」"
                        } else {
                            "手动模式 · 当前「${activePreset.displayName}」"
                        },
                        color = TvFocusBorderColor,
                        fontSize = 12.sp
                    )
                }
                TvActionButton(
                    text = if (autoSunset) "根据日落时间自动设置明暗主题：开启" else "根据日落时间自动设置明暗主题：关闭",
                    selected = autoSunset,
                    accent = autoSunset,
                    fontSize = 14.sp,
                    onClick = { TvThemeManager.setAutoSunsetEnabled(context, !autoSunset) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (autoSunset) {
                    TvSingleLineText(
                        text = "日间亮色主题（日出后自动启用）",
                        color = TvTextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TvThemePreset.lightPresets.forEach { preset ->
                            val isSel = TvThemeManager.lightPreset == preset
                            TvActionButton(
                                text = preset.displayName,
                                selected = isSel,
                                fontSize = 13.sp,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
                                onClick = { TvThemeManager.setLightPreset(context, preset) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    TvSingleLineText(
                        text = "夜间暗色主题（日落后自动启用）",
                        color = TvTextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TvThemePreset.darkPresets.forEach { preset ->
                            val isSel = TvThemeManager.darkPreset == preset
                            TvActionButton(
                                text = preset.displayName,
                                selected = isSel,
                                fontSize = 13.sp,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
                                onClick = { TvThemeManager.setDarkPreset(context, preset) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    TvSingleLineText(
                        text = "选择当前主题（暗色系）",
                        color = TvTextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TvThemePreset.darkPresets.forEach { preset ->
                            val isSel = TvThemeManager.manualPreset == preset
                            TvActionButton(
                                text = preset.displayName,
                                selected = isSel,
                                fontSize = 13.sp,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
                                onClick = { TvThemeManager.setManualPreset(context, preset) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    TvSingleLineText(
                        text = "选择当前主题（亮色系）",
                        color = TvTextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TvThemePreset.lightPresets.forEach { preset ->
                            val isSel = TvThemeManager.manualPreset == preset
                            TvActionButton(
                                text = preset.displayName,
                                selected = isSel,
                                fontSize = 13.sp,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp),
                                onClick = { TvThemeManager.setManualPreset(context, preset) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 5. 底部通栏大按钮：清理缓存
            val cacheMb = String.format(java.util.Locale.US, "%.1f MB", cacheBytes / (1024f * 1024f))
            TvActionButton(
                text = if (isCleaningCache) "正在清理缓存..." else "清理缓存 ($cacheMb)",
                icon = Icons.Rounded.CleaningServices,
                enabled = !isCleaningCache,
                fontSize = 15.sp,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                onClick = {
                    scope.launch {
                        isCleaningCache = true
                        val freed = AppCacheCleaner.clearAllCache(context)
                        cacheBytes = AppCacheCleaner.calculateCacheSizeBytes(context)
                        isCleaningCache = false
                        Toast.makeText(
                            context,
                            "已清理 ${String.format(java.util.Locale.US, "%.1f", freed / (1024f * 1024f))} MB 缓存",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun TvUpdatePromptDialog(
    updateInfo: UpdateCheckResult.UpdateAvailable,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val updateBtnFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { updateBtnFocus.requestFocus() }
    }

    val maxUpdateHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(500.dp)
    Dialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
                .heightIn(max = maxUpdateHeight)
                .clip(RoundedCornerShape(18.dp))
                .background(TvSurfaceDark)
                .border(1.5.dp, TvFocusBorderColor.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = TvFocusBorderColor,
                    modifier = Modifier.size(24.dp)
                )
                TvSingleLineText(
                    text = "发现新版本 v${updateInfo.latestVersion}（当前 v${updateInfo.currentVersion}）",
                    color = TvTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(TvSurfaceElevated)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(
                    text = updateInfo.releaseNotes,
                    color = TvTextPrimary,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
            }

            if (isDownloading) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = TvFocusBorderColor,
                        trackColor = TvTextSecondary.copy(alpha = 0.22f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    TvSingleLineText(
                        text = "正在下载安装包 ${(progress * 100).toInt()}%...",
                        color = TvFocusBorderColor,
                        fontSize = 13.sp
                    )
                }
            }

            errorMsg?.let { err ->
                TvSingleLineText(
                    text = "下载失败：$err",
                    color = Color(0xFFEF4444),
                    fontSize = 13.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TvActionButton(
                    text = if (isDownloading) "下载中..." else "立即更新",
                    accent = true,
                    enabled = !isDownloading,
                    fontSize = 14.sp,
                    focusRequester = updateBtnFocus,
                    onClick = {
                        scope.launch {
                            isDownloading = true
                            errorMsg = null
                            progress = 0f
                            val res = AppUpdateChecker.downloadAndInstallApk(
                                context = context,
                                downloadUrl = updateInfo.downloadUrl,
                                versionName = updateInfo.latestVersion,
                                onProgress = { p -> progress = p }
                            )
                            isDownloading = false
                            if (res.isFailure) {
                                errorMsg = res.exceptionOrNull()?.message ?: "未知错误"
                            } else {
                                onDismiss()
                            }
                        }
                    },
                    modifier = Modifier.weight(1.15f)
                )
                TvActionButton(
                    text = "暂不更新",
                    enabled = !isDownloading,
                    fontSize = 14.sp,
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.9f)
                )
                TvActionButton(
                    text = "跳过此版本",
                    enabled = !isDownloading,
                    fontSize = 14.sp,
                    onClick = {
                        AppUpdateChecker.ignoreVersion(context, updateInfo.latestVersion)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.05f)
                )
            }
        }
    }
}
