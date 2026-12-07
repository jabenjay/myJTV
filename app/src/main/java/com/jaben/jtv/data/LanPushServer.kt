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

    fun start(context: Context? = null) {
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
                    }.toString()
                    writeResponse(sock, 200, "application/json; charset=utf-8", json)
                }
                req.method == "GET" && path == "/api/sources" -> {
                    val subsArr = JSONArray().apply {
                        currentSubscriptions.forEach { s ->
                            put(JSONObject().apply {
                                put("id", s.id)
                                put("name", s.name)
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
    --primary: #38bdf8; --text: #f1f5f9; --muted: #94a3b8;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0; padding: 14px; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    background: var(--bg); color: var(--text); max-width: 560px; margin-inline: auto; padding-bottom: 64px;
  }
  .header {
    display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px;
    padding: 12px 14px; border-radius: 14px; background: linear-gradient(135deg, #131c31, #0f172a);
    border: 1px solid var(--border);
  }
  .brand { font-size: 20px; font-weight: 800; letter-spacing: 0.5px; }
  .brand span { color: var(--primary); }
  .status { font-size: 12px; color: var(--muted); text-align: right; line-height: 1.4; max-width: 62%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .tabs { display: flex; gap: 6px; margin-bottom: 12px; }
  .tab {
    flex: 1; padding: 9px 6px; text-align: center; border-radius: 10px; font-size: 13px; font-weight: 700;
    background: var(--card); color: var(--muted); border: 1px solid var(--border); cursor: pointer;
  }
  .tab.active { background: rgba(56,189,248,0.18); color: var(--primary); border-color: var(--primary); }
  .pane { display: none; }
  .pane.active { display: block; }
  .card {
    background: var(--card); border: 1px solid var(--border); border-radius: 14px;
    padding: 14px; margin-bottom: 12px;
  }
  .card h3 { margin: 0 0 10px 0; font-size: 14px; font-weight: 700; color: #e2e8f0; }
  input, select {
    width: 100%; padding: 10px 12px; border-radius: 10px; border: 1px solid var(--border);
    background: #0b1120; color: var(--text); font-size: 14px; outline: none; margin-bottom: 10px;
  }
  input:focus { border-color: var(--primary); }
  .row { display: flex; gap: 8px; }
  .grid3 { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-bottom: 8px; }
  .grid2 { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; }
  button {
    width: 100%; padding: 10px 12px; border: none; border-radius: 10px; font-size: 13px;
    font-weight: 700; cursor: pointer; background: var(--primary); color: #06121e;
  }
  button.secondary { background: #1e293b; color: #e2e8f0; border: 1px solid var(--border); }
  button:active { opacity: 0.82; }
  .chips { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 6px; }
  .chip {
    font-size: 12px; padding: 6px 10px; border-radius: 999px; background: #1e293b;
    color: #cbd5e1; border: 1px solid var(--border); cursor: pointer;
  }
  .chip.active { background: rgba(56,189,248,0.22); color: var(--primary); border-color: var(--primary); font-weight: 700; }
  .fieldRow { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; gap: 10px; }
  .fieldRow label { font-size: 13px; color: #cbd5e1; }
  .fieldRow input[type=number] { width: 96px; margin: 0; text-align: center; }
  #toast {
    position: fixed; left: 50%; bottom: 18px; transform: translateX(-50%);
    background: #0f172a; color: #38bdf8; border: 1px solid #38bdf8;
    padding: 9px 16px; border-radius: 999px; font-size: 13px; font-weight: 600;
    opacity: 0; pointer-events: none; transition: opacity 0.2s; z-index: 99;
  }
  #toast.show { opacity: 1; }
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
    <div class="tab" onclick="switchTab('settings', this)">设置 / 直链</div>
  </div>

  <div id="pane-search" class="pane active">
    <div class="card">
      <h3>推送搜片关键词</h3>
      <input id="kw" type="text" placeholder="输入片名 / 演员 / 动漫，如：名侦探柯南" />
      <div class="row">
        <button onclick="pushSearch(true)">推送并立即搜片</button>
        <button class="secondary" onclick="pushSearch(false)">仅填入搜索框</button>
      </div>
      <div class="chips">
        <span class="chip" onclick="quickSearch('庆余年')">庆余年</span>
        <span class="chip" onclick="quickSearch('名侦探柯南')">名侦探柯南</span>
        <span class="chip" onclick="quickSearch('凡人修仙传')">凡人修仙传</span>
        <span class="chip" onclick="quickSearch('三体')">三体</span>
        <span class="chip" onclick="quickSearch('繁花')">繁花</span>
      </div>
    </div>

    <div class="card">
      <h3>电视快捷遥控器</h3>
      <div class="grid3">
        <button class="secondary" onclick="sendRemote('seek_back')">◀ 快退 10s</button>
        <button onclick="sendRemote('play_pause')">播放 / 暂停</button>
        <button class="secondary" onclick="sendRemote('seek_fwd')">快进 10s ▶</button>
      </div>
      <div class="grid2">
        <button class="secondary" onclick="sendRemote('prev_ep')">上一集</button>
        <button class="secondary" onclick="sendRemote('next_ep')">下一集</button>
        <button class="secondary" onclick="sendRemote('toggle_fullscreen')">全屏 / 退出全屏</button>
        <button class="secondary" onclick="sendRemote('toggle_danmaku')">弹幕开 / 关</button>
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
      <div class="chips" id="subChips">加载中...</div>
    </div>

    <div class="card" id="repoCard" style="display:none;">
      <h3>切换多仓线路</h3>
      <div class="chips" id="repoChips"></div>
    </div>

    <div class="card">
      <h3>切换影视站点</h3>
      <div class="chips" id="siteChips">加载中...</div>
    </div>
  </div>

  <div id="pane-settings" class="pane">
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
      <h3>弹幕搜索 / 直链投屏</h3>
      <input id="dmKw" type="text" placeholder="输入弹幕搜索关键词" />
      <button class="secondary" onclick="pushDanmaku()" style="margin-bottom:12px;">推送弹幕关键词</button>
      <input id="playUrl" type="url" placeholder="输入 m3u8 / mp4 直链地址直接播放" />
      <button class="secondary" onclick="pushPlay()">推送直链立即播放</button>
    </div>
  </div>

  <div id="toast">已发送到电视</div>

<script>
function switchTab(name, el) {
  document.querySelectorAll('.tab').forEach(t => t.classList.remove('active'));
  document.querySelectorAll('.pane').forEach(p => p.classList.remove('active'));
  el.classList.add('active');
  document.getElementById('pane-' + name).classList.add('active');
  if (name === 'sources') refreshSources();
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

function quickSearch(word) {
  document.getElementById('kw').value = word;
  pushSearch(true);
}

function pushSearch(autoTrigger) {
  const keyword = document.getElementById('kw').value.trim();
  if (!keyword) return showToast('请输入搜片关键词', false);
  postJson('/api/search', { keyword, autoTrigger });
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

function saveSettings() {
  const skipIntroSec = parseInt(document.getElementById('skipIntro').value || '0', 10) || 0;
  const skipOutroSec = parseInt(document.getElementById('skipOutro').value || '0', 10) || 0;
  const autoPlayNext = document.getElementById('autoNext').checked;
  const preferSoftwareDecoder = document.getElementById('preferSw').checked;
  postJson('/api/settings', { skipIntroSec, skipOutroSec, autoPlayNext, preferSoftwareDecoder });
}

function pushDanmaku() {
  const keyword = document.getElementById('dmKw').value.trim();
  if (!keyword) return showToast('请输入弹幕关键词', false);
  postJson('/api/danmaku', { keyword });
}

function pushPlay() {
  const url = document.getElementById('playUrl').value.trim();
  if (!url) return showToast('请输入视频直链 URL', false);
  postJson('/api/play', { url, title: '手机推送直链' });
}

async function refreshSources() {
  try {
    const r = await fetch('/api/sources');
    const d = await r.json();
    const renderChips = (elId, arr, kind, valKey) => {
      const el = document.getElementById(elId);
      el.innerHTML = '';
      (arr || []).forEach(item => {
        const sp = document.createElement('span');
        sp.className = 'chip' + (item.active ? ' active' : '');
        sp.textContent = item.name;
        sp.onclick = () => selectSource(kind, item[valKey]);
        el.appendChild(sp);
      });
    };
    renderChips('subChips', d.subs, 'sub', 'id');
    const repoCard = document.getElementById('repoCard');
    if (d.repos && d.repos.length > 0) {
      repoCard.style.display = 'block';
      renderChips('repoChips', d.repos, 'repo', 'url');
    } else {
      repoCard.style.display = 'none';
    }
    renderChips('siteChips', d.sites, 'site', 'key');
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
  } catch (e) {
    document.getElementById('tvStatus').textContent = '局域网连接中';
  }
}
refreshStatus();
setInterval(refreshStatus, 4000);
</script>
</body>
</html>
    """.trimIndent()
}
