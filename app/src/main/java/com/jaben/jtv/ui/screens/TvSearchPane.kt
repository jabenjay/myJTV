package com.jaben.jtv.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import com.jaben.jtv.ui.components.isDpadConfirmKey
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaben.jtv.data.PinyinSearchHelper
import com.jaben.jtv.data.VodItem
import com.jaben.jtv.tools.qr.QrCodeHelper
import com.jaben.jtv.ui.components.TvActionButton
import com.jaben.jtv.ui.components.TvBgColor
import com.jaben.jtv.ui.components.TvFocusBorderColor
import com.jaben.jtv.ui.components.TvFocusCard
import com.jaben.jtv.ui.components.TvSingleLineText
import com.jaben.jtv.ui.components.TvSurfaceDark
import com.jaben.jtv.ui.components.TvTextPrimary
import com.jaben.jtv.ui.components.TvTextSecondary
import com.jaben.jtv.ui.components.TvSurfaceElevated
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalConfiguration

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvSearchPane(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onTriggerSearch: (String) -> Unit,
    onBackHome: () -> Unit,
    searchHistory: List<String>,
    onClearHistory: () -> Unit,
    extraHintTitles: List<String>,
    onFetchOnlineSuggestions: suspend (String) -> List<String> = { emptyList() },
    lanUrl: String,
    isShowingResults: Boolean,
    onSetShowingResults: (Boolean) -> Unit,
    isSearching: Boolean,
    isProbingMetrics: Boolean,
    activeSearchKeyword: String,
    searchResultItems: List<VodItem>,
    selectedSiteKey: String,
    onSelectSiteKey: (String) -> Unit,
    searchGridState: LazyGridState,
    lastFocusedVodKey: String?,
    onVodFocused: (String) -> Unit,
    loadingVodKey: String? = null,
    onOpenVodDetail: (VodItem) -> Unit,
    posterContent: @Composable (VodItem, Modifier) -> Unit,
    modifier: Modifier = Modifier
) {
    var useT9Mode by remember { mutableStateOf(false) }
    var showQrPushDialog by remember { mutableStateOf(false) }
    LaunchedEffect(isShowingResults, activeSearchKeyword) {
        if (isShowingResults && showQrPushDialog) {
            showQrPushDialog = false
        }
    }
    val searchInputFocusRequester = remember { FocusRequester() }
    val textFieldFocusRequester = remember { FocusRequester() }
    val searchActionBtnFocus = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val firstKeyFocusRequester = remember { FocusRequester() }
    var lastTypedKeyReq by remember { mutableStateOf<FocusRequester?>(null) }
    LaunchedEffect(searchQuery) {
        val req = lastTypedKeyReq
        if (!isShowingResults && req != null) {
            lastTypedKeyReq = null
            kotlinx.coroutines.delay(16L)
            runCatching { req.requestFocus() }
        }
    }
    val firstHistoryFocusRequester = remember { FocusRequester() }
    val firstSuggestionFocusRequester = remember { FocusRequester() }
    val leftPaneScope = rememberCoroutineScope()
    val rightScrollState = rememberScrollState()
    val focusRightFirstItem: () -> Unit = {
        leftPaneScope.launch {
            if (searchQuery.isBlank() && searchHistory.isNotEmpty()) {
                if (rightScrollState.value > 0) {
                    rightScrollState.animateScrollTo(0)
                    kotlinx.coroutines.delay(16L)
                }
                runCatching { firstHistoryFocusRequester.requestFocus() }
            } else {
                runCatching { firstSuggestionFocusRequester.requestFocus() }
            }
        }
    }

    val qrBitmap by remember(lanUrl) {
        mutableStateOf<Bitmap?>(null)
    }.let { state ->
        LaunchedEffect(lanUrl) {
            if (lanUrl.isNotBlank()) {
                state.value = withContext(Dispatchers.Default) {
                    QrCodeHelper.generateStyledQrBitmap(
                        content = lanUrl,
                        sizePx = 320,
                        fgColor = android.graphics.Color.BLACK,
                        bgColor = android.graphics.Color.WHITE
                    )
                }
            }
        }
        state
    }

    var onlineSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var isFetchingOnline by remember { mutableStateOf(false) }
    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            onlineSuggestions = emptyList()
            isFetchingOnline = false
        } else {
            isFetchingOnline = true
            kotlinx.coroutines.delay(35L)
            val fetched = runCatching { onFetchOnlineSuggestions(q) }.getOrDefault(emptyList())
            if (searchQuery.trim() == q) {
                onlineSuggestions = fetched
                isFetchingOnline = false
            }
        }
    }
    val localSuggestions = remember(searchQuery, searchHistory, extraHintTitles) {
        PinyinSearchHelper.suggest(
            query = searchQuery,
            history = searchHistory,
            extraTitles = extraHintTitles,
            limit = 60
        )
    }
    val suggestions = remember(searchQuery, localSuggestions, onlineSuggestions) {
        if (searchQuery.isBlank()) {
            localSuggestions
        } else {
            (localSuggestions + onlineSuggestions)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(60)
        }
    }

    val fullKeys = remember {
        listOf(
            "A", "B", "C", "D", "E", "F",
            "G", "H", "I", "J", "K", "L",
            "M", "N", "O", "P", "Q", "R",
            "S", "T", "U", "V", "W", "X",
            "Y", "Z", "1", "2", "3", "4",
            "5", "6", "7", "8", "9", "0"
        )
    }

    val t9Keys = remember {
        listOf(
            "1" to "",
            "2" to "ABC",
            "3" to "DEF",
            "4" to "GHI",
            "5" to "JKL",
            "6" to "MNO",
            "7" to "PQRS",
            "8" to "TUV",
            "9" to "WXYZ",
            "0" to "SPACE"
        )
    }

    LaunchedEffect(isShowingResults) {
        if (isShowingResults) {
            runCatching { keyboardController?.hide() }
        } else {
            kotlinx.coroutines.delay(50L)
            runCatching { searchInputFocusRequester.requestFocus() }
        }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(TvBgColor)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 左侧：搜索框 + T9/全字母键盘 + 局域网扫码推送卡片（展示搜索结果时自动隐藏以腾出全屏空间）
        if (!isShowingResults) {
        Column(
            modifier = Modifier
                .weight(0.36f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvActionButton(
                    text = "返回",
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    fontSize = 17.sp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = onBackHome
                )
                TvActionButton(
                    text = "扫码输入",
                    icon = Icons.Rounded.QrCode2,
                    selected = showQrPushDialog,
                    fontSize = 17.sp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = { showQrPushDialog = true }
                )
                Spacer(Modifier.weight(1f))
                TvActionButton(
                    text = if (useT9Mode) "全字母" else "T9九宫格",
                    icon = Icons.Rounded.Keyboard,
                    fontSize = 14.sp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    onClick = { useT9Mode = !useT9Mode },
                    modifier = Modifier.onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) {
                            focusRightFirstItem()
                            true
                        } else false
                    }
                )
            }

            // 搜索输入框（触控点击直接唤起输入法；TV 遥控器获焦后按确认键唤起输入法）
            val context = LocalContext.current
            val view = LocalView.current
            val inputModeManager = LocalInputModeManager.current
            val isTouchMode = inputModeManager.inputMode == InputMode.Touch
            var isInputFocused by remember { mutableStateOf(false) }
            var allowTextFieldFocus by remember { mutableStateOf(false) }
            val textFieldInteractionSource = remember { MutableInteractionSource() }
            val showSearchIme: () -> Unit = {
                allowTextFieldFocus = true
                leftPaneScope.launch {
                    withFrameNanos { }
                    runCatching { textFieldFocusRequester.requestFocus() }
                    kotlinx.coroutines.delay(50L)
                    keyboardController?.show()
                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
                }
            }
            LaunchedEffect(textFieldInteractionSource) {
                textFieldInteractionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> {
                            allowTextFieldFocus = true
                        }
                        is PressInteraction.Release -> {
                            showSearchIme()
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isInputFocused) TvSurfaceElevated else TvSurfaceDark)
                    .border(
                        width = if (isInputFocused) 2.5.dp else 1.dp,
                        color = if (isInputFocused) TvFocusBorderColor else TvFocusBorderColor.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .focusRequester(searchInputFocusRequester)
                    .onFocusChanged {
                        val f = it.isFocused || it.hasFocus
                        isInputFocused = f
                        if (!f) allowTextFieldFocus = false
                    }
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyUp && isDpadConfirmKey(ev.nativeKeyEvent.keyCode)) {
                            showSearchIme()
                            true
                        } else if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN) {
                            keyboardController?.hide()
                            runCatching { searchActionBtnFocus.requestFocus() }
                            true
                        } else if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) {
                            focusRightFirstItem()
                            true
                        } else false
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        showSearchIme()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = TvFocusBorderColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "按确认键输入片名或拼音首字母",
                                color = TvTextSecondary,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = {
                                onSearchQueryChange(it)
                                onSetShowingResults(false)
                            },
                            singleLine = true,
                            interactionSource = textFieldInteractionSource,
                            textStyle = TextStyle(
                                color = TvTextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            cursorBrush = SolidColor(TvFocusBorderColor),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (searchQuery.isNotBlank()) {
                                        keyboardController?.hide()
                                        onTriggerSearch(searchQuery)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusProperties { canFocus = isTouchMode || allowTextFieldFocus }
                                .focusRequester(textFieldFocusRequester)
                        )
                    }
                }
            }

            // 操作按键行：退格 / 清空 / 搜片
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TvActionButton(
                    text = "退格",
                    icon = Icons.AutoMirrored.Rounded.Backspace,
                    fontSize = 17.5.sp,
                    onClick = {
                        if (searchQuery.isNotEmpty()) {
                            onSearchQueryChange(searchQuery.dropLast(1))
                            onSetShowingResults(false)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                TvActionButton(
                    text = "清空",
                    icon = Icons.Rounded.Clear,
                    fontSize = 17.5.sp,
                    onClick = {
                        onSearchQueryChange("")
                        onSetShowingResults(false)
                    },
                    modifier = Modifier.weight(1f)
                )
                TvActionButton(
                    text = "搜片",
                    icon = Icons.Rounded.Search,
                    accent = true,
                    fontSize = 17.5.sp,
                    focusRequester = searchActionBtnFocus,
                    onClick = {
                        if (searchQuery.isNotBlank()) {
                            onTriggerSearch(searchQuery)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown && ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) {
                                focusRightFirstItem()
                                true
                            } else false
                        }
                )
            }

            // 键盘区
            if (!useT9Mode) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    fullKeys.chunked(6).forEachIndexed { rowIdx, rowKeys ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowKeys.forEachIndexed { colIdx, keyLabel ->
                                val req = if (rowIdx == 0 && colIdx == 0) firstKeyFocusRequester else remember(keyLabel) { FocusRequester() }
                                TvFocusCard(
                                    onClick = {
                                        lastTypedKeyReq = req
                                        onSearchQueryChange(searchQuery + keyLabel)
                                        onSetShowingResults(false)
                                        runCatching { req.requestFocus() }
                                    },
                                    focusRequester = req,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .onPreviewKeyEvent { ev ->
                                            if (colIdx == rowKeys.lastIndex &&
                                                ev.type == KeyEventType.KeyDown &&
                                                ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT
                                            ) {
                                                focusRightFirstItem()
                                                true
                                            } else false
                                        }
                                ) { isFocused ->
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TvSingleLineText(
                                            text = keyLabel,
                                            color = TvTextPrimary,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    t9Keys.chunked(3).forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (rowItems.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                            rowItems.forEachIndexed { colIdx, (digit, letters) ->
                                val req = if (rowIdx == 0 && colIdx == 0) firstKeyFocusRequester else remember(digit) { FocusRequester() }
                                TvFocusCard(
                                    onClick = {
                                        lastTypedKeyReq = req
                                        val append = if (digit == "0" && letters == "SPACE") " " else digit
                                        onSearchQueryChange(searchQuery + append)
                                        onSetShowingResults(false)
                                        runCatching { req.requestFocus() }
                                    },
                                    focusRequester = req,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .onPreviewKeyEvent { ev ->
                                            if (colIdx == rowItems.lastIndex &&
                                                ev.type == KeyEventType.KeyDown &&
                                                ev.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT
                                            ) {
                                                focusRightFirstItem()
                                                true
                                            } else false
                                        }
                                ) { isFocused ->
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        TvSingleLineText(
                                            text = digit,
                                            color = TvTextPrimary,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (letters.isNotEmpty()) {
                                            TvSingleLineText(
                                                text = letters,
                                                color = if (isFocused) TvFocusBorderColor else TvTextSecondary,
                                                fontSize = 10.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(Modifier.weight(1f))
                            } else if (rowItems.size < 3) {
                                repeat(3 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

        }

        }

        // 右侧：首字母联想 / 热搜历史 OR 全屏搜片测速结果网格
        Column(
            modifier = Modifier
                .weight(if (isShowingResults) 1f else 0.64f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!isShowingResults) {
                val rightPaneBringIntoViewSpec = remember {
                    object : BringIntoViewSpec {
                        override fun calculateScrollDistance(
                            offset: Float,
                            size: Float,
                            containerSize: Float
                        ): Float {
                            val trailing = offset + size
                            return when {
                                offset < -2f && trailing <= containerSize -> offset
                                trailing > containerSize + 2f && offset >= 0f -> trailing - containerSize
                                else -> 0f
                            }
                        }
                    }
                }
                CompositionLocalProvider(LocalBringIntoViewSpec provides rightPaneBringIntoViewSpec) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rightScrollState),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (searchQuery.isBlank() && searchHistory.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 112.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = TvFocusBorderColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                TvSingleLineText(
                                    text = "历史搜索",
                                    color = TvTextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TvActionButton(
                                text = "清空历史",
                                icon = Icons.Rounded.DeleteOutline,
                                fontSize = 17.sp,
                                onClick = onClearHistory
                            )
                        }

                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 112.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            searchHistory.take(16).forEachIndexed { hIdx, h ->
                                TvFocusCard(
                                    onClick = {
                                        onSearchQueryChange(h)
                                        onTriggerSearch(h)
                                    },
                                    focusRequester = if (hIdx == 0) firstHistoryFocusRequester else null,
                                    shape = RoundedCornerShape(10.dp)
                                ) { _ ->
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = h,
                                            color = TvTextPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip,
                                            modifier = Modifier.basicMarquee(
                                                iterations = Int.MAX_VALUE,
                                                initialDelayMillis = 800,
                                                velocity = 42.dp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 首字母联想 / 热门推荐区（放在历史搜索下方）
                    Row(
                        modifier = Modifier.padding(end = 112.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = TvFocusBorderColor,
                            modifier = Modifier.size(18.dp)
                        )
                        TvSingleLineText(
                            text = when {
                                searchQuery.isBlank() -> "热搜推荐与首字母联想"
                                isFetchingOnline -> "“$searchQuery” 正在联网联想…"
                                else -> "“$searchQuery” 智能联想结果"
                            },
                            color = TvTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (suggestions.isEmpty()) {
                        TvActionButton(
                            text = "直接全网聚合搜索「$searchQuery」",
                            icon = Icons.Rounded.Search,
                            accent = true,
                            focusRequester = firstSuggestionFocusRequester,
                            onClick = { onTriggerSearch(searchQuery) }
                        )
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            suggestions.forEachIndexed { sIdx, word ->
                                TvFocusCard(
                                    onClick = {
                                        onSearchQueryChange(word)
                                        onTriggerSearch(word)
                                    },
                                    focusRequester = if (sIdx == 0) firstSuggestionFocusRequester else null,
                                    shape = RoundedCornerShape(10.dp)
                                ) { _ ->
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = word,
                                            color = TvTextPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip,
                                            modifier = Modifier.basicMarquee(
                                                iterations = Int.MAX_VALUE,
                                                initialDelayMillis = 800,
                                                velocity = 42.dp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                }
            } else {
                // 搜索结果区（含聚合搜源状态、增量测速重排、站点过滤）
                val siteBuckets = remember(searchResultItems) {
                    val cloudHints = listOf(
                        "玩偶", "四盘", "4盘", "网盘", "木偶", "蜡笔", "闪电", "二小", "虎斑", "雷鲸",
                        "欧哥", "至臻", "多多", "天翼", "夸克", "阿里", "百度", "云盘", "小纸条", "米搜",
                        "米盘", "盘他", "夸搜", "盘se", "立播", "小米", "优汐", "盘搜", "易搜", "影搜",
                        "wogg", "fourpan", "pansou", "pansearch", "quark", "alipan"
                    )
                    searchResultItems
                        .groupBy { it.siteKey }
                        .map { (sKey, list) ->
                            val sName = list.firstOrNull { it.siteName.isNotBlank() }?.siteName ?: sKey
                            Triple(sKey, sName, list.size)
                        }
                        .sortedWith(
                            compareByDescending<Triple<String, String, Int>> { (sKey, sName, _) ->
                                val h = "$sKey $sName".lowercase()
                                if (!h.contains("玩偶姐姐") && cloudHints.any { h.contains(it) }) 1 else 0
                            }.thenByDescending { it.third }
                        )
                }
                val filteredResults = remember(searchResultItems, selectedSiteKey) {
                    val base = if (selectedSiteKey.isBlank()) searchResultItems
                    else searchResultItems.filter { it.siteKey == selectedSiteKey }
                    base.distinctBy { "${it.siteKey}_${it.vodId}" }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 112.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TvActionButton(
                        text = "返回键盘",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        fontSize = 17.sp,
                        onClick = {
                            onSearchQueryChange("")
                            onSetShowingResults(false)
                        }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        TvSingleLineText(
                            text = "“$activeSearchKeyword” 搜到 ${searchResultItems.size} 条结果",
                            color = TvTextPrimary,
                            fontSize = 18.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        TvSingleLineText(
                            text = when {
                                isSearching -> "正在并发搜索全网片源..."
                                isProbingMetrics -> "正在检测各片源速度与延迟..."
                                else -> "测速完成（顺序已固定，请自行选源播放）"
                            },
                            color = TvFocusBorderColor,
                            fontSize = 14.5.sp
                        )
                    }
                    if (isSearching || isProbingMetrics) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = TvFocusBorderColor
                        )
                    }

                }

                val allSiteBtnFocus = remember { FocusRequester() }
                var autoFocusedAllKey by remember { mutableStateOf("") }
                val spKeyFocusRequesters = remember { HashMap<String, FocusRequester>() }
                LaunchedEffect(isShowingResults, activeSearchKeyword) {
                    if (isShowingResults) {
                        val restoreKey = lastFocusedVodKey
                        if (restoreKey != null) {
                            kotlinx.coroutines.delay(60L)
                            runCatching { spKeyFocusRequesters[restoreKey]?.requestFocus() }
                        } else if (autoFocusedAllKey != activeSearchKeyword) {
                            autoFocusedAllKey = activeSearchKeyword
                            kotlinx.coroutines.delay(50L)
                            runCatching { allSiteBtnFocus.requestFocus() }
                        }
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(start = 12.dp, end = 112.dp, top = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        TvActionButton(
                            text = "全部 (${searchResultItems.size})",
                            selected = selectedSiteKey.isBlank(),
                            accent = selectedSiteKey.isBlank(),
                            fontSize = 17.sp,
                            focusRequester = allSiteBtnFocus,
                            onClick = { onSelectSiteKey("") }
                        )
                    }
                    itemsIndexed(siteBuckets, key = { _, b -> b.first }) { _, (sKey, sName, count) ->
                        TvActionButton(
                            text = "$sName ($count)",
                            selected = selectedSiteKey == sKey,
                            accent = selectedSiteKey == sKey,
                            fontSize = 17.sp,
                            onClick = { onSelectSiteKey(sKey) }
                        )
                    }
                }

                if (filteredResults.isEmpty() && !isSearching) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        TvSingleLineText(
                            text = "暂未找到相关影片，请换个关键词或检查数据源",
                            color = TvTextSecondary,
                            fontSize = 14.sp
                        )
                    }
                } else {
                    val spScope = rememberCoroutineScope()
                    val spFocusRequesters = remember { HashMap<Int, FocusRequester>() }
                    var searchScrollJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
                    fun focusSearchGridTarget(targetIdx: Int, movingDown: Boolean) {
                        val cols = 6
                        val rowStart = ((targetIdx / cols) * cols).coerceIn(0, (filteredResults.size - 1).coerceAtLeast(0))
                        val info = searchGridState.layoutInfo
                        val visItem = info.visibleItemsInfo.firstOrNull { it.index == targetIdx }
                        val viewTop = 0
                        val viewBottom = (info.viewportEndOffset - info.afterContentPadding).coerceAtLeast(1)
                        val isFullyVisible = visItem != null && visItem.offset.y >= viewTop && (visItem.offset.y + visItem.size.height) <= viewBottom
                        val targetReq = spFocusRequesters[targetIdx]
                        if (isFullyVisible && targetReq != null) {
                            runCatching { targetReq.requestFocus() }
                            return
                        }
                        searchScrollJob?.cancel()
                        if (visItem != null && targetReq != null) {
                            runCatching { targetReq.requestFocus() }
                            val delta = when {
                                visItem.offset.y < viewTop -> (visItem.offset.y - viewTop).toFloat()
                                visItem.offset.y + visItem.size.height > viewBottom -> (visItem.offset.y + visItem.size.height - viewBottom).toFloat()
                                else -> 0f
                            }
                            if (kotlin.math.abs(delta) > 2f) {
                                searchScrollJob = spScope.launch {
                                    searchGridState.animateScrollBy(
                                        value = delta,
                                        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                            return
                        }
                        searchScrollJob = spScope.launch {
                            val fallbackStart = if (movingDown) (rowStart - cols).coerceAtLeast(0) else rowStart
                            runCatching { searchGridState.scrollToItem(fallbackStart) }
                            withFrameNanos {}
                            val afterVis = searchGridState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIdx }
                            if (afterVis != null) {
                                val aInfo = searchGridState.layoutInfo
                                val aBottom = (aInfo.viewportEndOffset - aInfo.afterContentPadding).coerceAtLeast(1)
                                val aDelta = when {
                                    afterVis.offset.y < 0 -> afterVis.offset.y.toFloat()
                                    afterVis.offset.y + afterVis.size.height > aBottom -> (afterVis.offset.y + afterVis.size.height - aBottom).toFloat()
                                    else -> 0f
                                }
                                if (kotlin.math.abs(aDelta) > 2f) {
                                    searchGridState.scrollBy(aDelta)
                                }
                            }
                            withFrameNanos {}
                            runCatching { spFocusRequesters[targetIdx]?.requestFocus() }
                        }
                    }
                    // 网格滚动完全由 focusSearchGridTarget 精确接管，禁用系统 BringIntoView 自动滚动避免双重动画打架抖动
                    val searchBringIntoViewSpec = remember {
                        object : BringIntoViewSpec {
                            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
                        }
                    }
                    CompositionLocalProvider(LocalBringIntoViewSpec provides searchBringIntoViewSpec) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        state = searchGridState,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = filteredResults,
                            key = { _, it -> "${it.siteKey}_${it.vodId}" }
                        ) { idx, item ->
                            val itemKey = "${item.siteKey}_${item.vodId}"
                            val itemFocusReq = remember(itemKey) { FocusRequester() }
                            DisposableEffect(idx, itemKey, itemFocusReq) {
                                spFocusRequesters[idx] = itemFocusReq
                                spKeyFocusRequesters[itemKey] = itemFocusReq
                                onDispose {
                                    if (spFocusRequesters[idx] === itemFocusReq) {
                                        spFocusRequesters.remove(idx)
                                    }
                                    if (spKeyFocusRequesters[itemKey] === itemFocusReq) {
                                        spKeyFocusRequesters.remove(itemKey)
                                    }
                                }
                            }
                            TvSearchResultCard(
                                item = item,
                                isLoading = loadingVodKey != null && loadingVodKey == itemKey,
                                focusRequester = itemFocusReq,
                                onFocused = { onVodFocused(itemKey) },
                                onClick = { onOpenVodDetail(item) },
                                posterContent = posterContent,
                                modifier = Modifier.onPreviewKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyDown) {
                                        val code = ev.nativeKeyEvent.keyCode
                                        val cols = 6
                                        val col = idx % cols
                                        if (code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) {
                                            if (col < cols - 1 && idx + 1 < filteredResults.size) {
                                                runCatching { spFocusRequesters[idx + 1]?.requestFocus() }
                                            }
                                            return@onPreviewKeyEvent true
                                        } else if (code == android.view.KeyEvent.KEYCODE_DPAD_LEFT) {
                                            if (col > 0) {
                                                runCatching { spFocusRequesters[idx - 1]?.requestFocus() }
                                            }
                                            return@onPreviewKeyEvent true
                                        } else if (code == android.view.KeyEvent.KEYCODE_DPAD_DOWN && idx + cols < filteredResults.size) {
                                            focusSearchGridTarget(idx + cols, movingDown = true)
                                            return@onPreviewKeyEvent true
                                        } else if (code == android.view.KeyEvent.KEYCODE_DPAD_UP && idx >= cols) {
                                            focusSearchGridTarget(idx - cols, movingDown = false)
                                            return@onPreviewKeyEvent true
                                        }
                                    }
                                    false
                                }
                            )
                        }
                    }
                    }
                }
            }
        }
    }

    if (showQrPushDialog) {
        val closeQrFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            runCatching { closeQrFocus.requestFocus() }
        }
        val maxQrHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp.coerceAtMost(520.dp)
        Dialog(
            onDismissRequest = { showQrPushDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .widthIn(max = 420.dp)
                    .heightIn(max = maxQrHeight)
                    .clip(RoundedCornerShape(18.dp))
                    .background(TvSurfaceDark)
                    .border(1.5.dp, TvFocusBorderColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TvSingleLineText(
                    text = "手机扫码推送输入",
                    color = TvTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = qrBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "手机扫码推送二维码",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(64.dp)
                        )
                    }
                }
                TvSingleLineText(
                    text = lanUrl.ifBlank { "局域网推送服务启动中..." },
                    color = TvFocusBorderColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "手机与电视连接同一局域网后扫码打开网页，即可实时推送搜片关键词、影视源接口或弹幕词。",
                    color = TvTextSecondary,
                    fontSize = 12.5.sp
                )
                TvActionButton(
                    text = "关闭",
                    icon = Icons.Rounded.Close,
                    accent = true,
                    focusRequester = closeQrFocus,
                    onClick = { showQrPushDialog = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TvSearchResultCard(
    item: VodItem,
    isLoading: Boolean = false,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    posterContent: @Composable (VodItem, Modifier) -> Unit,
    modifier: Modifier = Modifier
) {
    TvFocusCard(
        onClick = onClick,
        focusScale = 1.055f,
        focusedBorderColor = TvFocusBorderColor.copy(alpha = 0.55f),
        focusedBorderWidth = 2.dp,
        focusRequester = focusRequester,
        onFocused = onFocused,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    ) { isFocused ->
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.82f)
                    .background(TvSurfaceElevated)
            ) {
                posterContent(item, Modifier.fillMaxSize())
                val cardScrimBrush = remember {
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.72f))
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cardScrimBrush)
                )
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x664B5563)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(34.dp),
                            strokeWidth = 3.dp,
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f)
                        )
                    }
                }
                // 左上角站点名
                if (item.siteName.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        TvSingleLineText(
                            text = item.siteName,
                            color = Color(0xFF7DD3FC),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                // 右上角分辨率（灰色半透明底 + 白色字）
                if (item.resolutionLabel.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xA6334155))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        TvSingleLineText(
                            text = item.resolutionLabel,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                // 底部两行：上方对称展示「左：下载速度 | 右：连接延迟」（灰色半透明底），最底行展示集数/更新备注
                val speedText = when {
                    item.speedKbps >= 1024.0 -> String.format(java.util.Locale.US, "%.1fMB/s", item.speedKbps / 1024.0)
                    item.speedKbps > 0.0 -> "${item.speedKbps.toInt()}KB/s"
                    else -> ""
                }
                val speedColor = when {
                    item.speedKbps >= 1024.0 -> Color(0xFF4ADE80)
                    item.speedKbps >= 300.0 -> Color(0xFFFBBF24)
                    else -> Color.White
                }
                val latencyText = when {
                    item.latencyMs >= 1000 -> String.format(java.util.Locale.US, "%.1fs", item.latencyMs / 1000f)
                    item.latencyMs > 0 -> "${item.latencyMs}ms"
                    else -> ""
                }
                val latencyColor = when {
                    item.latencyMs in 1..599 -> Color(0xFF4ADE80)
                    item.latencyMs in 600..1499 -> Color(0xFFFBBF24)
                    else -> Color.White
                }
                if (speedText.isNotBlank() || latencyText.isNotBlank() || item.vodRemarks.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 7.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (speedText.isNotBlank() || latencyText.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (speedText.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color(0xA6334155))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        TvSingleLineText(
                                            text = speedText,
                                            color = speedColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.width(1.dp))
                                }
                                if (latencyText.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(Color(0xA6334155))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        TvSingleLineText(
                                            text = latencyText,
                                            color = latencyColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                        if (item.vodRemarks.isNotBlank()) {
                            TvSingleLineText(
                                text = item.vodRemarks,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
            TvSingleLineText(
                text = item.vodName,
                color = TvTextPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                marquee = isFocused,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
            )
        }
    }
}
