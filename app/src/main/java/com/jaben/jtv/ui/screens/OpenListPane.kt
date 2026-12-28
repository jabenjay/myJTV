package com.jaben.jtv.ui.screens

import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.layout.PaddingValues
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as lazyColumnItemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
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
import com.jaben.jtv.data.OpenListPosterScraper
import com.jaben.jtv.ui.components.TvActionButton
import com.jaben.jtv.ui.components.TvFocusBorderColor
import com.jaben.jtv.ui.components.TvFocusCard
import com.jaben.jtv.ui.components.TvSingleLineText
import com.jaben.jtv.ui.components.TvSurfaceDark
import com.jaben.jtv.ui.components.TvTextPrimary
import com.jaben.jtv.ui.components.TvTextSecondary
import com.jaben.jtv.ui.components.isDpadConfirmKey
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.basicMarquee
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.launch

@Composable
fun OpenListPane(
    credentials: OpenListCredentials,
    autoLoginTrigger: Int,
    initialPageMode: String = "hub",
    initialAccountId: String = "",
    initialPath: String = "/",
    initialFocusedPathMap: Map<String, String> = emptyMap(),
    onFocusItemInDir: (dirPath: String, itemPath: String) -> Unit = { _, _ -> },
    onNavStateChange: (pageMode: String, accountId: String, path: String) -> Unit = { _, _, _ -> },
    onCredentialsChange: (OpenListCredentials) -> Unit,
    onPlayVideo: (folderPath: String, folderItems: List<OpenListItem>, target: OpenListItem) -> Unit,
    onExit: () -> Unit,
    getEpisodePositionMs: (folderPath: String, episodeName: String, episodeIndex: Int) -> Long = { _, _, _ -> 0L },
    hubFirstCardFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var accounts by remember { mutableStateOf(OpenListClient.loadAccounts(context)) }
    // 恢复上次所在页面与深层子目录（从播放器返回时回到原文件夹）
    var pageMode by remember { mutableStateOf(initialPageMode.ifBlank { "hub" }) } // "hub" | "form" | "browser"
    var activeAccount by remember {
        mutableStateOf(
            if (initialAccountId.isNotBlank()) {
                accounts.firstOrNull { it.id == initialAccountId } ?: credentials
            } else credentials
        )
    }

    var editingId by remember { mutableStateOf("") }
    var aliasInput by remember { mutableStateOf("") }
    var serverInput by remember { mutableStateOf("") }
    var userInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var currentPath by remember { mutableStateOf(initialPath.ifBlank { "/" }) }

    LaunchedEffect(pageMode, activeAccount.id, currentPath) {
        onNavStateChange(pageMode, activeAccount.id, currentPath)
    }
    var items by remember {
        mutableStateOf<List<OpenListItem>>(
            if (initialPageMode == "browser") {
                OpenListDirCache.get(activeAccount.id, initialPath).orEmpty()
            } else emptyList()
        )
    }
    var viewMode by remember { mutableStateOf(OpenListClient.loadViewMode(context)) } // "list" | "grid"
    val lastWatchedPath = remember(activeAccount.id, activeAccount.serverUrl, currentPath, items, initialFocusedPathMap) {
        OpenListLastWatchedStore.get(context, activeAccount.id, activeAccount.serverUrl, currentPath)
            ?.trim()?.replace(Regex("/+"), "/")?.trimEnd('/')
    }

    var viewingImageIndex by remember { mutableStateOf<Int?>(null) }
    val imageItems = remember(items) { items.filter { it.isImage } }

    val focusedPathByDir = remember { mutableStateMapOf<String, String>().apply { putAll(initialFocusedPathMap) } }
    val itemFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    var pendingFocusFirst by remember { mutableStateOf(false) }
    val transitionFocusAnchor = remember { FocusRequester() }

    fun rememberFocusInDir(dir: String, itemPath: String) {
        val normDir = dir.ifBlank { "/" }
        if (itemPath.isNotBlank()) {
            focusedPathByDir[normDir] = itemPath
            onFocusItemInDir(normDir, itemPath)
        }
    }

    LaunchedEffect(pendingFocusFirst, isLoading, currentPath, items.size, viewMode, pageMode) {
        if (pendingFocusFirst && pageMode == "browser" && !isLoading && items.isNotEmpty()) {
            com.jaben.jtv.data.TvSoundEffectManager.suppressFor(240L)
            val normDir = currentPath.ifBlank { "/" }
            val lastWatchedInDir = OpenListLastWatchedStore.get(context, activeAccount.id, activeAccount.serverUrl, normDir)
            val savedPath = focusedPathByDir[normDir]
            val normLastWatched = lastWatchedInDir?.trim()?.replace(Regex("/+"), "/")?.trimEnd('/')
            val targetIdx = (if (!normLastWatched.isNullOrBlank()) {
                items.indexOfFirst {
                    it.isVideo && it.path.trim().replace(Regex("/+"), "/").trimEnd('/') == normLastWatched
                }.takeIf { it >= 0 }
            } else null) ?: (if (!savedPath.isNullOrBlank()) {
                items.indexOfFirst { it.path == savedPath }.takeIf { it >= 0 }
            } else null) ?: 0
            val targetPath = items[targetIdx].path
            if (viewMode == "list") {
                runCatching { listState.scrollToItem(targetIdx) }
            } else {
                runCatching { gridState.scrollToItem(targetIdx) }
            }
            if (runCatching { itemFocusRequesters[targetPath]?.requestFocus() }.isFailure) {
                withFrameNanos { }
                if (runCatching { itemFocusRequesters[targetPath]?.requestFocus() }.isFailure) {
                    kotlinx.coroutines.delay(20)
                    runCatching { itemFocusRequesters[targetPath]?.requestFocus() }
                }
            }
            pendingFocusFirst = false
        }
    }

    fun refreshAccounts() {
        accounts = OpenListClient.loadAccounts(context)
    }

    fun openAddForm() {
        editingId = ""
        aliasInput = ""
        serverInput = ""
        userInput = ""
        passInput = ""
        errorMsg = null
        pageMode = "form"
    }

    fun openEditForm(acc: OpenListCredentials) {
        editingId = acc.id
        aliasInput = acc.alias
        serverInput = acc.serverUrl
        userInput = acc.username
        passInput = acc.password
        errorMsg = null
        pageMode = "form"
    }

    fun loadDirectory(creds: OpenListCredentials, path: String, refresh: Boolean = false) {
        val normPath = path.ifBlank { "/" }
        if (refresh && isRefreshing) return
        if (refresh) {
            OpenListDirCache.invalidateSubtree(creds.id, normPath)
        }
        val cached = if (!refresh) OpenListDirCache.get(creds.id, normPath) else null
        if (cached != null) {
            // 命中内存缓存：先将焦点暂存至隐形锚点，再同步切换目录，避免旧项卸载时焦点闪回左上角 JTV
            com.jaben.jtv.data.TvSoundEffectManager.suppressFor(280L)
            runCatching { transitionFocusAnchor.requestFocus() }
            activeAccount = creds
            onCredentialsChange(creds)
            currentPath = normPath
            items = cached
            errorMsg = null
            isLoading = false
            pageMode = "browser"
            pendingFocusFirst = true
            return
        }
        if (!refresh) pendingFocusFirst = true
        scope.launch {
            // 已有列表时保持显示，仅在首次空列表加载时显示全屏加载圈，防止卸载列表丢焦点
            if (items.isEmpty()) isLoading = true
            if (refresh) isRefreshing = true
            errorMsg = null
            val res = OpenListClient.listDir(context, creds, normPath, refresh)
            isLoading = false
            if (refresh) isRefreshing = false
            res.onSuccess { list ->
                com.jaben.jtv.data.TvSoundEffectManager.suppressFor(280L)
                runCatching { transitionFocusAnchor.requestFocus() }
                OpenListDirCache.put(creds.id, normPath, list)
                refreshAccounts()
                val latest = accounts.firstOrNull { it.id == creds.id } ?: creds
                activeAccount = latest
                onCredentialsChange(latest)
                currentPath = normPath
                items = list
                pageMode = "browser"
                if (!refresh) {
                    pendingFocusFirst = true
                } else {
                    Toast.makeText(context, "已刷新（共 ${list.size} 项）", Toast.LENGTH_SHORT).show()
                }
            }.onFailure { err ->
                val msg = err.message ?: "读取目录失败"
                errorMsg = msg
                if (refresh) {
                    Toast.makeText(context, "刷新失败：$msg", Toast.LENGTH_SHORT).show()
                }
                if (pageMode != "browser") {
                    openEditForm(creds)
                    errorMsg = err.message ?: "登录失败，请检查账号密码"
                }
            }
        }
    }

    fun openAccount(acc: OpenListCredentials) {
        activeAccount = acc
        onCredentialsChange(acc)
        currentPath = "/"
        items = emptyList()
        errorMsg = null
        pageMode = "browser"
        if (acc.token.isNotBlank() && acc.serverUrl.isNotBlank()) {
            loadDirectory(acc, "/", refresh = false)
        } else if (acc.isConfigured) {
            scope.launch {
                isLoading = true
                errorMsg = null
                val res = OpenListClient.login(
                    context = context,
                    serverUrl = acc.serverUrl,
                    username = acc.username,
                    password = acc.password,
                    alias = acc.alias,
                    id = acc.id
                )
                res.onSuccess { loggedIn ->
                    refreshAccounts()
                    activeAccount = loggedIn
                    onCredentialsChange(loggedIn)
                    loadDirectory(loggedIn, "/", refresh = false)
                }.onFailure { err ->
                    isLoading = false
                    openEditForm(acc)
                    errorMsg = err.message ?: "登录失败，请检查服务地址和账号密码"
                }
            }
        } else {
            openEditForm(acc)
        }
    }

    fun doLoginAndSave(id: String, alias: String, url: String, user: String, pass: String) {
        scope.launch {
            isLoading = true
            errorMsg = null
            val res = OpenListClient.login(
                context = context,
                serverUrl = url,
                username = user,
                password = pass,
                alias = alias,
                id = id
            )
            isLoading = false
            res.onSuccess { saved ->
                refreshAccounts()
                activeAccount = saved
                onCredentialsChange(saved)
                Toast.makeText(context, "已保存「${saved.displayName}」", Toast.LENGTH_SHORT).show()
                // 添加/保存成功后返回大图标列表
                pageMode = "hub"
            }.onFailure { err ->
                errorMsg = err.message ?: "登录失败，请检查服务地址和账号密码"
                pageMode = "form"
            }
        }
    }

    // 从播放器返回时自动重新加载原所在目录
    LaunchedEffect(Unit) {
        if (initialPageMode == "browser" && activeAccount.serverUrl.isNotBlank()) {
            loadDirectory(activeAccount, initialPath.ifBlank { "/" }, refresh = false)
        }
    }

    // 接收手机扫码推送过来的 OpenList 配置
    LaunchedEffect(autoLoginTrigger) {
        if (autoLoginTrigger > 0) {
            val latestList = OpenListClient.loadAccounts(context)
            accounts = latestList
            val latest = credentials.takeIf { it.serverUrl.isNotBlank() }
                ?: latestList.lastOrNull()
                ?: OpenListClient.loadCredentials(context)
            editingId = latest.id
            aliasInput = latest.alias
            serverInput = latest.serverUrl
            userInput = latest.username
            passInput = latest.password
            if (latest.isConfigured) {
                doLoginAndSave(latest.id, latest.alias, latest.serverUrl, latest.username, latest.password)
            } else {
                pageMode = "form"
            }
        }
    }

    BackHandler(enabled = true) {
        when {
            viewingImageIndex != null -> viewingImageIndex = null
            pageMode == "browser" && currentPath != "/" -> {
                loadDirectory(activeAccount, OpenListClient.parentPath(currentPath), refresh = false)
            }
            pageMode == "browser" -> {
                pageMode = "hub"
                errorMsg = null
            }
            pageMode == "form" -> {
                pageMode = "hub"
                errorMsg = null
            }
            else -> onExit()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 104.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (pageMode) {
                "hub" -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cloud,
                            contentDescription = null,
                            tint = TvFocusBorderColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "网盘资源",
                            color = TvTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Text(
                        text = "选择已添加的网盘，或点击右侧「+」新增",
                        color = TvTextSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                "form" -> {
                    TvActionButton(
                        text = "返回列表",
                        icon = Icons.Rounded.ArrowBack,
                        fontSize = 14.5.sp,
                        onClick = {
                            pageMode = "hub"
                            errorMsg = null
                        }
                    )
                    TvActionButton(
                        text = if (editingId.isBlank()) "添加 OpenList" else "编辑 OpenList",
                        icon = Icons.Rounded.Cloud,
                        selected = true,
                        accent = true,
                        fontSize = 15.sp,
                        onClick = {}
                    )
                }
                else -> {
                    TvActionButton(
                        text = "返回列表",
                        icon = Icons.Rounded.ArrowBack,
                        fontSize = 14.5.sp,
                        onClick = {
                            pageMode = "hub"
                            errorMsg = null
                        }
                    )
                    TvActionButton(
                        text = activeAccount.displayName,
                        icon = Icons.Rounded.Cloud,
                        selected = true,
                        accent = true,
                        fontSize = 15.sp,
                        onClick = {}
                    )
                    TvActionButton(
                        text = "上一级",
                        icon = Icons.Rounded.ArrowUpward,
                        fontSize = 14.5.sp,
                        onClick = {
                            if (currentPath != "/") {
                                loadDirectory(activeAccount, OpenListClient.parentPath(currentPath), refresh = false)
                            }
                        }
                    )
                    TvActionButton(
                        text = if (isRefreshing) "刷新中..." else "刷新",
                        icon = Icons.Rounded.Refresh,
                        fontSize = 14.5.sp,
                        onClick = { loadDirectory(activeAccount, currentPath, refresh = true) }
                    )
                    TvActionButton(
                        text = "编辑",
                        icon = Icons.Rounded.Edit,
                        fontSize = 14.5.sp,
                        onClick = { openEditForm(activeAccount) }
                    )
                    TvActionButton(
                        text = "退出登录",
                        icon = Icons.Rounded.Logout,
                        fontSize = 14.5.sp,
                        onClick = {
                            OpenListClient.clearToken(context, activeAccount.id)
                            refreshAccounts()
                            activeAccount = activeAccount.copy(token = "")
                            onCredentialsChange(activeAccount)
                            items = emptyList()
                            currentPath = "/"
                            errorMsg = null
                            pageMode = "hub"
                        }
                    )
                    Spacer(Modifier.weight(1f))
                    OpenListViewModeToggle(
                        viewMode = viewMode,
                        onChange = { mode ->
                            viewMode = mode
                            OpenListClient.saveViewMode(context, mode)
                        }
                    )
                }
            }
        }

        when (pageMode) {
            "hub" -> {
                OpenListHubGrid(
                    accounts = accounts,
                    firstCardFocusRequester = hubFirstCardFocusRequester,
                    onOpenAccount = { openAccount(it) },
                    onAddClick = { openAddForm() },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
            "form" -> {
                OpenListLoginForm(
                    isEditing = editingId.isNotBlank(),
                    alias = aliasInput,
                    serverUrl = serverInput,
                    username = userInput,
                    password = passInput,
                    isLoading = isLoading,
                    errorMsg = errorMsg,
                    onAliasChange = { aliasInput = it },
                    onServerChange = { serverInput = it },
                    onUserChange = { userInput = it },
                    onPassChange = { passInput = it },
                    onDelete = if (editingId.isNotBlank()) {
                        {
                            OpenListClient.deleteAccount(context, editingId)
                            refreshAccounts()
                            errorMsg = null
                            pageMode = "hub"
                            Toast.makeText(context, "已删除该网盘", Toast.LENGTH_SHORT).show()
                        }
                    } else null,
                    onCancel = {
                        pageMode = "hub"
                        errorMsg = null
                    },
                    onSubmit = { doLoginAndSave(editingId, aliasInput, serverInput, userInput, passInput) },
                    modifier = Modifier.weight(1f)
                )
            }
            else -> {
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
                            Text(
                                text = "正在加载 OpenList 目录…",
                                color = TvTextSecondary,
                                fontSize = 14.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else if (items.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = "当前目录为空",
                            color = TvTextSecondary,
                            fontSize = 15.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else if (viewMode == "list") {
                    Box(
                        modifier = Modifier
                            .size(1.dp)
                            .alpha(0f)
                            .focusRequester(transitionFocusAnchor)
                            .focusable()
                    )
                    val rowWatchedMap = remember(items, currentPath, lastWatchedPath) {
                        var vIdx = 0
                        buildMap<String, Long> {
                            items.forEach { it ->
                                if (it.isVideo) {
                                    put(it.path, getEpisodePositionMs(currentPath, it.name, vIdx++))
                                }
                            }
                        }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 28.dp)
                    ) {
                        lazyColumnItemsIndexed(items = items, key = { _, it -> it.path }) { _, item ->
                            val req = remember(item.path) { FocusRequester() }
                            DisposableEffect(item.path, req) {
                                itemFocusRequesters[item.path] = req
                                onDispose {
                                    if (itemFocusRequesters[item.path] === req) {
                                        itemFocusRequesters.remove(item.path)
                                    }
                                }
                            }
                            val rowWatchedMs = rowWatchedMap[item.path] ?: 0L
                            OpenListListRow(
                                item = item,
                                credentials = activeAccount,
                                isLastWatched = item.isVideo && !lastWatchedPath.isNullOrBlank() && item.path.trim().replace(Regex("/+"), "/").trimEnd('/') == lastWatchedPath,
                                watchedPositionMs = rowWatchedMs,
                                modifier = Modifier.padding(vertical = 2.dp).focusRequester(req),
                                onClick = {
                                    rememberFocusInDir(currentPath, item.path)
                                    when {
                                        item.isDir -> loadDirectory(activeAccount, item.path, refresh = false)
                                        item.isVideo -> onPlayVideo(currentPath, items, item)
                                        item.isImage -> {
                                            val imgIdx = imageItems.indexOfFirst { it.path == item.path }
                                            if (imgIdx >= 0) viewingImageIndex = imgIdx
                                        }
                                        else -> onPlayVideo(currentPath, items, item)
                                    }
                                }
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(1.dp)
                            .alpha(0f)
                            .focusRequester(transitionFocusAnchor)
                            .focusable()
                    )
                    val gridWatchedMap = remember(items, currentPath, lastWatchedPath) {
                        var vIdx = 0
                        buildMap<String, Long> {
                            items.forEach { it ->
                                if (it.isVideo) {
                                    put(it.path, getEpisodePositionMs(currentPath, it.name, vIdx++))
                                }
                            }
                        }
                    }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(5),
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 28.dp)
                    ) {
                        itemsIndexed(items = items, key = { _, it -> it.path }) { _, item ->
                            val req = remember(item.path) { FocusRequester() }
                            DisposableEffect(item.path, req) {
                                itemFocusRequesters[item.path] = req
                                onDispose {
                                    if (itemFocusRequesters[item.path] === req) {
                                        itemFocusRequesters.remove(item.path)
                                    }
                                }
                            }
                            val cardWatchedMs = gridWatchedMap[item.path] ?: 0L
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                OpenListGridCard(
                                    item = item,
                                    credentials = activeAccount,
                                    isLastWatched = item.isVideo && !lastWatchedPath.isNullOrBlank() && item.path.trim().replace(Regex("/+"), "/").trimEnd('/') == lastWatchedPath,
                                    watchedPositionMs = cardWatchedMs,
                                    modifier = Modifier.focusRequester(req),
                                    onClick = {
                                        rememberFocusInDir(currentPath, item.path)
                                        when {
                                            item.isDir -> loadDirectory(activeAccount, item.path, refresh = false)
                                            item.isVideo -> onPlayVideo(currentPath, items, item)
                                            item.isImage -> {
                                                val imgIdx = imageItems.indexOfFirst { it.path == item.path }
                                                if (imgIdx >= 0) viewingImageIndex = imgIdx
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
        }
    }

    val imgIdx = viewingImageIndex
    if (imgIdx != null && imgIdx in imageItems.indices) {
        OpenListImagePreviewDialog(
            images = imageItems,
            initialIndex = imgIdx,
            credentials = activeAccount,
            onDismiss = { viewingImageIndex = null }
        )
    }
}

@Composable
private fun OpenListHubGrid(
    accounts: List<OpenListCredentials>,
    onOpenAccount: (OpenListCredentials) -> Unit,
    onAddClick: () -> Unit,
    firstCardFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 188.dp),
        modifier = modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 28.dp)
    ) {
        itemsIndexed(items = accounts, key = { _, a -> a.id }) { idx, acc ->
            TvFocusCard(
                onClick = { onOpenAccount(acc) },
                focusScale = 1.035f,
                shape = RoundedCornerShape(18.dp),
                containerColor = TvSurfaceDark.copy(alpha = 0.94f),
                focusedBorderColor = TvFocusBorderColor,
                focusedBorderWidth = 2.5.dp,
                focusRequester = if (idx == 0) firstCardFocusRequester else null,
                modifier = Modifier
                    .padding(vertical = 6.dp)
                    .fillMaxWidth()
                    .height(176.dp)
            ) { focused ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (focused) TvFocusBorderColor.copy(alpha = 0.24f)
                                else Color.White.copy(alpha = 0.08f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cloud,
                            contentDescription = null,
                            tint = TvFocusBorderColor,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = acc.displayName,
                        color = TvTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "OpenList",
                        color = TvTextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 右侧「+」添加按钮卡片
        item(key = "__add_openlist__") {
            TvFocusCard(
                onClick = onAddClick,
                focusScale = 1.035f,
                shape = RoundedCornerShape(18.dp),
                containerColor = TvSurfaceDark.copy(alpha = 0.65f),
                focusedBorderColor = TvFocusBorderColor,
                focusedBorderWidth = 2.5.dp,
                modifier = Modifier
                    .padding(vertical = 6.dp)
                    .fillMaxWidth()
                    .height(176.dp)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(18.dp)
                    )
            ) { focused ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (focused) TvFocusBorderColor.copy(alpha = 0.24f)
                                else Color.White.copy(alpha = 0.08f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "添加 OpenList",
                            tint = if (focused) TvFocusBorderColor else TvTextPrimary,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "添加网盘",
                        color = TvTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "OpenList",
                        color = TvTextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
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
    isEditing: Boolean,
    alias: String,
    serverUrl: String,
    username: String,
    password: String,
    isLoading: Boolean,
    errorMsg: String?,
    onAliasChange: (String) -> Unit,
    onServerChange: (String) -> Unit,
    onUserChange: (String) -> Unit,
    onPassChange: (String) -> Unit,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val loginBtnFocus = remember { FocusRequester() }
    val formScroll = rememberScrollState()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(formScroll)
            .padding(top = 6.dp, bottom = 28.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = TvSurfaceDark.copy(alpha = 0.94f),
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isEditing) "编辑 OpenList" else "添加 OpenList",
                    color = TvTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "可扫右上角二维码在手机网页端快速填写并推送",
                    color = TvTextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedTextField(
                    value = alias,
                    onValueChange = onAliasChange,
                    label = {
                        Text(
                            text = "别名（如 飞牛NAS）",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = onServerChange,
                    label = {
                        Text(
                            text = "服务地址（如 http://192.168.100.10:5244）",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = onUserChange,
                    label = {
                        Text(
                            text = "登录用户名",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = onPassChange,
                    label = {
                        Text(
                            text = "登录密码",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg,
                        color = Color(0xFFF87171),
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvActionButton(
                            text = "取消",
                            icon = Icons.Rounded.Close,
                            fontSize = 14.5.sp,
                            onClick = onCancel
                        )
                        if (onDelete != null) {
                            TvActionButton(
                                text = "删除",
                                icon = Icons.Rounded.Delete,
                                fontSize = 14.5.sp,
                                onClick = onDelete
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp).padding(end = 4.dp),
                                strokeWidth = 2.5.dp,
                                color = TvFocusBorderColor
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        TvActionButton(
                            text = if (isLoading) "正在验证…" else "登录并保存",
                            icon = Icons.Rounded.Login,
                            accent = true,
                            fontSize = 15.sp,
                            focusRequester = loginBtnFocus,
                            onClick = { if (!isLoading) onSubmit() }
                        )
                    }
                }
            }
        }
    }
}

private const val OPENLIST_THUMB_MISS_PREFS = "openlist_thumb_miss_cache"
private const val OPENLIST_THUMB_MISS_TTL_MS = 24L * 60L * 60L * 1000L

// 电视端限制为单路后台抽帧，避免多路 MediaMetadataRetriever 抢占解码器与主线程造成选片卡顿
private val openListThumbSemaphore = Semaphore(1)

// 播放器打开期间立即暂停后台抽帧，避免与 ExoPlayer 争夺硬件解码器与网络带宽
object OpenListThumbThrottle {
    @Volatile
    var isVideoPlaybackActive: Boolean = false
}

// 记录每个 OpenList 文件夹内上一次播放的视频文件（持久化到 SharedPreferences，切集/重启后均保留）
object OpenListLastWatchedStore {
    private const val PREFS_NAME = "jtv_openlist_last_watched"

    private fun normDir(path: String): String {
        val trimmed = path.trim().replace(Regex("/+"), "/")
        if (trimmed.isBlank() || trimmed == "/") return "/"
        return trimmed.trimEnd('/').ifBlank { "/" }
    }

    private fun parentDirOf(filePath: String): String {
        val norm = filePath.trim().replace(Regex("/+"), "/").trimEnd('/')
        val idx = norm.lastIndexOf('/')
        return if (idx <= 0) "/" else normDir(norm.substring(0, idx))
    }

    fun save(context: android.content.Context, accountId: String, serverUrl: String, filePath: String) {
        if (filePath.isBlank()) return
        val dir = parentDirOf(filePath)
        val now = System.currentTimeMillis()
        val editor = context.applicationContext.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE).edit()
        if (accountId.isNotBlank()) {
            editor.putString("acc|$accountId|$dir", filePath)
            editor.putLong("acc_ts|$accountId|$dir", now)
        }
        if (serverUrl.isNotBlank()) {
            val srv = serverUrl.trim().trimEnd('/')
            editor.putString("srv|$srv|$dir", filePath)
            editor.putLong("srv_ts|$srv|$dir", now)
        }
        editor.commit()
    }

    fun get(context: android.content.Context, accountId: String, serverUrl: String, dirPath: String): String? {
        val dir = normDir(dirPath)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val accPath = if (accountId.isNotBlank()) prefs.getString("acc|$accountId|$dir", null)?.takeIf { it.isNotBlank() } else null
        val accTs = if (accPath != null) prefs.getLong("acc_ts|$accountId|$dir", 0L) else -1L
        val srv = serverUrl.trim().trimEnd('/')
        val srvPath = if (srv.isNotBlank()) prefs.getString("srv|$srv|$dir", null)?.takeIf { it.isNotBlank() } else null
        val srvTs = if (srvPath != null) prefs.getLong("srv_ts|$srv|$dir", 0L) else -1L
        return when {
            accPath != null && srvPath != null -> if (srvTs > accTs) srvPath else accPath
            accPath != null -> accPath
            else -> srvPath
        }
    }
}

// 内存目录缓存（跨播放器返回保留）：返回上一级或从播放器退回时零延迟恢复列表，防止卸载列表导致焦点先跳到左上角 JTV
private object OpenListDirCache {
    private val map = java.util.concurrent.ConcurrentHashMap<String, List<OpenListItem>>()
    fun key(accountId: String, path: String): String = "$accountId|${path.ifBlank { "/" }}"
    fun get(accountId: String, path: String): List<OpenListItem>? = map[key(accountId, path)]
    fun put(accountId: String, path: String, list: List<OpenListItem>) {
        if (map.size > 120) map.clear()
        map[key(accountId, path)] = list
    }
    fun invalidateSubtree(accountId: String, path: String) {
        val norm = path.ifBlank { "/" }.trimEnd('/').ifEmpty { "/" }
        val prefix = "$accountId|$norm"
        map.keys.removeAll { k ->
            k == prefix || (norm == "/" && k.startsWith("$accountId|/")) || k.startsWith("$prefix/")
        }
    }
}

private fun openListThumbCacheDir(context: android.content.Context): File {
    // 使用 filesDir 而非 cacheDir，确保重启/关机或系统清理缓存后缩略图依然持久保留
    val dir = File(context.filesDir, "openlist_thumbs")
    if (!dir.exists()) dir.mkdirs()
    return dir
}

private fun openListThumbCacheFile(context: android.content.Context, serverUrl: String, item: OpenListItem): File {
    val dir = openListThumbCacheDir(context)
    val rawKey = "${serverUrl}|${item.path}|${item.size}|${item.modified}"
    val digest = MessageDigest.getInstance("SHA-256").digest(rawKey.toByteArray(Charsets.UTF_8))
    val hex = buildString(digest.size * 2) {
        for (b in digest) append(String.format("%02x", b))
    }.take(24)
    return File(dir, "${hex}_v2.jpg")
}

private fun isThumbExtractionRecentlyFailed(context: android.content.Context, key: String): Boolean {
    val prefs = context.applicationContext.getSharedPreferences(OPENLIST_THUMB_MISS_PREFS, android.content.Context.MODE_PRIVATE)
    val missAt = prefs.getLong(key, 0L)
    return missAt > 0L && (System.currentTimeMillis() - missAt) < OPENLIST_THUMB_MISS_TTL_MS
}

private fun markThumbExtractionFailed(context: android.content.Context, key: String) {
    val prefs = context.applicationContext.getSharedPreferences(OPENLIST_THUMB_MISS_PREFS, android.content.Context.MODE_PRIVATE)
    prefs.edit().putLong(key, System.currentTimeMillis()).apply()
}

private suspend fun extractVideoThumbToCache(
    context: android.content.Context,
    rawUrl: String,
    headers: Map<String, String>,
    outFile: File
): Boolean = withContext(Dispatchers.IO) {
    if (outFile.exists() && outFile.length() > 128L) return@withContext true
    if (OpenListThumbThrottle.isVideoPlaybackActive) return@withContext false
    val missKey = outFile.nameWithoutExtension
    if (isThumbExtractionRecentlyFailed(context, missKey)) return@withContext false

    openListThumbSemaphore.withPermit {
        if (outFile.exists() && outFile.length() > 128L) return@withPermit true
        if (OpenListThumbThrottle.isVideoPlaybackActive) return@withPermit false
        val ok = kotlinx.coroutines.withTimeoutOrNull(6_000L) {
            var mmr: MediaMetadataRetriever? = null
            try {
                mmr = MediaMetadataRetriever()
                val reqHeaders = HashMap<String, String>()
                reqHeaders["User-Agent"] = "JTV-OpenList/1.0"
                headers.forEach { (k, v) -> if (v.isNotBlank()) reqHeaders[k] = v }
                mmr.setDataSource(rawUrl, reqHeaders)
                if (OpenListThumbThrottle.isVideoPlaybackActive) return@withTimeoutOrNull false
                fun grabFrame(us: Long): Bitmap? {
                    return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                        mmr.getScaledFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 288, 162)
                    } else {
                        mmr.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }
                }
                fun frameBrightnessScore(b: Bitmap): Double {
                    val w = b.width
                    val h = b.height
                    if (w <= 0 || h <= 0) return 0.0
                    val cols = 10
                    val rows = 6
                    var sum = 0.0
                    var count = 0
                    for (cy in 0 until rows) {
                        val y = ((cy + 0.5) * h / rows).toInt().coerceIn(0, h - 1)
                        for (cx in 0 until cols) {
                            val x = ((cx + 0.5) * w / cols).toInt().coerceIn(0, w - 1)
                            val px = b.getPixel(x, y)
                            val r = (px shr 16) and 0xFF
                            val g = (px shr 8) and 0xFF
                            val bl = px and 0xFF
                            sum += (0.299 * r + 0.587 * g + 0.114 * bl)
                            count++
                        }
                    }
                    return if (count > 0) sum / count else 0.0
                }
                // 极速抽帧策略：先直接抓 15s，亮度达标立即结束（仅 1 次 Range 请求）；黑场再补探 45s / 90s
                val sampleTimesUs = longArrayOf(15_000_000L, 45_000_000L, 90_000_000L)
                var bestBmp: Bitmap? = null
                var bestScore = -1.0
                for (tUs in sampleTimesUs) {
                    if (OpenListThumbThrottle.isVideoPlaybackActive) {
                        bestBmp?.recycle()
                        return@withTimeoutOrNull false
                    }
                    val cand = runCatching { grabFrame(tUs) }.getOrNull() ?: continue
                    val score = frameBrightnessScore(cand)
                    if (score > bestScore) {
                        bestBmp?.recycle()
                        bestBmp = cand
                        bestScore = score
                    } else {
                        cand.recycle()
                    }
                    if (score >= 20.0) break
                }
                val bmp = bestBmp ?: runCatching { grabFrame(0L) }.getOrNull() ?: return@withTimeoutOrNull false
                val maxW = 320
                val scaled = if (bmp.width > maxW && bmp.width > 0) {
                    val h = (bmp.height * maxW / bmp.width).coerceAtLeast(1)
                    Bitmap.createScaledBitmap(bmp, maxW, h, true).also {
                        if (it !== bmp) bmp.recycle()
                    }
                } else {
                    bmp
                }
                val tmp = File(outFile.parentFile, "${outFile.name}.tmp")
                FileOutputStream(tmp).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 74, fos)
                }
                scaled.recycle()
                if (tmp.exists() && tmp.length() > 128L) {
                    if (outFile.exists()) outFile.delete()
                    tmp.renameTo(outFile)
                } else {
                    tmp.delete()
                    false
                }
            } catch (_: Throwable) {
                false
            } finally {
                runCatching { mmr?.release() }
            }
        } ?: false
        if (!ok && !OpenListThumbThrottle.isVideoPlaybackActive) {
            markThumbExtractionFailed(context, missKey)
        }
        ok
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
    val preCachedThumbFile = remember(item.path, item.size, item.modified, credentials.serverUrl) {
        if (item.isVideo) {
            openListThumbCacheFile(context, credentials.serverUrl, item).takeIf { it.exists() && it.length() > 128L }
        } else null
    }
    var resolvedModel by remember(item.path, item.thumb, credentials.serverUrl) {
        val initial = item.thumb.takeIf { it.isNotBlank() }
            ?: (if (item.isDir) OpenListPosterScraper.getCachedPoster(context, item.name, item.path) else null)
            ?: preCachedThumbFile
        mutableStateOf<Any?>(initial)
    }
    var resolvedHeaders by remember(item.path) { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(item.path, item.thumb, item.isDir, item.isVideo, item.isImage, credentials.serverUrl) {
        if (!item.isDir && !item.isVideo && !item.isImage) return@LaunchedEffect
        if (item.thumb.isNotBlank()) {
            resolvedModel = item.thumb
            return@LaunchedEffect
        }
        // 0. 已持久化缓存到本地 filesDir 的缩略图直接秒开，不再重复请求网络
        if (preCachedThumbFile != null) {
            resolvedModel = preCachedThumbFile
            return@LaunchedEffect
        }
        // 1. 仅文件夹根据名称刮削豆瓣剧集封面；单集视频保留实际视频帧缩略图
        if (item.isDir) {
            val cached = OpenListPosterScraper.getCachedPoster(context, item.name, item.path)
            if (!cached.isNullOrBlank()) {
                resolvedModel = cached
                return@LaunchedEffect
            }
            val scraped = OpenListPosterScraper.scrapePoster(context, item.name, item.path)
            if (!scraped.isNullOrBlank()) {
                resolvedModel = scraped
            }
            return@LaunchedEffect
        }
        // 2. 无刮削封面时，回退到本地视频帧缩略图 / OpenList 原图
        val cacheFile = if (item.isVideo) {
            openListThumbCacheFile(context, credentials.serverUrl, item)
        } else null
        if (cacheFile != null) {
            if (cacheFile.exists() && cacheFile.length() > 128L) {
                resolvedModel = cacheFile
                return@LaunchedEffect
            }
            if (isThumbExtractionRecentlyFailed(context, cacheFile.nameWithoutExtension)) {
                return@LaunchedEffect
            }
        }
        // 轻微防抖：快速按遥控器滚过未停留的视频卡片时跳过远程直链获取与抽帧
        kotlinx.coroutines.delay(if (item.isVideo) 220L else 120L)
        if (OpenListThumbThrottle.isVideoPlaybackActive) return@LaunchedEffect
        OpenListClient.getFile(context, credentials, item.path).onSuccess { detail ->
            resolvedHeaders = detail.headers
            when {
                detail.thumb.isNotBlank() -> resolvedModel = detail.thumb
                item.isImage && detail.rawUrl.isNotBlank() -> resolvedModel = detail.rawUrl
                item.isVideo && detail.rawUrl.isNotBlank() && cacheFile != null -> {
                    if (!OpenListThumbThrottle.isVideoPlaybackActive &&
                        extractVideoThumbToCache(context, detail.rawUrl, detail.headers, cacheFile)
                    ) {
                        resolvedModel = cacheFile
                    }
                }
            }
        }
    }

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
        val model = resolvedModel
        if ((item.isDir || item.isVideo || item.isImage) && model != null) {
            val isScrapedPoster = item.isDir || (model is String && OpenListPosterScraper.isDoubanPosterUrl(model))
            val imageRequest = remember(model, resolvedHeaders, credentials.token, credentials.serverUrl) {
                val reqBuilder = ImageRequest.Builder(context)
                    .data(model)
                    .size(320, 200)
                    .crossfade(false)
                if (model is String) {
                    if (OpenListPosterScraper.isDoubanPosterUrl(model)) {
                        reqBuilder.addHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                        reqBuilder.addHeader("Referer", "https://movie.douban.com/")
                    } else {
                        reqBuilder.addHeader("User-Agent", "JTV-OpenList/1.0")
                        if (credentials.token.isNotBlank() &&
                            credentials.serverUrl.isNotBlank() &&
                            model.startsWith(credentials.serverUrl, ignoreCase = true)
                        ) {
                            reqBuilder.addHeader("Authorization", credentials.token)
                        }
                        resolvedHeaders.forEach { (k, v) ->
                            if (v.isNotBlank()) reqBuilder.addHeader(k, v)
                        }
                    }
                }
                reqBuilder.build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = item.name,
                contentScale = if (isScrapedPoster) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private val OPENLIST_BADGE_GRAY_BG = Color(0xBD4B5563)

private fun formatOpenListWatchTime(positionMs: Long): String {
    val totalSec = (positionMs / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) {
        String.format(java.util.Locale.ROOT, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(java.util.Locale.ROOT, "%02d:%02d", mins, secs)
    }
}

@Composable
private fun OpenListListRow(
    item: OpenListItem,
    credentials: OpenListCredentials,
    isLastWatched: Boolean = false,
    watchedPositionMs: Long = 0L,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    TvFocusCard(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        containerColor = TvSurfaceDark,
        focusedBorderColor = TvFocusBorderColor.copy(alpha = 0.85f),
        focusedBorderWidth = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) { focused ->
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.name,
                        color = TvTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = if (focused) TextOverflow.Clip else TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).then(
                            if (focused) Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 350) else Modifier
                        )
                    )
                    if (watchedPositionMs >= 3000L) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(OPENLIST_BADGE_GRAY_BG)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            TvSingleLineText(
                                text = formatOpenListWatchTime(watchedPositionMs),
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    if (isLastWatched) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(OPENLIST_BADGE_GRAY_BG)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            TvSingleLineText(
                                text = "上次观看",
                                color = Color.White,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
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
                    maxLines = 1,
                    softWrap = false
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
    isLastWatched: Boolean = false,
    watchedPositionMs: Long = 0L,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    TvFocusCard(
        onClick = onClick,
        focusScale = 1.035f,
        shape = RoundedCornerShape(12.dp),
        containerColor = TvSurfaceDark,
        focusedBorderColor = TvFocusBorderColor.copy(alpha = 0.85f),
        focusedBorderWidth = 2.5.dp,
        modifier = modifier.fillMaxWidth()
    ) { focused ->
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f)) {
                OpenListThumb(
                    item = item,
                    credentials = credentials,
                    modifier = Modifier.fillMaxSize(),
                    iconSize = 38
                )
                if (watchedPositionMs >= 3000L) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(OPENLIST_BADGE_GRAY_BG)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        TvSingleLineText(
                            text = formatOpenListWatchTime(watchedPositionMs),
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                if (isLastWatched) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(OPENLIST_BADGE_GRAY_BG)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        TvSingleLineText(
                            text = "上次观看",
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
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
            Text(
                text = item.name,
                color = TvTextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = if (focused) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .let { m ->
                        if (focused) m.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 350) else m
                    }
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
            TvActionButton(
                text = "关闭",
                icon = Icons.Rounded.Close,
                fontSize = 13.sp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                onDarkOverlay = true,
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 20.dp)
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (images.size > 1) {
                    TvActionButton(
                        text = "上一张",
                        enabled = idx > 0,
                        fontSize = 13.sp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        onDarkOverlay = true,
                        onClick = { if (idx > 0) idx-- }
                    )
                }
                Text(
                    text = "${cur.name}  (${idx + 1}/${images.size})",
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                )
                if (images.size > 1) {
                    TvActionButton(
                        text = "下一张",
                        enabled = idx + 1 < images.size,
                        fontSize = 13.sp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        onDarkOverlay = true,
                        onClick = { if (idx + 1 < images.size) idx++ }
                    )
                }
            }
        }
    }
}
