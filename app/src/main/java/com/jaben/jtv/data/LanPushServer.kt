package com.jaben.jtv.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

sealed interface LanPushEvent {
    data class Search(val keyword: String, val autoTrigger: Boolean = true) : LanPushEvent
    data class ConfigUrl(val url: String, val autoLoad: Boolean = true, val name: String = "") : LanPushEvent
    data class DanmakuKeyword(val keyword: String) : LanPushEvent
    data class DirectPlayUrl(val url: String, val title: String = "") : LanPushEvent
    data class RemoteAction(val action: String) : LanPushEvent
    data class SelectSource(val kind: String, val idOrKey: String) : LanPushEvent
    data class UpdatePlayerSettings(
        val skipIntroSec: Int,
        val skipOutroSec: Int,
        val autoPlayNext: Boolean,
        val preferSoftwareDecoder: Boolean
    ) : LanPushEvent
    data class EditSubscription(val id: String, val name: String, val url: String) : LanPushEvent
    data class DeleteSubscription(val id: String) : LanPushEvent
    data class UpdateDanmakuOffset(val offsetSec: Float, val isDelta: Boolean = false) : LanPushEvent
    data class ResumeWatchHistory(
        val vodId: String,
        val siteKey: String,
        val siteApi: String,
        val vodName: String,
        val episodeIndex: Int,
        val positionMs: Long
    ) : LanPushEvent
    data class OpenListConfig(
        val alias: String = "",
        val serverUrl: String,
        val username: String,
        val password: String,
        val autoLogin: Boolean = true
    ) : LanPushEvent
}

/**
 * 内置轻量级局域网 HTTP 推送与遥控服务（默认端口 9978）：
 * 手机扫码打开控制台网页后，支持：
 * 1. 遥控器快捷操作（播放/暂停、上下集、快进退、全屏、弹幕开关）
 * 2. 搜片关键词推送
 * 3. 切换订阅源 / 多仓线路 / 影视站点，或推送新接口 URL
 * 4. 同步片头/片尾跳过、自动连播与解码模式设置
 * 5. 推送弹幕关键词与直链投屏
 */
object LanPushServer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var boundPort: Int = 9988

    @Volatile
    private var running = false

    private val _serverUrl = MutableStateFlow("")
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _events = MutableSharedFlow<LanPushEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<LanPushEvent> = _events.asSharedFlow()

    @Volatile
    var currentStatusSite: String = "未配置"

    @Volatile
    var currentPlayingTitle: String = "首页浏览"

    @Volatile
    var currentSubscriptions: List<TvBoxSubscription> = emptyList()

    @Volatile
    var currentActiveSubId: String = ""

    @Volatile
    var currentRepos: List<TvBoxRepoEntry> = emptyList()

    @Volatile
    var currentActiveRepoUrl: String = ""

    @Volatile
    var currentSites: List<TvBoxSite> = emptyList()

    @Volatile
    var currentActiveSiteKey: String = ""

    @Volatile
    var currentPlayerPrefs: TvPlayerPrefsState = TvPlayerPrefsState()

    @Volatile
    var currentWatchHistory: List<TvBoxWatchHistory> = emptyList()

    @Volatile
    var currentSearchHistory: List<String> = emptyList()

    @Volatile
    var currentDanmakuOffsetSec: Float = 0f

    @Volatile
    var currentDanmakuEnabled: Boolean = true

    @Volatile
    private var appContext: Context? = null

    fun start(context: Context? = null) {
        if (context != null) appContext = context.applicationContext
        if (running) {
            refreshLanAddress()
            return
        }
        running = true
        scope.launch {
            var ss: ServerSocket? = null
            for (port in 9988..9995) {
                val created = runCatching {
                    ServerSocket(port, 32, InetAddress.getByName("0.0.0.0")).apply {
                        reuseAddress = true
                    }
                }.getOrNull()
                if (created != null) {
                    ss = created
                    boundPort = port
                    break
                }
            }
            if (ss == null) {
                running = false
                AppLogManager.log("LAN", "局域网推送服务端口占用，启动失败")
                return@launch
            }
            serverSocket = ss
            refreshLanAddress()
            AppLogManager.log("LAN", "局域网推送服务已启动: ${_serverUrl.value}")

            while (running && !ss.isClosed) {
                val client = runCatching { ss.accept() }.getOrNull() ?: continue
                scope.launch {
                    handleClient(client)
                }
            }
        }
    }

    fun refreshLanAddress(): String {
        val ip = resolveLanIpv4()
        val url = if (ip.isNotBlank()) "http://$ip:$boundPort" else "http://127.0.0.1:$boundPort"
        _serverUrl.value = url
        return url
    }

    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private fun resolveLanIpv4(): String {
        val candidates = mutableListOf<Pair<Int, String>>()
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback || nif.isVirtual) continue
                val name = nif.name.lowercase()
                if (name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("docker")) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        val prio = when {
                            name.startsWith("eth") && ip.startsWith("192.168.") -> 100
                            name.startsWith("wlan") && ip.startsWith("192.168.") -> 95
                            ip.startsWith("192.168.") -> 90
                            ip.startsWith("10.") -> 80
                            ip.startsWith("172.") -> 70
                            else -> 50
                        }
                        candidates.add(prio to ip)
                    }
                }
            }
        }
        return candidates.maxByOrNull { it.first }?.second.orEmpty()
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 6000
            val input = BufferedInputStream(sock.getInputStream())
            val req = readHttpRequest(input) ?: return
            val path = req.path.substringBefore('?')

            when {
                req.method == "OPTIONS" -> {
                    writeResponse(sock, 204, "text/plain; charset=utf-8", "")
                }
                req.method == "GET" && (path == "/" || path == "/index.html") -> {
                    writeResponse(sock, 200, "text/html; charset=utf-8", buildConsoleHtml())
                }
                req.method == "GET" && path == "/api/status" -> {
                    val prefs = currentPlayerPrefs
                    val json = JSONObject().apply {
                        put("app", "JTV")
                        put("url", refreshLanAddress())
                        put("site", currentStatusSite)
                        put("playing", currentPlayingTitle)
                        put("activeSubId", currentActiveSubId)
                        put("activeRepoUrl", currentActiveRepoUrl)
                        put("activeSiteKey", currentActiveSiteKey)
                        put("skipIntroSec", prefs.skipIntroSec)
                        put("skipOutroSec", prefs.skipOutroSec)
                        put("autoPlayNext", prefs.autoPlayNext)
                        put("preferSoftwareDecoder", prefs.preferSoftwareDecoder)
                        put("danmakuOffsetSec", currentDanmakuOffsetSec.toDouble())
                        put("danmakuEnabled", currentDanmakuEnabled)
                    }.toString()
                    writeResponse(sock, 200, "application/json; charset=utf-8", json)
                }
                req.method == "GET" && path == "/api/sources" -> {
                    val subsArr = JSONArray().apply {
                        currentSubscriptions.forEach { s ->
                            put(JSONObject().apply {
                                put("id", s.id)
                                put("name", s.name)
                                put("url", s.url)
                                put("isPreset", s.isPreset)
                                put("active", s.id == currentActiveSubId)
                            })
                        }
                    }
                    val reposArr = JSONArray().apply {
                        currentRepos.forEach { r ->
                            put(JSONObject().apply {
                                put("name", r.name)
                                put("url", r.url)
                                put("active", r.url == currentActiveRepoUrl)
                            })
                        }
                    }
                    val sitesArr = JSONArray().apply {
                        currentSites.take(60).forEach { st ->
                            put(JSONObject().apply {
                                put("key", st.key)
                                put("name", st.name)
                                put("active", st.key == currentActiveSiteKey)
                            })
                        }
                    }
                    val json = JSONObject().apply {
                        put("subs", subsArr)
                        put("repos", reposArr)
                        put("sites", sitesArr)
                    }.toString()
                    writeResponse(sock, 200, "application/json; charset=utf-8", json)
                }
                req.method == "POST" && path == "/api/search" -> {
                    val params = parsePayload(req.body, req.contentType)
                    val keyword = params["keyword"].orEmpty().trim()
                    val auto = params["autoTrigger"]?.lowercase() != "false"
                    if (keyword.isBlank()) {
                        writeJsonError(sock, 400, "请输入搜片关键词")
                    } else {
                        _events.tryEmit(LanPushEvent.Search(keyword, auto))
                        AppLogManager.log("LAN", "收到手机推送搜索词: $keyword")
                        writeJsonOk(sock, "已推送搜索：$keyword")
                    }
                }
                req.method == "POST" && path == "/api/config" -> {
                    val params = parsePayload(req.body, req.contentType)
                    val url = params["url"].orEmpty().trim()
                    val name = params["name"].orEmpty().trim()
                    val autoLoad = params["autoLoad"]?.lowercase() != "false"
                    if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                        writeJsonError(sock, 400, "请输入有效的 http/https 接口地址")
                    } else {
                        _events.tryEmit(LanPushEvent.ConfigUrl(url, autoLoad, name))
                        AppLogManager.log("LAN", "收到手机推送接口: ${name.ifBlank { "手机推送源" }} -> $url")
                        writeJsonOk(sock, "已推送影视源接口")
                    }
                }
                req.method == "POST" && path == "/api/select_source" -> {
                    val params = parsePayload(req.body, req.contentType)
                    val kind = params["kind"].orEmpty().trim()
                    val idOrKey = params["idOrKey"].orEmpty().trim()
                    if (kind.isBlank() || idOrKey.isBlank()) {
                        writeJsonError(sock, 400, "参数不完整")
                    } else {
                        _events.tryEmit(LanPushEvent.SelectSource(kind, idOrKey))
                        writeJsonOk(sock, "已通知电视切换")
                    }
                }
                req.method == "POST" && path == "/api/remote" -> {
                    val params = parsePayload(req.body, req.contentType)
                    val action = params["action"].orEmpty().trim()
                    if (action.isBlank()) {
                        writeJsonError(sock, 400, "未知遥控指令")
                    } else {
                        _events.tryEmit(LanPushEvent.RemoteAction(action))
                        writeJsonOk(sock, "已执行：$action")
                    }
                }
                req.method == "POST" && path == "/api/settings" -> {
                    val params = parsePayload(req.body, req.contentType)
                    val intro = params["skipIntroSec"]?.toIntOrNull()?.coerceIn(0, 300) ?: currentPlayerPrefs.skipIntroSec
                    val outro = params["skipOutroSec"]?.toIntOrNull()?.coerceIn(0, 300) ?: currentPlayerPrefs.skipOutroSec
                    val autoNext = params["autoPlayNext"]?.lowercase()?.let { it == "true" } ?: currentPlayerPrefs.autoPlayNext
                    val preferSw = params["preferSoftwareDecoder"]?.lowercase()?.let { it == "true" } ?: currentPlayerPrefs.preferSoftwareDecoder
                    _events.tryEmit(LanPushEvent.UpdatePlayerSettings(intro, outro, autoNext, preferSw))
                    writeJsonOk(sock, "播放设置已同步到电视")
                }
                req.method == "POST" && path == "/api/danmaku" -> {
                    val params = parsePayload(req.body, req.contentType)
                    val keyword = params["keyword"].orEmpty().trim()
                    if (keyword.isBlank()) {
                        writeJsonError(sock, 400, "请输入弹幕关键词")
                    } else {
                        _events.tryEmit(LanPushEvent.DanmakuKeyword(keyword))
                        AppLogManager.log("LAN", "收到手机推送弹幕词: $keyword")
                        writeJsonOk(sock, "已推送弹幕搜索：$keyword")
                    }
                }
                req.method == "POST" && path == "/api/play" -> {
                    val params = parsePayload(req.body, req.contentType)
                    val url = params["url"].orEmpty().trim()
                    val title = params["title"].orEmpty().trim()
                    if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                        writeJsonError(sock, 400, "请输入有效的播放直链")
                    } else {
                        _events.tryEmit(LanPushEvent.DirectPlayUrl(url, title))
                        AppLogManager.log("LAN", "收到手机推送直链播放: $url")
                        writeJsonOk(sock, "已推送直链到电视播放")
                    }
                }
                req.method == "GET" && path == "/api/history" -> {
                    val watchArr = JSONArray().apply {
                        currentWatchHistory.take(20).forEach { h ->
                            put(JSONObject().apply {
                                put("vodId", h.vodId)
                                put("vodName", h.vodName)
                                put("siteKey", h.siteKey)
                                put("siteName", h.siteName)
                                put("siteApi", "")
                                put("lineIndex", h.lineIndex)
                                put("episodeName", h.episodeName)
                                put("episodeIndex", h.episodeIndex)
                                put("positionMs", h.positionMs)
                            })
                        }
                    }
                    val searchArr = JSONArray().apply {
                        currentSearchHistory.take(20).forEach { put(it) }
                    }
                    val json = JSONObject().apply {
                        put("watch", watchArr)
                        put("search", searchArr)
                    }.toString()
                    writeResponse(sock, 200, "application/json; charset=utf-8", json)
                }
                req.method == "POST" && path == "/api/edit_sub" -> {
                    val params = parsePayload(req.body, req.contentType)
                    val id = params["id"].orEmpty().trim()
                    val name = params["name"].orEmpty().trim()
                    val url = params["url"].orEmpty().trim()
                    if (id.isBlank() || (!url.startsWith("http://", true) && !url.startsWith("https://", true) && !url.startsWith("builtin://", true))) {
                        writeJsonError(sock, 400, "请输入有效的订阅名称和 http/https 接口地址")
                    } else {
                        _events.tryEmit(LanPushEvent.EditSubscription(id, name, url))
                        AppLogManager.log("LAN", "手机端编辑订阅源: $name -> $url")
                        writeJsonOk(sock, "已保存订阅源修改")
                    }
                }
                req.method == "POST" && path == "/api/delete_sub" -> {
                    val params = parsePayload(req.body, req.contentType)
                    val id = params["id"].orEmpty().trim()
                    if (id.isBlank()) {
                        writeJsonError(sock, 400, "订阅 ID 不能为空")
                    } else {
                        _events.tryEmit(LanPushEvent.DeleteSubscription(id))
                        writeJsonOk(sock, "已删除该订阅源")
                    }
                }
                req.method == "POST" && path == "/api/danmaku_offset" -> {
                    val params = parsePayload(req.body, req.contentType)
                    val sec = params["offsetSec"]?.toFloatOrNull() ?: 0f
                    val isDelta = params["isDelta"]?.lowercase() == "true"
                    _events.tryEmit(LanPushEvent.UpdateDanmakuOffset(sec, isDelta))
                    writeJsonOk(sock, if (isDelta) "弹幕时间已微调" else "弹幕时间偏移已更新")
                }
                req.method == "POST" && path == "/api/resume_watch" -> {
                    val params = parsePayload(req.body, req.contentType)
                    val vodId = params["vodId"].orEmpty()
                    val siteKey = params["siteKey"].orEmpty()
                    val siteApi = params["siteApi"].orEmpty()
                    val vodName = params["vodName"].orEmpty()
                    val epIdx = params["episodeIndex"]?.toIntOrNull() ?: 0
                    val posMs = params["positionMs"]?.toLongOrNull() ?: 0L
                    if (vodId.isBlank() || vodName.isBlank()) {
                        writeJsonError(sock, 400, "影片参数不完整")
                    } else {
                        _events.tryEmit(LanPushEvent.ResumeWatchHistory(vodId, siteKey, siteApi, vodName, epIdx, posMs))
                        writeJsonOk(sock, "正在电视端续播：$vodName")
                    }
                }
                req.method == "GET" && path == "/api/openlist" -> {
                    val creds = appContext?.let { OpenListClient.loadCredentials(it) } ?: OpenListCredentials()
                    val json = JSONObject().apply {
                        put("alias", creds.alias)
                        put("serverUrl", creds.serverUrl)
                        put("username", creds.username)
                        put("hasPassword", creds.password.isNotBlank())
                    }.toString()
                    writeResponse(sock, 200, "application/json; charset=utf-8", json)
                }
                req.method == "POST" && path == "/api/openlist" -> {
                    val json = runCatching { JSONObject(req.body) }.getOrNull()
                    val alias = json?.optString("alias").orEmpty().trim()
                    val serverUrl = json?.optString("serverUrl").orEmpty().trim()
                    val username = json?.optString("username").orEmpty().trim()
                    val password = json?.optString("password").orEmpty()
                    if (serverUrl.isBlank() || username.isBlank()) {
                        writeJsonError(sock, 400, "请填写服务地址和用户名")
                    } else {
                        _events.tryEmit(LanPushEvent.OpenListConfig(alias, serverUrl, username, password, autoLogin = true))
                        writeJsonOk(sock, "已推送 OpenList 登录配置到电视")
                    }
                }
                req.method == "GET" && path == "/api/crash_log" -> {
                    val ctx = appContext
                    val dir = ctx?.filesDir
                    val crashTxt = runCatching {
                        dir?.let { java.io.File(it, "last_crash.txt").takeIf { f -> f.exists() }?.readText() }.orEmpty()
                    }.getOrDefault("")
                    val runtimeTxt = runCatching {
                        dir?.let { java.io.File(it, "app_runtime_logs.txt").takeIf { f -> f.exists() }?.readText() }.orEmpty()
                    }.getOrDefault("")
                    val traceTxt = runCatching {
                        dir?.let { java.io.File(it, "last_search_trace.txt").takeIf { f -> f.exists() }?.readText() }.orEmpty()
                    }.getOrDefault("")
                    val exitReasonsTxt = runCatching {
                        if (ctx != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                            val list = am?.getHistoricalProcessExitReasons(ctx.packageName, 0, 8).orEmpty()
                            val sdf = java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.getDefault())
                            list.joinToString("\n") { info ->
                                val reasonName = when (info.reason) {
                                    android.app.ApplicationExitInfo.REASON_ANR -> "ANR"
                                    android.app.ApplicationExitInfo.REASON_CRASH -> "CRASH(Java)"
                                    android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
                                    android.app.ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
                                    android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE"
                                    android.app.ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
                                    android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE"
                                    android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY(OOM)"
                                    android.app.ApplicationExitInfo.REASON_OTHER -> "OTHER"
                                    android.app.ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
                                    android.app.ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
                                    android.app.ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
                                    android.app.ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
                                    else -> "CODE_${info.reason}"
                                }
                                val traceHead = runCatching {
                                    info.traceInputStream?.bufferedReader()?.use { br ->
                                        br.readText().take(2500).trim()
                                    }.orEmpty()
                                }.getOrDefault("")
                                buildString {
                                    append("[${sdf.format(java.util.Date(info.timestamp))}] $reasonName status=${info.status} pss=${info.pss / 1024}MB rss=${info.rss / 1024}MB desc=${info.description.orEmpty()}")
                                    if (traceHead.isNotEmpty()) {
                                        append("\n  trace: ${traceHead.replace("\n", "\n  ")}")
                                    }
                                }
                            }
                        } else ""
                    }.getOrDefault("")
                    val json = JSONObject().apply {
                        put("crash", crashTxt.take(12000))
                        put("exitReasons", exitReasonsTxt.take(12000))
                        put("runtimeLogs", runtimeTxt.takeLast(8000))
                        put("searchTrace", traceTxt.takeLast(8000))
                    }.toString()
                    writeResponse(sock, 200, "application/json; charset=utf-8", json)
                }
                else -> {
                    writeJsonError(sock, 404, "Not Found")
                }
            }
        }
    }

    private data class HttpRequestData(
        val method: String,
        val path: String,
        val contentType: String,
        val body: String
    )

    private fun readHttpRequest(input: BufferedInputStream): HttpRequestData? {
        val headerBuf = ByteArrayOutputStream()
        var prev3 = 0
        var prev2 = 0
        var prev1 = 0
        while (true) {
            val b = input.read()
            if (b == -1) return null
            headerBuf.write(b)
            if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                break
            }
            if (headerBuf.size() > 32768) return null
            prev3 = prev2
            prev2 = prev1
            prev1 = b
        }
        val headerText = headerBuf.toString(StandardCharsets.UTF_8.name())
        val lines = headerText.split("\r\n")
        if (lines.isEmpty()) return null
        val firstParts = lines[0].split(" ")
        if (firstParts.size < 2) return null
        val method = firstParts[0].uppercase()
        val path = firstParts[1]
        var contentLength = 0
        var contentType = ""
        for (i in 1 until lines.size) {
            val line = lines[i]
            val colon = line.indexOf(':')
            if (colon > 0) {
                val k = line.substring(0, colon).trim().lowercase()
                val v = line.substring(colon + 1).trim()
                if (k == "content-length") contentLength = v.toIntOrNull() ?: 0
                if (k == "content-type") contentType = v
            }
        }
        val bodyStr = if (contentLength in 1..262144) {
            val bodyBytes = ByteArray(contentLength)
            var read = 0
            while (read < contentLength) {
                val r = input.read(bodyBytes, read, contentLength - read)
                if (r <= 0) break
                read += r
            }
            String(bodyBytes, 0, read, StandardCharsets.UTF_8)
        } else ""

        return HttpRequestData(method, path, contentType, bodyStr)
    }

    private fun parsePayload(body: String, contentType: String): Map<String, String> {
        val out = mutableMapOf<String, String>()
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return out
        if (contentType.contains("json", ignoreCase = true) || trimmed.startsWith("{")) {
            runCatching {
                val obj = JSONObject(trimmed)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    out[k] = obj.optString(k)
                }
            }
            if (out.isNotEmpty()) return out
        }
        for (pair in trimmed.split('&')) {
            val eq = pair.indexOf('=')
            if (eq > 0) {
                val k = runCatching { URLDecoder.decode(pair.substring(0, eq), "UTF-8") }.getOrDefault("")
                val v = runCatching { URLDecoder.decode(pair.substring(eq + 1), "UTF-8") }.getOrDefault("")
                if (k.isNotEmpty()) out[k] = v
            }
        }
        return out
    }

    private fun writeJsonOk(sock: Socket, message: String) {
        val json = JSONObject().apply {
            put("ok", true)
            put("message", message)
        }.toString()
        writeResponse(sock, 200, "application/json; charset=utf-8", json)
    }

    private fun writeJsonError(sock: Socket, code: Int, message: String) {
        val json = JSONObject().apply {
            put("ok", false)
            put("message", message)
        }.toString()
        writeResponse(sock, code, "application/json; charset=utf-8", json)
    }

    private fun writeResponse(sock: Socket, statusCode: Int, contentType: String, body: String) {
        val statusText = when (statusCode) {
            200 -> "OK"
            204 -> "No Content"
            400 -> "Bad Request"
            404 -> "Not Found"
            else -> "Error"
        }
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 $statusCode $statusText\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
            append("Access-Control-Allow-Headers: Content-Type\r\n")
            append("Connection: close\r\n\r\n")
        }
        val out = sock.getOutputStream()
        out.write(headers.toByteArray(StandardCharsets.UTF_8))
        if (bytes.isNotEmpty()) out.write(bytes)
        out.flush()
    }

    private fun buildConsoleHtml(): String = """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
<title>JTV 手机遥控与配置中心</title>
<style>
  :root {
    --bg: #0b101b; --card: #131b2e; --border: #23304d;
    --primary: #38bdf8; --text: #f1f5f9; --muted: #94a3b8; --danger: #ef4444;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0; padding: 14px; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    background: var(--bg); color: var(--text); max-width: 560px; margin-inline: auto; padding-bottom: 64px;
    -webkit-tap-highlight-color: transparent;
  }
  .header {
    display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px;
    padding: 12px 14px; border-radius: 14px; background: linear-gradient(135deg, #131c31, #0f172a);
    border: 1px solid var(--border);
  }
  .brand { font-size: 20px; font-weight: 800; letter-spacing: 0.5px; }
  .brand span { color: var(--primary); }
  .status { font-size: 12px; color: var(--muted); text-align: right; line-height: 1.4; max-width: 62%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .tabs { display: flex; gap: 5px; margin-bottom: 12px; }
  .tab {
    flex: 1; padding: 9px 4px; text-align: center; border-radius: 10px; font-size: 12.5px; font-weight: 700;
    background: var(--card); color: var(--muted); border: 1px solid var(--border); cursor: pointer;
  }
  .tab.active { background: rgba(56,189,248,0.18); color: var(--primary); border-color: var(--primary); }
  .pane { display: none; }
  .pane.active { display: block; }
  .card {
    background: var(--card); border: 1px solid var(--border); border-radius: 14px;
    padding: 14px; margin-bottom: 12px;
  }
  .card h3 { margin: 0 0 8px 0; font-size: 14px; font-weight: 700; color: #e2e8f0; display: flex; justify-content: space-between; align-items: center; }
  .hint { font-size: 11.5px; color: var(--muted); margin: 0 0 10px 0; }
  input, select {
    width: 100%; padding: 10px 12px; border-radius: 10px; border: 1px solid var(--border);
    background: #0b1120; color: var(--text); font-size: 14px; outline: none; margin-bottom: 10px;
  }
  input:focus { border-color: var(--primary); }
  .row { display: flex; gap: 8px; }
  .grid3 { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 8px; }
  .grid2 { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; margin-bottom: 8px; }
  .grid5 { display: grid; grid-template-columns: repeat(5, 1fr); gap: 6px; margin-bottom: 8px; }
  button {
    width: 100%; padding: 10px 10px; border: none; border-radius: 10px; font-size: 13px;
    font-weight: 700; cursor: pointer; background: var(--primary); color: #06121e;
  }
  button.secondary { background: #1e293b; color: #e2e8f0; border: 1px solid var(--border); }
  button.danger { background: rgba(239,68,68,0.16); color: #f87171; border: 1px solid rgba(239,68,68,0.4); }
  button:active { opacity: 0.82; }
  .chips { display: flex; flex-wrap: wrap; gap: 7px; margin-top: 6px; }
  .chip {
    font-size: 12px; padding: 7px 11px; border-radius: 999px; background: #1e293b;
    color: #cbd5e1; border: 1px solid var(--border); cursor: pointer;
    -webkit-user-select: none; user-select: none; -webkit-touch-callout: none;
  }
  .chip.active { background: rgba(56,189,248,0.22); color: var(--primary); border-color: var(--primary); font-weight: 700; }
  .histItem {
    display: flex; justify-content: space-between; align-items: center; gap: 10px;
    padding: 10px 12px; border-radius: 10px; background: #0f172a; border: 1px solid var(--border);
    margin-bottom: 8px; cursor: pointer;
  }
  .histItem:active { opacity: 0.8; }
  .histTitle { font-size: 13.5px; font-weight: 700; color: #f1f5f9; }
  .histMeta { font-size: 11.5px; color: var(--muted); margin-top: 2px; }
  .fieldRow { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; gap: 10px; }
  .fieldRow label { font-size: 13px; color: #cbd5e1; }
  .fieldRow input[type=number] { width: 96px; margin: 0; text-align: center; }
  .modalMask {
    position: fixed; inset: 0; background: rgba(0,0,0,0.68); display: none;
    align-items: center; justify-content: center; padding: 16px; z-index: 120;
  }
  .modalMask.show { display: flex; }
  .modalBox {
    width: 100%; max-width: 440px; background: var(--card); border: 1px solid var(--primary);
    border-radius: 16px; padding: 16px;
  }
  .modalBox h3 { margin: 0 0 12px 0; font-size: 16px; color: var(--primary); }
  #toast {
    position: fixed; left: 50%; bottom: 18px; transform: translateX(-50%);
    background: #0f172a; color: #38bdf8; border: 1px solid #38bdf8;
    padding: 9px 16px; border-radius: 999px; font-size: 13px; font-weight: 600;
    opacity: 0; pointer-events: none; transition: opacity 0.2s; z-index: 199;
  }
  #toast.show { opacity: 1; }
  .kw-hist-pop {
    position: fixed; display: none; z-index: 150;
    background: #0f172a; border: 1px solid rgba(56,189,248,0.55);
    border-radius: 12px; box-shadow: 0 10px 28px rgba(0,0,0,0.68);
    overflow: hidden;
  }
  .kw-hist-pop.show { display: block; }
  .kw-hist-head {
    display: flex; align-items: center; justify-content: space-between;
    height: 32px; padding: 0 12px; font-size: 11.5px; color: var(--muted);
    background: rgba(15,23,42,0.96); border-bottom: 1px solid rgba(51,65,85,0.75);
  }
  .kw-hist-list {
    max-height: 200px; overflow-y: auto; -webkit-overflow-scrolling: touch;
    overscroll-behavior: contain;
  }
  .kw-hist-row {
    display: flex; align-items: center; justify-content: space-between; gap: 8px;
    height: 40px; padding: 0 12px; font-size: 13.5px; color: #f1f5f9;
    border-bottom: 1px solid rgba(30,41,59,0.9); cursor: pointer;
    -webkit-user-select: none; user-select: none;
  }
  .kw-hist-row:last-child { border-bottom: none; }
  .kw-hist-row:active { background: rgba(56,189,248,0.16); }
  .kw-hist-text {
    flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
  }
  .kw-hist-fill {
    font-size: 11.5px; color: var(--primary); font-weight: 600; flex-shrink: 0;
  }
</style>
</head>
<body>
  <div class="header">
    <div class="brand">J<span>TV</span> 遥控中心</div>
    <div class="status" id="tvStatus">连接电视端中...</div>
  </div>

  <div class="tabs">
    <div class="tab active" onclick="switchTab('search', this)">搜片 / 遥控</div>
    <div class="tab" onclick="switchTab('sources', this)">选源 / 换站</div>
    <div class="tab" onclick="switchTab('history', this)">历史 / 续播</div>
    <div class="tab" onclick="switchTab('settings', this)">弹幕 / 设置</div>
  </div>

  <div id="pane-search" class="pane active">
    <div class="card">
      <h3>推送搜片关键词</h3>
      <input id="kw" type="text" autocomplete="off" placeholder="输入片名 / 演员 / 动漫，如：名侦探柯南" />
      <div class="row">
        <button onclick="pushSearch(true)">推送并立即搜片</button>
        <button class="secondary" onclick="pushSearch(false)">仅填入搜索框</button>
      </div>
    </div>

    <div class="card">
      <h3>电视快捷遥控器</h3>
      <div class="grid3">
        <button class="secondary" onclick="sendRemote('seek_back')">◀ 快退 10s</button>
        <button onclick="sendRemote('play_pause')">播放 / 暂停</button>
        <button class="secondary" onclick="sendRemote('seek_fwd')">快进 10s ▶</button>
      </div>
      <div class="grid3">
        <button class="secondary" onclick="sendRemote('seek_back_30')">⏪ 快退 30s</button>
        <button class="secondary" onclick="sendRemote('prev_ep')">上一集</button>
        <button class="secondary" onclick="sendRemote('next_ep')">下一集</button>
      </div>
      <div class="grid3">
        <button class="secondary" onclick="sendRemote('vol_down')">音量 －</button>
        <button class="secondary" onclick="sendRemote('mute')">静音切换</button>
        <button class="secondary" onclick="sendRemote('vol_up')">音量 ＋</button>
      </div>
      <div class="grid2">
        <button class="secondary" onclick="sendRemote('toggle_fullscreen')">全屏 / 退出全屏</button>
        <button class="secondary" onclick="sendRemote('toggle_danmaku')">弹幕开 / 关</button>
        <button class="secondary" onclick="sendRemote('exit_player')">退出当前播放</button>
        <button class="secondary" onclick="sendRemote('organize_sources')">一键整理全部源</button>
      </div>
    </div>
  </div>

  <div id="pane-sources" class="pane">
    <div class="card">
      <h3>推送新影视源 / 多仓接口</h3>
      <input id="cfgName" type="text" placeholder="输入订阅名称（可选，如：豆瓣py、饭太硬）" />
      <input id="cfgUrl" type="url" placeholder="粘贴 TVBox 单仓或多仓配置链接 (http/https)" />
      <div class="row">
        <button onclick="pushConfig(true)">推送并一键加载</button>
        <button class="secondary" onclick="pushConfig(false)">仅添加</button>
      </div>
    </div>

    <div class="card">
      <h3>切换订阅源</h3>
      <p class="hint">轻触切换订阅源；长按任意订阅源可编辑名称、修改接口地址或删除</p>
      <div class="chips" id="subChips">加载中...</div>
    </div>

    <div class="card" id="repoCard" style="display:none;">
      <h3>切换多仓线路</h3>
      <div class="chips" id="repoChips"></div>
    </div>

    <div class="card">
      <h3>切换影视站点</h3>
      <input id="siteFilter" type="text" placeholder="筛选站点名称..." oninput="filterSiteChips()" />
      <div class="chips" id="siteChips">加载中...</div>
    </div>
  </div>

  <div id="pane-history" class="pane">
    <div class="card">
      <h3>最近观看记录 <span class="hint" style="margin:0;" onclick="refreshHistory()">点此刷新</span></h3>
      <div id="watchHistoryList"><p class="hint">加载中...</p></div>
    </div>
    <div class="card">
      <h3>历史搜片词</h3>
      <div class="chips" id="searchHistoryChips"><span class="hint">加载中...</span></div>
    </div>
  </div>

  <div id="pane-settings" class="pane">
    <div class="card">
      <h3>手机遥控弹幕时间偏移 <span id="dmOffsetBadge" style="color:var(--primary);font-size:13px;">0s</span></h3>
      <p class="hint">仅针对当前电视正在播放的影片生效，支持 -210s ~ +210s 实时微调</p>
      <div class="grid5">
        <button class="secondary" onclick="adjustDanmakuOffset(-30, true)">-30s</button>
        <button class="secondary" onclick="adjustDanmakuOffset(-5, true)">-5s</button>
        <button onclick="adjustDanmakuOffset(0, false)">归零</button>
        <button class="secondary" onclick="adjustDanmakuOffset(5, true)">+5s</button>
        <button class="secondary" onclick="adjustDanmakuOffset(30, true)">+30s</button>
      </div>
      <div class="row" style="margin-top:8px;">
        <input id="dmKw" type="text" placeholder="手动推送弹幕搜索关键词" style="margin:0;flex:1;" />
        <button class="secondary" onclick="pushDanmaku()" style="width:auto;padding:0 16px;">搜弹幕</button>
      </div>
    </div>

    <div class="card">
      <h3>播放增强设置（实时同步电视）</h3>
      <div class="fieldRow">
        <label>跳过片头（秒）</label>
        <input id="skipIntro" type="number" min="0" max="300" value="0" />
      </div>
      <div class="fieldRow">
        <label>跳过片尾（秒）</label>
        <input id="skipOutro" type="number" min="0" max="300" value="0" />
      </div>
      <div class="fieldRow">
        <label>自动连播下一集</label>
        <input id="autoNext" type="checkbox" checked style="width:auto;margin:0;" />
      </div>
      <div class="fieldRow">
        <label>优先软件解码（兼容性更强）</label>
        <input id="preferSw" type="checkbox" style="width:auto;margin:0;" />
      </div>
      <button onclick="saveSettings()">保存并同步到电视</button>
    </div>

    <div class="card">
      <h3>直链投屏 / 维护工具</h3>
      <input id="playUrl" type="url" placeholder="输入 m3u8 / mp4 直链地址直接播放" />
      <div class="row">
        <button class="secondary" onclick="pushPlay()">推送直链播放</button>
        <button class="secondary" onclick="sendRemote('clear_cache')">清理电视缓存</button>
      </div>
    </div>

    <div class="card" id="openlistCard">
      <h3>OpenList 网盘登录</h3>
      <p class="hint">填写后推送到电视端自动填入并登录 OpenList</p>
      <input id="olAlias" type="text" placeholder="别名（如 飞牛NAS、家里OpenList）" />
      <input id="olServer" type="url" placeholder="服务地址，如 http://192.168.100.10:5244" />
      <input id="olUser" type="text" placeholder="登录用户名" autocomplete="off" autocorrect="off" autocapitalize="none" spellcheck="false" />
      <div class="row" style="gap:8px;align-items:center;">
        <input id="olPass" type="password" placeholder="登录密码（留空则沿用已保存密码）" autocomplete="new-password" autocorrect="off" autocapitalize="none" spellcheck="false" style="flex:1;margin:0;" />
        <button type="button" class="secondary" id="olPassToggle" onclick="toggleOlPass()" style="width:auto;min-width:64px;padding:10px 12px;margin:0;">显示</button>
      </div>
      <button onclick="pushOpenList()">保存并登录 OpenList</button>
    </div>

    <div class="card">
      <h3>崩溃与搜片诊断日志</h3>
      <p class="hint">若电视端发生闪退，重启后点此查看最近崩溃堆栈与搜片追踪记录</p>
      <div class="row" style="margin-bottom:8px;">
        <button class="secondary" onclick="loadCrashLog()">刷新诊断日志</button>
        <button onclick="copyCrashLog()">一键复制日志</button>
      </div>
      <pre id="crashLogBox" style="margin:0;padding:10px;border-radius:10px;background:#0b1120;border:1px solid var(--border);color:#cbd5e1;font-size:11px;line-height:1.45;max-height:220px;overflow:auto;white-space:pre-wrap;word-break:break-all;">点击「刷新诊断日志」加载...</pre>
    </div>
  </div>

  <div id="editSubModal" class="modalMask" onclick="if(event.target===this) closeEditSub()">
    <div class="modalBox">
      <h3>编辑订阅源</h3>
      <input id="editSubId" type="hidden" />
      <label class="hint" style="display:block;margin-bottom:4px;">订阅名称</label>
      <input id="editSubName" type="text" placeholder="输入订阅名称" />
      <label class="hint" style="display:block;margin-bottom:4px;">接口链接 (URL)</label>
      <input id="editSubUrl" type="url" placeholder="输入 http/https 配置链接" />
      <div class="row" style="margin-top:6px;">
        <button onclick="submitEditSub()">保存修改</button>
        <button class="secondary" onclick="closeEditSub()">取消</button>
      </div>
      <button id="deleteSubBtn" class="danger" style="margin-top:8px;" onclick="submitDeleteSub()">删除此订阅源</button>
    </div>
  </div>

  <div id="kwHistoryPop" class="kw-hist-pop" role="listbox" aria-label="搜索历史">
    <div class="kw-hist-head">
      <span>历史搜索</span>
      <span id="kwHistHint"></span>
    </div>
    <div id="kwHistoryList" class="kw-hist-list"></div>
  </div>

  <div id="toast">已发送到电视</div>

<script>
let cachedSites = [];
let cachedSearchHistory = [];
let kwHistoryLoaded = false;
let kwPopOpen = false;
let kwPopTouchMoved = false;
let kwPopTouchStartY = 0;

function switchTab(name, el) {
  document.querySelectorAll('.tab').forEach(t => t.classList.remove('active'));
  document.querySelectorAll('.pane').forEach(p => p.classList.remove('active'));
  el.classList.add('active');
  document.getElementById('pane-' + name).classList.add('active');
  hideKwHistoryPop();
  if (name === 'sources') refreshSources();
  if (name === 'history') refreshHistory();
}

function showToast(msg, ok = true) {
  const t = document.getElementById('toast');
  t.textContent = msg;
  t.style.color = ok ? '#38bdf8' : '#f87171';
  t.style.borderColor = ok ? '#38bdf8' : '#f87171';
  t.classList.add('show');
  setTimeout(() => t.classList.remove('show'), 2200);
}

async function postJson(path, body) {
  try {
    const r = await fetch(path, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body)
    });
    const d = await r.json();
    showToast(d.message || (d.ok ? '成功' : '失败'), !!d.ok);
    return d;
  } catch (e) {
    showToast('连接电视失败，请检查同一局域网', false);
  }
}

function hideKwHistoryPop() {
  kwPopOpen = false;
  const pop = document.getElementById('kwHistoryPop');
  if (pop) pop.classList.remove('show');
}

function positionKwHistoryPop() {
  if (!kwPopOpen) return;
  const input = document.getElementById('kw');
  const pop = document.getElementById('kwHistoryPop');
  const listEl = document.getElementById('kwHistoryList');
  if (!input || !pop || !listEl) return;
  const rect = input.getBoundingClientRect();
  if (rect.width <= 0) { hideKwHistoryPop(); return; }
  const vv = window.visualViewport;
  const vpTop = vv ? vv.offsetTop : 0;
  const vpHeight = vv ? vv.height : window.innerHeight;
  const vpBottom = vpTop + vpHeight;
  const spaceAbove = Math.max(0, rect.top - vpTop);
  const spaceBelow = Math.max(0, vpBottom - rect.bottom);
  const rowCount = listEl.children.length;
  const fiveRowsMax = 200; // 5 * 40px
  const headerH = 32;
  const gap = 6;

  pop.style.left = rect.left + 'px';
  pop.style.width = rect.width + 'px';

  const showBelow = spaceBelow >= spaceAbove;
  const availSpace = Math.max(76, (showBelow ? spaceBelow : spaceAbove) - gap - 6);
  const maxListH = Math.min(fiveRowsMax, Math.max(40, availSpace - headerH));
  listEl.style.maxHeight = maxListH + 'px';

  if (showBelow) {
    pop.style.top = (rect.bottom + gap) + 'px';
  } else {
    const estH = Math.min(rowCount * 40, maxListH) + headerH + 2;
    const actualH = pop.offsetHeight || estH;
    pop.style.top = Math.max(vpTop + 6, rect.top - actualH - gap) + 'px';
  }
}

function renderKwHistoryPop() {
  const input = document.getElementById('kw');
  const pop = document.getElementById('kwHistoryPop');
  const listEl = document.getElementById('kwHistoryList');
  const hintEl = document.getElementById('kwHistHint');
  if (!input || !pop || !listEl) return;
  const q = (input.value || '').trim().toLowerCase();
  const items = q
    ? cachedSearchHistory.filter(k => (k || '').toLowerCase().includes(q))
    : cachedSearchHistory;
  if (!items || items.length === 0) {
    hideKwHistoryPop();
    return;
  }
  listEl.innerHTML = '';
  items.forEach(kw => {
    const row = document.createElement('div');
    row.className = 'kw-hist-row';
    const txt = document.createElement('span');
    txt.className = 'kw-hist-text';
    txt.textContent = kw;
    const tag = document.createElement('span');
    tag.className = 'kw-hist-fill';
    tag.textContent = '搜片';
    row.appendChild(txt);
    row.appendChild(tag);
    row.addEventListener('mousedown', (e) => { e.preventDefault(); });
    row.addEventListener('click', (e) => {
      if (kwPopTouchMoved) { kwPopTouchMoved = false; return; }
      e.stopPropagation();
      quickSearch(kw);
    });
    listEl.appendChild(row);
  });
  if (hintEl) {
    hintEl.textContent = items.length > 5 ? ('共 ' + items.length + ' 条 · 下滑更多') : ('最近 ' + items.length + ' 条');
  }
  kwPopOpen = true;
  pop.classList.add('show');
  positionKwHistoryPop();
  requestAnimationFrame(positionKwHistoryPop);
}

async function openKwHistoryPop() {
  if (!kwHistoryLoaded) {
    await refreshHistory();
  }
  renderKwHistoryPop();
  setTimeout(positionKwHistoryPop, 120);
  setTimeout(positionKwHistoryPop, 320);
}

function quickSearch(word) {
  document.getElementById('kw').value = word;
  hideKwHistoryPop();
  pushSearch(true);
}

function pushSearch(autoTrigger) {
  const kwEl = document.getElementById('kw');
  const keyword = kwEl.value.trim();
  if (!keyword) return showToast('请输入搜片关键词', false);
  hideKwHistoryPop();
  kwEl.blur();
  cachedSearchHistory = [keyword].concat(cachedSearchHistory.filter(k => k !== keyword)).slice(0, 20);
  kwHistoryLoaded = true;
  postJson('/api/search', { keyword, autoTrigger }).then(() => {
    setTimeout(refreshHistory, 500);
  });
}

function sendRemote(action) {
  postJson('/api/remote', { action });
}

function pushConfig(autoLoad) {
  const name = document.getElementById('cfgName').value.trim();
  const url = document.getElementById('cfgUrl').value.trim();
  if (!url) return showToast('请输入配置接口 URL', false);
  postJson('/api/config', { name, url, autoLoad }).then(() => {
    document.getElementById('cfgName').value = '';
    setTimeout(refreshSources, 800);
  });
}

async function selectSource(kind, idOrKey) {
  await postJson('/api/select_source', { kind, idOrKey });
  setTimeout(refreshSources, 600);
}

function openEditSub(item) {
  document.getElementById('editSubId').value = item.id || '';
  document.getElementById('editSubName').value = item.name || '';
  document.getElementById('editSubUrl').value = item.url || '';
  document.getElementById('deleteSubBtn').style.display = item.isPreset ? 'none' : 'block';
  document.getElementById('editSubModal').classList.add('show');
}

function closeEditSub() {
  document.getElementById('editSubModal').classList.remove('show');
}

async function submitEditSub() {
  const id = document.getElementById('editSubId').value.trim();
  const name = document.getElementById('editSubName').value.trim();
  const url = document.getElementById('editSubUrl').value.trim();
  if (!url) return showToast('请输入接口地址', false);
  const res = await postJson('/api/edit_sub', { id, name, url });
  if (res && res.ok) {
    closeEditSub();
    setTimeout(refreshSources, 500);
  }
}

async function submitDeleteSub() {
  const id = document.getElementById('editSubId').value.trim();
  if (!id) return;
  if (!confirm('确认删除这个订阅源吗？')) return;
  const res = await postJson('/api/delete_sub', { id });
  if (res && res.ok) {
    closeEditSub();
    setTimeout(refreshSources, 500);
  }
}

function attachLongPress(el, onLongPress, onTap) {
  let timer = null;
  let longFired = false;
  const start = (e) => {
    longFired = false;
    timer = setTimeout(() => {
      longFired = true;
      if (navigator.vibrate) navigator.vibrate(25);
      onLongPress();
    }, 520);
  };
  const cancel = () => {
    if (timer) { clearTimeout(timer); timer = null; }
  };
  el.addEventListener('touchstart', start, { passive: true });
  el.addEventListener('touchend', cancel);
  el.addEventListener('touchmove', cancel);
  el.addEventListener('touchcancel', cancel);
  el.addEventListener('mousedown', (e) => { if (e.button === 0) start(e); });
  el.addEventListener('mouseup', cancel);
  el.addEventListener('mouseleave', cancel);
  el.oncontextmenu = (e) => { e.preventDefault(); cancel(); onLongPress(); };
  el.onclick = (e) => {
    if (longFired) { e.preventDefault(); longFired = false; return; }
    onTap();
  };
}

function filterSiteChips() {
  const q = (document.getElementById('siteFilter').value || '').trim().toLowerCase();
  const list = q ? cachedSites.filter(s => (s.name || '').toLowerCase().includes(q)) : cachedSites;
  const el = document.getElementById('siteChips');
  el.innerHTML = '';
  list.forEach(item => {
    const sp = document.createElement('span');
    sp.className = 'chip' + (item.active ? ' active' : '');
    sp.textContent = item.name;
    sp.onclick = () => selectSource('site', item.key);
    el.appendChild(sp);
  });
}

function saveSettings() {
  const skipIntroSec = parseInt(document.getElementById('skipIntro').value || '0', 10) || 0;
  const skipOutroSec = parseInt(document.getElementById('skipOutro').value || '0', 10) || 0;
  const autoPlayNext = document.getElementById('autoNext').checked;
  const preferSoftwareDecoder = document.getElementById('preferSw').checked;
  postJson('/api/settings', { skipIntroSec, skipOutroSec, autoPlayNext, preferSoftwareDecoder });
}

function adjustDanmakuOffset(sec, isDelta) {
  postJson('/api/danmaku_offset', { offsetSec: sec, isDelta }).then(() => {
    setTimeout(refreshStatus, 300);
  });
}

function pushDanmaku() {
  const keyword = document.getElementById('dmKw').value.trim();
  if (!keyword) return showToast('请输入弹幕关键词', false);
  postJson('/api/danmaku', { keyword });
}

async function loadOpenListForm() {
  try {
    const r = await fetch('/api/openlist');
    const d = await r.json();
    if (d.alias) document.getElementById('olAlias').value = d.alias;
    if (d.serverUrl) document.getElementById('olServer').value = d.serverUrl;
    if (d.username) document.getElementById('olUser').value = d.username;
  } catch (e) {}
}

function toggleOlPass() {
  const inp = document.getElementById('olPass');
  const btn = document.getElementById('olPassToggle');
  if (!inp || !btn) return;
  if (inp.type === 'password') {
    inp.type = 'text';
    btn.textContent = '隐藏';
  } else {
    inp.type = 'password';
    btn.textContent = '显示';
  }
}

function pushOpenList() {
  const alias = document.getElementById('olAlias').value.trim();
  const serverUrl = document.getElementById('olServer').value.trim();
  const username = document.getElementById('olUser').value.trim();
  const password = document.getElementById('olPass').value;
  if (!serverUrl || !username) return showToast('请填写服务地址和用户名', false);
  postJson('/api/openlist', { alias, serverUrl, username, password });
}

function pushPlay() {
  const url = document.getElementById('playUrl').value.trim();
  if (!url) return showToast('请输入视频直链 URL', false);
  postJson('/api/play', { url, title: '手机推送直链' });
}

async function loadCrashLog() {
  const box = document.getElementById('crashLogBox');
  if (!box) return;
  box.textContent = '加载中...';
  try {
    const r = await fetch('/api/crash_log');
    const d = await r.json();
    const parts = [];
    if (d.crash && d.crash.trim()) parts.push('=== LAST CRASH ===\n' + d.crash.trim());
    if (d.exitReasons && d.exitReasons.trim()) parts.push('=== SYSTEM EXIT REASONS ===\n' + d.exitReasons.trim());
    if (d.runtimeLogs && d.runtimeLogs.trim()) parts.push('=== RUNTIME LOGS ===\n' + d.runtimeLogs.trim());
    if (d.searchTrace && d.searchTrace.trim()) parts.push('=== LAST SEARCH TRACE ===\n' + d.searchTrace.trim());
    box.textContent = parts.length ? parts.join('\n\n') : '暂无崩溃或搜片追踪日志';
  } catch (e) {
    box.textContent = '读取失败，请确认与电视在同一局域网';
  }
}

function fallbackCopyText(txt) {
  try {
    const ta = document.createElement('textarea');
    ta.value = txt;
    ta.style.position = 'fixed';
    ta.style.left = '-9999px';
    document.body.appendChild(ta);
    ta.focus();
    ta.select();
    const ok = document.execCommand('copy');
    document.body.removeChild(ta);
    showToast(ok ? '诊断日志已复制' : '复制失败，请长按文本复制', ok);
  } catch (e) {
    showToast('当前浏览器不支持自动复制，请长按文本复制', false);
  }
}

function copyCrashLog() {
  const box = document.getElementById('crashLogBox');
  const txt = box ? box.textContent : '';
  if (!txt || txt.indexOf('加载') === 0) return showToast('请先点击刷新诊断日志', false);
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard.writeText(txt).then(() => showToast('诊断日志已复制')).catch(() => fallbackCopyText(txt));
  } else {
    fallbackCopyText(txt);
  }
}

async function refreshSources() {
  try {
    const r = await fetch('/api/sources');
    const d = await r.json();
    const subEl = document.getElementById('subChips');
    subEl.innerHTML = '';
    (d.subs || []).forEach(item => {
      const sp = document.createElement('span');
      sp.className = 'chip' + (item.active ? ' active' : '');
      sp.textContent = item.name;
      attachLongPress(sp, () => openEditSub(item), () => selectSource('sub', item.id));
      subEl.appendChild(sp);
    });
    const repoCard = document.getElementById('repoCard');
    if (d.repos && d.repos.length > 0) {
      repoCard.style.display = 'block';
      const repoEl = document.getElementById('repoChips');
      repoEl.innerHTML = '';
      d.repos.forEach(item => {
        const sp = document.createElement('span');
        sp.className = 'chip' + (item.active ? ' active' : '');
        sp.textContent = item.name;
        sp.onclick = () => selectSource('repo', item.url);
        repoEl.appendChild(sp);
      });
    } else {
      repoCard.style.display = 'none';
    }
    cachedSites = d.sites || [];
    filterSiteChips();
  } catch (e) {}
}

async function refreshHistory() {
  try {
    const r = await fetch('/api/history');
    const d = await r.json();
    const wEl = document.getElementById('watchHistoryList');
    wEl.innerHTML = '';
    if (!d.watch || d.watch.length === 0) {
      wEl.innerHTML = '<p class="hint">暂无观看记录</p>';
    } else {
      d.watch.forEach(h => {
        const div = document.createElement('div');
        div.className = 'histItem';
        const min = Math.floor((h.positionMs || 0) / 60000);
        const sec = Math.floor(((h.positionMs || 0) % 60000) / 1000);
        const timeStr = (h.positionMs > 0) ? (min + ':' + String(sec).padStart(2, '0')) : '刚开播';
        div.innerHTML = '<div><div class="histTitle">' + (h.vodName || '') + '</div><div class="histMeta">' +
          (h.siteName || h.siteKey || '') + ' · ' + (h.episodeName || ('第' + ((h.episodeIndex || 0) + 1) + '集')) + ' · ' + timeStr +
          '</div></div><span style="color:var(--primary);font-size:12px;font-weight:700;">续播 ▶</span>';
        div.onclick = () => postJson('/api/resume_watch', h);
        wEl.appendChild(div);
      });
    }
    cachedSearchHistory = Array.isArray(d.search) ? d.search.filter(Boolean) : [];
    kwHistoryLoaded = true;
    if (kwPopOpen) renderKwHistoryPop();
    const sEl = document.getElementById('searchHistoryChips');
    sEl.innerHTML = '';
    if (cachedSearchHistory.length === 0) {
      sEl.innerHTML = '<span class="hint">暂无搜索记录</span>';
    } else {
      d.search.forEach(kw => {
        const sp = document.createElement('span');
        sp.className = 'chip';
        sp.textContent = kw;
        sp.onclick = () => quickSearch(kw);
        sEl.appendChild(sp);
      });
    }
  } catch (e) {}
}

async function refreshStatus() {
  try {
    const r = await fetch('/api/status');
    const d = await r.json();
    document.getElementById('tvStatus').textContent = (d.site || '未配置') + ' · ' + (d.playing || '浏览中');
    if (document.activeElement.id !== 'skipIntro') document.getElementById('skipIntro').value = d.skipIntroSec ?? 0;
    if (document.activeElement.id !== 'skipOutro') document.getElementById('skipOutro').value = d.skipOutroSec ?? 0;
    document.getElementById('autoNext').checked = d.autoPlayNext !== false;
    document.getElementById('preferSw').checked = !!d.preferSoftwareDecoder;
    const off = Math.round(d.danmakuOffsetSec || 0);
    document.getElementById('dmOffsetBadge').textContent = (off > 0 ? '+' : '') + off + 's';
  } catch (e) {
    document.getElementById('tvStatus').textContent = '局域网连接中';
  }
}
(function initKwHistoryPopover() {
  const kwEl = document.getElementById('kw');
  const popEl = document.getElementById('kwHistoryPop');
  if (!kwEl || !popEl) return;
  kwEl.addEventListener('focus', () => openKwHistoryPop());
  kwEl.addEventListener('click', () => openKwHistoryPop());
  kwEl.addEventListener('input', () => {
    if (document.activeElement === kwEl) renderKwHistoryPop();
  });
  kwEl.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') {
      e.preventDefault();
      pushSearch(true);
    } else if (e.key === 'Escape') {
      hideKwHistoryPop();
    }
  });
  popEl.addEventListener('touchstart', (e) => {
    kwPopTouchMoved = false;
    kwPopTouchStartY = e.touches && e.touches[0] ? e.touches[0].clientY : 0;
  }, { passive: true });
  popEl.addEventListener('touchmove', (e) => {
    const y = e.touches && e.touches[0] ? e.touches[0].clientY : 0;
    if (Math.abs(y - kwPopTouchStartY) > 8) kwPopTouchMoved = true;
  }, { passive: true });
  const onDocOutside = (e) => {
    if (!kwPopOpen) return;
    if (e.target === kwEl || popEl.contains(e.target)) return;
    hideKwHistoryPop();
  };
  document.addEventListener('pointerdown', onDocOutside);
  document.addEventListener('touchstart', onDocOutside, { passive: true });
  window.addEventListener('resize', positionKwHistoryPop);
  window.addEventListener('scroll', positionKwHistoryPop, { passive: true });
  if (window.visualViewport) {
    window.visualViewport.addEventListener('resize', positionKwHistoryPop);
    window.visualViewport.addEventListener('scroll', positionKwHistoryPop);
  }
})();

refreshStatus();
refreshHistory();
setInterval(refreshStatus, 4000);
loadOpenListForm();
try {
  const params = new URLSearchParams(window.location.search);
  if (params.get('tab') === 'openlist') {
    const tabs = document.querySelectorAll('.tab');
    if (tabs.length >= 4) switchTab('settings', tabs[3]);
    setTimeout(() => {
      const card = document.getElementById('openlistCard');
      if (card) card.scrollIntoView({ behavior: 'smooth', block: 'start' });
      const inp = document.getElementById('olServer');
      if (inp) inp.focus();
    }, 120);
  }
} catch (e) {}
</script>
</body>
</html>
    """.trimIndent()
}
