package com.jaben.jtv.data

import android.app.Activity
import android.content.Context
import com.jaben.jtv.JtvApplication
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import com.dokar.quickjs.binding.function
import com.dokar.quickjs.quickJs
import dalvik.system.DexClassLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.IDN
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Android 端 TVBox 插件运行时：
 * 1. 通过 DexClassLoader 动态加载配置中的 spider.jar，反射调用 com.github.catvod.spider.*
 * 2. 若站点为 csp_XBPQ / csp_XYQHiker 且 jar 不可用，自动回退至内置纯 Kotlin 规则解析引擎。
 */
class TvBoxSpiderManager(
    private val context: Context,
    private val onLog: ((String) -> Unit)? = null
) {

    private val appContext = context.applicationContext
    private val jarCacheDir = File(appContext.codeCacheDir, "tvbox_spiders").apply { mkdirs() }
    private val optDir = File(appContext.codeCacheDir, "tvbox_spiders_opt").apply { mkdirs() }
    private val pyCacheDir = File(appContext.codeCacheDir, "tvbox_py_spiders").apply { mkdirs() }
    private val jsCacheDir = File(appContext.codeCacheDir, "tvbox_js_spiders").apply { mkdirs() }
    private val pyScriptPathCache = ConcurrentHashMap<String, String>()
    private val jsScriptTextCache = ConcurrentHashMap<String, String>()
    private val pyStartLock = Any()
    @Volatile
    private var pyStarted = false
    private val drpyRunnerCode: String by lazy {
        appContext.assets.open("tvbox_drpy_runner.js").bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
    private val jarLoadMutexes = ConcurrentHashMap<String, Mutex>()
    private val jarLoadSem = Semaphore(2)
    private val jsEvalMutex = Mutex()
    private val pyEvalMutex = Mutex()
    // QuickJS C 运行时严格要求单线程创建/求值/销毁，传 Dispatchers.IO 多线程池会触发 native SIGSEGV 闪退
    private val jsDispatcher by lazy {
        Executors.newSingleThreadExecutor { r ->
            Thread({
                runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }
                r.run()
            }, "JtvQuickJs").apply { isDaemon = true }
        }.asCoroutineDispatcher()
    }
    private val pyDispatcher by lazy {
        Executors.newSingleThreadExecutor { r ->
            Thread({
                runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }
                r.run()
            }, "JtvPython").apply { isDaemon = true }
        }.asCoroutineDispatcher()
    }
    private val classLoaders = ConcurrentHashMap<String, DexClassLoader>()
    private val classLoaderOrder = java.util.Collections.synchronizedList(mutableListOf<String>())
    private val dexNativeJarUrls = ConcurrentHashMap.newKeySet<String>()
    private val jarExecMutexes = ConcurrentHashMap<String, Mutex>()
    private val failedJarCooldown = ConcurrentHashMap<String, Long>()

    fun clearInstances() {
        spiderInstances.clear()
        failedJarCooldown.clear()
        pyScriptPathCache.clear()
        jsScriptTextCache.clear()
        runCatching {
            if (Python.isStarted()) {
                Python.getInstance().getModule("py_spider_runner").callAttr("clear_cache")
            }
        }
    }

    private fun ensurePythonStarted(): Python {
        if (!pyStarted || !Python.isStarted()) {
            synchronized(pyStartLock) {
                if (!Python.isStarted()) {
                    Python.start(AndroidPlatform(appContext))
                }
                pyStarted = true
            }
        }
        return Python.getInstance()
    }

    private fun pickScriptUrl(site: TvBoxSite, extSuffix: String): String {
        val apiClean = site.effectiveApi.trim()
        val extClean = site.ext.trim()
        val apiNoQ = apiClean.substringBefore('?').substringBefore('#').lowercase()
        val extNoQ = extClean.substringBefore('?').substringBefore('#').lowercase()
        return when {
            extNoQ.endsWith(extSuffix) && extClean.startsWith("http", ignoreCase = true) -> extClean
            apiNoQ.endsWith(extSuffix) && apiClean.startsWith("http", ignoreCase = true) -> apiClean
            else -> ""
        }
    }

    private suspend fun resolvePythonScriptPath(site: TvBoxSite): String? = withContext(Dispatchers.IO) {
        val scriptUrl = pickScriptUrl(site, ".py")
        if (scriptUrl.isBlank()) return@withContext null
        pyScriptPathCache[scriptUrl]?.let { cached ->
            if (File(cached).exists()) return@withContext cached
        }
        val hash = md5Hex(scriptUrl)
        val outFile = File(pyCacheDir, "$hash.py")
        if (!outFile.exists() || outFile.length() < 32L) {
            val bytes = runCatching { downloadBytes(scriptUrl, 10_000) }.getOrNull() ?: return@withContext null
            outFile.writeBytes(bytes)
        }
        pyScriptPathCache[scriptUrl] = outFile.absolutePath
        outFile.absolutePath
    }

    private suspend fun resolveJsScriptText(site: TvBoxSite): String? = withContext(Dispatchers.IO) {
        val scriptUrl = pickScriptUrl(site, ".js")
        if (scriptUrl.isBlank()) return@withContext null
        jsScriptTextCache[scriptUrl]?.let { return@withContext it }
        val hash = md5Hex(scriptUrl)
        val outFile = File(jsCacheDir, "$hash.js")
        val rawText = if (outFile.exists() && outFile.length() >= 16L) {
            outFile.readText(Charsets.UTF_8)
        } else {
            val bytes = runCatching { downloadBytes(scriptUrl, 10_000) }.getOrNull() ?: return@withContext null
            val txt = String(bytes, Charsets.UTF_8)
            outFile.writeText(txt, Charsets.UTF_8)
            txt
        }
        val normalized = preprocessJsSpider(rawText)
        jsScriptTextCache[scriptUrl] = normalized
        normalized
    }

    private fun preprocessJsSpider(raw: String): String {
        val noImports = raw.replace(Regex("""^\s*import\s+.*?;?\s*$""", RegexOption.MULTILINE), "")
        return noImports
            .replace(Regex("""\bexport\s+default\s+"""), "var __JS_SPIDER__ = ")
            .replace(Regex("""\bexport\s+function\s+"""), "function ")
            .replace(Regex("""\bexport\s+(const|let|var)\s+"""), "$1 ")
    }

    private fun executeSyncHttpForJs(
        urlStr: String,
        method: String,
        headersJson: String,
        body: String,
        timeoutMs: Int
    ): String {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                if (this is HttpsURLConnection) {
                    sslFactory?.let { sslSocketFactory = it }
                    hostnameVerifier = trustAllHosts
                }
                requestMethod = method.ifBlank { "GET" }
                instanceFollowRedirects = true
                val t = timeoutMs.coerceIn(2_000, 15_000)
                connectTimeout = t
                readTimeout = t
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                if (headersJson.isNotBlank() && headersJson.trim().startsWith("{")) {
                    runCatching {
                        val hObj = JSONObject(headersJson)
                        hObj.keys().forEach { k ->
                            val v = hObj.optString(k)
                            if (k.isNotBlank() && v.isNotBlank()) setRequestProperty(k, v)
                        }
                    }
                }
                if (requestMethod == "POST" && body.isNotEmpty()) {
                    doOutput = true
                    outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
            }
            try {
                val code = conn.responseCode
                val stream = if (code in 200..399) conn.inputStream else (conn.errorStream ?: conn.inputStream)
                val content = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val hdrs = JSONObject()
                conn.headerFields.forEach { (k, v) ->
                    if (!k.isNullOrBlank() && !v.isNullOrEmpty()) {
                        hdrs.put(k, v.joinToString("; "))
                    }
                }
                JSONObject()
                    .put("code", code)
                    .put("content", content)
                    .put("headers", hdrs)
                    .toString()
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            JSONObject()
                .put("code", 0)
                .put("content", "")
                .put("error", err.message ?: "http error")
                .toString()
        }
    }

    private suspend fun evalJsSpider(site: TvBoxSite, callExpr: String): String = jsEvalMutex.withLock {
        val scriptCode = resolveJsScriptText(site) ?: return@withLock ""
        if (scriptCode.length > 2 * 1024 * 1024) return@withLock ""
        val rawExtText = resolveExtString(site.ext, forceDownloadJson = false)
        val extText = injectCloudDriveAuthIntoExt(site, rawExtText)
        // 使用 NonCancellable + 专属单线程 jsDispatcher，防止外部超时取消半路释放正在执行的 native JSRuntime 引发 SIGSEGV
        withContext(NonCancellable) {
            runCatching {
                quickJs(jsDispatcher) {
                    function("__jools_req") { args ->
                        val u = args.getOrNull(0)?.toString().orEmpty()
                        val m = args.getOrNull(1)?.toString().orEmpty().ifBlank { "GET" }
                        val h = args.getOrNull(2)?.toString().orEmpty()
                        val b = args.getOrNull(3)?.toString().orEmpty()
                        val t = (args.getOrNull(4)?.toString()?.toDoubleOrNull()?.toInt() ?: 4500).coerceIn(1500, 4500)
                        executeSyncHttpForJs(u, m, h, b, t)
                    }
                    evaluate<Any?>(drpyRunnerCode)
                    evaluate<Any?>(scriptCode)
                    evaluate<Any?>("__tvbox_init(${JSONObject.quote(extText)})")
                    evaluate<String>(callExpr)
                }
            }.getOrDefault("")
        }
    }

    data class SpiderPlayResult(
        val url: String,
        val headers: Map<String, String> = emptyMap(),
        val needsParse: Boolean = false
    )

    private fun isDirectPlayableMediaUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        if (lower.startsWith("data:application/dash+xml") || lower.startsWith("data:")) return true
        val cleanPath = lower.substringBefore('?').substringBefore('#')
        val exts = listOf(".m3u8", ".mp4", ".mpd", ".mkv", ".ts", ".mov", ".m4v", ".avi", ".flv", ".webm", ".wmv", ".3gp", ".mpg", ".mpeg", ".rmvb", ".rm", ".vob", ".mp3", ".aac", ".m4a")
        return exts.any { cleanPath.endsWith(it) || lower.contains("$it?") }
    }

    private fun isLikelyWebPageUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.ROOT)
        if (isDirectPlayableMediaUrl(lower)) return false
        val cleanPath = lower.substringBefore('?').substringBefore('#')
        if (cleanPath.endsWith(".html") || cleanPath.endsWith(".htm") || cleanPath.endsWith(".shtml") || cleanPath.endsWith(".php") || cleanPath.endsWith(".aspx")) {
            return true
        }
        return listOf(
            "v.qq.com/x/", "iqiyi.com/v_", "v.youku.com/", "mgtv.com/b/",
            "bilibili.com/video/", "bilibili.com/bangumi/", "ixigua.com/", "le.com/ptv/"
        ).any { lower.contains(it) }
    }

    private fun parseSpiderPlayResult(raw: String): SpiderPlayResult? {
        if (raw.isBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val urlVal = o.opt("url")
            val resolvedUrl = when (urlVal) {
                is String -> urlVal.trim().takeIf { it.startsWith("http://") || it.startsWith("https://") || it.startsWith("data:application/dash+xml", ignoreCase = true) || it.startsWith("data:") }
                is JSONArray -> {
                    var found: String? = null
                    for (i in 0 until urlVal.length()) {
                        val cand = urlVal.optString(i).trim()
                        if (cand.startsWith("http://") || cand.startsWith("https://") || cand.startsWith("data:application/dash+xml", ignoreCase = true) || cand.startsWith("data:")) {
                            found = cand
                            break
                        }
                    }
                    found
                }
                else -> null
            } ?: return@runCatching null

            val headers = mutableMapOf<String, String>()
            val hdrObj = when (val hVal = o.opt("header")) {
                is JSONObject -> hVal
                is String -> runCatching { JSONObject(hVal) }.getOrNull()
                else -> null
            }
            hdrObj?.keys()?.forEach { k ->
                val v = hdrObj.optString(k).trim()
                if (k.isNotBlank() && v.isNotBlank()) headers[k] = v
            }
            val parseFlag = o.optInt("parse", 0)
            val jxFlag = o.optInt("jx", 0)
            val formatHint = o.optString("format").lowercase(Locale.ROOT)
            val needsParse = ((parseFlag == 1 || jxFlag == 1 || formatHint.contains("html")) && !isDirectPlayableMediaUrl(resolvedUrl)) ||
                isLikelyWebPageUrl(resolvedUrl)
            SpiderPlayResult(url = resolvedUrl, headers = headers, needsParse = needsParse)
        }.getOrNull()
    }

    private fun parsePlayerJsonWithHeaders(raw: String): Pair<String, Map<String, String>>? =
        parseSpiderPlayResult(raw)?.let { it.url to it.headers }

    suspend fun prewarmPlugins(prioritySites: List<TvBoxSite>, configSpiderUrl: String) = withContext(Dispatchers.IO) {
        TvBoxCloudDriveAuthManager.syncToSpiderStorage(appContext)
        val jarUrls = buildList {
            if (configSpiderUrl.isNotBlank()) add(configSpiderUrl)
            prioritySites.forEach { s ->
                if (s.jar.isNotBlank()) add(s.jar)
            }
        }.map { cleanJarUrl(it) }.filter { it.startsWith("http", ignoreCase = true) }.distinct().take(4)

        for (jar in jarUrls) {
            runCatching { getClassLoader(jar) }
            kotlinx.coroutines.delay(180L)
        }
        for (site in prioritySites.take(8)) {
            runCatching { getSpiderInstance(site, configSpiderUrl) }
            kotlinx.coroutines.delay(120L)
        }
    }
    private val spiderInstances = ConcurrentHashMap<String, Any>()
    private val cloudSearchSem = Semaphore(6)
    private val spiderSearchSem = Semaphore(2)
    private val spiderInitHandler: android.os.Handler by lazy {
        val ht = android.os.HandlerThread("JtvSpiderInit", android.os.Process.THREAD_PRIORITY_BACKGROUND)
        ht.start()
        android.os.Handler(ht.looper)
    }

    private val sslFactory by lazy {
        runCatching {
            val tm = arrayOf<TrustManager>(object : X509TrustManager {
                override fun checkClientTrusted(c: Array<java.security.cert.X509Certificate>, a: String) {}
                override fun checkServerTrusted(c: Array<java.security.cert.X509Certificate>, a: String) {}
                override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
            })
            SSLContext.getInstance("TLS").apply { init(null, tm, java.security.SecureRandom()) }.socketFactory
        }.getOrNull()
    }
    private val trustAllHosts = HostnameVerifier { _, _ -> true }

    private fun cleanJarUrl(raw: String): String {
        val t = raw.trim()
        val semi = t.indexOf(";md5;")
        val clean = if (semi > 0) t.substring(0, semi).trim() else t.substringBefore(";").trim()
        // 修复代理嵌套 URL 中被折叠成单斜杠的协议头（如 https://ghfast.top/https:/raw.githubusercontent.com/...）
        return clean.replace(Regex("(?<=.)(https?):/(?!/)", RegexOption.IGNORE_CASE), "$1://")
    }

    private fun buildMirrorCandidates(rawUrl: String): List<String> {
        val fixed = rawUrl.trim().replace(Regex("(?<=.)(https?):/(?!/)", RegexOption.IGNORE_CASE), "$1://")
        val normalized = normalizeIdnUrl(fixed)
        val out = LinkedHashSet<String>()
        // 解包已带 ghfast/gh-proxy 前缀的嵌套 GitHub 链接，优先走实测可用的 gh-proxy.com
        val nestedMatch = Regex("^https?://(?:ghfast\\.top|gh-proxy\\.com|gh-proxy\\.org|mirror\\.ghproxy\\.com|ghproxy\\.net|ghp\\.ci)/(https?://.+)$", RegexOption.IGNORE_CASE)
            .find(normalized)
        val innerGitHub = nestedMatch?.groupValues?.getOrNull(1)
        val githubTarget = when {
            innerGitHub != null && (innerGitHub.contains("github.com", true) || innerGitHub.contains("githubusercontent.com", true)) -> innerGitHub
            GitHubMirrorHelper.isGitHubResourceUrl(normalized) -> normalized
            else -> null
        }
        if (githubTarget != null) {
            out.add("https://gh-proxy.com/$githubTarget")
            out.add("https://gh-proxy.org/$githubTarget")
            if (GitHubMirrorHelper.isEnabled(appContext)) {
                out.addAll(GitHubMirrorHelper.buildCandidateUrls(appContext, githubTarget))
            }
            out.add("https://ghfast.top/$githubTarget")
            out.add(githubTarget)
        } else {
            out.add(normalized)
        }
        return out.toList()
    }

    private fun md5Hex(s: String): String {
        val bytes = MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun normalizeIdnUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        val urlObj = runCatching { URL(trimmed) }.getOrNull() ?: return trimmed
        val host = urlObj.host ?: return trimmed
        if (host.isEmpty() || host.all { it.code < 128 }) return trimmed
        val asciiHost = runCatching { IDN.toASCII(host) }.getOrDefault(host)
        if (asciiHost == host) return trimmed
        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd < 0) return trimmed
        val hostStart = trimmed.indexOf(host, startIndex = schemeEnd + 3)
        if (hostStart < 0) return trimmed
        return trimmed.substring(0, hostStart) + asciiHost + trimmed.substring(hostStart + host.length)
    }

    private fun downloadBytes(rawUrl: String, timeoutMs: Int = 10_000): ByteArray {
        val candidates = buildMirrorCandidates(rawUrl)
        var lastErr: Throwable? = null
        for (cand in candidates) {
            val res = runCatching {
                var cur = normalizeIdnUrl(cand)
                var redirects = 0
                while (redirects < 5) {
                    val conn = (URL(cur).openConnection() as HttpURLConnection).apply {
                        if (this is HttpsURLConnection) {
                            sslFactory?.let { sslSocketFactory = it }
                            hostnameVerifier = trustAllHosts
                        }
                        requestMethod = "GET"
                        instanceFollowRedirects = false
                        connectTimeout = timeoutMs
                        readTimeout = timeoutMs + 4_000
                        setRequestProperty("User-Agent", "okhttp/3.12.11")
                    }
                    try {
                        val code = conn.responseCode
                        if (code in 300..399) {
                            val loc = conn.getHeaderField("Location")?.trim()
                            if (!loc.isNullOrBlank()) {
                                cur = normalizeIdnUrl(URL(URL(cur), loc).toString())
                                redirects++
                                continue
                            }
                        }
                        if (code !in 200..299) throw IllegalStateException("HTTP $code")
                        return@runCatching conn.inputStream.use { it.readBytes() }
                    } finally {
                        conn.disconnect()
                    }
                }
                throw IllegalStateException("Redirect loop")
            }
            if (res.isSuccess) return res.getOrThrow()
            lastErr = res.exceptionOrNull()
        }
        throw lastErr ?: IllegalStateException("Download failed")
    }

    private suspend fun getClassLoader(jarSpec: String): DexClassLoader? = withContext(Dispatchers.IO) {
        val url = normalizeIdnUrl(cleanJarUrl(jarSpec))
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return@withContext null
        }
        val failAt = failedJarCooldown[url]
        if (failAt != null && System.currentTimeMillis() - failAt < 8_000L) return@withContext null
        classLoaders[url]?.let { return@withContext it }
        val urlMutex = jarLoadMutexes.getOrPut(url) { Mutex() }
        urlMutex.withLock {
            val failAtLocked = failedJarCooldown[url]
            if (failAtLocked != null && System.currentTimeMillis() - failAtLocked < 8_000L) return@withLock null
            classLoaders[url]?.let { return@withLock it }
            jarLoadSem.withPermit {
                classLoaders[url]?.let { return@withPermit it }
                val loaded = runCatching {
                    runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }
                    val hash = md5Hex(url)
                    val jarFile = File(jarCacheDir, "$hash.jar")
                    if (!jarFile.exists() || jarFile.length() < 1024L) {
                        downloadJarStreaming(url, jarFile, timeoutMs = 12_000, maxBytes = 25 * 1024 * 1024L)
                    }
                    val (hasDex, hasDexNative) = runCatching {
                        java.util.zip.ZipFile(jarFile).use { zf ->
                            val entry = zf.getEntry("classes.dex")
                            if (entry == null) {
                                false to false
                            } else {
                                val dexBytes = zf.getInputStream(entry).use { it.readBytes() }
                                val needle = "Lcom/github/catvod/spider/DexNative;".toByteArray(Charsets.US_ASCII)
                                true to containsByteSequence(dexBytes, needle)
                            }
                        }
                    }.getOrDefault(false to false)
                    if (hasDexNative) {
                        dexNativeJarUrls.add(url)
                        onLog?.invoke("[DEXNATIVE-JAR] 检测到 DexNative 保护壳: $url")
                    }
                    if (!hasDex) {
                        runCatching {
                            jarFile.setWritable(true)
                            jarFile.delete()
                        }
                        throw IllegalStateException("非有效 Android DEX 插件包 (缺少 classes.dex)")
                    }
                    // Android 14+ 要求动态加载的 dex/jar 必须只读
                    jarFile.setReadOnly()
                    val subOpt = File(optDir, hash).apply { mkdirs() }
                    val loader = DexClassLoader(
                        jarFile.absolutePath,
                        subOpt.absolutePath,
                        null,
                        appContext.classLoader
                    )
                    loader to jarFile.length()
                }
                if (loaded.isFailure) {
                    val err = loaded.exceptionOrNull()
                    if (err is CancellationException) throw err
                    failedJarCooldown[url] = System.currentTimeMillis()
                    onLog?.invoke("[JAR-ERR] $url -> ${err?.javaClass?.simpleName}: ${err?.message}")
                    return@withPermit null
                }
                val (loader, sizeBytes) = loaded.getOrThrow()
                TvBoxCloudDriveAuthManager.syncToSpiderStorage(appContext)
                // Init.init 放到独立后台 HandlerThread（带 Looper 且后台优先级）执行，既兼容内部 new Handler()，又彻底避免阻塞 Android 主线程导致搜索画面卡死
                val initLatch = java.util.concurrent.CountDownLatch(1)
                spiderInitHandler.post {
                    try {
                        runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }
                        runCatching {
                            val initCls = loader.loadClass("com.github.catvod.spider.Init")
                            val mCtx = runCatching { initCls.getMethod("init", Context::class.java) }.getOrNull()
                            if (mCtx != null) {
                                runCatching { mCtx.invoke(null, appContext) }
                            } else if (appContext is android.app.Application) {
                                initCls.getMethod("init", android.app.Application::class.java).invoke(null, appContext)
                            }
                        }
                    } finally {
                        initLatch.countDown()
                    }
                }
                val waitMs = if (url in dexNativeJarUrls) 5_000L else 3_000L
                runCatching { initLatch.await(waitMs, java.util.concurrent.TimeUnit.MILLISECONDS) }
                if (url in dexNativeJarUrls) {
                    runCatching {
                        val initCls = loader.loadClass("com.github.catvod.spider.Init")
                        val ctxNow = runCatching { initCls.getMethod("context").invoke(null) }.getOrNull()
                        if (ctxNow == null) {
                            val retryLatch = java.util.concurrent.CountDownLatch(1)
                            spiderInitHandler.post {
                                try {
                                    runCatching { initCls.getMethod("init", Context::class.java).invoke(null, appContext) }
                                } finally {
                                    retryLatch.countDown()
                                }
                            }
                            runCatching { retryLatch.await(3_000L, java.util.concurrent.TimeUnit.MILLISECONDS) }
                        }
                    }
                }
                onLog?.invoke("[JAR-OK] 加载成功: $url (${sizeBytes / 1024}KB)")
                classLoaders[url] = loader
                synchronized(classLoaderOrder) {
                    classLoaderOrder.remove(url)
                    classLoaderOrder.add(url)
                    while (classLoaderOrder.size > 12) {
                        val oldest = classLoaderOrder.removeAt(0)
                        classLoaders.remove(oldest)
                        // 同步清理绑定在该 JAR ClassLoader 上的爬虫实例，避免强引用阻止旧 DexClassLoader 回收导致 OOM
                        spiderInstances.keys.removeAll { it.endsWith("_$oldest") }
                    }
                }
                loader
            }
        }
    }

    private fun containsByteSequence(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        val first = needle[0]
        val max = haystack.size - needle.size
        var i = 0
        while (i <= max) {
            if (haystack[i] != first) {
                i++
                continue
            }
            var j = 1
            while (j < needle.size && haystack[i + j] == needle[j]) j++
            if (j == needle.size) return true
            i++
        }
        return false
    }

    private fun findZipMagic(bytes: ByteArray): Int {
        val limit = (bytes.size - 4).coerceAtMost(4 * 1024 * 1024)
        for (i in 0..limit) {
            if (bytes[i] == 0x50.toByte() && bytes[i + 1] == 0x4B.toByte() &&
                bytes[i + 2] == 0x03.toByte() && bytes[i + 3] == 0x04.toByte()
            ) {
                return i
            }
        }
        return 0
    }

    private fun downloadJarStreaming(rawUrl: String, destFile: File, timeoutMs: Int = 12_000, maxBytes: Long = 25 * 1024 * 1024L) {
        val candidates = buildMirrorCandidates(rawUrl)
        var lastErr: Throwable? = null
        val tmpRaw = File(jarCacheDir, "${destFile.name}.tmp")
        for (cand in candidates) {
            val res = runCatching {
                var cur = normalizeIdnUrl(cand)
                var redirects = 0
                while (redirects < 5) {
                    val conn = (URL(cur).openConnection() as HttpURLConnection).apply {
                        if (this is HttpsURLConnection) {
                            sslFactory?.let { sslSocketFactory = it }
                            hostnameVerifier = trustAllHosts
                        }
                        requestMethod = "GET"
                        instanceFollowRedirects = false
                        connectTimeout = timeoutMs
                        readTimeout = timeoutMs + 4_000
                        setRequestProperty("User-Agent", "okhttp/3.12.11")
                    }
                    try {
                        val code = conn.responseCode
                        if (code in 300..399) {
                            val loc = conn.getHeaderField("Location")?.trim()
                            if (!loc.isNullOrBlank()) {
                                cur = normalizeIdnUrl(URL(URL(cur), loc).toString())
                                redirects++
                                continue
                            }
                        }
                        if (code !in 200..299) throw IllegalStateException("HTTP $code")
                        val cl = conn.contentLengthLong
                        if (cl > maxBytes) throw IllegalStateException("插件包体积过大 (${cl / (1024 * 1024)}MB)")
                        var total = 0L
                        tmpRaw.outputStream().buffered(16 * 1024).use { out ->
                            conn.inputStream.use { inp ->
                                val buf = ByteArray(16 * 1024)
                                while (true) {
                                    val n = inp.read(buf)
                                    if (n < 0) break
                                    total += n
                                    if (total > maxBytes) {
                                        throw IllegalStateException("插件包体积超过上限 (${maxBytes / (1024 * 1024)}MB)")
                                    }
                                    out.write(buf, 0, n)
                                }
                            }
                        }
                        // 在临时文件头部查找 PK\x03\x04（最多扫描前 4MB，流式分块零大数组分配）
                        var pkOffset = 0L
                        val scanLimit = minOf(total, 4L * 1024L * 1024L)
                        tmpRaw.inputStream().buffered(16 * 1024).use { inp ->
                            val buf = ByteArray(16 * 1024)
                            var pos = 0L
                            var prev0 = 0
                            var prev1 = 0
                            var prev2 = 0
                            var found = false
                            while (pos < scanLimit && !found) {
                                val n = inp.read(buf, 0, minOf(buf.size.toLong(), scanLimit - pos).toInt())
                                if (n <= 0) break
                                for (i in 0 until n) {
                                    val b = buf[i].toInt() and 0xFF
                                    if (prev0 == 0x50 && prev1 == 0x4B && prev2 == 0x03 && b == 0x04) {
                                        pkOffset = pos + i - 3L
                                        found = true
                                        break
                                    }
                                    prev0 = prev1
                                    prev1 = prev2
                                    prev2 = b
                                }
                                pos += n
                            }
                        }
                        if (destFile.exists()) {
                            destFile.setWritable(true)
                            destFile.delete()
                        }
                        if (pkOffset > 0L) {
                            tmpRaw.inputStream().buffered(16 * 1024).use { inp ->
                                var skipped = 0L
                                while (skipped < pkOffset) {
                                    val s = inp.skip(pkOffset - skipped)
                                    if (s <= 0) break
                                    skipped += s
                                }
                                destFile.outputStream().buffered(16 * 1024).use { out ->
                                    inp.copyTo(out, 16 * 1024)
                                }
                            }
                            tmpRaw.delete()
                        } else {
                            if (!tmpRaw.renameTo(destFile)) {
                                tmpRaw.copyTo(destFile, overwrite = true)
                                tmpRaw.delete()
                            }
                        }
                        return@runCatching Unit
                    } finally {
                        conn.disconnect()
                    }
                }
                throw IllegalStateException("Redirect loop")
            }
            if (res.isSuccess) return
            runCatching { tmpRaw.delete() }
            lastErr = res.exceptionOrNull()
        }
        throw lastErr ?: IllegalStateException("Download failed")
    }

    private suspend fun resolveExtString(rawExt: String, forceDownloadJson: Boolean = false): String {
        val t = rawExt.trim()
        val lower = t.lowercase()
        val urlPath = runCatching { android.net.Uri.parse(t).path?.lowercase().orEmpty() }.getOrDefault("")
        if ((lower.startsWith("http://") || lower.startsWith("https://")) &&
            (forceDownloadJson || lower.endsWith(".json") || lower.endsWith(".txt") ||
                urlPath.endsWith(".json") || urlPath.endsWith(".txt"))
        ) {
            return runCatching {
                String(downloadBytes(t, 6_000), Charsets.UTF_8)
            }.getOrDefault(t)
        }
        return t
    }


    private fun injectCloudDriveAuthIntoExt(site: TvBoxSite, rawExt: String): String {
        val ali = TvBoxCloudDriveAuthManager.getCredential(appContext, CloudDriveType.ALI)
        val quark = TvBoxCloudDriveAuthManager.getCredential(appContext, CloudDriveType.QUARK)
        val uc = TvBoxCloudDriveAuthManager.getCredential(appContext, CloudDriveType.UC)
        val baidu = TvBoxCloudDriveAuthManager.getCredential(appContext, CloudDriveType.BAIDU)
        if (ali.isBlank() && quark.isBlank() && uc.isBlank() && baidu.isBlank()) return rawExt
        val t = rawExt.trim()
        if (t.startsWith("{")) {
            return runCatching {
                val obj = org.json.JSONObject(t)
                if (ali.isNotBlank()) {
                    if (obj.optString("token").isBlank()) obj.put("token", ali)
                    if (obj.optString("aliToken").isBlank()) obj.put("aliToken", ali)
                }
                if (quark.isNotBlank() && obj.optString("quarkCookie").isBlank()) {
                    obj.put("quarkCookie", quark)
                }
                if (uc.isNotBlank() && obj.optString("ucCookie").isBlank()) {
                    obj.put("ucCookie", uc)
                }
                if (baidu.isNotBlank() && obj.optString("baiduCookie").isBlank()) {
                    obj.put("baiduCookie", baidu)
                }
                obj.toString()
            }.getOrDefault(rawExt)
        }
        val keyHint = "${site.api} ${site.name}".lowercase()
        if (t.isBlank()) {
            val obj = org.json.JSONObject()
            if (ali.isNotBlank() && (keyHint.contains("ali") || keyHint.contains("阿里") || keyHint.contains("玩偶") || keyHint.contains("wogg"))) {
                obj.put("token", ali)
            }
            if (quark.isNotBlank() && (keyHint.contains("quark") || keyHint.contains("夸克"))) {
                obj.put("cookie", quark)
            }
            if (uc.isNotBlank() && keyHint.contains("uc")) {
                obj.put("cookie", uc)
            }
            if (baidu.isNotBlank() && (keyHint.contains("baidu") || keyHint.contains("百度"))) {
                obj.put("cookie", baidu)
            }
            if (obj.length() > 0) return obj.toString()
        }
        return rawExt
    }

    private fun ensureSpiderActivityInjected(loader: ClassLoader?) {
        val fgActivity = JtvApplication.currentForegroundActivity() ?: return
        val clsLoader = loader ?: return
        runCatching {
            val initCls = clsLoader.loadClass("com.github.catvod.spider.Init")
            val setAct = runCatching { initCls.getMethod("setActivity", Activity::class.java) }.getOrNull()
            if (setAct != null) {
                setAct.invoke(null, fgActivity)
            } else {
                val curAct = runCatching {
                    initCls.getMethod("getActivity").invoke(null) as? Activity
                }.getOrNull()
                if (curAct == null || curAct.isFinishing || curAct.isDestroyed) {
                    runCatching { initCls.getMethod("init", Context::class.java).invoke(null, fgActivity) }
                }
            }
        }
    }

    private suspend fun getSpiderInstance(site: TvBoxSite, configSpiderUrl: String): Any? = withContext(Dispatchers.IO) {
        runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }
        val jarSpec = site.jar.ifBlank { configSpiderUrl }
        val cleanJar = cleanJarUrl(jarSpec)
        if (cleanJar.isBlank()) return@withContext null
        val cacheKey = "${site.key}_${site.api}_$cleanJar"
        spiderInstances[cacheKey]?.let { return@withContext it }

        val loader = getClassLoader(cleanJar) ?: return@withContext null
        val clsName = site.api.trim().removePrefix("csp_").trim()
        if (clsName.isBlank()) return@withContext null

        val isDexNative = cleanJar in dexNativeJarUrls
        val execMutex = if (isDexNative) jarExecMutexes.getOrPut(cleanJar) { Mutex() } else null
        val createFn: suspend () -> Any? = {
            if (isDexNative) {
                // DexNative.getSpider 在原生层若收到 null Context/Obj 会直接触发 SIGABRT，确保 Init.context() 已非空
                runCatching {
                    val initCls = loader.loadClass("com.github.catvod.spider.Init")
                    val curCtx = runCatching { initCls.getMethod("context").invoke(null) }.getOrNull()
                    if (curCtx == null) {
                        runCatching { initCls.getMethod("init", Context::class.java).invoke(null, appContext) }
                    }
                }
                onLog?.invoke("[DEXNATIVE-INIT] ${site.name} (${site.api}) -> $cleanJar")
            }
            runCatching {
                val clazz = runCatching { loader.loadClass("com.github.catvod.spider.$clsName") }.getOrNull()
                ?: runCatching { loader.loadClass(clsName) }.getOrNull()
                ?: return@runCatching null
            val instance = clazz.getDeclaredConstructor().newInstance()
            val rawExtText = resolveExtString(site.ext, forceDownloadJson = false)
            val extText = injectCloudDriveAuthIntoExt(site, rawExtText)
            val isCfgSite = site.api.contains("Config", ignoreCase = true) || site.name.contains("配置")
            val initCtx: Context = if (isCfgSite) (JtvApplication.currentForegroundActivity() ?: appContext) else appContext
            val init2 = runCatching { clazz.getMethod("init", Context::class.java, String::class.java) }.getOrNull()
            if (init2 != null) {
                init2.invoke(instance, initCtx, extText)
            } else {
                val init1 = runCatching { clazz.getMethod("init", Context::class.java) }.getOrNull()
                init1?.invoke(instance, initCtx)
            }
            if (spiderInstances.size >= 32) {
                spiderInstances.keys.firstOrNull()?.let { spiderInstances.remove(it) }
            }
                spiderInstances[cacheKey] = instance
                instance
            }.onFailure { err ->
                val cause = (err as? java.lang.reflect.InvocationTargetException)?.targetException ?: err
                onLog?.invoke("[SPIDER-INIT-ERR] ${site.name} (${site.api}): ${cause.javaClass.simpleName}: ${cause.message}")
            }.getOrNull()
        }
        if (execMutex != null) {
            execMutex.withLock {
                spiderInstances[cacheKey]?.let { return@withLock it }
                createFn()
            }
        } else {
            createFn()
        }
    }

    suspend fun homeContent(site: TvBoxSite, configSpiderUrl: String): Pair<List<VodCategory>, List<VodItem>>? =
        withContext(Dispatchers.IO) {
            if (site.isPythonSpider) {
                val pyPath = resolvePythonScriptPath(site)
                if (pyPath != null) {
                    val raw = runCatching {
                        val extText = injectCloudDriveAuthIntoExt(site, resolveExtString(site.ext, forceDownloadJson = false))
                        ensurePythonStarted().getModule("py_spider_runner")
                            .callAttr("home_content", pyPath, extText).toString()
                    }.onFailure { onLog?.invoke("[PY-HOME-ERR] ${site.name}: ${it.message}") }.getOrDefault("")
                    val parsed = parseSpiderHomeResult(raw, site)
                    if (parsed.first.isNotEmpty() || parsed.second.isNotEmpty()) return@withContext parsed
                }
            }
            if (site.isJsSpider) {
                val raw = runCatching { evalJsSpider(site, "__tvbox_home()") }
                    .onFailure { onLog?.invoke("[JS-HOME-ERR] ${site.name}: ${it.message}") }.getOrDefault("")
                val parsed = parseSpiderHomeResult(raw, site)
                if (parsed.first.isNotEmpty() || parsed.second.isNotEmpty()) return@withContext parsed
            }
            val inst = getSpiderInstance(site, configSpiderUrl)
            if (inst != null) {
                val hcMethod = runCatching {
                    inst.javaClass.getMethod("homeContent", Boolean::class.javaPrimitiveType)
                }.getOrNull()
                val raw = runCatching { hcMethod?.invoke(inst, true) as? String }.getOrNull().orEmpty()
                    .ifBlank { runCatching { hcMethod?.invoke(inst, false) as? String }.getOrNull().orEmpty() }
                var parsed = parseSpiderHomeResult(raw, site)
                if (parsed.second.isEmpty()) {
                    val hvRaw = runCatching {
                        inst.javaClass.getMethod("homeVideoContent").invoke(inst) as? String
                    }.getOrNull().orEmpty()
                    if (hvRaw.isNotBlank()) {
                        val hvParsed = parseSpiderHomeResult(hvRaw, site)
                        if (hvParsed.second.isNotEmpty()) {
                            parsed = parsed.first.ifEmpty { hvParsed.first } to hvParsed.second
                        }
                    }
                }
                if (parsed.first.isNotEmpty() && parsed.second.isEmpty()) {
                    val firstCatItems = categoryContent(site, configSpiderUrl, parsed.first.first().typeId, 1).orEmpty()
                    if (firstCatItems.isNotEmpty()) {
                        parsed = parsed.first to firstCatItems
                    }
                }
                if (parsed.first.isNotEmpty() || parsed.second.isNotEmpty()) {
                    return@withContext parsed
                }
            }
            if (site.isXbpqOrXyq) {
                return@withContext xbpqHome(site)
            }
            null
        }

    suspend fun categoryContent(site: TvBoxSite, configSpiderUrl: String, tid: String, page: Int): List<VodItem>? =
        withContext(Dispatchers.IO) {
            if (site.isPythonSpider) {
                val pyPath = resolvePythonScriptPath(site)
                if (pyPath != null) {
                    val raw = runCatching {
                        val extText = injectCloudDriveAuthIntoExt(site, resolveExtString(site.ext, forceDownloadJson = false))
                        ensurePythonStarted().getModule("py_spider_runner")
                            .callAttr("category_content", pyPath, extText, tid, page.toString(), "{}").toString()
                    }.getOrDefault("")
                    val items = parseSpiderVodList(raw, site)
                    if (items.isNotEmpty()) return@withContext items
                }
            }
            if (site.isJsSpider) {
                val raw = runCatching {
                    evalJsSpider(site, "__tvbox_category(${JSONObject.quote(tid)}, $page, '{}')")
                }.getOrDefault("")
                val items = parseSpiderVodList(raw, site)
                if (items.isNotEmpty()) return@withContext items
            }
            val inst = getSpiderInstance(site, configSpiderUrl)
            if (inst != null) {
                val raw = runCatching {
                    inst.javaClass.getMethod(
                        "categoryContent",
                        String::class.java,
                        String::class.java,
                        Boolean::class.javaPrimitiveType,
                        HashMap::class.java
                    ).invoke(inst, tid, page.toString(), false, HashMap<String, String>()) as? String
                }.getOrNull().orEmpty()
                val items = parseSpiderVodList(raw, site)
                if (items.isNotEmpty()) return@withContext items
            }
            if (site.isXbpqOrXyq) {
                return@withContext xbpqCategory(site, tid, page)
            }
            null
        }

    suspend fun searchContent(
        site: TvBoxSite,
        configSpiderUrl: String,
        keyword: String,
        isCloudPriority: Boolean = false
    ): List<VodItem> =
        withContext(Dispatchers.IO) {
            val sem = if (isCloudPriority) cloudSearchSem else spiderSearchSem
            sem.withPermit {
                runCatching { searchContentInternal(site, configSpiderUrl, keyword) }.getOrDefault(emptyList())
            }
        }

    private suspend fun searchContentInternal(site: TvBoxSite, configSpiderUrl: String, keyword: String): List<VodItem> {
            runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }
            if (site.isPythonSpider) {
                val pyPath = resolvePythonScriptPath(site)
                if (pyPath != null) {
                    val res = pyEvalMutex.withLock {
                        withContext(NonCancellable + pyDispatcher) {
                            runCatching {
                                val extText = injectCloudDriveAuthIntoExt(site, resolveExtString(site.ext, forceDownloadJson = false))
                                ensurePythonStarted().getModule("py_spider_runner")
                                    .callAttr("search_content", pyPath, extText, keyword, false, "1").toString()
                            }
                        }
                    }
                    if (res.isFailure) {
                        onLog?.invoke("[ERR-PY] ${site.name}: ${res.exceptionOrNull()?.message}")
                    } else {
                        val items = parseSpiderVodList(res.getOrNull().orEmpty(), site)
                        if (items.isNotEmpty()) return items
                    }
                }
                return emptyList()
            }
            if (site.isJsSpider) {
                val res = runCatching {
                    evalJsSpider(site, "__tvbox_search(${JSONObject.quote(keyword)}, false, 1)")
                }
                if (res.isFailure) {
                    onLog?.invoke("[ERR-JS] ${site.name}: ${res.exceptionOrNull()?.message}")
                } else {
                    val items = parseSpiderVodList(res.getOrNull().orEmpty(), site)
                    if (items.isNotEmpty()) return items
                }
                return emptyList()
            }
            val inst = getSpiderInstance(site, configSpiderUrl)
            if (inst != null) {
                val res = runCatching {
                    val m2 = runCatching {
                        inst.javaClass.getMethod("searchContent", String::class.java, Boolean::class.javaPrimitiveType)
                    }.getOrNull()
                    val m3 = runCatching {
                        inst.javaClass.getMethod(
                            "searchContent",
                            String::class.java,
                            Boolean::class.javaPrimitiveType,
                            String::class.java
                        )
                    }.getOrNull()
                    var out: String? = null
                    if (m2 != null) {
                        out = runCatching { m2.invoke(inst, keyword, false) as? String }.getOrNull()
                    }
                    if (out.isNullOrBlank() && m3 != null) {
                        out = runCatching { m3.invoke(inst, keyword, false, "1") as? String }.getOrNull()
                    }
                    if (out.isNullOrBlank() && m2 != null) {
                        out = runCatching { m2.invoke(inst, keyword, true) as? String }.getOrNull()
                    }
                    if (out.isNullOrBlank() && m2 == null && m3 == null) {
                        out = inst.javaClass.getMethod("searchContent", String::class.java)
                            .invoke(inst, keyword) as? String
                    }
                    out
                }
                if (res.isFailure) {
                    val err = res.exceptionOrNull()
                    val cause = (err as? java.lang.reflect.InvocationTargetException)?.targetException ?: err
                    onLog?.invoke("[ERR-JAR] ${site.name}: ${cause?.javaClass?.simpleName}: ${cause?.message}")
                } else {
                    val raw = res.getOrNull().orEmpty()
                    val items = parseSpiderVodList(raw, site)
                    if (items.isNotEmpty()) return items
                    val preview = raw.replace("\n", " ").replace("\r", " ").take(80)
                    onLog?.invoke("[EMPTY-JAR] ${site.name} len=${raw.length} raw=$preview")
                }
            } else if (!site.isXbpqOrXyq) {
                val jarSpec = site.jar.ifBlank { configSpiderUrl }
                onLog?.invoke("[SKIP-JAR] ${site.name} (${site.api}) jar=${jarSpec.take(50)}")
            }
            if (site.isXbpqOrXyq) {
                return xbpqSearch(site, keyword)
            }
        return emptyList()
    }

    suspend fun detailContent(site: TvBoxSite, configSpiderUrl: String, vodId: String): VodDetail? =
        withContext(Dispatchers.IO) {
            if (site.isPythonSpider) {
                val pyPath = resolvePythonScriptPath(site)
                if (pyPath != null) {
                    val raw = runCatching {
                        val extText = injectCloudDriveAuthIntoExt(site, resolveExtString(site.ext, forceDownloadJson = false))
                        ensurePythonStarted().getModule("py_spider_runner")
                            .callAttr("detail_content", pyPath, extText, vodId).toString()
                    }.getOrDefault("")
                    val detail = parseSpiderDetail(raw, site)
                    if (detail != null) return@withContext detail
                }
            }
            if (site.isJsSpider) {
                val raw = runCatching {
                    evalJsSpider(site, "__tvbox_detail(${JSONObject.quote(vodId)})")
                }.getOrDefault("")
                val detail = parseSpiderDetail(raw, site)
                if (detail != null) return@withContext detail
            }
            val inst = getSpiderInstance(site, configSpiderUrl)
            if (inst != null) {
                val needUiCtx = site.api.contains("Config", ignoreCase = true) || site.name.contains("配置")
                if (needUiCtx) {
                    withContext(Dispatchers.Main) {
                        ensureSpiderActivityInjected(inst.javaClass.classLoader)
                    }
                }
                val raw = runCatching {
                    inst.javaClass.getMethod("detailContent", List::class.java)
                        .invoke(inst, listOf(vodId)) as? String
                }.getOrNull().orEmpty()
                val detail = parseSpiderDetail(raw, site)
                if (detail != null) return@withContext detail
            }
            if (site.isXbpqOrXyq) {
                return@withContext xbpqDetail(site, vodId)
            }
            null
        }

    suspend fun playerContentResult(
        site: TvBoxSite,
        configSpiderUrl: String,
        flag: String,
        id: String
    ): SpiderPlayResult? = withContext(Dispatchers.IO) {
        if (site.isPythonSpider) {
            val pyPath = resolvePythonScriptPath(site) ?: return@withContext null
            val raw = runCatching {
                val extText = injectCloudDriveAuthIntoExt(site, resolveExtString(site.ext, forceDownloadJson = false))
                ensurePythonStarted().getModule("py_spider_runner")
                    .callAttr("player_content", pyPath, extText, flag, id, "[]").toString()
            }.getOrDefault("")
            return@withContext parseSpiderPlayResult(raw)
        }
        if (site.isJsSpider) {
            val raw = runCatching {
                evalJsSpider(site, "__tvbox_play(${JSONObject.quote(flag)}, ${JSONObject.quote(id)}, '[]')")
            }.getOrDefault("")
            return@withContext parseSpiderPlayResult(raw)
        }
        val inst = getSpiderInstance(site, configSpiderUrl) ?: return@withContext null
        val raw = runCatching {
            inst.javaClass.getMethod(
                "playerContent",
                String::class.java,
                String::class.java,
                List::class.java
            ).invoke(inst, flag, id, emptyList<String>()) as? String
        }.getOrNull().orEmpty()
        parseSpiderPlayResult(raw)
    }

    suspend fun playerContentWithHeaders(
        site: TvBoxSite,
        configSpiderUrl: String,
        flag: String,
        id: String
    ): Pair<String, Map<String, String>>? =
        playerContentResult(site, configSpiderUrl, flag, id)?.let { it.url to it.headers }

    suspend fun playerContent(site: TvBoxSite, configSpiderUrl: String, flag: String, id: String): String? =
        playerContentWithHeaders(site, configSpiderUrl, flag, id)?.first

    // ==================== TVBox Result JSON 解析 ====================

    private fun parseSpiderHomeResult(raw: String, site: TvBoxSite): Pair<List<VodCategory>, List<VodItem>> {
        val t = raw.trim()
        if (!t.startsWith("{")) return emptyList<VodCategory>() to emptyList()
        return runCatching {
            val root = JSONObject(t)
            val cats = mutableListOf<VodCategory>()
            val clsArr = root.optJSONArray("class")
            if (clsArr != null) {
                for (i in 0 until clsArr.length()) {
                    val o = clsArr.optJSONObject(i) ?: continue
                    val id = o.opt("type_id")?.toString().orEmpty()
                    val name = o.optString("type_name").trim()
                    if (id.isNotBlank() && name.isNotBlank()) cats.add(VodCategory(id, name))
                }
            }
            cats to parseSpiderVodList(t, site)
        }.getOrDefault(emptyList<VodCategory>() to emptyList())
    }

    private fun parseSpiderVodList(raw: String, site: TvBoxSite): List<VodItem> {
        val t = raw.trim()
        if (!t.startsWith("{")) return emptyList()
        return runCatching {
            val arr = JSONObject(t).optJSONArray("list") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("vod_name").trim()
                    if (name.isEmpty()) continue
                    add(
                        VodItem(
                            vodId = o.opt("vod_id")?.toString().orEmpty(),
                            vodName = name,
                            vodPic = o.optString("vod_pic").trim(),
                            vodRemarks = o.optString("vod_remarks").trim(),
                            vodYear = o.optString("vod_year").trim(),
                            vodArea = o.optString("vod_area").trim(),
                            vodActor = o.optString("vod_actor").trim(),
                            vodDirector = o.optString("vod_director").trim(),
                            vodContent = o.optString("vod_content").replace(Regex("<[^>]+>"), "").trim(),
                            typeName = o.optString("type_name").trim(),
                            siteKey = site.key,
                            siteName = site.name,
                            siteApi = site.effectiveApi
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseSpiderDetail(raw: String, site: TvBoxSite): VodDetail? {
        val t = raw.trim()
        if (!t.startsWith("{")) return null
        return runCatching {
            val arr = JSONObject(t).optJSONArray("list") ?: return null
            if (arr.length() == 0) return null
            val o = arr.getJSONObject(0)
            val item = VodItem(
                vodId = o.opt("vod_id")?.toString().orEmpty(),
                vodName = o.optString("vod_name").trim(),
                vodPic = o.optString("vod_pic").trim(),
                vodRemarks = o.optString("vod_remarks").trim(),
                vodYear = o.optString("vod_year").trim(),
                vodArea = o.optString("vod_area").trim(),
                vodActor = o.optString("vod_actor").trim(),
                vodDirector = o.optString("vod_director").trim(),
                vodContent = o.optString("vod_content").replace(Regex("<[^>]+>"), "").trim(),
                typeName = o.optString("type_name").trim(),
                siteKey = site.key,
                siteName = site.name,
                siteApi = site.effectiveApi
            )
            val flags = o.optString("vod_play_from").split("$$$")
            val urlGroups = o.optString("vod_play_url").split("$$$")
            val lines = urlGroups.indices.mapNotNull { idx ->
                val flag = flags.getOrNull(idx)?.trim().orEmpty().ifBlank { "线路 ${idx + 1}" }
                val eps = urlGroups[idx].split('#').mapNotNull { entry ->
                    val clean = entry.trim()
                    if (clean.isEmpty()) return@mapNotNull null
                    val parts = clean.split('$', limit = 2)
                    if (parts.size == 2) VodEpisode(parts[0].trim().ifBlank { "正片" }, parts[1].trim())
                    else VodEpisode("正片", clean)
                }.filter { it.url.isNotBlank() }
                if (eps.isEmpty()) null else VodPlayLine(flag, eps)
            }
            VodDetail(item = item, playLines = lines)
        }.getOrNull()
    }

    // ==================== 内置轻量 XBPQ / XYQHiker JSON 规则回退引擎 ====================

    private suspend fun loadRuleJson(site: TvBoxSite): JSONObject? {
        val txt = resolveExtString(site.ext, forceDownloadJson = true)
        return runCatching { JSONObject(txt) }.getOrNull()
    }

    private fun extractByRule(html: String, rule: String): String {
        if (rule.isBlank()) return ""
        val parts = rule.split("&&")
        if (parts.size == 2) {
            val sIdx = html.indexOf(parts[0])
            if (sIdx < 0) return ""
            val start = sIdx + parts[0].length
            val eIdx = html.indexOf(parts[1], startIndex = start)
            if (eIdx < 0) return ""
            return html.substring(start, eIdx).replace(Regex("<[^>]+>"), "").trim()
        }
        return runCatching {
            Regex(rule).find(html)?.groupValues?.lastOrNull()?.replace(Regex("<[^>]+>"), "")?.trim().orEmpty()
        }.getOrDefault("")
    }

    private fun extractAllByRule(html: String, rule: String): List<String> {
        if (rule.isBlank()) return emptyList()
        val parts = rule.split("&&")
        if (parts.size == 2) {
            val out = mutableListOf<String>()
            var pos = 0
            while (pos < html.length) {
                val s = html.indexOf(parts[0], startIndex = pos)
                if (s < 0) break
                val start = s + parts[0].length
                val e = html.indexOf(parts[1], startIndex = start)
                if (e < 0) break
                out.add(html.substring(start, e))
                pos = e + parts[1].length
            }
            return out
        }
        return emptyList()
    }

    private fun resolveUrl(base: String, rel: String): String {
        val c = rel.trim()
        if (c.startsWith("http://") || c.startsWith("https://")) return c
        return runCatching { URL(URL(base), c).toString() }.getOrDefault(c)
    }

    private suspend fun xbpqHome(site: TvBoxSite): Pair<List<VodCategory>, List<VodItem>>? {
        val rule = loadRuleJson(site) ?: return null
        val homeUrl = rule.optString("主页url").ifBlank { rule.optString("首页url") }.trim()
        if (!homeUrl.startsWith("http")) return null
        val catNames = rule.optString("分类").split("#").filter { it.contains("$") }
        val cats = catNames.mapNotNull {
            val p = it.split("$", limit = 2)
            if (p.size == 2) VodCategory(p[1].trim(), p[0].trim()) else null
        }
        val html = runCatching { String(downloadBytes(homeUrl, 7_000), Charsets.UTF_8) }.getOrNull().orEmpty()
        val items = parseRuleVodBlocks(html, homeUrl, rule, site)
        return cats to items
    }

    private suspend fun xbpqCategory(site: TvBoxSite, tid: String, page: Int): List<VodItem> {
        val rule = loadRuleJson(site) ?: return emptyList()
        val tpl = rule.optString("分类url").trim()
        if (tpl.isBlank()) return emptyList()
        val url = tpl.replace("{cateId}", tid).replace("{catePg}", page.toString())
        val html = runCatching { String(downloadBytes(url, 7_000), Charsets.UTF_8) }.getOrNull().orEmpty()
        return parseRuleVodBlocks(html, url, rule, site)
    }

    private suspend fun xbpqSearch(site: TvBoxSite, keyword: String): List<VodItem> {
        val rule = loadRuleJson(site) ?: return emptyList()
        val tpl = rule.optString("搜索url").trim()
        if (tpl.isBlank()) return emptyList()
        val wd = URLEncoder.encode(keyword.trim(), "UTF-8")
        val url = tpl.replace("{wd}", wd).replace("{pg}", "1")
        val html = runCatching { String(downloadBytes(url, 5_000), Charsets.UTF_8) }.getOrNull().orEmpty()
        return parseRuleVodBlocks(html, url, rule, site)
    }

    private fun parseRuleVodBlocks(html: String, baseUrl: String, rule: JSONObject, site: TvBoxSite): List<VodItem> {
        if (html.isBlank()) return emptyList()
        val arrRule = rule.optString("数组").ifBlank { rule.optString("搜索数组") }
        val blocks = extractAllByRule(html, arrRule)
        val titleRule = rule.optString("标题").ifBlank { "title=\"&&\"" }
        val linkRule = rule.optString("链接").ifBlank { "href=\"&&\"" }
        val picRule = rule.optString("图片").ifBlank { "data-original=\"&&\"" }
        val remarkRule = rule.optString("副标题")
        return blocks.mapNotNull { blk ->
            val name = extractByRule(blk, titleRule)
            val link = extractByRule(blk, linkRule)
            if (name.isBlank() || link.isBlank()) return@mapNotNull null
            VodItem(
                vodId = resolveUrl(baseUrl, link),
                vodName = name,
                vodPic = extractByRule(blk, picRule).let { if (it.isNotBlank()) resolveUrl(baseUrl, it) else "" },
                vodRemarks = extractByRule(blk, remarkRule),
                siteKey = site.key,
                siteName = site.name,
                siteApi = site.effectiveApi
            )
        }
    }

    private suspend fun xbpqDetail(site: TvBoxSite, vodId: String): VodDetail? {
        val rule = loadRuleJson(site) ?: return null
        val url = if (vodId.startsWith("http")) vodId else resolveUrl(rule.optString("主页url"), vodId)
        val html = runCatching { String(downloadBytes(url, 7_000), Charsets.UTF_8) }.getOrNull().orEmpty()
        if (html.isBlank()) return null
        val lineBlocks = extractAllByRule(html, rule.optString("播放数组"))
        val flagNames = extractAllByRule(html, rule.optString("线路数组"))
            .map { it.replace(Regex("<[^>]+>"), "").trim() }
        val epRule = rule.optString("播放列表").ifBlank { "<a&&</a>" }
        val lines = lineBlocks.mapIndexedNotNull { idx, blk ->
            val eps = extractAllByRule(blk, epRule).mapNotNull { a ->
                val href = extractByRule(a, "href=\"&&\"")
                val epName = a.replace(Regex("<[^>]+>"), "").trim().ifBlank { "正片" }
                if (href.isBlank()) null else VodEpisode(epName, resolveUrl(url, href))
            }
            if (eps.isEmpty()) null else VodPlayLine(flagNames.getOrNull(idx)?.ifBlank { "线路 ${idx + 1}" } ?: "线路 ${idx + 1}", eps)
        }
        if (lines.isEmpty()) return null
        return VodDetail(
            item = VodItem(vodId = vodId, vodName = extractByRule(html, "<h1&&</h1>").ifBlank { site.name }, siteKey = site.key, siteName = site.name),
            playLines = lines
        )
    }
}
