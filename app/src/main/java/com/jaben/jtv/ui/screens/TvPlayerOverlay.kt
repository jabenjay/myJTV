package com.jaben.jtv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import com.jaben.jtv.ui.components.TvSingleLineText
import com.jaben.jtv.ui.components.TvSurfaceDark

@Composable
fun TvFullscreenControlBar(
    title: String,
    isPlaying: Boolean,
    currentPosMs: Long,
    durationMs: Long,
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
    onCycleSpeed: () -> Unit,
    onCycleAspect: () -> Unit,
    onOpenSkipSettings: () -> Unit,
    onOpenDownloadDialog: () -> Unit,
    onExitFullscreen: () -> Unit,
    onAnyControlFocused: () -> Unit,
    formatTime: (Long) -> String
) {
    val playBtnFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { playBtnFocus.requestFocus() }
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
        // 顶部标题栏
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TvSingleLineText(
                text = title.ifBlank { "JTV 播放中" },
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            TvSingleLineText(
                text = "OK暂停/确认 · 左右快进退 · 上下/菜单键呼出面板 · 返回隐藏",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp
            )
        }

        // 底部进度条与遥控器按钮栏
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 进度信息与进度条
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
                            .background(TvFocusBorderColor)
                    )
                }
                TvSingleLineText(
                    text = formatTime(durationMs),
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp
                )
            }

            // 第一行高频控制按钮
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    TvActionButton(
                        text = if (isPlaying) "暂停" else "播放",
                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        accent = true,
                        focusRequester = playBtnFocus,
                        onFocused = onAnyControlFocused,
                        onClick = onTogglePlayPause
                    )
                }
                item {
                    TvActionButton(
                        text = "下一集",
                        icon = Icons.Rounded.SkipNext,
                        onFocused = onAnyControlFocused,
                        onClick = onNextEpisode
                    )
                }
                if (hasEpisodePicker) {
                    item {
                        TvActionButton(
                            text = "选集",
                            icon = Icons.Rounded.List,
                            onFocused = onAnyControlFocused,
                            onClick = onOpenEpisodePicker
                        )
                    }
                }
                if (!isLocalMedia) {
                    item {
                        TvActionButton(
                            text = "换源",
                            icon = Icons.Rounded.SwapHoriz,
                            onFocused = onAnyControlFocused,
                            onClick = onOpenSourcePicker
                        )
                    }
                }
                item {
                    TvActionButton(
                        text = if (danmakuEnabled) "弹幕开" else "弹幕关",
                        icon = Icons.Rounded.Subtitles,
                        selected = danmakuEnabled,
                        onFocused = onAnyControlFocused,
                        onClick = onToggleDanmaku
                    )
                }
                item {
                    TvActionButton(
                        text = "搜弹幕",
                        icon = Icons.Rounded.Search,
                        onFocused = onAnyControlFocused,
                        onClick = onOpenDanmakuSearch
                    )
                }
                item {
                    TvActionButton(
                        text = "弹幕样式",
                        icon = Icons.Rounded.Settings,
                        onFocused = onAnyControlFocused,
                        onClick = onOpenDanmakuStyle
                    )
                }
                item {
                    TvActionButton(
                        text = "${playbackSpeed}x",
                        icon = Icons.Rounded.Speed,
                        onFocused = onAnyControlFocused,
                        onClick = onCycleSpeed
                    )
                }
                item {
                    TvActionButton(
                        text = aspectLabel,
                        icon = Icons.Rounded.AspectRatio,
                        onFocused = onAnyControlFocused,
                        onClick = onCycleAspect
                    )
                }
                item {
                    val skipSummary = if (playerPrefs.skipIntroSec > 0 || playerPrefs.skipOutroSec > 0) {
                        "跳过 ${playerPrefs.skipIntroSec}/${playerPrefs.skipOutroSec}s"
                    } else {
                        "片头片尾"
                    }
                    TvActionButton(
                        text = skipSummary,
                        icon = Icons.Rounded.FastForward,
                        selected = playerPrefs.skipIntroSec > 0 || playerPrefs.skipOutroSec > 0,
                        onFocused = onAnyControlFocused,
                        onClick = onOpenSkipSettings
                    )
                }
                if (!isLocalMedia) {
                    item {
                        TvActionButton(
                            text = "缓存",
                            icon = Icons.Rounded.Download,
                            onFocused = onAnyControlFocused,
                            onClick = onOpenDownloadDialog
                        )
                    }
                }
                item {
                    TvActionButton(
                        text = "退出全屏",
                        icon = Icons.Rounded.FullscreenExit,
                        onFocused = onAnyControlFocused,
                        onClick = onExitFullscreen
                    )
                }
            }
        }
    }
}

@Composable
fun TvSkipSettingsDialog(
    prefs: TvPlayerPrefsState,
    onUpdate: (TvPlayerPrefsState) -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(TvSurfaceDark)
                .border(1.5.dp, TvFocusBorderColor.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvSingleLineText(
                    text = "大屏播放增强设置（自动记忆）",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                TvActionButton(
                    text = "关闭",
                    icon = Icons.Rounded.Close,
                    onClick = onDismiss
                )
            }

            // 跳过片头
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TvSingleLineText(
                    text = "跳过片头：${prefs.skipIntroSec} 秒",
                    color = Color(0xFFE2E8F0),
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

            // 跳过片尾
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TvSingleLineText(
                    text = "跳过片尾：${prefs.skipOutroSec} 秒",
                    color = Color(0xFFE2E8F0),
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

            // 自动连播与软解开关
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
