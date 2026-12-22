package com.jaben.jtv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as lazyColumnItemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.jaben.jtv.ui.components.TvActionButton
import com.jaben.jtv.ui.components.TvFocusBorderColor
import com.jaben.jtv.ui.components.TvFocusCard
import com.jaben.jtv.ui.components.TvSingleLineText
import com.jaben.jtv.ui.components.TvSurfaceDark
import com.jaben.jtv.ui.components.TvTextPrimary
import com.jaben.jtv.ui.components.TvTextSecondary
import com.jaben.jtv.ui.components.isDpadConfirmKey
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.jaben.jtv.data.OpenListClient
import com.jaben.jtv.data.OpenListCredentials
import com.jaben.jtv.data.OpenListItem
import kotlinx.coroutines.launch

@Composable
fun OpenListPane(
    credentials: OpenListCredentials,
    autoLoginTrigger: Int,
    onCredentialsChange: (OpenListCredentials) -> Unit,
    onPlayVideo: (folderPath: String, folderItems: List<OpenListItem>, target: OpenListItem) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var serverInput by remember(credentials.serverUrl) { mutableStateOf(credentials.serverUrl) }
    var userInput by remember(credentials.username) { mutableStateOf(credentials.username) }
    var passInput by remember(credentials.password) { mutableStateOf(credentials.password) }

    var isLoggedIn by remember { mutableStateOf(credentials.token.isNotBlank() && credentials.serverUrl.isNotBlank()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var currentPath by remember { mutableStateOf("/") }
    var items by remember { mutableStateOf<List<OpenListItem>>(emptyList()) }
    var viewMode by remember { mutableStateOf(OpenListClient.loadViewMode(context)) } // "list" | "grid"

    var viewingImageIndex by remember { mutableStateOf<Int?>(null) }
    val imageItems = remember(items) { items.filter { it.isImage } }

    fun loadDirectory(creds: OpenListCredentials, path: String, refresh: Boolean = false) {
        scope.launch {
            isLoading = true
            errorMsg = null
            val res = OpenListClient.listDir(context, creds, path, refresh)
            isLoading = false
            res.onSuccess { list ->
                val latest = OpenListClient.loadCredentials(context)
                onCredentialsChange(latest)
                isLoggedIn = true
                currentPath = path.ifBlank { "/" }
                items = list
            }.onFailure { err ->
                errorMsg = err.message ?: "读取目录失败"
                if (items.isEmpty() && !creds.isConfigured) {
                    isLoggedIn = false
                }
            }
        }
    }

    fun doLogin(url: String, user: String, pass: String) {
        scope.launch {
            isLoading = true
            errorMsg = null
            val res = OpenListClient.login(context, url, user, pass)
            res.onSuccess { newCreds ->
                onCredentialsChange(newCreds)
                isLoggedIn = true
                loadDirectory(newCreds, "/", refresh = false)
            }.onFailure { err ->
                isLoading = false
                errorMsg = err.message ?: "登录失败，请检查服务地址和账号密码"
            }
        }
    }

    LaunchedEffect(Unit) {
        if (credentials.token.isNotBlank() && credentials.serverUrl.isNotBlank()) {
            loadDirectory(credentials, currentPath, refresh = false)
        } else if (credentials.isConfigured) {
            doLogin(credentials.serverUrl, credentials.username, credentials.password)
        }
    }

    LaunchedEffect(autoLoginTrigger) {
        if (autoLoginTrigger > 0) {
            val latest = OpenListClient.loadCredentials(context)
            serverInput = latest.serverUrl
            userInput = latest.username
            passInput = latest.password
            if (latest.isConfigured) {
                doLogin(latest.serverUrl, latest.username, latest.password)
            }
        }
    }

    BackHandler(enabled = true) {
        if (viewingImageIndex != null) {
            viewingImageIndex = null
        } else if (isLoggedIn && currentPath != "/") {
            loadDirectory(credentials, OpenListClient.parentPath(currentPath), refresh = false)
        } else {
            onExit()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 顶部网盘选择栏（当前仅 OpenList，预留扩展）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 104.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TvActionButton(
                text = "OpenList",
                icon = Icons.Rounded.Cloud,
                selected = true,
                accent = true,
                fontSize = 15.5.sp,
                onClick = {}
            )

            if (isLoggedIn) {
                TvActionButton(
                    text = "上一级",
                    icon = Icons.Rounded.ArrowUpward,
                    fontSize = 14.5.sp,
                    onClick = {
                        if (currentPath != "/") {
                            loadDirectory(credentials, OpenListClient.parentPath(currentPath), refresh = false)
                        }
                    }
                )
                TvActionButton(
                    text = "刷新",
                    icon = Icons.Rounded.Refresh,
                    fontSize = 14.5.sp,
                    onClick = { loadDirectory(credentials, currentPath, refresh = true) }
                )
                TvActionButton(
                    text = "退出登录",
                    icon = Icons.Rounded.Logout,
                    fontSize = 14.5.sp,
                    onClick = {
                        OpenListClient.clearToken(context)
                        val cleared = credentials.copy(token = "")
                        onCredentialsChange(cleared)
                        isLoggedIn = false
                        items = emptyList()
                        currentPath = "/"
                        errorMsg = null
                    }
                )
                Spacer(Modifier.weight(1f))

                // 右上角长方形分段按钮：左正方形=列表，右正方形=缩略图
                OpenListViewModeToggle(
                    viewMode = viewMode,
                    onChange = { mode ->
                        viewMode = mode
                        OpenListClient.saveViewMode(context, mode)
                    }
                )
            }
        }

        if (!isLoggedIn) {
            OpenListLoginForm(
                serverUrl = serverInput,
                username = userInput,
                password = passInput,
                isLoading = isLoading,
                errorMsg = errorMsg,
                onServerChange = { serverInput = it },
                onUserChange = { userInput = it },
                onPassChange = { passInput = it },
                onSubmit = { doLogin(serverInput, userInput, passInput) },
                modifier = Modifier.weight(1f)
            )
        } else {
            // 当前路径面包屑
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = TvFocusBorderColor,
                    modifier = Modifier.size(18.dp)
                )
                TvSingleLineText(
                    text = "当前路径：$currentPath  （共 ${items.size} 项 · 按名称排序）",
                    color = TvTextSecondary,
                    fontSize = 13.5.sp,
                    modifier = Modifier.weight(1f)
                )
            }

            if (errorMsg != null) {
                TvSingleLineText(
                    text = "提示：$errorMsg",
                    color = Color(0xFFF87171),
                    fontSize = 13.5.sp
                )
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = TvFocusBorderColor)
                        Text("正在加载 OpenList 目录…", color = TvTextSecondary, fontSize = 14.sp)
                    }
                }
            } else if (items.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("当前目录为空", color = TvTextSecondary, fontSize = 15.sp)
                }
            } else if (viewMode == "list") {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    lazyColumnItemsIndexed(items = items, key = { _, it -> it.path }) { _, item ->
                        OpenListListRow(
                            item = item,
                            credentials = credentials,
                            onClick = {
                                when {
                                    item.isDir -> loadDirectory(credentials, item.path, refresh = false)
                                    item.isVideo -> onPlayVideo(currentPath, items, item)
                                    item.isImage -> {
                                        val idx = imageItems.indexOfFirst { it.path == item.path }
                                        if (idx >= 0) viewingImageIndex = idx
                                    }
                                    else -> onPlayVideo(currentPath, items, item)
                                }
                            }
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    itemsIndexed(items = items, key = { _, it -> it.path }) { _, item ->
                        OpenListGridCard(
                            item = item,
                            credentials = credentials,
                            onClick = {
                                when {
                                    item.isDir -> loadDirectory(credentials, item.path, refresh = false)
                                    item.isVideo -> onPlayVideo(currentPath, items, item)
                                    item.isImage -> {
                                        val idx = imageItems.indexOfFirst { it.path == item.path }
                                        if (idx >= 0) viewingImageIndex = idx
                                    }
                                    else -> onPlayVideo(currentPath, items, item)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // 图片全屏预览弹窗
    val imgIdx = viewingImageIndex
    if (imgIdx != null && imgIdx in imageItems.indices) {
        OpenListImagePreviewDialog(
            images = imageItems,
            initialIndex = imgIdx,
            credentials = credentials,
            onDismiss = { viewingImageIndex = null }
        )
    }
}

@Composable
private fun OpenListViewModeToggle(
    viewMode: String,
    onChange: (String) -> Unit
) {
    val activeBg = TvFocusBorderColor
    val inactiveBg = TvSurfaceDark
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(inactiveBg)
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isList = viewMode == "list"
        val isGrid = viewMode == "grid"
        var listFocused by remember { mutableStateOf(false) }
        var gridFocused by remember { mutableStateOf(false) }

        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isList) activeBg else Color.Transparent)
                .border(
                    width = if (listFocused) 2.dp else 0.dp,
                    color = if (listFocused) Color.White else Color.Transparent,
                    shape = RoundedCornerShape(8.dp)
                )
                .onFocusChanged { listFocused = it.isFocused }
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyUp && isDpadConfirmKey(ev.nativeKeyEvent.keyCode)) {
                        onChange("list")
                        true
                    } else false
                }
                .focusable()
                .clickable { onChange("list") },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ViewList,
                contentDescription = "列表视图",
                tint = if (isList) Color.Black else TvTextPrimary.copy(alpha = 0.85f),
                modifier = Modifier.size(21.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isGrid) activeBg else Color.Transparent)
                .border(
                    width = if (gridFocused) 2.dp else 0.dp,
                    color = if (gridFocused) Color.White else Color.Transparent,
                    shape = RoundedCornerShape(8.dp)
                )
                .onFocusChanged { gridFocused = it.isFocused }
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyUp && isDpadConfirmKey(ev.nativeKeyEvent.keyCode)) {
                        onChange("grid")
                        true
                    } else false
                }
                .focusable()
                .clickable { onChange("grid") },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.GridView,
                contentDescription = "缩略图视图",
                tint = if (isGrid) Color.Black else TvTextPrimary.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun OpenListLoginForm(
    serverUrl: String,
    username: String,
    password: String,
    isLoading: Boolean,
    errorMsg: String?,
    onServerChange: (String) -> Unit,
    onUserChange: (String) -> Unit,
    onPassChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val loginBtnFocus = remember { FocusRequester() }
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = TvSurfaceDark.copy(alpha = 0.92f),
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "登录 OpenList",
                    color = TvTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "填写服务地址、用户名和密码；也可直接扫右上角二维码在手机网页端快速输入并推送。",
                    color = TvTextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = onServerChange,
                    label = { Text("服务地址（如 http://192.168.100.10:5244）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = onUserChange,
                    label = { Text("登录用户名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = onPassChange,
                    label = { Text("登录密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg,
                        color = Color(0xFFF87171),
                        fontSize = 13.sp
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp).padding(end = 4.dp),
                            strokeWidth = 2.5.dp,
                            color = TvFocusBorderColor
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    TvActionButton(
                        text = if (isLoading) "正在登录…" else "登录 OpenList",
                        icon = Icons.Rounded.Login,
                        accent = true,
                        fontSize = 15.5.sp,
                        focusRequester = loginBtnFocus,
                        onClick = { if (!isLoading) onSubmit() }
                    )
                }
            }
        }
    }
}

@Composable
private fun OpenListThumb(
    item: OpenListItem,
    credentials: OpenListCredentials,
    modifier: Modifier = Modifier,
    iconSize: Int = 34
) {
    val context = LocalContext.current
    var fallbackRawUrl by remember(item.path, item.thumb) { mutableStateOf("") }
    LaunchedEffect(item.path, item.thumb, item.isImage) {
        if (item.thumb.isBlank() && item.isImage) {
            OpenListClient.getFile(context, credentials, item.path).onSuccess { detail ->
                fallbackRawUrl = detail.rawUrl
            }
        }
    }
    val modelUrl = item.thumb.ifBlank { fallbackRawUrl }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        val iconVec = when {
            item.isDir -> Icons.Rounded.Folder
            item.isVideo -> Icons.Rounded.VideoFile
            item.isImage -> Icons.Rounded.Image
            item.isAudio -> Icons.Rounded.AudioFile
            else -> Icons.Rounded.InsertDriveFile
        }
        val iconTint = when {
            item.isDir -> Color(0xFFFBBF24)
            item.isVideo -> TvFocusBorderColor
            item.isImage -> Color(0xFF34D399)
            item.isAudio -> Color(0xFFA78BFA)
            else -> TvTextSecondary
        }
        Icon(
            imageVector = iconVec,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize.dp)
        )
        if ((item.isVideo || item.isImage) && modelUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(modelUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun OpenListListRow(
    item: OpenListItem,
    credentials: OpenListCredentials,
    onClick: () -> Unit
) {
    TvFocusCard(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        containerColor = TvSurfaceDark,
        focusedBorderColor = TvFocusBorderColor.copy(alpha = 0.85f),
        focusedBorderWidth = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) { _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OpenListThumb(
                item = item,
                credentials = credentials,
                modifier = Modifier.width(68.dp).height(44.dp),
                iconSize = 26
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.name,
                    color = TvTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildString {
                    append(
                        when {
                            item.isDir -> "文件夹"
                            item.isVideo -> "视频"
                            item.isImage -> "图片"
                            item.isAudio -> "音频"
                            else -> "文件"
                        }
                    )
                    val sz = OpenListClient.formatSize(item.size)
                    if (!item.isDir && sz.isNotBlank()) append(" · $sz")
                }
                Text(
                    text = meta,
                    color = TvTextSecondary,
                    fontSize = 12.5.sp,
                    maxLines = 1
                )
            }
            if (item.isDir) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = TvTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun OpenListGridCard(
    item: OpenListItem,
    credentials: OpenListCredentials,
    onClick: () -> Unit
) {
    TvFocusCard(
        onClick = onClick,
        focusScale = 1.045f,
        shape = RoundedCornerShape(12.dp),
        containerColor = TvSurfaceDark,
        focusedBorderColor = TvFocusBorderColor.copy(alpha = 0.85f),
        focusedBorderWidth = 2.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) { _ ->
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f)) {
                OpenListThumb(
                    item = item,
                    credentials = credentials,
                    modifier = Modifier.fillMaxSize(),
                    iconSize = 38
                )
                val badge = when {
                    item.isDir -> "文件夹"
                    item.isVideo -> OpenListClient.formatSize(item.size).ifBlank { "视频" }
                    item.isImage -> "图片"
                    else -> OpenListClient.formatSize(item.size)
                }
                if (badge.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        TvSingleLineText(text = badge, color = Color.White, fontSize = 11.sp)
                    }
                }
            }
            TvSingleLineText(
                text = item.name,
                color = TvTextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun OpenListImagePreviewDialog(
    images: List<OpenListItem>,
    initialIndex: Int,
    credentials: OpenListCredentials,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var idx by remember { mutableIntStateOf(initialIndex) }
    val cur = images[idx]
    var fullUrl by remember(cur.path) { mutableStateOf(cur.thumb) }
    LaunchedEffect(cur.path) {
        OpenListClient.getFile(context, credentials, cur.path).onSuccess { d ->
            if (d.rawUrl.isNotBlank()) fullUrl = d.rawUrl
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown) {
                        when (ev.nativeKeyEvent.keyCode) {
                            android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                if (idx + 1 < images.size) idx++
                                true
                            }
                            android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                if (idx > 0) idx--
                                true
                            }
                            android.view.KeyEvent.KEYCODE_BACK -> {
                                onDismiss()
                                true
                            }
                            else -> false
                        }
                    } else false
                }
                .focusable()
        ) {
            if (fullUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(fullUrl).crossfade(true).build(),
                    contentDescription = cur.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(28.dp)
                )
            } else {
                CircularProgressIndicator(
                    color = TvFocusBorderColor,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            Text(
                text = "${cur.name}  (${idx + 1}/${images.size})  ·  左右键切换 / 返回关闭",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}
