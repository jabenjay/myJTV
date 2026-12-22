package com.jaben.jtv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val bottomPad = maxHeight * (settings.bottomMarginPct.coerceIn(2f, 35f) / 100f)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 24.dp, end = 24.dp, bottom = bottomPad)
                .let { m ->
                    if (settings.bgOpacity > 0.02f) {
                        m
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = settings.bgOpacity.coerceIn(0f, 0.9f)))
                            .padding(horizontal = if (isFullscreen) 14.dp else 8.dp, vertical = if (isFullscreen) 6.dp else 3.dp)
                    } else m
                }
        ) {
            Text(
                text = text,
                color = textColor,
                fontSize = effFontSize,
                lineHeight = lineHeight,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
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

                // 搜索框 + 搜索按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("输入片名或剧集（如 Desperate Housewives S01E01）", maxLines = 1, softWrap = false) },
                        modifier = Modifier.weight(1f)
                    )
                    TvActionButton(
                        text = if (isSearching) "搜索中…" else "搜索",
                        icon = Icons.Rounded.Search,
                        accent = true,
                        fontSize = 14.5.sp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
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
                            TvFocusCard(
                                onClick = { onSelect(item) },
                                shape = RoundedCornerShape(10.dp),
                                containerColor = Color.White.copy(alpha = 0.06f),
                                focusedBorderColor = TvFocusBorderColor,
                                focusedBorderWidth = 2.dp,
                                focusScale = 1.015f,
                                modifier = Modifier.fillMaxWidth()
                            ) { _ ->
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
                                            else -> TvTextSecondary
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.35f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                    Text(
                                        text = item.title,
                                        color = TvTextPrimary,
                                        fontSize = 14.5.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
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
    onDismiss: () -> Unit
) {
    var tokenInput by remember(settings.assrtToken) { mutableStateOf(settings.assrtToken) }
    val scroll = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = TvSurfaceDark.copy(alpha = 0.96f),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 720.dp)
                .heightIn(max = 600.dp)
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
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
                                    val next = if (delta == 0f) 0f else (settings.offsetSec + delta).coerceIn(-120f, 120f)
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
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        singleLine = true,
                        placeholder = { Text("留空仍可直接使用迅雷字幕库", maxLines = 1, softWrap = false) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
