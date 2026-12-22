package com.jaben.jtv.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Locale
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class OpenListCredentials(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val token: String = ""
) {
    val isConfigured: Boolean
        get() = serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()
}

data class OpenListItem(
    val name: String,
    val path: String,
    val size: Long = 0L,
    val isDir: Boolean = false,
    val modified: String = "",
    val thumb: String = "",
    val type: Int = 0,
    val sign: String = ""
) {
    val extension: String
        get() = name.substringAfterLast('.', "").lowercase(Locale.ROOT)

    val isVideo: Boolean
        get() = !isDir && (type == 2 || extension in VIDEO_EXTS)

    val isImage: Boolean
        get() = !isDir && (type == 5 || extension in IMAGE_EXTS)

    val isAudio: Boolean
        get() = !isDir && (type == 3 || extension in AUDIO_EXTS)

    companion object {
        private val VIDEO_EXTS = setOf(
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "ts", "m2ts", "m3u8", "rmvb", "mpg", "mpeg", "3gp", "iso", "vob"
        )
        private val IMAGE_EXTS = setOf(
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "avif"
        )
        private val AUDIO_EXTS = setOf(
            "mp3", "flac", "wav", "aac", "m4a", "ogg", "opus", "wma"
        )
    }
}

data class OpenListFileDetail(
    val name: String,
    val path: String,
    val size: Long = 0L,
    val rawUrl: String = "",
    val thumb: String = "",
    val type: Int = 0,
    val sign: String = "",
    val headers: Map<String, String> = emptyMap()
)

object OpenListClient {
    private const val PREFS = "jtv_openlist_prefs"
    private const val KEY_SERVER = "server_url"
    private const val KEY_USER = "username"
    private const val KEY_PASS = "password"
    private const val KEY_TOKEN = "token"
    private const val KEY_VIEW_MODE = "view_mode"

    private val trustAllSslFactory by lazy {
        runCatching {
            val tm = arrayOf<TrustManager>(object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
                override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            })
            SSLContext.getInstance("TLS").apply {
                init(null, tm, SecureRandom())
            }.socketFactory
        }.getOrNull()
    }
    private val trustAllHosts = HostnameVerifier { _, _ -> true }

    fun normalizeServerUrl(raw: String): String {
        var s = raw.trim().trimEnd('/')
        if (s.isNotEmpty() && !s.startsWith("http://", ignoreCase = true) && !s.startsWith("https://", ignoreCase = true)) {
            s = "http://$s"
        }
        return s.trimEnd('/')
    }

    fun loadCredentials(context: Context): OpenListCredentials {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return OpenListCredentials(
            serverUrl = p.getString(KEY_SERVER, "").orEmpty(),
            username = p.getString(KEY_USER, "").orEmpty(),
            password = p.getString(KEY_PASS, "").orEmpty(),
            token = p.getString(KEY_TOKEN, "").orEmpty()
        )
    }

    fun saveCredentials(context: Context, creds: OpenListCredentials) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_SERVER, normalizeServerUrl(creds.serverUrl))
            .putString(KEY_USER, creds.username.trim())
            .putString(KEY_PASS, creds.password)
            .putString(KEY_TOKEN, creds.token)
            .apply()
    }

    fun clearToken(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_TOKEN)
            .apply()
    }

    fun loadViewMode(context: Context): String {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_VIEW_MODE, "grid")
            ?.takeIf { it == "list" || it == "grid" }
            ?: "grid"
    }

    fun saveViewMode(context: Context, mode: String) {
        if (mode != "list" && mode != "grid") return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_VIEW_MODE, mode)
            .apply()
    }

    private fun joinPath(parent: String, name: String): String {
        val cleanParent = if (parent.isBlank() || parent == "/") "/" else "/" + parent.trim('/')
        return if (cleanParent == "/") "/$name" else "$cleanParent/$name"
    }

    private fun resolveAbsoluteUrl(baseServer: String, raw: String): String {
        val r = raw.trim()
        if (r.isEmpty()) return ""
        if (r.startsWith("http://", ignoreCase = true) || r.startsWith("https://", ignoreCase = true)) return r
        if (r.startsWith("//")) {
            val scheme = if (baseServer.startsWith("https://", ignoreCase = true)) "https:" else "http:"
            return "$scheme$r"
        }
        return if (r.startsWith("/")) "$baseServer$r" else "$baseServer/$r"
    }

    private fun postJson(urlStr: String, body: JSONObject, token: String = "", timeoutMs: Int = 12_000): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            if (this is HttpsURLConnection) {
                trustAllSslFactory?.let { sslSocketFactory = it }
                hostnameVerifier = trustAllHosts
            }
            requestMethod = "POST"
            doOutput = true
            connectTimeout = timeoutMs
            readTimeout = timeoutMs + 5_000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "JTV-OpenList/1.0")
            if (token.isNotBlank()) {
                setRequestProperty("Authorization", token)
            }
        }
        return try {
            val payload = body.toString().toByteArray(Charsets.UTF_8)
            conn.outputStream.use { it.write(payload) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val txt = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (txt.isBlank()) throw IllegalStateException("HTTP $code 空响应")
            JSONObject(txt)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun login(
        context: Context,
        serverUrl: String,
        username: String,
        password: String
    ): Result<OpenListCredentials> = withContext(Dispatchers.IO) {
        runCatching {
            val base = normalizeServerUrl(serverUrl)
            require(base.isNotBlank()) { "请填写服务地址" }
            val user = username.trim()
            require(user.isNotBlank()) { "请填写用户名" }
            val body = JSONObject().apply {
                put("username", user)
                put("password", password)
            }
            val resp = postJson("$base/api/auth/login", body)
            val code = resp.optInt("code", -1)
            val msg = resp.optString("message").ifBlank { "登录失败 (code=$code)" }
            if (code != 200) throw IllegalStateException(msg)
            val token = resp.optJSONObject("data")?.optString("token").orEmpty()
            if (token.isBlank()) throw IllegalStateException("未返回登录 Token")
            val creds = OpenListCredentials(serverUrl = base, username = user, password = password, token = token)
            saveCredentials(context, creds)
            creds
        }
    }

    suspend fun listDir(
        context: Context,
        creds: OpenListCredentials,
        path: String = "/",
        refresh: Boolean = false
    ): Result<List<OpenListItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val base = normalizeServerUrl(creds.serverUrl)
            require(base.isNotBlank()) { "服务地址为空" }
            val cleanPath = if (path.isBlank()) "/" else if (path.startsWith("/")) path else "/$path"
            var activeToken = creds.token
            if (activeToken.isBlank() && creds.isConfigured) {
                activeToken = login(context, base, creds.username, creds.password).getOrThrow().token
            }
            fun fetch(tok: String): JSONObject {
                val body = JSONObject().apply {
                    put("path", cleanPath)
                    put("password", "")
                    put("page", 1)
                    put("per_page", 500)
                    put("refresh", refresh)
                }
                return postJson("$base/api/fs/list", body, token = tok)
            }
            var resp = fetch(activeToken)
            if (resp.optInt("code", -1) == 401 && creds.isConfigured) {
                activeToken = login(context, base, creds.username, creds.password).getOrThrow().token
                resp = fetch(activeToken)
            }
            val code = resp.optInt("code", -1)
            if (code != 200) {
                throw IllegalStateException(resp.optString("message").ifBlank { "读取目录失败 (code=$code)" })
            }
            val arr: JSONArray = resp.optJSONObject("data")?.optJSONArray("content") ?: JSONArray()
            val list = ArrayList<OpenListItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                if (name.isEmpty()) continue
                val thumbRaw = o.optString("thumb").trim()
                list.add(
                    OpenListItem(
                        name = name,
                        path = joinPath(cleanPath, name),
                        size = o.optLong("size", 0L),
                        isDir = o.optBoolean("is_dir", false),
                        modified = o.optString("modified").trim(),
                        thumb = resolveAbsoluteUrl(base, thumbRaw),
                        type = o.optInt("type", 0),
                        sign = o.optString("sign").trim()
                    )
                )
            }
            list.sortedWith(Comparator { a, b ->
                if (a.isDir != b.isDir) return@Comparator if (a.isDir) -1 else 1
                naturalCompare(a.name, b.name)
            })
        }
    }

    suspend fun getFile(
        context: Context,
        creds: OpenListCredentials,
        path: String
    ): Result<OpenListFileDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val base = normalizeServerUrl(creds.serverUrl)
            require(base.isNotBlank()) { "服务地址为空" }
            val cleanPath = if (path.startsWith("/")) path else "/$path"
            var activeToken = creds.token
            if (activeToken.isBlank() && creds.isConfigured) {
                activeToken = login(context, base, creds.username, creds.password).getOrThrow().token
            }
            fun fetch(tok: String): JSONObject {
                val body = JSONObject().apply {
                    put("path", cleanPath)
                    put("password", "")
                }
                return postJson("$base/api/fs/get", body, token = tok)
            }
            var resp = fetch(activeToken)
            if (resp.optInt("code", -1) == 401 && creds.isConfigured) {
                activeToken = login(context, base, creds.username, creds.password).getOrThrow().token
                resp = fetch(activeToken)
            }
            val code = resp.optInt("code", -1)
            if (code != 200) {
                throw IllegalStateException(resp.optString("message").ifBlank { "获取文件直链失败 (code=$code)" })
            }
            val data = resp.optJSONObject("data") ?: throw IllegalStateException("响应缺少 data")
            val headers = mutableMapOf<String, String>()
            val headerObj = data.optJSONObject("header")
            if (headerObj != null) {
                val keys = headerObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = headerObj.optString(k)
                    if (v.isNotBlank()) headers[k] = v
                }
            }
            OpenListFileDetail(
                name = data.optString("name").trim(),
                path = cleanPath,
                size = data.optLong("size", 0L),
                rawUrl = resolveAbsoluteUrl(base, data.optString("raw_url")),
                thumb = resolveAbsoluteUrl(base, data.optString("thumb")),
                type = data.optInt("type", 0),
                sign = data.optString("sign").trim(),
                headers = headers
            )
        }
    }

    fun parentPath(path: String): String {
        val clean = path.trim().trimEnd('/')
        if (clean.isEmpty() || clean == "/") return "/"
        val idx = clean.lastIndexOf('/')
        return if (idx <= 0) "/" else clean.substring(0, idx)
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var v = bytes.toDouble()
        var i = 0
        while (v >= 1024.0 && i < units.lastIndex) {
            v /= 1024.0
            i++
        }
        return if (i == 0) "${bytes}B" else String.format(Locale.ROOT, "%.1f%s", v, units[i])
    }

    private fun naturalCompare(a: String, b: String): Int {
        val la = a.lowercase(Locale.ROOT)
        val lb = b.lowercase(Locale.ROOT)
        var ia = 0
        var ib = 0
        while (ia < la.length && ib < lb.length) {
            val ca = la[ia]
            val cb = lb[ib]
            if (ca.isDigit() && cb.isDigit()) {
                var ea = ia
                while (ea < la.length && la[ea].isDigit()) ea++
                var eb = ib
                while (eb < lb.length && lb[eb].isDigit()) eb++
                val sa = la.substring(ia, ea).trimStart('0').ifEmpty { "0" }
                val sb = lb.substring(ib, eb).trimStart('0').ifEmpty { "0" }
                if (sa.length != sb.length) return sa.length - sb.length
                val cmp = sa.compareTo(sb)
                if (cmp != 0) return cmp
                ia = ea
                ib = eb
            } else {
                if (ca != cb) return ca - cb
                ia++
                ib++
            }
        }
        return la.length - lb.length
    }
}
