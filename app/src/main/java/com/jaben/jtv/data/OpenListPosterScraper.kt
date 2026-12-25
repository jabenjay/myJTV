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
data class ScrapedMediaDetail(
    val title: String = "",
    val posterUrl: String = "",
    val year: String = "",
    val area: String = "",
    val director: String = "",
    val actor: String = "",
    val content: String = "",
    val typeName: String = "",
    val rating: String = ""
)

object OpenListPosterScraper {
    private const val PREFS_NAME = "jtv_poster_scraper_cache"
    private const val MISS_TTL_MS = 6L * 60L * 60L * 1000L
    private const val MAX_CACHE_ENTRIES = 600
    private const val DOUBAN_REFERER = "https://movie.douban.com/"
    private const val UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val memoryCache = ConcurrentHashMap<String, String>()
    private val detailMemoryCache = ConcurrentHashMap<String, ScrapedMediaDetail>()
    private val fetchSem = Semaphore(4)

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

    private val cnNumMap = mapOf(
        "一" to 1, "二" to 2, "两" to 2, "三" to 3, "四" to 4, "五" to 5,
        "六" to 6, "七" to 7, "八" to 8, "九" to 9, "十" to 10,
        "十一" to 11, "十二" to 12, "十三" to 13, "十四" to 14, "十五" to 15,
        "十六" to 16, "十七" to 17, "十八" to 18, "十九" to 19, "二十" to 20
    )

    private fun intToChineseNum(n: Int): String? = when (n) {
        1 -> "一"; 2 -> "二"; 3 -> "三"; 4 -> "四"; 5 -> "五"
        6 -> "六"; 7 -> "七"; 8 -> "八"; 9 -> "九"; 10 -> "十"
        11 -> "十一"; 12 -> "十二"; 13 -> "十三"; 14 -> "十四"; 15 -> "十五"
        16 -> "十六"; 17 -> "十七"; 18 -> "十八"; 19 -> "十九"; 20 -> "二十"
        else -> null
    }

    /**
     * 通用提取季数/部数编号（在剥离 S01 / Season / 第X部 / 第X季 之前执行）：
     * - S01 / S1 / S02E05 -> 1 / 2
     * - Season 1 / Season.02 / Season_3 -> 1 / 2 / 3
     * - 第1部 / 第一部 / 第2季 / 第二季 / 第03辑 / 第4弹 -> 1 / 2 / 3 / 4
     * - 末尾阿拉伯数字（如 铁齿铜牙纪晓岚2 / 庆余年 2，排除年份与清晰度）-> 2
     * - 末尾罗马数字（如 II / III / IV / Ⅱ / Ⅲ / Ⅳ）-> 2 / 3 / 4
     */
    private fun extractSequelNumber(rawTitle: String): Int? {
        val t = stripMediaExt(rawTitle).replace(bracketRegex, " ").trim()
        // 1. S01 / S1 / S02E05（兼容后面紧跟中文如 "Desperate Housewives S01绝望主妇"）
        Regex("""(?:^|[^a-zA-Z0-9])s(\d{1,2})(?:e\d{1,3})?(?=$|[^a-zA-Z0-9])""", RegexOption.IGNORE_CASE)
            .find(t)?.let { m ->
                val num = m.groupValues[1].toIntOrNull()
                if (num != null && num in 1..30) return num
            }
        // 2. Season 1 / Season.02 / Season_3（兼容后面紧跟中文）
        Regex("""(?:^|[^a-zA-Z0-9])season[\s._\-]*(\d{1,2})(?=$|[^a-zA-Z0-9])""", RegexOption.IGNORE_CASE)
            .find(t)?.let { m ->
                val num = m.groupValues[1].toIntOrNull()
                if (num != null && num in 1..30) return num
            }
        // 3. 文字：第1部 / 第一部 / 第2季 / 第二季 / 第3辑 / 第4弹（不限于句尾，兼容后面带清晰度/年份）
        Regex("""第\s*(二十|十[一二三四五六七八九]|[一二两三四五六七八九十]|\d{1,2})\s*[部季辑弹]""")
            .find(t)?.let { m ->
                val tok = m.groupValues[1]
                tok.toIntOrNull()?.let { if (it in 1..30) return it }
                cnNumMap[tok]?.let { return it }
            }
        // 4. 末尾罗马数字
        Regex("""(?:^|[\s·:\-])(vi|iv|iii|ii|v|ⅵ|ⅳ|ⅲ|ⅱ|ⅴ)$""", RegexOption.IGNORE_CASE)
            .find(t)?.let { m ->
                return when (m.groupValues[1].lowercase()) {
                    "ii", "ⅱ" -> 2
                    "iii", "ⅲ" -> 3
                    "iv", "ⅳ" -> 4
                    "v", "ⅴ" -> 5
                    "vi", "ⅵ" -> 6
                    else -> null
                }
            }
        // 5. 末尾独立/紧贴数字（排除 19xx/20xx 年份和 480/720/1080/2160）
        val afterStripTags = t.replace('.', ' ').replace('_', ' ').replace('-', ' ')
            .replace(stripTagsRegex, " ")
            .replace(yearRegex, " ")
            .trim()
        Regex("""([^\d])(\d{1,2})$""").find(afterStripTags)?.let { m ->
            val num = m.groupValues[2].toIntOrNull()
            if (num != null && num in 1..30) return num
        }
        return null
    }

    private fun romanVariants(n: Int): List<String> = when (n) {
        1 -> listOf("i", "ⅰ")
        2 -> listOf("ii", "ⅱ")
        3 -> listOf("iii", "ⅲ")
        4 -> listOf("iv", "ⅳ")
        5 -> listOf("v", "ⅴ")
        6 -> listOf("vi", "ⅵ")
        else -> emptyList()
    }

    fun isDoubanPosterUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.contains("douban", ignoreCase = true)
    }

    /**
     * 从文件名 + 完整路径提取按优先级排列的豆瓣搜索关键词候选。
     */
    fun extractSearchCandidates(name: String, path: String = ""): List<String> {
        val candidates = LinkedHashSet<String>()

        fun stripTrailingSeq(baseTitle: String): String {
            return baseTitle
                .replace(Regex("""(?:\s*第\s*(?:二十|十[一二三四五六七八九]|[一二两三四五六七八九十]|\d{1,2})\s*[部季辑弹]|\s*(?:vi|iv|iii|ii|v|ⅵ|ⅳ|ⅲ|ⅱ|ⅴ)|\s*[0-9]{1,2})$""", RegexOption.IGNORE_CASE), "")
                .trim()
                .ifBlank { baseTitle }
        }

        fun addWithSeq(baseTitle: String, seqNum: Int) {
            val baseNoNum = stripTrailingSeq(baseTitle)
            val cnNum = intToChineseNum(seqNum)
            val isChinese = baseNoNum.any { it in '\u4e00'..'\u9fff' }
            if (isChinese) {
                if (cnNum != null) {
                    candidates.add("$baseNoNum 第${cnNum}季")
                    candidates.add("$baseNoNum 第${cnNum}部")
                } else {
                    candidates.add("$baseNoNum 第${seqNum}季")
                    candidates.add("$baseNoNum 第${seqNum}部")
                }
                candidates.add("$baseNoNum $seqNum")
                // 补充纯剧名候选，让豆瓣 suggest 返回全系列列表后由 targetSeq 精确筛选对应部/季
                candidates.add(baseNoNum)
            } else {
                candidates.add("$baseNoNum Season $seqNum")
                candidates.add(baseNoNum)
            }
        }

        fun extractCjkPart(raw: String): String {
            val cleaned = cleanMediaTitle(raw)
            val cjk = cleaned.replace(Regex("""[A-Za-z0-9'’:,.\-]+"""), " ")
                .replace(multiSpaceRegex, " ")
                .trim()
            return if (cjk.length >= 2 && cjk.count { it in '\u4e00'..'\u9fff' } >= 2) cjk else ""
        }

        fun addCleaned(raw: String, forcedSeq: Int? = null) {
            val rawSeqNum = forcedSeq ?: extractSequelNumber(raw)
            val cleaned = cleanMediaTitle(raw)
            if (cleaned.length < 2) return
            if (cleaned.all { it.isDigit() || !it.isLetterOrDigit() }) return
            if (cleaned.lowercase() in genericDirNames) return
            if (seasonOnlyRegex.matches(cleaned)) return

            if (rawSeqNum != null && rawSeqNum in 1..30) {
                val cjk = extractCjkPart(raw)
                if (cjk.isNotBlank()) addWithSeq(cjk, rawSeqNum)
                addWithSeq(cleaned, rawSeqNum)
                return
            }

            // 无续集编号且同时含中英文时（如 "绝望的主妇 Desperate Housewives"），优先提取中文部分
            val cjkPart = extractCjkPart(raw)
            val latinPart = cleaned.replace(Regex("""[\u4e00-\u9fff]+"""), " ")
                .replace(multiSpaceRegex, " ")
                .trim()

            if (cjkPart.isNotBlank()) {
                candidates.add(cjkPart)
            }
            candidates.add(cleaned)
            if (latinPart.length >= 3 && latinPart.any { it.isLetter() }) {
                candidates.add(latinPart)
            }
        }

        val nameNoExt = stripMediaExt(name)
        val selfSeq = extractSequelNumber(nameNoExt)
        val isEpisodeOnly = seasonOnlyRegex.matches(nameNoExt.trim()) ||
            Regex("""^(?:ep?|e|第)?\s*\d{1,4}\s*[集话期]?$""", RegexOption.IGNORE_CASE).matches(nameNoExt.trim())

        // 父目录候选（对于 `/剧集/绝望的主妇/S01/E01.mkv` 或 `/Desperate Housewives S01绝望主妇/Desperate Housewives S02` 尤其关键）
        val parentDirs = path.split('/')
            .map { it.trim() }
            .filter { it.isNotBlank() && it != name.trim() }
            .asReversed()
            .filter { dir ->
                val low = dir.lowercase()
                low !in genericDirNames && !seasonOnlyRegex.matches(dir)
            }

        if (isEpisodeOnly) {
            parentDirs.take(2).forEach { addCleaned(it, forcedSeq = selfSeq) }
            addCleaned(nameNoExt)
        } else if (selfSeq != null) {
            // 若当前文件夹自带明确季数/部数（如 Desperate Housewives S02），
            // 优先借用父目录中的中文剧名并强制拼接当前季数（绝望主妇 第二季），
            // 绝不把父目录里原本的 S01 混入候选导致 S02-S08 全部污染成第一季封面。
            val parentCjk = parentDirs.firstNotNullOfOrNull { d -> extractCjkPart(d).takeIf { it.isNotBlank() } }
            if (parentCjk != null) {
                addWithSeq(parentCjk, selfSeq)
            }
            addCleaned(nameNoExt, forcedSeq = selfSeq)
            // 同时补充不带季数的中文/英文剧名供 Douban suggest 模糊检索，再由 targetSeq 精确筛选对应季
            if (parentCjk != null) {
                candidates.add(parentCjk)
            }
        } else {
            addCleaned(nameNoExt)
            parentDirs.take(2).forEach { addCleaned(it) }
        }

        return candidates.toList().take(6)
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
        val selfTargetSeq = extractSequelNumber(stripMediaExt(name))
        val prefs by lazy { context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
        for (q in candidates) {
            val qSeq = selfTargetSeq ?: extractSequelNumber(q)
            val key = if (qSeq != null) "seq${qSeq}_${q.lowercase()}" else q.lowercase()
            memoryCache[key]?.let { if (it.isNotBlank()) return it }
            val saved = prefs.getString("p5_$key", null)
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
            val saved = prefs.getString("p5_$key", null)
            if (!saved.isNullOrBlank()) {
                memoryCache[key] = saved
                return@withContext saved
            }
        }

        val selfTargetSeq = extractSequelNumber(stripMediaExt(name))
        val cacheScopeKey = if (selfTargetSeq != null) {
            "seq${selfTargetSeq}_${candidates.first().lowercase()}"
        } else {
            candidates.first().lowercase()
        }
        memoryCache[cacheScopeKey]?.let { if (it.isNotBlank()) return@withContext it }
        prefs.getString("p5_$cacheScopeKey", null)?.takeIf { it.isNotBlank() }?.let {
            memoryCache[cacheScopeKey] = it
            return@withContext it
        }

        // 2. 限流请求豆瓣 subject_suggest 接口（第一轮严格匹配季/部号，第二轮兜底防止无封面）
        fetchSem.withPermit {
            var relaxedFallback: String? = null
            for (q in candidates) {
                val qSeq = selfTargetSeq ?: extractSequelNumber(q)
                val key = if (qSeq != null) "seq${qSeq}_${q.lowercase()}" else q.lowercase()
                val mem = memoryCache[key]
                if (!mem.isNullOrBlank()) return@withPermit mem

                val missAt = prefs.getLong("m5_$key", 0L)
                if (missAt > 0L && (now - missAt) < MISS_TTL_MS) {
                    continue
                }

                val (exactUrl, fallbackUrl) = queryDoubanSuggestPosterPair(q, qSeq)
                if (!exactUrl.isNullOrBlank()) {
                    memoryCache[key] = exactUrl
                    saveCacheEntry(prefs, "p5_$key", exactUrl, "m5_$key")
                    if (cacheScopeKey != key) {
                        memoryCache[cacheScopeKey] = exactUrl
                        saveCacheEntry(prefs, "p5_$cacheScopeKey", exactUrl, "m5_$cacheScopeKey")
                    }
                    return@withPermit exactUrl
                }
                if (relaxedFallback.isNullOrBlank() && !fallbackUrl.isNullOrBlank()) {
                    relaxedFallback = fallbackUrl
                }
            }
            if (!relaxedFallback.isNullOrBlank()) {
                memoryCache[cacheScopeKey] = relaxedFallback
                saveCacheEntry(prefs, "p5_$cacheScopeKey", relaxedFallback, "m5_$cacheScopeKey")
                return@withPermit relaxedFallback
            }
            prefs.edit().putLong("m5_$cacheScopeKey", now).apply()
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
            val firstOld = prefs.all.keys.firstOrNull { it.startsWith("m5_") }
                ?: prefs.all.keys.firstOrNull { it.startsWith("p5_") && it != posKey }
            if (firstOld != null) editor.remove(firstOld)
        }
        editor.apply()
    }

    private fun queryDoubanSuggestPosterPair(query: String, targetSeqOverride: Int? = null): Pair<String?, String?> {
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
                if (conn.responseCode !in 200..299) return@runCatching null to null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (body.isBlank() || !body.trimStart().startsWith("[")) return@runCatching null to null
                val arr = JSONArray(body)
                val targetSeq = targetSeqOverride ?: extractSequelNumber(query)
                val targetCn = targetSeq?.let { intToChineseNum(it) }
                val targetRomans = targetSeq?.let { romanVariants(it) }.orEmpty()

                var bestExactImg: String? = null
                var bestExactScore = Int.MIN_VALUE
                var firstValidImg: String? = null
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val type = obj.optString("type").lowercase()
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
                    val normalizedImg = img.replace("/s_ratio_poster/", "/m_ratio_poster/")
                    if (firstValidImg == null) firstValidImg = normalizedImg

                    val title = obj.optString("title").trim()
                    val subTitle = obj.optString("sub_title").trim()
                    val combined = "$title $subTitle".trim()
                    val combinedLow = combined.lowercase()
                    val candSeq = extractSequelNumber(title) ?: extractSequelNumber(subTitle)
                    var score = (arr.length() - i) * 2
                    if (targetSeq != null) {
                        val hasExactCn = targetCn != null && (
                            title.contains("第${targetCn}部") ||
                            title.contains("第${targetCn}季") ||
                            subTitle.contains("第${targetCn}部") ||
                            subTitle.contains("第${targetCn}季") ||
                            title.endsWith(targetCn)
                        )
                        val hasExactDigit = title.contains("第${targetSeq}部") ||
                            title.contains("第${targetSeq}季") ||
                            Regex("(?i)(?:^|[^a-z0-9])season[\\s._-]*${targetSeq}(?=$|[^0-9])").containsMatchIn(combinedLow) ||
                            candSeq == targetSeq
                        val hasExactRoman = targetRomans.any { r ->
                            Regex("(?i)(?:^|[\\s·:-])$r(?:$|[\\s·:-])").containsMatchIn(title.lowercase())
                        }
                        if (hasExactDigit || hasExactCn || hasExactRoman) {
                            score += 100
                        } else if (targetSeq == 1 && candSeq == null && !Regex("第[二三四五六七八九十2-9][部季]").containsMatchIn(title)) {
                            score += 60
                        } else {
                            continue
                        }
                    }
                    if (score > bestExactScore) {
                        bestExactScore = score
                        bestExactImg = normalizedImg
                    }
                }
                bestExactImg to firstValidImg
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(null to null)
    }

    /**
     * 根据文件夹名刮削完整的豆瓣影视详情（海报、年份、地区、类型、评分、导演、主演、简介）。
     * 用于 OpenList 小窗播放页右侧详情展示。
     */
    suspend fun scrapeDetail(context: Context, name: String, path: String = ""): ScrapedMediaDetail? = withContext(Dispatchers.IO) {
        val candidates = extractSearchCandidates(name, path)
        if (candidates.isEmpty()) return@withContext null
        val selfTargetSeq = extractSequelNumber(stripMediaExt(name))
        val cacheScopeKey = if (selfTargetSeq != null) {
            "seq${selfTargetSeq}_${candidates.first().lowercase()}"
        } else {
            candidates.first().lowercase()
        }
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        detailMemoryCache[cacheScopeKey]?.let { return@withContext it }
        loadCachedDetail(prefs, cacheScopeKey)?.let {
            detailMemoryCache[cacheScopeKey] = it
            return@withContext it
        }

        fetchSem.withPermit {
            detailMemoryCache[cacheScopeKey]?.let { return@withPermit it }
            var bestId = ""
            var bestTitle = ""
            var bestYear = ""
            var bestPoster = ""
            var fallbackSubject: Triple<String, String, Pair<String, String>>? = null

            for (q in candidates) {
                val qSeq = selfTargetSeq ?: extractSequelNumber(q)
                val (exactObj, firstObj) = queryDoubanSuggestObjectPair(q, qSeq)
                if (exactObj != null) {
                    bestId = exactObj.optString("id").trim()
                    bestTitle = exactObj.optString("title").trim()
                    bestYear = exactObj.optString("year").trim()
                    bestPoster = normalizeDoubanPoster(exactObj.optString("img"))
                    break
                }
                if (fallbackSubject == null && firstObj != null) {
                    fallbackSubject = Triple(
                        firstObj.optString("id").trim(),
                        firstObj.optString("title").trim(),
                        firstObj.optString("year").trim() to normalizeDoubanPoster(firstObj.optString("img"))
                    )
                }
            }
            if (bestId.isBlank() && fallbackSubject != null) {
                bestId = fallbackSubject.first
                bestTitle = fallbackSubject.second
                bestYear = fallbackSubject.third.first
                bestPoster = fallbackSubject.third.second
            }

            var detail = ScrapedMediaDetail(
                title = bestTitle.ifBlank { candidates.first() },
                posterUrl = bestPoster,
                year = bestYear
            )

            if (bestId.isNotBlank()) {
                // 通道 1：豆瓣 j/subject_abstract（免登录 JSON，稳定返回导演/主演/类型/地区/评分/年份）
                fetchDoubanSubjectAbstract(bestId)?.let { detail = mergeScrapedDetail(detail, it) }
                // 通道 2：豆瓣移动端 Rexxar JSON（补齐完整简介与演员表）
                if (detail.content.isBlank() || detail.actor.isBlank()) {
                    fetchDoubanRexxarDetail(bestId)?.let { detail = mergeScrapedDetail(detail, it) }
                }
                // 通道 3：豆瓣移动端/桌面端网页（解析 ld+json / og:description / summary）
                if (detail.content.isBlank() || detail.actor.isBlank() || detail.director.isBlank()) {
                    fetchDoubanMobileHtmlDetail(bestId)?.let { detail = mergeScrapedDetail(detail, it) }
                }
                if (detail.content.isBlank() || detail.actor.isBlank() || detail.director.isBlank()) {
                    fetchDoubanSubjectHtmlDetail(bestId)?.let { detail = mergeScrapedDetail(detail, it) }
                }
            }

            // 通道 4：百度百科开放词条卡片 API（免 Cookie/API Key，兜底补齐中文剧情简介、导演、主演）
            if (detail.content.isBlank() || detail.actor.isBlank() || detail.director.isBlank()) {
                val baikeQueries = buildList {
                    if (bestTitle.isNotBlank()) add(bestTitle)
                    candidates.forEach { if (it !in this) add(it) }
                }.take(3)
                for (bq in baikeQueries) {
                    val bk = fetchBaiduBaikeDetail(bq)
                    if (bk != null) {
                        detail = mergeScrapedDetail(detail, bk)
                        if (detail.content.isNotBlank() && detail.actor.isNotBlank()) break
                    }
                }
            }

            val hasRichDetail = detail.content.isNotBlank() || detail.actor.isNotBlank() || detail.director.isNotBlank()
            if (!hasRichDetail && detail.posterUrl.isBlank() && bestId.isBlank()) {
                return@withPermit null
            }
            if (hasRichDetail) {
                detailMemoryCache[cacheScopeKey] = detail
                saveCachedDetail(prefs, cacheScopeKey, detail)
            }
            if (detail.posterUrl.isNotBlank()) {
                memoryCache[cacheScopeKey] = detail.posterUrl
                saveCacheEntry(prefs, "p5_$cacheScopeKey", detail.posterUrl, "m5_$cacheScopeKey")
            }
            detail
        }
    }

    private fun normalizeDoubanPoster(raw: String): String {
        var img = raw.trim()
        if (img.isBlank()) return ""
        if (img.startsWith("//")) img = "https:$img"
        if (img.startsWith("http://", ignoreCase = true)) {
            img = "https://" + img.drop(7)
        }
        return img.replace("/s_ratio_poster/", "/m_ratio_poster/")
    }

    private fun queryDoubanSuggestObjectPair(query: String, targetSeqOverride: Int? = null): Pair<org.json.JSONObject?, org.json.JSONObject?> {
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
                if (conn.responseCode !in 200..299) return@runCatching null to null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (body.isBlank() || !body.trimStart().startsWith("[")) return@runCatching null to null
                val arr = JSONArray(body)
                val targetSeq = targetSeqOverride ?: extractSequelNumber(query)
                val targetCn = targetSeq?.let { intToChineseNum(it) }
                val targetRomans = targetSeq?.let { romanVariants(it) }.orEmpty()

                var bestExact: org.json.JSONObject? = null
                var bestExactScore = Int.MIN_VALUE
                var firstValid: org.json.JSONObject? = null
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val type = obj.optString("type").lowercase()
                    if (type.isNotBlank() && type != "movie" && type != "tv") continue
                    val img = obj.optString("img").trim()
                    if (img.isBlank()) continue
                    if (img.contains("movie_default", ignoreCase = true) ||
                        img.contains("tv_default", ignoreCase = true) ||
                        img.contains("default_small", ignoreCase = true)
                    ) continue
                    if (firstValid == null) firstValid = obj

                    val title = obj.optString("title").trim()
                    val subTitle = obj.optString("sub_title").trim()
                    val combinedLow = "$title $subTitle".lowercase()
                    val candSeq = extractSequelNumber(title) ?: extractSequelNumber(subTitle)
                    var score = (arr.length() - i) * 2
                    if (targetSeq != null) {
                        val hasExactCn = targetCn != null && (
                            title.contains("第${targetCn}部") ||
                            title.contains("第${targetCn}季") ||
                            subTitle.contains("第${targetCn}部") ||
                            subTitle.contains("第${targetCn}季") ||
                            title.endsWith(targetCn)
                        )
                        val hasExactDigit = title.contains("第${targetSeq}部") ||
                            title.contains("第${targetSeq}季") ||
                            Regex("(?i)(?:^|[^a-z0-9])season[\\s._-]*${targetSeq}(?=$|[^0-9])").containsMatchIn(combinedLow) ||
                            candSeq == targetSeq
                        val hasExactRoman = targetRomans.any { r ->
                            Regex("(?i)(?:^|[\\s·:-])$r(?:$|[\\s·:-])").containsMatchIn(title.lowercase())
                        }
                        if (hasExactDigit || hasExactCn || hasExactRoman) {
                            score += 100
                        } else if (targetSeq == 1 && candSeq == null && !Regex("第[二三四五六七八九十2-9][部季]").containsMatchIn(title)) {
                            score += 60
                        } else {
                            continue
                        }
                    }
                    if (score > bestExactScore) {
                        bestExactScore = score
                        bestExact = obj
                    }
                }
                bestExact to firstValid
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(null to null)
    }

    private fun stripHtmlText(raw: String): String {
        return raw
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<[^>]+>"""), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("""[ \t]+"""), " ")
            .replace(Regex("""\n\s*\n+"""), "\n")
            .trim()
    }

    private fun mergeScrapedDetail(base: ScrapedMediaDetail, extra: ScrapedMediaDetail): ScrapedMediaDetail {
        return base.copy(
            title = base.title.ifBlank { extra.title },
            posterUrl = base.posterUrl.ifBlank { extra.posterUrl },
            year = base.year.ifBlank { extra.year },
            area = base.area.ifBlank { extra.area },
            director = base.director.ifBlank { extra.director },
            actor = base.actor.ifBlank { extra.actor },
            content = base.content.ifBlank { extra.content },
            typeName = base.typeName.ifBlank { extra.typeName },
            rating = base.rating.ifBlank { extra.rating }
        )
    }

    private fun loadCachedDetail(prefs: android.content.SharedPreferences, scopeKey: String): ScrapedMediaDetail? {
        return runCatching {
            val raw = prefs.getString("d1_$scopeKey", null) ?: return@runCatching null
            val obj = org.json.JSONObject(raw)
            val savedAt = obj.optLong("savedAt", 0L)
            if (savedAt > 0L && System.currentTimeMillis() - savedAt > 30L * 24L * 60L * 60L * 1000L) {
                return@runCatching null
            }
            val d = ScrapedMediaDetail(
                title = obj.optString("title"),
                posterUrl = obj.optString("posterUrl"),
                year = obj.optString("year"),
                area = obj.optString("area"),
                director = obj.optString("director"),
                actor = obj.optString("actor"),
                content = obj.optString("content"),
                typeName = obj.optString("typeName"),
                rating = obj.optString("rating")
            )
            if (d.content.isNotBlank() || d.actor.isNotBlank() || d.director.isNotBlank()) d else null
        }.getOrNull()
    }

    private fun saveCachedDetail(prefs: android.content.SharedPreferences, scopeKey: String, detail: ScrapedMediaDetail) {
        runCatching {
            val obj = org.json.JSONObject().apply {
                put("title", detail.title)
                put("posterUrl", detail.posterUrl)
                put("year", detail.year)
                put("area", detail.area)
                put("director", detail.director)
                put("actor", detail.actor)
                put("content", detail.content)
                put("typeName", detail.typeName)
                put("rating", detail.rating)
                put("savedAt", System.currentTimeMillis())
            }
            prefs.edit().putString("d1_$scopeKey", obj.toString()).apply()
        }
    }

    private fun fetchDoubanSubjectAbstract(subjectId: String): ScrapedMediaDetail? {
        return runCatching {
            val apiUrl = "https://movie.douban.com/j/subject_abstract?subject_id=$subjectId"
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Referer", "https://movie.douban.com/subject/$subjectId/")
                setRequestProperty("Accept", "application/json, text/plain, */*")
                setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (body.isBlank() || !body.trimStart().startsWith("{")) return@runCatching null
                val root = org.json.JSONObject(body)
                val sub = root.optJSONObject("subject") ?: return@runCatching null
                fun joinStrArr(key: String, limit: Int): String {
                    val arr = sub.optJSONArray(key) ?: return ""
                    val out = ArrayList<String>()
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i).trim()
                        if (s.isNotBlank() && s !in out) {
                            out.add(s)
                            if (out.size >= limit) break
                        }
                    }
                    return out.joinToString(" / ")
                }
                val directors = joinStrArr("directors", 3)
                val actors = joinStrArr("actors", 6)
                val types = joinStrArr("types", 3)
                val area = sub.optString("region").trim()
                val year = sub.optString("release_year").trim()
                val rate = sub.optString("rate").trim()
                val title = sub.optString("title").trim()
                if (directors.isBlank() && actors.isBlank() && types.isBlank() && rate.isBlank()) null
                else ScrapedMediaDetail(
                    title = title,
                    year = year,
                    area = area,
                    director = directors,
                    actor = actors,
                    typeName = types,
                    rating = rate
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun fetchDoubanMobileHtmlDetail(subjectId: String): ScrapedMediaDetail? {
        return runCatching {
            val url = "https://m.douban.com/movie/subject/$subjectId/"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
                setRequestProperty("Referer", "https://m.douban.com/")
                setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val html = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (html.isBlank()) return@runCatching null
                parseDoubanLdJson(html)?.let { return@runCatching it }
                val ogDesc = Regex("<meta\\s+property=\"og:description\"\\s+content=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.get(1)?.let { stripHtmlText(it) }.orEmpty()
                val metaDesc = Regex("<meta\\s+name=\"description\"\\s+content=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.get(1)?.let { stripHtmlText(it) }.orEmpty()
                val content = ogDesc.ifBlank { metaDesc }
                if (content.isBlank()) null else ScrapedMediaDetail(content = content)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun fetchBaiduBaikeDetail(query: String): ScrapedMediaDetail? {
        return runCatching {
            val cleanQ = query.trim()
            if (cleanQ.length < 2) return@runCatching null
            val enc = URLEncoder.encode(cleanQ, "UTF-8")
            val apiUrl = "https://baike.baidu.com/api/openapi/BaikeLemmaCardApi?scope=103&format=json&appid=379020&bk_key=$enc&bk_length=400"
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (body.isBlank() || !body.trimStart().startsWith("{")) return@runCatching null
                val obj = org.json.JSONObject(body)
                val abs = stripHtmlText(obj.optString("abstract").trim())
                var director = ""
                var actor = ""
                var area = ""
                var typeName = ""
                var year = ""
                val cardArr = obj.optJSONArray("card")
                if (cardArr != null) {
                    for (i in 0 until cardArr.length()) {
                        val c = cardArr.optJSONObject(i) ?: continue
                        val k = c.optString("name").trim()
                        val vals = c.optJSONArray("value")
                        val vText = buildList {
                            if (vals != null) {
                                for (j in 0 until vals.length()) {
                                    val s = stripHtmlText(vals.optString(j).trim())
                                    if (s.isNotBlank()) add(s)
                                }
                            }
                        }.joinToString(" / ")
                        if (vText.isBlank()) continue
                        when {
                            k.contains("导演") && director.isBlank() -> director = vText
                            k.contains("主演") && actor.isBlank() -> actor = vText
                            (k.contains("制片地区") || k.contains("出品地区") || k.contains("国家/地区")) && area.isBlank() -> area = vText
                            k.contains("类型") && typeName.isBlank() -> typeName = vText
                            (k.contains("首播时间") || k.contains("上映时间") || k.contains("发行时间")) && year.isBlank() -> {
                                year = Regex("((?:19|20)\\d{2})").find(vText)?.groupValues?.get(1).orEmpty()
                            }
                        }
                    }
                }
                if (abs.isBlank() && actor.isBlank() && director.isBlank()) null
                else ScrapedMediaDetail(
                    year = year,
                    area = area,
                    director = director,
                    actor = actor,
                    content = abs,
                    typeName = typeName
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun fetchDoubanRexxarDetail(subjectId: String): ScrapedMediaDetail? {
        val endpoints = listOf(
            "https://m.douban.com/rexxar/api/v2/tv/$subjectId",
            "https://m.douban.com/rexxar/api/v2/movie/$subjectId"
        )
        for (apiUrl in endpoints) {
            val detail = runCatching {
                val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4500
                    readTimeout = 4500
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
                    setRequestProperty("Referer", "https://m.douban.com/movie/subject/$subjectId/")
                    setRequestProperty("Accept", "application/json, text/plain, */*")
                    setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    if (body.isBlank() || !body.trimStart().startsWith("{")) return@runCatching null
                    val obj = org.json.JSONObject(body)
                    val intro = obj.optString("intro").trim()
                    val year = obj.optString("year").trim()
                    val ratingVal = obj.optJSONObject("rating")?.optDouble("value", 0.0) ?: 0.0
                    val rating = if (ratingVal > 0.0) String.format(java.util.Locale.ROOT, "%.1f", ratingVal) else ""

                    fun joinNames(arrKey: String, limit: Int): String {
                        val arr = obj.optJSONArray(arrKey) ?: return ""
                        val out = ArrayList<String>()
                        for (i in 0 until arr.length()) {
                            val elem = arr.opt(i)
                            val name = when (elem) {
                                is org.json.JSONObject -> elem.optString("name").trim()
                                is String -> elem.trim()
                                else -> ""
                            }
                            if (name.isNotBlank() && name !in out) {
                                out.add(name)
                                if (out.size >= limit) break
                            }
                        }
                        return out.joinToString(" / ")
                    }

                    val directors = joinNames("directors", 3)
                    val actors = joinNames("actors", 6)
                    val genres = joinNames("genres", 3)
                    val area = joinNames("countries", 3)

                    if (intro.isBlank() && actors.isBlank() && directors.isBlank()) null
                    else ScrapedMediaDetail(
                        year = year,
                        area = area,
                        director = directors,
                        actor = actors,
                        content = stripHtmlText(intro),
                        typeName = genres,
                        rating = rating
                    )
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
            if (detail != null) return detail
        }
        return null
    }

    private fun parseDoubanLdJson(html: String): ScrapedMediaDetail? {
        return runCatching {
            val ldMatch = Regex("<script[^>]*type=\"application/ld\\+json\"[^>]*>([\\s\\S]*?)</script>", RegexOption.IGNORE_CASE).find(html)
                ?: return@runCatching null
            val obj = org.json.JSONObject(ldMatch.groupValues[1].trim())
            val desc = obj.optString("description").trim()
            fun joinPersons(key: String, limit: Int): String {
                val arr = obj.optJSONArray(key) ?: return ""
                val out = ArrayList<String>()
                for (i in 0 until arr.length()) {
                    val name = arr.optJSONObject(i)?.optString("name")?.trim().orEmpty()
                        .substringBefore(' ')
                    if (name.isNotBlank() && name !in out) {
                        out.add(name)
                        if (out.size >= limit) break
                    }
                }
                return out.joinToString(" / ")
            }
            val directors = joinPersons("director", 3)
            val actors = joinPersons("actor", 6)
            val genreArr = obj.optJSONArray("genre")
            val genres = buildList {
                if (genreArr != null) {
                    for (i in 0 until minOf(genreArr.length(), 3)) {
                        val g = genreArr.optString(i).trim()
                        if (g.isNotBlank()) add(g)
                    }
                }
            }.joinToString(" / ")
            val datePub = obj.optString("datePublished").trim()
            val year = Regex("((?:19|20)\\d{2})").find(datePub)?.groupValues?.get(1).orEmpty()
            val rating = obj.optJSONObject("aggregateRating")?.optString("ratingValue")?.trim().orEmpty()
            if (desc.isBlank() && actors.isBlank() && directors.isBlank()) null
            else ScrapedMediaDetail(
                year = year,
                director = directors,
                actor = actors,
                content = stripHtmlText(desc),
                typeName = genres,
                rating = rating
            )
        }.getOrNull()
    }

    private fun fetchDoubanSubjectHtmlDetail(subjectId: String): ScrapedMediaDetail? {
        return runCatching {
            val url = "https://movie.douban.com/subject/$subjectId/"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Referer", DOUBAN_REFERER)
                setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val html = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                if (html.isBlank()) return@runCatching null
                parseDoubanLdJson(html)?.let { return@runCatching it }

                val summaryMatch = Regex("""property="v:summary"[^>]*>([\s\S]*?)</span>""", RegexOption.IGNORE_CASE).find(html)
                val ogDescMatch = Regex("<meta\\s+property=\"og:description\"\\s+content=\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(html)
                val content = stripHtmlText(summaryMatch?.groupValues?.get(1) ?: ogDescMatch?.groupValues?.get(1).orEmpty())

                val directors = Regex("""rel="v:directedBy"[^>]*>([^<]+)</a>""", RegexOption.IGNORE_CASE)
                    .findAll(html).map { stripHtmlText(it.groupValues[1]) }.filter { it.isNotBlank() }.distinct().take(3).joinToString(" / ")
                val actors = Regex("""rel="v:starring"[^>]*>([^<]+)</a>""", RegexOption.IGNORE_CASE)
                    .findAll(html).map { stripHtmlText(it.groupValues[1]) }.filter { it.isNotBlank() }.distinct().take(5).joinToString(" / ")
                val genres = Regex("""property="v:genre"[^>]*>([^<]+)</span>""", RegexOption.IGNORE_CASE)
                    .findAll(html).map { stripHtmlText(it.groupValues[1]) }.filter { it.isNotBlank() }.distinct().take(3).joinToString(" / ")
                val year = Regex("""class="year"[^>]*>\(?((?:19|20)\d{2})\)?</span>""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.get(1).orEmpty()
                val area = Regex("""制片国家/地区:</span>\s*([^<\n]+)""")
                    .find(html)?.groupValues?.get(1)?.let { stripHtmlText(it) }.orEmpty()
                val rating = Regex("""property="v:average"[^>]*>([0-9.]+)</strong>""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.get(1).orEmpty()

                if (content.isBlank() && actors.isBlank() && directors.isBlank() && rating.isBlank()) null
                else ScrapedMediaDetail(
                    year = year,
                    area = area,
                    director = directors,
                    actor = actors,
                    content = content,
                    typeName = genres,
                    rating = rating
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
