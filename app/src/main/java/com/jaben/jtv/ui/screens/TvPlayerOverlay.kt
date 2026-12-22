package com.jaben.jtv.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
import com.jaben.jtv.tools.qr.QrCodeHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jaben.jtv.data.TvPlayerPrefsState
import com.jaben.jtv.ui.components.TvActionButton
import com.jaben.jtv.ui.components.TvFocusBorderColor
import com.jaben.jtv.ui.components.TvIsDarkTheme
import com.jaben.jtv.ui.components.TvSingleLineText
import com.jaben.jtv.ui.components.TvSurfaceDark
import com.jaben.jtv.ui.components.TvTextPrimary
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration

@Composable
fun TvFullscreenControlBar(
    title: String,
    lanUrl: String = "",
    isPlaying: Boolean,
    progressProvider: () -> Pair<Long, Long>,
    danmakuEnabled: Boolean,
    playbackSpeed: Float,
    aspectLabel: String,
    hasEpisodePicker: Boolean,
    isLocalMedia: Boolean,
    playerPrefs: TvPlayerPrefsState,
    onTogglePlayPause: () -> Unit,
    onNextEpisode: () -> Unit,
    onOpenEpisodePicker: () -> Unit,
    onOpenSourcePicker: () -> Unit,
    onToggleDanmaku: () -> Unit,
    onOpenDanmakuSearch: () -> Unit,
    onOpenDanmakuStyle: () -> Unit,
    onOpenSubtitleSearch: () -> Unit = {},
    onOpenSubtitleSettings: () -> Unit = {},
    onCycleSpeed: () -> Unit,
    onCycleAspect: () -> Unit,
    onOpenSkipSettings: () -> Unit,
    onToggleShowClock: () -> Unit = {},
    onToggleShowMiniProgress: () -> Unit = {},
    onOpenDownloadDialog: () -> Unit,
    lastFocusedControlKey: String = "play_pause",
    onControlFocusedKey: (String) -> Unit = {},
    onExitFullscreen: () -> Unit,
    onAnyControlFocused: () -> Unit,
    formatTime: (Long) -> String
) {
    val focusMap = remember {
        mapOf(
            "dm_search" to FocusRequester(),
            "dm_toggle" to FocusRequester(),
            "dm_style" to FocusRequester(),
            "sub_search" to FocusRequester(),
            "sub_style" to FocusRequester(),
            "speed" to FocusRequester(),
            "aspect" to FocusRequester(),
            "skip" to FocusRequester(),
            "clock" to FocusRequester(),
            "mini_progress" to FocusRequester(),
            "play_pause" to FocusRequester(),
            "next_ep" to FocusRequester(),
            "source" to FocusRequester(),
            "episode" to FocusRequester(),
            "exit_fs" to FocusRequester()
        )
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(30L)
        val target = focusMap[lastFocusedControlKey] ?: focusMap["play_pause"]
        runCatching { target?.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.72f),
                        Color.Transparent,
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.88f)
                    )
                )
            )
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        var fsQrBmp by remember(lanUrl) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(lanUrl) {
            if (lanUrl.isNotBlank()) {
                fsQrBmp = withContext(Dispatchers.Default) {
                    QrCodeHelper.generateStyledQrBitmap(
                        content = lanUrl,
                        sizePx = 320,
                        fgColor = android.graphics.Color.BLACK,
                        bgColor = android.graphics.Color.WHITE,
                        marginModules = 1,
                        paddingFraction = 0.015f
                    )
                }
            }
        }
        // 顶部标题栏 + 右上角扫码遥控二维码
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TvSingleLineText(
                    text = title.ifBlank { "JTV 播放中" },
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                TvSingleLineText(
                    text = "右移下集/换源/选集 · 上移弹幕/设置 · 返回隐藏",
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp
                )
            }
            val bmp = fsQrBmp
            if (lanUrl.isNotBlank() && bmp != null) {
                Spacer(Modifier.width(16.dp))
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "手机扫码遥控",
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .padding(1.dp)
                )
            }
        }

        // 底部两行遥控器导航面板 + 进度条
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val btnPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            val btnFontSize = 13.sp
            // 上排（6 个，分类均衡无需翻页）：弹幕（搜弹幕 / 开关 / 样式）+ 播放偏好（倍速 / 画面比例 / 片头片尾）
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvActionButton(
                    text = "搜弹幕",
                    icon = Icons.Rounded.Search,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["dm_search"],
                    onFocused = { onControlFocusedKey("dm_search"); onAnyControlFocused() },
                    onClick = onOpenDanmakuSearch
                )
                TvActionButton(
                    text = if (danmakuEnabled) "弹幕开" else "弹幕关",
                    icon = Icons.Rounded.Subtitles,
                    selected = danmakuEnabled,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["dm_toggle"],
                    onFocused = { onControlFocusedKey("dm_toggle"); onAnyControlFocused() },
                    onClick = onToggleDanmaku
                )
                TvActionButton(
                    text = "弹幕样式",
                    icon = Icons.Rounded.Settings,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["dm_style"],
                    onFocused = { onControlFocusedKey("dm_style"); onAnyControlFocused() },
                    onClick = onOpenDanmakuStyle
                )
                TvActionButton(
                    text = "搜字幕",
                    icon = Icons.Rounded.Subtitles,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["sub_search"],
                    onFocused = { onControlFocusedKey("sub_search"); onAnyControlFocused() },
                    onClick = onOpenSubtitleSearch
                )
                TvActionButton(
                    text = "字幕设置",
                    icon = Icons.Rounded.Settings,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["sub_style"],
                    onFocused = { onControlFocusedKey("sub_style"); onAnyControlFocused() },
                    onClick = onOpenSubtitleSettings
                )
                TvActionButton(
                    text = "${playbackSpeed}x",
                    icon = Icons.Rounded.Speed,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["speed"],
                    onFocused = { onControlFocusedKey("speed"); onAnyControlFocused() },
                    onClick = onCycleSpeed
                )
                TvActionButton(
                    text = aspectLabel,
                    icon = Icons.Rounded.AspectRatio,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["aspect"],
                    onFocused = { onControlFocusedKey("aspect"); onAnyControlFocused() },
                    onClick = onCycleAspect
                )
                val skipSummary = if (playerPrefs.skipIntroSec > 0 || playerPrefs.skipOutroSec > 0) {
                    "跳过 ${playerPrefs.skipIntroSec}/${playerPrefs.skipOutroSec}s"
                } else {
                    "片头片尾"
                }
                TvActionButton(
                    text = skipSummary,
                    icon = Icons.Rounded.FastForward,
                    selected = playerPrefs.skipIntroSec > 0 || playerPrefs.skipOutroSec > 0,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["skip"],
                    onFocused = { onControlFocusedKey("skip"); onAnyControlFocused() },
                    onClick = onOpenSkipSettings
                )
            }

            TvIsolatedProgressBar(
                progressProvider = progressProvider,
                formatTime = formatTime
            )

            // 主排（6–7 个，默认焦点暂停/播放）：播控（暂停 / 下一集 / 选集 / 换源）+ 屏显（时间 / 小进度）+ 退出全屏
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvActionButton(
                    text = if (isPlaying) "暂停" else "播放",
                    icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    accent = true,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["play_pause"],
                    onFocused = { onControlFocusedKey("play_pause"); onAnyControlFocused() },
                    onClick = onTogglePlayPause
                )
                TvActionButton(
                    text = "下一集",
                    icon = Icons.Rounded.SkipNext,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["next_ep"],
                    onFocused = { onControlFocusedKey("next_ep"); onAnyControlFocused() },
                    onClick = onNextEpisode
                )
                if (hasEpisodePicker) {
                    TvActionButton(
                        text = "选集",
                        icon = Icons.Rounded.List,
                        fontSize = btnFontSize,
                        contentPadding = btnPadding,
                        onDarkOverlay = true,
                        focusRequester = focusMap["episode"],
                        onFocused = { onControlFocusedKey("episode"); onAnyControlFocused() },
                        onClick = onOpenEpisodePicker
                    )
                }
                if (!isLocalMedia) {
                    TvActionButton(
                        text = "换源",
                        icon = Icons.Rounded.SwapHoriz,
                        fontSize = btnFontSize,
                        contentPadding = btnPadding,
                        onDarkOverlay = true,
                        focusRequester = focusMap["source"],
                        onFocused = { onControlFocusedKey("source"); onAnyControlFocused() },
                        onClick = onOpenSourcePicker
                    )
                }
                TvActionButton(
                    text = "显示时间",
                    icon = Icons.Rounded.Schedule,
                    selected = playerPrefs.showClockOverlay,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["clock"],
                    onFocused = { onControlFocusedKey("clock"); onAnyControlFocused() },
                    onClick = { onAnyControlFocused(); onToggleShowClock() }
                )
                TvActionButton(
                    text = "显示小进度",
                    icon = Icons.Rounded.Timer,
                    selected = playerPrefs.showMiniProgressOverlay,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["mini_progress"],
                    onFocused = { onControlFocusedKey("mini_progress"); onAnyControlFocused() },
                    onClick = { onAnyControlFocused(); onToggleShowMiniProgress() }
                )
                TvActionButton(
                    text = "退出全屏",
                    icon = Icons.Rounded.FullscreenExit,
                    fontSize = btnFontSize,
                    contentPadding = btnPadding,
                    onDarkOverlay = true,
                    focusRequester = focusMap["exit_fs"],
                    onFocused = { onControlFocusedKey("exit_fs"); onAnyControlFocused() },
                    onClick = onExitFullscreen
                )
            }
        }
    }
}

@Composable
fun TvSkipSettingsDialog(
    showTitle: String = "",
    prefs: TvPlayerPrefsState,
    onUpdate: (TvPlayerPrefsState) -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    val maxSkipHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(520.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
                .heightIn(max = maxSkipHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(TvSurfaceDark)
                .border(1.5.dp, TvFocusBorderColor.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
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
                    text = if (showTitle.isNotBlank()) "《$showTitle》片头片尾设置（本剧专属）" else "片头片尾与解码设置",
                    color = TvTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                TvActionButton(
                    text = "关闭",
                    icon = Icons.Rounded.Close,
                    onClick = onDismiss
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TvSingleLineText(
                    text = "跳过片头：${prefs.skipIntroSec} 秒",
                    color = TvTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionButton(
                        text = "-15s",
                        focusRequester = firstFocus,
                        onClick = { onUpdate(prefs.copy(skipIntroSec = (prefs.skipIntroSec - 15).coerceAtLeast(0))) },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "-5s",
                        onClick = { onUpdate(prefs.copy(skipIntroSec = (prefs.skipIntroSec - 5).coerceAtLeast(0))) },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "归零",
                        onClick = { onUpdate(prefs.copy(skipIntroSec = 0)) },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "+5s",
                        onClick = { onUpdate(prefs.copy(skipIntroSec = (prefs.skipIntroSec + 5).coerceAtMost(300))) },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "+15s",
                        onClick = { onUpdate(prefs.copy(skipIntroSec = (prefs.skipIntroSec + 15).coerceAtMost(300))) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TvSingleLineText(
                    text = "跳过片尾：${prefs.skipOutroSec} 秒",
                    color = TvTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvActionButton(
                        text = "-15s",
                        onClick = { onUpdate(prefs.copy(skipOutroSec = (prefs.skipOutroSec - 15).coerceAtLeast(0))) },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "-5s",
                        onClick = { onUpdate(prefs.copy(skipOutroSec = (prefs.skipOutroSec - 5).coerceAtLeast(0))) },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "归零",
                        onClick = { onUpdate(prefs.copy(skipOutroSec = 0)) },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "+5s",
                        onClick = { onUpdate(prefs.copy(skipOutroSec = (prefs.skipOutroSec + 5).coerceAtMost(300))) },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = "+15s",
                        onClick = { onUpdate(prefs.copy(skipOutroSec = (prefs.skipOutroSec + 15).coerceAtMost(300))) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TvActionButton(
                    text = if (prefs.autoPlayNext) "自动连播下一集：开启" else "自动连播下一集：关闭",
                    selected = prefs.autoPlayNext,
                    onClick = { onUpdate(prefs.copy(autoPlayNext = !prefs.autoPlayNext)) },
                    modifier = Modifier.weight(1f)
                )
                TvActionButton(
                    text = if (prefs.preferSoftwareDecoder) "解码模式：优先软解" else "解码模式：硬解优先",
                    selected = prefs.preferSoftwareDecoder,
                    onClick = { onUpdate(prefs.copy(preferSoftwareDecoder = !prefs.preferSoftwareDecoder)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TvIsolatedProgressBar(
    progressProvider: () -> Pair<Long, Long>,
    formatTime: (Long) -> String
) {
    val (currentPosMs, durationMs) = progressProvider()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TvSingleLineText(
            text = formatTime(currentPosMs),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        val ratio = if (durationMs > 0L) (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
        Box(
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.25f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (TvIsDarkTheme) TvFocusBorderColor else Color(0xFF38BDF8))
            )
        }
        TvSingleLineText(
            text = formatTime(durationMs),
            color = Color.White.copy(alpha = 0.90f),
            fontSize = 13.sp
        )
    }
}
