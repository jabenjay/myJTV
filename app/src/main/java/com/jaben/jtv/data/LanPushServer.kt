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
    data class ConfigUrl(val url: String, val autoLoad: Boolean = true) : LanPushEvent
    data class DanmakuKeyword(val keyword: String) : LanPushEvent
    data class DirectPlayUrl(val url: String, val title: String = "") : LanPushEvent
}

/**
 * 内置轻量级局域网 HTTP 推送服务（默认端口 9978）：
 * 手机扫码打开控制台网页后，可向电视端实时推送搜片关键词、影视源/多仓配置接口 URL、弹幕关键词或直链播放地址。
 */
object LanPushServer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var boundPort: Int = 9978

    @Volatile
    private var running = false

    private val _serverUrl = MutableStateFlow("")
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _events = MutableSharedFlow<LanPushEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<LanPushEvent> = _events.asSharedFlow()

    @Volatile
    var currentStatusSite: String = "未配置"

    @Volatile
    var currentPlayingTitle: String = "暂无播放"

    fun start(context: Context? = null) {
        if (running) {
            refreshLanAddress()
            return
        }
        running = true
        scope.launch {
            var ss: ServerSocket? = null
            for (port in 9978..9985) {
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
                    val json = JSONObject().apply {
                        put("app", "JTV")
                        put("url", refreshLanAddress())
                        put("site", currentStatusSite)
                        put("playing", currentPlayingTitle)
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
                    val autoLoad = params["autoLoad"]?.lowercase() != "false"
                    if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                        writeJsonError(sock, 400, "请输入有效的 http/https 接口地址")
                    } else {
                        _events.tryEmit(LanPushEvent.ConfigUrl(url, autoLoad))
                        AppLogManager.log("LAN", "收到手机推送接口: $url")
                        writeJsonOk(sock, "已推送影视源接口")
                    }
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
<title>JTV 手机遥控推送控制台</title>
<style>
  :root {
    --bg: #0b101b; --card: #131b2e; --border: #23304d;
    --primary: #38bdf8; --primary-dark: #0284c7; --text: #f1f5f9; --muted: #94a3b8;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0; padding: 16px; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    background: var(--bg); color: var(--text); max-width: 560px; margin-inline: auto;
  }
  .header {
    display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px;
    padding: 12px 14px; border-radius: 14px; background: linear-gradient(135deg, #131c31, #0f172a);
    border: 1px solid var(--border);
  }
  .brand { font-size: 20px; font-weight: 800; letter-spacing: 0.5px; }
  .brand span { color: var(--primary); }
  .status { font-size: 12px; color: var(--muted); text-align: right; line-height: 1.4; }
  .card {
    background: var(--card); border: 1px solid var(--border); border-radius: 14px;
    padding: 14px; margin-bottom: 12px;
  }
  .card h3 { margin: 0 0 10px 0; font-size: 15px; font-weight: 700; color: #e2e8f0; }
  input, textarea {
    width: 100%; padding: 11px 12px; border-radius: 10px; border: 1px solid var(--border);
    background: #0b1120; color: var(--text); font-size: 14px; outline: none; margin-bottom: 10px;
  }
  input:focus, textarea:focus { border-color: var(--primary); }
  .row { display: flex; gap: 8px; }
  button {
    flex: 1; padding: 11px 14px; border: none; border-radius: 10px; font-size: 14px;
    font-weight: 700; cursor: pointer; background: var(--primary); color: #06121e;
  }
  button.secondary { background: #1e293b; color: #e2e8f0; border: 1px solid var(--border); }
  button:active { opacity: 0.85; }
  .chips { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; }
  .chip {
    font-size: 12px; padding: 5px 10px; border-radius: 999px; background: #1e293b;
    color: #cbd5e1; border: 1px solid var(--border); cursor: pointer;
  }
  #toast {
    position: fixed; left: 50%; bottom: 24px; transform: translateX(-50%);
    background: #0f172a; color: #38bdf8; border: 1px solid #38bdf8;
    padding: 9px 16px; border-radius: 999px; font-size: 13px; font-weight: 600;
    opacity: 0; pointer-events: none; transition: opacity 0.2s; z-index: 99;
  }
  #toast.show { opacity: 1; }
</style>
</head>
<body>
  <div class="header">
    <div class="brand">J<span>TV</span> 推送控制台</div>
    <div class="status" id="tvStatus">连接电视端中...</div>
  </div>

  <div class="card">
    <h3>1. 推送搜片关键词</h3>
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
    <h3>2. 推送影视源 / 多仓接口 URL</h3>
    <input id="cfgUrl" type="url" placeholder="粘贴 TVBox 单仓或多仓配置链接 (http/https)" />
    <div class="row">
      <button onclick="pushConfig(true)">推送并一键加载</button>
      <button class="secondary" onclick="pushConfig(false)">仅填入配置框</button>
    </div>
  </div>

  <div class="card">
    <h3>3. 弹幕关键词 / 直链播放</h3>
    <input id="dmKw" type="text" placeholder="输入弹幕搜索关键词（可选）" />
    <div class="row" style="margin-bottom: 10px;">
      <button class="secondary" onclick="pushDanmaku()">推送弹幕关键词</button>
    </div>
    <input id="playUrl" type="url" placeholder="输入 m3u8 / mp4 直链地址直接投屏播放" />
    <div class="row">
      <button class="secondary" onclick="pushPlay()">推送直链立即播放</button>
    </div>
  </div>

  <div id="toast">已发送到电视</div>

<script>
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

function pushConfig(autoLoad) {
  const url = document.getElementById('cfgUrl').value.trim();
  if (!url) return showToast('请输入配置接口 URL', false);
  postJson('/api/config', { url, autoLoad });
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

async function refreshStatus() {
  try {
    const r = await fetch('/api/status');
    const d = await r.json();
    document.getElementById('tvStatus').innerHTML =
      '当前源: ' + (d.site || '未配置') + '<br/>播放: ' + (d.playing || '暂无');
  } catch (e) {
    document.getElementById('tvStatus').textContent = '局域网连接中';
  }
}
refreshStatus();
setInterval(refreshStatus, 5000);
</script>
</body>
</html>
    """.trimIndent()
}
