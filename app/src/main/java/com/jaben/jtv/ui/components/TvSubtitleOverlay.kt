package com.jaben.jtv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import com.jaben.jtv.data.SubtitleCue
import com.jaben.jtv.data.SubtitleSearchItem
import com.jaben.jtv.data.SubtitleSettings
import kotlinx.coroutines.launch

private fun parseSubColor(hex: String): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(Color.White)
}

@Composable
fun TvSubtitleOverlay(
    text: String,
    settings: SubtitleSettings,
    isFullscreen: Boolean,
    modifier: Modifier = Modifier
) {
    if (!settings.enabled || text.isBlank()) return
    val textColor = remember(settings.textColorHex) { parseSubColor(settings.textColorHex) }
    val effFontSize = if (isFullscreen) settings.fontSizeSp.sp else (settings.fontSizeSp * 0.62f).coerceAtLeast(11f).sp
    val lineHeight = if (isFullscreen) (settings.fontSizeSp * 1.28f).sp else (settings.fontSizeSp * 0.78f).coerceAtLeast(14f).sp
    val shadow = if (settings.outlineEnabled) {
        Shadow(
            color = Color.Black.copy(alpha = 0.92f),
            offset = Offset(1.5f, 1.5f),
            blurRadius = 4f
        )
    } else null

    val displayText = remember(text) {
        val rawLines = text.split('\n').map { it.trim() }.filter { it.isNotBlank() }
        if (rawLines.size <= 1) {
            text.trim()
        } else {
            val hasCjk = Regex("[\\u4e00-\\u9fff]")
            val hasLatin = Regex("[A-Za-z]{2,}")
            val isBilingual = rawLines.size == 2 && (
                (hasCjk.containsMatchIn(rawLines[0]) && !hasCjk.containsMatchIn(rawLines[1]) && hasLatin.containsMatchIn(rawLines[1])) ||
                (hasCjk.containsMatchIn(rawLines[1]) && !hasCjk.containsMatchIn(rawLines[0]) && hasLatin.containsMatchIn(rawLines[0]))
            )
            if (isBilingual) {
                rawLines.joinToString("\n")
            } else {
                val merged = rawLines.joinToString(" ")
                    .replace(Regex("\\s+"), " ")
                    .replace(Regex("([\\u4e00-\\u9fff])\\s+([\\u4e00-\\u9fff])"), "$1$2")
                    .trim()
                if (merged.length <= 36) merged else rawLines.joinToString("\n")
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val bottomPad = maxHeight * (settings.bottomMarginPct.coerceIn(2f, 35f) / 100f)
        val sidePad = if (isFullscreen) 12.dp else 8.dp
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = sidePad, end = sidePad, bottom = bottomPad)
                .let { m ->
                    if (settings.bgOpacity > 0.02f) {
                        m
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = settings.bgOpacity.coerceIn(0f, 0.9f)))
                            .padding(horizontal = if (isFullscreen) 12.dp else 8.dp, vertical = if (isFullscreen) 6.dp else 3.dp)
                    } else m
                }
        ) {
            Text(
                text = displayText,
                color = textColor,
                fontSize = effFontSize,
                lineHeight = lineHeight,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                style = TextStyle(shadow = shadow)
            )
        }
    }
}

@Composable
fun TvSubtitleSearchDialog(
    initialQuery: String,
    preferredLang: String,
    currentSubtitleName: String,
    videoDurationMs: Long = 0L,
    hasAssrtToken: Boolean,
    onSearch: suspend (query: String, lang: String) -> List<SubtitleSearchItem>,
    onSelect: (SubtitleSearchItem) -> Unit,
    onClearSubtitle: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(initialQuery) }
    var lang by remember { mutableStateOf(preferredLang.ifBlank { "bilingual" }) }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SubtitleSearchItem>>(emptyList()) }
    var errMsg by remember { mutableStateOf<String?>(null) }

    fun runSearch(q: String = query, l: String = lang) {
        if (q.isBlank()) return
        scope.launch {
            isSearching = true
            errMsg = null
            hasSearched = true
            runCatching { onSearch(q.trim(), l) }
                .onSuccess { results = it }
                .onFailure { errMsg = it.message ?: "搜索失败" }
            isSearching = false
        }
    }

    LaunchedEffect(Unit) {
        if (query.isNotBlank()) runSearch(query, lang)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = TvSurfaceDark.copy(alpha = 0.96f),
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .widthIn(max = 820.dp)
                .fillMaxHeight(0.84f)
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "搜字幕（直连内置 · 无需 Docker）",
                        color = TvTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvActionButton(
                            text = "字幕设置",
                            icon = Icons.Rounded.Tune,
                            fontSize = 13.5.sp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            onClick = onOpenSettings
                        )
                        TvActionButton(
                            text = "关闭",
                            icon = Icons.Rounded.Close,
                            fontSize = 13.5.sp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            onClick = onDismiss
                        )
                    }
                }

                // 搜索框 + 搜索按钮（紧凑等高 + 高对比度，兼容浅色/深色主题）
                var inputFocused by remember { mutableStateOf(false) }
                val searchInputFocus = remember { FocusRequester() }
                val inputBg = if (TvIsDarkTheme) Color(0xFF0F172A) else Color.White
                val inputBorder = when {
                    inputFocused -> TvFocusBorderColor
                    TvIsDarkTheme -> Color.White.copy(alpha = 0.28f)
                    else -> Color.Black.copy(alpha = 0.30f)
                }
                val inputTextColor = if (TvIsDarkTheme) Color.White else Color(0xFF0F172A)
                val inputHintColor = if (TvIsDarkTheme) Color.White.copy(alpha = 0.55f) else Color(0xFF64748B)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(inputBg)
                            .border(if (inputFocused) 2.dp else 1.dp, inputBorder, RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { runCatching { searchInputFocus.requestFocus() } }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = inputTextColor,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(TvFocusBorderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchInputFocus)
                                .onFocusChanged { inputFocused = it.isFocused },
                            decorationBox = { innerTextField ->
                                if (query.isEmpty()) {
                                    Text(
                                        text = "输入片名或剧集（如 Desperate Housewives S01E01）",
                                        color = inputHintColor,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                innerTextField()
                            }
                        )
                    }
                    TvActionButton(
                        text = if (isSearching) "搜索中…" else "搜索",
                        icon = Icons.Rounded.Search,
                        accent = true,
                        fontSize = 14.sp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        onClick = { if (!isSearching) runSearch() }
                    )
                }

                // 三个语言选项：中文 / 英文 / 中英
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "字幕语言：",
                        color = TvTextSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                    listOf(
                        "zh" to "中文",
                        "en" to "英文",
                        "bilingual" to "中英"
                    ).forEach { (key, label) ->
                        TvActionButton(
                            text = label,
                            selected = lang == key,
                            accent = lang == key,
                            fontSize = 14.sp,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            onClick = {
                                lang = key
                                runSearch(query, key)
                            }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (videoDurationMs > 0L) {
                    val vDur = com.jaben.jtv.data.TvBoxSubtitleManager.formatDurationCompact(videoDurationMs)
                    Text(
                        text = "当前片长：$vDur（结果已按时长最接近排序，加载后自动校准小幅时间偏移）",
                        color = TvTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (currentSubtitleName.isNotBlank()) {
                        TvActionButton(
                            text = "清除字幕",
                            icon = Icons.Rounded.DeleteOutline,
                            fontSize = 13.5.sp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            onClick = onClearSubtitle
                        )
                    }
                }

                if (!hasAssrtToken) {
                    Text(
                        text = "当前默认直连迅雷字幕库（免配置）；如需更多结果，可在「字幕设置」填入免费伪射手 Token。",
                        color = TvTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (currentSubtitleName.isNotBlank()) {
                    Text(
                        text = "当前已挂载：$currentSubtitleName",
                        color = TvFocusBorderColor,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isSearching) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TvFocusBorderColor)
                    }
                } else if (errMsg != null) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(errMsg!!, color = Color(0xFFF87171), fontSize = 14.sp)
                    }
                } else if (results.isEmpty() && hasSearched) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("未找到匹配字幕，可精简关键词（例如只留英文剧名 + S01E01）后重试", color = TvTextSecondary, fontSize = 14.sp)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        itemsIndexed(results, key = { _, it -> it.id }) { _, item ->
                            val rowBg = if (TvIsDarkTheme) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
                            val badgeBg = if (TvIsDarkTheme) Color.Black.copy(alpha = 0.42f) else Color(0xFF0F172A).copy(alpha = 0.85f)
                            TvFocusCard(
                                onClick = { onSelect(item) },
                                shape = RoundedCornerShape(10.dp),
                                containerColor = rowBg,
                                focusedBorderColor = TvFocusBorderColor,
                                focusedBorderWidth = 2.dp,
                                focusScale = 1.015f,
                                modifier = Modifier.fillMaxWidth()
                            ) { focused ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = item.langLabel,
                                        color = when (item.lang) {
                                            "bilingual" -> Color(0xFF38BDF8)
                                            "zh" -> Color(0xFFFBBF24)
                                            "en" -> Color(0xFF34D399)
                                            else -> Color.White
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(badgeBg)
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                    Text(
                                        text = item.title,
                                        color = TvTextPrimary,
                                        fontSize = 14.5.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = if (focused) TextOverflow.Clip else TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .let { m ->
                                                if (focused) {
                                                    m.basicMarquee(
                                                        iterations = Int.MAX_VALUE,
                                                        initialDelayMillis = 250,
                                                        velocity = 48.dp
                                                    )
                                                } else m
                                            }
                                    )
                                    val durTag = item.durationLabel
                                    if (durTag.isNotBlank()) {
                                        val diffSec = if (videoDurationMs > 0L) {
                                            kotlin.math.abs(item.durationMs - videoDurationMs) / 1000L
                                        } else -1L
                                        val durColor = when {
                                            diffSec in 0L..10L -> Color(0xFF16A34A)
                                            diffSec in 11L..45L -> Color(0xFFD97706)
                                            else -> TvTextSecondary
                                        }
                                        Text(
                                            text = if (diffSec in 0L..5L) "$durTag 吻合" else durTag,
                                            color = durColor,
                                            fontSize = 12.sp,
                                            fontWeight = if (diffSec in 0L..10L) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Text(
                                        text = "${item.source}${if (item.format.isNotBlank()) " · ${item.format.uppercase()}" else ""}",
                                        color = TvTextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TvSubtitleSettingsDialog(
    settings: SubtitleSettings,
    onChange: (SubtitleSettings) -> Unit,
    onDismiss: () -> Unit,
    hasCues: Boolean = false,
    onPrevCue: (() -> Unit)? = null,
    onNextCue: (() -> Unit)? = null,
    onPickCueProgress: (() -> Unit)? = null
) {
    var tokenInput by remember(settings.assrtToken) { mutableStateOf(settings.assrtToken) }
    val scroll = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.setDimAmount(0.08f)
        }
        val panelBg = if (TvIsDarkTheme) Color(0x8A0F172A) else Color(0xA6FFFFFF)
        val panelBorder = if (TvIsDarkTheme) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.18f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 18.dp, bottom = 12.dp),
            contentAlignment = Alignment.TopCenter
        ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = panelBg,
            modifier = Modifier
                .fillMaxWidth(0.74f)
                .widthIn(max = 700.dp)
                .heightIn(max = 460.dp)
                .border(1.dp, panelBorder, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(scroll)
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "字幕设置",
                        color = TvTextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    TvActionButton(
                        text = "完成",
                        icon = Icons.Rounded.Check,
                        accent = true,
                        fontSize = 14.sp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        onClick = {
                            if (tokenInput.trim() != settings.assrtToken) {
                                onChange(settings.copy(assrtToken = tokenInput.trim()))
                            }
                            onDismiss()
                        }
                    )
                }

                // 开关 + 描边
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    TvActionButton(
                        text = if (settings.enabled) "字幕：开" else "字幕：关",
                        selected = settings.enabled,
                        accent = settings.enabled,
                        fontSize = 14.sp,
                        onClick = { onChange(settings.copy(enabled = !settings.enabled)) }
                    )
                    TvActionButton(
                        text = if (settings.outlineEnabled) "文字描边：开" else "文字描边：关",
                        selected = settings.outlineEnabled,
                        fontSize = 14.sp,
                        onClick = { onChange(settings.copy(outlineEnabled = !settings.outlineEnabled)) }
                    )
                }

                // 默认语言偏好
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("默认语言：", color = TvTextSecondary, fontSize = 14.sp, maxLines = 1, softWrap = false)
                    listOf("zh" to "中文", "en" to "英文", "bilingual" to "中英").forEach { (k, label) ->
                        TvActionButton(
                            text = label,
                            selected = settings.preferredLang == k,
                            accent = settings.preferredLang == k,
                            fontSize = 13.5.sp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            onClick = { onChange(settings.copy(preferredLang = k)) }
                        )
                    }
                }

                // 上一句 / 选择字幕进度 / 下一句
                if (onPrevCue != null || onNextCue != null || onPickCueProgress != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TvActionButton(
                            text = "上一句",
                            icon = Icons.Rounded.SkipPrevious,
                            enabled = hasCues && onPrevCue != null,
                            fontSize = 13.5.sp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            onClick = { onPrevCue?.invoke() }
                        )
                        if (onPickCueProgress != null) {
                            TvActionButton(
                                text = "选择字幕进度",
                                icon = Icons.Rounded.FormatListBulleted,
                                enabled = hasCues,
                                accent = hasCues,
                                fontSize = 13.5.sp,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                onClick = { onPickCueProgress.invoke() }
                            )
                        }
                        TvActionButton(
                            text = "下一句",
                            icon = Icons.Rounded.SkipNext,
                            enabled = hasCues && onNextCue != null,
                            fontSize = 13.5.sp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            onClick = { onNextCue?.invoke() }
                        )
                    }
                }

                // 时间偏移
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val offTxt = if (settings.offsetSec > 0f) "+${String.format("%.1f", settings.offsetSec)}s（延后）"
                    else if (settings.offsetSec < 0f) "${String.format("%.1f", settings.offsetSec)}s（提前）"
                    else "0.0s（同步）"
                    Text("时间偏移：$offTxt", color = TvTextPrimary, fontSize = 14.sp, maxLines = 1, softWrap = false)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf(-5f to "-5s", -2f to "-2s", -0.5f to "-0.5s", 0f to "归零", 0.5f to "+0.5s", 2f to "+2s", 5f to "+5s").forEach { (delta, label) ->
                            TvActionButton(
                                text = label,
                                fontSize = 13.sp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                onClick = {
                                    val next = if (delta == 0f) 0f else (settings.offsetSec + delta).let { if (it.isFinite()) it else 0f }
                                    onChange(settings.copy(offsetSec = next))
                                }
                            )
                        }
                    }
                }

                // 字号大小
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("字号大小：${settings.fontSizeSp.toInt()}sp", color = TvTextPrimary, fontSize = 14.sp, maxLines = 1, softWrap = false)
                    TvActionButton(
                        text = "缩小 -2",
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        onClick = { onChange(settings.copy(fontSizeSp = (settings.fontSizeSp - 2f).coerceIn(14f, 42f))) }
                    )
                    TvActionButton(
                        text = "放大 +2",
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        onClick = { onChange(settings.copy(fontSizeSp = (settings.fontSizeSp + 2f).coerceIn(14f, 42f))) }
                    )
                }

                // 垂直位置
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("垂直位置：距底 ${settings.bottomMarginPct.toInt()}%", color = TvTextPrimary, fontSize = 14.sp, maxLines = 1, softWrap = false)
                    TvActionButton(
                        text = "上移",
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        onClick = { onChange(settings.copy(bottomMarginPct = (settings.bottomMarginPct + 2f).coerceIn(2f, 35f))) }
                    )
                    TvActionButton(
                        text = "下移",
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        onClick = { onChange(settings.copy(bottomMarginPct = (settings.bottomMarginPct - 2f).coerceIn(2f, 35f))) }
                    )
                }

                // 背景透明度
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("背景底色：", color = TvTextPrimary, fontSize = 14.sp, maxLines = 1, softWrap = false)
                    listOf(0f to "无", 0.30f to "浅", 0.55f to "中", 0.80f to "深").forEach { (op, label) ->
                        TvActionButton(
                            text = label,
                            selected = kotlin.math.abs(settings.bgOpacity - op) < 0.08f,
                            accent = kotlin.math.abs(settings.bgOpacity - op) < 0.08f,
                            fontSize = 13.5.sp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            onClick = { onChange(settings.copy(bgOpacity = op)) }
                        )
                    }
                }

                // 字体颜色
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("字体颜色：", color = TvTextPrimary, fontSize = 14.sp, maxLines = 1, softWrap = false)
                    listOf("#FFFFFF" to "白", "#FFE066" to "黄", "#7DD3FC" to "冰蓝", "#86EFAC" to "浅绿").forEach { (hex, label) ->
                        TvActionButton(
                            text = label,
                            selected = settings.textColorHex.equals(hex, ignoreCase = true),
                            accent = settings.textColorHex.equals(hex, ignoreCase = true),
                            fontSize = 13.5.sp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            onClick = { onChange(settings.copy(textColorHex = hex)) }
                        )
                    }
                }

                // 可选伪射手 Token
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("可选：伪射手 API Token（assrt.net 免费注册获取，填后增加更多字幕源）", color = TvTextSecondary, fontSize = 12.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    var tokFocused by remember { mutableStateOf(false) }
                    val tokenInputFocus = remember { FocusRequester() }
                    val tokBg = if (TvIsDarkTheme) Color(0xFF0F172A) else Color.White
                    val tokBorder = when {
                        tokFocused -> TvFocusBorderColor
                        TvIsDarkTheme -> Color.White.copy(alpha = 0.28f)
                        else -> Color.Black.copy(alpha = 0.30f)
                    }
                    val tokText = if (TvIsDarkTheme) Color.White else Color(0xFF0F172A)
                    val tokHint = if (TvIsDarkTheme) Color.White.copy(alpha = 0.55f) else Color(0xFF64748B)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(tokBg)
                            .border(if (tokFocused) 2.dp else 1.dp, tokBorder, RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { runCatching { tokenInputFocus.requestFocus() } }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            singleLine = true,
                            textStyle = TextStyle(color = tokText, fontSize = 14.sp),
                            cursorBrush = SolidColor(TvFocusBorderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(tokenInputFocus)
                                .onFocusChanged { tokFocused = it.isFocused },
                            decorationBox = { inner ->
                                if (tokenInput.isEmpty()) {
                                    Text("留空仍可直接使用迅雷字幕库", color = tokHint, fontSize = 13.sp, maxLines = 1, softWrap = false)
                                }
                                inner()
                            }
                        )
                    }
                }
            }
        }
        }
    }
}


private fun formatCueTimestamp(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(java.util.Locale.ROOT, "%02d:%02d", m, s)
    }
}

@Composable
fun TvSubtitleCuePickerDialog(
    cues: List<SubtitleCue>,
    currentOffsetSec: Float,
    currentVideoPosMs: Long,
    onSelectCue: (SubtitleCue) -> Unit,
    onDismiss: () -> Unit
) {
    val offsetMs = (currentOffsetSec * 1000f).toLong()
    val cuePos = currentVideoPosMs - offsetMs
    val initialIdx = remember(cues, cuePos) {
        if (cues.isEmpty()) 0
        else {
            val active = cues.indexOfFirst { cuePos in it.startMs..it.endMs }
            if (active >= 0) active
            else cues.indexOfLast { it.startMs <= cuePos }.coerceAtLeast(0)
        }
    }
    var searchQuery by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    val trimmedQuery = searchQuery.trim()
    val filteredEntries = remember(cues, trimmedQuery) {
        if (trimmedQuery.isBlank()) {
            cues.mapIndexed { idx, cue -> idx to cue }
        } else {
            val qLow = trimmedQuery.lowercase(java.util.Locale.ROOT)
            cues.mapIndexedNotNull { idx, cue ->
                if (cue.text.lowercase(java.util.Locale.ROOT).contains(qLow)) idx to cue else null
            }
        }
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (initialIdx - 2).coerceAtLeast(0)
    )
    val targetFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        com.jaben.jtv.data.TvSoundEffectManager.suppressFor(240L)
        if (cues.isNotEmpty()) {
            runCatching { listState.scrollToItem((initialIdx - 2).coerceAtLeast(0)) }
            withFrameNanos { }
            runCatching { targetFocus.requestFocus() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.setDimAmount(0.28f)
        }
        val panelBg = if (TvIsDarkTheme) Color(0xE60F172A) else Color(0xF0FFFFFF)
        val panelBorder = if (TvIsDarkTheme) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.18f)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = panelBg,
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .widthIn(max = 760.dp)
                .fillMaxHeight(0.80f)
                .border(1.dp, panelBorder, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "选择字幕进度（共 ${cues.size} 条）",
                            color = TvTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "选择当前画面应对应的台词，自动调整时间偏移（播放进度不变）",
                            color = TvTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    TvActionButton(
                        text = "取消",
                        icon = Icons.Rounded.Close,
                        fontSize = 13.5.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        onClick = onDismiss
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (TvIsDarkTheme) Color(0x991E293B) else Color(0xFFE2E8F0))
                        .border(
                            width = if (searchFocused) 2.dp else 1.dp,
                            color = if (searchFocused) TvFocusBorderColor else panelBorder,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (searchFocused) TvFocusBorderColor else TvTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "搜索字幕台词内容…",
                                color = TvTextSecondary.copy(alpha = 0.7f),
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = TvTextPrimary, fontSize = 13.5.sp),
                            cursorBrush = SolidColor(TvFocusBorderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { searchFocused = it.isFocused }
                        )
                    }
                    if (trimmedQuery.isNotEmpty()) {
                        TvSingleLineText(
                            text = "${filteredEntries.size} 条",
                            color = TvTextSecondary,
                            fontSize = 11.5.sp
                        )
                        TvActionButton(
                            text = "清空",
                            fontSize = 11.5.sp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                            onClick = { searchQuery = "" }
                        )
                    }
                }

                if (filteredEntries.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "未找到包含「$trimmedQuery」的字幕",
                            color = TvTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    itemsIndexed(items = filteredEntries, key = { _, pair -> "${pair.first}_${pair.second.startMs}" }) { _, pair ->
                        val idx = pair.first
                        val cue = pair.second
                        val isCurrent = idx == initialIdx
                        TvFocusCard(
                            onClick = { onSelectCue(cue) },
                            focusScale = 1.01f,
                            shape = RoundedCornerShape(10.dp),
                            containerColor = if (isCurrent) TvFocusBorderColor.copy(alpha = 0.22f) else TvSurfaceDark.copy(alpha = 0.85f),
                            focusedBorderColor = TvFocusBorderColor,
                            focusedBorderWidth = 2.dp,
                            focusRequester = if (idx == initialIdx) targetFocus else null,
                            modifier = Modifier.fillMaxWidth()
                        ) { _ ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = if (isCurrent) TvFocusBorderColor else Color(0x88334155),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    TvSingleLineText(
                                        text = formatCueTimestamp(cue.startMs),
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = cue.text.replace("\n", " / "),
                                    color = TvTextPrimary,
                                    fontSize = 14.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isCurrent) {
                                    TvSingleLineText(
                                        text = "当前",
                                        color = TvFocusBorderColor,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
