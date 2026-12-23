package com.jaben.jtv.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.UUID
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class OpenListCredentials(
    val id: String = "",
    val alias: String = "",
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val token: String = ""
) {
    val isConfigured: Boolean
        get() = serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank()

    val displayName: String
        get() {
            val cleanAlias = alias.trim()
            if (cleanAlias.isNotEmpty()) return cleanAlias
            val stripped = serverUrl.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .trimEnd('/')
            return stripped.ifBlank { "OpenList" }
        }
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
    private const val KEY_ACCOUNTS = "accounts_json"
    private const val KEY_ALIAS = "alias"
    private const val KEY_SERVER = "server_url"
    private const val KEY_USER = "username"
    private const val KEY_PASS = "password"
    private const val KEY_TOKEN = "token"
    private const val KEY_VIEW_MODE = "view_mode"
    private const val ALIST_PASSWORD_SALT = "https://github.com/alist-org/alist"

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

    private fun stripInvisible(raw: String): String {
        return raw.replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            .replace("\uFEFF", "")
            .replace("\r", "")
            .replace("\n", "")
    }

    fun normalizeServerUrl(raw: String): String {
        var s = stripInvisible(raw).trim().trimEnd('/')
        if (s.isNotEmpty() && !s.startsWith("http://", ignoreCase = true) && !s.startsWith("https://", ignoreCase = true)) {
            s = "http://$s"
        }
        return s.trimEnd('/')
    }

    private fun sha256Hex(input: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(String.format(Locale.ROOT, "%02x", b))
        }
        return sb.toString()
    }

    fun loadAccounts(context: Context): List<OpenListCredentials> {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = p.getString(KEY_ACCOUNTS, "").orEmpty()
        val list = mutableListOf<OpenListCredentials>()
        if (raw.isNotBlank()) {
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val server = normalizeServerUrl(o.optString("serverUrl"))
                    if (server.isBlank()) continue
                    list.add(
                        OpenListCredentials(
                            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                            alias = o.optString("alias").trim(),
                            serverUrl = server,
                            username = o.optString("username").trim(),
                            password = o.optString("password"),
                            token = o.optString("token")
                        )
                    )
                }
            }
        }
        // 兼容迁移旧版单账号配置
        if (list.isEmpty()) {
            val legacyServer = normalizeServerUrl(p.getString(KEY_SERVER, "").orEmpty())
            val legacyUser = p.getString(KEY_USER, "").orEmpty().trim()
            val legacyPass = p.getString(KEY_PASS, "").orEmpty()
            val legacyToken = p.getString(KEY_TOKEN, "").orEmpty()
            val legacyAlias = p.getString(KEY_ALIAS, "").orEmpty().trim()
            if (legacyServer.isNotBlank() && legacyUser.isNotBlank()) {
                val migrated = OpenListCredentials(
                    id = UUID.randomUUID().toString(),
                    alias = legacyAlias,
                    serverUrl = legacyServer,
                    username = legacyUser,
                    password = legacyPass,
                    token = legacyToken
                )
                list.add(migrated)
                saveAccountsInternal(context, list)
            }
        }
        return list
    }

    private fun saveAccountsInternal(context: Context, list: List<OpenListCredentials>) {
        val arr = JSONArray()
        for (c in list) {
            val server = normalizeServerUrl(c.serverUrl)
            if (server.isBlank()) continue
            arr.put(
                JSONObject().apply {
                    put("id", c.id.ifBlank { UUID.randomUUID().toString() })
                    put("alias", c.alias.trim())
                    put("serverUrl", server)
                    put("username", c.username.trim())
                    put("password", c.password)
                    put("token", c.token)
                }
            )
        }
        val first = list.firstOrNull()
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ACCOUNTS, arr.toString())
        if (first != null) {
            editor.putString(KEY_ALIAS, first.alias.trim())
                .putString(KEY_SERVER, normalizeServerUrl(first.serverUrl))
                .putString(KEY_USER, first.username.trim())
                .putString(KEY_PASS, first.password)
                .putString(KEY_TOKEN, first.token)
        } else {
            editor.remove(KEY_ALIAS)
                .remove(KEY_SERVER)
                .remove(KEY_USER)
                .remove(KEY_PASS)
                .remove(KEY_TOKEN)
        }
        editor.apply()
    }

    fun upsertAccount(context: Context, creds: OpenListCredentials): OpenListCredentials {
        val normalized = creds.copy(
            id = creds.id.ifBlank { UUID.randomUUID().toString() },
            alias = stripInvisible(creds.alias).trim(),
            serverUrl = normalizeServerUrl(creds.serverUrl),
            username = stripInvisible(creds.username).trim(),
            password = stripInvisible(creds.password)
        )
        val current = loadAccounts(context).toMutableList()
        val idx = current.indexOfFirst { it.id == normalized.id }
        if (idx >= 0) {
            current[idx] = normalized
        } else {
            val sameEndpointIdx = current.indexOfFirst {
                it.serverUrl.equals(normalized.serverUrl, ignoreCase = true) &&
                    it.username.equals(normalized.username, ignoreCase = true)
            }
            if (sameEndpointIdx >= 0) {
                val merged = normalized.copy(id = current[sameEndpointIdx].id)
                current[sameEndpointIdx] = merged
                saveAccountsInternal(context, current)
                return merged
            }
            current.add(normalized)
        }
        saveAccountsInternal(context, current)
        return normalized
    }

    fun deleteAccount(context: Context, id: String) {
        if (id.isBlank()) return
        val current = loadAccounts(context).filterNot { it.id == id }
        saveAccountsInternal(context, current)
    }

    fun loadCredentials(context: Context): OpenListCredentials {
        return loadAccounts(context).firstOrNull() ?: OpenListCredentials()
    }

    fun saveCredentials(context: Context, creds: OpenListCredentials) {
        upsertAccount(context, creds)
    }

    fun clearToken(context: Context, id: String = "") {
        val list = loadAccounts(context).toMutableList()
        if (list.isEmpty()) return
        var changed = false
        for (i in list.indices) {
            if (id.isBlank() || list[i].id == id) {
                list[i] = list[i].copy(token = "")
                changed = true
            }
        }
        if (changed) saveAccountsInternal(context, list)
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
            instanceFollowRedirects = true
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

    private fun attemptAuth(base: String, user: String, pass: String, hashed: Boolean): JSONObject {
        val endpoint = if (hashed) "$base/api/auth/login/hash" else "$base/api/auth/login"
        val body = JSONObject().apply {
            put("username", user)
            put("password", if (hashed) sha256Hex("$pass-$ALIST_PASSWORD_SALT") else pass)
        }
        return postJson(endpoint, body)
    }

    suspend fun login(
        context: Context,
        serverUrl: String,
        username: String,
        password: String,
        alias: String = "",
        id: String = ""
    ): Result<OpenListCredentials> = withContext(Dispatchers.IO) {
        runCatching {
            val base = normalizeServerUrl(serverUrl)
            require(base.isNotBlank()) { "请填写服务地址" }
            val cleanUser = stripInvisible(username).trim()
            require(cleanUser.isNotBlank()) { "请填写用户名" }
            val cleanPass = stripInvisible(password)
            val trimmedPass = cleanPass.trim()
            val cleanAlias = stripInvisible(alias).trim()

            val candidates = linkedSetOf<Triple<String, String, Boolean>>()
            candidates.add(Triple(cleanUser, cleanPass, false))
            candidates.add(Triple(cleanUser, cleanPass, true))
            if (trimmedPass != cleanPass && trimmedPass.isNotEmpty()) {
                candidates.add(Triple(cleanUser, trimmedPass, false))
                candidates.add(Triple(cleanUser, trimmedPass, true))
            }
            val lowerUser = cleanUser.lowercase(Locale.ROOT)
            if (lowerUser != cleanUser) {
                candidates.add(Triple(lowerUser, trimmedPass.ifEmpty { cleanPass }, false))
                candidates.add(Triple(lowerUser, trimmedPass.ifEmpty { cleanPass }, true))
            }

            var lastMsg = "登录失败"
            var matchedUser = cleanUser
            var matchedPass = cleanPass
            var token = ""

            for ((u, p, hashed) in candidates) {
                val resp = runCatching { attemptAuth(base, u, p, hashed) }.getOrNull() ?: continue
                val code = resp.optInt("code", -1)
                if (code == 200) {
                    val tok = resp.optJSONObject("data")?.optString("token").orEmpty()
                    if (tok.isNotBlank()) {
                        token = tok
                        matchedUser = u
                        matchedPass = p
                        break
                    }
                }
                val msg = resp.optString("message").ifBlank { "登录失败 (code=$code)" }
                lastMsg = msg
                val lowerMsg = msg.lowercase(Locale.ROOT)
                // 非用户名/密码错误（如 2FA、数据库锁定、网络路径错误）无需继续重试
                val isCredErr = lowerMsg.contains("invalid") ||
                    lowerMsg.contains("incorrect") ||
                    lowerMsg.contains("password") ||
                    lowerMsg.contains("username") ||
                    lowerMsg.contains("not found") ||
                    code == 400 || code == 401
                if (!isCredErr) break
            }

            if (token.isBlank()) {
                val hint = if (lastMsg.lowercase(Locale.ROOT).contains("invalid username or password")) {
                    "$lastMsg（请检查账号大小写、特殊字符、地址端口或 2FA）"
                } else {
                    lastMsg
                }
                throw IllegalStateException(hint)
            }

            val creds = OpenListCredentials(
                id = id.ifBlank { UUID.randomUUID().toString() },
                alias = cleanAlias,
                serverUrl = base,
                username = matchedUser,
                password = matchedPass,
                token = token
            )
            upsertAccount(context, creds)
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
                activeToken = login(context, base, creds.username, creds.password, creds.alias, creds.id).getOrThrow().token
            }
            fun fetch(tok: String, forceRefresh: Boolean): JSONObject {
                val body = JSONObject().apply {
                    put("path", cleanPath)
                    put("password", "")
                    put("page", 1)
                    put("per_page", 500)
                    put("refresh", forceRefresh)
                }
                return postJson("$base/api/fs/list", body, token = tok)
            }
            var resp = fetch(activeToken, refresh)
            val firstCode = resp.optInt("code", -1)
            if ((firstCode == 401 || firstCode == 403) && creds.isConfigured) {
                activeToken = login(context, base, creds.username, creds.password, creds.alias, creds.id).getOrThrow().token
                resp = fetch(activeToken, refresh)
            }
            var code = resp.optInt("code", -1)
            var msg = resp.optString("message")
            // OpenList 账号未开启「强制刷新」权限时，refresh=true 会返回 403 / permission 错误；自动回退 refresh=false 重新拉取
            if (code != 200 && refresh && (
                    code == 403 ||
                    msg.contains("permission", ignoreCase = true) ||
                    msg.contains("refresh", ignoreCase = true) ||
                    msg.contains("denied", ignoreCase = true) ||
                    msg.contains("forbidden", ignoreCase = true) ||
                    msg.contains("权限")
                )
            ) {
                resp = fetch(activeToken, false)
                code = resp.optInt("code", -1)
                msg = resp.optString("message")
            }
            if (code != 200) {
                throw IllegalStateException(msg.ifBlank { "读取目录失败 (code=$code)" })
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
                activeToken = login(context, base, creds.username, creds.password, creds.alias, creds.id).getOrThrow().token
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
                activeToken = login(context, base, creds.username, creds.password, creds.alias, creds.id).getOrThrow().token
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
