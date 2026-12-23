package com.jaben.jtv.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * 零配置影视封面刮削器（基于豆瓣 subject_suggest 接口，无需 API Key）：
 * - 智能清洗 OpenList 文件名与父文件夹名（剥离分辨率/编码/压制组/集数标签/后缀）
 * - 支持电影/剧集文件名回退到父目录（如 `/剧集/绝望的主妇/S01/E01.mkv` 自动匹配「绝望的主妇」）
 * - 内存 + SharedPreferences 持久化缓存（未命中缓存 24 小时，避免重复请求非影视目录）
 * - 并发限流（Semaphore(2)），避免浏览大目录时触发接口限流
 */
object OpenListPosterScraper {
    private const val PREFS_NAME = "jtv_poster_scraper_cache"
    private const val MISS_TTL_MS = 24L * 60L * 60L * 1000L
    private const val MAX_CACHE_ENTRIES = 600
    private const val DOUBAN_REFERER = "https://movie.douban.com/"
    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val memoryCache = ConcurrentHashMap<String, String>()
    private val fetchSem = Semaphore(2)

    private val mediaExts = setOf(
        "mp4", "mkv", "avi", "ts", "mov", "wmv", "flv", "rmvb", "m4v", "webm", "iso", "mpg", "mpeg", "m2ts"
    )

    private val genericDirNames = setOf(
        "root", "movies", "movie", "films", "film", "tv", "tvshows", "series", "drama", "dramas",
        "anime", "animation", "video", "videos", "media", "openlist", "alist", "download", "downloads",
        "share", "shared", "backup", "backups", "temp", "tmp", "115", "aliyun", "quark", "pikpak",
        "baidu", "onedrive", "gdrive", "smb", "webdav", "nas", "disk", "hdd",
        "电影", "电视剧", "剧集", "美剧", "日剧", "韩剧", "港剧", "台剧", "国产剧", "华语", "欧美",
        "动漫", "动画", "番剧", "综艺", "纪录片", "网盘", "下载", "共享", "资源", "合集", "未分类",
        "视频", "媒体", "影视", "备份", "资料", "私人", "家庭", "照片", "图片", "音乐", "文档"
    )

    private val seasonOnlyRegex = Regex(
        """^(?:s\d{1,2}|season\s*\d{1,2}|第[一二三四五六七八九十\d]+[季部]|specials?|sp|ova|oad|extras?|subs?|subtitles?|字幕|花絮|特典|sample)$""",
        RegexOption.IGNORE_CASE
    )

    private val stripTagsRegex = Regex(
        """(?i)(?:^|[\s._\-\[\]()【】])(?:s\d{1,2}e\d{1,3}(?:[-~]e?\d{1,3})?|ep?\d{1,4}(?:[-~]\d{1,4})?|season[\s._]?\d{1,2}|第\s*[0-9一二三四五六七八九十百]+\s*[集话期季部]|全\s*\d+\s*[集话]|全集|完结|更新至\s*\d+|4k|8k|2160p|1080p|1080i|720p|480p|uhd|fhd|hd|sd|bluray|blu-ray|bdrip|bdremux|remux|web-dl|webdl|webrip|hdtv|dvdrip|dvdscr|hdr10\+?|hdr|dv|dovi|dolby|vision|atmos|dts(?:-hd)?|truehd|ac3|eac3|ddp\d(?:\.\d)?|aac\d?(?:\.\d)?|flac|opus|x264|x265|h\.?264|h\.?265|hevc|avc|av1|10bit|8bit|60fps|120fps|chi_eng|chs_eng|cht_eng|chs|cht|eng|gb|big5|sub|subs|subbed|dub|dubbed|multi|repack|proper|extended|unrated|directors?\.?cut|imax|nf|netflix|amzn|dsnp|hmax|atvp|bilibili|iqiyi|youku|tencent|mgtv|中英字幕|中英双字|中文字幕|双语字幕|国粤双语|国语|粤语|内封|内嵌|外挂|简繁|高码率|压制|未删减|完整版|修正版|正式版|抢先版|枪版).*$"""
    )

    private val bracketRegex = Regex("""\[[^\]]*]|【[^】]*】|\([^)]*\)|（[^）]*）""")
    private val yearRegex = Regex("""\b(19\d{2}|20\d{2})\b""")
    private val multiSpaceRegex = Regex("""\s+""")

    fun isDoubanPosterUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.contains("douban", ignoreCase = true)
    }

    /**
     * 从文件名 + 完整路径提取按优先级排列的豆瓣搜索关键词候选。
     */
    fun extractSearchCandidates(name: String, path: String = ""): List<String> {
        val candidates = LinkedHashSet<String>()

        fun addCleaned(raw: String) {
            val cleaned = cleanMediaTitle(raw)
            if (cleaned.length < 2) return
            // 纯数字或纯无意义符号直接跳过
            if (cleaned.all { it.isDigit() || !it.isLetterOrDigit() }) return
            if (cleaned.lowercase() in genericDirNames) return
            if (seasonOnlyRegex.matches(cleaned)) return

            // 如果同时含中文和英文（如 "绝望的主妇 Desperate Housewives"），优先提取中文部分
            val cjkPart = cleaned.replace(Regex("""[A-Za-z0-9'’:,.\-]+"""), " ")
                .replace(multiSpaceRegex, " ")
                .trim()
            val latinPart = cleaned.replace(Regex("""[\u4e00-\u9fff]+"""), " ")
                .replace(multiSpaceRegex, " ")
                .trim()

            if (cjkPart.length >= 2 && cjkPart.count { it in '\u4e00'..'\u9fff' } >= 2) {
                candidates.add(cjkPart)
            }
            candidates.add(cleaned)
            if (latinPart.length >= 3 && latinPart.any { it.isLetter() }) {
                candidates.add(latinPart)
            }
        }

        val nameNoExt = stripMediaExt(name)
        val isEpisodeOnly = seasonOnlyRegex.matches(nameNoExt.trim()) ||
            Regex("""^(?:ep?|e|第)?\s*\d{1,4}\s*[集话期]?$""", RegexOption.IGNORE_CASE).matches(nameNoExt.trim())

        // 父目录候选（对于 `/剧集/绝望的主妇/S01/E01.mkv` 尤其关键）
        val parentDirs = path.split('/')
            .map { it.trim() }
            .filter { it.isNotBlank() && it != name.trim() }
            .asReversed()
            .filter { dir ->
                val low = dir.lowercase()
                low !in genericDirNames && !seasonOnlyRegex.matches(dir)
            }

        if (isEpisodeOnly) {
            parentDirs.take(2).forEach { addCleaned(it) }
            addCleaned(nameNoExt)
        } else {
            addCleaned(nameNoExt)
            parentDirs.take(2).forEach { addCleaned(it) }
        }

        return candidates.toList().take(4)
    }

    private fun stripMediaExt(name: String): String {
        val trimmed = name.trim()
        val dot = trimmed.lastIndexOf('.')
        if (dot > 0) {
            val ext = trimmed.substring(dot + 1).lowercase()
            if (ext in mediaExts) {
                return trimmed.substring(0, dot).trim()
            }
        }
        return trimmed
    }

    fun cleanMediaTitle(raw: String): String {
        var s = stripMediaExt(raw)
        if (s.isBlank()) return ""
        // 去除中英文括号内容（发布组、年份备注等）
        s = s.replace(bracketRegex, " ")
        // 把点、下划线、横线换成空格
        s = s.replace('.', ' ').replace('_', ' ').replace('-', ' ')
        // 截断剧集/清晰度/编码等后缀
        s = s.replace(stripTagsRegex, " ")
        // 如果前面还残留单独年份，也去掉提高命中率
        s = s.replace(yearRegex, " ")
        // 去除首尾杂符
        s = s.replace(Regex("""^[\s\-·•,，。!！?？:：/\\]+|[\s\-·•,，。!！?？:：/\\]+$"""), "")
        return s.replace(multiSpaceRegex, " ").trim()
    }

    /**
     * 快速读取内存或持久化缓存（不发起网络请求）。
     */
    fun getCachedPoster(context: Context, name: String, path: String = ""): String? {
        val candidates = extractSearchCandidates(name, path)
        if (candidates.isEmpty()) return null
        val prefs by lazy { context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
        for (q in candidates) {
            val key = q.lowercase()
            memoryCache[key]?.let { if (it.isNotBlank()) return it }
            val saved = prefs.getString("p_$key", null)
            if (!saved.isNullOrBlank()) {
                memoryCache[key] = saved
                return saved
            }
        }
        return null
    }

    /**
     * 刮削影视封面 URL（带内存 + 磁盘缓存、未命中 24h 负缓存、并发限流）。
     */
    suspend fun scrapePoster(context: Context, name: String, path: String = ""): String? = withContext(Dispatchers.IO) {
        val candidates = extractSearchCandidates(name, path)
        if (candidates.isEmpty()) return@withContext null

        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()

        // 1. 先检查缓存
        for (q in candidates) {
            val key = q.lowercase()
            val mem = memoryCache[key]
            if (!mem.isNullOrBlank()) return@withContext mem
            val saved = prefs.getString("p_$key", null)
            if (!saved.isNullOrBlank()) {
                memoryCache[key] = saved
                return@withContext saved
            }
        }

        // 2. 限流请求豆瓣 subject_suggest 接口
        fetchSem.withPermit {
            for (q in candidates) {
                val key = q.lowercase()
                val mem = memoryCache[key]
                if (!mem.isNullOrBlank()) return@withPermit mem

                val missAt = prefs.getLong("m_$key", 0L)
                if (missAt > 0L && (now - missAt) < MISS_TTL_MS) {
                    continue
                }

                val url = queryDoubanSuggestPoster(q)
                if (!url.isNullOrBlank()) {
                    memoryCache[key] = url
                    saveCacheEntry(prefs, "p_$key", url, "m_$key")
                    // 也顺便写入首选候选键，后续同一文件名直接命中
                    val primaryKey = candidates.first().lowercase()
                    if (primaryKey != key) {
                        memoryCache[primaryKey] = url
                        saveCacheEntry(prefs, "p_$primaryKey", url, "m_$primaryKey")
                    }
                    return@withPermit url
                } else {
                    prefs.edit().putLong("m_$key", now).apply()
                }
            }
            null
        }
    }

    private fun saveCacheEntry(
        prefs: android.content.SharedPreferences,
        posKey: String,
        url: String,
        missKey: String
    ) {
        val editor = prefs.edit().putString(posKey, url).remove(missKey)
        // 简单控制缓存总量
        if (prefs.all.size > MAX_CACHE_ENTRIES) {
            val firstOld = prefs.all.keys.firstOrNull { it.startsWith("m_") }
                ?: prefs.all.keys.firstOrNull { it.startsWith("p_") && it != posKey }
            if (firstOld != null) editor.remove(firstOld)
        }
        editor.apply()
    }

    private fun queryDoubanSuggestPoster(query: String): String? {
        return runCatching {
            val enc = URLEncoder.encode(query, "UTF-8")
            val apiUrl = "https://movie.douban.com/j/subject_suggest?q=$enc"
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Referer", DOUBAN_REFERER)
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (body.isBlank() || !body.trimStart().startsWith("[")) return@runCatching null
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val type = obj.optString("type").lowercase()
                    // 只接受影视条目（movie / tv），跳过人物/书籍/音乐
                    if (type.isNotBlank() && type != "movie" && type != "tv") continue
                    var img = obj.optString("img").trim()
                    if (img.isBlank()) continue
                    if (img.contains("movie_default", ignoreCase = true) ||
                        img.contains("tv_default", ignoreCase = true) ||
                        img.contains("default_small", ignoreCase = true)
                    ) continue
                    if (img.startsWith("//")) img = "https:$img"
                    if (img.startsWith("http://", ignoreCase = true)) {
                        img = "https://" + img.drop(7)
                    }
                    // 优先尝试更高清一点的豆瓣封面规格
                    img = img.replace("/s_ratio_poster/", "/m_ratio_poster/")
                    return@runCatching img
                }
                null
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
